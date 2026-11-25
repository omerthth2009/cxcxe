package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.data.firestore.FirestoreProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.media.MediaCompressor
import com.example.data.model.StatusBackgroundPreset
import com.example.data.model.StatusItem
import com.example.data.model.StatusType
import com.example.data.model.StoryPrivacy
import com.example.data.work.OutboxRetryClassifier
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.Date
import kotlin.math.abs

class StatusRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
) {
    constructor(context: Context) : this(
        FirestoreProvider.getInstance(context)
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")

    fun observeActiveStatuses(uid: String): Flow<List<StatusItem>> {
        val audienceFlow = db.collection("statuses")
            .whereEqualTo("active", true)
            .whereArrayContains("audienceUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    StatusItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

        val publicFlow = db.collection("statuses")
            .whereEqualTo("active", true)
            .whereEqualTo("privacyMode", StoryPrivacy.EVERYONE.name)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    StatusItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

        return combine(audienceFlow, publicFlow) { audienceItems, publicItems ->
            val now = Timestamp.now()
            val merged = LinkedHashMap<String, StatusItem>()
            (audienceItems + publicItems).forEach { item ->
                if (item.id.isNotBlank()) {
                    merged[item.id] = item
                }
            }
            merged.values
                .filter { item ->
                    !item.archived &&
                        (item.expiresAt == null || item.expiresAt > now) &&
                        (item.authorId == uid || uid !in item.excludedViewerIds)
                }
                .sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }.catch { error ->
            if (auth.currentUser?.uid == uid) {
                handleFirestoreError(error, OperationType.LIST, "statuses")
            }
            throw error
        }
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

    suspend fun postStatusFromFile(
        authorName: String,
        type: StatusType,
        mediaFile: File,
        caption: String = "",
        thumbnailBase64: String? = null,
        privacyMode: StoryPrivacy = StoryPrivacy.CONTACTS,
        contactIds: Set<String> = emptySet(),
        blockedIds: Set<String> = emptySet(),
        allowedViewerIds: List<String> = emptyList(),
        excludedViewerIds: List<String> = emptyList(),
        durationHours: Int = 24,
        onProgress: (Float) -> Unit = {},
    ): Result<Unit> {
        if (!mediaFile.exists() || mediaFile.length() <= 0L) {
            return Result.failure(IllegalArgumentException("تعذر قراءة ملف الوسائط"))
        }
        val cleanCaption = caption.trim().take(300)
        return try {
            val uid = requireUserId()
            val docRef = db.collection("statuses").document()
            val statusId = docRef.id
            val ext = if (type == StatusType.VIDEO) "mp4" else "jpg"
            val mime = if (type == StatusType.VIDEO) "video/mp4" else "image/jpeg"
            val storagePath = "statuses/$uid/items/$statusId.$ext"
            val storageRef = storage.reference.child(storagePath)
            val metadata = StorageMetadata.Builder()
                .setContentType(mime)
                .build()

            var mediaUrl: String? = null
            var uploadedStoragePath: String? = null
            var fallbackBase64: String? = null

            if (type == StatusType.IMAGE && OutboxRetryClassifier.isUploadBucketUnavailable()) {
                fallbackBase64 = MediaCompressor.compressImageFileToBoundedBase64(mediaFile)
                if (fallbackBase64.isNullOrBlank()) {
                    throw IllegalStateException("تعذر ضغط الصورة لحفظ الحالة")
                }
            } else {
                try {
                    val uploadTask = storageRef.putFile(Uri.fromFile(mediaFile), metadata)
                    uploadTask.addOnProgressListener { snap ->
                        if (snap.totalByteCount > 0L) {
                            onProgress((snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat()).coerceIn(0f, 0.95f))
                        }
                    }
                    uploadTask.await()
                    mediaUrl = storageRef.downloadUrl.await().toString()
                    uploadedStoragePath = storagePath
                } catch (e: CancellationException) {
                    throw e
                } catch (storageErr: Exception) {
                    OutboxRetryClassifier.recordUploadFailure(storageErr)
                    if (type == StatusType.IMAGE && OutboxRetryClassifier.isStorageConfigurationOrAuthFailure(storageErr)) {
                        fallbackBase64 = MediaCompressor.compressImageFileToBoundedBase64(mediaFile)
                    }
                    if (fallbackBase64.isNullOrBlank()) {
                        throw storageErr
                    }
                }
            }
            onProgress(1f)

            val colorIdx = (abs(uid.hashCode()) % 16).toLong()
            val hours = durationHours.coerceIn(1, 72)
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + hours * 60L * 60 * 1000))
            val audienceUids = computeAudienceUids(
                authorUid = uid,
                privacyMode = privacyMode,
                contactIds = contactIds,
                blockedIds = blockedIds,
                allowedViewerIds = allowedViewerIds,
                excludedViewerIds = excludedViewerIds,
            )

            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.ifBlank { "مستخدم وصال" }.take(60),
                "authorColorIndex" to colorIdx,
                "type" to type.name,
                "caption" to cleanCaption,
                "mediaUrl" to mediaUrl,
                "storagePath" to uploadedStoragePath,
                "mediaBase64" to fallbackBase64,
                "thumbnailBase64" to thumbnailBase64?.takeIf { it.isNotBlank() },
                "privacyMode" to privacyMode.name,
                "audienceUids" to audienceUids,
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
            runCatching { mediaFile.delete() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "statuses")
            Result.failure(e)
        }
    }

    suspend fun postTextStatus(
        authorName: String,
        text: String,
        backgroundPreset: String = StatusBackgroundPreset.EMERALD.id,
        privacyMode: StoryPrivacy = StoryPrivacy.CONTACTS,
        contactIds: Set<String> = emptySet(),
        blockedIds: Set<String> = emptySet(),
        allowedViewerIds: List<String> = emptyList(),
        excludedViewerIds: List<String> = emptyList(),
        durationHours: Int = 24,
    ): Result<Unit> {
        val cleanText = text.trim().take(300)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى كتابة نص الحالة أولاً"))
        }
        return try {
            val uid = requireUserId()
            val colorIdx = (abs(uid.hashCode()) % 16).toLong()
            val hours = durationHours.coerceIn(1, 72)
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + hours * 60L * 60 * 1000))
            val docRef = db.collection("statuses").document()
            val audienceUids = computeAudienceUids(
                authorUid = uid,
                privacyMode = privacyMode,
                contactIds = contactIds,
                blockedIds = blockedIds,
                allowedViewerIds = allowedViewerIds,
                excludedViewerIds = excludedViewerIds,
            )
            val validPreset = StatusBackgroundPreset.fromId(backgroundPreset).id
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.ifBlank { "مستخدم وصال" }.take(60),
                "authorColorIndex" to colorIdx,
                "type" to StatusType.TEXT.name,
                "caption" to cleanText,
                "backgroundPreset" to validPreset,
                "privacyMode" to privacyMode.name,
                "audienceUids" to audienceUids,
                "allowedViewerIds" to allowedViewerIds.distinct().take(200),
                "excludedViewerIds" to excludedViewerIds.distinct().take(200),
                "reactions" to emptyMap<String, String>(),
                "viewerIds" to listOf(uid),
                "active" to true,
                "archived" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAt" to expiresAt,
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "statuses")
            Result.failure(e)
        }
    }

    suspend fun postStatus(
        authorName: String,
        type: StatusType,
        caption: String = "",
        mediaBase64: String,
        thumbnailBase64: String? = null,
        privacyMode: StoryPrivacy = StoryPrivacy.CONTACTS,
        contactIds: Set<String> = emptySet(),
        blockedIds: Set<String> = emptySet(),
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
            val audienceUids = computeAudienceUids(
                authorUid = uid,
                privacyMode = privacyMode,
                contactIds = contactIds,
                blockedIds = blockedIds,
                allowedViewerIds = allowedViewerIds,
                excludedViewerIds = excludedViewerIds,
            )
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.ifBlank { "مستخدم وصال" }.take(60),
                "authorColorIndex" to colorIdx,
                "type" to type.name,
                "caption" to cleanCaption,
                "mediaBase64" to mediaBase64,
                "thumbnailBase64" to thumbnailBase64?.takeIf { it.isNotBlank() },
                "privacyMode" to privacyMode.name,
                "audienceUids" to audienceUids,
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
        contactIds: Set<String> = emptySet(),
        blockedIds: Set<String> = emptySet(),
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val audienceUids = computeAudienceUids(
                authorUid = uid,
                privacyMode = privacyMode,
                contactIds = contactIds,
                blockedIds = blockedIds,
                allowedViewerIds = allowedViewerIds,
                excludedViewerIds = excludedViewerIds,
            )
            db.collection("statuses").document(statusId).update(
                mapOf(
                    "caption" to caption.trim().take(300),
                    "privacyMode" to privacyMode.name,
                    "audienceUids" to audienceUids,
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

    suspend fun syncActiveStoriesAudience(
        contactIds: Set<String>,
        blockedIds: Set<String> = emptySet(),
    ) {
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            val docs = db.collection("statuses")
                .whereEqualTo("authorId", uid)
                .whereEqualTo("active", true)
                .get()
                .await()
            if (docs.isEmpty) return
            val batch = db.batch()
            var updatedAny = false
            docs.documents.forEach { snap ->
                val item = snap.toObject(StatusItem::class.java) ?: return@forEach
                val nextAudience = computeAudienceUids(
                    authorUid = uid,
                    privacyMode = item.resolvedPrivacy(),
                    contactIds = contactIds,
                    blockedIds = blockedIds,
                    allowedViewerIds = item.allowedViewerIds,
                    excludedViewerIds = item.excludedViewerIds,
                )
                if (nextAudience != item.audienceUids) {
                    batch.update(snap.reference, "audienceUids", nextAudience)
                    updatedAny = true
                }
            }
            if (updatedAny) batch.commit().await()
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        return try {
            requireUserId()
            val docRef = db.collection("statuses").document(statusId)
            val storagePath = runCatching { docRef.get().await().getString("storagePath") }.getOrNull()
            if (!storagePath.isNullOrBlank()) {
                runCatching { storage.reference.child(storagePath).delete().await() }
            }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "statuses/$statusId")
            Result.failure(e)
        }
    }

    companion object {
        fun computeAudienceUids(
            authorUid: String,
            privacyMode: StoryPrivacy,
            contactIds: Set<String>,
            blockedIds: Set<String>,
            allowedViewerIds: List<String>,
            excludedViewerIds: List<String>,
        ): List<String> {
            val excluded = excludedViewerIds.toSet() + blockedIds
            val permitted = when (privacyMode) {
                StoryPrivacy.EVERYONE -> contactIds - blockedIds
                StoryPrivacy.CONTACTS -> contactIds - excluded
                StoryPrivacy.EXCLUDE -> contactIds - excluded
                StoryPrivacy.CUSTOM -> allowedViewerIds.toSet() - blockedIds
            }
            return (listOf(authorUid) + permitted.filter { it.isNotBlank() && it != authorUid })
                .distinct()
                .take(200)
        }
    }
}
