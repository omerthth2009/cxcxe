package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.extractRootFirestoreMessage
import com.example.data.model.CallPeerSignal
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.DirectoryUser
import com.example.data.model.PrivateUser
import com.example.data.model.UiState
import com.example.data.notifications.WesalNotificationHelper
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.CallRepository
import com.example.data.repository.ChatRepository
import com.example.data.webrtc.AudioRoute
import com.example.data.webrtc.CallNetworkStats
import com.example.data.webrtc.IceServerRepository
import com.example.data.webrtc.WebRtcCallManager
import com.example.data.webrtc.WebRtcConnectionState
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.VideoTrack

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
                    val isMissed = st.isMissedOrRejected()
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

    val missedCallsCount: StateFlow<Int> = callsState
        .map { state ->
            (state as? UiState.Success)?.data?.count { call ->
                call.calleeId == currentUserId && call.resolvedStatus() == CallStatus.MISSED
            } ?: 0
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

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
    private val iceServerRepository: IceServerRepository = IceServerRepository.getInstance(),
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

    private val _isLocalVideoEnabled = MutableStateFlow(false)
    val isLocalVideoEnabled: StateFlow<Boolean> = _isLocalVideoEnabled.asStateFlow()

    private val _connectionFailed = MutableStateFlow(false)
    val connectionFailed: StateFlow<Boolean> = _connectionFailed.asStateFlow()

    private val _isTurnRelayActive = MutableStateFlow(false)
    val isTurnRelayActive: StateFlow<Boolean> = _isTurnRelayActive.asStateFlow()

    private val _iceRelayNotice = MutableStateFlow<String?>(null)
    val iceRelayNotice: StateFlow<String?> = _iceRelayNotice.asStateFlow()

    private var webRtcManager: WebRtcCallManager? = null
    private var mediaInitJob: Job? = null
    private var offerStarted = false
    private var remoteAnswerApplied = false
    private var answerStarted = false
    private var pendingAcceptCall = false
    private var pendingAcceptWithVideo = false
    private var endRequested = false
    private var connectedElapsedSeconds = 0L
    private var iceObserverJob: Job? = null
    private var iceTtlRefreshJob: Job? = null
    private var ringingTimeoutJob: Job? = null
    private var connectionTimeoutJob: Job? = null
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

                if (callStatus.isTerminal()) {
                    WesalNotificationHelper.cancelCallNotification(appContext, callId)
                    releaseCallResources()
                    _connectionState.value = WebRtcConnectionState.ENDED
                    return@collect
                }

                if (callStatus == CallStatus.ACTIVE || callStatus == CallStatus.CONNECTING) {
                    ringingTimeoutJob?.cancel()
                    ringingTimeoutJob = null
                    startConnectionTimeoutIfNeeded()
                } else if (isCaller && (callStatus == CallStatus.RINGING || callStatus == CallStatus.INITIATING) && ringingTimeoutJob == null) {
                    ringingTimeoutJob = viewModelScope.launch {
                        delay(45_000L)
                        val latest = (callState.value as? UiState.Success)?.data
                        val latestStatus = latest?.resolvedStatus()
                        if (latestStatus == CallStatus.RINGING || latestStatus == CallStatus.INITIATING) {
                            releaseCallResources()
                            callRepository.markCallMissed(callId)
                        }
                    }
                }

                if (record.groupCall) {
                    if (!isCaller && pendingAcceptCall && !groupJoinRequested && currentUserId !in record.activeParticipantIds) {
                        groupJoinRequested = true
                        callRepository.joinGroupCall(callId, record.activeParticipantIds)
                    }
                } else {
                    if (isCaller &&
                        !offerStarted &&
                        webRtcManager != null &&
                        record.offerSdp.isNullOrBlank() &&
                        callStatus.isOngoing()
                    ) {
                        offerStarted = true
                        val sdp = webRtcManager?.createOfferSdp()
                        if (!sdp.isNullOrBlank()) {
                            callRepository.publishOfferSdp(callId, sdp)
                        } else {
                            handleWebRtcConnectionFailure(
                                wasAnswered = callStatus == CallStatus.ACTIVE || callStatus == CallStatus.CONNECTING,
                                isCaller = true,
                            )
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

    private fun startConnectionTimeoutIfNeeded() {
        if (connectionTimeoutJob != null || _connectionState.value == WebRtcConnectionState.CONNECTED) return
        connectionTimeoutJob = viewModelScope.launch {
            delay(25_000L)
            val stateNow = _connectionState.value
            val latest = (callState.value as? UiState.Success)?.data
            val latestStatus = latest?.resolvedStatus()
            if ((latestStatus == CallStatus.ACTIVE || latestStatus == CallStatus.CONNECTING || latestStatus == CallStatus.ACCEPTED) &&
                stateNow != WebRtcConnectionState.CONNECTED &&
                stateNow != WebRtcConnectionState.ENDED
            ) {
                handleWebRtcConnectionFailure(
                    wasAnswered = latestStatus == CallStatus.ACTIVE,
                    isCaller = latest.callerId == currentUserId,
                )
            }
        }
    }

    private fun handleWebRtcConnectionFailure(wasAnswered: Boolean, isCaller: Boolean) {
        if (endRequested) return
        _connectionFailed.value = true
        if (!_isTurnRelayActive.value && _iceRelayNotice.value.isNullOrBlank()) {
            _iceRelayNotice.value = "فشل الاتصال لعدم توفر خادم التتابع TURN على هذه الشبكة"
        }
        endCall(
            durationSeconds = connectedElapsedSeconds,
            wasAnswered = wasAnswered,
            isCaller = isCaller,
            failed = !wasAnswered,
        )
    }

    private fun releaseCallResources() {
        mediaInitJob?.cancel()
        mediaInitJob = null
        ringingTimeoutJob?.cancel()
        ringingTimeoutJob = null
        connectionTimeoutJob?.cancel()
        connectionTimeoutJob = null
        iceObserverJob?.cancel()
        iceObserverJob = null
        iceTtlRefreshJob?.cancel()
        iceTtlRefreshJob = null
        statsPollingJob?.cancel()
        statsPollingJob = null
        groupMeshSyncJob?.cancel()
        groupMeshSyncJob = null
        webRtcManager?.dispose()
        webRtcManager = null
    }

    fun updateElapsedSeconds(seconds: Long) {
        connectedElapsedSeconds = seconds.coerceAtLeast(0L)
    }

    fun ensureMediaEngineReady(isVideoCall: Boolean) {
        startMediaEngineInitIfNeeded(isVideoCall)
    }

    private fun startMediaEngineInitIfNeeded(requestedVideo: Boolean): Job? {
        if (endRequested) return null
        val existingRecord = (callState.value as? UiState.Success)?.data
        if (existingRecord?.resolvedStatus()?.isTerminal() == true) return null
        if (webRtcManager != null) {
            webRtcManager?.refreshBluetoothAvailability()
            return null
        }
        val activeJob = mediaInitJob
        if (activeJob != null && activeJob.isActive) {
            return activeJob
        }

        val job = viewModelScope.launch {
            val iceResult = iceServerRepository.fetchIceServersForCall(callId)
            _isTurnRelayActive.value = iceResult.hasTurnRelay
            _iceRelayNotice.value = if (iceResult.hasTurnRelay) {
                null
            } else {
                iceResult.failureReason ?: "تعذر تهيئة خادم التتابع TURN؛ الاتصال يعتمد على STUN فقط"
            }
            if (endRequested || webRtcManager != null) return@launch
            val record = (callState.value as? UiState.Success)?.data
            if (record?.resolvedStatus()?.isTerminal() == true) return@launch

            val isVideo = requestedVideo || (record?.resolvedCallType() == CallType.VIDEO)
            val manager = WebRtcCallManager(
                context = appContext,
                isVideoCall = isVideo,
                iceServerSpecs = iceResult.specs,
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
            if (endRequested) {
                manager.dispose()
                return@launch
            }
            if (_isMicMuted.value) {
                manager.setMicMuted(true)
            }
            val requestedRoute = _audioRoute.value
            if (requestedRoute != AudioRoute.EARPIECE) {
                manager.selectAudioRoute(requestedRoute)
            }
            webRtcManager = manager
            _isLocalVideoEnabled.value = isVideo

            viewModelScope.launch {
                manager.connectionState.collect { st ->
                    _connectionState.value = st
                    if (st == WebRtcConnectionState.CONNECTED) {
                        connectionTimeoutJob?.cancel()
                        connectionTimeoutJob = null
                        val latest = (callState.value as? UiState.Success)?.data
                        val latestSt = latest?.resolvedStatus()
                        if (!endRequested &&
                            latestSt != null &&
                            latestSt != CallStatus.ACTIVE &&
                            latestSt.isOngoing() &&
                            (latest.groupCall || (latestSt != CallStatus.INITIATING && latestSt != CallStatus.RINGING))
                        ) {
                            callRepository.markCallActive(callId)
                        }
                    }
                }
            }
            viewModelScope.launch {
                manager.iceFailed.collect { failed ->
                    if (failed) {
                        val latest = (callState.value as? UiState.Success)?.data
                        handleWebRtcConnectionFailure(
                            wasAnswered = latest?.resolvedStatus() == CallStatus.ACTIVE,
                            isCaller = latest?.callerId == currentUserId,
                        )
                    }
                }
            }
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

            if (iceResult.hasTurnRelay && iceResult.ttlSeconds > 0L) {
                scheduleIceCredentialRefresh(manager, iceResult.ttlSeconds)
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

            val latestRecord = (callState.value as? UiState.Success)?.data ?: record
            if (latestRecord?.groupCall == true) {
                startGroupMeshSync(manager)
            } else if (latestRecord != null) {
                val latestStatus = latestRecord.resolvedStatus()
                if (latestRecord.callerId == currentUserId &&
                    !offerStarted &&
                    latestRecord.offerSdp.isNullOrBlank() &&
                    latestStatus.isOngoing()
                ) {
                    offerStarted = true
                    viewModelScope.launch {
                        val sdp = manager.createOfferSdp()
                        if (!sdp.isNullOrBlank()) {
                            callRepository.publishOfferSdp(callId, sdp)
                        } else {
                            handleWebRtcConnectionFailure(
                                wasAnswered = latestStatus == CallStatus.ACTIVE || latestStatus == CallStatus.CONNECTING,
                                isCaller = true,
                            )
                        }
                    }
                } else if (latestRecord.callerId != currentUserId &&
                    pendingAcceptCall &&
                    !answerStarted &&
                    !latestRecord.offerSdp.isNullOrBlank()
                ) {
                    viewModelScope.launch {
                        performCalleeAccept(latestRecord.offerSdp, isVideo && pendingAcceptWithVideo)
                    }
                }
                if (latestRecord.callerId == currentUserId &&
                    !remoteAnswerApplied &&
                    !latestRecord.answerSdp.isNullOrBlank()
                ) {
                    remoteAnswerApplied = true
                    manager.applyRemoteAnswer(latestRecord.answerSdp)
                }
            }
        }
        mediaInitJob = job
        return job
    }

    private fun scheduleIceCredentialRefresh(manager: WebRtcCallManager, ttlSeconds: Long) {
        iceTtlRefreshJob?.cancel()
        val refreshDelayMs = (ttlSeconds * 800L).coerceAtLeast(30_000L)
        iceTtlRefreshJob = viewModelScope.launch {
            delay(refreshDelayMs)
            if (endRequested || webRtcManager !== manager) return@launch
            val latest = (callState.value as? UiState.Success)?.data
            if (latest?.resolvedStatus()?.isTerminal() == true) {
                return@launch
            }
            val refreshed = iceServerRepository.fetchIceServersForCall(callId)
            if (endRequested || webRtcManager !== manager) return@launch
            if (refreshed.hasTurnRelay) {
                _isTurnRelayActive.value = true
                _iceRelayNotice.value = null
                manager.updateIceConfiguration(refreshed.specs)
                if (refreshed.ttlSeconds > 0L) {
                    scheduleIceCredentialRefresh(manager, refreshed.ttlSeconds)
                }
            } else {
                _isTurnRelayActive.value = false
                _iceRelayNotice.value = refreshed.failureReason
                    ?: "انتهت صلاحية بيانات خادم TURN وتعذر تجديدها"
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
                    if (record.resolvedStatus().isTerminal()) return@collect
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
        if (answerStarted || endRequested) return
        answerStarted = true
        startMediaEngineInitIfNeeded(withVideo)?.join()
        val manager = webRtcManager
        if (manager == null || endRequested) {
            answerStarted = false
            return
        }
        val answerSdp = manager.acceptOfferAndCreateAnswer(offerSdp)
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
        _audioRoute.value = route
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
        failed: Boolean = false,
    ) {
        if (endRequested) return
        endRequested = true
        WesalNotificationHelper.cancelCallNotification(appContext, callId)
        val record = (callState.value as? UiState.Success)?.data
        val currentStatus = record?.resolvedStatus()
        releaseCallResources()
        _connectionState.value = WebRtcConnectionState.ENDED
        if (currentStatus?.isTerminal() == true) {
            return
        }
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
                    failed && !wasAnswered -> CallStatus.FAILED
                    wasAnswered -> CallStatus.ENDED
                    isCaller -> CallStatus.CANCELLED
                    else -> CallStatus.REJECTED
                }
                callRepository.transitionCallStatus(callId, targetStatus, durationSeconds)
            }
        }
    }

    override fun onCleared() {
        releaseCallResources()
        super.onCleared()
    }
}
