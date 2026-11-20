package com.example.ui.viewmodel

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.extractRootFirestoreMessage
import com.example.data.media.MediaCompressor
import com.example.data.model.AuthorStatusGroup
import com.example.data.model.BackupRecord
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.Chat
import com.example.data.model.ChatType
import com.example.data.model.CustomFolder
import com.example.data.model.DirectoryUser
import com.example.data.model.Message
import com.example.data.model.MessageType
import com.example.data.model.PrivateUser
import com.example.data.model.SessionRecord
import com.example.data.model.StatusItem
import com.example.data.model.StatusType
import com.example.data.model.StoryPrivacy
import com.example.data.model.UiState
import com.example.data.model.VisibilityLevel
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.CallRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.StatusRepository
import com.example.data.webrtc.AudioRoute
import com.example.data.webrtc.WebRtcCallManager
import com.example.data.webrtc.WebRtcConnectionState
import com.example.ui.theme.WallpaperPreset
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.VideoTrack

enum class ChatFilter {
    ALL,
    PERSONAL,
    UNREAD,
    PINNED,
    GROUPS,
    CHANNELS,
    ARCHIVED
}

enum class CallFilter(val labelAr: String) {
    ALL("الكل"),
    MISSED("فائتة"),
    INCOMING("واردة"),
    OUTGOING("صادرة"),
    AUDIO("صوتية"),
    VIDEO("مرئية"),
}

