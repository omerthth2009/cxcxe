package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.SmartAiRepository
import com.example.data.ai.SmartThreadToolsResult
import com.example.data.firestore.extractRootFirestoreMessage
import com.example.data.media.ChatMediaManager
import com.example.data.media.MediaAttachmentKind
import com.example.data.media.MediaUploadProgress
import com.example.data.media.StagedChatFile
import com.example.data.media.StagedChatMedia
import com.example.data.media.VoiceNoteManager
import com.example.data.media.WesalSoundPlayer
import com.example.data.model.CallType
import com.example.data.model.Chat
import com.example.data.model.ChatNotifMode
import com.example.data.model.ChatType
import com.example.data.model.DirectoryUser
import com.example.data.model.GroupActivity
import com.example.data.model.GroupActivityType
import com.example.data.model.InChatSearchFilter
import com.example.data.model.Message
import com.example.data.model.MessageReminder
import com.example.data.model.MessageTranslationUiState
import com.example.data.model.MessageType
import com.example.data.model.NotificationTonePreset
import com.example.data.model.OutboxMessage
import com.example.data.model.OutboxStatus
import com.example.data.model.PrivateUser
import com.example.data.model.RsvpResponse
import com.example.data.model.ScheduledMessage
import com.example.data.model.UiState
import com.example.data.model.VoiceTranscriptUiState
import com.example.data.network.NetworkConnectivityObserver
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.CallRepository
import com.example.data.repository.ChatRepository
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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
    private val submittedDeliveredIds = HashSet<String>()
    private val submittedReadIds = HashSet<String>()
    private var clearingUnreadInFlight = false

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

    private val cachedChatInitial: Chat? = if (chatId.isNotBlank() && currentUserId.isNotBlank()) {
        chatRepository.getCachedChat(chatId)
    } else {
        null
    }

    private val cachedMessagesInitial: List<Message> = if (chatId.isNotBlank() && currentUserId.isNotBlank()) {
        chatRepository.getCachedMessages(chatId)
    } else {
        emptyList()
    }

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
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = if (cachedChatInitial != null) UiState.Success(cachedChatInitial) else UiState.Loading,
            )
    }

    private val _optimisticMessages = MutableStateFlow<List<Message>>(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val liveMessagesFlow = if (chatId.isBlank() || currentUserId.isBlank()) {
        flowOf(emptyList())
    } else {
        chatState
            .map { state -> (state as? UiState.Success)?.data != null }
            .distinctUntilChanged()
            .flatMapLatest { hasChat ->
                if (!hasChat) {
                    flowOf(emptyList())
                } else {
                    chatRepository.observeMessages(
                        chatId = chatId,
                        uid = currentUserId,
                        pageSize = PAGE_SIZE.toLong(),
                        filterByParticipant = false,
                    )
                        .onStart {
                            if (cachedMessagesInitial.isNotEmpty()) {
                                emit(cachedMessagesInitial)
                            }
                        }
                        .onEach { committed ->
                            if (committed.isNotEmpty() && _optimisticMessages.value.isNotEmpty()) {
                                val serverCommittedIds = HashSet<String>(committed.size * 2)
                                committed.filter { !it.pendingSync }.forEach { msg ->
                                    if (msg.id.isNotBlank()) serverCommittedIds.add(msg.id)
                                    msg.messageId?.takeIf { it.isNotBlank() }?.let { serverCommittedIds.add(it) }
                                }
                                if (serverCommittedIds.isNotEmpty()) {
                                    _optimisticMessages.update { current ->
                                        current.filterNot { opt ->
                                            opt.id in serverCommittedIds || opt.effectiveMessageId() in serverCommittedIds
                                        }
                                    }
                                }
                            }
                        }
                }
            }
    }
    private val restoredMessagesFlow = authRepository.observeRestoredMessagesForChat(currentUserId, chatId)
        .onStart { emit(emptyList()) }
        .catch { emit(emptyList()) }

    val chatOutboxMessages: StateFlow<List<OutboxMessage>> = chatRepository.observeChatOutboxMessages(chatId, currentUserId)
        .onStart { emit(emptyList()) }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val messagesState: StateFlow<UiState<List<Message>>> = combine(
        chatState,
        liveMessagesFlow,
        _olderMessages,
        restoredMessagesFlow,
        combine(_optimisticMessages, chatOutboxMessages) { opt, out -> opt to out },
    ) { chatUi, live, older, restored, (optimistic, outbox) ->
        when (chatUi) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(chatUi.message)
            is UiState.Success -> {
                if (!paginationExhausted && live.size >= PAGE_SIZE) {
                    _hasMoreHistory.value = true
                }
                val activeChat = chatUi.data
                val senderDisplay = currentUserProfile.value?.displayName?.takeIf { it.isNotBlank() } ?: "مستخدم وصال"
                val activeParticipants = activeChat?.participantIds ?: emptyList()

                val committedKeys = HashSet<String>()
                val serverCommittedKeys = HashSet<String>()
                older.forEach { msg ->
                    if (msg.id.isNotBlank()) {
                        committedKeys.add(msg.id)
                        serverCommittedKeys.add(msg.id)
                    }
                    msg.messageId?.takeIf { it.isNotBlank() }?.let {
                        committedKeys.add(it)
                        serverCommittedKeys.add(it)
                    }
                }
                live.forEach { msg ->
                    if (msg.id.isNotBlank()) {
                        committedKeys.add(msg.id)
                        if (!msg.pendingSync) serverCommittedKeys.add(msg.id)
                    }
                    msg.messageId?.takeIf { it.isNotBlank() }?.let {
                        committedKeys.add(it)
                        if (!msg.pendingSync) serverCommittedKeys.add(it)
                    }
                }

                val merged = LinkedHashMap<String, Message>()
                restored.forEach { r ->
                    val key = r.effectiveMessageId()
                    if (key.isNotBlank() && !r.deleted && key !in committedKeys && r.id !in committedKeys) {
                        merged[key] = r
                    }
                }
                older.forEach { if (it.id.isNotBlank()) merged[it.effectiveMessageId()] = it }
                live.forEach { if (it.id.isNotBlank()) merged[it.effectiveMessageId()] = it }

                // Outbox messages stay authoritative inline until Firestore confirms server commit (!pendingSync)
                outbox.forEach { ob ->
                    if (ob.id.isNotBlank() && ob.id !in serverCommittedKeys) {
                        merged[ob.id] = ob.toPendingChatMessage(
                            senderId = currentUserId,
                            senderName = senderDisplay,
                            participantIds = activeParticipants,
                        )
                    }
                }

                // Optimistic messages bridge until outbox or server commit owns the item, and preserve explicit failures
                optimistic.forEach { opt ->
                    val key = opt.effectiveMessageId()
                    if (key.isNotBlank() && key !in serverCommittedKeys && opt.id !in serverCommittedKeys) {
                        val existing = merged[key]
                        val optFailed = !opt.sendFailedError.isNullOrBlank() || opt.deliveryStatus == "FAILED"
                        if (existing == null || optFailed) {
                            merged[key] = opt
                        }
                    }
                }

                val sorted = merged.values.sortedWith(
                    compareBy<Message> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                        .thenBy { it.id }
                )
                UiState.Success(sorted) as UiState<List<Message>>
            }
        }
    }
        .flowOn(Dispatchers.Default)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(extractRootFirestoreMessage(error, "تعذر تحميل الرسائل")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = if (cachedChatInitial != null) UiState.Success(cachedMessagesInitial) else UiState.Loading,
        )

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

    private val _forwardTargetsRequested = MutableStateFlow(false)

    fun requestForwardTargets() {
        _forwardTargetsRequested.value = true
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val allUserChats: StateFlow<List<Chat>> = _forwardTargetsRequested
        .flatMapLatest { requested ->
            if (!requested || currentUserId.isBlank()) flowOf(emptyList())
            else chatRepository.observeUserChats(currentUserId).catch { emit(emptyList()) }
        }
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
                    messageId = message.effectiveMessageId(),
                    mediaUrl = message.mediaUrl,
                    storagePath = message.storagePath,
                    base64 = message.mediaBase64,
                    chatId = message.chatId.takeIf { it.isNotBlank() } ?: chatId,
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
            chatRepository.fetchOlderMessages(
                chatId = chatId,
                beforeTimestamp = oldestCursor,
                pageSize = PAGE_SIZE,
                filterByParticipant = false,
            )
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
                val resolvedType = msg.resolvedType()
                val safeMediaBase64 = if (resolvedType == MessageType.AUDIO) null else msg.mediaBase64
                val safeDurationMs = msg.durationMs?.let { dur ->
                    if (resolvedType == MessageType.AUDIO) dur.coerceIn(0L, 120_000L) else dur.coerceIn(0L, 3_600_000L)
                }
                val res = chatRepository.sendMessage(
                    chat = targetChat,
                    senderName = senderName,
                    type = resolvedType,
                    text = msg.text,
                    mediaBase64 = safeMediaBase64,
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
                    durationMs = safeDurationMs,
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
        if (currentUserId !in chat.participantIds) return
        val undelivered = messages.filter {
            it.id.isNotBlank() &&
                !it.deleted &&
                it.senderId != currentUserId &&
                currentUserId !in it.deliveredTo &&
                it.id !in submittedDeliveredIds
        }
        if (undelivered.isEmpty()) return
        val ids = undelivered.map { it.id }
        val idSet = ids.toSet()
        submittedDeliveredIds.addAll(ids)
        viewModelScope.launch {
            try {
                val res = chatRepository.markMessagesDelivered(chat.id, undelivered)
                if (res.isFailure) {
                    submittedDeliveredIds.removeAll(idSet)
                }
            } catch (e: CancellationException) {
                submittedDeliveredIds.removeAll(idSet)
                throw e
            } catch (_: Exception) {
                submittedDeliveredIds.removeAll(idSet)
            }
        }
    }

    fun markMessagesAsRead(chat: Chat, messages: List<Message>) {
        if (currentUserId !in chat.participantIds) return
        val hasUnreadBadge = chat.unreadCountFor(currentUserId) > 0 && !clearingUnreadInFlight
        val sendReceipts = currentUserProfile.value?.readReceiptsEnabled ?: true
        val unreadMsgs = if (sendReceipts) {
            messages.filter {
                it.id.isNotBlank() &&
                    !it.deleted &&
                    currentUserId !in it.readBy &&
                    it.id !in submittedReadIds
            }
        } else {
            emptyList()
        }
        if (!hasUnreadBadge && unreadMsgs.isEmpty()) return
        val ids = unreadMsgs.map { it.id }
        val idSet = ids.toSet()
        submittedReadIds.addAll(ids)
        if (hasUnreadBadge) clearingUnreadInFlight = true
        viewModelScope.launch {
            try {
                val res = chatRepository.markChatAsRead(chat, unreadMsgs, sendReadReceipts = sendReceipts)
                if (res.isFailure) {
                    submittedReadIds.removeAll(idSet)
                }
            } catch (e: CancellationException) {
                submittedReadIds.removeAll(idSet)
                throw e
            } catch (_: Exception) {
                submittedReadIds.removeAll(idSet)
            } finally {
                clearingUnreadInFlight = false
            }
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
        preallocatedId: String? = null,
        onQueued: (Boolean) -> Unit = {},
    ) {
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        val requiresStorageUpload = !localFilePath.isNullOrBlank()
        val clientId = preallocatedId?.takeIf { it.isNotBlank() }
            ?: if (requiresStorageUpload) {
                "out_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            } else {
                "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            }
        val activeChatCached = (chatState.value as? UiState.Success)?.data
        val optimisticMessage = Message(
            id = clientId,
            messageId = clientId,
            chatId = chatId,
            senderId = currentUserId,
            senderName = senderName,
            participantIds = activeChatCached?.participantIds ?: emptyList(),
            type = type.name,
            text = text.trim().take(4000),
            mediaBase64 = mediaBase64?.takeIf { it.isNotBlank() },
            mediaUrl = mediaUrl?.takeIf { it.isNotBlank() },
            storagePath = storagePath?.takeIf { it.isNotBlank() },
            uploadStatus = if (requiresStorageUpload) OutboxStatus.QUEUED.name else null,
            deliveryStatus = "SENDING",
            thumbnailBase64 = thumbnailBase64?.takeIf { it.isNotBlank() },
            thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
            thumbnailStoragePath = thumbnailStoragePath?.takeIf { it.isNotBlank() },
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
            pollOptions = pollOptions ?: emptyList(),
            pollAnonymous = pollAnonymous ?: false,
            pollMultiChoice = pollMultiChoice ?: false,
            ephemeral = ephemeral,
            locationLat = locationLat,
            locationLng = locationLng,
            locationLabel = locationLabel,
            deliveredTo = listOf(currentUserId).filter { it.isNotBlank() },
            readBy = listOf(currentUserId).filter { it.isNotBlank() },
            createdAt = Timestamp.now(),
            pendingSync = true,
            localFilePath = localFilePath,
            localThumbnailPath = localThumbnailPath,
        )
        addOptimisticMessage(optimisticMessage)
        if (clearReplyAndDraftOnQueue) {
            _replyingTo.value = null
            themePreferencesRepository?.clearChatDraft(chatId)
        }

        val chat = resolveActiveChat()
        if (chat != null && !chat.canPost(currentUserId)) {
            removeOptimisticMessage(clientId)
            _events.emit("النشر متاح للمشرفين فقط")
            onQueued(false)
            return
        }
        val expiresAtMillis = if ((chat?.disappearAfterSeconds ?: 0L) > 0L) {
            System.currentTimeMillis() + ((chat?.disappearAfterSeconds ?: 0L) * 1000L).coerceAtLeast(60_000L)
        } else {
            null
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
            outboxIdOverride = clientId,
        )

        val outbox = queuedResult.getOrElse { err ->
            val reason = OutboxRetryClassifier.formatArabicFailureReason(err)
            markOptimisticMessageFailed(clientId, reason)
            _events.emit(reason)
            onQueued(false)
            return
        }

        // Hand off immediately only when offline (WorkManager/outbox snapshot owns the pending item).
        // When online, keep the optimistic entry until dispatch settles so a server-rejected outbox
        // write that disappears from local cache still falls back to a visible FAILED bubble.
        if (!isOnline.value && chatOutboxMessages.value.any { it.id == outbox.id }) {
            removeOptimisticMessage(clientId)
        }

        // Schedule durable WorkManager delivery before attempting fast dispatch so process death never drops the message.
        appContext?.let { ctx -> MessageOutboxScheduler.enqueueFlush(ctx, outbox.id) }
        WesalSoundPlayer.playSendCue(
            enabled = inAppSoundsEnabled.value,
            tone = notificationTone.value,
        )
        onQueued(true)

        if (!isOnline.value) {
            if (requiresStorageUpload) {
                _events.emit("تم حفظ المرفق في قائمة الانتظار وسيُرفع تلقائياً فور عودة الاتصال")
            }
            return
        }

        val dispatchTimeoutMs = if (!localFilePath.isNullOrBlank() &&
            (type == MessageType.IMAGE || type == MessageType.VIDEO || type == MessageType.AUDIO || type == MessageType.FILE)
        ) {
            180_000L
        } else {
            18_000L
        }
        val attempt = withTimeoutOrNull(dispatchTimeoutMs) {
            chatRepository.dispatchSingleOutboxItem(outbox, chat, senderName)
        }
        when {
            attempt == null -> {
                if (chatOutboxMessages.value.any { it.id == outbox.id }) {
                    removeOptimisticMessage(clientId)
                }
                _events.emit("تم حفظ الرسالة في قائمة الانتظار وستُرسل تلقائياً عند توفر الشبكة")
            }
            attempt.isFailure -> {
                val err = attempt.exceptionOrNull()
                if (err != null && err !is CancellationException) {
                    val permanentFailure = !OutboxRetryClassifier.isRetryableFailure(err) ||
                        (outbox.retryCount + 1L) >= outbox.maxRetries
                    if (permanentFailure) {
                        val reason = OutboxRetryClassifier.formatArabicFailureReason(err)
                        if (chatOutboxMessages.value.none { it.id == outbox.id }) {
                            upsertOptimisticFailedMessage(optimisticMessage, reason)
                        } else {
                            removeOptimisticMessage(clientId)
                        }
                        _events.emit(reason)
                    } else if (chatOutboxMessages.value.any { it.id == outbox.id }) {
                        removeOptimisticMessage(clientId)
                    }
                }
            }
            attempt.isSuccess -> {
                if (chatOutboxMessages.value.any { it.id == outbox.id }) {
                    removeOptimisticMessage(clientId)
                }
            }
        }
    }

    private fun addOptimisticMessage(message: Message) {
        _optimisticMessages.update { existing ->
            (existing.filterNot { it.id == message.id } + message)
        }
    }

    private fun removeOptimisticMessage(messageId: String) {
        _optimisticMessages.update { existing ->
            existing.filterNot { it.id == messageId }
        }
    }

    private fun markOptimisticMessageFailed(messageId: String, reason: String) {
        _optimisticMessages.update { existing ->
            existing.map { msg ->
                if (msg.id == messageId) {
                    msg.copy(deliveryStatus = "FAILED", sendFailedError = reason)
                } else {
                    msg
                }
            }
        }
    }

    private fun upsertOptimisticFailedMessage(fallbackMessage: Message, reason: String) {
        _optimisticMessages.update { existing ->
            var matched = false
            val updated = existing.map { msg ->
                if (msg.id == fallbackMessage.id) {
                    matched = true
                    msg.copy(deliveryStatus = "FAILED", sendFailedError = reason)
                } else {
                    msg
                }
            }
            if (matched) {
                updated
            } else {
                updated + fallbackMessage.copy(deliveryStatus = "FAILED", sendFailedError = reason)
            }
        }
    }

    fun retryMessageSend(message: Message) {
        val outboxMatch = chatOutboxMessages.value.firstOrNull { it.id == message.id }
        if (outboxMatch != null) {
            retryOutboxMessage(outboxMatch)
            return
        }
        val optimisticMatch = _optimisticMessages.value.firstOrNull { it.id == message.id } ?: return
        val cleared = optimisticMatch.copy(deliveryStatus = "SENDING", sendFailedError = null)
        addOptimisticMessage(cleared)
        viewModelScope.launch {
            enqueueAndDispatchOutbox(
                type = cleared.resolvedType(),
                text = cleared.text,
                mediaBase64 = cleared.mediaBase64,
                mediaUrl = cleared.mediaUrl,
                storagePath = cleared.storagePath,
                localFilePath = cleared.localFilePath,
                thumbnailBase64 = cleared.thumbnailBase64,
                thumbnailUrl = cleared.thumbnailUrl,
                thumbnailStoragePath = cleared.thumbnailStoragePath,
                localThumbnailPath = cleared.localThumbnailPath,
                width = cleared.width,
                height = cleared.height,
                fileName = cleared.fileName,
                mimeType = cleared.mimeType,
                fileSizeBytes = cleared.fileSizeBytes,
                durationMs = cleared.durationMs,
                waveform = cleared.waveform,
                replyToId = cleared.replyToId,
                replyPreview = cleared.replyPreview,
                forwardedFrom = cleared.forwardedFrom,
                pollQuestion = cleared.pollQuestion,
                pollOptions = cleared.pollOptions.takeIf { it.isNotEmpty() },
                pollAnonymous = cleared.pollAnonymous,
                pollMultiChoice = cleared.pollMultiChoice,
                ephemeral = cleared.ephemeral,
                locationLat = cleared.locationLat,
                locationLng = cleared.locationLng,
                locationLabel = cleared.locationLabel,
                clearReplyAndDraftOnQueue = false,
                preallocatedId = cleared.id,
            )
        }
    }

    fun dismissOrCancelPendingMessage(messageId: String) {
        val outboxMatch = chatOutboxMessages.value.firstOrNull { it.id == messageId }
        if (outboxMatch != null) {
            cancelOutboxMessage(outboxMatch.id)
            return
        }
        removeOptimisticMessage(messageId)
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
                        val reason = OutboxRetryClassifier.formatArabicFailureReason(err)
                        if (!OutboxRetryClassifier.isRetryableFailure(err) &&
                            chatOutboxMessages.value.none { it.id == item.id }
                        ) {
                            val fallbackMsg = item.toPendingChatMessage(
                                senderId = currentUserId,
                                senderName = senderName,
                                participantIds = chat?.participantIds ?: emptyList(),
                            )
                            upsertOptimisticFailedMessage(fallbackMsg, reason)
                        }
                        _events.emit(reason)
                    }
                }
            }
        }
    }

    fun cancelOutboxMessage(outboxId: String) {
        val existing = chatOutboxMessages.value.firstOrNull { it.id == outboxId }
        removeOptimisticMessage(outboxId)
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
        val cleanText = text.trim().take(4000)
        if (cleanText.isEmpty()) {
            onResult(false)
            return
        }
        val reply = _replyingTo.value
        val replyId = reply?.id?.takeIf { it.isNotBlank() }
        val replyPrev = reply?.let { buildReplyPreview(it) }
        val clientMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        val activeChatCached = (chatState.value as? UiState.Success)?.data
        addOptimisticMessage(
            Message(
                id = clientMsgId,
                messageId = clientMsgId,
                chatId = chatId,
                senderId = currentUserId,
                senderName = senderName,
                participantIds = activeChatCached?.participantIds ?: emptyList(),
                type = MessageType.TEXT.name,
                text = cleanText,
                deliveryStatus = "SENDING",
                replyToId = replyId,
                replyPreview = replyPrev,
                deliveredTo = listOf(currentUserId).filter { it.isNotBlank() },
                readBy = listOf(currentUserId).filter { it.isNotBlank() },
                createdAt = Timestamp.now(),
                pendingSync = true,
            )
        )
        _replyingTo.value = null
        themePreferencesRepository?.let { repo -> viewModelScope.launch { repo.clearChatDraft(chatId) } }
        onResult(true)
        clearTypingNow()
        viewModelScope.launch {
            enqueueAndDispatchOutbox(
                type = MessageType.TEXT,
                text = cleanText,
                replyToId = replyId,
                replyPreview = replyPrev,
                clearReplyAndDraftOnQueue = true,
                preallocatedId = clientMsgId,
                onQueued = {},
            )
        }
    }

    fun sendThreadReply(replyTo: Message, text: String, onResult: (Boolean) -> Unit = {}) {
        val cleanText = text.trim().take(4000)
        if (cleanText.isEmpty()) {
            onResult(false)
            return
        }
        val replyId = replyTo.id.takeIf { it.isNotBlank() }
        val replyPrev = buildReplyPreview(replyTo)
        val clientMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val senderName = currentUserProfile.value?.displayName ?: "مستخدم وصال"
        val activeChatCached = (chatState.value as? UiState.Success)?.data
        addOptimisticMessage(
            Message(
                id = clientMsgId,
                messageId = clientMsgId,
                chatId = chatId,
                senderId = currentUserId,
                senderName = senderName,
                participantIds = activeChatCached?.participantIds ?: emptyList(),
                type = MessageType.TEXT.name,
                text = cleanText,
                deliveryStatus = "SENDING",
                replyToId = replyId,
                replyPreview = replyPrev,
                deliveredTo = listOf(currentUserId).filter { it.isNotBlank() },
                readBy = listOf(currentUserId).filter { it.isNotBlank() },
                createdAt = Timestamp.now(),
                pendingSync = true,
            )
        )
        onResult(true)
        clearTypingNow()
        viewModelScope.launch {
            enqueueAndDispatchOutbox(
                type = MessageType.TEXT,
                text = cleanText,
                replyToId = replyId,
                replyPreview = replyPrev,
                clearReplyAndDraftOnQueue = false,
                preallocatedId = clientMsgId,
                onQueued = {},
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
            val stagedFile = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
                    if (bytes.isEmpty()) return@runCatching null
                    val dir = java.io.File(ctx.cacheDir, "voice_recordings").apply { mkdirs() }
                    java.io.File(dir, "voice_staged_${System.currentTimeMillis()}.m4a").apply {
                        writeBytes(bytes)
                    }
                }.getOrNull()
            }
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
