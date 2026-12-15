package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.data.backup.BackupPayloadCodec
import com.example.data.firestore.FirestoreProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.firestore.isPermissionDeniedFirestoreError
import com.example.data.firestore.observeSnapshotsOnBackground
import com.example.data.firestore.shareWhileSubscribedResult
import com.example.data.firestore.unwrapResultFlow
import com.example.data.media.MediaCompressor
import com.example.data.model.AppNotification
import com.example.data.model.AppNotificationType
import com.example.data.model.AvatarFramePreset
import com.example.data.model.BackupAppearancePrefs
import com.example.data.model.BackupChunkRecord
import com.example.data.model.BackupRecord
import com.example.data.model.BookmarkedMessage
import com.example.data.model.CallRecord
import com.example.data.model.Chat
import com.example.data.model.ContactRecord
import com.example.data.model.ContactRequest
import com.example.data.model.ContactRequestStatus
import com.example.data.model.CustomFolder
import com.example.data.model.DirectoryUser
import com.example.data.model.EmailPolicy
import com.example.data.model.Message
import com.example.data.model.PresenceStatus
import com.example.data.model.PrivateUser
import com.example.data.model.ProfileBadgePreset
import com.example.data.model.RestoredArchiveMessage
import com.example.data.model.RestoreMergeSummary
import com.example.data.model.SessionRecord
import com.example.data.model.StoryPrivacy
import com.example.data.model.UsernameAvailability
import com.example.data.model.UsernamePolicy
import com.example.data.model.UsernameValidationResult
import com.example.data.model.VisibilityLevel
import com.example.data.preferences.ThemePreferencesRepository
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.messaging.FirebaseMessaging
import com.example.data.media.SupabaseStorageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.Date
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

data class UploadedAvatarResult(
    val downloadUrl: String,
    val storagePath: String,
    val previewBase64: String?,
    val isInlineFallback: Boolean = false,
)

