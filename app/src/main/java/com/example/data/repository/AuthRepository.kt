package com.example.data.repository

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AppNotification
import com.example.data.model.AppNotificationType
import com.example.data.model.BackupRecord
import com.example.data.model.BookmarkedMessage
import com.example.data.model.CustomFolder
import com.example.data.model.Message
import com.example.data.model.PrivateUser
import com.example.data.model.SessionRecord
import com.example.data.model.StoryPrivacy
import com.example.data.model.VisibilityLevel
import com.google.firebase.Timestamp
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class AuthRepository(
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

    fun observePrivateProfile(uid: String): Flow<PrivateUser?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(
                    PrivateUser::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    fun observeBackups(uid: String): Flow<List<BackupRecord>> =
        db.collection("users").document(uid).collection("backups")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    BackupRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "users/$uid/backups")
                }
                throw error
            }

    fun observeSessions(uid: String): Flow<List<SessionRecord>> =
        db.collection("users").document(uid).collection("sessions")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    SessionRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.lastActiveAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "users/$uid/sessions")
                }
                throw error
            }

    fun observeBookmarks(uid: String): Flow<List<BookmarkedMessage>> =
        db.collection("users").document(uid).collection("bookmarks")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    BookmarkedMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "users/$uid/bookmarks")
                }
                throw error
            }

    fun observeUserNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("users").document(uid).collection("notifications")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AppNotification::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "users/$uid/notifications")
                }
                throw error
            }

    suspend fun ensureUserProfileSynced(firebaseUser: FirebaseUser): Result<Unit> {
        val uid = firebaseUser.uid
        val privatePath = "users/$uid"
        val directoryPath = "directory/$uid"
        return try {
            val rawName = firebaseUser.displayName?.trim()?.takeIf { it.isNotEmpty() }
                ?: firebaseUser.email?.substringBefore("@")?.takeIf { it.isNotEmpty() }
                ?: "مستخدم وصال"
            val safeName = rawName.take(60)
            val safeSearchName = safeName.lowercase().take(60)
            val safeEmail = firebaseUser.email?.trim()?.take(254)
            val safePhoto = firebaseUser.photoUrl?.toString()?.take(500)
            val colorIdx = (abs(uid.hashCode()) % 16).toLong()
            val defaultUsername = (firebaseUser.email?.substringBefore("@") ?: safeName)
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "")
                .ifBlank { "wesal_${uid.take(6).lowercase()}" }
                .take(28)

            val privateRef = db.collection("users").document(uid)
            val existingPrivate = privateRef.get().await()
            var showOnline = true
            var showPhoto = true
            var resolvedUsername = defaultUsername
            if (!existingPrivate.exists()) {
                val payload = mapOf(
                    "uid" to uid,
                    "displayName" to safeName,
                    "username" to defaultUsername,
                    "email" to safeEmail,
                    "about" to "متاح على وصال",
                    "photoUrl" to safePhoto,
                    "pinnedChatIds" to emptyList<String>(),
                    "archivedChatIds" to emptyList<String>(),
                    "mutedChatIds" to emptyList<String>(),
                    "blockedUserIds" to emptyList<String>(),
                    "mutedStoryAuthorIds" to emptyList<String>(),
                    "customFolders" to emptyList<String>(),
                    "lastSeenPrivacy" to "EVERYONE",
                    "profilePhotoPrivacy" to "EVERYONE",
                    "storyPrivacyDefault" to "EVERYONE",
                    "storyExcludedIds" to emptyList<String>(),
                    "readReceiptsEnabled" to true,
                    "wallpaperPreset" to "AURORA_LAVENDER",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                privateRef.set(payload).await()
            } else {
                val obj = existingPrivate.toObject(PrivateUser::class.java)
                showOnline = obj?.lastSeenPrivacy != "NOBODY"
                showPhoto = obj?.profilePhotoPrivacy != "NOBODY"
                resolvedUsername = obj?.username?.takeIf { it.isNotBlank() } ?: defaultUsername
                val updates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeEmail != null) updates["email"] = safeEmail
                if (safePhoto != null) updates["photoUrl"] = safePhoto
                if (obj?.username.isNullOrBlank()) updates["username"] = defaultUsername
                privateRef.update(updates).await()
            }

            val dirRef = db.collection("directory").document(uid)
            val existingDir = dirRef.get().await()
            if (!existingDir.exists()) {
                val dirPayload = mapOf(
                    "uid" to uid,
                    "displayName" to safeName,
                    "searchName" to safeSearchName,
                    "username" to resolvedUsername,
                    "searchUsername" to resolvedUsername.lowercase(),
                    "about" to "متاح على وصال",
                    "avatarColorIndex" to colorIdx,
                    "photoUrl" to safePhoto,
                    "online" to showOnline,
                    "discoverable" to true,
                    "showOnlineStatus" to showOnline,
                    "showPhoto" to showPhoto,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                dirRef.set(dirPayload).await()
            } else {
                val dirUpdates = mutableMapOf<String, Any>(
                    "online" to showOnline,
                    "showOnlineStatus" to showOnline,
                    "showPhoto" to showPhoto,
                    "username" to resolvedUsername,
                    "searchUsername" to resolvedUsername.lowercase(),
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (safePhoto != null) dirUpdates["photoUrl"] = safePhoto
                dirRef.update(dirUpdates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$privatePath & $directoryPath")
            Result.failure(e)
        }
    }

    suspend fun registerDeviceSession(sessionId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid/sessions/$sessionId"
        return try {
            val deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".trim().take(80)
            val platform = "Android ${Build.VERSION.RELEASE ?: "OS"}".take(40)
            val ref = db.collection("users").document(uid).collection("sessions").document(sessionId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "deviceName" to deviceName.ifBlank { "جهاز Android" },
                        "platform" to platform,
                        "appVersion" to "2.0",
                        "currentSession" to true,
                        "revoked" to false,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "deviceName" to deviceName.ifBlank { "جهاز Android" },
                        "appVersion" to "2.0",
                        "currentSession" to true,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeDeviceSession(sessionId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("sessions").document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/sessions/$sessionId")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        about: String,
        username: String = "",
        photoBase64: String? = null,
        clearPhoto: Boolean = false,
    ): Result<Unit> {
        val cleanName = displayName.trim().take(60)
        val cleanAbout = about.trim().take(140)
        val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9_]"), "").take(32)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("الاسم لا يمكن أن يكون فارغاً"))
        }
        return try {
            val uid = requireUserId()
            val userUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "about" to cleanAbout,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanUsername.isNotEmpty()) userUpdates["username"] = cleanUsername
            if (clearPhoto) {
                userUpdates["photoBase64"] = ""
            } else if (!photoBase64.isNullOrBlank()) {
                userUpdates["photoBase64"] = photoBase64.take(180_000)
            }
            db.collection("users").document(uid).update(userUpdates).await()

            val dirUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "searchName" to cleanName.lowercase().take(60),
                "about" to cleanAbout,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanUsername.isNotEmpty()) {
                dirUpdates["username"] = cleanUsername
                dirUpdates["searchUsername"] = cleanUsername
            }
            if (clearPhoto) {
                dirUpdates["photoBase64"] = ""
            } else if (!photoBase64.isNullOrBlank()) {
                dirUpdates["photoBase64"] = photoBase64.take(180_000)
            }
            db.collection("directory").document(uid).update(dirUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(message: Message, chatTitle: String): Result<Boolean> {
        if (message.id.isBlank() || message.chatId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرف الرسالة غير صالح"))
        }
        val bookmarkId = "${message.chatId}_${message.id}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("bookmarks").document(bookmarkId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.delete().await()
                Result.success(false)
            } else {
                val preview = when {
                    message.text.isNotBlank() -> message.text.take(380)
                    !message.fileName.isNullOrBlank() -> "📎 ${message.fileName}"
                    !message.pollQuestion.isNullOrBlank() -> "📊 ${message.pollQuestion}"
                    else -> message.type
                }
                docRef.set(
                    mapOf(
                        "messageId" to message.id.take(128),
                        "chatId" to message.chatId.take(128),
                        "chatTitle" to chatTitle.ifBlank { "محادثة وصال" }.take(80),
                        "senderId" to message.senderId.take(128),
                        "senderName" to message.senderName.ifBlank { "مستخدم وصال" }.take(60),
                        "type" to message.resolvedType().name,
                        "previewText" to preview,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/bookmarks/$bookmarkId")
            Result.failure(e)
        }
    }

    suspend fun removeBookmark(bookmarkId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("bookmarks").document(bookmarkId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/bookmarks/$bookmarkId")
            Result.failure(e)
        }
    }

    suspend fun recordNotification(
        notificationId: String,
        type: AppNotificationType,
        title: String,
        body: String,
        chatId: String = "",
        messageId: String = "",
        peerId: String = "",
        statusId: String = "",
    ): Result<Unit> {
        val safeId = notificationId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
            .ifBlank { "notif_${System.currentTimeMillis()}" }
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notifications").document(safeId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "type" to type.name,
                    "title" to title.ifBlank { "وصال" }.take(80),
                    "body" to body.take(240),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                if (chatId.isNotBlank()) payload["chatId"] = chatId.take(128)
                if (messageId.isNotBlank()) payload["messageId"] = messageId.take(128)
                if (peerId.isNotBlank()) payload["peerId"] = peerId.take(128)
                if (statusId.isNotBlank()) payload["statusId"] = statusId.take(128)
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun markUserNotificationRead(notificationId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("notifications")
                .document(notificationId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun updatePrivacySettings(
        lastSeenPrivacy: VisibilityLevel,
        profilePhotoPrivacy: VisibilityLevel,
        storyPrivacyDefault: StoryPrivacy,
        readReceiptsEnabled: Boolean,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "lastSeenPrivacy" to lastSeenPrivacy.name,
                    "profilePhotoPrivacy" to profilePhotoPrivacy.name,
                    "storyPrivacyDefault" to storyPrivacyDefault.name,
                    "readReceiptsEnabled" to readReceiptsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            val showOnline = lastSeenPrivacy != VisibilityLevel.NOBODY
            val showPhoto = profilePhotoPrivacy != VisibilityLevel.NOBODY
            db.collection("directory").document(uid).update(
                mapOf(
                    "online" to showOnline,
                    "showOnlineStatus" to showOnline,
                    "showPhoto" to showPhoto,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun saveCustomFolders(folders: List<CustomFolder>): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "customFolders" to folders.take(20).map { it.encode() },
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun updateChatPreferenceList(
        fieldName: String,
        targetId: String,
        currentList: List<String>,
    ): Result<Boolean> {
        if (targetId.isBlank()) return Result.success(false)
        return try {
            val uid = requireUserId()
            val exists = targetId in currentList
            val nextList = if (exists) {
                currentList.filterNot { it == targetId }
            } else {
                (currentList + targetId).distinct().take(100)
            }
            db.collection("users").document(uid).update(
                mapOf(
                    fieldName to nextList,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(!exists)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun setCloudWallpaperPreset(presetName: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "wallpaperPreset" to presetName.take(32),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun createCloudBackup(
        profile: PrivateUser?,
        chatCount: Int,
        estimatedMessageCount: Int,
        storyCount: Int,
    ): Result<BackupRecord> {
        return try {
            val uid = requireUserId()
            val user = auth.currentUser
            val safeDisplayName = profile?.displayName?.ifBlank { user?.displayName ?: "مستخدم وصال" } ?: "مستخدم وصال"
            val email = profile?.email ?: user?.email ?: ""
            val folders = profile?.customFolders ?: emptyList()

            val snapshotJson = JSONObject().apply {
                put("displayName", safeDisplayName)
                put("username", profile?.username ?: "")
                put("about", profile?.about ?: "")
                put("wallpaperPreset", profile?.wallpaperPreset ?: "AURORA_LAVENDER")
                put("lastSeenPrivacy", profile?.lastSeenPrivacy ?: "EVERYONE")
                put("profilePhotoPrivacy", profile?.profilePhotoPrivacy ?: "EVERYONE")
                put("storyPrivacyDefault", profile?.storyPrivacyDefault ?: "EVERYONE")
                put("readReceiptsEnabled", profile?.readReceiptsEnabled ?: true)
                put("pinnedChatIds", JSONArray(profile?.pinnedChatIds ?: emptyList<String>()))
                put("archivedChatIds", JSONArray(profile?.archivedChatIds ?: emptyList<String>()))
                put("mutedChatIds", JSONArray(profile?.mutedChatIds ?: emptyList<String>()))
                put("customFolders", JSONArray(folders))
            }.toString().take(180_000)

            val docRef = db.collection("users").document(uid).collection("backups").document()
            val payload = mapOf(
                "accountEmail" to email.take(254),
                "displayName" to safeDisplayName.take(60),
                "chatCount" to chatCount.toLong().coerceAtLeast(0L),
                "messageCount" to estimatedMessageCount.toLong().coerceAtLeast(0L),
                "storyCount" to storyCount.toLong().coerceAtLeast(0L),
                "folderCount" to folders.size.toLong(),
                "wallpaperPreset" to (profile?.wallpaperPreset ?: "AURORA_LAVENDER").take(32),
                "snapshotSummary" to snapshotJson,
                "status" to "COMPLETED",
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            val saved = docRef.get().await().toObject(
                BackupRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: BackupRecord(id = docRef.id, displayName = safeDisplayName, chatCount = chatCount.toLong())
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/backups")
            Result.failure(e)
        }
    }

    suspend fun restoreCloudBackup(backup: BackupRecord): Result<Unit> {
        return try {
            val uid = requireUserId()
            val obj = JSONObject(backup.snapshotSummary.ifBlank { "{}" })
            fun jsonToList(key: String): List<String> {
                val arr = obj.optJSONArray(key) ?: return emptyList()
                return List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
            }

            val updates = mutableMapOf<String, Any>(
                "wallpaperPreset" to obj.optString("wallpaperPreset", backup.wallpaperPreset).take(32),
                "lastSeenPrivacy" to obj.optString("lastSeenPrivacy", "EVERYONE"),
                "profilePhotoPrivacy" to obj.optString("profilePhotoPrivacy", "EVERYONE"),
                "storyPrivacyDefault" to obj.optString("storyPrivacyDefault", "EVERYONE"),
                "readReceiptsEnabled" to obj.optBoolean("readReceiptsEnabled", true),
                "pinnedChatIds" to jsonToList("pinnedChatIds").take(100),
                "archivedChatIds" to jsonToList("archivedChatIds").take(100),
                "mutedChatIds" to jsonToList("mutedChatIds").take(100),
                "customFolders" to jsonToList("customFolders").take(20),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val about = obj.optString("about", "")
            if (about.isNotBlank()) updates["about"] = about.take(140)
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun deleteCloudBackup(backupId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("backups").document(backupId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/backups/$backupId")
            Result.failure(e)
        }
    }

    suspend fun submitReport(targetId: String, targetType: String, reason: String): Result<Unit> {
        val cleanReason = reason.trim().take(400)
        if (cleanReason.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى كتابة سبب البلاغ"))
        }
        return try {
            val uid = requireUserId()
            db.collection("reports").document().set(
                mapOf(
                    "reporterId" to uid,
                    "targetId" to targetId.take(128),
                    "targetType" to targetType,
                    "reason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports")
            Result.failure(e)
        }
    }

    suspend fun updateOnlinePresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            db.collection("directory").document(uid).update(
                mapOf(
                    "online" to online,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "directory/$uid")
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(credentialManager: CredentialManager): Result<Unit> {
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("لا يوجد حساب مسجل"))
            val uid = user.uid
            // Clean backups, sessions, bookmarks, notifications then user docs
            runCatching {
                val backups = db.collection("users").document(uid).collection("backups").get().await()
                backups.documents.forEach { it.reference.delete().await() }
                val sessions = db.collection("users").document(uid).collection("sessions").get().await()
                sessions.documents.forEach { it.reference.delete().await() }
                val bookmarks = db.collection("users").document(uid).collection("bookmarks").get().await()
                bookmarks.documents.forEach { it.reference.delete().await() }
                val notifications = db.collection("users").document(uid).collection("notifications").get().await()
                notifications.documents.forEach { it.reference.delete().await() }
                db.collection("users").document(uid).delete().await()
                db.collection("directory").document(uid).delete().await()
            }
            user.delete().await()
            runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signOut(credentialManager: CredentialManager) {
        withContext(NonCancellable) {
            try {
                updateOnlinePresence(false)
            } catch (_: Exception) {
            }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }
}
