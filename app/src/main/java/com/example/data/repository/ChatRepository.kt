package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.Chat
import com.example.data.model.ChatType
import com.example.data.model.DirectoryUser
import com.example.data.model.Message
import com.example.data.model.MessageType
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
                snapshot.toObject(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.GET, "chats/$chatId")
                }
                throw error
            }

    fun observeMessages(chatId: String, uid: String): Flow<List<Message>> =
        db.collection("chats").document(chatId).collection("messages")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Message::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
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
        val uid = auth.currentUser?.uid ?: return emptyList()
        val results = mutableListOf<Pair<Chat, Message>>()
        for (chat in chats.take(25)) {
            runCatching {
                val msgs = db.collection("chats").document(chat.id).collection("messages")
                    .whereArrayContains("participantIds", uid)
                    .get()
                    .await()
                    .toObjects(Message::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                msgs.filter { msg ->
                    !msg.deleted && (
                        msg.text.lowercase().contains(clean) ||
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
        val chatId = if (participantIds.size == 1) "${uid}_self" else participantIds.joinToString("_")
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
    ): Result<Unit> {
        val cleanText = text.trim().take(4000)
        if (type == MessageType.TEXT && cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("الرسالة فارغة"))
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
            val messageRef = db.collection("chats").document(chatId).collection("messages").document()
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
                "edited" to false,
                "readBy" to listOf(uid),
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            messageRef.set(messagePayload).await()

            val previewText = when (type) {
                MessageType.TEXT -> cleanText.take(280)
                MessageType.IMAGE -> if (cleanText.isNotEmpty()) "📷 $cleanText".take(280) else "📷 صورة"
                MessageType.VIDEO -> if (cleanText.isNotEmpty()) "🎬 $cleanText".take(280) else "🎬 فيديو"
                MessageType.AUDIO -> "🎤 رسالة صوتية"
                MessageType.FILE -> "📎 ${fileName ?: "ملف"}".take(280)
                MessageType.POLL -> "📊 استطلاع: ${pollQuestion?.take(200) ?: cleanText}".take(280)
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

            db.collection("chats").document(chatId).update(
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageType" to type.name,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to updatedUnread,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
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
        )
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
    ): Result<Unit> {
        val cleanText = newText.trim().take(4000)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("لا يمكن حفظ رسالة فارغة"))
        }
        return try {
            requireUserId()
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to cleanText,
                        "edited" to true,
                        "editedAt" to FieldValue.serverTimestamp(),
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
}
