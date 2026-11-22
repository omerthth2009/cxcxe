package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.UiState
import com.example.data.webrtc.AudioRoute
import com.example.data.webrtc.CallNetworkStats
import com.example.data.webrtc.NetworkQuality
import com.example.data.webrtc.WebRtcConnectionState
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.WesalAvatar
import com.example.ui.components.formatDurationSeconds
import com.example.ui.theme.LocalWesalColors
import com.example.ui.viewmodel.ActiveCallViewModel
import kotlinx.coroutines.delay
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

@Composable
fun ActiveCallScreen(
    viewModel: ActiveCallViewModel,
    autoAccept: Boolean = false,
    isInPipMode: Boolean = false,
    onSetVideoCallPipEligible: (Boolean) -> Unit = {},
    onRequestEnterPip: () -> Unit = {},
    onCallFinished: () -> Unit,
) {
    val context = LocalContext.current
    val glass = LocalWesalColors.current

    val callState by viewModel.callState.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val localVideoTrack by viewModel.localVideoTrack.collectAsStateWithLifecycle()
    val remoteVideoTrack by viewModel.remoteVideoTrack.collectAsStateWithLifecycle()
    val audioRoute by viewModel.audioRoute.collectAsStateWithLifecycle()
    val bluetoothAvailable by viewModel.bluetoothAvailable.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMicMuted.collectAsStateWithLifecycle()
    val isLocalVideoEnabled by viewModel.isLocalVideoEnabled.collectAsStateWithLifecycle()
    val networkStats by viewModel.networkStats.collectAsStateWithLifecycle()
    val groupRemoteVideoTracks by viewModel.groupRemoteVideoTracks.collectAsStateWithLifecycle()
    val groupPeerStates by viewModel.groupPeerStates.collectAsStateWithLifecycle()
    val directoryMap by viewModel.directoryMap.collectAsStateWithLifecycle()

    val call = (callState as? UiState.Success)?.data
    val isVideoCall = call?.resolvedCallType() == CallType.VIDEO
    val isGroupCall = call?.groupCall == true
    val status = call?.resolvedStatus() ?: CallStatus.RINGING
    val isCaller = call?.callerId == viewModel.currentUserId
    val hasJoinedGroup = !isGroupCall || (viewModel.currentUserId in (call?.activeParticipantIds ?: emptyList()))
    val activeOtherParticipants = remember(call?.activeParticipantIds, viewModel.currentUserId) {
        (call?.activeParticipantIds ?: emptyList()).filter { it != viewModel.currentUserId }
    }
    val peerName = if (isGroupCall) {
        call?.chatTitle?.ifBlank { call.calleeName } ?: "مكالمة جماعية"
    } else if (isCaller) {
        call?.calleeName ?: "مكالمة"
    } else {
        call?.callerName ?: "مكالمة"
    }

    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var splitVideoLayout by remember { mutableStateOf(false) }
    var showAudioRouteMenu by remember { mutableStateOf(false) }
    var didTriggerAutoAccept by remember { mutableStateOf(false) }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { result ->
            hasAudioPermission = result[Manifest.permission.RECORD_AUDIO] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            hasCameraPermission = result[Manifest.permission.CAMERA] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            viewModel.refreshBluetooth()
            if (hasAudioPermission && call != null) {
                if (!isCaller && autoAccept && !didTriggerAutoAccept) {
                    didTriggerAutoAccept = true
                    viewModel.acceptCall(withVideo = isVideoCall && hasCameraPermission)
                } else {
                    viewModel.ensureMediaEngineReady(isVideoCall && hasCameraPermission)
                }
            }
        }
    )

    LaunchedEffect(call?.id, isVideoCall) {
        if (call == null) return@LaunchedEffect
        val reqPerms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (isVideoCall) add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        val missing = reqPerms.any {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing) {
            permissionsLauncher.launch(reqPerms.toTypedArray())
        } else {
            hasAudioPermission = true
            hasCameraPermission = !isVideoCall ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (!isCaller && autoAccept && !didTriggerAutoAccept) {
                didTriggerAutoAccept = true
                viewModel.acceptCall(withVideo = isVideoCall && hasCameraPermission)
            } else {
                viewModel.ensureMediaEngineReady(isVideoCall && hasCameraPermission)
            }
        }
    }

    LaunchedEffect(isVideoCall, status) {
        onSetVideoCallPipEligible(isVideoCall && status == CallStatus.ACTIVE)
    }

    LaunchedEffect(status) {
        if (status == CallStatus.ACTIVE) {
            while (true) {
                delay(1000L)
                elapsedSeconds++
            }
        } else if (status == CallStatus.ENDED || status == CallStatus.DECLINED || status == CallStatus.MISSED) {
            onSetVideoCallPipEligible(false)
            delay(900L)
            onCallFinished()
        }
    }

    BackHandler {
        onSetVideoCallPipEligible(false)
        viewModel.endCall(
            durationSeconds = elapsedSeconds,
            wasAnswered = status == CallStatus.ACTIVE,
            isCaller = isCaller,
        )
        onCallFinished()
    }

    val pulseTransition = rememberInfiniteTransition(label = "callRingPulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ringScale",
    )
    val ringAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ringAlpha",
    )

    val connectionBadgeText = when {
        status == CallStatus.ENDED -> "انتهت المكالمة"
        status == CallStatus.DECLINED -> "تم رفض المكالمة"
        status == CallStatus.MISSED -> "مكالمة فائتة"
        status == CallStatus.RINGING -> if (isCaller) "جارٍ الرنين…" else if (isGroupCall) "مكالمة جماعية واردة…" else "مكالمة واردة…"
        isGroupCall -> "${call?.activeParticipantIds?.size ?: 1} مشارك • ${formatDurationSeconds(elapsedSeconds)}"
        connectionState == WebRtcConnectionState.CONNECTED -> formatDurationSeconds(elapsedSeconds)
        connectionState == WebRtcConnectionState.RECONNECTING -> "إعادة الاتصال… • ${formatDurationSeconds(elapsedSeconds)}"
        else -> "جارٍ التوصيل… • ${formatDurationSeconds(elapsedSeconds)}"
    }

    val eglCtx = viewModel.eglContext

    if (isInPipMode) {
        val primaryRemoteTrack = if (isGroupCall) {
            groupRemoteVideoTracks.values.firstOrNull()
        } else {
            remoteVideoTrack
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A1411)),
            contentAlignment = Alignment.Center,
        ) {
            when {
                eglCtx != null && primaryRemoteTrack != null -> {
                    WebRtcVideoSurface(
                        videoTrack = primaryRemoteTrack,
                        eglContext = eglCtx,
                        isMirror = false,
                        isZOrderMediaOverlay = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                eglCtx != null && localVideoTrack != null && isLocalVideoEnabled && hasCameraPermission -> {
                    WebRtcVideoSurface(
                        videoTrack = localVideoTrack,
                        eglContext = eglCtx,
                        isMirror = true,
                        isZOrderMediaOverlay = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> {
                    VideoPeerPlaceholder(peerName = peerName, subtitle = connectionBadgeText)
                }
            }
        }
        return
    }

    AuroraGlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
        ) {
            // VIDEO CALL CANVAS (Group Grid OR Full-screen Remote + Corner PiP OR 50/50 Split)
            if (isVideoCall && (status == CallStatus.ACTIVE || (isCaller && isLocalVideoEnabled))) {
                if (isGroupCall && status == CallStatus.ACTIVE && eglCtx != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A1411))
                            .padding(top = 84.dp, bottom = 128.dp, start = 12.dp, end = 12.dp),
                    ) {
                        if (activeOtherParticipants.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                VideoPeerPlaceholder(
                                    peerName = peerName,
                                    subtitle = "بانتظار انضمام بقية الأعضاء…",
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 156.dp),
                                contentPadding = PaddingValues(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(activeOtherParticipants, key = { it }) { peerUid ->
                                    val peerTrack = groupRemoteVideoTracks[peerUid]
                                    val peerLabel = directoryMap[peerUid]?.displayName
                                        ?.ifBlank { directoryMap[peerUid]?.username }
                                        ?: "مشارك"
                                    val peerConnState = groupPeerStates[peerUid] ?: WebRtcConnectionState.CONNECTING
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.78f)
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(Color(0xFF13221D))
                                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (peerTrack != null) {
                                            WebRtcVideoSurface(
                                                videoTrack = peerTrack,
                                                eglContext = eglCtx,
                                                isMirror = false,
                                                isZOrderMediaOverlay = false,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            VideoPeerPlaceholder(
                                                peerName = peerLabel,
                                                subtitle = peerConnState.labelAr,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(8.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color.Black.copy(alpha = 0.56f))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = peerLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (peerTrack != null && peerConnState != WebRtcConnectionState.CONNECTED) {
                                                Text(
                                                    text = "• ${peerConnState.labelAr}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.78f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (localVideoTrack != null && isLocalVideoEnabled && hasCameraPermission) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                                    .size(width = 104.dp, height = 148.dp)
                                    .shadow(12.dp, RoundedCornerShape(18.dp))
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(2.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(18.dp)),
                            ) {
                                WebRtcVideoSurface(
                                    videoTrack = localVideoTrack,
                                    eglContext = eglCtx,
                                    isMirror = true,
                                    isZOrderMediaOverlay = true,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                } else if (splitVideoLayout && eglCtx != null && !isGroupCall) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A1411)),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (remoteVideoTrack != null) {
                                WebRtcVideoSurface(
                                    videoTrack = remoteVideoTrack,
                                    eglContext = eglCtx,
                                    isMirror = false,
                                    isZOrderMediaOverlay = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                VideoPeerPlaceholder(peerName = peerName, subtitle = connectionBadgeText)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .border(1.dp, Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (localVideoTrack != null && isLocalVideoEnabled && hasCameraPermission) {
                                WebRtcVideoSurface(
                                    videoTrack = localVideoTrack,
                                    eglContext = eglCtx,
                                    isMirror = true,
                                    isZOrderMediaOverlay = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                VideoPeerPlaceholder(peerName = "أنت", subtitle = "الكاميرا متوقفة")
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A1411)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (eglCtx != null && remoteVideoTrack != null && !isGroupCall) {
                            WebRtcVideoSurface(
                                videoTrack = remoteVideoTrack,
                                eglContext = eglCtx,
                                isMirror = false,
                                isZOrderMediaOverlay = false,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (eglCtx != null && localVideoTrack != null && isLocalVideoEnabled && status == CallStatus.RINGING) {
                            WebRtcVideoSurface(
                                videoTrack = localVideoTrack,
                                eglContext = eglCtx,
                                isMirror = true,
                                isZOrderMediaOverlay = false,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            VideoPeerPlaceholder(peerName = peerName, subtitle = connectionBadgeText)
                        }

                        // Corner PiP local camera preview during active call
                        if (status == CallStatus.ACTIVE && eglCtx != null && localVideoTrack != null && isLocalVideoEnabled && hasCameraPermission) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 112.dp, end = 16.dp)
                                    .size(width = 116.dp, height = 164.dp)
                                    .shadow(12.dp, RoundedCornerShape(20.dp))
                                    .clip(RoundedCornerShape(20.dp))
                                    .border(2.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(20.dp)),
                            ) {
                                WebRtcVideoSurface(
                                    videoTrack = localVideoTrack,
                                    eglContext = eglCtx,
                                    isMirror = true,
                                    isZOrderMediaOverlay = true,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }

            // VOICE CALL / INCOMING CALL HERO AVATAR & HEADER
            if (!isVideoCall || status != CallStatus.ACTIVE) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp, start = 24.dp, end = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.size(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (status == CallStatus.RINGING || status == CallStatus.ACTIVE) {
                            Box(
                                modifier = Modifier
                                    .size(134.dp)
                                    .graphicsLayer {
                                        scaleX = ringScale
                                        scaleY = ringScale
                                        alpha = if (status == CallStatus.RINGING) ringAlpha else ringAlpha * 0.45f
                                    }
                                    .clip(CircleShape)
                                    .border(2.5.dp, glass.emeraldGlow, CircleShape)
                                    .background(glass.emeraldGlow.copy(alpha = 0.16f))
                            )
                            Box(
                                modifier = Modifier
                                    .size(152.dp)
                                    .graphicsLayer {
                                        val outerScale = 0.96f + (ringScale - 1f) * 0.65f
                                        scaleX = outerScale
                                        scaleY = outerScale
                                        alpha = if (status == CallStatus.RINGING) ringAlpha * 0.55f else 0.14f
                                    }
                                    .clip(CircleShape)
                                    .border(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), CircleShape)
                            )
                        }
                        FrostedGlassSurface(
                            shape = CircleShape,
                            containerColor = glass.glassHigh,
                            elevation = 14.dp,
                            modifier = Modifier.size(128.dp),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                WesalAvatar(
                                    name = peerName,
                                    size = 110.dp,
                                    isGroup = isGroupCall,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    FrostedGlassSurface(
                        shape = RoundedCornerShape(26.dp),
                        containerColor = glass.glassHigh,
                        elevation = 10.dp,
                        modifier = Modifier.widthIn(max = 360.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = peerName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                    .padding(horizontal = 14.dp, vertical = 5.dp),
                            ) {
                                Icon(
                                    imageVector = when {
                                        isGroupCall -> Icons.Rounded.Group
                                        isVideoCall -> Icons.Rounded.Videocam
                                        else -> Icons.Rounded.Call
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = when {
                                        isGroupCall && isVideoCall -> "مرئية جماعية • $connectionBadgeText"
                                        isGroupCall -> "صوتية جماعية • $connectionBadgeText"
                                        isVideoCall -> "مكالمة مرئية • $connectionBadgeText"
                                        else -> "مكالمة صوتية • $connectionBadgeText"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            if (status == CallStatus.ACTIVE) {
                                Spacer(modifier = Modifier.height(8.dp))
                                NetworkQualityBadge(
                                    stats = networkStats,
                                    darkSurface = false,
                                )
                            }
                        }
                    }

                    if (isGroupCall && activeOtherParticipants.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) {
                            items(activeOtherParticipants, key = { it }) { peerUid ->
                                val participantName = directoryMap[peerUid]?.displayName
                                    ?.ifBlank { directoryMap[peerUid]?.username }
                                    ?: "مشارك"
                                val peerConn = groupPeerStates[peerUid] ?: WebRtcConnectionState.CONNECTING
                                FrostedGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = glass.glassMedium,
                                    elevation = 4.dp,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        WesalAvatar(name = participantName, size = 34.dp)
                                        Column {
                                            Text(
                                                text = participantName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = peerConn.labelAr,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Active Video Floating Top Pill with Network Telemetry + PiP + Split Layout Toggle
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        containerColor = Color.Black.copy(alpha = 0.48f),
                        elevation = 0.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(peerName, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(connectionBadgeText, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                            NetworkQualityBadge(
                                stats = networkStats,
                                darkSurface = true,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            IconButton(
                                onClick = onRequestEnterPip,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.48f))
                                    .testTag("enter_pip_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = "صورة داخل صورة",
                                    tint = Color.White,
                                )
                            }
                        }
                        if (!isGroupCall) {
                            IconButton(
                                onClick = { splitVideoLayout = !splitVideoLayout },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (splitVideoLayout) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.48f))
                                    .testTag("toggle_split_video_button"),
                            ) {
                                Icon(Icons.Rounded.Splitscreen, contentDescription = "تبديل تقسيم الشاشة", tint = Color.White)
                            }
                        }
                    }
                }
            }

            // BOTTOM CONTROLS DOCK
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val showAnswerJoin = status != CallStatus.ENDED &&
                    status != CallStatus.DECLINED &&
                    status != CallStatus.MISSED &&
                    ((isGroupCall && !hasJoinedGroup) || (!isGroupCall && status == CallStatus.RINGING && !isCaller))

                // Secondary option for incoming Video call: Answer with audio only
                if (showAnswerJoin && isVideoCall) {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        containerColor = glass.glassHigh,
                        elevation = 6.dp,
                        onClick = {
                            if (isGroupCall) viewModel.joinGroupCall(withVideo = false)
                            else viewModel.acceptCall(withVideo = false)
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isGroupCall) "انضمام صوتي فقط" else "رد صوتي فقط",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                FrostedGlassSurface(
                    shape = RoundedCornerShape(32.dp),
                    containerColor = glass.glassHigh,
                    elevation = 16.dp,
                    modifier = Modifier
                        .widthIn(max = 500.dp)
                        .fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showAnswerJoin) {
                            // Incoming 1-to-1 Answer OR Group Call Join button
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                IconButton(
                                    onClick = {
                                        if (isGroupCall) {
                                            viewModel.joinGroupCall(withVideo = isVideoCall && hasCameraPermission)
                                        } else {
                                            viewModel.acceptCall(withVideo = isVideoCall && hasCameraPermission)
                                        }
                                    },
                                    modifier = Modifier
                                        .size(64.dp)
                                        .shadow(8.dp, CircleShape, ambientColor = glass.onlinePulse.copy(alpha = 0.45f))
                                        .clip(CircleShape)
                                        .background(glass.onlinePulse)
                                        .testTag("accept_call_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isVideoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                        contentDescription = if (isGroupCall) "انضمام" else "رد",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = if (isGroupCall) "انضمام" else "رد",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.onlinePulse,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        } else {
                            // Active / Outgoing Call Controls
                            CallActionCircle(
                                icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                label = if (isMuted) "كتم" else "الميكروفون",
                                active = isMuted,
                                onClick = { viewModel.toggleMute() },
                                modifier = Modifier.testTag("call_mute_button"),
                            )

                            Box {
                                val audioIcon = when (audioRoute) {
                                    AudioRoute.SPEAKER -> Icons.Rounded.VolumeUp
                                    AudioRoute.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                                    AudioRoute.EARPIECE -> Icons.Rounded.Hearing
                                }
                                CallActionCircle(
                                    icon = audioIcon,
                                    label = audioRoute.labelAr,
                                    active = audioRoute != AudioRoute.EARPIECE,
                                    onClick = {
                                        viewModel.refreshBluetooth()
                                        if (bluetoothAvailable) {
                                            showAudioRouteMenu = true
                                        } else {
                                            val next = if (audioRoute == AudioRoute.SPEAKER) AudioRoute.EARPIECE else AudioRoute.SPEAKER
                                            viewModel.selectAudioRoute(next)
                                        }
                                    },
                                    modifier = Modifier.testTag("call_audio_route_button"),
                                )
                                DropdownMenu(
                                    expanded = showAudioRouteMenu,
                                    onDismissRequest = { showAudioRouteMenu = false },
                                    containerColor = glass.glassHigh,
                                ) {
                                    AudioRoute.entries.forEach { route ->
                                        if (route == AudioRoute.BLUETOOTH && !bluetoothAvailable) return@forEach
                                        DropdownMenuItem(
                                            text = { Text(route.labelAr, fontWeight = if (audioRoute == route) FontWeight.Bold else FontWeight.Normal) },
                                            leadingIcon = {
                                                Icon(
                                                    when (route) {
                                                        AudioRoute.SPEAKER -> Icons.Rounded.VolumeUp
                                                        AudioRoute.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                                                        AudioRoute.EARPIECE -> Icons.Rounded.Hearing
                                                    },
                                                    contentDescription = null,
                                                    tint = if (audioRoute == route) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            },
                                            onClick = {
                                                showAudioRouteMenu = false
                                                viewModel.selectAudioRoute(route)
                                            },
                                        )
                                    }
                                }
                            }

                            if (isVideoCall) {
                                CallActionCircle(
                                    icon = if (isLocalVideoEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                    label = if (isLocalVideoEnabled) "الكاميرا" else "مغلقة",
                                    active = !isLocalVideoEnabled,
                                    onClick = { viewModel.toggleLocalVideo() },
                                    modifier = Modifier.testTag("call_toggle_video_button"),
                                )
                                CallActionCircle(
                                    icon = Icons.Rounded.Cameraswitch,
                                    label = "تبديل",
                                    active = false,
                                    onClick = { viewModel.switchCamera() },
                                    modifier = Modifier.testTag("call_switch_camera_button"),
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(
                                onClick = {
                                    onSetVideoCallPipEligible(false)
                                    viewModel.endCall(
                                        durationSeconds = elapsedSeconds,
                                        wasAnswered = status == CallStatus.ACTIVE,
                                        isCaller = isCaller,
                                    )
                                    onCallFinished()
                                },
                                modifier = Modifier
                                    .size(64.dp)
                                    .shadow(10.dp, CircleShape, ambientColor = glass.missedCallRed.copy(alpha = 0.45f))
                                    .clip(CircleShape)
                                    .background(glass.missedCallRed)
                                    .testTag("end_call_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CallEnd,
                                    contentDescription = "إنهاء المكالمة",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            val endLabel = when {
                                isGroupCall && isCaller -> "إنهاء للجميع"
                                isGroupCall -> "مغادرة"
                                status == CallStatus.RINGING && !isCaller -> "رفض"
                                else -> "إنهاء"
                            }
                            Text(
                                text = endLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.missedCallRed,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkQualityBadge(
    stats: CallNetworkStats,
    darkSurface: Boolean,
) {
    val glass = LocalWesalColors.current
    val activeColor = when (stats.quality) {
        NetworkQuality.EXCELLENT -> glass.onlinePulse
        NetworkQuality.FAIR -> Color(0xFFFFB300)
        NetworkQuality.POOR -> glass.missedCallRed
        NetworkQuality.UNKNOWN -> if (darkSurface) Color.White.copy(alpha = 0.55f) else MaterialTheme.colorScheme.onSurfaceVariant
    }
    val inactiveBarColor = if (darkSurface) {
        Color.White.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
    }
    val textColor = if (darkSurface) {
        Color.White.copy(alpha = 0.9f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val summary = buildString {
        append(stats.quality.labelAr)
        stats.rttMs?.let { append(" • $it ms") }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.testTag("call_network_quality_badge"),
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            listOf(6.dp, 10.dp, 14.dp).forEachIndexed { index, barHeight ->
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(if (index < stats.quality.bars) activeColor else inactiveBarColor),
                )
            }
        }
        Text(
            text = summary,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun VideoPeerPlaceholder(peerName: String, subtitle: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        WesalAvatar(name = peerName, size = 92.dp)
        Text(peerName, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
    }
}

@Composable
private fun CallActionCircle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalWesalColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(54.dp)
                .then(
                    if (active) {
                        Modifier.shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = glass.emeraldGlow.copy(alpha = 0.45f),
                            spotColor = glass.emeraldGlow.copy(alpha = 0.45f),
                        )
                    } else Modifier
                )
                .clip(CircleShape)
                .background(
                    if (active) Brush.linearGradient(listOf(glass.sentBubbleStart, glass.sentBubbleEnd))
                    else Brush.linearGradient(listOf(glass.surfaceTierInner, glass.glassMedium))
                )
                .border(
                    width = 1.dp,
                    color = if (active) Color.White.copy(alpha = 0.28f) else glass.glassBorderSubtle,
                    shape = CircleShape,
                ),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color.White else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(25.dp),
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun WebRtcVideoSurface(
    videoTrack: VideoTrack?,
    eglContext: EglBase.Context,
    isMirror: Boolean,
    isZOrderMediaOverlay: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val renderer = remember(eglContext, isZOrderMediaOverlay) {
        SurfaceViewRenderer(context).apply {
            init(eglContext, null)
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setEnableHardwareScaler(true)
            setMirror(isMirror)
            setZOrderMediaOverlay(isZOrderMediaOverlay)
        }
    }

    LaunchedEffect(isMirror) {
        renderer.setMirror(isMirror)
    }

    DisposableEffect(videoTrack, renderer) {
        videoTrack?.addSink(renderer)
        onDispose {
            runCatching { videoTrack?.removeSink(renderer) }
        }
    }

    DisposableEffect(renderer) {
        onDispose {
            runCatching { renderer.release() }
        }
    }

    AndroidView(
        factory = { renderer },
        modifier = modifier,
    )
}
