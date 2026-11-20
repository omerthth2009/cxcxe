package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.StatusItem
import com.example.data.model.StatusType
import com.example.data.model.StoryPrivacy
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import kotlin.math.abs

class StatusRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")

    fun observeActiveStatuses(uid: String): Flow<List<StatusItem>> =
        db.collection("statuses")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snapshot ->
                val now = Timestamp.now()
                snapshot.toObjects(
                    StatusItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).filter { item ->
                    !item.archived && (item.expiresAt == null || item.expiresAt > now)
                }.sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "statuses")
                }
                throw error
            }

    fun observeMyStoryArchive(uid: String): Flow<List<StatusItem>> =
        db.collection("statuses")
            .whereEqualTo("authorId", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    StatusItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "statuses/archive")
                }
                throw error
            }

    suspend fun postStatus(
        authorName: String,
        type: StatusType,
        caption: String = "",
        mediaBase64: String,
        thumbnailBase64: String? = null,
        privacyMode: StoryPrivacy = StoryPrivacy.EVERYONE,
        allowedViewerIds: List<String> = emptyList(),
        excludedViewerIds: List<String> = emptyList(),
        durationHours: Int = 24,
    ): Result<Unit> {
        val cleanCaption = caption.trim().take(300)
        if (mediaBase64.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى اختيار صورة أو مقطع فيديو للقصة"))
        }
        if (mediaBase64.length > 600_000) {
            return Result.failure(IllegalArgumentException("حجم الوسائط يتجاوز الحد المسموح"))
        }
        return try {
            val uid = requireUserId()
            val colorIdx = (abs(uid.hashCode()) % 16).toLong()
            val hours = durationHours.coerceIn(1, 72)
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + hours * 60L * 60 * 1000))
            val docRef = db.collection("statuses").document()
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.ifBlank { "مستخدم وصال" }.take(60),
                "authorColorIndex" to colorIdx,
                "type" to type.name,
                "caption" to cleanCaption,
                "mediaBase64" to mediaBase64,
                "thumbnailBase64" to thumbnailBase64?.takeIf { it.isNotBlank() },
                "privacyMode" to privacyMode.name,
                "allowedViewerIds" to allowedViewerIds.distinct().take(200),
                "excludedViewerIds" to excludedViewerIds.distinct().take(200),
                "reactions" to emptyMap<String, String>(),
                "viewerIds" to listOf(uid),
                "active" to true,
                "archived" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAt" to expiresAt,
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "statuses")
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(statusId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("statuses").document(statusId)
                .update("viewerIds", FieldValue.arrayUnion(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "statuses/$statusId")
            Result.failure(e)
        }
    }

    suspend fun toggleStoryReaction(
        statusId: String,
        currentReactions: Map<String, String>,
        emoji: String,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val next = currentReactions.toMutableMap()
            if (next[uid] == emoji) next.remove(uid) else next[uid] = emoji
            db.collection("statuses").document(statusId)
                .update("reactions", next)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "statuses/$statusId")
            Result.failure(e)
        }
    }

    suspend fun updateStoryMetadata(
        statusId: String,
        caption: String,
        privacyMode: StoryPrivacy,
        allowedViewerIds: List<String>,
        excludedViewerIds: List<String>,
        archived: Boolean,
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("statuses").document(statusId).update(
                mapOf(
                    "caption" to caption.trim().take(300),
                    "privacyMode" to privacyMode.name,
                    "allowedViewerIds" to allowedViewerIds.distinct().take(200),
                    "excludedViewerIds" to excludedViewerIds.distinct().take(200),
                    "archived" to archived,
                    "active" to !archived,
                    "editedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "statuses/$statusId")
            Result.failure(e)
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("statuses").document(statusId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "statuses/$statusId")
            Result.failure(e)
        }
    }
}