class HomeViewModel(
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository,
    private val callRepository: CallRepository,
    val currentUserId: String,
    private val themePreferencesRepository: ThemePreferencesRepository? = null,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(ChatFilter.ALL)
    val selectedFilter: StateFlow<ChatFilter> = _selectedFilter.asStateFlow()

    private val _selectedCustomFolderId = MutableStateFlow<String?>(null)
    val selectedCustomFolderId: StateFlow<String?> = _selectedCustomFolderId.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    val currentUserProfile: StateFlow<PrivateUser?> = authRepository.observePrivateProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val customFolders: StateFlow<List<CustomFolder>> = currentUserProfile
        .map { profile -> profile?.decodedFolders() ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val rawChatsState: StateFlow<UiState<List<Chat>>> = chatRepository.observeUserChats(currentUserId)
        .map<List<Chat>, UiState<List<Chat>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل المحادثات")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allChats: StateFlow<List<Chat>> = rawChatsState
        .map { state -> (state as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val publicChannels: StateFlow<UiState<List<Chat>>> = chatRepository.observePublicChannels(currentUserId)
        .map<List<Chat>, UiState<List<Chat>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل القنوات العامة")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val directoryUsers: StateFlow<UiState<List<DirectoryUser>>> = chatRepository.observeDirectoryUsers()
        .map<List<DirectoryUser>, UiState<List<DirectoryUser>>> { list ->
            UiState.Success(list.filter { it.uid != currentUserId })
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل جهات الاتصال")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val directoryMap: StateFlow<Map<String, DirectoryUser>> = directoryUsers
        .map { state ->
            ((state as? UiState.Success)?.data ?: emptyList()).associateBy { it.uid }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val draftsMap: StateFlow<Map<String, String>> = (themePreferencesRepository?.allDraftsFlow
        ?: MutableStateFlow(emptyMap()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val filteredChats: StateFlow<UiState<List<Chat>>> = combine(
        rawChatsState,
        _searchQuery,
        _selectedFilter,
        _selectedCustomFolderId,
        currentUserProfile,
    ) { state, query, filter, customFolderId, profile ->
        Triple(state, query, Triple(filter, customFolderId, profile))
    }.combine(directoryMap) { (state, query, meta), dirMap ->
        val (filter, customFolderId, profile) = meta
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> {
                val pinnedIds = profile?.pinnedChatIds?.toSet() ?: emptySet()
                val archivedIds = profile?.archivedChatIds?.toSet() ?: emptySet()
                val folders = profile?.decodedFolders() ?: emptyList()
                val activeCustomFolder = customFolderId?.let { id -> folders.firstOrNull { it.id == id } }
                val q = query.trim().lowercase()
                val filtered = state.data.filter { chat ->
                    val isArchived = chat.id in archivedIds
                    val isPinned = chat.id in pinnedIds
                    val type = chat.resolvedType()
                    val matchesFilter = if (activeCustomFolder != null) {
                        !isArchived && chat.id in activeCustomFolder.chatIds
                    } else {
                        when (filter) {
                            ChatFilter.ALL -> if (q.isNotEmpty()) true else !isArchived
                            ChatFilter.PERSONAL -> !isArchived && type == ChatType.DIRECT
                            ChatFilter.UNREAD -> !isArchived && chat.unreadCountFor(currentUserId) > 0
                            ChatFilter.PINNED -> isPinned
                            ChatFilter.GROUPS -> !isArchived && type == ChatType.GROUP
                            ChatFilter.CHANNELS -> !isArchived && type == ChatType.CHANNEL
                            ChatFilter.ARCHIVED -> isArchived
                        }
                    }
                    val title = chat.displayTitle(currentUserId, dirMap).lowercase()
                    val preview = chat.lastMessageText.lowercase()
                    val handle = chat.channelHandle?.lowercase().orEmpty()
                    val matchesSearch = q.isEmpty() || title.contains(q) || preview.contains(q) || handle.contains(q)
                    matchesFilter && matchesSearch
                }.sortedWith(
                    compareByDescending<Chat> { it.id in pinnedIds }
                        .thenByDescending { it.lastMessageAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                )
                UiState.Success(filtered)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val incomingRingingCall: StateFlow<CallRecord?> = combine(
        callRepository.observeCalls(currentUserId),
        currentUserProfile,
    ) { calls, profile ->
        val blockedIds = profile?.blockedUserIds?.toSet() ?: emptySet()
        calls.firstOrNull {
            it.calleeId == currentUserId &&
                it.resolvedStatus() == CallStatus.RINGING &&
                it.callerId !in blockedIds
        }
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    init {
        viewModelScope.launch {
            combine(
                callRepository.observeCalls(currentUserId).catch { emit(emptyList()) },
                currentUserProfile,
            ) { calls, profile ->
                val blockedIds = profile?.blockedUserIds?.toSet() ?: emptySet()
                calls.filter {
                    it.calleeId == currentUserId &&
                        it.resolvedStatus() == CallStatus.RINGING &&
                        it.callerId in blockedIds
                }
            }.collect { blockedIncoming ->
                blockedIncoming.forEach { call ->
                    callRepository.updateCallStatus(call.id, CallStatus.DECLINED, 0L)
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: ChatFilter) {
        _selectedCustomFolderId.value = null
        _selectedFilter.value = filter
    }

    fun selectCustomFolder(folderId: String) {
        _selectedCustomFolderId.value = folderId
    }

    fun saveCustomFolders(folders: List<CustomFolder>, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            authRepository.saveCustomFolders(folders)
                .onSuccess {
                    if (_selectedCustomFolderId.value != null && folders.none { it.id == _selectedCustomFolderId.value }) {
                        _selectedCustomFolderId.value = null
                    }
                    _events.emit("تم تحديث مجلدات الدردشة")
                    onSaved()
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر حفظ المجلدات")
                }
        }
    }

    fun togglePinChat(chatId: String) {
        viewModelScope.launch {
            val current = currentUserProfile.value?.pinnedChatIds ?: emptyList()
            authRepository.updateChatPreferenceList("pinnedChatIds", chatId, current)
                .onSuccess { added ->
                    _events.emit(if (added) "تم تثبيت المحادثة في الأعلى" else "تم إلغاء تثبيت المحادثة")
                }
        }
    }

    fun toggleArchiveChat(chatId: String) {
        viewModelScope.launch {
            val current = currentUserProfile.value?.archivedChatIds ?: emptyList()
            authRepository.updateChatPreferenceList("archivedChatIds", chatId, current)
                .onSuccess { added ->
                    _events.emit(if (added) "تم نقل المحادثة إلى الأرشيف" else "تمت استعادة المحادثة من الأرشيف")
                }
        }
    }

    fun toggleMuteChat(chatId: String) {
        viewModelScope.launch {
            val current = currentUserProfile.value?.mutedChatIds ?: emptyList()
            authRepository.updateChatPreferenceList("mutedChatIds", chatId, current)
                .onSuccess { added ->
                    _events.emit(if (added) "تم كتم إشعارات المحادثة" else "تم تفعيل إشعارات المحادثة")
                }
        }
    }

    fun startDirectChat(peer: DirectoryUser, onChatReady: (String) -> Unit) {
        viewModelScope.launch {
            val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
            chatRepository.getOrCreateDirectChat(myName, peer)
                .onSuccess { chatId -> onChatReady(chatId) }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر بدء المحادثة")
                }
        }
    }

    fun openSavedMessages(onChatReady: (String) -> Unit) {
        val selfPeer = DirectoryUser(
            uid = currentUserId,
            displayName = "الرسائل المحفوظة",
        )
        startDirectChat(selfPeer, onChatReady)
    }

    fun createGroupChat(
        title: String,
        peers: List<DirectoryUser>,
        description: String = "",
        onChatReady: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
            chatRepository.createGroupChat(myName, title, peers, description)
                .onSuccess { chatId -> onChatReady(chatId) }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر إنشاء المجموعة")
                }
        }
    }

    fun createChannel(
        title: String,
        description: String,
        handle: String,
        publicChannel: Boolean,
        onChatReady: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val myName = currentUserProfile.value?.displayName ?: "مشرف القناة"
            chatRepository.createChannel(myName, title, description, handle, publicChannel)
                .onSuccess { chatId ->
                    _events.emit("تم إنشاء القناة بنجاح")
                    onChatReady(chatId)
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر إنشاء القناة")
                }
        }
    }

    fun subscribeToChannel(chat: Chat, onChatReady: (String) -> Unit) {
        viewModelScope.launch {
            val myName = currentUserProfile.value?.displayName ?: "مشترك"
            chatRepository.subscribeToChannel(chat, myName)
                .onSuccess { chatId ->
                    _events.emit("تم الاشتراك في ${chat.title}")
                    onChatReady(chatId)
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر الاشتراك في القناة")
                }
        }
    }

    fun joinByInviteCode(code: String, onChatReady: (String) -> Unit) {
        viewModelScope.launch {
            val myName = currentUserProfile.value?.displayName ?: "عضو جديد"
            chatRepository.joinByInviteCode(code, myName)
                .onSuccess { chatId ->
                    _events.emit("تم الانضمام بنجاح")
                    onChatReady(chatId)
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر الانضمام برمز الدعوة")
                }
        }
    }

    fun declineIncomingCall(callId: String) {
        viewModelScope.launch {
            callRepository.updateCallStatus(callId, CallStatus.DECLINED, 0L)
        }
    }

    fun acceptIncomingCall(callId: String, onAccepted: (String) -> Unit) {
        onAccepted(callId)
    }
}

class ChatRoomViewModel(
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository,
    private val callRepository: CallRepository,
    val chatId: String,
    val currentUserId: String,
    private val themePreferencesRepository: ThemePreferencesRepository? = null,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isSendingMedia = MutableStateFlow(false)
    val isSendingMedia: StateFlow<Boolean> = _isSendingMedia.asStateFlow()

    private val _replyingTo = MutableStateFlow<Message?>(null)
    val replyingTo: StateFlow<Message?> = _replyingTo.asStateFlow()

    private val _editingMessage = MutableStateFlow<Message?>(null)
    val editingMessage: StateFlow<Message?> = _editingMessage.asStateFlow()

    private val _selectedMessageIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedMessageIds: StateFlow<Set<String>> = _selectedMessageIds.asStateFlow()

    private val _visibleMessageLimit = MutableStateFlow(60)
    val visibleMessageLimit: StateFlow<Int> = _visibleMessageLimit.asStateFlow()

    private val _initialDraft = MutableStateFlow<String?>(null)
    val initialDraft: StateFlow<String?> = _initialDraft.asStateFlow()

    private var typingClearJob: Job? = null
    private var lastTypingSentAt: Long = 0L

    init {
        viewModelScope.launch {
            val saved = themePreferencesRepository?.allDraftsFlow?.firstOrNull()?.get(chatId).orEmpty()
            _initialDraft.value = saved
        }
    }

    val currentUserProfile: StateFlow<PrivateUser?> = authRepository.observePrivateProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val chatState: StateFlow<UiState<Chat?>> = chatRepository.observeChat(chatId, currentUserId)
        .map<Chat?, UiState<Chat?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل بيانات المحادثة")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<Message>>> = chatRepository.observeMessages(chatId, currentUserId)
        .map<List<Message>, UiState<List<Message>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل الرسائل")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allUserChats: StateFlow<List<Chat>> = chatRepository.observeUserChats(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val directoryUsers: StateFlow<List<DirectoryUser>> = chatRepository.observeDirectoryUsers()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val directoryMap: StateFlow<Map<String, DirectoryUser>> = directoryUsers
        .map { list -> list.associateBy { it.uid } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val bookmarkedMessageIds: StateFlow<Set<String>> = authRepository.observeBookmarks(currentUserId)
        .map { list -> list.map { it.messageId }.toSet() }
        .catch { emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    fun loadOlderMessages() {
        _visibleMessageLimit.value += 60
    }

    fun ensureMessageVisible(allMessages: List<Message>, messageId: String) {
        if (messageId.isBlank()) return
        val idx = allMessages.indexOfFirst { it.id == messageId }
        if (idx >= 0) {
            val fromEnd = allMessages.size - idx
            if (fromEnd > _visibleMessageLimit.value) {
                _visibleMessageLimit.value = fromEnd + 20
            }
        }
    }

    fun saveDraft(text: String) {
        viewModelScope.launch {
            themePreferencesRepository?.saveChatDraft(chatId, text)
        }
    }

    fun clearDraft() {
        viewModelScope.launch {
            themePreferencesRepository?.clearChatDraft(chatId)
        }
    }

    fun toggleBookmark(message: Message) {
        val chatTitle = (chatState.value as? UiState.Success)?.data
            ?.displayTitle(currentUserId, directoryMap.value)
            ?: "محادثة وصال"
        viewModelScope.launch {
            authRepository.toggleBookmark(message, chatTitle)
                .onSuccess { added ->
                    _events.emit(if (added) "تمت إضافة الرسالة للمحفوظات المميزة بنجمة" else "تمت إزالة النجمة من الرسالة")
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر حفظ الرسالة")
                }
        }
    }

    fun setReplyTarget(message: Message?) {
        _editingMessage.value = null
        _replyingTo.value = message
    }

    fun startEditing(message: Message) {
        _replyingTo.value = null
        _editingMessage.value = message
    }

    fun cancelEditing() {
        _editingMessage.value = null
    }

    fun commitEdit(newText: String) {
        val target = _editingMessage.value ?: return
        viewModelScope.launch {
            chatRepository.editTextMessage(chatId, target.id, newText)
                .onSuccess { _editingMessage.value = null }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر تعديل الرسالة") }
        }
    }

    fun toggleReaction(message: Message, emoji: String) {
        if (message.deleted) return
        viewModelScope.launch {
            chatRepository.toggleReaction(chatId, message.id, message.reactions, emoji)
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر إضافة التفاعل") }
        }
    }

    fun votePoll(message: Message, optionIndex: Int) {
        viewModelScope.launch {
            chatRepository.votePoll(chatId, message, optionIndex)
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر تسجيل الصوت") }
        }
    }

    fun closePoll(messageId: String) {
        viewModelScope.launch {
            chatRepository.closePoll(chatId, messageId)
                .onSuccess { _events.emit("تم إغلاق التصويت") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر إغلاق الاستطلاع") }
        }
    }

    fun trackChannelPostView(message: Message) {
        viewModelScope.launch {
            chatRepository.trackChannelPostView(chatId, message)
        }
    }

    fun pinMessage(message: Message) {
        val preview = buildReplyPreview(message)
        viewModelScope.launch {
            chatRepository.pinMessage(chatId, message.id, preview)
                .onSuccess { _events.emit("تم تثبيت الرسالة") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر تثبيت الرسالة") }
        }
    }

    fun unpinMessage() {
        viewModelScope.launch {
            chatRepository.unpinMessage(chatId)
                .onSuccess { _events.emit("تم إلغاء تثبيت الرسالة") }
        }
    }

    fun toggleMessageSelection(messageId: String) {
        val current = _selectedMessageIds.value.toMutableSet()
        if (!current.add(messageId)) current.remove(messageId)
        _selectedMessageIds.value = current
    }

    fun clearSelection() {
        _selectedMessageIds.value = emptySet()
    }

    fun deleteSelectedMessages(messages: List<Message>) {
        val ids = _selectedMessageIds.value
        val ownMsgs = messages.filter { it.id in ids && it.senderId == currentUserId && !it.deleted }
        viewModelScope.launch {
            ownMsgs.forEach { msg ->
                chatRepository.softDeleteMessage(chatId, msg.id)
            }
            _selectedMessageIds.value = emptySet()
            if (ownMsgs.isNotEmpty()) {
                _events.emit("تم حذف ${ownMsgs.size} رسائل")
            }
        }
    }

    fun forwardMessages(messagesToForward: List<Message>, targetChat: Chat) {
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        viewModelScope.launch {
            var successCount = 0
            messagesToForward.filter { !it.deleted }.forEach { msg ->
                chatRepository.forwardMessage(targetChat, senderName, msg)
                    .onSuccess { successCount++ }
            }
            _selectedMessageIds.value = emptySet()
            if (successCount > 0) {
                _events.emit("تمت إعادة التوجيه إلى ${targetChat.displayTitle(currentUserId)}")
            }
        }
    }

    fun onComposerTextChanged(text: String) {
        val now = System.currentTimeMillis()
        if (text.isNotBlank()) {
            if (now - lastTypingSentAt > 2500L) {
                lastTypingSentAt = now
                viewModelScope.launch { chatRepository.setTypingStatus(chatId, true) }
            }
            typingClearJob?.cancel()
            typingClearJob = viewModelScope.launch {
                delay(4000L)
                chatRepository.setTypingStatus(chatId, false)
                lastTypingSentAt = 0L
            }
        } else {
            typingClearJob?.cancel()
            lastTypingSentAt = 0L
            viewModelScope.launch { chatRepository.setTypingStatus(chatId, false) }
        }
    }

    fun clearTypingNow() {
        typingClearJob?.cancel()
        lastTypingSentAt = 0L
        viewModelScope.launch { chatRepository.setTypingStatus(chatId, false) }
    }

    fun toggleMuteCurrentChat() {
        viewModelScope.launch {
            val current = currentUserProfile.value?.mutedChatIds ?: emptyList()
            authRepository.updateChatPreferenceList("mutedChatIds", chatId, current)
                .onSuccess { muted ->
                    _events.emit(if (muted) "تم كتم إشعارات المحادثة" else "تم تفعيل الإشعارات")
                }
        }
    }

    fun toggleBlockPeer(peerId: String) {
        viewModelScope.launch {
            val current = currentUserProfile.value?.blockedUserIds ?: emptyList()
            authRepository.updateChatPreferenceList("blockedUserIds", peerId, current)
                .onSuccess { blocked ->
                    _events.emit(if (blocked) "تم حظر جهة الاتصال" else "تم إلغاء الحظر")
                }
        }
    }

    fun submitReport(targetId: String, targetType: String, reason: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            authRepository.submitReport(targetId, targetType, reason)
                .onSuccess {
                    _events.emit("تم إرسال البلاغ للمراجعة")
                    onDone()
                }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر إرسال البلاغ") }
        }
    }

    fun updateGroupDetails(title: String, description: String, onSaved: () -> Unit) {
        viewModelScope.launch {
            chatRepository.updateGroupDetails(chatId, title, description)
                .onSuccess {
                    _events.emit("تم تحديث البيانات")
                    onSaved()
                }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر التحديث") }
        }
    }

    fun updateGroupPermissions(sendMessages: Boolean, createPolls: Boolean, addMembers: Boolean) {
        viewModelScope.launch {
            chatRepository.updateGroupPermissions(chatId, sendMessages, createPolls, addMembers)
                .onSuccess { _events.emit("تم تحديث صلاحيات الأعضاء") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر تحديث الصلاحيات") }
        }
    }

    fun toggleMemberAdmin(memberId: String) {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            chatRepository.toggleMemberAdmin(chat, memberId)
                .onSuccess { promoted ->
                    _events.emit(if (promoted) "تمت ترقية العضو لمشرف" else "تمت إزالة صلاحية الإشراف")
                }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر تغيير الصلاحية") }
        }
    }

    fun regenerateInviteCode() {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            chatRepository.regenerateInviteCode(chat)
                .onSuccess { _events.emit("تم تحديث رابط الدعوة بنجاح") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر تحديث رمز الدعوة") }
        }
    }

    fun leaveChatOrChannel(onLeft: () -> Unit) {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            chatRepository.leaveChatOrChannel(chat)
                .onSuccess {
                    _events.emit("تمت المغادرة")
                    onLeft()
                }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر المغادرة") }
        }
    }

    fun addGroupMember(peer: DirectoryUser) {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            chatRepository.addGroupMember(chat, peer)
                .onSuccess { _events.emit("تمت إضافة ${peer.displayName}") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر إضافة العضو") }
        }
    }

    fun removeGroupMember(memberId: String) {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            chatRepository.removeGroupMember(chat, memberId)
                .onSuccess { _events.emit("تمت إزالة العضو") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر إزالة العضو") }
        }
    }

    fun markMessagesAsRead(chat: Chat, messages: List<Message>) {
        val hasUnreadBadge = chat.unreadCountFor(currentUserId) > 0
        val sendReceipts = currentUserProfile.value?.readReceiptsEnabled ?: true
        val unreadMsgs = messages.filter { currentUserId !in it.readBy }
        if (!hasUnreadBadge && (!sendReceipts || unreadMsgs.isEmpty())) return
        viewModelScope.launch {
            chatRepository.markChatAsRead(chat, unreadMsgs, sendReadReceipts = sendReceipts)
        }
    }

    fun sendText(text: String) {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        val reply = _replyingTo.value
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        clearTypingNow()
        viewModelScope.launch {
            chatRepository.sendMessage(
                chat = chat,
                senderName = senderName,
                type = MessageType.TEXT,
                text = text,
                replyToId = reply?.id?.takeIf { it.isNotBlank() },
                replyPreview = reply?.let { buildReplyPreview(it) },
            ).onSuccess {
                _replyingTo.value = null
                themePreferencesRepository?.clearChatDraft(chatId)
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر إرسال الرسالة")
            }
        }
    }

    fun sendImage(base64: String, caption: String = "") {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        val reply = _replyingTo.value
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        viewModelScope.launch {
            _isSendingMedia.value = true
            chatRepository.sendMessage(
                chat = chat,
                senderName = senderName,
                type = MessageType.IMAGE,
                text = caption,
                mediaBase64 = base64,
                replyToId = reply?.id?.takeIf { it.isNotBlank() },
                replyPreview = reply?.let { buildReplyPreview(it) },
            ).onSuccess {
                _replyingTo.value = null
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر إرسال الصورة")
            }
            _isSendingMedia.value = false
        }
    }

    fun sendVideo(videoBase64: String, thumbnailBase64: String, durationMs: Long, caption: String = "") {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        val reply = _replyingTo.value
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        viewModelScope.launch {
            _isSendingMedia.value = true
            chatRepository.sendMessage(
                chat = chat,
                senderName = senderName,
                type = MessageType.VIDEO,
                text = caption,
                mediaBase64 = videoBase64,
                thumbnailBase64 = thumbnailBase64,
                mimeType = "video/mp4",
                durationMs = durationMs,
                replyToId = reply?.id?.takeIf { it.isNotBlank() },
                replyPreview = reply?.let { buildReplyPreview(it) },
            ).onSuccess {
                _replyingTo.value = null
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر إرسال الفيديو")
            }
            _isSendingMedia.value = false
        }
    }

    fun sendPoll(question: String, options: List<String>, anonymous: Boolean, multiChoice: Boolean) {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        viewModelScope.launch {
            chatRepository.sendMessage(
                chat = chat,
                senderName = senderName,
                type = MessageType.POLL,
                text = question,
                pollQuestion = question,
                pollOptions = options,
                pollAnonymous = anonymous,
                pollMultiChoice = multiChoice,
            ).onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر إنشاء الاستطلاع")
            }
        }
    }

    fun sendVoice(base64: String, durationMs: Long, waveform: List<Long>) {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        val reply = _replyingTo.value
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        viewModelScope.launch {
            _isSendingMedia.value = true
            chatRepository.sendMessage(
                chat = chat,
                senderName = senderName,
                type = MessageType.AUDIO,
                text = "",
                mediaBase64 = base64,
                mimeType = "audio/mp4",
                durationMs = durationMs,
                waveform = waveform,
                replyToId = reply?.id?.takeIf { it.isNotBlank() },
                replyPreview = reply?.let { buildReplyPreview(it) },
            ).onSuccess {
                _replyingTo.value = null
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر إرسال الرسالة الصوتية")
            }
            _isSendingMedia.value = false
        }
    }

    fun sendFile(base64: String, fileName: String, mimeType: String, fileSizeBytes: Long) {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        val reply = _replyingTo.value
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        viewModelScope.launch {
            _isSendingMedia.value = true
            chatRepository.sendMessage(
                chat = chat,
                senderName = senderName,
                type = MessageType.FILE,
                text = "",
                mediaBase64 = base64,
                fileName = fileName,
                mimeType = mimeType,
                fileSizeBytes = fileSizeBytes,
                replyToId = reply?.id?.takeIf { it.isNotBlank() },
                replyPreview = reply?.let { buildReplyPreview(it) },
            ).onSuccess {
                _replyingTo.value = null
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر إرسال الملف")
            }
            _isSendingMedia.value = false
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            chatRepository.softDeleteMessage(chatId, messageId)
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر حذف الرسالة")
                }
        }
    }

    fun initiateCall(callType: CallType, onCallCreated: (String) -> Unit) {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        val peerId = chat.peerId(currentUserId)
        if (peerId == null) {
            viewModelScope.launch {
                _events.emit("المكالمات المباشرة متاحة في المحادثات الفردية")
            }
            return
        }
        val blockedIds = currentUserProfile.value?.blockedUserIds ?: emptyList()
        if (peerId in blockedIds) {
            viewModelScope.launch {
                _events.emit("قم بإلغاء حظر جهة الاتصال أولاً لإجراء مكالمة")
            }
            return
        }
        val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        val peerName = chat.displayTitle(currentUserId, directoryMap.value)
        viewModelScope.launch {
            callRepository.startCall(myName, peerId, peerName, callType)
                .onSuccess { callId -> onCallCreated(callId) }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر بدء المكالمة")
                }
        }
    }

    fun initiateCallForPeer(peer: DirectoryUser, callType: CallType, onCallCreated: (String) -> Unit) {
        val blockedIds = currentUserProfile.value?.blockedUserIds ?: emptyList()
        if (peer.uid in blockedIds) {
            viewModelScope.launch {
                _events.emit("قم بإلغاء حظر جهة الاتصال أولاً لإجراء مكالمة")
            }
            return
        }
        val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        viewModelScope.launch {
            callRepository.startCall(myName, peer.uid, peer.displayName, callType)
                .onSuccess { callId -> onCallCreated(callId) }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر بدء المكالمة")
                }
        }
    }

    fun buildReplyPreview(message: Message): String {
        val content = when (message.resolvedType()) {
            MessageType.TEXT -> message.text
            MessageType.IMAGE -> "📷 صورة"
            MessageType.VIDEO -> "🎬 فيديو"
            MessageType.AUDIO -> "🎤 رسالة صوتية"
            MessageType.FILE -> "📎 ${message.fileName ?: "ملف"}"
            MessageType.POLL -> "📊 ${message.pollQuestion ?: "استطلاع"}"
            MessageType.SYSTEM -> message.text
        }
        return "${message.senderName}: $content".take(150)
    }
}

class StatusViewModel(
    private val statusRepository: StatusRepository,
    private val authRepository: AuthRepository,
    private val chatRepository: ChatRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    val currentUserProfile: StateFlow<PrivateUser?> = authRepository.observePrivateProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val directoryUsers: StateFlow<List<DirectoryUser>> = chatRepository.observeDirectoryUsers()
        .map { list -> list.filter { it.uid != currentUserId } }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val directoryMap: StateFlow<Map<String, DirectoryUser>> = directoryUsers
        .map { list -> list.associateBy { it.uid } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val statusesState: StateFlow<UiState<List<AuthorStatusGroup>>> = combine(
        statusRepository.observeActiveStatuses(currentUserId),
        currentUserProfile,
        directoryUsers,
    ) { items, profile, contacts ->
        val contactIds = contacts.map { it.uid }.toSet()
        val dirById = contacts.associateBy { it.uid }
        val mutedAuthors = profile?.mutedStoryAuthorIds?.toSet() ?: emptySet()
        val blockedIds = profile?.blockedUserIds?.toSet() ?: emptySet()
        val visibleItems = items.filter { it.authorId !in blockedIds && it.isVisibleTo(currentUserId, contactIds) }
        val grouped = visibleItems.groupBy { it.authorId }.map { (authorId, list) ->
            val first = list.first()
            val dir = dirById[authorId]
            val unseen = list.any { currentUserId !in it.viewerIds }
            val resolvedName = if (authorId == currentUserId) {
                profile?.displayName?.takeIf { it.isNotBlank() } ?: first.authorName
            } else {
                dir?.displayName?.takeIf { it.isNotBlank() } ?: first.authorName
            }
            val resolvedPhoto = if (authorId == currentUserId) {
                profile?.photoBase64?.takeIf { it.isNotBlank() }
            } else {
                dir?.visiblePhotoBase64()
            }
            AuthorStatusGroup(
                authorId = authorId,
                authorName = resolvedName,
                authorColorIndex = first.authorColorIndex.toInt(),
                statuses = list,
                hasUnseen = unseen,
                isMuted = authorId in mutedAuthors,
                authorPhotoBase64 = resolvedPhoto,
            )
        }.sortedWith(
            compareByDescending<AuthorStatusGroup> { it.authorId == currentUserId }
                .thenBy { it.isMuted }
                .thenByDescending { it.hasUnseen }
        )
        UiState.Success(grouped) as UiState<List<AuthorStatusGroup>>
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل القصص")))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myArchiveState: StateFlow<UiState<List<StatusItem>>> = statusRepository.observeMyStoryArchive(currentUserId)
        .map<List<StatusItem>, UiState<List<StatusItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل أرشيف القصص")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun postImageStatus(
        base64: String,
        caption: String,
        privacyMode: StoryPrivacy = StoryPrivacy.EVERYONE,
        allowedViewerIds: List<String> = emptyList(),
        excludedViewerIds: List<String> = emptyList(),
        durationHours: Int = 24,
        onDone: () -> Unit,
    ) {
        val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        viewModelScope.launch {
            statusRepository.postStatus(
                authorName = myName,
                type = StatusType.IMAGE,
                caption = caption,
                mediaBase64 = base64,
                privacyMode = privacyMode,
                allowedViewerIds = allowedViewerIds,
                excludedViewerIds = excludedViewerIds,
                durationHours = durationHours,
            ).onSuccess {
                _events.emit("تم نشر القصة المصورة")
                onDone()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر نشر الصورة")
            }
        }
    }

    fun postVideoStatus(
        videoBase64: String,
        thumbnailBase64: String,
        caption: String,
        privacyMode: StoryPrivacy = StoryPrivacy.EVERYONE,
        allowedViewerIds: List<String> = emptyList(),
        excludedViewerIds: List<String> = emptyList(),
        durationHours: Int = 24,
        onDone: () -> Unit,
    ) {
        val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        viewModelScope.launch {
            statusRepository.postStatus(
                authorName = myName,
                type = StatusType.VIDEO,
                caption = caption,
                mediaBase64 = videoBase64,
                thumbnailBase64 = thumbnailBase64,
                privacyMode = privacyMode,
                allowedViewerIds = allowedViewerIds,
                excludedViewerIds = excludedViewerIds,
                durationHours = durationHours,
            ).onSuccess {
                _events.emit("تم نشر قصة الفيديو")
                onDone()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر نشر الفيديو")
            }
        }
    }

    fun markViewed(statusId: String) {
        viewModelScope.launch {
            statusRepository.markStatusViewed(statusId)
        }
    }

    fun toggleStoryReaction(status: StatusItem, emoji: String) {
        viewModelScope.launch {
            statusRepository.toggleStoryReaction(status.id, status.reactions, emoji)
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر حفظ التفاعل") }
        }
    }

    fun updateStoryMetadata(
        statusId: String,
        caption: String,
        privacyMode: StoryPrivacy,
        allowedViewerIds: List<String>,
        excludedViewerIds: List<String>,
        archived: Boolean,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            statusRepository.updateStoryMetadata(
                statusId = statusId,
                caption = caption,
                privacyMode = privacyMode,
                allowedViewerIds = allowedViewerIds,
                excludedViewerIds = excludedViewerIds,
                archived = archived,
            ).onSuccess {
                _events.emit(if (archived) "تمت أرشفة القصة" else "تم تحديث القصة")
                onDone()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر تحديث القصة")
            }
        }
    }

    fun toggleMuteStoryAuthor(authorId: String) {
        viewModelScope.launch {
            val current = currentUserProfile.value?.mutedStoryAuthorIds ?: emptyList()
            authRepository.updateChatPreferenceList("mutedStoryAuthorIds", authorId, current)
                .onSuccess { muted ->
                    _events.emit(if (muted) "تم كتم قصص المستخدم" else "تم إلغاء كتم القصص")
                }
        }
    }

    fun replyToStory(
        authorId: String,
        authorName: String,
        storyPreview: String,
        replyText: String,
        onSent: (String) -> Unit,
    ) {
        val cleanReply = replyText.trim()
        if (cleanReply.isEmpty() || authorId == currentUserId) return
        val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        val peer = DirectoryUser(uid = authorId, displayName = authorName)
        viewModelScope.launch {
            chatRepository.getOrCreateDirectChat(myName, peer)
                .onSuccess { chatId ->
                    val chat = chatRepository.observeChat(chatId, currentUserId).firstOrNull()
                        ?: Chat(id = chatId, participantIds = listOf(currentUserId, authorId))
                    chatRepository.sendMessage(
                        chat = chat,
                        senderName = myName,
                        type = MessageType.TEXT,
                        text = cleanReply,
                        replyPreview = "رد على قصة: ${storyPreview.ifBlank { "قصة" }.take(70)}",
                    ).onSuccess {
                        _events.emit("تم إرسال ردك إلى $authorName")
                        onSent(chatId)
                    }
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر إرسال الرد")
                }
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            statusRepository.deleteStatus(statusId)
                .onSuccess { _events.emit("تم حذف القصة") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر حذف القصة") }
        }
    }
}

class CallsViewModel(
    private val callRepository: CallRepository,
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    val currentUserProfile: StateFlow<PrivateUser?> = authRepository.observePrivateProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _selectedFilter = MutableStateFlow(CallFilter.ALL)
    val selectedFilter: StateFlow<CallFilter> = _selectedFilter.asStateFlow()

    val callsState: StateFlow<UiState<List<CallRecord>>> = callRepository.observeCalls(currentUserId)
        .map<List<CallRecord>, UiState<List<CallRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل سجل المكالمات")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val filteredCallsState: StateFlow<UiState<List<CallRecord>>> = combine(
        callsState,
        _selectedFilter,
    ) { state, filter ->
        when (state) {
            is UiState.Success -> {
                val filtered = state.data.filter { call ->
                    val st = call.resolvedStatus()
                    val isMissed = st == CallStatus.MISSED || st == CallStatus.DECLINED
                    val isOutgoing = call.callerId == currentUserId
                    when (filter) {
                        CallFilter.ALL -> true
                        CallFilter.MISSED -> isMissed
                        CallFilter.INCOMING -> !isOutgoing && !isMissed
                        CallFilter.OUTGOING -> isOutgoing
                        CallFilter.VIDEO -> call.resolvedCallType() == CallType.VIDEO
                        CallFilter.AUDIO -> call.resolvedCallType() == CallType.AUDIO
                    }
                }
                UiState.Success(filtered)
            }
            else -> state
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val contacts: StateFlow<List<DirectoryUser>> = chatRepository.observeDirectoryUsers()
        .map { list -> list.filter { it.uid != currentUserId } }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val directoryMap: StateFlow<Map<String, DirectoryUser>> = contacts
        .map { list -> list.associateBy { it.uid } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val blockedUserIds: StateFlow<Set<String>> = currentUserProfile
        .map { it?.blockedUserIds?.toSet() ?: emptySet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    fun selectFilter(filter: CallFilter) {
        _selectedFilter.value = filter
    }

    fun startCallWithPeer(calleeId: String, calleeName: String, callType: CallType, onCallStarted: (String) -> Unit) {
        if (calleeId in blockedUserIds.value) {
            viewModelScope.launch {
                _events.emit("قم بإلغاء حظر جهة الاتصال أولاً لإجراء مكالمة")
            }
            return
        }
        val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        viewModelScope.launch {
            callRepository.startCall(myName, calleeId, calleeName, callType)
                .onSuccess { callId -> onCallStarted(callId) }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر بدء المكالمة") }
        }
    }
}

class ActiveCallViewModel(
    private val appContext: Context,
    private val callRepository: CallRepository,
    private val callId: String,
    val currentUserId: String,
) : ViewModel() {

    val callState: StateFlow<UiState<CallRecord?>> = callRepository.observeCall(callId, currentUserId)
        .map<CallRecord?, UiState<CallRecord?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر الاتصال بالمكالمة")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _connectionState = MutableStateFlow(WebRtcConnectionState.IDLE)
    val connectionState: StateFlow<WebRtcConnectionState> = _connectionState.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _audioRoute = MutableStateFlow(AudioRoute.EARPIECE)
    val audioRoute: StateFlow<AudioRoute> = _audioRoute.asStateFlow()

    private val _bluetoothAvailable = MutableStateFlow(false)
    val bluetoothAvailable: StateFlow<Boolean> = _bluetoothAvailable.asStateFlow()

    private val _isMicMuted = MutableStateFlow(false)
    val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

    private val _isLocalVideoEnabled = MutableStateFlow(true)
    val isLocalVideoEnabled: StateFlow<Boolean> = _isLocalVideoEnabled.asStateFlow()

    private var webRtcManager: WebRtcCallManager? = null
    private var offerStarted = false
    private var remoteAnswerApplied = false
    private var answerStarted = false
    private var pendingAcceptCall = false
    private var pendingAcceptWithVideo = true
    private var iceObserverJob: Job? = null
    private var ringingTimeoutJob: Job? = null
    private val appliedIceIds = mutableSetOf<String>()

    val eglContext: EglBase.Context?
        get() = webRtcManager?.eglBase?.eglBaseContext

    init {
        viewModelScope.launch {
            callState.collect { st ->
                val record = (st as? UiState.Success)?.data ?: return@collect
                val isCaller = record.callerId == currentUserId
                val isVideo = record.resolvedCallType() == CallType.VIDEO
                val callStatus = record.resolvedStatus()

                if (callStatus == CallStatus.ENDED || callStatus == CallStatus.DECLINED || callStatus == CallStatus.MISSED) {
                    ringingTimeoutJob?.cancel()
                    ringingTimeoutJob = null
                    _connectionState.value = WebRtcConnectionState.ENDED
                    return@collect
                }

                if (callStatus == CallStatus.ACTIVE) {
                    ringingTimeoutJob?.cancel()
                    ringingTimeoutJob = null
                } else if (isCaller && callStatus == CallStatus.RINGING && ringingTimeoutJob == null) {
                    ringingTimeoutJob = viewModelScope.launch {
                        delay(45_000L)
                        val latest = (callState.value as? UiState.Success)?.data
                        if (latest?.resolvedStatus() == CallStatus.RINGING) {
                            callRepository.updateCallStatus(callId, CallStatus.MISSED, 0L)
                        }
                    }
                }

                if (isCaller && !offerStarted && webRtcManager != null && callStatus == CallStatus.RINGING) {
                    offerStarted = true
                    val sdp = webRtcManager?.createOfferSdp()
                    if (!sdp.isNullOrBlank()) {
                        callRepository.publishOfferSdp(callId, sdp)
                    }
                }

                if (isCaller && !remoteAnswerApplied && !record.answerSdp.isNullOrBlank() && webRtcManager != null) {
                    remoteAnswerApplied = true
                    webRtcManager?.applyRemoteAnswer(record.answerSdp)
                }

                if (!isCaller && pendingAcceptCall && !answerStarted && !record.offerSdp.isNullOrBlank()) {
                    performCalleeAccept(record.offerSdp, isVideo && pendingAcceptWithVideo)
                }
            }
        }
    }

    fun ensureMediaEngineReady(isVideoCall: Boolean) {
        if (webRtcManager != null) {
            webRtcManager?.refreshBluetoothAvailability()
            return
        }
        val manager = WebRtcCallManager(
            context = appContext,
            isVideoCall = isVideoCall,
            onLocalIceCandidate = { candidate ->
                val record = (callState.value as? UiState.Success)?.data ?: return@WebRtcCallManager
                viewModelScope.launch {
                    callRepository.sendIceCandidate(
                        callId = callId,
                        participantIds = record.participantIds,
                        sdpMid = candidate.sdpMid ?: "0",
                        sdpMLineIndex = candidate.sdpMLineIndex,
                        candidate = candidate.sdp,
                    )
                }
            },
        )
        manager.initialize()
        webRtcManager = manager
        _isLocalVideoEnabled.value = isVideoCall

        viewModelScope.launch { manager.connectionState.collect { _connectionState.value = it } }
        viewModelScope.launch { manager.localVideoTrack.collect { _localVideoTrack.value = it } }
        viewModelScope.launch { manager.remoteVideoTrack.collect { _remoteVideoTrack.value = it } }
        viewModelScope.launch { manager.audioRoute.collect { _audioRoute.value = it } }
        viewModelScope.launch { manager.bluetoothAvailable.collect { _bluetoothAvailable.value = it } }

        iceObserverJob?.cancel()
        iceObserverJob = viewModelScope.launch {
            callRepository.observeIceCandidates(callId, currentUserId)
                .catch { }
                .collect { signals ->
                    signals.forEach { sig ->
                        if (appliedIceIds.add(sig.id)) {
                            manager.addRemoteIceCandidate(
                                IceCandidate(sig.sdpMid, sig.sdpMLineIndex, sig.candidate)
                            )
                        }
                    }
                }
        }

        // Trigger offer if caller
        val current = (callState.value as? UiState.Success)?.data
        if (current != null && current.callerId == currentUserId && !offerStarted && current.resolvedStatus() == CallStatus.RINGING) {
            offerStarted = true
            viewModelScope.launch {
                val sdp = manager.createOfferSdp()
                if (!sdp.isNullOrBlank()) {
                    callRepository.publishOfferSdp(callId, sdp)
                }
            }
        } else if (current != null && current.callerId != currentUserId && pendingAcceptCall && !answerStarted && !current.offerSdp.isNullOrBlank()) {
            viewModelScope.launch {
                performCalleeAccept(current.offerSdp, isVideoCall && pendingAcceptWithVideo)
            }
        }
    }

    fun acceptCall(withVideo: Boolean = true) {
        pendingAcceptCall = true
        pendingAcceptWithVideo = withVideo
        val record = (callState.value as? UiState.Success)?.data
        val isVideo = (record?.resolvedCallType() == CallType.VIDEO) && withVideo
        ensureMediaEngineReady(isVideo)
        val offerSdp = record?.offerSdp
        if (!offerSdp.isNullOrBlank() && !answerStarted) {
            viewModelScope.launch {
                performCalleeAccept(offerSdp, isVideo)
            }
        } else if (record != null && offerSdp.isNullOrBlank()) {
            // Fallback status update while waiting for SDP offer
            viewModelScope.launch {
                callRepository.acceptCallWithAnswer(callId, null, isVideo)
            }
        }
    }

    private suspend fun performCalleeAccept(offerSdp: String, withVideo: Boolean) {
        if (answerStarted) return
        answerStarted = true
        ensureMediaEngineReady(withVideo)
        val answerSdp = webRtcManager?.acceptOfferAndCreateAnswer(offerSdp)
        callRepository.acceptCallWithAnswer(callId, answerSdp, withVideo)
    }

    fun toggleMute() {
        val next = !_isMicMuted.value
        _isMicMuted.value = next
        webRtcManager?.setMicMuted(next)
    }

    fun toggleLocalVideo() {
        val next = !_isLocalVideoEnabled.value
        _isLocalVideoEnabled.value = next
        webRtcManager?.setLocalVideoEnabled(next)
        val record = (callState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            callRepository.updateVideoEnabled(callId, record.callerId == currentUserId, next)
        }
    }

    fun switchCamera() {
        webRtcManager?.switchCamera()
    }

    fun selectAudioRoute(route: AudioRoute) {
        webRtcManager?.selectAudioRoute(route)
    }

    fun refreshBluetooth() {
        webRtcManager?.refreshBluetoothAvailability()
    }

    fun endCall(durationSeconds: Long, wasAnswered: Boolean, isCaller: Boolean) {
        ringingTimeoutJob?.cancel()
        ringingTimeoutJob = null
        iceObserverJob?.cancel()
        webRtcManager?.dispose()
        webRtcManager = null
        viewModelScope.launch {
            val targetStatus = when {
                wasAnswered -> CallStatus.ENDED
                isCaller -> CallStatus.MISSED
                else -> CallStatus.DECLINED
            }
            callRepository.updateCallStatus(callId, targetStatus, durationSeconds)
        }
    }

    override fun onCleared() {
        ringingTimeoutJob?.cancel()
        iceObserverJob?.cancel()
        webRtcManager?.dispose()
        webRtcManager = null
        super.onCleared()
    }
}

class SettingsViewModel(
    private val authRepository: AuthRepository,
    private val chatRepository: ChatRepository,
    private val statusRepository: StatusRepository,
    private val themePreferencesRepository: ThemePreferencesRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBackingUp = MutableStateFlow(false)
    val isBackingUp: StateFlow<Boolean> = _isBackingUp.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _currentSessionId = MutableStateFlow("")
    val currentSessionId: StateFlow<String> = _currentSessionId.asStateFlow()

    val profileState: StateFlow<UiState<PrivateUser?>> = authRepository.observePrivateProfile(currentUserId)
        .map<PrivateUser?, UiState<PrivateUser?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل الملف الشخصي")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val backupsState: StateFlow<UiState<List<BackupRecord>>> = authRepository.observeBackups(currentUserId)
        .map<List<BackupRecord>, UiState<List<BackupRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل النسخ الاحتياطية")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val sessionsState: StateFlow<UiState<List<SessionRecord>>> = authRepository.observeSessions(currentUserId)
        .map<List<SessionRecord>, UiState<List<SessionRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل الجلسات")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val directoryUsers: StateFlow<List<DirectoryUser>> = chatRepository.observeDirectoryUsers()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userChats: StateFlow<List<Chat>> = chatRepository.observeUserChats(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userStories: StateFlow<List<StatusItem>> = statusRepository.observeMyStoryArchive(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val wallpaperPreset: StateFlow<WallpaperPreset> = themePreferencesRepository.wallpaperPresetFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WallpaperPreset.AURORA_LAVENDER)

    val notificationsEnabled: StateFlow<Boolean> = themePreferencesRepository.notificationsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val inAppSoundsEnabled: StateFlow<Boolean> = themePreferencesRepository.inAppSoundsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val autoBackupEnabled: StateFlow<Boolean> = themePreferencesRepository.autoBackupEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val lastBackupMillis: StateFlow<Long> = themePreferencesRepository.lastBackupMillisFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0L)

    init {
        viewModelScope.launch {
            val sid = themePreferencesRepository.getOrCreateDeviceSessionId()
            _currentSessionId.value = sid
            authRepository.registerDeviceSession(sid)
        }
    }

    fun refreshCacheSize(context: Context) {
        viewModelScope.launch {
            _cacheSizeBytes.value = MediaCompressor.calculateCacheSizeBytes(context)
        }
    }

    fun clearCache(context: Context) {
        viewModelScope.launch {
            val cleared = MediaCompressor.clearAppCache(context)
            _cacheSizeBytes.value = MediaCompressor.calculateCacheSizeBytes(context)
            val kb = (cleared / 1024L).coerceAtLeast(0L)
            _events.emit("تم تنظيف $kb كيلوبايت من ذاكرة التخزين المؤقت")
        }
    }

    fun updateProfile(
        displayName: String,
        about: String,
        username: String = "",
        photoBase64: String? = null,
        clearPhoto: Boolean = false,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            authRepository.updateProfile(displayName, about, username, photoBase64, clearPhoto)
                .onSuccess {
                    _events.emit("تم تحديث الملف الشخصي")
                    onSaved()
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر حفظ التعديلات")
                }
        }
    }

    fun updatePrivacySettings(
        lastSeenPrivacy: VisibilityLevel,
        profilePhotoPrivacy: VisibilityLevel,
        storyPrivacyDefault: StoryPrivacy,
        readReceiptsEnabled: Boolean,
    ) {
        viewModelScope.launch {
            authRepository.updatePrivacySettings(
                lastSeenPrivacy = lastSeenPrivacy,
                profilePhotoPrivacy = profilePhotoPrivacy,
                storyPrivacyDefault = storyPrivacyDefault,
                readReceiptsEnabled = readReceiptsEnabled,
            ).onSuccess {
                _events.emit("تم حفظ إعدادات الخصوصية")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر حفظ إعدادات الخصوصية")
            }
        }
    }

    fun setWallpaperPreset(preset: WallpaperPreset) {
        viewModelScope.launch {
            themePreferencesRepository.setWallpaperPreset(preset)
            authRepository.setCloudWallpaperPreset(preset.name)
            _events.emit("تم تفعيل خلفية ${preset.displayName}")
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themePreferencesRepository.setNotificationsEnabled(enabled)
        }
    }

    fun setInAppSoundsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themePreferencesRepository.setInAppSoundsEnabled(enabled)
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themePreferencesRepository.setAutoBackupEnabled(enabled)
        }
    }

    fun createCloudBackup() {
        if (_isBackingUp.value) return
        val profile = (profileState.value as? UiState.Success)?.data
        val chats = userChats.value
        val stories = userStories.value
        viewModelScope.launch {
            _isBackingUp.value = true
            authRepository.createCloudBackup(
                profile = profile,
                chatCount = chats.size,
                estimatedMessageCount = chats.size * 12,
                storyCount = stories.size,
            ).onSuccess {
                themePreferencesRepository.setLastBackupMillis(System.currentTimeMillis())
                _events.emit("تم إنشاء نسخة احتياطية سحابية عبر Firestore بنجاح")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر إنشاء النسخة الاحتياطية")
            }
            _isBackingUp.value = false
        }
    }

    fun restoreCloudBackup(backup: BackupRecord) {
        viewModelScope.launch {
            authRepository.restoreCloudBackup(backup)
                .onSuccess {
                    val preset = WallpaperPreset.fromRaw(backup.wallpaperPreset)
                    themePreferencesRepository.setWallpaperPreset(preset)
                    _events.emit("تمت استعادة الإعدادات والمجلدات والمحادثات المثبتة")
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر استعادة النسخة")
                }
        }
    }

    fun deleteCloudBackup(backupId: String) {
        viewModelScope.launch {
            authRepository.deleteCloudBackup(backupId)
                .onSuccess { _events.emit("تم حذف النسخة الاحتياطية") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر حذف النسخة") }
        }
    }

    fun revokeSession(sessionId: String) {
        viewModelScope.launch {
            authRepository.revokeDeviceSession(sessionId)
                .onSuccess { _events.emit("تم إنهاء الجلسة بنجاح") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر إنهاء الجلسة") }
        }
    }

    fun openSavedMessages(onChatReady: (String) -> Unit) {
        viewModelScope.launch {
            val myName = (profileState.value as? UiState.Success)?.data?.displayName ?: "مستخدم وصال"
            chatRepository.getOrCreateDirectChat(
                myName,
                DirectoryUser(uid = currentUserId, displayName = "الرسائل المحفوظة")
            ).onSuccess(onChatReady)
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر فتح الرسائل المحفوظة") }
        }
    }

    fun unblockUser(peerId: String) {
        viewModelScope.launch {
            val current = (profileState.value as? UiState.Success)?.data?.blockedUserIds ?: emptyList()
            authRepository.updateChatPreferenceList("blockedUserIds", peerId, current)
                .onSuccess { _events.emit("تم إلغاء الحظر") }
        }
    }

    fun deleteUserAccount(credentialManager: CredentialManager) {
        viewModelScope.launch {
            authRepository.deleteAccount(credentialManager)
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "يرجى إعادة تسجيل الدخول ثم المحاولة لحذف الحساب")
                }
        }
    }
}