open class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val storageRepository: SupabaseStorageRepository = SupabaseStorageRepository.getInstance(),
) {
    constructor(context: Context) : this(
        FirestoreProvider.getInstance(context)
    )

    private val repoCacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var cachedSessionUid: String? = null
    private val sharedProfileFlows = ConcurrentHashMap<String, SharedFlow<Result<PrivateUser?>>>()
    private val sharedBookmarksFlows = ConcurrentHashMap<String, SharedFlow<Result<List<BookmarkedMessage>>>>()
    private val sharedContactsFlows = ConcurrentHashMap<String, SharedFlow<Result<List<ContactRecord>>>>()
    private val sharedIncomingRequestsFlows = ConcurrentHashMap<String, SharedFlow<Result<List<ContactRequest>>>>()
    private val sharedOutgoingRequestsFlows = ConcurrentHashMap<String, SharedFlow<Result<List<ContactRequest>>>>()

    private fun ensureCacheScopeForUid(uid: String) {
        if (uid.isBlank()) return
        if (cachedSessionUid != uid) {
            synchronized(this) {
                if (cachedSessionUid != uid) {
                    clearSessionCaches()
                    cachedSessionUid = uid
                }
            }
        }
    }

    fun clearSessionCaches() {
        cachedSessionUid = null
        sharedProfileFlows.clear()
        sharedBookmarksFlows.clear()
        sharedContactsFlows.clear()
        sharedIncomingRequestsFlows.clear()
        sharedOutgoingRequestsFlows.clear()
        repoCacheScope.coroutineContext.cancelChildren()
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")

    open fun observePrivateProfile(uid: String): Flow<PrivateUser?> {
        if (uid.isBlank()) return flowOf(null)
        ensureCacheScopeForUid(uid)
        val shared = sharedProfileFlows.computeIfAbsent(uid) {
            db.collection("users").document(uid)
                .observeSnapshotsOnBackground { snapshot ->
                    snapshot.toObject(
                        PrivateUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.GET, "users/$uid")
                    }
                    throw error
                }
                .shareWhileSubscribedResult(
                    scope = repoCacheScope,
                    onErrorEvict = { sharedProfileFlows.remove(uid) },
                )
        }
        return shared.unwrapResultFlow()
    }

    fun observeBackups(uid: String): Flow<List<BackupRecord>> {
        if (uid.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return db.collection("users").document(uid).collection("backups")
            .observeSnapshotsOnBackground { snapshot ->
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
    }

    fun observeSessions(uid: String): Flow<List<SessionRecord>> {
        if (uid.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return db.collection("users").document(uid).collection("sessions")
            .observeSnapshotsOnBackground { snapshot ->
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
    }

    fun observeBookmarks(uid: String): Flow<List<BookmarkedMessage>> {
        if (uid.isBlank()) return flowOf(emptyList())
        ensureCacheScopeForUid(uid)
        val shared = sharedBookmarksFlows.computeIfAbsent(uid) {
            db.collection("users").document(uid).collection("bookmarks")
                .observeSnapshotsOnBackground { snapshot ->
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
                .shareWhileSubscribedResult(
                    scope = repoCacheScope,
                    onErrorEvict = { sharedBookmarksFlows.remove(uid) },
                )
        }
        return shared.unwrapResultFlow()
    }

    fun observeUserNotifications(uid: String): Flow<List<AppNotification>> {
        if (uid.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return db.collection("users").document(uid).collection("notifications")
            .observeSnapshotsOnBackground { snapshot ->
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
    }

    fun observeRestoredMessages(uid: String): Flow<List<RestoredArchiveMessage>> {
        if (uid.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return db.collection("users").document(uid).collection("restoredMessages")
            .observeSnapshotsOnBackground { snapshot ->
                snapshot.toObjects(
                    RestoredArchiveMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "users/$uid/restoredMessages")
                }
                throw error
            }
    }

    open fun observeRestoredMessagesForChat(uid: String, chatId: String): Flow<List<Message>> {
        if (uid.isBlank() || chatId.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return db.collection("users").document(uid).collection("restoredMessages")
            .whereEqualTo("chatId", chatId)
            .observeSnapshotsOnBackground { snapshot ->
                snapshot.toObjects(
                    RestoredArchiveMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { doc ->
                    val tsMillis = doc.sentAtMillis.takeIf { it > 0L }
                        ?: doc.createdAt?.toDate()?.time
                        ?: 0L
                    Message(
                        id = "restored_${doc.id}",
                        messageId = doc.originalMessageId.ifBlank { doc.id },
                        chatId = doc.chatId,
                        senderId = doc.senderId,
                        senderName = doc.senderName.ifBlank { "مستخدم وصال" },
                        participantIds = listOf(uid, doc.senderId).filter { it.isNotBlank() }.distinct(),
                        type = doc.type,
                        text = doc.text,
                        mediaUrl = doc.mediaUrl,
                        fileName = doc.fileName,
                        deliveredTo = listOf(uid),
                        readBy = listOf(uid),
                        createdAt = Timestamp(Date(tsMillis)),
                    )
                }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "users/$uid/restoredMessages")
                }
                emit(emptyList())
            }
    }

    suspend fun ensureUserProfileSynced(firebaseUser: FirebaseUser): Result<Unit> {
        val uid = firebaseUser.uid
        val privatePath = "users/$uid"
        val directoryPath = "directory/$uid"
        var currentOp = OperationType.GET
        var currentPath = privatePath
        return try {
            val rawName = firebaseUser.displayName?.trim()?.takeIf { it.isNotEmpty() }
                ?: firebaseUser.email?.substringBefore("@")?.trim()?.takeIf { it.isNotEmpty() }
                ?: "مستخدم وصال"
            val safeName = rawName.take(60)
            val safeEmail = firebaseUser.email?.trim()?.take(254)
            val safePhoto = firebaseUser.photoUrl?.toString()?.take(500)
            val colorIdx = (abs(uid.hashCode()) % 16).toLong()

            val privateRef = db.collection("users").document(uid)
            val dirRef = db.collection("directory").document(uid)
            val (existingPrivate, existingDir) = coroutineScope {
                val privDeferred = async {
                    try {
                        FirestoreProvider.getDocumentServerFirst(privateRef, timeoutMs = 10_000L)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        currentOp = OperationType.GET
                        currentPath = privatePath
                        throw e
                    }
                }
                val dirDeferred = async {
                    try {
                        FirestoreProvider.getDocumentServerFirst(dirRef, timeoutMs = 8_000L)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        currentOp = OperationType.GET
                        currentPath = directoryPath
                        throw e
                    }
                }
                privDeferred.await() to dirDeferred.await()
            }
            if (existingPrivate == null) {
                return Result.failure(IllegalStateException("تعذر الوصول للخادم لتجهيز الحساب، تحقق من الاتصال بالإنترنت ثم حاول مجدداً"))
            }
            if (existingDir == null) {
                return Result.failure(IllegalStateException("تعذر مزامنة دليل الحساب، تحقق من الاتصال بالإنترنت ثم حاول مجدداً"))
            }

            var showOnline = true
            var showPhoto = true
            var existingUsername: String? = null
            var existingNormalized: String? = null
            var existingObj: PrivateUser? = null
            var resolvedPresence = PresenceStatus.AVAILABLE

            if (!existingPrivate.exists()) {
                currentOp = OperationType.CREATE
                currentPath = privatePath
                val payload = mutableMapOf<String, Any?>(
                    "uid" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "about" to "متاح على وصال",
                    "photoUrl" to safePhoto,
                    "pinnedChatIds" to emptyList<String>(),
                    "archivedChatIds" to emptyList<String>(),
                    "mutedChatIds" to emptyList<String>(),
                    "blockedUserIds" to emptyList<String>(),
                    "savedContactIds" to emptyList<String>(),
                    "recentDiscoveredIds" to emptyList<String>(),
                    "mutedStoryAuthorIds" to emptyList<String>(),
                    "customFolders" to emptyList<String>(),
                    "lastSeenPrivacy" to "EVERYONE",
                    "profilePhotoPrivacy" to "EVERYONE",
                    "storyPrivacyDefault" to "CONTACTS",
                    "storyExcludedIds" to emptyList<String>(),
                    "readReceiptsEnabled" to true,
                    "wallpaperPreset" to "AURORA_LAVENDER",
                    "onlineStatus" to "ONLINE",
                    "presenceStatus" to PresenceStatus.AVAILABLE.name,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                privateRef.set(payload.filterValues { it != null }).await()
            } else {
                val obj = existingPrivate.toObject(PrivateUser::class.java)
                existingObj = obj
                showOnline = obj?.lastSeenPrivacy != "NOBODY"
                showPhoto = obj?.profilePhotoPrivacy != "NOBODY"
                resolvedPresence = obj?.resolvedPresenceStatus() ?: PresenceStatus.AVAILABLE
                val preservedOnlineStatus = if (!showOnline) {
                    "OFFLINE"
                } else if (resolvedPresence == PresenceStatus.AVAILABLE && obj?.onlineStatus == "ONLINE") {
                    "ONLINE"
                } else {
                    resolvedPresence.name
                }
                existingUsername = obj?.username?.trim()?.takeIf { it.isNotEmpty() }
                existingNormalized = obj?.normalizedUsername?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
                    ?: existingUsername?.lowercase()
                val updates = mutableMapOf<String, Any>(
                    "onlineStatus" to preservedOnlineStatus,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (existingPrivate.getString("displayName").isNullOrBlank()) {
                    updates["displayName"] = safeName
                }
                if (existingPrivate.get("about") !is String) {
                    updates["about"] = "متاح على وصال"
                }
                if (obj?.email.isNullOrBlank() && safeEmail != null) {
                    updates["email"] = safeEmail
                }
                val hasExplicitPhotoUrlField = existingPrivate.contains("photoUrl")
                if (safePhoto != null && !hasExplicitPhotoUrlField && obj?.photoBase64.isNullOrBlank()) {
                    updates["photoUrl"] = safePhoto
                }
                if (existingUsername != null &&
                    existingNormalized != null &&
                    obj?.normalizedUsername.isNullOrBlank() &&
                    UsernamePolicy.validate(existingUsername) is UsernameValidationResult.Valid
                ) {
                    currentOp = OperationType.GET
                    currentPath = "usernames/$existingNormalized"
                    val usernameSnap = FirestoreProvider.getDocumentServerFirst(
                        db.collection("usernames").document(existingNormalized),
                        timeoutMs = 5_000L,
                    )
                    if (usernameSnap != null && usernameSnap.exists() && usernameSnap.getString("uid") == uid) {
                        updates["normalizedUsername"] = existingNormalized
                    }
                }
                currentOp = OperationType.UPDATE
                currentPath = privatePath
                privateRef.update(updates).await()
            }

            val validatedUsername = existingUsername?.let { UsernamePolicy.validate(it) as? UsernameValidationResult.Valid }
            val usernameOwnedInRegistry = if (validatedUsername != null) {
                val existingDirNorm = existingDir.getString("normalizedUsername")
                if (existingDir.exists() && existingDirNorm == validatedUsername.normalizedUsername) {
                    true
                } else {
                    currentOp = OperationType.GET
                    currentPath = "usernames/${validatedUsername.normalizedUsername}"
                    val usernameSnap = FirestoreProvider.getDocumentServerFirst(
                        db.collection("usernames").document(validatedUsername.normalizedUsername),
                        timeoutMs = 5_000L,
                    )
                    usernameSnap != null && usernameSnap.exists() && usernameSnap.getString("uid") == uid
                }
            } else {
                false
            }
            val canAttachClaimedUsername = validatedUsername != null && usernameOwnedInRegistry
            val resolvedProfileName = (existingObj?.displayName?.trim()?.takeIf { it.isNotEmpty() } ?: safeName).take(60)
            val resolvedSearchName = resolvedProfileName.lowercase().ifBlank { "user" }.take(60)
            val resolvedAbout = (existingObj?.about?.trim()?.takeIf { it.isNotEmpty() } ?: "متاح على وصال").take(140)
            val resolvedPhotoBase64 = existingObj?.photoBase64?.takeIf { it.isNotBlank() }
            val resolvedPhotoUrl = existingObj?.photoUrl?.takeIf { it.isNotBlank() }
                ?: safePhoto?.takeIf { !existingPrivate.contains("photoUrl") && resolvedPhotoBase64 == null }
            val resolvedDirOnline = showOnline && resolvedPresence.showsOnlineDot

            if (!existingDir.exists()) {
                currentOp = OperationType.CREATE
                currentPath = directoryPath
                val dirPayload = mutableMapOf<String, Any?>(
                    "uid" to uid,
                    "displayName" to resolvedProfileName,
                    "searchName" to resolvedSearchName,
                    "about" to resolvedAbout,
                    "avatarColorIndex" to colorIdx,
                    "photoUrl" to resolvedPhotoUrl,
                    "photoBase64" to resolvedPhotoBase64,
                    "profileTheme" to existingObj?.profileTheme?.takeIf { it.isNotBlank() },
                    "profileBadge" to existingObj?.profileBadge?.takeIf { it.isNotBlank() },
                    "avatarFrame" to existingObj?.avatarFrame?.takeIf { it.isNotBlank() },
                    "profileLinks" to existingObj?.profileLinks?.takeIf { it.isNotEmpty() },
                    "online" to resolvedDirOnline,
                    "presenceStatus" to resolvedPresence.name,
                    "discoverable" to true,
                    "showOnlineStatus" to showOnline,
                    "showPhoto" to showPhoto,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (canAttachClaimedUsername && validatedUsername != null) {
                    dirPayload["username"] = validatedUsername.username
                    dirPayload["normalizedUsername"] = validatedUsername.normalizedUsername
                    dirPayload["searchUsername"] = validatedUsername.normalizedUsername
                }
                dirRef.set(dirPayload.filterValues { it != null }).await()
            } else {
                currentOp = OperationType.UPDATE
                currentPath = directoryPath
                val resolvedDirName = (
                    existingDir.getString("displayName")?.trim()?.takeIf { it.isNotEmpty() }
                        ?: existingPrivate.getString("displayName")?.trim()?.takeIf { it.isNotEmpty() }
                        ?: safeName
                    ).take(60)
                val dirUpdates = mutableMapOf<String, Any>(
                    "online" to resolvedDirOnline,
                    "showOnlineStatus" to showOnline,
                    "showPhoto" to showPhoto,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (existingDir.get("about") !is String) {
                    dirUpdates["about"] = resolvedAbout
                }
                if (existingDir.getLong("avatarColorIndex") == null) {
                    dirUpdates["avatarColorIndex"] = colorIdx
                }
                if (existingDir.getString("displayName").isNullOrBlank()) {
                    dirUpdates["displayName"] = resolvedDirName
                    dirUpdates["searchName"] = resolvedDirName.lowercase().ifBlank { "user" }.take(60)
                } else if (existingDir.getString("searchName").isNullOrBlank()) {
                    dirUpdates["searchName"] = resolvedDirName.lowercase().ifBlank { "user" }.take(60)
                }
                if (!existingDir.contains("discoverable")) {
                    dirUpdates["discoverable"] = true
                }
                if (canAttachClaimedUsername && validatedUsername != null) {
                    val dirNorm = existingDir.getString("normalizedUsername")
                    val dirUser = existingDir.getString("username")
                    if (dirNorm != validatedUsername.normalizedUsername ||
                        dirUser != validatedUsername.username ||
                        existingDir.getString("searchUsername").isNullOrBlank()
                    ) {
                        dirUpdates["username"] = validatedUsername.username
                        dirUpdates["normalizedUsername"] = validatedUsername.normalizedUsername
                        dirUpdates["searchUsername"] = validatedUsername.normalizedUsername
                    }
                }
                if (resolvedPhotoUrl != null &&
                    !existingDir.contains("photoUrl") &&
                    existingDir.getString("photoBase64").isNullOrBlank()
                ) {
                    dirUpdates["photoUrl"] = resolvedPhotoUrl
                }
                dirRef.update(dirUpdates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, currentOp, currentPath)
            Result.failure(e)
        }
    }

    private suspend fun ensureProfileDocsReadyForUpdate(uid: String) {
        val userRef = db.collection("users").document(uid)
        val dirRef = db.collection("directory").document(uid)
        val userCached = runCatching { userRef.get(Source.CACHE).await() }.getOrNull()?.exists() == true
        val dirCached = runCatching { dirRef.get(Source.CACHE).await() }.getOrNull()?.exists() == true
        if (userCached && dirCached) return

        val (userExists, dirExists) = coroutineScope {
            val uDef = async {
                userCached || (FirestoreProvider.getDocumentServerFirst(userRef, timeoutMs = 2_500L)?.exists() == true)
            }
            val dDef = async {
                dirCached || (FirestoreProvider.getDocumentServerFirst(dirRef, timeoutMs = 2_500L)?.exists() == true)
            }
            uDef.await() to dDef.await()
        }
        if (!userExists || !dirExists) {
            val currentUser = auth.currentUser
                ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")
            ensureUserProfileSynced(currentUser).getOrThrow()
        }
    }

    open suspend fun recoverProfileForUid(expectedUid: String): Result<Unit> {
        if (expectedUid.isBlank()) {
            return Result.failure(IllegalArgumentException("معرّف المستخدم غير صالح."))
        }
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً."))
        if (currentUser.uid != expectedUid) {
            return Result.failure(IllegalStateException("تعارض في هوية المستخدم؛ يرجى إعادة تسجيل الدخول بحساب Google."))
        }
        return ensureUserProfileSynced(currentUser)
    }

    suspend fun checkUsernameAvailability(rawUsername: String): UsernameAvailability {
        val validation = UsernamePolicy.validate(rawUsername)
        if (validation is UsernameValidationResult.Invalid) {
            return UsernameAvailability.Invalid(validation.message)
        }
        val valid = validation as UsernameValidationResult.Valid
        return try {
            val uid = auth.currentUser?.uid
                ?: return UsernameAvailability.Error("يجب تسجيل الدخول بحساب Google أولاً.")
            val snap = db.collection("usernames").document(valid.normalizedUsername)
                .get(Source.SERVER)
                .await()
            when {
                !snap.exists() -> UsernameAvailability.Available(valid.username, valid.normalizedUsername)
                snap.getString("uid") == uid -> UsernameAvailability.OwnCurrent(valid.username, valid.normalizedUsername)
                else -> UsernameAvailability.Taken(valid.normalizedUsername)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/${valid.normalizedUsername}")
            UsernameAvailability.Error("تعذر التحقق من توفر اسم المستخدم. تحقق من اتصالك.")
        }
    }

    suspend fun reserveOrUpdateUsername(
        rawUsername: String,
        displayName: String? = null,
        about: String? = null,
        photoBase64: String? = null,
        clearPhoto: Boolean = false,
        email: String? = null,
    ): Result<String> {
        val validation = UsernamePolicy.validate(rawUsername)
        if (validation is UsernameValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.message))
        }
        val valid = validation as UsernameValidationResult.Valid
        val cleanDisplayName = displayName?.trim()?.take(60)
        if (displayName != null && cleanDisplayName.isNullOrEmpty()) {
            return Result.failure(IllegalArgumentException("الاسم لا يمكن أن يكون فارغاً"))
        }
        val cleanAbout = about?.trim()?.take(140)
        val cleanEmail: String? = if (email != null) {
            val emailError = EmailPolicy.validate(email)
            if (emailError != null) {
                return Result.failure(IllegalArgumentException(emailError))
            }
            EmailPolicy.normalize(email)
        } else {
            null
        }

        return try {
            val user = auth.currentUser
                ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً."))
            val uid = user.uid
            val userRef = db.collection("users").document(uid)
            val dirRef = db.collection("directory").document(uid)
            val targetUsernameRef = db.collection("usernames").document(valid.normalizedUsername)

            var previousOwnedAvatarPathForCleanup: String? = null
            db.runTransaction { transaction ->
                // All reads must precede all writes in Firestore transactions
                val userSnap = transaction.get(userRef)
                val dirSnap = transaction.get(dirRef)
                val targetUsernameSnap = transaction.get(targetUsernameRef)
                if ((clearPhoto || !photoBase64.isNullOrBlank()) && userSnap.exists()) {
                    previousOwnedAvatarPathForCleanup = extractOwnedAvatarStoragePath(
                        photoUrl = userSnap.getString("photoUrl"),
                        uid = uid,
                    )
                }

                val previousNormalized = userSnap.getString("normalizedUsername")
                    ?.takeIf { it.isNotBlank() }
                    ?: userSnap.getString("username")?.lowercase()?.takeIf { it.isNotBlank() }

                val oldUsernameRef = if (!previousNormalized.isNullOrBlank() && previousNormalized != valid.normalizedUsername) {
                    db.collection("usernames").document(previousNormalized)
                } else {
                    null
                }
                val oldUsernameSnap = oldUsernameRef?.let { transaction.get(it) }

                if (targetUsernameSnap.exists()) {
                    val ownerUid = targetUsernameSnap.getString("uid")
                    if (ownerUid != uid) {
                        throw IllegalStateException("اسم المستخدم @${valid.normalizedUsername} محجوز بالفعل، اختر معرّفاً آخر")
                    }
                } else {
                    transaction.set(
                        targetUsernameRef,
                        mapOf(
                            "uid" to uid,
                            "username" to valid.username,
                            "normalizedUsername" to valid.normalizedUsername,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                if (oldUsernameRef != null && oldUsernameSnap != null && oldUsernameSnap.exists() && oldUsernameSnap.getString("uid") == uid) {
                    transaction.delete(oldUsernameRef)
                }

                val effectiveName = cleanDisplayName
                    ?: userSnap.getString("displayName")?.takeIf { it.isNotBlank() }
                    ?: user.displayName?.trim()?.takeIf { it.isNotBlank() }
                    ?: "مستخدم وصال"
                val safeEffectiveName = effectiveName.take(60)
                val effectiveAbout = cleanAbout
                    ?: userSnap.getString("about")
                    ?: "متاح على وصال"
                val showOnline = userSnap.getString("lastSeenPrivacy") != "NOBODY"
                val showPhoto = userSnap.getString("profilePhotoPrivacy") != "NOBODY"
                val colorIdx = (abs(uid.hashCode()) % 16).toLong()
                val safeEmail = cleanEmail ?: userSnap.getString("email")?.trim()?.takeIf { it.isNotBlank() }?.take(254)
                    ?: user.email?.trim()?.take(254)
                val safePhotoUrl = user.photoUrl?.toString()?.take(500)

                if (userSnap.exists()) {
                    val userUpdates = mutableMapOf<String, Any>(
                        "username" to valid.username,
                        "normalizedUsername" to valid.normalizedUsername,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (cleanDisplayName != null) userUpdates["displayName"] = safeEffectiveName
                    if (cleanAbout != null) userUpdates["about"] = effectiveAbout
                    if (cleanEmail != null) userUpdates["email"] = cleanEmail
                    if (clearPhoto) {
                        userUpdates["photoBase64"] = ""
                        userUpdates["photoUrl"] = ""
                    } else if (!photoBase64.isNullOrBlank()) {
                        userUpdates["photoBase64"] = photoBase64.take(180_000)
                        userUpdates["photoUrl"] = ""
                    }
                    transaction.update(userRef, userUpdates)
                } else {
                    val effectiveNewPhotoUrl = if (clearPhoto || !photoBase64.isNullOrBlank()) null else safePhotoUrl
                    val newUserPayload = mutableMapOf<String, Any?>(
                        "uid" to uid,
                        "displayName" to safeEffectiveName,
                        "username" to valid.username,
                        "normalizedUsername" to valid.normalizedUsername,
                        "email" to safeEmail,
                        "about" to effectiveAbout,
                        "photoUrl" to effectiveNewPhotoUrl,
                        "photoBase64" to if (!clearPhoto && !photoBase64.isNullOrBlank()) photoBase64.take(180_000) else null,
                        "pinnedChatIds" to emptyList<String>(),
                        "archivedChatIds" to emptyList<String>(),
                        "mutedChatIds" to emptyList<String>(),
                        "blockedUserIds" to emptyList<String>(),
                        "savedContactIds" to emptyList<String>(),
                        "recentDiscoveredIds" to emptyList<String>(),
                        "mutedStoryAuthorIds" to emptyList<String>(),
                        "customFolders" to emptyList<String>(),
                        "lastSeenPrivacy" to "EVERYONE",
                        "profilePhotoPrivacy" to "EVERYONE",
                        "storyPrivacyDefault" to "CONTACTS",
                        "storyExcludedIds" to emptyList<String>(),
                        "readReceiptsEnabled" to true,
                        "wallpaperPreset" to "AURORA_LAVENDER",
                        "onlineStatus" to "ONLINE",
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    transaction.set(userRef, newUserPayload)
                }

                if (dirSnap.exists()) {
                    val dirUpdates = mutableMapOf<String, Any>(
                        "username" to valid.username,
                        "normalizedUsername" to valid.normalizedUsername,
                        "searchUsername" to valid.normalizedUsername,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (cleanDisplayName != null) {
                        dirUpdates["displayName"] = safeEffectiveName
                        dirUpdates["searchName"] = safeEffectiveName.lowercase().take(60)
                    }
                    if (cleanAbout != null) dirUpdates["about"] = effectiveAbout
                    if (clearPhoto) {
                        dirUpdates["photoBase64"] = ""
                        dirUpdates["photoUrl"] = ""
                    } else if (!photoBase64.isNullOrBlank()) {
                        dirUpdates["photoBase64"] = photoBase64.take(180_000)
                        dirUpdates["photoUrl"] = ""
                    }
                    transaction.update(dirRef, dirUpdates)
                } else {
                    val effectiveNewPhotoUrl = if (clearPhoto || !photoBase64.isNullOrBlank()) null else safePhotoUrl
                    val newDirPayload = mutableMapOf<String, Any?>(
                        "uid" to uid,
                        "displayName" to safeEffectiveName,
                        "searchName" to safeEffectiveName.lowercase().take(60),
                        "username" to valid.username,
                        "normalizedUsername" to valid.normalizedUsername,
                        "searchUsername" to valid.normalizedUsername,
                        "about" to effectiveAbout,
                        "avatarColorIndex" to colorIdx,
                        "photoUrl" to effectiveNewPhotoUrl,
                        "photoBase64" to if (!clearPhoto && !photoBase64.isNullOrBlank()) photoBase64.take(180_000) else null,
                        "online" to showOnline,
                        "discoverable" to true,
                        "showOnlineStatus" to showOnline,
                        "showPhoto" to showPhoto,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    transaction.set(dirRef, newDirPayload)
                }
            }.await()

            previousOwnedAvatarPathForCleanup?.let { stalePath ->
                withContext(NonCancellable) {
                    runCatching { storageRepository.deleteObject(stalePath) }
                }
            }
            Result.success(valid.username)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "usernames/${valid.normalizedUsername}")
            Result.failure(e)
        }
    }

    suspend fun registerDeviceSession(sessionId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (sessionId.isBlank()) return Result.success(Unit)
        val path = "users/$uid/sessions/$sessionId"
        var currentOp = OperationType.GET
        return try {
            val deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".trim().take(80)
            val platform = "Android ${Build.VERSION.RELEASE ?: "OS"}".take(40)
            val ref = db.collection("users").document(uid).collection("sessions").document(sessionId)
            val snap = FirestoreProvider.getDocumentServerFirst(ref, timeoutMs = 5_000L)
                ?: return Result.success(Unit)
            if (!snap.exists()) {
                currentOp = OperationType.CREATE
                withTimeoutOrNull(2_000L) {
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
                }
            } else {
                currentOp = OperationType.UPDATE
                withTimeoutOrNull(1_800L) {
                    ref.update(
                        mapOf(
                            "deviceName" to deviceName.ifBlank { "جهاز Android" },
                            "appVersion" to "2.0",
                            "currentSession" to true,
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!FirestoreProvider.isOfflineOrTransient(e)) {
                handleFirestoreError(e, currentOp, path)
            }
            Result.failure(e)
        }
    }

    fun observeSessionRevoked(uid: String, sessionId: String): Flow<Boolean> {
        if (uid.isBlank() || sessionId.isBlank()) return kotlinx.coroutines.flow.flowOf(false)
        val seenOnServer = AtomicBoolean(false)
        return db.collection("users").document(uid).collection("sessions").document(sessionId)
            .observeSnapshotsOnBackground { snap ->
                val isFromCache = snap.metadata.isFromCache
                if (snap.exists()) {
                    if (!isFromCache) seenOnServer.set(true)
                    snap.getBoolean("revoked") == true
                } else {
                    seenOnServer.get() && !isFromCache
                }
            }
            .catch { emit(false) }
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
        email: String? = null,
    ): Result<Unit> {
        val cleanName = displayName.trim().take(60)
        val cleanAbout = about.trim().take(140)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("الاسم لا يمكن أن يكون فارغاً"))
        }
        val cleanEmail: String? = if (email != null) {
            val emailError = EmailPolicy.validate(email)
            if (emailError != null) {
                return Result.failure(IllegalArgumentException(emailError))
            }
            EmailPolicy.normalize(email)
        } else {
            null
        }
        val rawUsername = username.trim()
        if (rawUsername.isNotEmpty()) {
            return reserveOrUpdateUsername(
                rawUsername = rawUsername,
                displayName = cleanName,
                about = cleanAbout,
                photoBase64 = photoBase64,
                clearPhoto = clearPhoto,
                email = cleanEmail,
            ).map { }
        }
        return try {
            val uid = requireUserId()
            ensureProfileDocsReadyForUpdate(uid)
            val userRef = db.collection("users").document(uid)
            val dirRef = db.collection("directory").document(uid)
            val previousOwnedAvatarPath = if (clearPhoto || !photoBase64.isNullOrBlank()) {
                val oldUrl = runCatching { userRef.get().await().getString("photoUrl") }.getOrNull()
                extractOwnedAvatarStoragePath(oldUrl, uid)
            } else {
                null
            }

            val userUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "about" to cleanAbout,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanEmail != null) {
                userUpdates["email"] = cleanEmail
            }
            if (clearPhoto) {
                userUpdates["photoBase64"] = ""
                userUpdates["photoUrl"] = ""
            } else if (!photoBase64.isNullOrBlank()) {
                userUpdates["photoBase64"] = photoBase64.take(180_000)
                userUpdates["photoUrl"] = ""
            }
            userRef.update(userUpdates).await()

            val dirUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "searchName" to cleanName.lowercase().take(60),
                "about" to cleanAbout,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (clearPhoto) {
                dirUpdates["photoBase64"] = ""
                dirUpdates["photoUrl"] = ""
            } else if (!photoBase64.isNullOrBlank()) {
                dirUpdates["photoBase64"] = photoBase64.take(180_000)
                dirUpdates["photoUrl"] = ""
            }
            dirRef.update(dirUpdates).await()
            previousOwnedAvatarPath?.let { stalePath ->
                withContext(NonCancellable) {
                    runCatching { storageRepository.deleteObject(stalePath) }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun uploadAvatarToStorage(
        context: Context,
        imageUri: Uri,
        onProgress: (Float) -> Unit = {},
    ): Result<UploadedAvatarResult> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً."))
        val prepared = MediaCompressor.prepareAvatarForStorageUpload(context, imageUri)
            .getOrElse { return Result.failure(it) }

        val storagePath = "avatars/$uid/avatar_${System.currentTimeMillis()}.jpg"
        return try {
            onProgress(0.02f)
            val uploadResult = storageRepository.uploadFile(
                storagePath = storagePath,
                file = prepared.file,
                contentType = prepared.mimeType,
                operationId = "avatar_$uid",
                onProgress = { uploaded, total ->
                    if (total > 0L) {
                        onProgress((uploaded.toFloat() / total.toFloat()).coerceIn(0.02f, 0.98f))
                    }
                },
            ).getOrThrow()

            val downloadUrl = uploadResult.mediaUrl.trim()
            if (downloadUrl.isBlank()) {
                return Result.failure(IllegalStateException("تعذر الحصول على رابط الصورة المرفوعة"))
            }
            if (downloadUrl.length > 500) {
                return Result.failure(IllegalStateException("رابط الصورة يتجاوز الحد المسموح به"))
            }
            onProgress(1f)
            Result.success(
                UploadedAvatarResult(
                    downloadUrl = downloadUrl,
                    storagePath = uploadResult.storagePath,
                    previewBase64 = prepared.previewBase64,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("AuthRepository", "Avatar upload to Supabase Storage failed at $storagePath", e)
            Result.failure(e)
        } finally {
            runCatching { prepared.file.delete() }
        }
    }

    suspend fun updateUserProfileWithStorageAvatar(
        displayName: String,
        about: String,
        presenceStatus: PresenceStatus,
        customStatusText: String = "",
        newAvatarUri: Uri? = null,
        context: Context? = null,
        clearAvatar: Boolean = false,
        onUploadProgress: (Float) -> Unit = {},
    ): Result<Unit> {
        val cleanName = displayName.trim().take(60)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("الاسم الظاهر لا يمكن أن يكون فارغاً"))
        }
        val cleanAbout = about.trim().take(140)
        val cleanCustomStatus = customStatusText.trim().take(60)

        val uploadedAvatar: UploadedAvatarResult? = if (newAvatarUri != null) {
            if (context == null) {
                return Result.failure(IllegalStateException("تعذر الوصول إلى سياق التطبيق لمعالجة الصورة"))
            }
            uploadAvatarToStorage(context, newAvatarUri, onUploadProgress)
                .getOrElse { return Result.failure(it) }
        } else {
            null
        }

        return try {
            val uid = requireUserId()
            ensureProfileDocsReadyForUpdate(uid)
            val userRef = db.collection("users").document(uid)
            val dirRef = db.collection("directory").document(uid)
            val shouldDeleteOldAvatar = clearAvatar || (uploadedAvatar != null && !uploadedAvatar.isInlineFallback)
            val previousOwnedAvatarPath = if (shouldDeleteOldAvatar) {
                val oldPhotoUrl = runCatching { userRef.get().await().getString("photoUrl") }.getOrNull()
                    ?: runCatching { dirRef.get().await().getString("photoUrl") }.getOrNull()
                extractOwnedAvatarStoragePath(oldPhotoUrl, uid)
            } else {
                null
            }

            val showOnline = presenceStatus.showsOnlineDot
            val userUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "about" to cleanAbout,
                "presenceStatus" to presenceStatus.name,
                "onlineStatus" to presenceStatus.name,
                "customStatusText" to cleanCustomStatus,
                "lastSeen" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val dirUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "searchName" to cleanName.lowercase().take(60),
                "about" to cleanAbout,
                "presenceStatus" to presenceStatus.name,
                "online" to showOnline,
                "customStatusText" to cleanCustomStatus,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            when {
                clearAvatar -> {
                    userUpdates["photoUrl"] = ""
                    userUpdates["photoBase64"] = ""
                    dirUpdates["photoUrl"] = ""
                    dirUpdates["photoBase64"] = ""
                }
                uploadedAvatar != null -> {
                    val previewB64 = uploadedAvatar.previewBase64?.take(180_000)
                    if (uploadedAvatar.isInlineFallback || uploadedAvatar.downloadUrl.isBlank()) {
                        userUpdates["photoUrl"] = ""
                        dirUpdates["photoUrl"] = ""
                    } else {
                        userUpdates["photoUrl"] = uploadedAvatar.downloadUrl.take(500)
                        dirUpdates["photoUrl"] = uploadedAvatar.downloadUrl.take(500)
                    }
                    if (!previewB64.isNullOrBlank()) {
                        userUpdates["photoBase64"] = previewB64
                        dirUpdates["photoBase64"] = previewB64
                    }
                }
            }

            coroutineScope {
                listOf(
                    async { userRef.update(userUpdates).await() },
                    async { dirRef.update(dirUpdates).await() },
                ).awaitAll()
            }
            if (previousOwnedAvatarPath != null &&
                (clearAvatar || previousOwnedAvatarPath != uploadedAvatar?.storagePath)
            ) {
                withContext(NonCancellable) {
                    runCatching { storageRepository.deleteObject(previousOwnedAvatarPath) }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            if (uploadedAvatar != null && !uploadedAvatar.isInlineFallback && uploadedAvatar.storagePath.isNotBlank()) {
                withContext(NonCancellable) {
                    runCatching { storageRepository.deleteObject(uploadedAvatar.storagePath) }
                }
            }
            throw e
        } catch (e: Exception) {
            if (uploadedAvatar != null && !uploadedAvatar.isInlineFallback && uploadedAvatar.storagePath.isNotBlank()) {
                withContext(NonCancellable) {
                    runCatching { storageRepository.deleteObject(uploadedAvatar.storagePath) }
                }
            }
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun saveEmail(rawEmail: String): Result<String> {
        val emailError = EmailPolicy.validate(rawEmail)
        if (emailError != null) {
            return Result.failure(IllegalArgumentException(emailError))
        }
        val cleanEmail = EmailPolicy.normalize(rawEmail)
        return try {
            val uid = requireUserId()
            ensureProfileDocsReadyForUpdate(uid)
            val userRef = db.collection("users").document(uid)
            userRef.update(
                mapOf(
                    "email" to cleanEmail,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(cleanEmail)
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
            ensureProfileDocsReadyForUpdate(uid)
            val showOnline = lastSeenPrivacy != VisibilityLevel.NOBODY
            val showPhoto = profilePhotoPrivacy != VisibilityLevel.NOBODY
            coroutineScope {
                listOf(
                    async {
                        db.collection("users").document(uid).update(
                            mapOf(
                                "lastSeenPrivacy" to lastSeenPrivacy.name,
                                "profilePhotoPrivacy" to profilePhotoPrivacy.name,
                                "storyPrivacyDefault" to storyPrivacyDefault.name,
                                "readReceiptsEnabled" to readReceiptsEnabled,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    },
                    async {
                        db.collection("directory").document(uid).update(
                            mapOf(
                                "online" to showOnline,
                                "showOnlineStatus" to showOnline,
                                "showPhoto" to showPhoto,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    },
                ).awaitAll()
            }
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
            ensureProfileDocsReadyForUpdate(uid)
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
        val maxItems = when (fieldName) {
            "savedContactIds" -> 500
            "recentDiscoveredIds" -> 50
            else -> 100
        }
        return try {
            val uid = requireUserId()
            ensureProfileDocsReadyForUpdate(uid)
            val exists = targetId in currentList
            val nextList = if (exists) {
                currentList.filterNot { it == targetId }
            } else {
                (currentList + targetId).distinct().take(maxItems)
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

    fun observeContacts(uid: String): Flow<List<ContactRecord>> {
        if (uid.isBlank()) return flowOf(emptyList())
        ensureCacheScopeForUid(uid)
        val shared = sharedContactsFlows.computeIfAbsent(uid) {
            db.collection("users").document(uid).collection("contacts")
                .observeSnapshotsOnBackground { snapshot ->
                    snapshot.toObjects(
                        ContactRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, "users/$uid/contacts")
                    }
                    throw error
                }
                .shareWhileSubscribedResult(
                    scope = repoCacheScope,
                    onErrorEvict = { sharedContactsFlows.remove(uid) },
                )
        }
        return shared.unwrapResultFlow()
    }

    fun observeIncomingContactRequests(uid: String): Flow<List<ContactRequest>> {
        if (uid.isBlank()) return flowOf(emptyList())
        ensureCacheScopeForUid(uid)
        val shared = sharedIncomingRequestsFlows.computeIfAbsent(uid) {
            db.collection("contact_requests")
                .whereArrayContains("participantIds", uid)
                .observeSnapshotsOnBackground { snapshot ->
                    snapshot.toObjects(
                        ContactRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.toUid == uid && it.resolvedStatus() == ContactRequestStatus.PENDING }
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, "contact_requests")
                    }
                    throw error
                }
                .shareWhileSubscribedResult(
                    scope = repoCacheScope,
                    onErrorEvict = { sharedIncomingRequestsFlows.remove(uid) },
                )
        }
        return shared.unwrapResultFlow()
    }

    fun observeOutgoingContactRequests(uid: String): Flow<List<ContactRequest>> {
        if (uid.isBlank()) return flowOf(emptyList())
        ensureCacheScopeForUid(uid)
        val shared = sharedOutgoingRequestsFlows.computeIfAbsent(uid) {
            db.collection("contact_requests")
                .whereArrayContains("participantIds", uid)
                .observeSnapshotsOnBackground { snapshot ->
                    snapshot.toObjects(
                        ContactRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.fromUid == uid && it.resolvedStatus() == ContactRequestStatus.PENDING }
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, "contact_requests")
                    }
                    throw error
                }
                .shareWhileSubscribedResult(
                    scope = repoCacheScope,
                    onErrorEvict = { sharedOutgoingRequestsFlows.remove(uid) },
                )
        }
        return shared.unwrapResultFlow()
    }

    suspend fun sendContactRequest(
        target: DirectoryUser,
        currentProfile: PrivateUser?,
    ): Result<ContactRequestStatus> {
        val myUid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً."))
        if (target.uid.isBlank() || target.uid == myUid) {
            return Result.failure(IllegalArgumentException("لا يمكنك إرسال طلب تواصل لنفسك"))
        }
        val pairId = CallRecord.pairKey(myUid, target.uid)
        return try {
            val myContactSnap = db.collection("users").document(myUid)
                .collection("contacts").document(target.uid).get().await()
            if (myContactSnap.exists()) {
                return Result.success(ContactRequestStatus.ACCEPTED)
            }

            val reqRef = db.collection("contact_requests").document(pairId)
            val existing = reqRef.get().await().toObject(ContactRequest::class.java)
            if (existing != null && existing.resolvedStatus() == ContactRequestStatus.PENDING) {
                if (existing.toUid == myUid && existing.fromUid == target.uid) {
                    acceptContactRequest(existing, currentProfile).getOrThrow()
                    return Result.success(ContactRequestStatus.ACCEPTED)
                }
                return Result.success(ContactRequestStatus.PENDING)
            }

            val myName = currentProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: "مستخدم وصال"
            val payload = mutableMapOf<String, Any?>(
                "fromUid" to myUid,
                "fromName" to myName.take(60),
                "fromUsername" to currentProfile?.username?.takeIf { it.isNotBlank() },
                "toUid" to target.uid,
                "toName" to target.displayName.ifBlank { "مستخدم وصال" }.take(60),
                "toUsername" to target.username?.takeIf { it.isNotBlank() },
                "participantIds" to listOf(myUid, target.uid).sorted(),
                "status" to ContactRequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            reqRef.set(payload).await()
            Result.success(ContactRequestStatus.PENDING)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "contact_requests/$pairId")
            Result.failure(e)
        }
    }

    suspend fun acceptContactRequest(
        request: ContactRequest,
        currentProfile: PrivateUser?,
    ): Result<Unit> {
        val myUid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً."))
        if (request.toUid != myUid) {
            return Result.failure(IllegalStateException("غير مصرح بقبول هذا الطلب"))
        }
        val peerUid = request.fromUid
        val reqId = request.id.ifBlank { CallRecord.pairKey(myUid, peerUid) }
        return try {
            val myName = currentProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: request.toName.ifBlank { "مستخدم وصال" }
            val myUsername = currentProfile?.username?.takeIf { it.isNotBlank() } ?: request.toUsername
            val myNorm = currentProfile?.normalizedUsername?.takeIf { it.isNotBlank() } ?: myUsername?.lowercase()
            val peerName = request.fromName.ifBlank { "مستخدم وصال" }
            val peerUsername = request.fromUsername?.takeIf { it.isNotBlank() }
            val peerNorm = peerUsername?.lowercase()

            val reqRef = db.collection("contact_requests").document(reqId)
            val myContactRef = db.collection("users").document(myUid).collection("contacts").document(peerUid)
            val peerContactRef = db.collection("users").document(peerUid).collection("contacts").document(myUid)

            val myContactExists = runCatching { myContactRef.get().await().exists() }.getOrDefault(false)
            val peerContactKnownExists = runCatching { peerContactRef.get().await().exists() }.getOrNull()

            suspend fun commitAcceptBatch(includePeerContactCreate: Boolean) {
                val batch = db.batch()
                batch.update(
                    reqRef,
                    mapOf(
                        "status" to ContactRequestStatus.ACCEPTED.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (myContactExists) {
                    batch.update(
                        myContactRef,
                        mapOf(
                            "displayName" to peerName.take(60),
                            "username" to peerUsername,
                            "normalizedUsername" to peerNorm,
                        ).filterValues { it != null }
                    )
                } else {
                    batch.set(
                        myContactRef,
                        mapOf(
                            "uid" to peerUid,
                            "displayName" to peerName.take(60),
                            "username" to peerUsername,
                            "normalizedUsername" to peerNorm,
                            "requestId" to reqId,
                            "addedAt" to FieldValue.serverTimestamp(),
                        ).filterValues { it != null }
                    )
                }
                if (includePeerContactCreate && peerContactKnownExists != true) {
                    batch.set(
                        peerContactRef,
                        mapOf(
                            "uid" to myUid,
                            "displayName" to myName.take(60),
                            "username" to myUsername,
                            "normalizedUsername" to myNorm,
                            "requestId" to reqId,
                            "addedAt" to FieldValue.serverTimestamp(),
                        ).filterValues { it != null }
                    )
                }
                batch.update(
                    db.collection("users").document(myUid),
                    mapOf(
                        "savedContactIds" to FieldValue.arrayUnion(peerUid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.commit().await()
            }

            try {
                commitAcceptBatch(includePeerContactCreate = peerContactKnownExists != true)
            } catch (err: Exception) {
                if (peerContactKnownExists == null && isPermissionDeniedFirestoreError(err)) {
                    commitAcceptBatch(includePeerContactCreate = false)
                } else {
                    throw err
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "contact_requests/$reqId")
            Result.failure(e)
        }
    }

    suspend fun rejectContactRequest(requestId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("contact_requests").document(requestId).update(
                mapOf(
                    "status" to ContactRequestStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "contact_requests/$requestId")
            Result.failure(e)
        }
    }

    suspend fun cancelContactRequest(requestId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("contact_requests").document(requestId).update(
                mapOf(
                    "status" to ContactRequestStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "contact_requests/$requestId")
            Result.failure(e)
        }
    }

    suspend fun removeContact(peerUid: String): Result<Unit> {
        val myUid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً."))
        if (peerUid.isBlank() || peerUid == myUid) return Result.success(Unit)
        val pairId = CallRecord.pairKey(myUid, peerUid)
        return try {
            val batch = db.batch()
            batch.delete(db.collection("users").document(myUid).collection("contacts").document(peerUid))
            batch.delete(db.collection("users").document(peerUid).collection("contacts").document(myUid))
            batch.update(
                db.collection("users").document(myUid),
                mapOf(
                    "savedContactIds" to FieldValue.arrayRemove(peerUid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            runCatching {
                val reqRef = db.collection("contact_requests").document(pairId)
                if (reqRef.get().await().exists()) {
                    reqRef.update(
                        mapOf(
                            "status" to ContactRequestStatus.CANCELLED.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$myUid/contacts/$peerUid")
            Result.failure(e)
        }
    }

    suspend fun syncFcmToken(tokenOverride: String? = null): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val token = tokenOverride?.takeIf { it.isNotBlank() }
                ?: withTimeoutOrNull(2_000L) { FirebaseMessaging.getInstance().token.await() }.orEmpty()
            if (token.isNotBlank()) {
                withTimeoutOrNull(3_000L) {
                    ensureProfileDocsReadyForUpdate(uid)
                    db.collection("users").document(uid).update(
                        mapOf(
                            "fcmToken" to token.take(512),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun toggleSavedContact(
        peerUid: String,
        currentList: List<String>,
    ): Result<Boolean> {
        val myUid = auth.currentUser?.uid
        if (peerUid.isBlank() || peerUid == myUid) return Result.success(false)
        return updateChatPreferenceList("savedContactIds", peerUid, currentList)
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
        backupType: String = "MANUAL",
        appearancePrefs: BackupAppearancePrefs? = null,
        chatCountHint: Int = 0,
        storyCountHint: Int = 0,
        onProgress: (stepLabel: String, current: Int, total: Int) -> Unit = { _, _, _ -> },
    ): Result<BackupRecord> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val user = auth.currentUser
            val normalizedType = if (backupType == "AUTO") "AUTO" else "MANUAL"
            onProgress("جمع الملف الشخصي والمجلدات وجهات الاتصال…", 1, 5)

            val freshProfile = runCatching {
                FirestoreProvider.getDocumentWithCacheFallback(
                    db.collection("users").document(uid),
                    timeoutMs = 3_000L,
                )?.toObject(PrivateUser::class.java)
            }.getOrNull() ?: profile

            val safeDisplayName = freshProfile?.displayName?.ifBlank { user?.displayName ?: "مستخدم وصال" }
                ?: user?.displayName?.ifBlank { "مستخدم وصال" }
                ?: "مستخدم وصال"
            val email = freshProfile?.email?.takeIf { it.isNotBlank() } ?: user?.email ?: ""
            val folders = freshProfile?.customFolders ?: emptyList()

            val contacts = runCatching {
                val snap = FirestoreProvider.getQueryWithCacheFallback(
                    db.collection("users").document(uid).collection("contacts"),
                    timeoutMs = 3_000L,
                )
                snap?.toObjects(ContactRecord::class.java).orEmpty()
            }.getOrDefault(emptyList())

            val chats = runCatching {
                val snap = FirestoreProvider.getQueryWithCacheFallback(
                    db.collection("chats").whereArrayContains("participantIds", uid),
                    timeoutMs = 3_500L,
                )
                snap?.toObjects(Chat::class.java).orEmpty().take(250)
            }.getOrDefault(emptyList())

            val realStoryCount = runCatching {
                val snap = FirestoreProvider.getQueryWithCacheFallback(
                    db.collection("statuses").whereEqualTo("authorId", uid),
                    timeoutMs = 2_000L,
                )
                snap?.size() ?: storyCountHint
            }.getOrDefault(storyCountHint)

            onProgress("قراءة الرسائل الفعلية من المحادثات…", 2, 5)
            val messagesByChat = LinkedHashMap<String, List<Message>>()
            var totalMessages = 0
            chats.filter { it.id.isNotBlank() }.chunked(8).forEach { batch ->
                val batchResults = coroutineScope {
                    batch.map { chat ->
                        async {
                            val msgs = runCatching {
                                val msgSnap = FirestoreProvider.getQueryWithCacheFallback(
                                    db.collection("chats").document(chat.id)
                                        .collection("messages")
                                        .orderBy("createdAt", Query.Direction.DESCENDING)
                                        .limit(250L),
                                    timeoutMs = 2_500L,
                                )
                                msgSnap?.toObjects(
                                    Message::class.java,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                ).orEmpty().sortedWith(
                                    compareBy<Message> { it.createdAt?.toDate()?.time ?: 0L }.thenBy { it.id }
                                )
                            }.getOrDefault(emptyList())
                            chat.id to msgs
                        }
                    }.awaitAll()
                }
                batchResults.forEach { (chatId, msgs) ->
                    if (msgs.isNotEmpty()) {
                        messagesByChat[chatId] = msgs
                        totalMessages += msgs.size
                    }
                }
            }

            onProgress("تجهيز حزم البيانات والمظهر…", 3, 5)
            val (chunks, snapshotJson) = withContext(Dispatchers.Default) {
                BackupPayloadCodec.buildChunks(
                    contacts = contacts,
                    chats = chats,
                    messagesByChat = messagesByChat,
                ) to BackupPayloadCodec.buildManifestSummaryJson(
                    profile = freshProfile,
                    displayName = safeDisplayName,
                    appearancePrefs = appearancePrefs,
                )
            }

            val resolvedWallpaper = (appearancePrefs?.wallpaperPreset
                ?: freshProfile?.wallpaperPreset
                ?: "OBSIDIAN_EMERALD").take(32)
            val resolvedBadge = (freshProfile?.profileBadge ?: "NONE").take(40)
            val resolvedFrame = (freshProfile?.avatarFrame ?: "CLASSIC").take(40)
            val resolvedTheme = (freshProfile?.profileTheme ?: "DEFAULT").take(40)

            onProgress("رفع النسخة الاحتياطية إلى السحابة…", 4, 5)
            val docRef = db.collection("users").document(uid).collection("backups").document()
            chunks.chunked(6).forEach { batch ->
                coroutineScope {
                    batch.map { chunk ->
                        async {
                            val chunkRef = docRef.collection("chunks").document("chunk_${chunk.chunkIndex}")
                            chunkRef.set(
                                mapOf(
                                    "chunkIndex" to chunk.chunkIndex.toLong(),
                                    "itemCount" to chunk.itemCount.toLong(),
                                    "payloadJson" to chunk.payloadJson,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                )
                            ).await()
                        }
                    }.awaitAll()
                }
            }

            val effectiveChatCount = maxOf(chats.size, if (chats.isEmpty()) chatCountHint else chats.size)
            val manifestPayload = mapOf(
                "accountEmail" to email.take(254),
                "displayName" to safeDisplayName.take(60),
                "backupType" to normalizedType,
                "chatCount" to effectiveChatCount.toLong().coerceAtLeast(0L),
                "messageCount" to totalMessages.toLong().coerceAtLeast(0L),
                "contactCount" to contacts.size.toLong().coerceAtLeast(0L),
                "storyCount" to realStoryCount.toLong().coerceAtLeast(0L),
                "folderCount" to folders.size.toLong().coerceAtLeast(0L),
                "chunkCount" to chunks.size.toLong().coerceAtLeast(0L),
                "wallpaperPreset" to resolvedWallpaper,
                "profileBadge" to resolvedBadge,
                "avatarFrame" to resolvedFrame,
                "profileTheme" to resolvedTheme,
                "snapshotSummary" to snapshotJson,
                "status" to "COMPLETED",
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(manifestPayload).await()

            if (normalizedType == "AUTO") {
                runCatching {
                    val allAuto = db.collection("users").document(uid).collection("backups")
                        .get().await()
                        .toObjects(BackupRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.backupType == "AUTO" && it.id != docRef.id }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    allAuto.drop(4).forEach { stale ->
                        deleteCloudBackup(stale.id)
                    }
                }
            }

            onProgress("اكتمل النسخ الاحتياطي", 5, 5)
            val saved = docRef.get().await().toObject(
                BackupRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: BackupRecord(
                id = docRef.id,
                accountEmail = email,
                displayName = safeDisplayName,
                backupType = normalizedType,
                chatCount = effectiveChatCount.toLong(),
                messageCount = totalMessages.toLong(),
                contactCount = contacts.size.toLong(),
                storyCount = realStoryCount.toLong(),
                folderCount = folders.size.toLong(),
                chunkCount = chunks.size.toLong(),
                wallpaperPreset = resolvedWallpaper,
                profileBadge = resolvedBadge,
                avatarFrame = resolvedFrame,
                profileTheme = resolvedTheme,
                snapshotSummary = snapshotJson,
                status = "COMPLETED",
            )
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/backups")
            Result.failure(e)
        }
    }

    suspend fun restoreCloudBackup(
        backup: BackupRecord,
        themePreferencesRepository: ThemePreferencesRepository? = null,
        onProgress: (stepLabel: String, current: Int, total: Int) -> Unit = { _, _, _ -> },
    ): Result<RestoreMergeSummary> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val validIdRegex = Regex("^[a-zA-Z0-9_\\-]+$")
            val obj = withContext(Dispatchers.Default) {
                runCatching { JSONObject(backup.snapshotSummary.ifBlank { "{}" }) }
                    .getOrElse { JSONObject() }
            }
            fun jsonToList(key: String): List<String> {
                val arr = obj.optJSONArray(key) ?: return emptyList()
                return List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
            }

            onProgress("قراءة حزم النسخة من السحابة…", 1, 5)
            val chunkDocs = runCatching {
                db.collection("users").document(uid).collection("backups")
                    .document(backup.id).collection("chunks")
                    .orderBy("chunkIndex", Query.Direction.ASCENDING)
                    .get().await()
                    .toObjects(BackupChunkRecord::class.java)
            }.getOrDefault(emptyList())
            val bundle = withContext(Dispatchers.Default) {
                BackupPayloadCodec.decodeChunks(chunkDocs.map { it.payloadJson })
            }

            onProgress("دمج الإعدادات والملف الشخصي والمجلدات…", 2, 5)
            val userRef = db.collection("users").document(uid)
            val currentProfile = runCatching {
                FirestoreProvider.getDocumentWithCacheFallback(userRef, timeoutMs = 2_500L)
                    ?.toObject(PrivateUser::class.java)
            }.getOrNull()

            val mergedPinned = BackupPayloadCodec.mergeUniqueOrdered(
                currentProfile?.pinnedChatIds.orEmpty(),
                jsonToList("pinnedChatIds"),
                100,
            )
            val mergedArchived = BackupPayloadCodec.mergeUniqueOrdered(
                currentProfile?.archivedChatIds.orEmpty(),
                jsonToList("archivedChatIds"),
                100,
            )
            val mergedMuted = BackupPayloadCodec.mergeUniqueOrdered(
                currentProfile?.mutedChatIds.orEmpty(),
                jsonToList("mutedChatIds"),
                100,
            )
            val mergedSavedContacts = BackupPayloadCodec.mergeUniqueOrdered(
                currentProfile?.savedContactIds.orEmpty(),
                jsonToList("savedContactIds") + bundle.contacts.map { it.uid },
                500,
            )
            val mergedFolders = BackupPayloadCodec.mergeFolders(
                currentProfile?.customFolders.orEmpty(),
                jsonToList("customFolders"),
                20,
            )
            val mergedLinks = BackupPayloadCodec.mergeUniqueOrdered(
                currentProfile?.profileLinks.orEmpty(),
                jsonToList("profileLinks"),
                3,
            )

            val restoredWallpaper = obj.optString("wallpaperPreset", backup.wallpaperPreset)
                .ifBlank { "OBSIDIAN_EMERALD" }.take(32)
            val restoredBadge = ProfileBadgePreset.fromRaw(
                obj.optString("profileBadge", backup.profileBadge)
            ).name
            val restoredFrame = AvatarFramePreset.fromRaw(
                obj.optString("avatarFrame", backup.avatarFrame)
            ).name
            val restoredProfileTheme = obj.optString("profileTheme", backup.profileTheme)
                .ifBlank { "DEFAULT" }.take(40)
            val restoredLastSeen = VisibilityLevel.fromRaw(obj.optString("lastSeenPrivacy", "EVERYONE")).name
            val restoredPhotoPrivacy = VisibilityLevel.fromRaw(obj.optString("profilePhotoPrivacy", "EVERYONE")).name
            val restoredStoryPrivacy = StoryPrivacy.fromRaw(obj.optString("storyPrivacyDefault", "CONTACTS")).name
            val restoredReadReceipts = obj.optBoolean("readReceiptsEnabled", currentProfile?.readReceiptsEnabled ?: true)
            val restoredAbout = obj.optString("about", "").trim().take(140)

            val userUpdates = mutableMapOf<String, Any>(
                "wallpaperPreset" to restoredWallpaper,
                "profileBadge" to restoredBadge,
                "avatarFrame" to restoredFrame,
                "profileTheme" to restoredProfileTheme,
                "profileLinks" to mergedLinks,
                "lastSeenPrivacy" to restoredLastSeen,
                "profilePhotoPrivacy" to restoredPhotoPrivacy,
                "storyPrivacyDefault" to restoredStoryPrivacy,
                "readReceiptsEnabled" to restoredReadReceipts,
                "pinnedChatIds" to mergedPinned,
                "archivedChatIds" to mergedArchived,
                "mutedChatIds" to mergedMuted,
                "savedContactIds" to mergedSavedContacts,
                "customFolders" to mergedFolders,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (restoredAbout.isNotBlank() && currentProfile?.about.isNullOrBlank()) {
                userUpdates["about"] = restoredAbout
            }
            userRef.update(userUpdates).await()

            val showOnline = restoredLastSeen != VisibilityLevel.NOBODY.name
            val showPhoto = restoredPhotoPrivacy != VisibilityLevel.NOBODY.name
            runCatching {
                db.collection("directory").document(uid).update(
                    mapOf(
                        "profileBadge" to restoredBadge,
                        "avatarFrame" to restoredFrame,
                        "profileTheme" to restoredProfileTheme,
                        "profileLinks" to mergedLinks,
                        "online" to showOnline,
                        "showOnlineStatus" to showOnline,
                        "showPhoto" to showPhoto,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            themePreferencesRepository?.applyAppearanceFromBackup(
                wallpaperPreset = restoredWallpaper,
                accentPalette = obj.optString("accentPalette").takeIf { it.isNotBlank() },
                bubbleStyle = obj.optString("bubbleStyle").takeIf { it.isNotBlank() },
                fontScale = if (obj.has("fontScale")) obj.optDouble("fontScale", 1.0).toFloat() else null,
                notificationTone = obj.optString("notificationTone").takeIf { it.isNotBlank() },
            )

            onProgress("دمج جهات الاتصال…", 3, 5)
            var mergedContacts = 0
            val existingContactUids = runCatching {
                db.collection("users").document(uid).collection("contacts").get().await()
                    .documents.map { it.id }.toSet()
            }.getOrDefault(emptySet())

            bundle.contacts.forEach { c ->
                val safePeerUid = c.uid.trim()
                if (safePeerUid.isBlank() || safePeerUid == uid || !safePeerUid.matches(validIdRegex)) return@forEach
                if (safePeerUid in existingContactUids) return@forEach
                val contactPayload = mutableMapOf<String, Any?>(
                    "uid" to safePeerUid,
                    "displayName" to c.displayName.ifBlank { "مستخدم وصال" }.take(60),
                    "username" to c.username?.takeIf { UsernamePolicy.validate(it) is UsernameValidationResult.Valid },
                    "normalizedUsername" to c.normalizedUsername?.takeIf { UsernamePolicy.validate(it) is UsernameValidationResult.Valid },
                    "addedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                runCatching {
                    db.collection("users").document(uid).collection("contacts").document(safePeerUid)
                        .set(contactPayload).await()
                    mergedContacts++
                }
            }

            onProgress("دمج المحادثات المفقودة…", 4, 5)
            var mergedChats = 0
            val chatTitleMap = LinkedHashMap<String, String>()
            val chatParticipantsMap = LinkedHashMap<String, List<String>>()
            val existingChatIds = runCatching {
                val snaps = db.collection("chats").whereArrayContains("participantIds", uid).get().await()
                snaps.documents.forEach { doc ->
                    val pList = (doc.get("participantIds") as? List<*>)?.mapNotNull { it as? String }?.filter { it.isNotBlank() }
                    if (!pList.isNullOrEmpty()) chatParticipantsMap[doc.id] = pList
                }
                snaps.documents.map { it.id }.toMutableSet()
            }.getOrDefault(mutableSetOf())

            bundle.chats.forEach { backedChat ->
                val chatId = backedChat.id.trim()
                if (chatId.isBlank() || !chatId.matches(validIdRegex)) return@forEach
                chatTitleMap[chatId] = backedChat.title.ifBlank { "محادثة وصال" }
                if (chatId in existingChatIds) return@forEach
                val chatRef = db.collection("chats").document(chatId)
                val remoteSnap = runCatching { chatRef.get().await() }.getOrNull()
                if (remoteSnap != null && remoteSnap.exists()) {
                    existingChatIds.add(chatId)
                    val remoteParts = (remoteSnap.get("participantIds") as? List<*>)?.mapNotNull { it as? String }?.filter { it.isNotBlank() }
                    if (!remoteParts.isNullOrEmpty()) chatParticipantsMap[chatId] = remoteParts
                    return@forEach
                }
                val participants = (backedChat.participantIds + uid).filter { it.isNotBlank() }.distinct().take(200)
                val admins = (backedChat.adminIds + uid).filter { it.isNotBlank() }.distinct().take(30)
                val pNames = backedChat.participantNames.toMutableMap()
                if (!pNames.containsKey(uid)) {
                    pNames[uid] = currentProfile?.displayName?.ifBlank { "مستخدم وصال" } ?: "مستخدم وصال"
                }
                val safeCutoffMs = (System.currentTimeMillis() - 15_000L).coerceAtLeast(1_000_000_000_000L)
                val safeLastAt: Any = backedChat.lastMessageAtMillis
                    .takeIf { it in 1L..safeCutoffMs }
                    ?.let { Timestamp(Date(it)) } ?: FieldValue.serverTimestamp()
                val safeCreatedAt: Any = backedChat.createdAtMillis
                    .takeIf { it in 1L..safeCutoffMs }
                    ?.let { Timestamp(Date(it)) } ?: safeLastAt

                val chatPayload = mutableMapOf<String, Any?>(
                    "type" to backedChat.type.takeIf { it in listOf("DIRECT", "GROUP", "CHANNEL") }.orEmpty().ifBlank { "DIRECT" },
                    "title" to backedChat.title.take(80),
                    "description" to backedChat.description.takeIf { it.isNotBlank() }?.take(240),
                    "participantIds" to participants,
                    "participantNames" to pNames,
                    "adminIds" to admins,
                    "publicChannel" to backedChat.publicChannel,
                    "channelHandle" to backedChat.channelHandle?.take(40),
                    "inviteCode" to backedChat.inviteCode?.take(32),
                    "lastMessageText" to backedChat.lastMessageText.take(300),
                    "lastMessageType" to backedChat.lastMessageType.takeIf {
                        it in listOf("TEXT", "IMAGE", "VIDEO", "AUDIO", "FILE", "POLL", "LOCATION", "SYSTEM")
                    }.orEmpty().ifBlank { "TEXT" },
                    "lastMessageSenderId" to backedChat.lastMessageSenderId.ifBlank { uid }.take(128),
                    "lastMessageAt" to safeLastAt,
                    "unreadCounts" to participants.associateWith { 0L },
                    "pinnedMessageId" to backedChat.pinnedMessageId?.take(128),
                    "pinnedMessagePreview" to backedChat.pinnedMessagePreview?.take(160),
                    "disappearAfterSeconds" to backedChat.disappearAfterSeconds.coerceIn(0L, 2_592_000L),
                    "themePreset" to backedChat.themePreset?.take(40),
                    "createdAt" to safeCreatedAt,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                runCatching {
                    chatRef.set(chatPayload).await()
                    existingChatIds.add(chatId)
                    chatParticipantsMap[chatId] = participants
                    mergedChats++
                }
            }

            onProgress("دمج الرسائل المفقودة دون حذف الحالي…", 5, 5)
            var restoredOwnMessages = 0
            var archivedPeerMessages = 0
            val existingRestoredIds = runCatching {
                db.collection("users").document(uid).collection("restoredMessages").get().await()
                    .documents.map { it.id }.toMutableSet()
            }.getOrDefault(mutableSetOf())

            val messagesByChat = bundle.messages.groupBy { it.chatId }
            val nowMs = System.currentTimeMillis()
            messagesByChat.forEach { (rawChatId, msgs) ->
                val chatId = rawChatId.trim()
                if (chatId.isBlank() || !chatId.matches(validIdRegex)) return@forEach
                val canWriteChat = chatId in existingChatIds
                val existingMsgIds = if (canWriteChat) {
                    runCatching {
                        db.collection("chats").document(chatId).collection("messages").get().await()
                            .documents.flatMap { doc ->
                                listOfNotNull(doc.id, doc.getString("messageId"))
                            }.toMutableSet()
                    }.getOrDefault(mutableSetOf())
                } else {
                    mutableSetOf()
                }

                msgs.forEach { msg ->
                    val msgId = msg.id.trim()
                    if (msgId.isBlank() || !msgId.matches(validIdRegex)) return@forEach
                    if (msgId in existingMsgIds) return@forEach

                    val safeCutoffMs = (nowMs - 15_000L).coerceAtLeast(1_000_000_000_000L)
                    val safeSentMs = msg.createdAtMillis.takeIf { it in 1L..safeCutoffMs } ?: safeCutoffMs
                    if (msg.senderId == uid && canWriteChat) {
                        val validMediaPath = !msg.storagePath.isNullOrBlank() && (
                            msg.storagePath.startsWith("chat_media/$chatId/") ||
                                msg.storagePath.startsWith("chats/$chatId/") ||
                                (!msg.forwardedFrom.isNullOrBlank() && (
                                    msg.storagePath.startsWith("chat_media/") || msg.storagePath.startsWith("chats/")
                                    ))
                            )
                        val hasValidRemoteMedia = !msg.mediaUrl.isNullOrBlank() &&
                            validMediaPath &&
                            (msg.fileSizeBytes ?: 0L) in 1L..31_457_280L
                        val hasInlineMedia = !msg.mediaBase64.isNullOrBlank() && msg.mediaBase64.length <= 600_000
                        val needsMediaFallback = msg.type in listOf("IMAGE", "VIDEO", "FILE") &&
                            !hasValidRemoteMedia && !hasInlineMedia

                        val effectiveType = if (needsMediaFallback) {
                            "TEXT"
                        } else {
                            msg.type.takeIf {
                                it in listOf("TEXT", "IMAGE", "VIDEO", "AUDIO", "FILE", "POLL", "LOCATION", "SYSTEM")
                            } ?: "TEXT"
                        }
                        val effectiveText = if (needsMediaFallback) {
                            when (msg.type) {
                                "IMAGE" -> msg.text.ifBlank { "📷 صورة (مستعادة من النسخة)" }
                                "VIDEO" -> msg.text.ifBlank { "🎬 فيديو (مستعاد من النسخة)" }
                                "FILE" -> "📎 ${msg.fileName ?: msg.text.ifBlank { "ملف (مستعاد من النسخة)" }}"
                                else -> msg.text
                            }
                        } else {
                            msg.text
                        }

                        val authoritativeParticipants = chatParticipantsMap[chatId]
                            ?.takeIf { uid in it }
                            ?: (msg.participantIds + uid).filter { it.isNotBlank() }.distinct().take(200)
                        val msgPayload = mutableMapOf<String, Any?>(
                            "messageId" to msgId.take(128),
                            "chatId" to chatId,
                            "senderId" to uid,
                            "senderName" to msg.senderName.ifBlank { currentProfile?.displayName ?: "مستخدم وصال" }.take(60),
                            "participantIds" to authoritativeParticipants,
                            "type" to effectiveType,
                            "text" to effectiveText.take(4000),
                            "mediaUrl" to if (!needsMediaFallback) msg.mediaUrl?.take(1000) else null,
                            "storagePath" to if (!needsMediaFallback && validMediaPath) msg.storagePath?.take(300) else null,
                            "mediaBase64" to if (!needsMediaFallback && hasInlineMedia) msg.mediaBase64 else null,
                            "thumbnailUrl" to msg.thumbnailUrl?.take(1000),
                            "fileName" to msg.fileName?.take(160),
                            "mimeType" to msg.mimeType?.take(100),
                            "fileSizeBytes" to if (hasValidRemoteMedia) msg.fileSizeBytes else null,
                            "durationMs" to msg.durationMs?.let { d ->
                                if (effectiveType == "AUDIO") d.coerceIn(0L, 120_000L) else d.coerceIn(0L, 3_600_000L)
                            },
                            "waveform" to msg.waveform?.take(64),
                            "replyToId" to msg.replyToId?.take(128),
                            "replyPreview" to msg.replyPreview?.take(160),
                            "forwardedFrom" to msg.forwardedFrom?.take(60),
                            "locationLat" to msg.locationLat?.takeIf { it in -90.0..90.0 },
                            "locationLng" to msg.locationLng?.takeIf { it in -180.0..180.0 },
                            "locationLabel" to msg.locationLabel?.take(160),
                            "important" to msg.important,
                            "edited" to msg.edited,
                            "deliveredTo" to listOf(uid),
                            "readBy" to listOf(uid),
                            "deleted" to msg.deleted,
                            "createdAt" to Timestamp(Date(safeSentMs)),
                        ).filterValues { it != null }

                        runCatching {
                            db.collection("chats").document(chatId).collection("messages").document(msgId)
                                .set(msgPayload).await()
                            existingMsgIds.add(msgId)
                            restoredOwnMessages++
                        }
                    } else if (msg.senderId.isNotBlank() && msg.senderId.matches(validIdRegex)) {
                        val archiveId = "${chatId}__${msgId}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
                        if (archiveId in existingRestoredIds) return@forEach
                        val archivePayload = mutableMapOf<String, Any?>(
                            "originalMessageId" to msgId.take(128),
                            "chatId" to chatId,
                            "chatTitle" to (chatTitleMap[chatId] ?: "محادثة وصال").take(80),
                            "senderId" to msg.senderId.take(128),
                            "senderName" to msg.senderName.ifBlank { "مستخدم وصال" }.take(60),
                            "type" to msg.type.takeIf {
                                it in listOf("TEXT", "IMAGE", "VIDEO", "AUDIO", "FILE", "POLL", "LOCATION", "SYSTEM")
                            }.orEmpty().ifBlank { "TEXT" },
                            "text" to msg.text.ifBlank {
                                when (msg.type) {
                                    "IMAGE" -> "📷 صورة"
                                    "VIDEO" -> "🎬 فيديو"
                                    "AUDIO" -> "🎤 رسالة صوتية"
                                    "FILE" -> "📎 ${msg.fileName ?: "ملف"}"
                                    else -> ""
                                }
                            }.take(4000),
                            "mediaUrl" to msg.mediaUrl?.take(1000),
                            "fileName" to msg.fileName?.take(160),
                            "sentAtMillis" to safeSentMs,
                            "backupId" to backup.id.ifBlank { "backup" }.take(128),
                            "createdAt" to FieldValue.serverTimestamp(),
                        ).filterValues { it != null }

                        runCatching {
                            db.collection("users").document(uid).collection("restoredMessages").document(archiveId)
                                .set(archivePayload).await()
                            existingRestoredIds.add(archiveId)
                            archivedPeerMessages++
                        }
                    }
                }
            }

            Result.success(
                RestoreMergeSummary(
                    mergedChats = mergedChats,
                    restoredOwnMessages = restoredOwnMessages,
                    archivedPeerMessages = archivedPeerMessages,
                    mergedContacts = mergedContacts,
                    mergedFolders = mergedFolders.size,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun deleteCloudBackup(backupId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val backupRef = db.collection("users").document(uid).collection("backups").document(backupId)
            runCatching {
                val chunks = backupRef.collection("chunks").get().await()
                chunks.documents.chunked(200).forEach { batchDocs ->
                    val batch = db.batch()
                    batchDocs.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            backupRef.delete().await()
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

    suspend fun updatePresenceStatus(
        status: PresenceStatus,
        customText: String,
    ): Result<Unit> {
        val cleanText = customText.trim().take(60)
        return try {
            val uid = requireUserId()
            ensureProfileDocsReadyForUpdate(uid)
            val showOnline = status.showsOnlineDot
            db.collection("users").document(uid).update(
                mapOf(
                    "onlineStatus" to status.name,
                    "presenceStatus" to status.name,
                    "customStatusText" to cleanText,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            db.collection("directory").document(uid).update(
                mapOf(
                    "online" to showOnline,
                    "presenceStatus" to status.name,
                    "customStatusText" to cleanText,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateAdvancedProfile(
        profileTheme: String,
        profileCoverBase64: String? = null,
        clearCover: Boolean = false,
        profileLinks: List<String> = emptyList(),
        profileBadge: String = "NONE",
        avatarFrame: String = "CLASSIC",
    ): Result<Unit> {
        val cleanTheme = profileTheme.trim().ifBlank { "DEFAULT" }.take(40)
        val cleanBadge = ProfileBadgePreset.fromRaw(profileBadge).name
        val cleanFrame = AvatarFramePreset.fromRaw(avatarFrame).name
        val cleanLinks = profileLinks
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { raw ->
                if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
                    raw
                } else {
                    "https://$raw"
                }
            }
            .distinct()
            .take(3)
        return try {
            val uid = requireUserId()
            ensureProfileDocsReadyForUpdate(uid)
            val userUpdates = mutableMapOf<String, Any>(
                "profileTheme" to cleanTheme,
                "profileBadge" to cleanBadge,
                "avatarFrame" to cleanFrame,
                "profileLinks" to cleanLinks,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val dirUpdates = mutableMapOf<String, Any>(
                "profileTheme" to cleanTheme,
                "profileBadge" to cleanBadge,
                "avatarFrame" to cleanFrame,
                "profileLinks" to cleanLinks,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (clearCover) {
                userUpdates["profileCoverBase64"] = ""
                dirUpdates["profileCoverBase64"] = ""
            } else if (!profileCoverBase64.isNullOrBlank()) {
                val safeCover = profileCoverBase64.take(245_000)
                userUpdates["profileCoverBase64"] = safeCover
                dirUpdates["profileCoverBase64"] = safeCover
            }
            db.collection("users").document(uid).update(userUpdates).await()
            db.collection("directory").document(uid).update(dirUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun updateOnlinePresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            withTimeoutOrNull(1_500L) {
                db.collection("directory").document(uid).update(
                    mapOf(
                        "online" to online,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            withTimeoutOrNull(1_500L) {
                runCatching {
                    db.collection("users").document(uid).update(
                        mapOf(
                            "onlineStatus" to if (online) "ONLINE" else "OFFLINE",
                            "lastSeen" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!FirestoreProvider.isOfflineOrTransient(e)) {
                handleFirestoreError(e, OperationType.UPDATE, "directory/$uid")
            }
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(credentialManager: CredentialManager): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val user = auth.currentUser ?: return@withContext Result.failure(IllegalStateException("لا يوجد حساب مسجل"))
            val lastSignInMs = user.metadata?.lastSignInTimestamp ?: 0L
            if (lastSignInMs > 0L && (System.currentTimeMillis() - lastSignInMs) > 4L * 60_000L) {
                return@withContext Result.failure(
                    IllegalStateException("لأسباب أمنية، يرجى تسجيل الخروج وإعادة تسجيل الدخول مجدداً ثم المحاولة لحذف الحساب")
                )
            }
            val uid = user.uid
            // Clean username mapping, backups, sessions, bookmarks, notifications then user docs
            runCatching {
                val userDoc = db.collection("users").document(uid).get().await()
                extractOwnedAvatarStoragePath(userDoc.getString("photoUrl"), uid)?.let { avatarPath ->
                    runCatching { storageRepository.deleteObject(avatarPath) }
                }
                val normalized = userDoc.getString("normalizedUsername")
                    ?: userDoc.getString("username")?.lowercase()
                if (!normalized.isNullOrBlank()) {
                    val usernameRef = db.collection("usernames").document(normalized)
                    val usernameSnap = usernameRef.get().await()
                    if (usernameSnap.exists() && usernameSnap.getString("uid") == uid) {
                        usernameRef.delete().await()
                    }
                }
                suspend fun deleteQueryDocsInBatches(docs: List<com.google.firebase.firestore.DocumentSnapshot>) {
                    docs.chunked(200).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { batch.delete(it.reference) }
                        batch.commit().await()
                    }
                }
                val backups = db.collection("users").document(uid).collection("backups").get().await()
                backups.documents.forEach { backupDoc ->
                    val chunks = backupDoc.reference.collection("chunks").get().await()
                    deleteQueryDocsInBatches(chunks.documents)
                    backupDoc.reference.delete().await()
                }
                listOf(
                    "restoredMessages",
                    "scheduledMessages",
                    "outboxMessages",
                    "sessions",
                    "bookmarks",
                    "notifications",
                    "contacts",
                ).forEach { subCol ->
                    val snap = db.collection("users").document(uid).collection(subCol).get().await()
                    deleteQueryDocsInBatches(snap.documents)
                }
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

    suspend fun prepareRemoteSignOut(uid: String) {
        withContext(NonCancellable) {
            if (uid.isNotBlank()) {
                runCatching {
                    withTimeoutOrNull(1_500L) {
                        db.collection("users").document(uid).update("fcmToken", FieldValue.delete()).await()
                    }
                }
            }
            try {
                updateOnlinePresence(false)
            } catch (_: Exception) {
            }
        }
    }

    suspend fun signOut(
        credentialManager: CredentialManager,
        themePreferencesRepository: ThemePreferencesRepository? = null,
    ) {
        withContext(NonCancellable) {
            val uid = auth.currentUser?.uid
            if (!uid.isNullOrBlank()) {
                prepareRemoteSignOut(uid)
            }
            runCatching { themePreferencesRepository?.setAutoSignInSuppressed(true) }
            runCatching { themePreferencesRepository?.setGuestModeActive(false) }
            runCatching { themePreferencesRepository?.clearCachedAuthSession() }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }

    companion object {
        internal fun extractOwnedAvatarStoragePath(photoUrl: String?, uid: String): String? {
            val cleanUid = uid.trim()
            if (cleanUid.isBlank()) return null
            val raw = photoUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
            val withoutQuery = raw.substringBefore('?').substringBefore('#')
            val markers = listOf(
                "/storage/v1/object/public/wesal-avatars/",
                "/storage/v1/object/sign/wesal-avatars/",
                "/object/public/wesal-avatars/",
                "/object/sign/wesal-avatars/",
            )
            val matchedMarker = markers.firstOrNull { withoutQuery.contains(it) }
            val extracted = when {
                matchedMarker != null -> withoutQuery.substringAfter(matchedMarker)
                withoutQuery.startsWith("avatars/") -> withoutQuery
                else -> return null
            }.trimStart('/')
            if (!extracted.startsWith("avatars/$cleanUid/") ||
                extracted.contains("..") ||
                extracted.contains("\\")
            ) {
                return null
            }
            return extracted
        }
    }
}
