package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.extractRootFirestoreMessage
import com.example.data.model.Chat
import com.example.data.model.ChatType
import com.example.data.model.DirectoryUser
import com.example.data.model.Message
import com.example.data.model.MessageType
import com.example.data.model.PrivateUser
import com.example.data.model.UiState
import com.example.data.network.NetworkConnectivityObserver
import com.example.data.repository.AuthRepository
import com.example.data.repository.ChatRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

sealed interface ChatSendState {
    data object Idle : ChatSendState
    data object Sending : ChatSendState
    data class Error(val message: String) : ChatSendState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository,
    val chatId: String,
    val currentUserId: String,
    appContext: Context? = null,
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = appContext?.let {
        NetworkConnectivityObserver.observeOnlineStatus(it)
    } ?: MutableStateFlow(true)

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _sendState = MutableStateFlow<ChatSendState>(ChatSendState.Idle)
    val sendState: StateFlow<ChatSendState> = _sendState.asStateFlow()

    private var typingClearJob: Job? = null
    private var lastTypingSentAt: Long = 0L
    private var isLocallyTyping: Boolean = false

    val currentUserProfile: StateFlow<PrivateUser?> = authRepository.observePrivateProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val chatState: StateFlow<UiState<Chat?>> = if (chatId.isBlank() || currentUserId.isBlank()) {
        MutableStateFlow(UiState.Error("معرف المحادثة غير صالح"))
    } else {
        chatRepository.observeChat(chatId, currentUserId)
            .map<Chat?, UiState<Chat?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل بيانات المحادثة")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    }

    private val _optimisticMessages = MutableStateFlow<List<Message>>(emptyList())

    val messagesState: StateFlow<UiState<List<Message>>> = if (chatId.isBlank() || currentUserId.isBlank()) {
        MutableStateFlow(UiState.Error("معرف المحادثة غير صالح"))
    } else {
        combine(
            chatRepository.observeMessages(chatId, currentUserId, pageSize = 100L),
            _optimisticMessages,
        ) { rawMessages, optimistic ->
            val committedKeys = HashSet<String>()
            rawMessages.forEach { msg ->
                if (msg.id.isNotBlank()) committedKeys.add(msg.id)
                msg.messageId?.takeIf { it.isNotBlank() }?.let { committedKeys.add(it) }
            }
            val merged = LinkedHashMap<String, Message>()
            rawMessages.forEach { if (it.id.isNotBlank()) merged[it.effectiveMessageId()] = it }
            optimistic.forEach { opt ->
                val key = opt.effectiveMessageId()
                if (key.isNotBlank() && key !in committedKeys && opt.id !in committedKeys && !merged.containsKey(key)) {
                    merged[key] = opt
                }
            }
            val sorted = merged.values.sortedWith(
                compareBy<Message> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                    .thenBy { it.id }
            )
            UiState.Success(sorted) as UiState<List<Message>>
        }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل الرسائل الفورية")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    }

    val peerUser: StateFlow<DirectoryUser?> = chatState
        .map { (it as? UiState.Success)?.data?.peerId(currentUserId).orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { peerUid ->
            if (peerUid.isBlank()) flowOf(null)
            else chatRepository.observeDirectoryUser(peerUid).catch { emit(null) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeTypingNames: StateFlow<List<String>> = combine(
        chatState,
        peerUser,
    ) { chatUi, peer ->
        (chatUi as? UiState.Success)?.data to peer
    }.transformLatest { (chat, peer) ->
        if (chat == null || chat.resolvedType() == ChatType.CHANNEL) {
            emit(emptyList())
            return@transformLatest
        }
        val directoryMap = if (peer != null && peer.uid.isNotBlank()) {
            mapOf(peer.uid to peer)
        } else {
            emptyMap()
        }
        while (true) {
            val serverNow = chatRepository.estimatedServerNowMillis()
            val active = chat.activeTypingNames(
                currentUserId = currentUserId,
                nowMillis = serverNow,
                directoryMap = directoryMap,
            )
            emit(active)
            if (active.isEmpty()) break
            val nextDelay = chat.nextTypingExpiryDelayMillis(
                currentUserId = currentUserId,
                nowMillis = serverNow,
            ) ?: break
            delay(nextDelay)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun sendTextMessage(
        rawText: String,
        onSent: () -> Unit = {},
    ) {
        if (_sendState.value is ChatSendState.Sending) return
        val cleanText = rawText.trim().take(4000)
        if (cleanText.isEmpty()) {
            _sendState.value = ChatSendState.Error("لا يمكن إرسال رسالة فارغة")
            return
        }
        clearTypingNow()
        val clientMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val cachedChat = (chatState.value as? UiState.Success)?.data
        val senderName = currentUserProfile.value?.displayName?.takeIf { it.isNotBlank() }
            ?: cachedChat?.participantNames?.get(currentUserId)?.takeIf { it.isNotBlank() }
            ?: "مستخدم وصال"
        _optimisticMessages.update {
            it + Message(
                id = clientMsgId,
                messageId = clientMsgId,
                chatId = chatId,
                senderId = currentUserId,
                senderName = senderName,
                participantIds = cachedChat?.participantIds ?: emptyList(),
                type = MessageType.TEXT.name,
                text = cleanText,
                deliveryStatus = "SENDING",
                deliveredTo = listOf(currentUserId).filter { uid -> uid.isNotBlank() },
                readBy = listOf(currentUserId).filter { uid -> uid.isNotBlank() },
                createdAt = Timestamp.now(),
                pendingSync = true,
            )
        }
        onSent()
        viewModelScope.launch {
            _sendState.value = ChatSendState.Sending
            val chat = cachedChat ?: chatRepository.getChatById(chatId)
            if (chat == null) {
                _optimisticMessages.update { list -> list.filterNot { it.id == clientMsgId } }
                val msg = "تعذر العثور على المحادثة"
                _sendState.value = ChatSendState.Error(msg)
                _events.emit(msg)
                return@launch
            }
            val resolvedSenderName = currentUserProfile.value?.displayName?.takeIf { it.isNotBlank() }
                ?: chat.participantNames[currentUserId]?.takeIf { it.isNotBlank() }
                ?: senderName

            chatRepository.sendMessage(
                chat = chat,
                senderName = resolvedSenderName,
                type = MessageType.TEXT,
                text = cleanText,
                messageId = clientMsgId,
                isOnline = isOnline.value,
            ).onSuccess {
                _optimisticMessages.update { list -> list.filterNot { it.id == clientMsgId } }
                _sendState.value = ChatSendState.Idle
            }.onFailure { err ->
                val msg = extractRootFirestoreMessage(err, "تعذر إرسال الرسالة")
                _optimisticMessages.update { list ->
                    list.map { if (it.id == clientMsgId) it.copy(deliveryStatus = "FAILED", sendFailedError = msg) else it }
                }
                _sendState.value = ChatSendState.Error(msg)
                _events.emit(msg)
            }
        }
    }

    fun onDraftChanged(text: String) {
        if (_sendState.value is ChatSendState.Error) {
            _sendState.value = ChatSendState.Idle
        }
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        if (chat.resolvedType() == ChatType.CHANNEL || !chat.canPost(currentUserId)) return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            clearTypingNow()
            return
        }
        val now = System.currentTimeMillis()
        if (!isLocallyTyping || now - lastTypingSentAt >= 2_500L) {
            isLocallyTyping = true
            lastTypingSentAt = now
            viewModelScope.launch {
                chatRepository.setTypingStatus(chatId, true)
            }
        }
        typingClearJob?.cancel()
        typingClearJob = viewModelScope.launch {
            delay(4_000L)
            if (isLocallyTyping) {
                isLocallyTyping = false
                chatRepository.setTypingStatus(chatId, false)
            }
        }
    }

    fun clearTypingNow() {
        typingClearJob?.cancel()
        typingClearJob = null
        if (isLocallyTyping) {
            isLocallyTyping = false
            lastTypingSentAt = 0L
            viewModelScope.launch {
                chatRepository.setTypingStatus(chatId, false)
            }
        }
    }

    fun markMessagesSeen(chat: Chat?, messages: List<Message>) {
        if (chat == null || chatId.isBlank() || currentUserId.isBlank()) return
        val allowReadReceipts = currentUserProfile.value?.readReceiptsEnabled ?: true
        val incomingUnread = messages.filter {
            it.senderId != currentUserId && currentUserId !in it.readBy && !it.deleted
        }
        val needDelivered = messages.any {
            it.senderId != currentUserId && currentUserId !in it.deliveredTo && !it.deleted
        }
        if (chat.unreadCountFor(currentUserId) <= 0 && incomingUnread.isEmpty() && !needDelivered) {
            return
        }
        viewModelScope.launch {
            if (needDelivered) {
                chatRepository.markMessagesDelivered(chatId, messages)
            }
            if (chat.unreadCountFor(currentUserId) > 0 || (allowReadReceipts && incomingUnread.isNotEmpty())) {
                chatRepository.markChatAsRead(
                    chat = chat,
                    unreadMessages = incomingUnread,
                    sendReadReceipts = allowReadReceipts,
                )
            }
        }
    }

    fun resetSendState() {
        _sendState.value = ChatSendState.Idle
    }

    override fun onCleared() {
        typingClearJob?.cancel()
        if (isLocallyTyping) {
            isLocallyTyping = false
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { chatRepository.setTypingStatus(chatId, false) }
            }
        }
        super.onCleared()
    }
}
