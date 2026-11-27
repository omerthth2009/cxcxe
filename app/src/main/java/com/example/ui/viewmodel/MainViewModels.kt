package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.SmartAiRepository
import com.example.data.ai.SmartThreadToolsResult
import com.example.data.firestore.extractRootFirestoreMessage
import com.example.data.media.ChatMediaManager
import com.example.data.media.MediaAttachmentKind
import com.example.data.media.MediaCompressor
import com.example.data.media.MediaUploadProgress
import com.example.data.media.StagedChatFile
import com.example.data.media.StagedChatMedia
import com.example.data.media.VoiceNoteManager
import com.example.data.media.WesalSoundPlayer
import com.example.data.model.AuthorStatusGroup
import com.example.data.model.BackupProgressState
import com.example.data.model.BackupRecord
import com.example.data.model.CallPeerSignal
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.Chat
import com.example.data.model.ChatNotifMode
import com.example.data.model.ChatSortOrder
import com.example.data.model.ChatType
import com.example.data.model.ContactRecord
import com.example.data.model.ContactRequest
import com.example.data.model.ContactRequestStatus
import com.example.data.model.CustomFolder
import com.example.data.model.DirectoryUser
import com.example.data.model.GroupActivity
import com.example.data.model.GroupActivityType
import com.example.data.model.InChatSearchFilter
import com.example.data.model.LastBackupMeta
import com.example.data.model.Message
import com.example.data.model.MessageReminder
import com.example.data.model.MessageTranslationUiState
import com.example.data.model.MessageType
import com.example.data.model.NotificationTonePreset
import com.example.data.model.OutboxMessage
import com.example.data.model.PresenceStatus
import com.example.data.model.PrivateUser
import com.example.data.model.RestoreMergeSummary
import com.example.data.model.RsvpResponse
import com.example.data.model.ScheduledMessage
import com.example.data.model.SessionRecord
import com.example.data.model.StatusBackgroundPreset
import com.example.data.model.StatusItem
import com.example.data.model.StatusType
import com.example.data.model.StoryPrivacy
import com.example.data.model.UiState
import com.example.data.model.UsernameAvailability
import com.example.data.model.UsernameLookupState
import com.example.data.model.UsernamePolicy
import com.example.data.model.UsernameValidationResult
import com.example.data.model.VisibilityLevel
import com.example.data.model.VoiceTranscriptUiState
import com.example.data.network.NetworkConnectivityObserver
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.CallRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.StatusRepository
import com.example.data.webrtc.AudioRoute
import com.example.data.webrtc.CallNetworkStats
import com.example.data.webrtc.WebRtcCallManager
import com.example.data.webrtc.WebRtcConnectionState
import com.example.data.work.CloudBackupScheduler
import com.example.data.work.MessageOutboxScheduler
import com.example.data.work.OutboxRetryClassifier
import com.example.data.work.ScheduledMessageScheduler
import com.example.ui.theme.AppAccentPalette
import com.example.ui.theme.BubbleStylePreset
import com.example.ui.theme.WallpaperPreset
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.File
import java.util.Date
import java.util.UUID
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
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
    private val appContext: Context? = null,
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = appContext?.let {
        NetworkConnectivityObserver.observeOnlineStatus(it)
    } ?: MutableStateFlow(true)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(ChatFilter.ALL)
    val selectedFilter: StateFlow<ChatFilter> = _selectedFilter.asStateFlow()

    private val _selectedCustomFolderId = MutableStateFlow<String?>(null)
    val selectedCustomFolderId: StateFlow<String?> = _selectedCustomFolderId.asStateFlow()

    private val _sortOrder = MutableStateFlow(ChatSortOrder.RECENT)
    val sortOrder: StateFlow<ChatSortOrder> = _sortOrder.asStateFlow()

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

    val acceptedContacts: StateFlow<List<ContactRecord>> = authRepository.observeContacts(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val incomingContactRequests: StateFlow<List<ContactRequest>> = authRepository.observeIncomingContactRequests(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val outgoingContactRequests: StateFlow<List<ContactRequest>> = authRepository.observeOutgoingContactRequests(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _extraDirectoryCache = MutableStateFlow<Map<String, DirectoryUser>>(emptyMap())

    private val _usernameLookupState = MutableStateFlow<UsernameLookupState>(UsernameLookupState.Idle)
    val usernameLookupState: StateFlow<UsernameLookupState> = _usernameLookupState.asStateFlow()
    private var usernameLookupJob: Job? = null
    private var lastLookupNormalized: String? = null

    private val knownPeerUidsFlow = combine(
        currentUserProfile,
        allChats,
        acceptedContacts,
        incomingContactRequests,
        outgoingContactRequests,
    ) { profile, chats, accepted, incoming, outgoing ->
        buildSet {
            accepted.forEach { if (it.uid.isNotBlank() && it.uid != currentUserId) add(it.uid) }
            (profile?.savedContactIds ?: emptyList()).forEach { if (it.isNotBlank() && it != currentUserId) add(it) }
            (profile?.blockedUserIds ?: emptyList()).forEach { if (it.isNotBlank() && it != currentUserId) add(it) }
            incoming.forEach { if (it.fromUid.isNotBlank() && it.fromUid != currentUserId) add(it.fromUid) }
            outgoing.forEach { if (it.toUid.isNotBlank() && it.toUid != currentUserId) add(it.toUid) }
            chats.forEach { chat ->
                chat.participantIds.forEach { pid ->
                    if (pid.isNotBlank() && pid != currentUserId) add(pid)
                }
            }
        }
    }.distinctUntilChanged()

    private val scopedDirectoryMap: StateFlow<Map<String, DirectoryUser>> =
        chatRepository.observeDirectoryUsersByIds(knownPeerUidsFlow, currentUserId)
            .catch { emit(emptyMap()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val directoryMap: StateFlow<Map<String, DirectoryUser>> = combine(
        scopedDirectoryMap,
        _extraDirectoryCache,
    ) { scoped, extra ->
        extra + scoped
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val savedContacts: StateFlow<List<DirectoryUser>> = combine(
        currentUserProfile,
        acceptedContacts,
        directoryMap,
    ) { profile, accepted, dirMap ->
        val blocked = profile?.blockedUserIds?.toSet() ?: emptySet()
        val acceptedMap = accepted.associateBy { it.uid }
        val combinedIds = (accepted.map { it.uid } + (profile?.savedContactIds ?: emptyList())).distinct()
        combinedIds
            .filter { it != currentUserId && it !in blocked }
            .mapNotNull { uid ->
                dirMap[uid] ?: acceptedMap[uid]?.let { rec ->
                    DirectoryUser(
                        uid = rec.uid,
                        displayName = rec.displayName,
                        username = rec.username,
                        normalizedUsername = rec.normalizedUsername,
                    )
                }
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val directoryUsers: StateFlow<UiState<List<DirectoryUser>>> = savedContacts
        .map<List<DirectoryUser>, UiState<List<DirectoryUser>>> { UiState.Success(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val recentDiscoveredUsers: StateFlow<List<DirectoryUser>> = MutableStateFlow(emptyList())

    val draftsMap: StateFlow<Map<String, String>> = (themePreferencesRepository?.allDraftsFlow
        ?: MutableStateFlow(emptyMap()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val scheduledCountsByChat: StateFlow<Map<String, Int>> = chatRepository.observeScheduledMessages(currentUserId)
        .map { list ->
            list.filter { it.status == "PENDING" }
                .groupingBy { it.chatId }
                .eachCount()
        }
        .catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val filteredChats: StateFlow<UiState<List<Chat>>> = combine(
        rawChatsState,
        _searchQuery,
        _selectedFilter,
        _selectedCustomFolderId,
        currentUserProfile,
    ) { state, query, filter, customFolderId, profile ->
        Triple(state, query, Triple(filter, customFolderId, profile))
    }.combine(
        combine(directoryMap, _sortOrder) { dirMap, sort -> dirMap to sort }
    ) { (state, query, meta), (dirMap, sortOrder) ->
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
                    val cleanQ = q.removePrefix("@")
                    val peer = chat.peerId(currentUserId)?.let { dirMap[it] }
                    val title = chat.displayTitle(currentUserId, dirMap).lowercase()
                    val preview = chat.lastMessageText.lowercase()
                    val handle = chat.channelHandle?.lowercase().orEmpty()
                    val peerUsername = peer?.username?.lowercase().orEmpty()
                    val peerNormUsername = peer?.normalizedUsername?.lowercase().orEmpty()
                    val matchesSearch = q.isEmpty() ||
                        title.contains(q) ||
                        preview.contains(q) ||
                        handle.contains(cleanQ) ||
                        peerUsername.contains(cleanQ) ||
                        peerNormUsername.contains(cleanQ)
                    matchesFilter && matchesSearch
                }
                val comparator: Comparator<Chat> = when (sortOrder) {
                    ChatSortOrder.RECENT -> compareByDescending<Chat> { it.id in pinnedIds }
                        .thenByDescending { it.lastMessageAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                    ChatSortOrder.UNREAD_FIRST -> compareByDescending<Chat> { it.unreadCountFor(currentUserId) > 0 }
                        .thenByDescending { it.unreadCountFor(currentUserId) }
                        .thenByDescending { it.id in pinnedIds }
                        .thenByDescending { it.lastMessageAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                    ChatSortOrder.PINNED_FIRST -> compareByDescending<Chat> { it.id in pinnedIds }
                        .thenByDescending { it.unreadCountFor(currentUserId) > 0 }
                        .thenByDescending { it.lastMessageAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                    ChatSortOrder.NAME_AZ -> compareByDescending<Chat> { it.id in pinnedIds }
                        .thenBy { it.displayTitle(currentUserId, dirMap).lowercase() }
                }
                UiState.Success(filtered.sortedWith(comparator))
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _dismissedCallIds = MutableStateFlow<Set<String>>(emptySet())

    val incomingRingingCall: StateFlow<CallRecord?> = combine(
        callRepository.observeCalls(currentUserId),
        currentUserProfile,
        _dismissedCallIds,
    ) { calls, profile, dismissedIds ->
        val blockedIds = profile?.blockedUserIds?.toSet() ?: emptySet()
        calls.firstOrNull { call ->
            if (call.callerId in blockedIds || call.id in dismissedIds) return@firstOrNull false
            val st = call.resolvedStatus()
            if (call.groupCall) {
                currentUserId in call.participantIds &&
                    currentUserId !in call.activeParticipantIds &&
                    (st == CallStatus.RINGING || st == CallStatus.ACTIVE)
            } else {
                call.calleeId == currentUserId && st == CallStatus.RINGING
            }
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

    fun lookupUserByUsername(rawQuery: String, forceRetry: Boolean = false) {
        val cleanKey = UsernamePolicy.normalizeKey(rawQuery)
        if (cleanKey.isEmpty()) {
            clearUsernameLookup()
            return
        }
        if (!UsernamePolicy.looksLikeUsernameQuery(rawQuery)) {
            clearUsernameLookup()
            return
        }
        val currentState = _usernameLookupState.value
        if (!forceRetry) {
            if (usernameLookupJob?.isActive == true && lastLookupNormalized == cleanKey) return
            if (currentState is UsernameLookupState.Found && currentState.normalizedQuery == cleanKey) return
            if (currentState is UsernameLookupState.NotFound && currentState.normalizedQuery == cleanKey) return
        }

        usernameLookupJob?.cancel()
        lastLookupNormalized = cleanKey
        usernameLookupJob = viewModelScope.launch {
            _usernameLookupState.value = UsernameLookupState.Searching(cleanKey)
            val result = chatRepository.searchUsersByUsernameQuery(rawQuery)
            if (result is UsernameLookupState.Found) {
                _extraDirectoryCache.value = mapOf(result.user.uid to result.user)
            }
            _usernameLookupState.value = result
        }
    }

    fun clearUsernameLookup() {
        usernameLookupJob?.cancel()
        lastLookupNormalized = null
        _extraDirectoryCache.value = emptyMap()
        _usernameLookupState.value = UsernameLookupState.Idle
    }

    fun toggleSavedContact(peerUid: String) {
        viewModelScope.launch {
            val current = currentUserProfile.value?.savedContactIds ?: emptyList()
            authRepository.toggleSavedContact(peerUid, current)
                .onSuccess { added ->
                    _events.emit(if (added) "تمت إضافة المستخدم إلى جهات الاتصال" else "تمت إزالة المستخدم من جهات الاتصال")
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر تحديث جهات الاتصال")
                }
        }
    }

    fun sendContactRequest(peer: DirectoryUser) {
        viewModelScope.launch {
            authRepository.sendContactRequest(peer, currentUserProfile.value)
                .onSuccess { status ->
                    when (status) {
                        ContactRequestStatus.ACCEPTED -> _events.emit("أصبحتما جهتي اتصال بالفعل")
                        ContactRequestStatus.PENDING -> _events.emit("تم إرسال طلب التواصل إلى ${peer.displayName}")
                        else -> Unit
                    }
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر إرسال طلب التواصل")
                }
        }
    }

    fun acceptContactRequest(request: ContactRequest) {
        viewModelScope.launch {
            authRepository.acceptContactRequest(request, currentUserProfile.value)
                .onSuccess {
                    _events.emit("تم قبول طلب التواصل مع ${request.fromName}")
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر قبول طلب التواصل")
                }
        }
    }

    fun rejectContactRequest(requestId: String) {
        viewModelScope.launch {
            authRepository.rejectContactRequest(requestId)
                .onSuccess { _events.emit("تم رفض طلب التواصل") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر رفض الطلب") }
        }
    }

    fun cancelContactRequest(requestId: String) {
        viewModelScope.launch {
            authRepository.cancelContactRequest(requestId)
                .onSuccess { _events.emit("تم إلغاء طلب التواصل") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر إلغاء الطلب") }
        }
    }

    fun removeContact(peerUid: String) {
        viewModelScope.launch {
            authRepository.removeContact(peerUid)
                .onSuccess { _events.emit("تمت إزالة جهة الاتصال") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر إزالة جهة الاتصال") }
        }
    }

    fun unblockUser(peerUid: String) {
        viewModelScope.launch {
            val current = currentUserProfile.value?.blockedUserIds ?: emptyList()
            authRepository.updateChatPreferenceList("blockedUserIds", peerUid, current)
                .onSuccess { added ->
                    _events.emit(if (added) "تم حظر جهة الاتصال" else "تم إلغاء الحظر")
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر تحديث قائمة الحظر")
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

    fun setSortOrder(order: ChatSortOrder) {
        _sortOrder.value = order
    }

    fun assignChatToFolder(folderId: String, chatId: String) {
        val current = customFolders.value
        val updated = current.map { f ->
            if (f.id != folderId) f
            else {
                val nextIds = if (chatId in f.chatIds) f.chatIds - chatId else f.chatIds + chatId
                f.copy(chatIds = nextIds.distinct())
            }
        }
        saveCustomFolders(updated)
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
        val activeIncoming = incomingRingingCall.value
        _dismissedCallIds.update { it + callId }
        if (activeIncoming?.id == callId && activeIncoming.groupCall) {
            return
        }
        viewModelScope.launch {
            callRepository.updateCallStatus(callId, CallStatus.DECLINED, 0L)
        }
    }

    fun acceptIncomingCall(callId: String, onAccepted: (String) -> Unit) {
        _dismissedCallIds.update { it + callId }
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
    private val smartAiRepository: SmartAiRepository = SmartAiRepository(),
    private val appContext: Context? = null,
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = appContext?.let {
        NetworkConnectivityObserver.observeOnlineStatus(it)
    } ?: MutableStateFlow(true)

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isSendingMedia = MutableStateFlow(false)
    val isSendingMedia: StateFlow<Boolean> = _isSendingMedia.asStateFlow()

    private val _isPreparingMedia = MutableStateFlow(false)
    val isPreparingMedia: StateFlow<Boolean> = _isPreparingMedia.asStateFlow()

    private val _stagedAttachments = MutableStateFlow<List<StagedChatMedia>>(emptyList())
    val stagedAttachments: StateFlow<List<StagedChatMedia>> = _stagedAttachments.asStateFlow()

    val uploadProgressMap: StateFlow<Map<String, MediaUploadProgress>> = chatRepository.uploadProgressFlow

    private val _replyingTo = MutableStateFlow<Message?>(null)
    val replyingTo: StateFlow<Message?> = _replyingTo.asStateFlow()

    private val _editingMessage = MutableStateFlow<Message?>(null)
    val editingMessage: StateFlow<Message?> = _editingMessage.asStateFlow()

    private val _selectedMessageIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedMessageIds: StateFlow<Set<String>> = _selectedMessageIds.asStateFlow()

    private val _visibleMessageLimit = MutableStateFlow(50)
    val visibleMessageLimit: StateFlow<Int> = _visibleMessageLimit.asStateFlow()

    private val _olderMessages = MutableStateFlow<List<Message>>(emptyList())
    private val _hasMoreHistory = MutableStateFlow(false)
    val hasMoreHistory: StateFlow<Boolean> = _hasMoreHistory.asStateFlow()
    private val _isLoadingOlder = MutableStateFlow(false)
    val isLoadingOlder: StateFlow<Boolean> = _isLoadingOlder.asStateFlow()
    private var paginationExhausted = false

    private val _initialDraft = MutableStateFlow<String?>(null)
    val initialDraft: StateFlow<String?> = _initialDraft.asStateFlow()

    private var typingClearJob: Job? = null
    private var lastTypingSentAt: Long = 0L
    private var isLocallyTyping: Boolean = false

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

    val chatState: StateFlow<UiState<Chat?>> = if (chatId.isBlank() || currentUserId.isBlank()) {
        MutableStateFlow(UiState.Error("معرّف المحادثة غير صالح"))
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

    @OptIn(ExperimentalCoroutinesApi::class)
    private val liveMessagesFlow = if (chatId.isBlank() || currentUserId.isBlank()) {
        flowOf(emptyList())
    } else {
        chatState
            .map { state ->
                val chat = (state as? UiState.Success)?.data
                if (chat == null) null
                else (chat.resolvedType() == ChatType.DIRECT || chat.pendingSync) &&
                    (currentUserId in chat.participantIds)
            }
            .distinctUntilChanged()
            .flatMapLatest { filterByParticipant ->
                if (filterByParticipant == null) {
                    flowOf(emptyList())
                } else {
                    chatRepository.observeMessages(
                        chatId = chatId,
                        uid = currentUserId,
                        pageSize = PAGE_SIZE.toLong(),
                        filterByParticipant = filterByParticipant,
                    )
                }
            }
    }
    private val restoredMessagesFlow = authRepository.observeRestoredMessagesForChat(currentUserId, chatId)
        .catch { emit(emptyList()) }

    val messagesState: StateFlow<UiState<List<Message>>> = combine(
        chatState,
        liveMessagesFlow,
        _olderMessages,
        restoredMessagesFlow,
    ) { chatUi, live, older, restored ->
        when (chatUi) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(chatUi.message)
            is UiState.Success -> {
                if (!paginationExhausted && live.size >= PAGE_SIZE) {
                    _hasMoreHistory.value = true
                }
                val activeKeys = HashSet<String>()
                older.forEach { msg ->
                    if (msg.id.isNotBlank()) activeKeys.add(msg.id)
                    msg.messageId?.takeIf { it.isNotBlank() }?.let { activeKeys.add(it) }
                }
                live.forEach { msg ->
                    if (msg.id.isNotBlank()) activeKeys.add(msg.id)
                    msg.messageId?.takeIf { it.isNotBlank() }?.let { activeKeys.add(it) }
                }
                val merged = LinkedHashMap<String, Message>()
                restored.forEach { r ->
                    val key = r.effectiveMessageId()
                    if (key.isNotBlank() && !r.deleted && key !in activeKeys && r.id !in activeKeys) {
                        merged[key] = r
                    }
                }
                older.forEach { if (it.id.isNotBlank()) merged[it.id] = it }
                live.forEach { if (it.id.isNotBlank()) merged[it.id] = it }
                val sorted = merged.values.sortedWith(
                    compareBy<Message> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                        .thenBy { it.id }
                )
                UiState.Success(sorted) as UiState<List<Message>>
            }
        }
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل الرسائل")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    companion object {
        private const val PAGE_SIZE = 50
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val groupActivitiesState: StateFlow<UiState<List<GroupActivity>>> = if (chatId.isBlank() || currentUserId.isBlank()) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        chatState
            .map { state ->
                val chat = (state as? UiState.Success)?.data
                chat != null && chat.resolvedType() != ChatType.DIRECT && currentUserId in chat.participantIds
            }
            .distinctUntilChanged()
            .flatMapLatest { shouldObserve ->
                if (!shouldObserve) {
                    flowOf<UiState<List<GroupActivity>>>(UiState.Success(emptyList()))
                } else {
                    chatRepository.observeGroupActivities(chatId, currentUserId)
                        .map<List<GroupActivity>, UiState<List<GroupActivity>>> { UiState.Success(it) }
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل أنشطة المجموعة")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    }

    val allUserChats: StateFlow<List<Chat>> = chatRepository.observeUserChats(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val roomAcceptedContactsFlow = authRepository.observeContacts(currentUserId)
        .catch { emit(emptyList()) }

    private val roomMemberAndContactUidsFlow = combine(
        chatState,
        roomAcceptedContactsFlow,
        currentUserProfile,
    ) { chatUi, accepted, profile ->
        buildSet {
            (chatUi as? UiState.Success)?.data?.participantIds?.forEach {
                if (it.isNotBlank() && it != currentUserId) add(it)
            }
            accepted.forEach { if (it.uid.isNotBlank() && it.uid != currentUserId) add(it.uid) }
            (profile?.savedContactIds ?: emptyList()).forEach { if (it.isNotBlank() && it != currentUserId) add(it) }
        }
    }.distinctUntilChanged()

    private val roomAllKnownUidsFlow = combine(
        roomMemberAndContactUidsFlow,
        allUserChats,
    ) { baseIds, chats ->
        buildSet {
            addAll(baseIds)
            chats.forEach { chat ->
                chat.participantIds.forEach { pid ->
                    if (pid.isNotBlank() && pid != currentUserId) add(pid)
                }
            }
        }
    }.distinctUntilChanged()

    val directoryUsers: StateFlow<List<DirectoryUser>> = if (currentUserId.isBlank()) {
        MutableStateFlow(emptyList())
    } else {
        chatRepository.observeDirectoryUsersByIdsList(roomMemberAndContactUidsFlow, currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val directPeerUser: StateFlow<DirectoryUser?> = chatState
        .map { (it as? UiState.Success)?.data?.peerId(currentUserId).orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { peerUid ->
            if (peerUid.isBlank()) flowOf(null)
            else chatRepository.observeDirectoryUser(peerUid).catch { emit(null) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val directoryMap: StateFlow<Map<String, DirectoryUser>> = combine(
        if (currentUserId.isBlank()) flowOf(emptyMap())
        else chatRepository.observeDirectoryUsersByIds(roomAllKnownUidsFlow, currentUserId).catch { emit(emptyMap()) },
        directPeerUser,
    ) { base, peer ->
        if (peer != null && peer.uid.isNotBlank()) base + (peer.uid to peer) else base
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeTypingNames: StateFlow<List<String>> = combine(
        chatState,
        directoryMap,
    ) { chatUi, dirMap ->
        (chatUi as? UiState.Success)?.data to dirMap
    }.transformLatest { (chat, dirMap) ->
        if (chat == null || chat.resolvedType() == ChatType.CHANNEL) {
            emit(emptyList())
            return@transformLatest
        }
        while (true) {
            val serverNow = chatRepository.estimatedServerNowMillis()
            val active = chat.activeTypingNames(
                currentUserId = currentUserId,
                nowMillis = serverNow,
                directoryMap = dirMap,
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

    private val _inChatFilter = MutableStateFlow(InChatSearchFilter())
    val inChatFilter: StateFlow<InChatSearchFilter> = _inChatFilter.asStateFlow()

    val bookmarkedMessageIds: StateFlow<Set<String>> = authRepository.observeBookmarks(currentUserId)
        .map { list -> list.map { it.messageId }.toSet() }
        .catch { emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val globalWallpaperPreset: StateFlow<WallpaperPreset> = (themePreferencesRepository?.wallpaperPresetFlow
        ?: flowOf(WallpaperPreset.OBSIDIAN_EMERALD))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WallpaperPreset.OBSIDIAN_EMERALD)

    val globalAccentPalette: StateFlow<AppAccentPalette> = (themePreferencesRepository?.accentPaletteFlow
        ?: flowOf(AppAccentPalette.SOFT_DARK_GLASS))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppAccentPalette.SOFT_DARK_GLASS)

    val bubbleStyle: StateFlow<BubbleStylePreset> = (themePreferencesRepository?.bubbleStyleFlow
        ?: flowOf(BubbleStylePreset.GLASS_PILL))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BubbleStylePreset.GLASS_PILL)

    val fontScale: StateFlow<Float> = (themePreferencesRepository?.fontScaleFlow ?: flowOf(1f))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 1f)

    val perChatWallpaper: StateFlow<WallpaperPreset?> = (themePreferencesRepository?.chatWallpaperFlow(chatId)
        ?: flowOf(null))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val perChatAccent: StateFlow<AppAccentPalette?> = (themePreferencesRepository?.chatAccentFlow(chatId)
        ?: flowOf(null))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val perChatNotifMode: StateFlow<ChatNotifMode> = (themePreferencesRepository?.chatNotifModeFlow(chatId)
        ?: flowOf(ChatNotifMode.ALL))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ChatNotifMode.ALL)

    val perChatMuteUntil: StateFlow<Long> = (themePreferencesRepository?.chatMuteUntilFlow(chatId)
        ?: flowOf(0L))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0L)

    val chatScheduledMessages: StateFlow<List<ScheduledMessage>> = chatRepository.observeScheduledMessages(currentUserId)
        .map { list -> list.filter { it.chatId == chatId && it.status == "PENDING" } }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatOutboxMessages: StateFlow<List<OutboxMessage>> = chatRepository.observeChatOutboxMessages(chatId, currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatReminders: StateFlow<List<MessageReminder>> = (themePreferencesRepository?.remindersFlow
        ?: flowOf(emptyList()))
        .map { list -> list.filter { it.chatId == chatId } }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val aiFeaturesOptIn: StateFlow<Boolean> = (themePreferencesRepository?.aiFeaturesOptInFlow
        ?: flowOf(false))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val inAppSoundsEnabled: StateFlow<Boolean> = (themePreferencesRepository?.inAppSoundsEnabledFlow
        ?: flowOf(true))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val notificationTone: StateFlow<NotificationTonePreset> = (themePreferencesRepository?.notificationToneFlow
        ?: flowOf(NotificationTonePreset.SYSTEM_DEFAULT))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NotificationTonePreset.SYSTEM_DEFAULT)

    private val _messageTranslations = MutableStateFlow<Map<String, MessageTranslationUiState>>(emptyMap())
    val messageTranslations: StateFlow<Map<String, MessageTranslationUiState>> = _messageTranslations.asStateFlow()

    private val _voiceTranscripts = MutableStateFlow<Map<String, VoiceTranscriptUiState>>(emptyMap())
    val voiceTranscripts: StateFlow<Map<String, VoiceTranscriptUiState>> = _voiceTranscripts.asStateFlow()

    private val _smartToolsState = MutableStateFlow<UiState<SmartThreadToolsResult>?>(null)
    val smartToolsState: StateFlow<UiState<SmartThreadToolsResult>?> = _smartToolsState.asStateFlow()

    fun translateMessageForBubble(
        messageId: String,
        originalText: String,
        targetLanguageAr: String,
    ) {
        if (!aiFeaturesOptIn.value) {
            viewModelScope.launch {
                _events.emit("يرجى تفعيل الأدوات الذكية من الإعدادات أولاً")
            }
            return
        }
        viewModelScope.launch {
            _messageTranslations.update { current ->
                current + (messageId to MessageTranslationUiState(
                    targetLang = targetLanguageAr,
                    translatedText = current[messageId]?.translatedText.orEmpty(),
                    isLoading = true,
                    error = null,
                ))
            }
            runCatching {
                smartAiRepository.translateMessage(originalText, targetLanguageAr)
            }.onSuccess { translated ->
                _messageTranslations.update { current ->
                    current + (messageId to MessageTranslationUiState(
                        targetLang = targetLanguageAr,
                        translatedText = translated,
                        isLoading = false,
                        error = null,
                    ))
                }
            }.onFailure { err ->
                val errMsg = err.localizedMessage ?: "تعذر إتمام الترجمة الذكية."
                _messageTranslations.update { current ->
                    current + (messageId to MessageTranslationUiState(
                        targetLang = targetLanguageAr,
                        translatedText = current[messageId]?.translatedText.orEmpty(),
                        isLoading = false,
                        error = errMsg,
                    ))
                }
            }
        }
    }

    fun dismissMessageTranslation(messageId: String) {
        _messageTranslations.update { it - messageId }
    }

    fun transcribeVoiceMessage(messageId: String, base64Audio: String) {
        if (!aiFeaturesOptIn.value) {
            viewModelScope.launch {
                _events.emit("يرجى تفعيل الأدوات الذكية من الإعدادات أولاً لتفريغ الصوت")
            }
            return
        }
        viewModelScope.launch {
            _voiceTranscripts.update { current ->
                current + (messageId to VoiceTranscriptUiState(isLoading = true))
            }
            runCatching {
                smartAiRepository.transcribeAudioNote(base64Audio)
            }.onSuccess { text ->
                _voiceTranscripts.update { current ->
                    current + (messageId to VoiceTranscriptUiState(transcript = text, isLoading = false))
                }
            }.onFailure { err ->
                _voiceTranscripts.update { current ->
                    current + (messageId to VoiceTranscriptUiState(
                        isLoading = false,
                        error = err.localizedMessage ?: "تعذر تفريغ الرسالة الصوتية.",
                    ))
                }
            }
        }
    }

    fun transcribeVoiceNote(message: Message, voiceManager: VoiceNoteManager) {
        if (!aiFeaturesOptIn.value) {
            viewModelScope.launch {
                _events.emit("يرجى تفعيل الأدوات الذكية من الإعدادات أولاً لتفريغ الصوت")
            }
            return
        }
        viewModelScope.launch {
            _voiceTranscripts.update { current ->
                current + (message.id to VoiceTranscriptUiState(isLoading = true))
            }
            runCatching {
                val bytes = voiceManager.resolveAudioBytes(
                    messageId = message.id,
                    mediaUrl = message.mediaUrl,
                    storagePath = message.storagePath,
                    base64 = message.mediaBase64,
                ) ?: throw IllegalStateException("تعذر تنزيل المقطع الصوتي لتفريغه")
                smartAiRepository.transcribeAudioBytes(bytes, message.mimeType ?: "audio/mp4")
            }.onSuccess { text ->
                _voiceTranscripts.update { current ->
                    current + (message.id to VoiceTranscriptUiState(transcript = text, isLoading = false))
                }
            }.onFailure { err ->
                _voiceTranscripts.update { current ->
                    current + (message.id to VoiceTranscriptUiState(
                        isLoading = false,
                        error = err.localizedMessage ?: "تعذر تفريغ الرسالة الصوتية.",
                    ))
                }
            }
        }
    }

    fun runSmartThreadTools(messages: List<Message>) {
        if (!aiFeaturesOptIn.value) {
            viewModelScope.launch {
                _events.emit("يرجى تفعيل الأدوات الذكية من الإعدادات أولاً")
            }
            return
        }
        viewModelScope.launch {
            _smartToolsState.value = UiState.Loading
            runCatching {
                smartAiRepository.analyzeThread(messages, currentUserId)
            }.onSuccess { result ->
                _smartToolsState.value = UiState.Success(result)
            }.onFailure { err ->
                _smartToolsState.value = UiState.Error(err.localizedMessage ?: "تعذر تحليل المحادثة.")
            }
        }
    }

    fun summarizeSingleMessage(text: String) {
        if (!aiFeaturesOptIn.value) {
            viewModelScope.launch {
                _events.emit("يرجى تفعيل الأدوات الذكية من الإعدادات أولاً")
            }
            return
        }
        viewModelScope.launch {
            _smartToolsState.value = UiState.Loading
            runCatching {
                smartAiRepository.summarizeSingleMessage(text)
            }.onSuccess { result ->
                _smartToolsState.value = UiState.Success(result)
            }.onFailure { err ->
                _smartToolsState.value = UiState.Error(err.localizedMessage ?: "تعذر تلخيص الرسالة.")
            }
        }
    }

    fun clearSmartToolsState() {
        _smartToolsState.value = null
    }

    fun playIncomingSoundCue() {
        WesalSoundPlayer.playReceiveCue(
            enabled = inAppSoundsEnabled.value,
            tone = notificationTone.value,
            context = appContext,
        )
    }

    fun loadOlderMessages() {
        if (_isLoadingOlder.value || !_hasMoreHistory.value) return
        val current = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val oldestCursor = current.firstNotNullOfOrNull { it.createdAt } ?: return
        viewModelScope.launch {
            _isLoadingOlder.value = true
            val activeChat = (chatState.value as? UiState.Success)?.data
            val filterByParticipant = activeChat != null &&
                (activeChat.resolvedType() == ChatType.DIRECT || activeChat.pendingSync) &&
                (currentUserId in activeChat.participantIds)
            chatRepository.fetchOlderMessages(chatId, oldestCursor, PAGE_SIZE, filterByParticipant)
                .onSuccess { page ->
                    if (page.messages.isNotEmpty()) {
                        _olderMessages.update { prev ->
                            val merged = LinkedHashMap<String, Message>()
                            (page.messages + prev).forEach { m ->
                                if (m.id.isNotBlank()) merged[m.id] = m
                            }
                            merged.values.toList()
                        }
                        _visibleMessageLimit.value += page.messages.size
                    }
                    if (!page.hasMore) {
                        paginationExhausted = true
                    }
                    _hasMoreHistory.value = page.hasMore
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر تحميل الرسائل الأقدم")
                }
            _isLoadingOlder.value = false
        }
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

    private suspend fun resolveActiveChat(): Chat? {
        val cached = (chatState.value as? UiState.Success)?.data
        if (cached != null) return cached
        if (chatState.value is UiState.Loading) {
            val settled = withTimeoutOrNull(5000L) {
                chatState.first { it !is UiState.Loading }
            }
            val settledChat = (settled as? UiState.Success)?.data
            if (settledChat != null) return settledChat
        }
        return chatRepository.getChatById(chatId)
    }

    fun commitEdit(newText: String, onResult: (Boolean) -> Unit = {}) {
        val target = _editingMessage.value
        if (target == null) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            chatRepository.editTextMessage(
                chatId = chatId,
                messageId = target.id,
                newText = newText,
                previousText = target.text,
                existingHistory = target.editHistory,
                isOnline = isOnline.value,
            )
                .onSuccess {
                    _editingMessage.value = null
                    onResult(true)
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر تعديل الرسالة")
                    onResult(false)
                }
        }
    }

    fun toggleImportant(message: Message) {
        if (message.deleted) return
        viewModelScope.launch {
            chatRepository.toggleMessageImportant(chatId, message, isOnline = isOnline.value)
                .onSuccess { added ->
                    _events.emit(if (added) "تم تمييز الرسالة كرسالة مهمة" else "تمت إزالة التمييز كرسالة مهمة")
                }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر تحديث حالة الرسالة") }
        }
    }

    fun setDisappearTimer(seconds: Long) {
        viewModelScope.launch {
            chatRepository.updateChatCustomization(chatId, disappearAfterSeconds = seconds)
                .onSuccess {
                    val msg = when {
                        seconds <= 0L -> "تم إيقاف الاختفاء التلقائي للرسائل"
                        seconds < 3600L -> "ستختفي الرسائل الجديدة بعد ${seconds / 60} دقيقة"
                        seconds < 86_400L -> "ستختفي الرسائل الجديدة بعد ${seconds / 3600} ساعة"
                        else -> "ستختفي الرسائل الجديدة بعد ${seconds / 86_400} يوم"
                    }
                    _events.emit(msg)
                }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر تحديث مؤقت الاختفاء") }
        }
    }

    fun setChatCustomization(
        wallpaper: WallpaperPreset?,
        accent: AppAccentPalette?,
        syncToChat: Boolean = false,
    ) {
        viewModelScope.launch {
            themePreferencesRepository?.setChatWallpaper(chatId, wallpaper)
            themePreferencesRepository?.setChatAccent(chatId, accent)
            if (syncToChat) {
                val encoded = listOfNotNull(wallpaper?.name, accent?.name).joinToString("|")
                chatRepository.updateChatCustomization(chatId, themePreset = encoded)
            }
            _events.emit("تم تحديث مظهر هذه الدردشة")
        }
    }

    fun setChatNotifMode(mode: ChatNotifMode, muteHours: Int = 0) {
        viewModelScope.launch {
            val muteUntil = if (mode == ChatNotifMode.MUTED && muteHours > 0) {
                System.currentTimeMillis() + muteHours * 3_600_000L
            } else {
                0L
            }
            themePreferencesRepository?.setChatNotifMode(chatId, mode, muteUntil)
            val currentMuted = currentUserProfile.value?.mutedChatIds ?: emptyList()
            val shouldBeMuted = mode == ChatNotifMode.MUTED
            if (shouldBeMuted != (chatId in currentMuted)) {
                authRepository.updateChatPreferenceList("mutedChatIds", chatId, currentMuted)
            }
            _events.emit("تم تحديث إعدادات إشعارات الدردشة: ${mode.labelAr}")
        }
    }

    fun scheduleTextMessage(text: String, triggerAtMillis: Long, onResult: (Boolean) -> Unit = {}) {
        val reply = _replyingTo.value
        viewModelScope.launch {
            val chat = resolveActiveChat()
            if (chat == null) {
                _events.emit("تعذر تحميل بيانات المحادثة لجدولة الرسالة. حاول مجدداً.")
                onResult(false)
                return@launch
            }
            val title = chat.displayTitle(currentUserId, directoryMap.value)
            chatRepository.scheduleMessage(
                chat = chat,
                chatTitle = title,
                text = text,
                scheduledForMillis = triggerAtMillis,
                replyToId = reply?.id?.takeIf { it.isNotBlank() },
                replyPreview = reply?.let { buildReplyPreview(it) },
            ).onSuccess { scheduledId ->
                appContext?.let { ctx ->
                    ScheduledMessageScheduler.schedule(ctx, scheduledId, triggerAtMillis)
                }
                _replyingTo.value = null
                themePreferencesRepository?.clearChatDraft(chatId)
                _events.emit("تمت جدولة الرسالة بنجاح")
                onResult(true)
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر جدولة الرسالة")
                onResult(false)
            }
        }
    }

    fun cancelScheduledMessage(scheduledId: String) {
        viewModelScope.launch {
            chatRepository.deleteScheduledMessage(scheduledId)
                .onSuccess {
                    appContext?.let { ctx -> ScheduledMessageScheduler.cancel(ctx, scheduledId) }
                    _events.emit("تم إلغاء الرسالة المجدولة")
                }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر إلغاء الرسالة") }
        }
    }

    fun sendScheduledNow(item: ScheduledMessage) {
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        viewModelScope.launch {
            val chat = resolveActiveChat()
            if (chat == null) {
                _events.emit("تعذر تحميل المحادثة لإرسال الرسالة المجدولة")
                return@launch
            }
            chatRepository.sendMessage(
                chat = chat,
                senderName = senderName,
                type = MessageType.TEXT,
                text = item.text,
                replyToId = item.replyToId,
                replyPreview = item.replyPreview,
                isOnline = isOnline.value,
            ).onSuccess {
                chatRepository.updateScheduledStatus(item.id, "SENT")
                appContext?.let { ctx -> ScheduledMessageScheduler.cancel(ctx, item.id) }
                _events.emit("تم إرسال الرسالة المجدولة الآن")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر إرسال الرسالة")
            }
        }
    }

    fun updateInChatFilter(transform: (InChatSearchFilter) -> InChatSearchFilter) {
        _inChatFilter.update(transform)
    }

    fun resetInChatFilter() {
        _inChatFilter.value = InChatSearchFilter()
    }

    fun addMessageReminder(message: Message, remindAtMillis: Long) {
        val chatTitle = (chatState.value as? UiState.Success)?.data
            ?.displayTitle(currentUserId, directoryMap.value) ?: "محادثة وصال"
        val preview = message.text.ifBlank { message.fileName ?: message.pollQuestion ?: "مرفق رسالة" }.take(120)
        viewModelScope.launch {
            themePreferencesRepository?.addReminder(
                MessageReminder(
                    id = "rem_${UUID.randomUUID().toString().take(8)}",
                    chatId = chatId,
                    chatTitle = chatTitle,
                    messageId = message.id,
                    previewText = preview,
                    remindAtMillis = remindAtMillis,
                )
            )
            _events.emit("تم ضبط تذكير لهذه الرسالة")
        }
    }

    fun dismissReminder(reminderId: String) {
        viewModelScope.launch {
            themePreferencesRepository?.removeReminder(reminderId)
        }
    }

    fun threadRepliesFor(allMessages: List<Message>, rootMessageId: String): List<Message> =
        allMessages.filter { it.replyToId == rootMessageId && !it.deleted }

    fun toggleReaction(message: Message, emoji: String) {
        if (message.deleted) return
        WesalSoundPlayer.playReactionCue(
            enabled = inAppSoundsEnabled.value,
            tone = notificationTone.value,
        )
        viewModelScope.launch {
            chatRepository.toggleReaction(
                chatId = chatId,
                messageId = message.id,
                currentReactions = message.reactions,
                emoji = emoji,
                isOnline = isOnline.value,
            )
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر إضافة التفاعل") }
        }
    }

    fun votePoll(message: Message, optionIndex: Int) {
        viewModelScope.launch {
            chatRepository.votePoll(chatId, message, optionIndex, isOnline = isOnline.value)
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
            chatRepository.pinMessage(chatId, message.id, preview, isOnline = isOnline.value)
                .onSuccess { _events.emit("تم تثبيت الرسالة") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر تثبيت الرسالة") }
        }
    }

    fun unpinMessage() {
        viewModelScope.launch {
            chatRepository.unpinMessage(chatId, isOnline = isOnline.value)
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
                chatRepository.softDeleteMessage(chatId, msg.id, isOnline = isOnline.value)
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
            var forwardedCount = 0
            val targetTitle = targetChat.displayTitle(currentUserId, directoryMap.value)
            messagesToForward.filter { !it.deleted }.forEach { msg ->
                val res = chatRepository.sendMessage(
                    chat = targetChat,
                    senderName = senderName,
                    type = msg.resolvedType(),
                    text = msg.text,
                    mediaBase64 = msg.mediaBase64,
                    mediaUrl = msg.mediaUrl,
                    storagePath = msg.storagePath,
                    uploadStatus = msg.uploadStatus,
                    deliveryStatus = "SENT",
                    thumbnailBase64 = msg.thumbnailBase64,
                    thumbnailUrl = msg.thumbnailUrl,
                    thumbnailStoragePath = msg.thumbnailStoragePath,
                    width = msg.width,
                    height = msg.height,
                    fileName = msg.fileName,
                    mimeType = msg.mimeType,
                    fileSizeBytes = msg.fileSizeBytes?.takeIf { it > 0L }
                        ?: if (!msg.mediaUrl.isNullOrBlank()) 1L else null,
                    durationMs = msg.durationMs,
                    waveform = msg.waveform,
                    forwardedFrom = msg.senderName.ifBlank { "مستخدم" },
                    pollQuestion = msg.pollQuestion,
                    pollOptions = msg.pollOptions,
                    pollAnonymous = msg.pollAnonymous,
                    pollMultiChoice = msg.pollMultiChoice,
                    locationLat = msg.locationLat,
                    locationLng = msg.locationLng,
                    locationLabel = msg.locationLabel,
                    isOnline = isOnline.value,
                )
                if (res.isSuccess) {
                    forwardedCount++
                }
            }
            _selectedMessageIds.value = emptySet()
            if (forwardedCount > 0) {
                _events.emit("تمت إعادة التوجيه إلى $targetTitle")
            }
        }
    }

    fun onComposerTextChanged(text: String) {
        if (!isOnline.value) return
        val now = System.currentTimeMillis()
        if (text.isNotBlank()) {
            if (!isLocallyTyping || now - lastTypingSentAt > 2500L) {
                lastTypingSentAt = now
                isLocallyTyping = true
                viewModelScope.launch { chatRepository.setTypingStatus(chatId, true) }
            }
            typingClearJob?.cancel()
            typingClearJob = viewModelScope.launch {
                delay(4000L)
                if (isLocallyTyping) {
                    isLocallyTyping = false
                    lastTypingSentAt = 0L
                    if (isOnline.value) {
                        chatRepository.setTypingStatus(chatId, false)
                    }
                }
            }
        } else {
            clearTypingNow()
        }
    }

    fun clearTypingNow() {
        typingClearJob?.cancel()
        typingClearJob = null
        lastTypingSentAt = 0L
        if (isLocallyTyping) {
            isLocallyTyping = false
            if (isOnline.value) {
                viewModelScope.launch { chatRepository.setTypingStatus(chatId, false) }
            }
        }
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
        viewModelScope.launch {
            val chat = resolveActiveChat()
            if (chat == null) {
                _events.emit("تعذر تحميل بيانات المجموعة")
                return@launch
            }
            chatRepository.removeGroupMember(chat, memberId)
                .onSuccess { _events.emit("تمت إزالة العضو") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر إزالة العضو") }
        }
    }

    fun markMessagesDelivered(chat: Chat, messages: List<Message>) {
        val undelivered = messages.filter {
            it.id.isNotBlank() && !it.deleted && it.senderId != currentUserId && currentUserId !in it.deliveredTo
        }
        if (undelivered.isEmpty()) return
        viewModelScope.launch {
            chatRepository.markMessagesDelivered(chat.id, undelivered)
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

    private suspend fun enqueueAndDispatchOutbox(
        type: MessageType,
        text: String,
        mediaBase64: String? = null,
        mediaUrl: String? = null,
        storagePath: String? = null,
        localFilePath: String? = null,
        thumbnailBase64: String? = null,
        thumbnailUrl: String? = null,
        thumbnailStoragePath: String? = null,
        localThumbnailPath: String? = null,
        width: Long? = null,
        height: Long? = null,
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
        ephemeral: Boolean = false,
        locationLat: Double? = null,
        locationLng: Double? = null,
        locationLabel: String? = null,
        clearReplyAndDraftOnQueue: Boolean = false,
        onQueued: (Boolean) -> Unit = {},
    ) {
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        val chat = resolveActiveChat()
        if (chat != null && !chat.canPost(currentUserId)) {
            _events.emit("النشر متاح للمشرفين فقط")
            onQueued(false)
            return
        }
        val expiresAtMillis = if ((chat?.disappearAfterSeconds ?: 0L) > 0L) {
            System.currentTimeMillis() + ((chat?.disappearAfterSeconds ?: 0L) * 1000L).coerceAtLeast(60_000L)
        } else {
            null
        }
        val requiresStorageUpload = !localFilePath.isNullOrBlank()

        // Pure Firestore messages (TEXT, POLL, LOCATION, inline attachments without local Storage upload)
        // write straight into Firestore's persistent write queue so they appear immediately with pendingSync = true
        // when offline, and sync automatically on reconnection without duplicate OutboxQueueStrip items.
        if (!requiresStorageUpload && chat != null) {
            val directResult = chatRepository.sendMessage(
                chat = chat,
                senderName = senderName,
                type = type,
                text = text,
                mediaBase64 = mediaBase64,
                mediaUrl = mediaUrl,
                storagePath = storagePath,
                deliveryStatus = "SENT",
                thumbnailBase64 = thumbnailBase64,
                thumbnailUrl = thumbnailUrl,
                thumbnailStoragePath = thumbnailStoragePath,
                width = width,
                height = height,
                fileName = fileName,
                mimeType = mimeType,
                fileSizeBytes = fileSizeBytes,
                durationMs = durationMs,
                waveform = waveform,
                replyToId = replyToId,
                replyPreview = replyPreview,
                forwardedFrom = forwardedFrom,
                pollQuestion = pollQuestion,
                pollOptions = pollOptions,
                pollAnonymous = pollAnonymous,
                pollMultiChoice = pollMultiChoice,
                ephemeral = ephemeral,
                locationLat = locationLat,
                locationLng = locationLng,
                locationLabel = locationLabel,
                expiresAt = expiresAtMillis?.takeIf { it > 0L }?.let { Timestamp(Date(it)) },
                isOnline = isOnline.value,
            )
            directResult.onSuccess {
                WesalSoundPlayer.playSendCue(
                    enabled = inAppSoundsEnabled.value,
                    tone = notificationTone.value,
                )
                if (clearReplyAndDraftOnQueue) {
                    _replyingTo.value = null
                    themePreferencesRepository?.clearChatDraft(chatId)
                }
                onQueued(true)
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر إرسال الرسالة")
                onQueued(false)
            }
            return
        }

        val chatTitle = chat?.displayTitle(currentUserId, directoryMap.value) ?: "محادثة وصال"
        val queuedResult = chatRepository.enqueueOutboxMessage(
            chatId = chatId,
            chatTitle = chatTitle,
            type = type,
            text = text,
            mediaBase64 = mediaBase64,
            mediaUrl = mediaUrl,
            storagePath = storagePath,
            localFilePath = localFilePath,
            thumbnailBase64 = thumbnailBase64,
            thumbnailUrl = thumbnailUrl,
            thumbnailStoragePath = thumbnailStoragePath,
            localThumbnailPath = localThumbnailPath,
            width = width,
            height = height,
            fileName = fileName,
            mimeType = mimeType,
            fileSizeBytes = fileSizeBytes,
            durationMs = durationMs,
            waveform = waveform,
            replyToId = replyToId,
            replyPreview = replyPreview,
            forwardedFrom = forwardedFrom,
            pollQuestion = pollQuestion,
            pollOptions = pollOptions,
            pollAnonymous = pollAnonymous,
            pollMultiChoice = pollMultiChoice,
            ephemeral = ephemeral,
            locationLat = locationLat,
            locationLng = locationLng,
            locationLabel = locationLabel,
            expiresAtMillis = expiresAtMillis,
        )

        val outbox = queuedResult.getOrElse { err ->
            _events.emit(err.localizedMessage ?: "تعذر حفظ الرسالة للإرسال")
            onQueued(false)
            return
        }

        // Schedule durable WorkManager delivery before attempting fast dispatch so process death never drops the message.
        appContext?.let { ctx -> MessageOutboxScheduler.enqueueFlush(ctx, outbox.id) }
        WesalSoundPlayer.playSendCue(
            enabled = inAppSoundsEnabled.value,
            tone = notificationTone.value,
        )

        if (clearReplyAndDraftOnQueue) {
            _replyingTo.value = null
            themePreferencesRepository?.clearChatDraft(chatId)
        }
        onQueued(true)

        if (!isOnline.value) {
            _events.emit("تم حفظ المرفق في قائمة الانتظار وسيُرفع تلقائياً فور عودة الاتصال")
            return
        }

        val dispatchTimeoutMs = if (!localFilePath.isNullOrBlank() &&
            (type == MessageType.IMAGE || type == MessageType.VIDEO || type == MessageType.AUDIO || type == MessageType.FILE)
        ) {
            180_000L
        } else {
            7_000L
        }
        val attempt = withTimeoutOrNull(dispatchTimeoutMs) {
            chatRepository.dispatchSingleOutboxItem(outbox, chat, senderName)
        }
        when {
            attempt == null -> {
                _events.emit("تم حفظ الرسالة في قائمة الانتظار وستُرسل تلقائياً عند توفر الشبكة")
            }
            attempt.isFailure -> {
                val err = attempt.exceptionOrNull()
                if (err != null && err !is CancellationException && !OutboxRetryClassifier.isRetryableFailure(err)) {
                    _events.emit(OutboxRetryClassifier.formatArabicFailureReason(err))
                }
            }
        }
    }

    fun retryOutboxMessage(item: OutboxMessage) {
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        viewModelScope.launch {
            if (!isOnline.value) {
                _events.emit("لا يوجد اتصال بالإنترنت حالياً، ستُرسل تلقائياً فور عودة الشبكة")
                return@launch
            }
            chatRepository.retryOutboxMessageNow(item.id)
            appContext?.let { ctx -> MessageOutboxScheduler.enqueueFlush(ctx, item.id) }
            val chat = resolveActiveChat()
            val itemType = item.resolvedType()
            val timeoutMs = if (!item.localFilePath.isNullOrBlank() &&
                (itemType == MessageType.IMAGE || itemType == MessageType.VIDEO || itemType == MessageType.AUDIO || itemType == MessageType.FILE)
            ) 180_000L else 7_000L
            val attempt = withTimeoutOrNull(timeoutMs) {
                chatRepository.dispatchSingleOutboxItem(item.copy(retryCount = 0L), chat, senderName)
            }
            if (attempt == null) {
                _events.emit("بانتظار الشبكة لإعادة إرسال الرسالة تلقائياً")
            } else if (attempt.isFailure) {
                attempt.exceptionOrNull()?.let { err ->
                    if (err !is CancellationException) {
                        _events.emit(OutboxRetryClassifier.formatArabicFailureReason(err))
                    }
                }
            }
        }
    }

    fun cancelOutboxMessage(outboxId: String) {
        val existing = chatOutboxMessages.value.firstOrNull { it.id == outboxId }
        viewModelScope.launch {
            val res = if (existing != null) {
                chatRepository.cancelActiveUpload(existing)
            } else {
                chatRepository.deleteOutboxMessage(outboxId)
            }
            res.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر إلغاء الإرسال")
            }
        }
    }

    fun stagePickedMediaUris(
        uris: List<Uri>,
        forcedKind: MediaAttachmentKind? = null,
    ) {
        val ctx = appContext ?: return
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isPreparingMedia.value = true
            try {
                val accepted = mutableListOf<StagedChatMedia>()
                val errors = mutableListOf<String>()
                for (uri in uris.take(10)) {
                    ChatMediaManager.inspectAndStageMediaUri(ctx, uri, forcedKind)
                        .onSuccess { staged -> accepted.add(staged) }
                        .onFailure { err ->
                            errors.add(err.localizedMessage ?: "تعذر قراءة أحد الملفات المختارة")
                        }
                }
                if (accepted.isNotEmpty()) {
                    _stagedAttachments.update { existing ->
                        (existing + accepted).take(10)
                    }
                }
                if (errors.isNotEmpty()) {
                    _events.emit(errors.first())
                }
            } finally {
                _isPreparingMedia.value = false
            }
        }
    }

    fun removeStagedAttachment(localId: String) {
        val target = _stagedAttachments.value.firstOrNull { it.localId == localId }
        _stagedAttachments.update { list -> list.filterNot { it.localId == localId } }
        if (target != null) {
            ChatMediaManager.cleanupStagedFiles(target.stagedFilePath, target.thumbnailFilePath)
        }
    }

    fun clearStagedAttachments(deleteFiles: Boolean = true) {
        val previous = _stagedAttachments.value
        _stagedAttachments.value = emptyList()
        if (deleteFiles) {
            previous.forEach { ChatMediaManager.cleanupStagedFiles(it.stagedFilePath, it.thumbnailFilePath) }
        }
    }

    fun sendStagedMediaAttachments(
        caption: String,
        ephemeral: Boolean = false,
        onQueuedAll: () -> Unit = {},
    ) {
        val items = _stagedAttachments.value
        if (items.isEmpty()) return
        _stagedAttachments.value = emptyList()
        val reply = _replyingTo.value
        val cleanCaption = caption.trim()
        clearTypingNow()

        viewModelScope.launch {
            _isSendingMedia.value = true
            try {
                items.forEachIndexed { index, item ->
                    val itemCaption = if (index == 0) cleanCaption else ""
                    val msgType = if (item.kind == MediaAttachmentKind.VIDEO) {
                        MessageType.VIDEO
                    } else {
                        MessageType.IMAGE
                    }
                    var queuedOk = false
                    enqueueAndDispatchOutbox(
                        type = msgType,
                        text = itemCaption,
                        localFilePath = item.stagedFilePath,
                        localThumbnailPath = item.thumbnailFilePath,
                        width = item.width.toLong().takeIf { it > 0L },
                        height = item.height.toLong().takeIf { it > 0L },
                        fileName = item.fileName,
                        mimeType = item.mimeType,
                        fileSizeBytes = item.fileSizeBytes,
                        durationMs = item.durationMs.takeIf { it > 0L },
                        replyToId = if (index == 0) reply?.id?.takeIf { it.isNotBlank() } else null,
                        replyPreview = if (index == 0) reply?.let { buildReplyPreview(it) } else null,
                        ephemeral = ephemeral,
                        clearReplyAndDraftOnQueue = (index == 0),
                        onQueued = { queued -> queuedOk = queued },
                    )
                    if (!queuedOk) {
                        ChatMediaManager.cleanupStagedFiles(item.stagedFilePath, item.thumbnailFilePath)
                    }
                }
                onQueuedAll()
            } finally {
                _isSendingMedia.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        typingClearJob?.cancel()
        typingClearJob = null
        lastTypingSentAt = 0L
        if (isLocallyTyping) {
            isLocallyTyping = false
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { chatRepository.setTypingStatus(chatId, false) }
            }
        }
        _stagedAttachments.value.forEach {
            ChatMediaManager.cleanupStagedFiles(it.stagedFilePath, it.thumbnailFilePath)
        }
        _stagedAttachments.value = emptyList()
    }

    fun sendText(text: String, onResult: (Boolean) -> Unit = {}) {
        val reply = _replyingTo.value
        clearTypingNow()
        viewModelScope.launch {
            enqueueAndDispatchOutbox(
                type = MessageType.TEXT,
                text = text,
                replyToId = reply?.id?.takeIf { it.isNotBlank() },
                replyPreview = reply?.let { buildReplyPreview(it) },
                clearReplyAndDraftOnQueue = true,
                onQueued = onResult,
            )
        }
    }

    fun sendThreadReply(replyTo: Message, text: String, onResult: (Boolean) -> Unit = {}) {
        clearTypingNow()
        viewModelScope.launch {
            enqueueAndDispatchOutbox(
                type = MessageType.TEXT,
                text = text,
                replyToId = replyTo.id.takeIf { it.isNotBlank() },
                replyPreview = buildReplyPreview(replyTo),
                clearReplyAndDraftOnQueue = false,
                onQueued = onResult,
            )
        }
    }

    fun sendImage(base64: String, caption: String = "", ephemeral: Boolean = false) {
        val reply = _replyingTo.value
        viewModelScope.launch {
            _isSendingMedia.value = true
            enqueueAndDispatchOutbox(
                type = MessageType.IMAGE,
                text = caption,
                mediaBase64 = base64,
                replyToId = reply?.id?.takeIf { it.isNotBlank() },
                replyPreview = reply?.let { buildReplyPreview(it) },
                ephemeral = ephemeral,
                clearReplyAndDraftOnQueue = true,
            )
            _isSendingMedia.value = false
        }
    }

    fun sendVideo(
        videoBase64: String,
        thumbnailBase64: String,
        durationMs: Long,
        caption: String = "",
        ephemeral: Boolean = false,
    ) {
        val reply = _replyingTo.value
        viewModelScope.launch {
            _isSendingMedia.value = true
            enqueueAndDispatchOutbox(
                type = MessageType.VIDEO,
                text = caption,
                mediaBase64 = videoBase64,
                thumbnailBase64 = thumbnailBase64,
                mimeType = "video/mp4",
                durationMs = durationMs,
                replyToId = reply?.id?.takeIf { it.isNotBlank() },
                replyPreview = reply?.let { buildReplyPreview(it) },
                ephemeral = ephemeral,
                clearReplyAndDraftOnQueue = true,
            )
            _isSendingMedia.value = false
        }
    }

    fun sendPoll(question: String, options: List<String>, anonymous: Boolean, multiChoice: Boolean) {
        clearTypingNow()
        viewModelScope.launch {
            enqueueAndDispatchOutbox(
                type = MessageType.POLL,
                text = question,
                pollQuestion = question,
                pollOptions = options,
                pollAnonymous = anonymous,
                pollMultiChoice = multiChoice,
            )
        }
    }

    fun sendVoice(base64: String, durationMs: Long, waveform: List<Long>, ephemeral: Boolean = false) {
        viewModelScope.launch {
            val ctx = appContext
            if (ctx == null || base64.isBlank()) {
                _events.emit("تعذر العثور على ملف التسجيل الصوتي؛ يرجى إعادة التسجيل")
                return@launch
            }
            val stagedFile = runCatching {
                val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
                if (bytes.isEmpty()) return@runCatching null
                val dir = java.io.File(ctx.cacheDir, "voice_recordings").apply { mkdirs() }
                java.io.File(dir, "voice_staged_${System.currentTimeMillis()}.m4a").apply {
                    writeBytes(bytes)
                }
            }.getOrNull()
            if (stagedFile == null || !stagedFile.exists() || stagedFile.length() <= 0L) {
                _events.emit("تعذر تجهيز ملف البصمة الصوتية للرفع السحابي")
                return@launch
            }
            sendVoiceFile(
                localFilePath = stagedFile.absolutePath,
                durationMs = durationMs,
                waveform = waveform,
                fileSizeBytes = stagedFile.length(),
                ephemeral = ephemeral,
            )
        }
    }

    fun sendVoiceFile(
        localFilePath: String,
        durationMs: Long,
        waveform: List<Long>,
        fileSizeBytes: Long,
        ephemeral: Boolean = false,
    ) {
        val reply = _replyingTo.value
        clearTypingNow()
        viewModelScope.launch {
            _isSendingMedia.value = true
            enqueueAndDispatchOutbox(
                type = MessageType.AUDIO,
                text = "",
                localFilePath = localFilePath,
                mimeType = "audio/mp4",
                fileSizeBytes = fileSizeBytes,
                durationMs = durationMs,
                waveform = waveform,
                replyToId = reply?.id?.takeIf { it.isNotBlank() },
                replyPreview = reply?.let { buildReplyPreview(it) },
                ephemeral = ephemeral,
                clearReplyAndDraftOnQueue = true,
            )
            _isSendingMedia.value = false
        }
    }

    fun sendLocation(lat: Double, lng: Double, label: String) {
        val reply = _replyingTo.value
        clearTypingNow()
        val cleanLabel = label.trim().ifBlank {
            String.format(java.util.Locale.US, "%.5f, %.5f", lat, lng)
        }
        viewModelScope.launch {
            enqueueAndDispatchOutbox(
                type = MessageType.LOCATION,
                text = cleanLabel,
                replyToId = reply?.id?.takeIf { it.isNotBlank() },
                replyPreview = reply?.let { buildReplyPreview(it) },
                locationLat = lat,
                locationLng = lng,
                locationLabel = cleanLabel,
                clearReplyAndDraftOnQueue = true,
            )
        }
    }

    fun markEphemeralRevealed(message: Message) {
        if (!message.ephemeral || message.senderId == currentUserId) return
        viewModelScope.launch {
            chatRepository.markEphemeralRevealed(chatId, message)
        }
    }

    fun createGroupActivity(
        type: GroupActivityType,
        title: String,
        description: String,
        scheduledAtMillis: Long?,
    ) {
        val creatorName = currentUserProfile.value?.displayName ?: "عضو"
        viewModelScope.launch {
            val chat = resolveActiveChat()
            if (chat == null) {
                _events.emit("تعذر تحميل بيانات المجموعة لنشر النشاط")
                return@launch
            }
            chatRepository.createGroupActivity(
                chat = chat,
                creatorName = creatorName,
                type = type,
                title = title,
                description = description,
                scheduledAtMillis = scheduledAtMillis ?: 0L,
            ).onSuccess {
                _events.emit("تم نشر ${type.labelAr} للمجموعة")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "تعذر نشر النشاط")
            }
        }
    }

    fun rsvpGroupActivity(activity: GroupActivity, response: RsvpResponse) {
        viewModelScope.launch {
            chatRepository.rsvpGroupActivity(chatId, activity, response)
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر تحديث الاستجابة") }
        }
    }

    fun toggleGroupActivityTask(activity: GroupActivity) {
        viewModelScope.launch {
            chatRepository.toggleGroupActivityTask(chatId, activity)
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر تحديث حالة المهمة") }
        }
    }

    fun deleteGroupActivity(activityId: String) {
        viewModelScope.launch {
            chatRepository.deleteGroupActivity(chatId, activityId)
                .onSuccess { _events.emit("تم حذف النشاط") }
                .onFailure { err -> _events.emit(err.localizedMessage ?: "تعذر حذف النشاط") }
        }
    }

    fun sendFile(base64: String, fileName: String, mimeType: String, fileSizeBytes: Long) {
        val reply = _replyingTo.value
        viewModelScope.launch {
            _isSendingMedia.value = true
            enqueueAndDispatchOutbox(
                type = MessageType.FILE,
                text = "",
                mediaBase64 = base64,
                fileName = fileName,
                mimeType = mimeType,
                fileSizeBytes = fileSizeBytes,
                replyToId = reply?.id?.takeIf { it.isNotBlank() },
                replyPreview = reply?.let { buildReplyPreview(it) },
                clearReplyAndDraftOnQueue = true,
            )
            _isSendingMedia.value = false
        }
    }

    fun sendStagedFile(staged: StagedChatFile) {
        val reply = _replyingTo.value
        clearTypingNow()
        viewModelScope.launch {
            _isSendingMedia.value = true
            try {
                var queuedOk = false
                enqueueAndDispatchOutbox(
                    type = MessageType.FILE,
                    text = "",
                    localFilePath = staged.stagedFilePath,
                    fileName = staged.fileName,
                    mimeType = staged.mimeType,
                    fileSizeBytes = staged.fileSizeBytes,
                    replyToId = reply?.id?.takeIf { it.isNotBlank() },
                    replyPreview = reply?.let { buildReplyPreview(it) },
                    clearReplyAndDraftOnQueue = true,
                    onQueued = { queued -> queuedOk = queued },
                )
                if (!queuedOk) {
                    ChatMediaManager.cleanupStagedFiles(staged.stagedFilePath, null)
                }
            } finally {
                _isSendingMedia.value = false
            }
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
        viewModelScope.launch {
            val chat = resolveActiveChat()
            if (chat == null) {
                _events.emit("تعذر تحميل المحادثة لبدء المكالمة")
                return@launch
            }
            val peerId = chat.peerId(currentUserId)
            if (peerId == null) {
                _events.emit("المكالمات المباشرة متاحة في المحادثات الفردية")
                return@launch
            }
            val blockedIds = currentUserProfile.value?.blockedUserIds ?: emptyList()
            if (peerId in blockedIds) {
                _events.emit("قم بإلغاء حظر جهة الاتصال أولاً لإجراء مكالمة")
                return@launch
            }
            val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
            val peerName = chat.displayTitle(currentUserId, directoryMap.value)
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

    fun initiateGroupCall(callType: CallType, onCallCreated: (String) -> Unit) {
        val chat = (chatState.value as? UiState.Success)?.data ?: return
        val blockedIds = currentUserProfile.value?.blockedUserIds?.toSet() ?: emptySet()
        val eligibleParticipants = chat.participantIds.filter { it !in blockedIds }.distinct()
        if (eligibleParticipants.size < 2) {
            viewModelScope.launch {
                _events.emit("يجب وجود عضو آخر غير محظور لبدء مكالمة جماعية")
            }
            return
        }
        val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        val chatTitle = chat.displayTitle(currentUserId, directoryMap.value)
        viewModelScope.launch {
            callRepository.startGroupCall(
                callerName = myName,
                chatId = chat.id,
                chatTitle = chatTitle,
                participantIds = eligibleParticipants,
                callType = callType,
            )
                .onSuccess { callId -> onCallCreated(callId) }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر بدء المكالمة الجماعية")
                }
        }
    }

    fun buildReplyPreview(message: Message): String {
        val content = when {
            message.ephemeral -> "✨ وسائط مؤقتة"
            message.resolvedType() == MessageType.TEXT -> message.text
            message.resolvedType() == MessageType.IMAGE -> "📷 صورة"
            message.resolvedType() == MessageType.VIDEO -> "🎬 فيديو"
            message.resolvedType() == MessageType.AUDIO -> "🎤 رسالة صوتية"
            message.resolvedType() == MessageType.FILE -> "📎 ${message.fileName ?: "ملف"}"
            message.resolvedType() == MessageType.POLL -> "📊 ${message.pollQuestion ?: "استطلاع"}"
            message.resolvedType() == MessageType.LOCATION -> "📍 ${message.locationLabel ?: "موقع مشارَك"}"
            message.resolvedType() == MessageType.SYSTEM -> message.text
            else -> message.text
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

    private val _isUploadingStory = MutableStateFlow(false)
    val isUploadingStory: StateFlow<Boolean> = _isUploadingStory.asStateFlow()

    private val _storyUploadProgress = MutableStateFlow(0f)
    val storyUploadProgress: StateFlow<Float> = _storyUploadProgress.asStateFlow()

    private val _storyUploadError = MutableStateFlow<String?>(null)
    val storyUploadError: StateFlow<String?> = _storyUploadError.asStateFlow()

    private var activeStoryUploadJob: kotlinx.coroutines.Job? = null
    private var activeStoryOperationId: String? = null

    fun clearStoryUploadError() {
        _storyUploadError.value = null
    }

    fun cancelStoryUpload() {
        activeStoryOperationId?.let { statusRepository.cancelStatusUpload(it) }
        activeStoryUploadJob?.cancel()
        activeStoryUploadJob = null
        activeStoryOperationId = null
        _isUploadingStory.value = false
        _storyUploadProgress.value = 0f
        viewModelScope.launch { _events.emit("تم إلغاء نشر القصة") }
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

    val acceptedContacts: StateFlow<List<ContactRecord>> = authRepository.observeContacts(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val activeStatusesFlow = statusRepository.observeActiveStatuses(currentUserId)
        .catch { emit(emptyList()) }

    private val statusContactUidsFlow = combine(
        acceptedContacts,
        currentUserProfile,
    ) { accepted, profile ->
        buildSet {
            accepted.forEach { if (it.uid.isNotBlank() && it.uid != currentUserId) add(it.uid) }
            (profile?.savedContactIds ?: emptyList()).forEach { if (it.isNotBlank() && it != currentUserId) add(it) }
        }
    }.distinctUntilChanged()

    private val statusDirectoryUidsFlow = combine(
        statusContactUidsFlow,
        activeStatusesFlow,
    ) { contactIds, items ->
        buildSet {
            addAll(contactIds)
            items.forEach { item ->
                if (item.authorId.isNotBlank() && item.authorId != currentUserId) add(item.authorId)
            }
        }
    }.distinctUntilChanged()

    val directoryUsers: StateFlow<List<DirectoryUser>> = chatRepository
        .observeDirectoryUsersByIdsList(statusContactUidsFlow, currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val directoryMap: StateFlow<Map<String, DirectoryUser>> = chatRepository
        .observeDirectoryUsersByIds(statusDirectoryUidsFlow, currentUserId)
        .catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    init {
        viewModelScope.launch {
            combine(acceptedContacts, currentUserProfile) { accepted, profile ->
                val contacts = accepted.map { it.uid }.toSet() + (profile?.savedContactIds ?: emptyList())
                val blocked = profile?.blockedUserIds?.toSet() ?: emptySet()
                contacts to blocked
            }
                .distinctUntilChanged()
                .collect { (contacts, blocked) ->
                    statusRepository.syncActiveStoriesAudience(contacts, blocked)
                }
        }
    }

    private fun currentContactIds(): Set<String> =
        acceptedContacts.value.map { it.uid }.toSet() +
            (currentUserProfile.value?.savedContactIds ?: emptyList())

    private fun currentBlockedIds(): Set<String> =
        currentUserProfile.value?.blockedUserIds?.toSet() ?: emptySet()

    val statusesState: StateFlow<UiState<List<AuthorStatusGroup>>> = combine(
        statusRepository.observeActiveStatuses(currentUserId),
        currentUserProfile,
        directoryUsers,
        acceptedContacts,
    ) { items, profile, dirList, accepted ->
        val contactIds = accepted.map { it.uid }.toSet() + (profile?.savedContactIds ?: emptyList())
        val dirById = dirList.associateBy { it.uid }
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

    fun postTextStatus(
        text: String,
        backgroundPreset: String = StatusBackgroundPreset.EMERALD.id,
        privacyMode: StoryPrivacy = StoryPrivacy.CONTACTS,
        allowedViewerIds: List<String> = emptyList(),
        excludedViewerIds: List<String> = emptyList(),
        durationHours: Int = 24,
        onDone: () -> Unit,
    ) {
        val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        activeStoryUploadJob?.cancel()
        _storyUploadError.value = null
        activeStoryUploadJob = viewModelScope.launch {
            _isUploadingStory.value = true
            try {
                statusRepository.postTextStatus(
                    authorName = myName,
                    text = text,
                    backgroundPreset = backgroundPreset,
                    privacyMode = privacyMode,
                    contactIds = currentContactIds(),
                    blockedIds = currentBlockedIds(),
                    allowedViewerIds = allowedViewerIds,
                    excludedViewerIds = excludedViewerIds,
                    durationHours = durationHours,
                ).onSuccess {
                    _events.emit("تم نشر الحالة النصية بنجاح")
                    onDone()
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "تعذر نشر الحالة النصية"
                    _storyUploadError.value = msg
                    _events.emit(msg)
                }
            } finally {
                _isUploadingStory.value = false
                activeStoryUploadJob = null
            }
        }
    }

    fun postImageStatusFile(
        imageFile: File,
        caption: String,
        privacyMode: StoryPrivacy = StoryPrivacy.CONTACTS,
        allowedViewerIds: List<String> = emptyList(),
        excludedViewerIds: List<String> = emptyList(),
        durationHours: Int = 24,
        onDone: () -> Unit,
    ) {
        val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        activeStoryUploadJob?.cancel()
        _storyUploadError.value = null
        val opId = "status_img_${System.currentTimeMillis()}"
        activeStoryOperationId = opId
        activeStoryUploadJob = viewModelScope.launch {
            _isUploadingStory.value = true
            _storyUploadProgress.value = 0.05f
            try {
                statusRepository.postStatusFromFile(
                    authorName = myName,
                    type = StatusType.IMAGE,
                    mediaFile = imageFile,
                    caption = caption,
                    privacyMode = privacyMode,
                    contactIds = currentContactIds(),
                    blockedIds = currentBlockedIds(),
                    allowedViewerIds = allowedViewerIds,
                    excludedViewerIds = excludedViewerIds,
                    durationHours = durationHours,
                    operationId = opId,
                    onProgress = { p -> _storyUploadProgress.value = p },
                ).onSuccess {
                    _events.emit("تم نشر القصة المصورة")
                    onDone()
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "تعذر نشر الصورة"
                    _storyUploadError.value = msg
                    _events.emit(msg)
                }
            } finally {
                _isUploadingStory.value = false
                _storyUploadProgress.value = 0f
                if (activeStoryOperationId == opId) {
                    activeStoryOperationId = null
                    activeStoryUploadJob = null
                }
            }
        }
    }

    fun postVideoStatusFile(
        videoFile: File,
        thumbnailBase64: String,
        caption: String,
        privacyMode: StoryPrivacy = StoryPrivacy.CONTACTS,
        allowedViewerIds: List<String> = emptyList(),
        excludedViewerIds: List<String> = emptyList(),
        durationHours: Int = 24,
        onDone: () -> Unit,
    ) {
        val myName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        activeStoryUploadJob?.cancel()
        _storyUploadError.value = null
        val opId = "status_vid_${System.currentTimeMillis()}"
        activeStoryOperationId = opId
        activeStoryUploadJob = viewModelScope.launch {
            _isUploadingStory.value = true
            _storyUploadProgress.value = 0.05f
            try {
                statusRepository.postStatusFromFile(
                    authorName = myName,
                    type = StatusType.VIDEO,
                    mediaFile = videoFile,
                    caption = caption,
                    thumbnailBase64 = thumbnailBase64,
                    privacyMode = privacyMode,
                    contactIds = currentContactIds(),
                    blockedIds = currentBlockedIds(),
                    allowedViewerIds = allowedViewerIds,
                    excludedViewerIds = excludedViewerIds,
                    durationHours = durationHours,
                    operationId = opId,
                    onProgress = { p -> _storyUploadProgress.value = p },
                ).onSuccess {
                    _events.emit("تم نشر قصة الفيديو")
                    onDone()
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "تعذر نشر الفيديو"
                    _storyUploadError.value = msg
                    _events.emit(msg)
                }
            } finally {
                _isUploadingStory.value = false
                _storyUploadProgress.value = 0f
                if (activeStoryOperationId == opId) {
                    activeStoryOperationId = null
                    activeStoryUploadJob = null
                }
            }
        }
    }

    fun postImageStatus(
        base64: String,
        caption: String,
        privacyMode: StoryPrivacy = StoryPrivacy.CONTACTS,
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
                contactIds = currentContactIds(),
                blockedIds = currentBlockedIds(),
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
        privacyMode: StoryPrivacy = StoryPrivacy.CONTACTS,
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
                contactIds = currentContactIds(),
                blockedIds = currentBlockedIds(),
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
                contactIds = currentContactIds(),
                blockedIds = currentBlockedIds(),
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
                    val resolvedParticipants = listOf(currentUserId, authorId).distinct().sorted()
                    val chat = chatRepository.getChatById(chatId)
                        ?: chatRepository.observeChat(chatId, currentUserId).firstOrNull()
                        ?: Chat(
                            id = chatId,
                            type = ChatType.DIRECT.name,
                            participantIds = resolvedParticipants,
                            participantNames = mapOf(
                                currentUserId to myName,
                                authorId to authorName.ifBlank { "مستخدم وصال" },
                            ),
                            adminIds = resolvedParticipants,
                            unreadCounts = resolvedParticipants.associateWith { 0L },
                        )
                    chatRepository.sendMessage(
                        chat = chat,
                        senderName = myName,
                        type = MessageType.TEXT,
                        text = cleanReply,
                        replyPreview = "رد على قصة: ${storyPreview.ifBlank { "قصة" }.take(70)}",
                    ).onSuccess {
                        _events.emit("تم إرسال ردك إلى $authorName")
                        onSent(chatId)
                    }.onFailure { err ->
                        _events.emit(err.localizedMessage ?: "تعذر إرسال الرد")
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
    private val themePreferencesRepository: ThemePreferencesRepository? = null,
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

    val callDefaultVideo: StateFlow<Boolean> = (themePreferencesRepository?.callDefaultVideoFlow
        ?: MutableStateFlow(false))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val callAlertsEnabled: StateFlow<Boolean> = (themePreferencesRepository?.callAlertsEnabledFlow
        ?: MutableStateFlow(true))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val callSpeakerDefault: StateFlow<Boolean> = (themePreferencesRepository?.callSpeakerDefaultFlow
        ?: MutableStateFlow(false))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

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
                        CallFilter.INCOMING -> !isOutgoing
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

    private val callAcceptedContactsFlow = authRepository.observeContacts(currentUserId)
        .catch { emit(emptyList()) }

    private val callContactUidsFlow = combine(
        callAcceptedContactsFlow,
        currentUserProfile,
    ) { accepted, profile ->
        val blocked = profile?.blockedUserIds?.toSet() ?: emptySet()
        buildSet {
            accepted.forEach { if (it.uid.isNotBlank() && it.uid != currentUserId && it.uid !in blocked) add(it.uid) }
            (profile?.savedContactIds ?: emptyList()).forEach { if (it.isNotBlank() && it != currentUserId && it !in blocked) add(it) }
        }
    }.distinctUntilChanged()

    private val callHistoryPeerUidsFlow = combine(
        callContactUidsFlow,
        callsState,
    ) { contactUids, state ->
        buildSet {
            addAll(contactUids)
            (state as? UiState.Success)?.data?.forEach { call ->
                call.participantIds.forEach { pid ->
                    if (pid.isNotBlank() && pid != currentUserId) add(pid)
                }
            }
        }
    }.distinctUntilChanged()

    val contacts: StateFlow<List<DirectoryUser>> = chatRepository
        .observeDirectoryUsersByIdsList(callContactUidsFlow, currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val directoryMap: StateFlow<Map<String, DirectoryUser>> = chatRepository
        .observeDirectoryUsersByIds(callHistoryPeerUidsFlow, currentUserId)
        .catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val blockedUserIds: StateFlow<Set<String>> = currentUserProfile
        .map { it?.blockedUserIds?.toSet() ?: emptySet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    fun selectFilter(filter: CallFilter) {
        _selectedFilter.value = filter
    }

    fun setCallDefaultVideo(videoDefault: Boolean) {
        viewModelScope.launch {
            themePreferencesRepository?.setCallDefaultVideo(videoDefault)
        }
    }

    fun setCallAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themePreferencesRepository?.setCallAlertsEnabled(enabled)
        }
    }

    fun setCallSpeakerDefault(speakerDefault: Boolean) {
        viewModelScope.launch {
            themePreferencesRepository?.setCallSpeakerDefault(speakerDefault)
        }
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
    private val chatRepository: ChatRepository? = null,
) : ViewModel() {

    val callState: StateFlow<UiState<CallRecord?>> = if (callId.isBlank() || currentUserId.isBlank()) {
        MutableStateFlow(UiState.Error("معرّف المكالمة غير صالح"))
    } else {
        callRepository.observeCall(callId, currentUserId)
            .map<CallRecord?, UiState<CallRecord?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر الاتصال بالمكالمة")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    }

    private val activeCallParticipantUidsFlow = callState
        .map { state ->
            (state as? UiState.Success)?.data?.participantIds
                ?.filter { it.isNotBlank() && it != currentUserId }
                ?.toSet()
                ?: emptySet()
        }
        .distinctUntilChanged()

    val directoryMap: StateFlow<Map<String, DirectoryUser>> = (chatRepository?.observeDirectoryUsersByIds(
        activeCallParticipantUidsFlow,
        currentUserId,
    ) ?: flowOf(emptyMap()))
        .catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    private val peerSignalsState: StateFlow<List<CallPeerSignal>> = if (callId.isBlank() || currentUserId.isBlank()) {
        MutableStateFlow(emptyList())
    } else {
        callRepository.observePeerSignals(callId, currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    }

    private val _connectionState = MutableStateFlow(WebRtcConnectionState.IDLE)
    val connectionState: StateFlow<WebRtcConnectionState> = _connectionState.asStateFlow()

    private val _networkStats = MutableStateFlow(CallNetworkStats())
    val networkStats: StateFlow<CallNetworkStats> = _networkStats.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _groupRemoteVideoTracks = MutableStateFlow<Map<String, VideoTrack>>(emptyMap())
    val groupRemoteVideoTracks: StateFlow<Map<String, VideoTrack>> = _groupRemoteVideoTracks.asStateFlow()

    private val _groupPeerStates = MutableStateFlow<Map<String, WebRtcConnectionState>>(emptyMap())
    val groupPeerStates: StateFlow<Map<String, WebRtcConnectionState>> = _groupPeerStates.asStateFlow()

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
    private var statsPollingJob: Job? = null
    private var groupMeshSyncJob: Job? = null
    private var groupJoinRequested = false
    private val appliedIceIds = mutableSetOf<String>()
    private val groupOffersStarted = mutableSetOf<String>()
    private val groupAnswersStarted = mutableSetOf<String>()
    private val groupRemoteAnswersApplied = mutableSetOf<String>()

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
                    statsPollingJob?.cancel()
                    statsPollingJob = null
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

                if (record.groupCall) {
                    if (!isCaller && pendingAcceptCall && !groupJoinRequested && currentUserId !in record.activeParticipantIds) {
                        groupJoinRequested = true
                        callRepository.joinGroupCall(callId, record.activeParticipantIds)
                    }
                } else {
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
    }

    fun ensureMediaEngineReady(isVideoCall: Boolean) {
        val record = (callState.value as? UiState.Success)?.data
        if (webRtcManager != null) {
            webRtcManager?.refreshBluetoothAvailability()
            return
        }
        val manager = WebRtcCallManager(
            context = appContext,
            isVideoCall = isVideoCall,
            onLocalIceCandidate = { candidate ->
                val latest = (callState.value as? UiState.Success)?.data ?: return@WebRtcCallManager
                if (!latest.groupCall) {
                    viewModelScope.launch {
                        callRepository.sendIceCandidate(
                            callId = callId,
                            participantIds = latest.participantIds,
                            sdpMid = candidate.sdpMid ?: "0",
                            sdpMLineIndex = candidate.sdpMLineIndex,
                            candidate = candidate.sdp,
                        )
                    }
                }
            },
        )
        if (record?.groupCall == true) {
            manager.initializeGroupMesh()
        } else {
            manager.initialize()
        }
        webRtcManager = manager
        _isLocalVideoEnabled.value = isVideoCall

        viewModelScope.launch { manager.connectionState.collect { _connectionState.value = it } }
        viewModelScope.launch { manager.networkStats.collect { _networkStats.value = it } }
        viewModelScope.launch { manager.localVideoTrack.collect { _localVideoTrack.value = it } }
        viewModelScope.launch { manager.remoteVideoTrack.collect { _remoteVideoTrack.value = it } }
        viewModelScope.launch { manager.groupRemoteVideoTracks.collect { _groupRemoteVideoTracks.value = it } }
        viewModelScope.launch { manager.groupPeerStates.collect { _groupPeerStates.value = it } }
        viewModelScope.launch { manager.audioRoute.collect { _audioRoute.value = it } }
        viewModelScope.launch { manager.bluetoothAvailable.collect { _bluetoothAvailable.value = it } }

        statsPollingJob?.cancel()
        statsPollingJob = viewModelScope.launch {
            while (true) {
                delay(2500L)
                manager.pollNetworkStats()
            }
        }

        iceObserverJob?.cancel()
        iceObserverJob = viewModelScope.launch {
            callRepository.observeIceCandidates(callId, currentUserId)
                .catch { }
                .collect { signals ->
                    val latest = (callState.value as? UiState.Success)?.data
                    signals.forEach { sig ->
                        if (appliedIceIds.add(sig.id)) {
                            val candidate = IceCandidate(sig.sdpMid, sig.sdpMLineIndex, sig.candidate)
                            if (latest?.groupCall == true) {
                                manager.addGroupPeerIceCandidate(sig.senderId, candidate)
                            } else {
                                manager.addRemoteIceCandidate(candidate)
                            }
                        }
                    }
                }
        }

        if (record?.groupCall == true) {
            startGroupMeshSync(manager)
        } else {
            // Trigger 1-to-1 offer if caller
            if (record != null && record.callerId == currentUserId && !offerStarted && record.resolvedStatus() == CallStatus.RINGING) {
                offerStarted = true
                viewModelScope.launch {
                    val sdp = manager.createOfferSdp()
                    if (!sdp.isNullOrBlank()) {
                        callRepository.publishOfferSdp(callId, sdp)
                    }
                }
            } else if (record != null && record.callerId != currentUserId && pendingAcceptCall && !answerStarted && !record.offerSdp.isNullOrBlank()) {
                viewModelScope.launch {
                    performCalleeAccept(record.offerSdp, isVideoCall && pendingAcceptWithVideo)
                }
            }
        }
    }

    private fun startGroupMeshSync(manager: WebRtcCallManager) {
        groupMeshSyncJob?.cancel()
        groupMeshSyncJob = viewModelScope.launch {
            combine(callState, peerSignalsState) { state, signals -> state to signals }
                .collect { (state, signals) ->
                    val record = (state as? UiState.Success)?.data ?: return@collect
                    if (!record.groupCall) return@collect
                    val st = record.resolvedStatus()
                    if (st == CallStatus.ENDED || st == CallStatus.DECLINED || st == CallStatus.MISSED) return@collect
                    if (currentUserId !in record.activeParticipantIds) return@collect

                    val activePeers = record.activeParticipantIds.filter { it != currentUserId }.toSet()

                    // Remove disconnected/departed peers from local mesh
                    val existingTracked = (groupOffersStarted + groupAnswersStarted + groupRemoteAnswersApplied).toSet()
                    existingTracked.filter { it !in activePeers }.forEach { leftUid ->
                        manager.removeGroupPeer(leftUid)
                        groupOffersStarted.remove(leftUid)
                        groupAnswersStarted.remove(leftUid)
                        groupRemoteAnswersApplied.remove(leftUid)
                    }

                    val sendIceForPeer: (String, IceCandidate) -> Unit = { peerUid, candidate ->
                        viewModelScope.launch {
                            callRepository.sendIceCandidate(
                                callId = callId,
                                participantIds = listOf(currentUserId, peerUid).sorted(),
                                sdpMid = candidate.sdpMid ?: "0",
                                sdpMLineIndex = candidate.sdpMLineIndex,
                                candidate = candidate.sdp,
                            )
                        }
                    }

                    // Deterministic offerer: lexicographically smaller UID initiates peer offer
                    activePeers.forEach { peerUid ->
                        if (currentUserId < peerUid && groupOffersStarted.add(peerUid)) {
                            launch {
                                val offer = manager.createGroupPeerOffer(peerUid, sendIceForPeer)
                                if (!offer.isNullOrBlank()) {
                                    callRepository.publishPeerOffer(callId, peerUid, offer)
                                }
                            }
                        }
                    }

                    // Process peerSignals for offers/answers
                    signals.forEach { sig ->
                        if (sig.calleeId == currentUserId &&
                            sig.callerId in activePeers &&
                            !sig.offerSdp.isNullOrBlank() &&
                            sig.answerSdp.isNullOrBlank() &&
                            groupAnswersStarted.add(sig.callerId)
                        ) {
                            launch {
                                val answer = manager.acceptGroupPeerOfferAndCreateAnswer(
                                    peerUid = sig.callerId,
                                    offerSdp = sig.offerSdp,
                                    onPeerIceCandidate = sendIceForPeer,
                                )
                                if (!answer.isNullOrBlank()) {
                                    callRepository.publishPeerAnswer(callId, sig.callerId, answer)
                                }
                            }
                        } else if (sig.callerId == currentUserId &&
                            sig.calleeId in activePeers &&
                            !sig.answerSdp.isNullOrBlank() &&
                            groupRemoteAnswersApplied.add(sig.calleeId)
                        ) {
                            launch {
                                manager.applyGroupPeerAnswer(sig.calleeId, sig.answerSdp)
                            }
                        }
                    }
                }
        }
    }

    fun joinGroupCall(withVideo: Boolean = true) {
        val record = (callState.value as? UiState.Success)?.data ?: return
        if (!record.groupCall) return
        val isVideo = (record.resolvedCallType() == CallType.VIDEO) && withVideo
        ensureMediaEngineReady(isVideo)
        if (!groupJoinRequested && currentUserId !in record.activeParticipantIds) {
            groupJoinRequested = true
            viewModelScope.launch {
                callRepository.joinGroupCall(callId, record.activeParticipantIds)
            }
        }
    }

    fun acceptCall(withVideo: Boolean = true) {
        pendingAcceptCall = true
        pendingAcceptWithVideo = withVideo
        val record = (callState.value as? UiState.Success)?.data
        val isVideo = (record?.resolvedCallType() == CallType.VIDEO) && withVideo
        ensureMediaEngineReady(isVideo)
        if (record?.groupCall == true) {
            joinGroupCall(withVideo)
            return
        }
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

    fun endCall(
        durationSeconds: Long,
        wasAnswered: Boolean,
        isCaller: Boolean,
        endForAll: Boolean = false,
    ) {
        ringingTimeoutJob?.cancel()
        ringingTimeoutJob = null
        iceObserverJob?.cancel()
        statsPollingJob?.cancel()
        groupMeshSyncJob?.cancel()
        val record = (callState.value as? UiState.Success)?.data
        webRtcManager?.dispose()
        webRtcManager = null
        viewModelScope.launch {
            if (record?.groupCall == true) {
                if (currentUserId in record.activeParticipantIds || endForAll || isCaller) {
                    callRepository.leaveGroupCall(
                        callId = callId,
                        currentActiveIds = record.activeParticipantIds,
                        durationSeconds = durationSeconds,
                        endForAll = endForAll || isCaller,
                    )
                }
            } else {
                val targetStatus = when {
                    wasAnswered -> CallStatus.ENDED
                    isCaller -> CallStatus.MISSED
                    else -> CallStatus.DECLINED
                }
                callRepository.updateCallStatus(callId, targetStatus, durationSeconds)
            }
        }
    }

    override fun onCleared() {
        ringingTimeoutJob?.cancel()
        iceObserverJob?.cancel()
        statsPollingJob?.cancel()
        groupMeshSyncJob?.cancel()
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
    private val appContext: Context? = null,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBackingUp = MutableStateFlow(false)
    val isBackingUp: StateFlow<Boolean> = _isBackingUp.asStateFlow()

    private val _backupProgressState = MutableStateFlow<BackupProgressState>(BackupProgressState.Idle)
    val backupProgressState: StateFlow<BackupProgressState> = _backupProgressState.asStateFlow()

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

    private val blockedPeerUidsFlow = profileState
        .map { state ->
            (state as? UiState.Success)?.data?.blockedUserIds
                ?.filter { it.isNotBlank() && it != currentUserId }
                ?.toSet()
                ?: emptySet()
        }
        .distinctUntilChanged()

    val directoryUsers: StateFlow<List<DirectoryUser>> = chatRepository
        .observeDirectoryUsersByIdsList(blockedPeerUidsFlow, currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userChats: StateFlow<List<Chat>> = chatRepository.observeUserChats(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userStories: StateFlow<List<StatusItem>> = statusRepository.observeMyStoryArchive(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val wallpaperPreset: StateFlow<WallpaperPreset> = themePreferencesRepository.wallpaperPresetFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WallpaperPreset.OBSIDIAN_EMERALD)

    val accentPalette: StateFlow<AppAccentPalette> = themePreferencesRepository.accentPaletteFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppAccentPalette.SOFT_DARK_GLASS)

    val bubbleStyle: StateFlow<BubbleStylePreset> = themePreferencesRepository.bubbleStyleFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BubbleStylePreset.GLASS_PILL)

    val fontScale: StateFlow<Float> = themePreferencesRepository.fontScaleFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 1f)

    val aiFeaturesOptIn: StateFlow<Boolean> = themePreferencesRepository.aiFeaturesOptInFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val notificationsEnabled: StateFlow<Boolean> = themePreferencesRepository.notificationsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val inAppSoundsEnabled: StateFlow<Boolean> = themePreferencesRepository.inAppSoundsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val notificationTone: StateFlow<NotificationTonePreset> = themePreferencesRepository.notificationToneFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NotificationTonePreset.SYSTEM_DEFAULT)

    val autoBackupEnabled: StateFlow<Boolean> = themePreferencesRepository.autoBackupEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val lastBackupMillis: StateFlow<Long> = themePreferencesRepository.lastBackupMillisFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0L)

    val lastBackupMeta: StateFlow<LastBackupMeta> = themePreferencesRepository.lastBackupMetaFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LastBackupMeta())

    val restoredMessagesCount: StateFlow<Int> = authRepository.observeRestoredMessages(currentUserId)
        .map { it.size }
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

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

    private val _usernameAvailability = MutableStateFlow<UsernameAvailability>(UsernameAvailability.Idle)
    val usernameAvailability: StateFlow<UsernameAvailability> = _usernameAvailability.asStateFlow()
    private var usernameCheckJob: Job? = null

    fun onUsernameDraftChanged(rawInput: String, forceRetry: Boolean = false) {
        usernameCheckJob?.cancel()
        val clean = UsernamePolicy.normalizeInput(rawInput)
        if (clean.isEmpty()) {
            _usernameAvailability.value = UsernameAvailability.Idle
            return
        }
        val validation = UsernamePolicy.validate(clean)
        if (validation is UsernameValidationResult.Invalid) {
            _usernameAvailability.value = UsernameAvailability.Invalid(validation.message)
            return
        }
        val valid = validation as UsernameValidationResult.Valid
        val currentProfile = (profileState.value as? UiState.Success)?.data
        val currentNorm = currentProfile?.normalizedUsername
        if (!forceRetry && currentNorm != null && valid.normalizedUsername == currentNorm) {
            _usernameAvailability.value = UsernameAvailability.OwnCurrent(valid.username, valid.normalizedUsername)
            return
        }
        usernameCheckJob = viewModelScope.launch {
            _usernameAvailability.value = UsernameAvailability.Checking(valid.username)
            delay(320L)
            _usernameAvailability.value = authRepository.checkUsernameAvailability(valid.username)
        }
    }

    fun resetUsernameAvailability() {
        usernameCheckJob?.cancel()
        _usernameAvailability.value = UsernameAvailability.Idle
    }

    fun updateProfile(
        displayName: String,
        about: String,
        username: String = "",
        email: String? = null,
        photoBase64: String? = null,
        clearPhoto: Boolean = false,
        onError: (String) -> Unit = {},
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            authRepository.updateProfile(
                displayName = displayName,
                about = about,
                username = username,
                email = email,
                photoBase64 = photoBase64,
                clearPhoto = clearPhoto,
            )
                .onSuccess {
                    _events.emit("تم تحديث الملف الشخصي")
                    onSaved()
                }
                .onFailure { err ->
                    val message = err.localizedMessage ?: "تعذر حفظ التعديلات"
                    onError(message)
                    _events.emit(message)
                }
        }
    }

    fun saveEmail(
        email: String,
        onError: (String) -> Unit = {},
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            authRepository.saveEmail(email)
                .onSuccess { savedEmail ->
                    _events.emit("تم حفظ البريد الإلكتروني: $savedEmail")
                    onSaved()
                }
                .onFailure { err ->
                    val message = err.localizedMessage ?: "تعذر حفظ البريد الإلكتروني"
                    onError(message)
                    _events.emit(message)
                }
        }
    }

    fun updatePresenceStatus(status: PresenceStatus, customText: String) {
        viewModelScope.launch {
            authRepository.updatePresenceStatus(status, customText)
                .onSuccess {
                    _events.emit("تم تحديث حالتك الاجتماعية: ${status.badgeEmoji} ${status.labelAr}")
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "تعذر تحديث الحالة الاجتماعية")
                }
        }
    }

    fun updateAdvancedProfile(
        profileTheme: String,
        profileCoverBase64: String? = null,
        clearCover: Boolean = false,
        profileLinks: List<String> = emptyList(),
        profileBadge: String = "NONE",
        avatarFrame: String = "CLASSIC",
        onError: (String) -> Unit = {},
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            authRepository.updateAdvancedProfile(
                profileTheme = profileTheme,
                profileCoverBase64 = profileCoverBase64,
                clearCover = clearCover,
                profileLinks = profileLinks,
                profileBadge = profileBadge,
                avatarFrame = avatarFrame,
            )
                .onSuccess {
                    _events.emit("تم حفظ تخصيص الملف والشارة والإطار")
                    onSaved()
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "تعذر حفظ تخصيص الملف"
                    onError(msg)
                    _events.emit(msg)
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

    fun setAccentPalette(palette: AppAccentPalette) {
        viewModelScope.launch {
            themePreferencesRepository.setAccentPalette(palette)
            _events.emit("تم تفعيل سمة ${palette.displayName}")
        }
    }

    fun setBubbleStyle(style: BubbleStylePreset) {
        viewModelScope.launch {
            themePreferencesRepository.setBubbleStyle(style)
        }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch {
            themePreferencesRepository.setFontScale(scale)
        }
    }

    fun setAiFeaturesOptIn(enabled: Boolean) {
        viewModelScope.launch {
            themePreferencesRepository.setAiFeaturesOptIn(enabled)
            _events.emit(if (enabled) "تم تفعيل الأدوات الذكية المساعدة" else "تم إيقاف الأدوات الذكية المساعدة")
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

    fun setNotificationTone(preset: NotificationTonePreset, context: Context? = null) {
        viewModelScope.launch {
            themePreferencesRepository.setNotificationTone(preset)
            WesalSoundPlayer.previewTone(context, preset)
            _events.emit("نغمة التنبيه المختارة: ${preset.labelAr}")
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themePreferencesRepository.setAutoBackupEnabled(enabled)
            appContext?.let { CloudBackupScheduler.syncAutoBackupSchedule(it, enabled) }
        }
    }

    fun dismissBackupProgress() {
        _backupProgressState.value = BackupProgressState.Idle
    }

    fun createCloudBackup() {
        if (_isBackingUp.value || _backupProgressState.value is BackupProgressState.Restoring) return
        val profile = (profileState.value as? UiState.Success)?.data
        val chats = userChats.value
        val stories = userStories.value
        viewModelScope.launch {
            _isBackingUp.value = true
            _backupProgressState.value = BackupProgressState.BackingUp(
                stepLabel = "جاري تجهيز البيانات للنسخ الاحتياطي…",
                current = 0,
                total = 5,
            )
            val appearancePrefs = themePreferencesRepository.currentAppearancePrefs()
            authRepository.createCloudBackup(
                profile = profile,
                backupType = "MANUAL",
                appearancePrefs = appearancePrefs,
                chatCountHint = chats.size,
                storyCountHint = stories.size,
                onProgress = { label, cur, total ->
                    _backupProgressState.value = BackupProgressState.BackingUp(label, cur, total)
                },
            ).onSuccess { record ->
                themePreferencesRepository.setLastBackupMeta(
                    millis = System.currentTimeMillis(),
                    backupType = "MANUAL",
                    chatCount = record.chatCount,
                    messageCount = record.messageCount,
                )
                val msg = "تم حفظ النسخة الاحتياطية: ${record.chatCount} محادثات و${record.messageCount} رسالة"
                _backupProgressState.value = BackupProgressState.Completed(msg)
                _events.emit(msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "تعذر إنشاء النسخة الاحتياطية"
                _backupProgressState.value = BackupProgressState.Error(msg)
                _events.emit(msg)
            }
            _isBackingUp.value = false
        }
    }

    fun restoreCloudBackup(backup: BackupRecord) {
        if (_isBackingUp.value || _backupProgressState.value is BackupProgressState.Restoring) return
        viewModelScope.launch {
            _backupProgressState.value = BackupProgressState.Restoring(
                stepLabel = "جاري تحضير الاستعادة والدمج…",
                current = 0,
                total = 6,
            )
            authRepository.restoreCloudBackup(
                backup = backup,
                themePreferencesRepository = themePreferencesRepository,
                onProgress = { label, cur, total ->
                    _backupProgressState.value = BackupProgressState.Restoring(label, cur, total)
                },
            )
                .onSuccess { summary ->
                    val msg = formatRestoreSummary(summary)
                    _backupProgressState.value = BackupProgressState.Completed(msg)
                    _events.emit(msg)
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "تعذر استعادة النسخة"
                    _backupProgressState.value = BackupProgressState.Error(msg)
                    _events.emit(msg)
                }
        }
    }

    private fun formatRestoreSummary(summary: RestoreMergeSummary): String {
        val parts = buildList {
            if (summary.mergedChats > 0) add("${summary.mergedChats} محادثة")
            if (summary.restoredOwnMessages > 0) add("${summary.restoredOwnMessages} رسالة")
            if (summary.archivedPeerMessages > 0) add("${summary.archivedPeerMessages} رسالة مؤرشفة")
            if (summary.mergedContacts > 0) add("${summary.mergedContacts} جهة اتصال")
            if (summary.mergedFolders > 0) add("${summary.mergedFolders} مجلد")
        }
        return if (parts.isEmpty()) {
            "تم الدمج السحابي وتحديث الإعدادات والمظهر دون حذف البيانات الحالية"
        } else {
            "تم الدمج بنجاح: ${parts.joinToString(" • ")}"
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

    fun signOut(credentialManager: CredentialManager) {
        viewModelScope.launch {
            val ctx = appContext
            if (ctx != null) {
                com.example.data.auth.AuthenticationManager.getInstance(ctx).signOut(ctx) {
                    CloudBackupScheduler.cancelAll(ctx)
                    MessageOutboxScheduler.cancelAll(ctx)
                    com.example.data.work.ScheduledMessageScheduler.cancelAll(ctx)
                }
            } else {
                themePreferencesRepository.clearUserSessionDataOnAccountSwitch()
                com.example.data.media.SupabaseStorageRepository.getInstance().clearSessionCaches()
                authRepository.signOut(credentialManager, themePreferencesRepository)
            }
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
            appContext?.let {
                CloudBackupScheduler.cancelAll(it)
                MessageOutboxScheduler.cancelAll(it)
                com.example.data.work.ScheduledMessageScheduler.cancelAll(it)
            }
            authRepository.deleteAccount(credentialManager)
                .onSuccess {
                    com.example.data.media.SupabaseStorageRepository.getInstance().clearSessionCaches()
                    themePreferencesRepository.setAutoSignInSuppressed(true)
                    themePreferencesRepository.clearUserSessionDataOnAccountSwitch()
                    appContext?.let { ctx ->
                        com.example.data.notifications.WesalNotificationHelper.cancelAllNotifications(ctx)
                        listOf(
                            "voice_cache",
                            "voice_recordings",
                            "staged_media",
                            "media_cache",
                            "video_cache",
                            "avatar_uploads",
                            "story_uploads",
                            "shared_files",
                        ).forEach { dirName ->
                            runCatching { java.io.File(ctx.cacheDir, dirName).deleteRecursively() }
                        }
                        runCatching { java.io.File(ctx.cacheDir, "voice_preview_temp.m4a").delete() }
                        com.example.data.firestore.FirestoreProvider.resetAndClearPersistence(ctx)
                    }
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "يرجى إعادة تسجيل الدخول ثم المحاولة لحذف الحساب")
                }
        }
    }
}
