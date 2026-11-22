package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.Chat
import com.example.data.model.ChatType
import com.example.data.model.DirectoryUser
import com.example.data.model.GroupActivity
import com.example.data.model.GroupActivityType
import com.example.data.model.Message
import com.example.data.model.MessageType
import com.example.data.model.OutboxMessage
import com.example.data.model.OutboxStatus
import com.example.data.model.RsvpResponse
import com.example.data.model.ScheduledMessage
import com.example.data.model.UsernameLookupState
import com.example.data.model.UsernamePolicy
import com.example.data.model.UsernameValidationResult
import com.example.data.work.OutboxProcessingResult
import com.example.data.work.OutboxRetryClassifier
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Date
import java.util.UUID

class ChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    @Volatile
    private var maxKnownServerTimeMs: Long = 0L

    private fun recordServerTime(timestamp: Timestamp?) {
        val ms = timestamp?.toDate()?.time ?: return
        if (ms > maxKnownServerTimeMs) {
            maxKnownServerTimeMs = ms
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")

    fun observeDirectoryUsers(): Flow<List<DirectoryUser>> = flow {
        val uid = requireUserId()
        val path = "directory"
        emitAll(
            db.collection(path)
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DirectoryUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.displayName }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDirectoryUser(targetUid: String): Flow<DirectoryUser?> = flow {
        val uid = requireUserId()
        if (targetUid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "directory/$targetUid"
        emitAll(
            db.collection("directory").document(targetUid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        DirectoryUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getDirectoryUsersByIds(uids: List<String>): Map<String, DirectoryUser> {
        val cleanIds = uids.filter { it.isNotBlank() }.distinct().take(60)
        if (cleanIds.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, DirectoryUser>()
        for (targetUid in cleanIds) {
            runCatching {
                val snap = db.collection("directory").document(targetUid).get().await()
                val user = snap.toObject(DirectoryUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (user != null) result[targetUid] = user
            }
        }
        return result
    }

    suspend fun findUserByUsername(rawQuery: String): UsernameLookupState {
        val validation = UsernamePolicy.validate(rawQuery)
        if (validation is UsernameValidationResult.Invalid) {
            return UsernameLookupState.InvalidFormat(validation.message)
        }
        val valid = validation as UsernameValidationResult.Valid
        return try {
            requireUserId()
            val mappingSnap = db.collection("usernames").document(valid.normalizedUsername).get().await()
            if (!mappingSnap.exists()) {
                return UsernameLookupState.NotFound(valid.normalizedUsername)
            }
            val targetUid = mappingSnap.getString("uid")?.takeIf { it.isNotBlank() }
                ?: return UsernameLookupState.NotFound(valid.normalizedUsername)

            val dirSnap = db.collection("directory").document(targetUid).get().await()
            val dirUser = dirSnap.toObject(
                DirectoryUser::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: DirectoryUser(
                uid = targetUid,
                displayName = "@${mappingSnap.getString("username") ?: valid.username}",
                username = mappingSnap.getString("username") ?: valid.username,
                normalizedUsername = valid.normalizedUsername,
                discoverable = false,
            )

            UsernameLookupState.Found(user = dirUser, normalizedQuery = valid.normalizedUsername)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/${valid.normalizedUsername}")
            UsernameLookupState.Error(
                message = "تعذر البحث عن المستخدم. تحقق من اتصالك بالإنترنت ثم حاول مجدداً.",
                lastQuery = valid.normalizedUsername,
            )
        }
    }

    fun observeUserChats(uid: String): Flow<List<Chat>> =
        db.collection("chats")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Chat::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.lastMessageAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "chats")
                }
                throw error
            }

    fun observePublicChannels(uid: String): Flow<List<Chat>> =
        db.collection("chats")
            .whereEqualTo("type", "CHANNEL")
            .whereEqualTo("publicChannel", true)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Chat::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.effectiveMemberCount() }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "chats/channels")
                }
                throw error
            }

    fun observeChat(chatId: String, uid: String): Flow<Chat?> =
        db.collection("chats").document(chatId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.also {
                    if (!snapshot.metadata.hasPendingWrites()) {
                        recordServerTime(it.updatedAt ?: it.lastMessageAt)
                    }
                }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.GET, "chats/$chatId")
                }
                throw error
            }

    suspend fun getChatById(chatId: String): Chat? {
        if (chatId.isBlank()) return null
        return try {
            requireUserId()
            val snap = db.collection("chats").document(chatId).get().await()
            snap.toObject(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.also {
                recordServerTime(it.updatedAt ?: it.lastMessageAt)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "chats/$chatId")
            null
        }
    }

    fun observeMessages(chatId: String, uid: String): Flow<List<Message>> =
        db.collection("chats").document(chatId).collection("messages")
            .snapshots()
            .map { snapshot ->
                val nowMillis = System.currentTimeMillis()
                snapshot.toObjects(
                    Message::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                    .also { list ->
                        if (!snapshot.metadata.hasPendingWrites()) {
                            list.lastOrNull()?.createdAt?.let(::recordServerTime)
                        }
                    }
                    .filter { !it.isExpired(nowMillis) }
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "chats/$chatId/messages")
                }
                throw error
            }

    suspend fun searchGlobalMessages(chats: List<Chat>, query: String): List<Pair<Chat, Message>> {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return emptyList()
        auth.currentUser?.uid ?: return emptyList()
        val nowMillis = System.currentTimeMillis()
        val results = mutableListOf<Pair<Chat, Message>>()
        for (chat in chats.take(25)) {
            runCatching {
                val msgs = db.collection("chats").document(chat.id).collection("messages")
                    .get()
                    .await()
                    .toObjects(Message::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                msgs.filter { msg ->
                    !msg.deleted && !msg.isExpired(nowMillis) && (
                        msg.text.lowercase().contains(clean) ||
                            msg.senderName.lowercase().contains(clean) ||
                            msg.fileName?.lowercase()?.contains(clean) == true ||
                            msg.pollQuestion?.lowercase()?.contains(clean) == true
                        )
                }.forEach { results.add(chat to it) }
            }
        }
        return results.sortedByDescending { it.second.createdAt?.toDate()?.time ?: 0L }
    }

    suspend fun getOrCreateDirectChat(
        currentUserName: String,
        peer: DirectoryUser,
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val participantIds = listOf(uid, peer.uid).distinct().sorted()
        val chatId = UsernamePolicy.directChatId(uid, peer.uid)
        val path = "chats/$chatId"

        return try {
            val docRef = db.collection("chats").document(chatId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val names = mutableMapOf(
                    uid to currentUserName.ifBlank { "أنا" }.take(60),
                    peer.uid to peer.displayName.ifBlank { "مستخدم وصال" }.take(60),
                )
                val unread = participantIds.associateWith { 0L }
                val payload = mapOf(
                    "type" to "DIRECT",
                    "title" to "",
                    "description" to "",
                    "participantIds" to participantIds,
                    "participantNames" to names,
                    "adminIds" to participantIds,
                    "lastMessageText" to "",
                    "lastMessageType" to "TEXT",
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to unread,
                    "pinnedMessageId" to "",
                    "pinnedMessagePreview" to "",
                    "typingUsers" to emptyMap<String, Any>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        currentUserName: String,
        groupTitle: String,
        selectedPeers: List<DirectoryUser>,
        description: String = "",
    ): Result<String> {
        val cleanTitle = groupTitle.trim().take(80)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم للمجموعة"))
        }
        if (selectedPeers.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى اختيار عضو واحد على الأقل"))
        }
        return try {
            val uid = requireUserId()
            val participantIds = (listOf(uid) + selectedPeers.map { it.uid }).distinct().take(200)
            val names = mutableMapOf(uid to currentUserName.ifBlank { "أنا" }.take(60))
            selectedPeers.forEach { peer ->
                names[peer.uid] = peer.displayName.ifBlank { "مستخدم وصال" }.take(60)
            }
            val unread = participantIds.associateWith { 0L }
            val inviteCode = "GRP_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
            val docRef = db.collection("chats").document()
            val payload = mapOf(
                "type" to "GROUP",
                "title" to cleanTitle,
                "description" to description.trim().take(240),
                "participantIds" to participantIds,
                "participantNames" to names,
                "adminIds" to listOf(uid),
                "publicChannel" to false,
                "inviteCode" to inviteCode,
                "memberPermissions" to mapOf(
                    "sendMessages" to true,
                    "createPolls" to true,
                    "addMembers" to false,
                ),
                "subscriberCount" to participantIds.size.toLong(),
                "lastMessageText" to "تم إنشاء المجموعة",
                "lastMessageType" to "SYSTEM",
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to unread,
                "pinnedMessageId" to "",
                "pinnedMessagePreview" to "",
                "typingUsers" to emptyMap<String, Any>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            registerInviteIndex(inviteCode, docRef.id, cleanTitle, "GROUP", uid)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats")
            Result.failure(e)
        }
    }

    suspend fun createChannel(
        currentUserName: String,
        title: String,
        description: String,
        handle: String,
        publicChannel: Boolean,
    ): Result<String> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم للقناة"))
        }
        return try {
            val uid = requireUserId()
            val cleanHandle = handle.trim().lowercase().replace(Regex("[^a-z0-9_]"), "").take(38)
                .ifBlank { "chan_${UUID.randomUUID().toString().take(6)}" }
            val inviteCode = "CHN_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
            val docRef = db.collection("chats").document()
            val payload = mapOf(
                "type" to "CHANNEL",
                "title" to cleanTitle,
                "description" to description.trim().take(240),
                "participantIds" to listOf(uid),
                "participantNames" to mapOf(uid to currentUserName.ifBlank { "مشرف القناة" }.take(60)),
                "adminIds" to listOf(uid),
                "publicChannel" to publicChannel,
                "channelHandle" to cleanHandle,
                "inviteCode" to inviteCode,
                "subscriberCount" to 1L,
                "lastMessageText" to if (publicChannel) "قناة عامة جديدة على وصال" else "قناة خاصة جديدة على وصال",
                "lastMessageType" to "SYSTEM",
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to mapOf(uid to 0L),
                "pinnedMessageId" to "",
                "pinnedMessagePreview" to "",
                "typingUsers" to emptyMap<String, Any>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            registerInviteIndex(inviteCode, docRef.id, cleanTitle, "CHANNEL", uid)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats")
            Result.failure(e)
        }
    }

    private suspend fun registerInviteIndex(
        inviteCode: String,
        chatId: String,
        title: String,
        chatType: String,
        uid: String,
    ) {
        runCatching {
            db.collection("invites").document(inviteCode).set(
                mapOf(
                    "chatId" to chatId,
                    "chatTitle" to title.take(80),
                    "chatType" to chatType,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    suspend fun subscribeToChannel(chat: Chat, userName: String): Result<String> {
        return try {
            val uid = requireUserId()
            if (uid in chat.participantIds) return Result.success(chat.id)
            val nextIds = (chat.participantIds + uid).distinct().take(200)
            val nextNames = chat.participantNames.toMutableMap().apply {
                put(uid, userName.ifBlank { "مشترك" }.take(60))
            }
            val nextUnread = chat.unreadCounts.toMutableMap().apply { put(uid, 0L) }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "participantIds" to nextIds,
                    "participantNames" to nextNames,
                    "unreadCounts" to nextUnread,
                    "subscriberCount" to nextIds.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(chat.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun joinByInviteCode(rawCode: String, userName: String): Result<String> {
        val code = rawCode.trim().substringAfterLast("/").uppercase()
        if (!code.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
            return Result.failure(IllegalArgumentException("رمز الدعوة غير صالح"))
        }
        return try {
            val uid = requireUserId()
            val inviteSnap = db.collection("invites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("لم يتم العثور على رابط الدعوة أو انتهت صلاحيته"))
            }
            val chatId = inviteSnap.getString("chatId") ?: return Result.failure(IllegalStateException("دعوة غير صالحة"))
            val chatSnap = db.collection("chats").document(chatId).get().await()
            val chat = chatSnap.toObject(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("المحادثة غير موجودة"))
            if (uid in chat.participantIds) return Result.success(chatId)
            val nextIds = (chat.participantIds + uid).distinct().take(200)
            val nextNames = chat.participantNames.toMutableMap().apply {
                put(uid, userName.ifBlank { "عضو جديد" }.take(60))
            }
            val nextUnread = chat.unreadCounts.toMutableMap().apply { put(uid, 0L) }
            db.collection("chats").document(chatId).update(
                mapOf(
                    "participantIds" to nextIds,
                    "participantNames" to nextNames,
                    "unreadCounts" to nextUnread,
                    "subscriberCount" to nextIds.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "invites/$code")
            Result.failure(e)
        }
    }

    suspend fun leaveChatOrChannel(chat: Chat): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (chat.participantIds.size <= 1) {
                return Result.failure(IllegalArgumentException("أنت العضو الوحيد في هذه المحادثة"))
            }
            val nextIds = chat.participantIds.filterNot { it == uid }
            val nextNames = chat.participantNames.toMutableMap().apply { remove(uid) }
            val nextAdmins = chat.adminIds.filterNot { it == uid }.ifEmpty { listOf(nextIds.first()) }
            val nextUnread = chat.unreadCounts.toMutableMap().apply { remove(uid) }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "participantIds" to nextIds,
                    "participantNames" to nextNames,
                    "adminIds" to nextAdmins,
                    "unreadCounts" to nextUnread,
                    "subscriberCount" to nextIds.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun regenerateInviteCode(chat: Chat): Result<String> {
        return try {
            val uid = requireUserId()
            val oldCode = chat.inviteCode
            val newCode = "${if (chat.resolvedType() == ChatType.CHANNEL) "CHN" else "GRP"}_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "inviteCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            if (!oldCode.isNullOrBlank()) {
                runCatching { db.collection("invites").document(oldCode).delete().await() }
            }
            registerInviteIndex(newCode, chat.id, chat.title, chat.type, uid)
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chat: Chat,
        senderName: String,
        type: MessageType,
        text: String,
        mediaBase64: String? = null,
        thumbnailBase64: String? = null,
        fileName: String? = null,
        mimeType: String? = null,
        fileSizeBytes: Long? = null,
        durationMs: Long? = null,
        waveform: List<Long>? = null,
        replyToId: String? = null,
        replyPreview: String? = null,
        forwardedFrom: String? = null,
        pollQuestion: String? = null,
        pollOptions: List<String>? = null,
        pollAnonymous: Boolean? = null,
        pollMultiChoice: Boolean? = null,
        important: Boolean = false,
        ephemeral: Boolean = false,
        locationLat: Double? = null,
        locationLng: Double? = null,
        locationLabel: String? = null,
        expiresAt: Timestamp? = null,
        messageId: String? = null,
    ): Result<Unit> {
        val cleanText = text.trim().take(4000)
        if (type == MessageType.TEXT && cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("الرسالة فارغة"))
        }
        if (type == MessageType.LOCATION && (locationLat == null || locationLng == null)) {
            return Result.failure(IllegalArgumentException("تعذر تحديد إحداثيات الموقع"))
        }
        if (mediaBase64 != null && mediaBase64.length > 600_000) {
            return Result.failure(IllegalArgumentException("حجم المرفق يتجاوز الحد المسموح"))
        }
        val chatId = chat.id
        if (chatId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرف المحادثة غير صالح"))
        }

        return try {
            val uid = requireUserId()
            if (!chat.canPost(uid)) {
                return Result.failure(IllegalStateException("النشر متاح للمشرفين فقط"))
            }
            val baseNowMs = maxOf(System.currentTimeMillis(), maxKnownServerTimeMs)
            val effectiveExpiresAt = expiresAt ?: if (chat.disappearAfterSeconds > 0L) {
                Timestamp(Date(baseNowMs + (chat.disappearAfterSeconds * 1000L).coerceAtLeast(60_000L)))
            } else {
                null
            }
            val chatRef = db.collection("chats").document(chatId)
            val messageRef = if (!messageId.isNullOrBlank()) {
                chatRef.collection("messages").document(messageId)
            } else {
                chatRef.collection("messages").document()
            }
            val messagePayload = mapOf(
                "chatId" to chatId,
                "senderId" to uid,
                "senderName" to senderName.ifBlank { "مستخدم وصال" }.take(60),
                "participantIds" to chat.participantIds,
                "type" to type.name,
                "text" to cleanText,
                "mediaBase64" to mediaBase64,
                "thumbnailBase64" to thumbnailBase64,
                "fileName" to fileName?.take(160),
                "mimeType" to mimeType?.take(100),
                "fileSizeBytes" to fileSizeBytes?.coerceIn(0L, 5_000_000L),
                "durationMs" to durationMs?.coerceIn(0L, 300_000L),
                "waveform" to waveform?.take(64),
                "replyToId" to replyToId?.take(128),
                "replyPreview" to replyPreview?.take(160),
                "forwardedFrom" to forwardedFrom?.take(60),
                "reactions" to emptyMap<String, String>(),
                "pollQuestion" to pollQuestion?.trim()?.take(240),
                "pollOptions" to pollOptions?.map { it.trim().take(80) }?.filter { it.isNotEmpty() }?.take(10),
                "pollVotes" to if (type == MessageType.POLL) emptyMap<String, String>() else null,
                "pollAnonymous" to pollAnonymous,
                "pollMultiChoice" to pollMultiChoice,
                "pollClosed" to if (type == MessageType.POLL) false else null,
                "viewedBy" to if (chat.resolvedType() == ChatType.CHANNEL) listOf(uid) else null,
                "viewCount" to if (chat.resolvedType() == ChatType.CHANNEL) 1L else null,
                "important" to important,
                "ephemeral" to ephemeral,
                "revealedBy" to if (ephemeral) emptyList<String>() else null,
                "locationLat" to locationLat?.coerceIn(-90.0, 90.0),
                "locationLng" to locationLng?.coerceIn(-180.0, 180.0),
                "locationLabel" to locationLabel?.trim()?.take(160),
                "editHistory" to emptyList<String>(),
                "expiresAt" to effectiveExpiresAt,
                "edited" to false,
                "readBy" to listOf(uid),
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val previewText = when (type) {
                MessageType.TEXT -> cleanText.take(280)
                MessageType.IMAGE -> if (ephemeral) "✨ صورة للعرض لمرة واحدة" else if (cleanText.isNotEmpty()) "📷 $cleanText".take(280) else "📷 صورة"
                MessageType.VIDEO -> if (ephemeral) "✨ فيديو للعرض لمرة واحدة" else if (cleanText.isNotEmpty()) "🎬 $cleanText".take(280) else "🎬 فيديو"
                MessageType.AUDIO -> if (ephemeral) "✨ رسالة صوتية مؤقتة" else "🎤 رسالة صوتية"
                MessageType.FILE -> "📎 ${fileName ?: "ملف"}".take(280)
                MessageType.POLL -> "📊 استطلاع: ${pollQuestion?.take(200) ?: cleanText}".take(280)
                MessageType.LOCATION -> "📍 ${locationLabel?.take(200) ?: "موقع مشارَك"}".take(280)
                MessageType.SYSTEM -> cleanText.take(280)
            }

            val updatedUnread = chat.unreadCounts.toMutableMap()
            chat.participantIds.forEach { memberId ->
                if (memberId == uid) {
                    updatedUnread[memberId] = 0L
                } else {
                    val prev = (updatedUnread[memberId] as? Number)?.toLong() ?: 0L
                    updatedUnread[memberId] = prev + 1L
                }
            }

            val chatUpdates = mapOf(
                "lastMessageText" to previewText,
                "lastMessageType" to type.name,
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to updatedUnread,
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val batch = db.batch()
            batch.set(messageRef, messagePayload)
            batch.update(chatRef, chatUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/$chatId/messages")
            Result.failure(e)
        }
    }

    suspend fun votePoll(chatId: String, message: Message, optionIndex: Int): Result<Unit> {
        if (message.pollClosed || message.deleted) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            val currentVotes = message.pollVotes.toMutableMap()
            val selected = message.voterIndicesFor(uid).toMutableSet()
            if (message.pollMultiChoice) {
                if (!selected.add(optionIndex)) selected.remove(optionIndex)
            } else {
                if (optionIndex in selected) selected.clear() else {
                    selected.clear()
                    selected.add(optionIndex)
                }
            }
            if (selected.isEmpty()) {
                currentVotes.remove(uid)
            } else {
                currentVotes[uid] = selected.sorted().joinToString(",")
            }
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update("pollVotes", currentVotes)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun closePoll(chatId: String, messageId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update("pollClosed", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun trackChannelPostView(chatId: String, message: Message): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (uid in message.viewedBy || message.id.isBlank()) return Result.success(Unit)
        return try {
            val nextViewers = (message.viewedBy + uid).distinct().take(200)
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "viewedBy" to nextViewers,
                        "viewCount" to maxOf(message.viewCount + 1L, nextViewers.size.toLong()),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun forwardMessage(
        targetChat: Chat,
        senderName: String,
        original: Message,
    ): Result<Unit> {
        return sendMessage(
            chat = targetChat,
            senderName = senderName,
            type = original.resolvedType(),
            text = original.text,
            mediaBase64 = original.mediaBase64,
            thumbnailBase64 = original.thumbnailBase64,
            fileName = original.fileName,
            mimeType = original.mimeType,
            fileSizeBytes = original.fileSizeBytes,
            durationMs = original.durationMs,
            waveform = original.waveform,
            forwardedFrom = original.senderName.ifBlank { "مستخدم وصال" }.take(60),
            pollQuestion = original.pollQuestion,
            pollOptions = original.pollOptions,
            pollAnonymous = original.pollAnonymous,
            pollMultiChoice = original.pollMultiChoice,
            locationLat = original.locationLat,
            locationLng = original.locationLng,
            locationLabel = original.locationLabel,
        )
    }

    suspend fun markEphemeralRevealed(chatId: String, message: Message): Result<Unit> {
        if (!message.ephemeral || message.id.isBlank()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            if (uid in message.revealedBy) return Result.success(Unit)
            val next = (message.revealedBy + uid).distinct().take(200)
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update("revealedBy", next)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        chatId: String,
        messageId: String,
        currentReactions: Map<String, String>,
        emoji: String,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val next = currentReactions.toMutableMap()
            if (next[uid] == emoji) {
                next.remove(uid)
            } else {
                next[uid] = emoji
            }
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update("reactions", next)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun editTextMessage(
        chatId: String,
        messageId: String,
        newText: String,
        previousText: String = "",
        existingHistory: List<String> = emptyList(),
    ): Result<Unit> {
        val cleanText = newText.trim().take(4000)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("لا يمكن حفظ رسالة فارغة"))
        }
        return try {
            requireUserId()
            val cleanPrev = previousText.trim().take(350)
            val nextHistory = if (cleanPrev.isNotEmpty() && cleanPrev != cleanText) {
                (existingHistory + cleanPrev).takeLast(10)
            } else {
                existingHistory.takeLast(10)
            }
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to cleanText,
                        "edited" to true,
                        "editedAt" to FieldValue.serverTimestamp(),
                        "editHistory" to nextHistory,
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun toggleMessageImportant(chatId: String, message: Message): Result<Boolean> {
        return try {
            requireUserId()
            val next = !message.important
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update("important", next)
                .await()
            Result.success(next)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun updateChatCustomization(
        chatId: String,
        disappearAfterSeconds: Long? = null,
        themePreset: String? = null,
    ): Result<Unit> {
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (disappearAfterSeconds != null) {
                updates["disappearAfterSeconds"] = disappearAfterSeconds.coerceIn(0L, 2_592_000L)
            }
            if (themePreset != null) {
                updates["themePreset"] = themePreset.take(64)
            }
            db.collection("chats").document(chatId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun pinMessage(
        chatId: String,
        messageId: String,
        preview: String,
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId)
                .update(
                    mapOf(
                        "pinnedMessageId" to messageId.take(128),
                        "pinnedMessagePreview" to preview.take(160),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun unpinMessage(chatId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId)
                .update(
                    mapOf(
                        "pinnedMessageId" to "",
                        "pinnedMessagePreview" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun setTypingStatus(chatId: String, isTyping: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (chatId.isBlank()) return Result.success(Unit)
        return try {
            val value: Any = if (isTyping) FieldValue.serverTimestamp() else FieldValue.delete()
            db.collection("chats").document(chatId)
                .update("typingUsers.$uid", value)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun updateGroupDetails(
        chatId: String,
        title: String,
        description: String,
    ): Result<Unit> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("الاسم لا يمكن أن يكون فارغاً"))
        }
        return try {
            requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "title" to cleanTitle,
                    "description" to description.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun updateGroupPermissions(
        chatId: String,
        sendMessages: Boolean,
        createPolls: Boolean,
        addMembers: Boolean,
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "memberPermissions" to mapOf(
                        "sendMessages" to sendMessages,
                        "createPolls" to createPolls,
                        "addMembers" to addMembers,
                    ),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun toggleMemberAdmin(chat: Chat, memberId: String): Result<Boolean> {
        return try {
            val uid = requireUserId()
            val isCurrentlyAdmin = memberId in chat.adminIds
            val nextAdmins = if (isCurrentlyAdmin) {
                chat.adminIds.filterNot { it == memberId }.ifEmpty { listOf(uid) }
            } else {
                (chat.adminIds + memberId).distinct().take(30)
            }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "adminIds" to nextAdmins,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(!isCurrentlyAdmin)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun addGroupMember(chat: Chat, peer: DirectoryUser): Result<Unit> {
        if (peer.uid in chat.participantIds) return Result.success(Unit)
        if (chat.participantIds.size >= 200) {
            return Result.failure(IllegalArgumentException("وصلت للحد الأقصى للأعضاء"))
        }
        return try {
            requireUserId()
            val nextIds = (chat.participantIds + peer.uid).distinct().take(200)
            val nextNames = chat.participantNames.toMutableMap().apply {
                put(peer.uid, peer.displayName.ifBlank { "مستخدم وصال" }.take(60))
            }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "participantIds" to nextIds,
                    "participantNames" to nextNames,
                    "subscriberCount" to nextIds.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun removeGroupMember(chat: Chat, memberId: String): Result<Unit> {
        if (chat.participantIds.size <= 1) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            if (memberId == uid) {
                return Result.failure(IllegalArgumentException("لا يمكن إزالة نفسك هنا"))
            }
            val nextIds = chat.participantIds.filterNot { it == memberId }
            val nextNames = chat.participantNames.toMutableMap().apply { remove(memberId) }
            val nextAdmins = chat.adminIds.filterNot { it == memberId }.ifEmpty { listOf(uid) }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "participantIds" to nextIds,
                    "participantNames" to nextNames,
                    "adminIds" to nextAdmins,
                    "subscriberCount" to nextIds.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun markChatAsRead(
        chat: Chat,
        unreadMessages: List<Message>,
        sendReadReceipts: Boolean = true,
    ): Result<Unit> {
        val chatId = chat.id
        if (chatId.isBlank()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            if (chat.unreadCountFor(uid) > 0) {
                val updatedUnread = chat.unreadCounts.toMutableMap()
                updatedUnread[uid] = 0L
                db.collection("chats").document(chatId).update(
                    mapOf(
                        "unreadCounts" to updatedUnread,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            if (sendReadReceipts) {
                unreadMessages
                    .filter { uid !in it.readBy && it.id.isNotBlank() }
                    .take(30)
                    .forEach { msg ->
                        db.collection("chats").document(chatId)
                            .collection("messages").document(msg.id)
                            .update("readBy", FieldValue.arrayUnion(uid))
                            .await()
                    }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun softDeleteMessage(chatId: String, messageId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "deleted" to true,
                        "text" to "",
                        "mediaBase64" to "",
                        "thumbnailBase64" to "",
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    fun observeScheduledMessages(uid: String): Flow<List<ScheduledMessage>> = flow {
        val activeUid = auth.currentUser?.uid ?: uid
        val path = "users/$activeUid/scheduledMessages"
        emitAll(
            db.collection("users").document(activeUid).collection("scheduledMessages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScheduledMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.scheduledForMillis }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun scheduleMessage(
        chat: Chat,
        chatTitle: String,
        text: String,
        scheduledForMillis: Long,
        replyToId: String? = null,
        replyPreview: String? = null,
    ): Result<String> {
        val cleanText = text.trim().take(4000)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("لا يمكن جدولة رسالة فارغة"))
        }
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("scheduledMessages").document()
            val payload = mapOf(
                "chatId" to chat.id,
                "chatTitle" to chatTitle.ifBlank { "محادثة" }.take(80),
                "text" to cleanText,
                "type" to "TEXT",
                "scheduledForMillis" to scheduledForMillis,
                "status" to "PENDING",
                "replyToId" to replyToId?.take(128),
                "replyPreview" to replyPreview?.take(160),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/scheduledMessages")
            Result.failure(e)
        }
    }

    suspend fun updateScheduledStatus(scheduledId: String, status: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid)
                .collection("scheduledMessages").document(scheduledId)
                .update("status", status)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$scheduledId")
            Result.failure(e)
        }
    }

    suspend fun deleteScheduledMessage(scheduledId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid)
                .collection("scheduledMessages").document(scheduledId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/scheduledMessages/$scheduledId")
            Result.failure(e)
        }
    }

    suspend fun dispatchDueScheduledMessages(chats: List<Chat>, senderName: String): Int {
        val uid = auth.currentUser?.uid ?: return 0
        val now = System.currentTimeMillis()
        val pending = runCatching {
            db.collection("users").document(uid).collection("scheduledMessages")
                .whereEqualTo("status", "PENDING")
                .get()
                .await()
                .toObjects(ScheduledMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull() ?: return 0

        val chatMap = chats.associateBy { it.id }.toMutableMap()
        var dispatched = 0
        pending.filter { it.scheduledForMillis <= now }.forEach { item ->
            val targetChat = chatMap[item.chatId] ?: getChatById(item.chatId)?.also {
                chatMap[it.id] = it
            } ?: return@forEach
            sendMessage(
                chat = targetChat,
                senderName = senderName,
                type = MessageType.TEXT,
                text = item.text,
                replyToId = item.replyToId,
                replyPreview = item.replyPreview,
            ).onSuccess {
                updateScheduledStatus(item.id, "SENT")
                dispatched++
            }
        }
        return dispatched
    }

    fun observeGroupActivities(chatId: String, uid: String): Flow<List<GroupActivity>> = flow {
        val activeUid = auth.currentUser?.uid ?: uid
        val path = "chats/$chatId/activities"
        emitAll(
            db.collection("chats").document(chatId).collection("activities")
                .whereArrayContains("participantIds", activeUid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GroupActivity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createGroupActivity(
        chat: Chat,
        creatorName: String,
        type: GroupActivityType,
        title: String,
        description: String,
        scheduledAtMillis: Long = 0L,
    ): Result<String> {
        val cleanTitle = title.trim().take(100)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال عنوان للنشاط"))
        }
        return try {
            val uid = requireUserId()
            val docRef = db.collection("chats").document(chat.id).collection("activities").document()
            val payload = mapOf(
                "chatId" to chat.id,
                "creatorId" to uid,
                "creatorName" to creatorName.ifBlank { "عضو" }.take(60),
                "participantIds" to chat.participantIds.take(200),
                "type" to type.name,
                "title" to cleanTitle,
                "description" to description.trim().take(400),
                "scheduledAtMillis" to scheduledAtMillis.coerceAtLeast(0L),
                "rsvps" to if (type == GroupActivityType.EVENT) mapOf(uid to RsvpResponse.GOING.name) else emptyMap(),
                "completedBy" to emptyList<String>(),
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/${chat.id}/activities")
            Result.failure(e)
        }
    }

    suspend fun rsvpGroupActivity(
        chatId: String,
        activity: GroupActivity,
        response: RsvpResponse,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val nextRsvps = activity.rsvps.toMutableMap()
            nextRsvps[uid] = response.name
            db.collection("chats").document(chatId)
                .collection("activities").document(activity.id)
                .update("rsvps", nextRsvps)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/activities/${activity.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleGroupActivityTask(
        chatId: String,
        activity: GroupActivity,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val nextCompleted = !activity.completed
            val nextCompletedBy = if (nextCompleted) {
                (activity.completedBy + uid).distinct().take(200)
            } else {
                activity.completedBy.filterNot { it == uid }
            }
            db.collection("chats").document(chatId)
                .collection("activities").document(activity.id)
                .update(
                    mapOf(
                        "completed" to nextCompleted,
                        "completedBy" to nextCompletedBy,
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/activities/${activity.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteGroupActivity(chatId: String, activityId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId)
                .collection("activities").document(activityId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "chats/$chatId/activities/$activityId")
            Result.failure(e)
        }
    }

    // --- Persistent Outbox Queue (Firestore-backed + WorkManager Retries) ---

    fun observeChatOutboxMessages(chatId: String, uid: String): Flow<List<OutboxMessage>> = flow {
        val activeUid = auth.currentUser?.uid ?: uid
        val path = "users/$activeUid/outboxMessages"
        emitAll(
            db.collection("users").document(activeUid).collection("outboxMessages")
                .whereEqualTo("chatId", chatId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OutboxMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.resolvedStatus() != OutboxStatus.SENT }
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePendingOutboxMessages(uid: String): Flow<List<OutboxMessage>> = flow {
        val activeUid = auth.currentUser?.uid ?: uid
        val path = "users/$activeUid/outboxMessages"
        emitAll(
            db.collection("users").document(activeUid).collection("outboxMessages")
                .whereIn("status", listOf(OutboxStatus.QUEUED.name, OutboxStatus.SENDING.name))
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OutboxMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun enqueueOutboxMessage(
        chatId: String,
        chatTitle: String,
        type: MessageType,
        text: String,
        mediaBase64: String? = null,
        thumbnailBase64: String? = null,
        fileName: String? = null,
        mimeType: String? = null,
        fileSizeBytes: Long? = null,
        durationMs: Long? = null,
        waveform: List<Long>? = null,
        replyToId: String? = null,
        replyPreview: String? = null,
        forwardedFrom: String? = null,
        pollQuestion: String? = null,
        pollOptions: List<String>? = null,
        pollAnonymous: Boolean? = null,
        pollMultiChoice: Boolean? = null,
        important: Boolean = false,
        ephemeral: Boolean = false,
        locationLat: Double? = null,
        locationLng: Double? = null,
        locationLabel: String? = null,
        expiresAtMillis: Long? = null,
    ): Result<OutboxMessage> {
        val cleanText = text.trim().take(4000)
        if (type == MessageType.TEXT && cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("الرسالة فارغة"))
        }
        if (type == MessageType.LOCATION && (locationLat == null || locationLng == null)) {
            return Result.failure(IllegalArgumentException("تعذر تحديد إحداثيات الموقع"))
        }
        if (mediaBase64 != null && mediaBase64.length > 600_000) {
            return Result.failure(IllegalArgumentException("حجم المرفق يتجاوز الحد المسموح"))
        }
        if (chatId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرف المحادثة غير صالح"))
        }

        return try {
            val uid = requireUserId()
            val outboxId = "out_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("users").document(uid).collection("outboxMessages").document(outboxId)
            val cleanTitle = chatTitle.ifBlank { "محادثة وصال" }.take(80)
            val cleanPollOptions = pollOptions?.map { it.trim().take(80) }?.filter { it.isNotEmpty() }?.take(10)
            val payload = mapOf(
                "chatId" to chatId,
                "chatTitle" to cleanTitle,
                "type" to type.name,
                "text" to cleanText,
                "mediaBase64" to mediaBase64,
                "thumbnailBase64" to thumbnailBase64,
                "fileName" to fileName?.take(160),
                "mimeType" to mimeType?.take(100),
                "fileSizeBytes" to fileSizeBytes?.coerceIn(0L, 5_000_000L),
                "durationMs" to durationMs?.coerceIn(0L, 300_000L),
                "waveform" to waveform?.take(64),
                "replyToId" to replyToId?.take(128),
                "replyPreview" to replyPreview?.take(160),
                "forwardedFrom" to forwardedFrom?.take(60),
                "pollQuestion" to pollQuestion?.trim()?.take(240),
                "pollOptions" to cleanPollOptions,
                "pollAnonymous" to pollAnonymous,
                "pollMultiChoice" to pollMultiChoice,
                "important" to important,
                "ephemeral" to ephemeral,
                "locationLat" to locationLat?.coerceIn(-90.0, 90.0),
                "locationLng" to locationLng?.coerceIn(-180.0, 180.0),
                "locationLabel" to locationLabel?.trim()?.take(160),
                "expiresAtMillis" to expiresAtMillis?.coerceAtLeast(0L),
                "status" to OutboxStatus.QUEUED.name,
                "retryCount" to 0L,
                "maxRetries" to OutboxMessage.DEFAULT_MAX_RETRIES,
                "lastError" to "",
                "nextRetryAtMillis" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            // Firestore writes to the local disk persistence queue synchronously before returning Task;
            // bounded wait lets online validation errors surface quickly without blocking offline sends.
            withTimeoutOrNull(900L) {
                docRef.set(payload).await()
            }

            Result.success(
                OutboxMessage(
                    id = outboxId,
                    chatId = chatId,
                    chatTitle = cleanTitle,
                    type = type.name,
                    text = cleanText,
                    mediaBase64 = mediaBase64,
                    thumbnailBase64 = thumbnailBase64,
                    fileName = fileName?.take(160),
                    mimeType = mimeType?.take(100),
                    fileSizeBytes = fileSizeBytes?.coerceIn(0L, 5_000_000L),
                    durationMs = durationMs?.coerceIn(0L, 300_000L),
                    waveform = waveform?.take(64),
                    replyToId = replyToId?.take(128),
                    replyPreview = replyPreview?.take(160),
                    forwardedFrom = forwardedFrom?.take(60),
                    pollQuestion = pollQuestion?.trim()?.take(240),
                    pollOptions = cleanPollOptions,
                    pollAnonymous = pollAnonymous,
                    pollMultiChoice = pollMultiChoice,
                    important = important,
                    ephemeral = ephemeral,
                    locationLat = locationLat?.coerceIn(-90.0, 90.0),
                    locationLng = locationLng?.coerceIn(-180.0, 180.0),
                    locationLabel = locationLabel?.trim()?.take(160),
                    expiresAtMillis = expiresAtMillis?.coerceAtLeast(0L),
                    status = OutboxStatus.QUEUED.name,
                    retryCount = 0L,
                    maxRetries = OutboxMessage.DEFAULT_MAX_RETRIES,
                    lastError = "",
                    nextRetryAtMillis = 0L,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/outboxMessages")
            Result.failure(e)
        }
    }

    suspend fun retryOutboxMessageNow(outboxId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            withTimeoutOrNull(800L) {
                db.collection("users").document(uid)
                    .collection("outboxMessages").document(outboxId)
                    .update(
                        mapOf(
                            "status" to OutboxStatus.QUEUED.name,
                            "retryCount" to 0L,
                            "lastError" to "",
                            "nextRetryAtMillis" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/outboxMessages/$outboxId")
            Result.failure(e)
        }
    }

    suspend fun deleteOutboxMessage(outboxId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            withTimeoutOrNull(800L) {
                db.collection("users").document(uid)
                    .collection("outboxMessages").document(outboxId)
                    .delete()
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/outboxMessages/$outboxId")
            Result.failure(e)
        }
    }

    suspend fun dispatchSingleOutboxItem(
        item: OutboxMessage,
        cachedChat: Chat?,
        senderName: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً."))
        val outboxRef = db.collection("users").document(uid).collection("outboxMessages").document(item.id)

        val targetChat = cachedChat ?: try {
            val snap = db.collection("chats").document(item.chatId).get().await()
            if (!snap.exists()) {
                val err = IllegalStateException("المحادثة غير موجودة")
                markOutboxFailed(outboxRef, item.retryCount + 1, OutboxRetryClassifier.formatArabicFailureReason(err))
                return Result.failure(err)
            }
            snap.toObject(Chat::class.java)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordRetryAttempt(outboxRef, item, e)
            return Result.failure(e)
        } ?: return Result.failure(IllegalStateException("تعذر قراءة بيانات المحادثة"))

        val alreadyDelivered = runCatching {
            db.collection("chats").document(targetChat.id)
                .collection("messages").document(item.id)
                .get()
                .await()
                .exists()
        }.getOrDefault(false)

        if (alreadyDelivered) {
            withTimeoutOrNull(800L) { runCatching { outboxRef.delete().await() } }
            return Result.success(Unit)
        }

        val sendResult = sendMessage(
            chat = targetChat,
            senderName = senderName,
            type = item.resolvedType(),
            text = item.text,
            mediaBase64 = item.mediaBase64,
            thumbnailBase64 = item.thumbnailBase64,
            fileName = item.fileName,
            mimeType = item.mimeType,
            fileSizeBytes = item.fileSizeBytes,
            durationMs = item.durationMs,
            waveform = item.waveform,
            replyToId = item.replyToId,
            replyPreview = item.replyPreview,
            forwardedFrom = item.forwardedFrom,
            pollQuestion = item.pollQuestion,
            pollOptions = item.pollOptions,
            pollAnonymous = item.pollAnonymous,
            pollMultiChoice = item.pollMultiChoice,
            important = item.important,
            ephemeral = item.ephemeral,
            locationLat = item.locationLat,
            locationLng = item.locationLng,
            locationLabel = item.locationLabel,
            expiresAt = item.expiresAtMillis?.takeIf { it > 0L }?.let { Timestamp(Date(it)) },
            messageId = item.id,
        )

        return sendResult.fold(
            onSuccess = {
                withTimeoutOrNull(800L) { runCatching { outboxRef.delete().await() } }
                Result.success(Unit)
            },
            onFailure = { err ->
                recordRetryAttempt(outboxRef, item, err)
                Result.failure(err)
            },
        )
    }

    suspend fun processPendingOutbox(
        senderName: String,
        targetOutboxId: String? = null,
    ): OutboxProcessingResult {
        val uid = auth.currentUser?.uid ?: return OutboxProcessingResult()
        val now = System.currentTimeMillis()
        val pendingItems = db.collection("users").document(uid)
            .collection("outboxMessages")
            .whereIn("status", listOf(OutboxStatus.QUEUED.name, OutboxStatus.SENDING.name))
            .get()
            .await()
            .toObjects(OutboxMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp(0, 0) }

        if (pendingItems.isEmpty()) return OutboxProcessingResult()

        val prioritized = if (!targetOutboxId.isNullOrBlank()) {
            val target = pendingItems.filter { it.id == targetOutboxId }
            val rest = pendingItems.filterNot { it.id == targetOutboxId }
            target + rest
        } else {
            pendingItems
        }

        val chatCache = mutableMapOf<String, Chat>()
        var delivered = 0
        var rescheduled = 0
        var failed = 0
        var immediateRetry = false
        var earliestNext: Long? = null

        for (item in prioritized) {
            if (!item.hasRemainingRetries()) {
                val outboxRef = db.collection("users").document(uid).collection("outboxMessages").document(item.id)
                markOutboxFailed(outboxRef, item.retryCount, item.lastError.ifBlank { "تم استنفاد محاولات إعادة الإرسال" })
                failed++
                continue
            }

            if (item.nextRetryAtMillis > now && item.id != targetOutboxId) {
                rescheduled++
                earliestNext = listOfNotNull(earliestNext, item.nextRetryAtMillis).minOrNull()
                continue
            }

            val outboxRef = db.collection("users").document(uid).collection("outboxMessages").document(item.id)
            withTimeoutOrNull(600L) {
                runCatching {
                    outboxRef.update(
                        mapOf(
                            "status" to OutboxStatus.SENDING.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }

            val cachedChat = chatCache[item.chatId] ?: getChatById(item.chatId)?.also { chatCache[it.id] = it }
            val result = dispatchSingleOutboxItem(item, cachedChat, senderName)
            if (result.isSuccess) {
                delivered++
            } else {
                val err = result.exceptionOrNull() ?: IllegalStateException("خطأ غير معروف")
                val nextCount = item.retryCount + 1
                if (!OutboxRetryClassifier.isRetryableFailure(err) || nextCount >= item.maxRetries) {
                    failed++
                } else {
                    rescheduled++
                    val backoffMs = OutboxMessage.computeBackoffDelayMillis(item.retryCount.toInt())
                    val nextAt = System.currentTimeMillis() + backoffMs
                    earliestNext = listOfNotNull(earliestNext, nextAt).minOrNull()
                    if (item.retryCount == 0L) {
                        immediateRetry = true
                    }
                }
            }
        }

        return OutboxProcessingResult(
            deliveredCount = delivered,
            rescheduledCount = rescheduled,
            permanentlyFailedCount = failed,
            immediateRetryRecommended = immediateRetry,
            earliestNextRetryAtMillis = earliestNext,
        )
    }

    private suspend fun markOutboxFailed(
        outboxRef: com.google.firebase.firestore.DocumentReference,
        retryCount: Long,
        reason: String,
    ) {
        withTimeoutOrNull(800L) {
            runCatching {
                outboxRef.update(
                    mapOf(
                        "status" to OutboxStatus.FAILED.name,
                        "retryCount" to retryCount.coerceAtMost(50L),
                        "lastError" to reason.take(300),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        }
    }

    private suspend fun recordRetryAttempt(
        outboxRef: com.google.firebase.firestore.DocumentReference,
        item: OutboxMessage,
        error: Throwable,
    ) {
        val nextCount = item.retryCount + 1
        val reason = OutboxRetryClassifier.formatArabicFailureReason(error).take(300)
        if (!OutboxRetryClassifier.isRetryableFailure(error) || nextCount >= item.maxRetries) {
            markOutboxFailed(outboxRef, nextCount, reason)
            return
        }
        val backoffMs = OutboxMessage.computeBackoffDelayMillis(item.retryCount.toInt())
        val nextRetryAt = System.currentTimeMillis() + backoffMs
        withTimeoutOrNull(800L) {
            runCatching {
                outboxRef.update(
                    mapOf(
                        "status" to OutboxStatus.QUEUED.name,
                        "retryCount" to nextCount.coerceAtMost(50L),
                        "lastError" to reason,
                        "nextRetryAtMillis" to nextRetryAt,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        }
    }
}

