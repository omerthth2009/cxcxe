package com.example.data.repository

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.firestore.FirestoreProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AppNotification
import com.example.data.model.AppNotificationType
import com.example.data.model.BackupRecord
import com.example.data.model.BookmarkedMessage
import com.example.data.model.CallRecord
import com.example.data.model.ContactRecord
import com.example.data.model.ContactRequest
import com.example.data.model.ContactRequestStatus
import com.example.data.model.CustomFolder
import com.example.data.model.DirectoryUser
import com.example.data.model.EmailPolicy
import com.example.data.model.Message
import com.example.data.model.PresenceStatus
import com.example.data.model.PrivateUser
import com.example.data.model.SessionRecord
import com.example.data.model.StoryPrivacy
import com.example.data.model.UsernameAvailability
import com.example.data.model.UsernamePolicy
import com.example.data.model.UsernameValidationResult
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
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
        FirestoreProvider.getInstance(context)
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

            val privateRef = db.collection("users").document(uid)
            val existingPrivate = FirestoreProvider.getDocumentWithCacheFallback(privateRef, timeoutMs = 2_000L)
                ?: return Result.failure(IllegalStateException("تعذر الوصول للخادم أو الذاكرة المحلية لتجهيز الحساب، تحقق من الاتصال بالإنترنت"))
            var showOnline = true
            var showPhoto = true
            var existingUsername: String? = null
            var existingNormalized: String? = null

            if (!existingPrivate.exists()) {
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
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                withTimeoutOrNull(2_000L) {
                    privateRef.set(payload.filterValues { it != null }).await()
                }
            } else {
                val obj = existingPrivate.toObject(PrivateUser::class.java)
                showOnline = obj?.lastSeenPrivacy != "NOBODY"
                showPhoto = obj?.profilePhotoPrivacy != "NOBODY"
                existingUsername = obj?.username?.takeIf { it.isNotBlank() }
                existingNormalized = obj?.normalizedUsername?.takeIf { it.isNotBlank() }
                val updates = mutableMapOf<String, Any>(
                    "onlineStatus" to if (showOnline) "ONLINE" else "OFFLINE",
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (obj?.email.isNullOrBlank() && safeEmail != null) {
                    updates["email"] = safeEmail
                }
                if (safePhoto != null) updates["photoUrl"] = safePhoto
                withTimeoutOrNull(1_800L) {
                    privateRef.update(updates).await()
                }
            }

            val dirRef = db.collection("directory").document(uid)
            val existingDir = FirestoreProvider.getDocumentWithCacheFallback(dirRef, timeoutMs = 1_800L)
            val canAttachClaimedUsername = !existingUsername.isNullOrBlank() && !existingNormalized.isNullOrBlank()
            if (existingDir != null && !existingDir.exists()) {
                val dirPayload = mutableMapOf<String, Any?>(
                    "uid" to uid,
                    "displayName" to safeName,
                    "searchName" to safeSearchName,
                    "about" to "متاح على وصال",
                    "avatarColorIndex" to colorIdx,
                    "photoUrl" to safePhoto,
                    "online" to showOnline,
                    "discoverable" to true,
                    "showOnlineStatus" to showOnline,
                    "showPhoto" to showPhoto,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (canAttachClaimedUsername) {
                    dirPayload["username"] = existingUsername
                    dirPayload["normalizedUsername"] = existingNormalized
                    dirPayload["searchUsername"] = existingNormalized
                }
                withTimeoutOrNull(1_500L) {
                    dirRef.set(dirPayload.filterValues { it != null }).await()
                }
            } else if (existingDir != null) {
                val resolvedDirName = existingDir.getString("displayName")
                    ?.takeIf { it.isNotBlank() }
                    ?: existingPrivate.getString("displayName")?.takeIf { it.isNotBlank() }
                    ?: safeName
                val dirUpdates = mutableMapOf<String, Any>(
                    "online" to showOnline,
                    "showOnlineStatus" to showOnline,
                    "showPhoto" to showPhoto,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (existingDir.getString("displayName").isNullOrBlank()) {
                    dirUpdates["displayName"] = resolvedDirName
                    dirUpdates["searchName"] = resolvedDirName.lowercase()
                } else if (existingDir.getString("searchName").isNullOrBlank()) {
                    dirUpdates["searchName"] = resolvedDirName.lowercase()
                }
                if (!existingDir.contains("discoverable")) {
                    dirUpdates["discoverable"] = true
                }
                if (canAttachClaimedUsername) {
                    val dirNorm = existingDir.getString("normalizedUsername")
                    val dirUser = existingDir.getString("username")
                    if (dirNorm != existingNormalized || dirUser != existingUsername || existingDir.getString("searchUsername").isNullOrBlank()) {
                        dirUpdates["username"] = existingUsername!!
                        dirUpdates["normalizedUsername"] = existingNormalized!!
                        dirUpdates["searchUsername"] = existingNormalized
                    }
                }
                if (safePhoto != null) dirUpdates["photoUrl"] = safePhoto
                withTimeoutOrNull(1_200L) {
                    dirRef.update(dirUpdates).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$privatePath & $directoryPath")
            Result.failure(e)
        }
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
            val snap = db.collection("usernames").document(valid.normalizedUsername).get().await()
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

            db.runTransaction { transaction ->
                // All reads must precede all writes in Firestore transactions
                val userSnap = transaction.get(userRef)
                val dirSnap = transaction.get(dirRef)
                val targetUsernameSnap = transaction.get(targetUsernameRef)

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
                    if (oldUsernameRef != null && oldUsernameSnap != null && oldUsernameSnap.exists() && oldUsernameSnap.getString("uid") == uid) {
                        transaction.delete(oldUsernameRef)
                    }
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
                    } else if (!photoBase64.isNullOrBlank()) {
                        userUpdates["photoBase64"] = photoBase64.take(180_000)
                    }
                    transaction.update(userRef, userUpdates)
                } else {
                    val newUserPayload = mutableMapOf<String, Any?>(
                        "uid" to uid,
                        "displayName" to safeEffectiveName,
                        "username" to valid.username,
                        "normalizedUsername" to valid.normalizedUsername,
                        "email" to safeEmail,
                        "about" to effectiveAbout,
                        "photoUrl" to safePhotoUrl,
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
                    } else if (!photoBase64.isNullOrBlank()) {
                        dirUpdates["photoBase64"] = photoBase64.take(180_000)
                    }
                    transaction.update(dirRef, dirUpdates)
                } else {
                    val newDirPayload = mutableMapOf<String, Any?>(
                        "uid" to uid,
                        "displayName" to safeEffectiveName,
                        "searchName" to safeEffectiveName.lowercase().take(60),
                        "username" to valid.username,
                        "normalizedUsername" to valid.normalizedUsername,
                        "searchUsername" to valid.normalizedUsername,
                        "about" to effectiveAbout,
                        "avatarColorIndex" to colorIdx,
                        "photoUrl" to safePhotoUrl,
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
            val userRef = db.collection("users").document(uid)
            val dirRef = db.collection("directory").document(uid)
            val userSnap = userRef.get().await()
            val dirSnap = dirRef.get().await()
            if (!userSnap.exists() || !dirSnap.exists()) {
                auth.currentUser?.let { ensureUserProfileSynced(it) }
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
            } else if (!photoBase64.isNullOrBlank()) {
                userUpdates["photoBase64"] = photoBase64.take(180_000)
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
            } else if (!photoBase64.isNullOrBlank()) {
                dirUpdates["photoBase64"] = photoBase64.take(180_000)
            }
            dirRef.update(dirUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (!snap.exists()) {
                auth.currentUser?.let { ensureUserProfileSynced(it) }
            }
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
        val maxItems = when (fieldName) {
            "savedContactIds" -> 500
            "recentDiscoveredIds" -> 50
            else -> 100
        }
        return try {
            val uid = requireUserId()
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

    fun observeContacts(uid: String): Flow<List<ContactRecord>> =
        db.collection("users").document(uid).collection("contacts")
            .snapshots()
            .map { snapshot ->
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

    fun observeIncomingContactRequests(uid: String): Flow<List<ContactRequest>> =
        db.collection("contact_requests")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snapshot ->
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

    fun observeOutgoingContactRequests(uid: String): Flow<List<ContactRequest>> =
        db.collection("contact_requests")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snapshot ->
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

            val batch = db.batch()
            val reqRef = db.collection("contact_requests").document(reqId)
            batch.update(
                reqRef,
                mapOf(
                    "status" to ContactRequestStatus.ACCEPTED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val myContactRef = db.collection("users").document(myUid).collection("contacts").document(peerUid)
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
            val peerContactRef = db.collection("users").document(peerUid).collection("contacts").document(myUid)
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
            batch.update(
                db.collection("users").document(myUid),
                mapOf(
                    "savedContactIds" to FieldValue.arrayUnion(peerUid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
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
                withTimeoutOrNull(1_500L) {
                    db.collection("users").document(uid).update(
                        mapOf(
                            "fcmToken" to token,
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

    suspend fun recordRecentlyDiscovered(
        peerUid: String,
        currentList: List<String>,
    ): Result<Unit> {
        val myUid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (peerUid.isBlank() || peerUid == myUid) return Result.success(Unit)
        return try {
            val nextList = (listOf(peerUid) + currentList.filterNot { it == peerUid }).distinct().take(25)
            if (nextList == currentList) return Result.success(Unit)
            db.collection("users").document(myUid).update(
                mapOf(
                    "recentDiscoveredIds" to nextList,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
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
                put("storyPrivacyDefault", profile?.storyPrivacyDefault ?: "CONTACTS")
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
                "storyPrivacyDefault" to obj.optString("storyPrivacyDefault", "CONTACTS"),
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

    suspend fun updatePresenceStatus(
        status: PresenceStatus,
        customText: String,
    ): Result<Unit> {
        val cleanText = customText.trim().take(60)
        return try {
            val uid = requireUserId()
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
    ): Result<Unit> {
        val cleanTheme = profileTheme.trim().ifBlank { "DEFAULT" }.take(40)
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
            val userUpdates = mutableMapOf<String, Any>(
                "profileTheme" to cleanTheme,
                "profileLinks" to cleanLinks,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val dirUpdates = mutableMapOf<String, Any>(
                "profileTheme" to cleanTheme,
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

    suspend fun deleteAccount(credentialManager: CredentialManager): Result<Unit> {
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("لا يوجد حساب مسجل"))
            val uid = user.uid
            // Clean username mapping, backups, sessions, bookmarks, notifications then user docs
            runCatching {
                val userDoc = db.collection("users").document(uid).get().await()
                val normalized = userDoc.getString("normalizedUsername")
                    ?: userDoc.getString("username")?.lowercase()
                if (!normalized.isNullOrBlank()) {
                    val usernameRef = db.collection("usernames").document(normalized)
                    val usernameSnap = usernameRef.get().await()
                    if (usernameSnap.exists() && usernameSnap.getString("uid") == uid) {
                        usernameRef.delete().await()
                    }
                }
                val backups = db.collection("users").document(uid).collection("backups").get().await()
                backups.documents.forEach { it.reference.delete().await() }
                val sessions = db.collection("users").document(uid).collection("sessions").get().await()
                sessions.documents.forEach { it.reference.delete().await() }
                val bookmarks = db.collection("users").document(uid).collection("bookmarks").get().await()
                bookmarks.documents.forEach { it.reference.delete().await() }
                val notifications = db.collection("users").document(uid).collection("notifications").get().await()
                notifications.documents.forEach { it.reference.delete().await() }
                val contacts = db.collection("users").document(uid).collection("contacts").get().await()
                contacts.documents.forEach { it.reference.delete().await() }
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
            val uid = auth.currentUser?.uid
            if (uid != null) {
                runCatching {
                    db.collection("users").document(uid).update("fcmToken", FieldValue.delete()).await()
                }
            }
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
