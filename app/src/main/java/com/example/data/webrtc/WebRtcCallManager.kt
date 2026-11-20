package com.example.data.webrtc

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import kotlin.coroutines.resume

enum class AudioRoute(val labelAr: String) {
    EARPIECE("سماعة الأذن"),
    SPEAKER("مكبر الصوت"),
    BLUETOOTH("بلوتوث"),
}

enum class WebRtcConnectionState(val labelAr: String) {
    IDLE("في الانتظار"),
    CONNECTING("جارٍ الاتصال…"),
    CONNECTED("متصل"),
    RECONNECTING("جارٍ إعادة الاتصال…"),
    ENDED("انتهت المكالمة"),
}

class WebRtcCallManager(
    private val context: Context,
    private val isVideoCall: Boolean,
    private val onLocalIceCandidate: (IceCandidate) -> Unit,
) {
    val eglBase: EglBase = EglBase.create()

    private val _connectionState = MutableStateFlow(WebRtcConnectionState.IDLE)
    val connectionState: StateFlow<WebRtcConnectionState> = _connectionState.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _audioRoute = MutableStateFlow(
        if (isVideoCall) AudioRoute.SPEAKER else AudioRoute.EARPIECE
    )
    val audioRoute: StateFlow<AudioRoute> = _audioRoute.asStateFlow()

    private val _bluetoothAvailable = MutableStateFlow(false)
    val bluetoothAvailable: StateFlow<Boolean> = _bluetoothAvailable.asStateFlow()

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var previousAudioMode: Int = audioManager.mode
    private var previousSpeakerState: Boolean = false

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var disposed = false

    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private var remoteDescriptionSet = false

    fun initialize() {
        if (disposed || factory != null) return
        configureCommunicationAudio()
        refreshBluetoothAvailability()

        try {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
            val pcFactory = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
            factory = pcFactory

            val iceServers = listOf(
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            )
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            }

            val pc = pcFactory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
                override fun onSignalingChange(state: PeerConnection.SignalingState?) {}

                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                    when (state) {
                        PeerConnection.IceConnectionState.CHECKING ->
                            _connectionState.value = WebRtcConnectionState.CONNECTING
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED ->
                            _connectionState.value = WebRtcConnectionState.CONNECTED
                        PeerConnection.IceConnectionState.DISCONNECTED ->
                            _connectionState.value = WebRtcConnectionState.RECONNECTING
                        PeerConnection.IceConnectionState.FAILED,
                        PeerConnection.IceConnectionState.CLOSED ->
                            if (!disposed) _connectionState.value = WebRtcConnectionState.ENDED
                        else -> {}
                    }
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) {}
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}

                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null && !disposed) {
                        onLocalIceCandidate(candidate)
                    }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
                override fun onAddStream(stream: MediaStream?) {
                    val vTrack = stream?.videoTracks?.firstOrNull()
                    if (vTrack != null) _remoteVideoTrack.value = vTrack
                }

                override fun onRemoveStream(stream: MediaStream?) {}
                override fun onDataChannel(channel: DataChannel?) {}
                override fun onRenegotiationNeeded() {}

                override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                    val track = receiver?.track()
                    if (track is VideoTrack) {
                        _remoteVideoTrack.value = track
                    }
                }

                override fun onTrack(transceiver: RtpTransceiver?) {
                    val track = transceiver?.receiver?.track()
                    if (track is VideoTrack) {
                        _remoteVideoTrack.value = track
                    }
                }
            }) ?: return

            peerConnection = pc

            if (hasPermission(Manifest.permission.RECORD_AUDIO)) {
                val audioConstraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                }
                val aSrc = pcFactory.createAudioSource(audioConstraints)
                audioSource = aSrc
                val aTrack = pcFactory.createAudioTrack("WESAL_AUDIO_0", aSrc)
                aTrack.setEnabled(true)
                localAudioTrack = aTrack
                pc.addTrack(aTrack, listOf("WESAL_STREAM"))
            }

            if (isVideoCall && hasPermission(Manifest.permission.CAMERA)) {
                val enumerator = Camera2Enumerator(context)
                val deviceName = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
                    ?: enumerator.deviceNames.firstOrNull()
                if (deviceName != null) {
                    val capturer = enumerator.createCapturer(deviceName, null)
                    if (capturer != null) {
                        videoCapturer = capturer
                        val texHelper = SurfaceTextureHelper.create("WesalCaptureThread", eglBase.eglBaseContext)
                        surfaceTextureHelper = texHelper
                        val vSrc = pcFactory.createVideoSource(capturer.isScreencast)
                        videoSource = vSrc
                        capturer.initialize(texHelper, context.applicationContext, vSrc.capturerObserver)
                        capturer.startCapture(640, 480, 24)
                        val vTrack = pcFactory.createVideoTrack("WESAL_VIDEO_0", vSrc)
                        vTrack.setEnabled(true)
                        _localVideoTrack.value = vTrack
                        pc.addTrack(vTrack, listOf("WESAL_STREAM"))
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e("WebRtcCallManager", "Initialization warning: ${t.message}")
        }
    }

    suspend fun createOfferSdp(): String? {
        val pc = peerConnection ?: return null
        _connectionState.value = WebRtcConnectionState.CONNECTING
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoCall) "true" else "false"))
        }
        val offer = suspendCancellableCoroutine<SessionDescription?> { cont ->
            pc.createOffer(object : SimpleSdpObserver() {
                override fun onCreateSuccess(sdp: SessionDescription?) {
                    if (cont.isActive) cont.resume(sdp)
                }

                override fun onCreateFailure(error: String?) {
                    if (cont.isActive) cont.resume(null)
                }
            }, constraints)
        } ?: return null

        val setOk = suspendCancellableCoroutine<Boolean> { cont ->
            pc.setLocalDescription(object : SimpleSdpObserver() {
                override fun onSetSuccess() {
                    if (cont.isActive) cont.resume(true)
                }

                override fun onSetFailure(error: String?) {
                    if (cont.isActive) cont.resume(false)
                }
            }, offer)
        }
        return if (setOk) offer.description else null
    }

    suspend fun acceptOfferAndCreateAnswer(offerSdp: String): String? {
        val pc = peerConnection ?: return null
        _connectionState.value = WebRtcConnectionState.CONNECTING
        val remoteSet = applyRemoteDescriptionInternal(SessionDescription(SessionDescription.Type.OFFER, offerSdp))
        if (!remoteSet) return null

        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoCall) "true" else "false"))
        }
        val answer = suspendCancellableCoroutine<SessionDescription?> { cont ->
            pc.createAnswer(object : SimpleSdpObserver() {
                override fun onCreateSuccess(sdp: SessionDescription?) {
                    if (cont.isActive) cont.resume(sdp)
                }

                override fun onCreateFailure(error: String?) {
                    if (cont.isActive) cont.resume(null)
                }
            }, constraints)
        } ?: return null

        val localSet = suspendCancellableCoroutine<Boolean> { cont ->
            pc.setLocalDescription(object : SimpleSdpObserver() {
                override fun onSetSuccess() {
                    if (cont.isActive) cont.resume(true)
                }

                override fun onSetFailure(error: String?) {
                    if (cont.isActive) cont.resume(false)
                }
            }, answer)
        }
        return if (localSet) answer.description else null
    }

    suspend fun applyRemoteAnswer(answerSdp: String) {
        if (remoteDescriptionSet) return
        applyRemoteDescriptionInternal(SessionDescription(SessionDescription.Type.ANSWER, answerSdp))
    }

    private suspend fun applyRemoteDescriptionInternal(sdp: SessionDescription): Boolean {
        val pc = peerConnection ?: return false
        val ok = suspendCancellableCoroutine<Boolean> { cont ->
            pc.setRemoteDescription(object : SimpleSdpObserver() {
                override fun onSetSuccess() {
                    if (cont.isActive) cont.resume(true)
                }

                override fun onSetFailure(error: String?) {
                    if (cont.isActive) cont.resume(false)
                }
            }, sdp)
        }
        if (ok) {
            remoteDescriptionSet = true
            pendingRemoteCandidates.forEach { pc.addIceCandidate(it) }
            pendingRemoteCandidates.clear()
        }
        return ok
    }

    fun addRemoteIceCandidate(candidate: IceCandidate) {
        val pc = peerConnection
        if (pc != null && remoteDescriptionSet) {
            pc.addIceCandidate(candidate)
        } else {
            pendingRemoteCandidates.add(candidate)
        }
    }

    fun setMicMuted(muted: Boolean) {
        runCatching { localAudioTrack?.setEnabled(!muted) }
    }

    fun setLocalVideoEnabled(enabled: Boolean) {
        runCatching { _localVideoTrack.value?.setEnabled(enabled) }
    }

    fun switchCamera() {
        runCatching { videoCapturer?.switchCamera(null) }
    }

    fun refreshBluetoothAvailability() {
        val btConnected = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.availableCommunicationDevices.any {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.isBluetoothScoAvailableOffCall
            }
        }.getOrDefault(false)
        _bluetoothAvailable.value = btConnected
    }

    fun selectAudioRoute(route: AudioRoute) {
        _audioRoute.value = route
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = when (route) {
                    AudioRoute.SPEAKER -> AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    AudioRoute.BLUETOOTH -> AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                    AudioRoute.EARPIECE -> AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val match = audioManager.availableCommunicationDevices.firstOrNull {
                    it.type == targetType ||
                        (route == AudioRoute.BLUETOOTH && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
                }
                if (match != null) {
                    audioManager.setCommunicationDevice(match)
                } else if (route == AudioRoute.SPEAKER) {
                    audioManager.clearCommunicationDevice()
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = true
                }
            } else {
                @Suppress("DEPRECATION")
                when (route) {
                    AudioRoute.SPEAKER -> {
                        audioManager.stopBluetoothSco()
                        audioManager.isBluetoothScoOn = false
                        audioManager.isSpeakerphoneOn = true
                    }
                    AudioRoute.BLUETOOTH -> {
                        audioManager.isSpeakerphoneOn = false
                        audioManager.startBluetoothSco()
                        audioManager.isBluetoothScoOn = true
                    }
                    AudioRoute.EARPIECE -> {
                        audioManager.stopBluetoothSco()
                        audioManager.isBluetoothScoOn = false
                        audioManager.isSpeakerphoneOn = false
                    }
                }
            }
        }
    }

    private fun configureCommunicationAudio() {
        runCatching {
            previousAudioMode = audioManager.mode
            @Suppress("DEPRECATION")
            previousSpeakerState = audioManager.isSpeakerphoneOn
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            selectAudioRoute(if (isVideoCall) AudioRoute.SPEAKER else AudioRoute.EARPIECE)
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun dispose() {
        if (disposed) return
        disposed = true
        _connectionState.value = WebRtcConnectionState.ENDED
        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null
        runCatching { _localVideoTrack.value?.dispose() }
        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { videoSource?.dispose() }
        videoSource = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null
        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null
        runCatching { factory?.dispose() }
        factory = null
        runCatching { eglBase.release() }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                audioManager.stopBluetoothSco()
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = previousSpeakerState
            }
            audioManager.mode = previousAudioMode
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }
}
