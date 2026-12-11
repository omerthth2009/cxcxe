package com.example.data.repository

import android.content.Context
import com.example.data.firestore.FirestoreProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.IceCandidateSignal
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

open class CallRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirestoreProvider.getInstance(context)
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")

    open fun observeCalls(uid: String): Flow<List<CallRecord>> {
        if (uid.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return db.collection("calls")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CallRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "calls")
                }
                throw error
            }
    }

    fun observeCall(callId: String, uid: String): Flow<CallRecord?> {
        if (callId.isBlank() || uid.isBlank()) return kotlinx.coroutines.flow.flowOf(null)
        return db.collection("calls").document(callId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(
                    CallRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.GET, "calls/$callId")
                }
                throw error
            }
    }

    fun observePeerSignals(callId: String, uid: String): Flow<List<com.example.data.model.CallPeerSignal>> {
        if (callId.isBlank() || uid.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return db.collection("calls").document(callId)
            .collection("peerSignals")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    com.example.data.model.CallPeerSignal::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "calls/$callId/peerSignals")
                }
                throw error
            }
    }

    fun observeIceCandidates(callId: String, uid: String): Flow<List<IceCandidateSignal>> {
        if (callId.isBlank() || uid.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return db.collection("calls").document(callId)
            .collection("iceCandidates")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    IceCandidateSignal::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).filter { it.senderId != uid }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "calls/$callId/iceCandidates")
                }
                throw error
            }
    }

    suspend fun startCall(
        callerName: String,
        calleeId: String,
        calleeName: String,
        callType: CallType,
    ): Result<String> {
        return try {
            val uid = requireUserId()
            if (calleeId.isBlank() || calleeId == uid) {
                return Result.failure(IllegalStateException("المستخدم غير متاح لإجراء المكالمة"))
            }
            val targetSnap = db.collection("directory").document(calleeId).get().await()
            if (!targetSnap.exists()) {
                return Result.failure(IllegalStateException("لا يمكن بدء المكالمة: الحساب المستهدف غير موجود"))
            }
            val resolvedCalleeName = targetSnap.getString("displayName")
                ?.takeIf { it.isNotBlank() }
                ?: calleeName.ifBlank { "مستخدم وصال" }
            val docRef = db.collection("calls").document()
            val payload = mapOf(
                "callerId" to uid,
                "callerName" to callerName.ifBlank { "مستخدم وصال" }.take(60),
                "calleeId" to calleeId,
                "calleeName" to resolvedCalleeName.take(60),
                "participantIds" to listOf(uid, calleeId),
                "activeParticipantIds" to listOf(uid),
                "groupCall" to false,
                "callType" to callType.name,
                "status" to CallStatus.RINGING.name,
                "durationSeconds" to 0L,
                "callerVideoEnabled" to (callType == CallType.VIDEO),
                "calleeVideoEnabled" to (callType == CallType.VIDEO),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "calls")
            Result.failure(e)
        }
    }

    suspend fun startGroupCall(
        callerName: String,
        chatId: String,
        chatTitle: String,
        participantIds: List<String>,
        callType: CallType,
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val normalizedParticipants = (listOf(uid) + participantIds).distinct().take(32)
            if (normalizedParticipants.size < 2) {
                return Result.failure(IllegalStateException("يجب أن تضم المجموعة عضوين على الأقل لبدء مكالمة جماعية."))
            }
            val safeTitle = chatTitle.ifBlank { "مكالمة جماعية" }.take(60)
            val docRef = db.collection("calls").document()
            val payload = mapOf(
                "callerId" to uid,
                "callerName" to callerName.ifBlank { "مستخدم وصال" }.take(60),
                "calleeId" to chatId,
                "calleeName" to safeTitle,
                "participantIds" to normalizedParticipants,
                "activeParticipantIds" to listOf(uid),
                "groupCall" to true,
                "chatId" to chatId,
                "chatTitle" to safeTitle,
                "callType" to callType.name,
                "status" to CallStatus.RINGING.name,
                "durationSeconds" to 0L,
                "callerVideoEnabled" to (callType == CallType.VIDEO),
                "calleeVideoEnabled" to (callType == CallType.VIDEO),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "calls")
            Result.failure(e)
        }
    }

    suspend fun joinGroupCall(callId: String, currentActiveIds: List<String>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val nextActive = (currentActiveIds + uid).distinct().take(32)
            db.collection("calls").document(callId).update(
                mapOf(
                    "activeParticipantIds" to nextActive,
                    "status" to CallStatus.ACTIVE.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun leaveGroupCall(
        callId: String,
        currentActiveIds: List<String>,
        durationSeconds: Long,
        endForAll: Boolean = false,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val nextActive = currentActiveIds.filter { it != uid }
            val updates = mutableMapOf<String, Any>(
                "activeParticipantIds" to nextActive,
                "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (endForAll || nextActive.isEmpty()) {
                updates["status"] = CallStatus.ENDED.name
            }
            db.collection("calls").document(callId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun publishPeerOffer(
        callId: String,
        peerUid: String,
        offerSdp: String,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val sorted = listOf(uid, peerUid).sorted()
            val pairId = sorted.joinToString("_")
            val payload = mapOf(
                "callerId" to uid,
                "calleeId" to peerUid,
                "participantIds" to sorted,
                "offerSdp" to offerSdp.take(30000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("calls").document(callId)
                .collection("peerSignals").document(pairId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "calls/$callId/peerSignals")
            Result.failure(e)
        }
    }

    suspend fun publishPeerAnswer(
        callId: String,
        peerUid: String,
        answerSdp: String,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val sorted = listOf(uid, peerUid).sorted()
            val pairId = sorted.joinToString("_")
            db.collection("calls").document(callId)
                .collection("peerSignals").document(pairId)
                .update(
                    mapOf(
                        "answerSdp" to answerSdp.take(30000),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId/peerSignals")
            Result.failure(e)
        }
    }

    suspend fun publishOfferSdp(callId: String, offerSdp: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "offerSdp" to offerSdp.take(30000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun acceptCallWithAnswer(callId: String, answerSdp: String?, videoEnabled: Boolean): Result<Unit> {
        val nextStatus = if (answerSdp.isNullOrBlank()) CallStatus.ACCEPTED else CallStatus.CONNECTING
        return transitionCallStatus(
            callId = callId,
            nextStatus = nextStatus,
            answerSdp = answerSdp,
            videoEnabled = videoEnabled,
        ).map { }
    }

    suspend fun markCallActive(callId: String): Result<CallStatus> =
        transitionCallStatus(callId = callId, nextStatus = CallStatus.ACTIVE)

    suspend fun rejectCall(callId: String): Result<CallStatus> =
        transitionCallStatus(callId = callId, nextStatus = CallStatus.REJECTED, durationSeconds = 0L)

    suspend fun cancelCall(callId: String): Result<CallStatus> =
        transitionCallStatus(callId = callId, nextStatus = CallStatus.CANCELLED, durationSeconds = 0L)

    suspend fun markCallMissed(callId: String): Result<CallStatus> =
        transitionCallStatus(callId = callId, nextStatus = CallStatus.MISSED, durationSeconds = 0L)

    suspend fun markCallFailed(callId: String, durationSeconds: Long = 0L): Result<CallStatus> =
        transitionCallStatus(callId = callId, nextStatus = CallStatus.FAILED, durationSeconds = durationSeconds)

    suspend fun updateVideoEnabled(callId: String, isCaller: Boolean, enabled: Boolean): Result<Unit> {
        return try {
            requireUserId()
            val field = if (isCaller) "callerVideoEnabled" else "calleeVideoEnabled"
            db.collection("calls").document(callId).update(
                mapOf(
                    field to enabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun sendIceCandidate(
        callId: String,
        participantIds: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("calls").document(callId)
                .collection("iceCandidates")
                .add(
                    mapOf(
                        "senderId" to uid,
                        "participantIds" to participantIds.distinct().take(32),
                        "sdpMid" to sdpMid.take(64),
                        "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 32),
                        "candidate" to candidate.take(2000),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "calls/$callId/iceCandidates")
            Result.failure(e)
        }
    }

    suspend fun transitionCallStatus(
        callId: String,
        nextStatus: CallStatus,
        durationSeconds: Long = 0L,
        answerSdp: String? = null,
        videoEnabled: Boolean? = null,
    ): Result<CallStatus> {
        return try {
            val uid = requireUserId()
            if (callId.isBlank()) {
                return Result.failure(IllegalArgumentException("معرّف المكالمة غير صالح"))
            }
            val callRef = db.collection("calls").document(callId)
            val resultingStatus = db.runTransaction { tx ->
                val snap = tx.get(callRef)
                if (!snap.exists()) {
                    throw IllegalStateException("المكالمة غير موجودة")
                }
                val participants = (snap.get("participantIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                if (uid !in participants) {
                    throw IllegalStateException("غير مصرح بتحديث هذه المكالمة")
                }
                val existingStatus = CallStatus.fromRaw(snap.getString("status"))
                if (existingStatus.isTerminal()) {
                    if (nextStatus.isTerminal()) {
                        return@runTransaction existingStatus
                    }
                    throw IllegalStateException("لا يمكن تعديل مكالمة بعد انتهائها (${existingStatus.name})")
                }
                if (!existingStatus.canTransitionTo(nextStatus)) {
                    throw IllegalStateException("انتقال غير صالح من ${existingStatus.name} إلى ${nextStatus.name}")
                }
                val existingDuration = (snap.get("durationSeconds") as? Number)?.toLong() ?: 0L
                val safeDuration = maxOf(existingDuration, durationSeconds).coerceIn(0L, 86400L)
                val updates = mutableMapOf<String, Any>(
                    "status" to nextStatus.name,
                    "durationSeconds" to safeDuration,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!answerSdp.isNullOrBlank()) {
                    updates["answerSdp"] = answerSdp.take(30000)
                }
                if (videoEnabled != null) {
                    updates["calleeVideoEnabled"] = videoEnabled
                }
                tx.update(callRef, updates)
                nextStatus
            }.await()
            Result.success(resultingStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val firestoreErr = e as? FirebaseFirestoreException
            if (nextStatus.isTerminal() && firestoreErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                val existingStatus = runCatching {
                    db.collection("calls").document(callId).get().await()
                        .getString("status")
                        ?.let { CallStatus.fromRaw(it) }
                }.getOrNull()
                if (existingStatus?.isTerminal() == true) {
                    return Result.success(existingStatus)
                }
            }
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(
        callId: String,
        status: CallStatus,
        durationSeconds: Long = 0L,
    ): Result<Unit> = transitionCallStatus(callId, status, durationSeconds).map { }
}
