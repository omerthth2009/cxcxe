package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallStatus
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
import com.example.ui.theme.WesalDimens
import com.example.ui.viewmodel.ActiveCallViewModel
import kotlinx.coroutines.delay

@Composable
fun ActiveCallScreen(
    viewModel: ActiveCallViewModel,
    autoAccept: Boolean = false,
    @Suppress("UNUSED_PARAMETER") isInPipMode: Boolean = false,
    onSetVideoCallPipEligible: (Boolean) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onRequestEnterPip: () -> Unit = {},
    onCallFinished: () -> Unit,
) {
    val context = LocalContext.current
    val glass = LocalWesalColors.current

    val callState by viewModel.callState.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val connectionFailed by viewModel.connectionFailed.collectAsStateWithLifecycle()
    val audioRoute by viewModel.audioRoute.collectAsStateWithLifecycle()
    val bluetoothAvailable by viewModel.bluetoothAvailable.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMicMuted.collectAsStateWithLifecycle()
    val networkStats by viewModel.networkStats.collectAsStateWithLifecycle()

    val call = (callState as? UiState.Success)?.data
    val status = call?.resolvedStatus() ?: CallStatus.RINGING
    val isCaller = call?.callerId == viewModel.currentUserId
    val peerName = if (isCaller) {
        call.calleeName.ifBlank { "مستخدم وصال" }
    } else {
        call?.callerName?.ifBlank { "مستخدم وصال" } ?: "مكالمة صوتية"
    }

    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var showAudioRouteMenu by remember { mutableStateOf(false) }
    var didTriggerAutoAccept by remember { mutableStateOf(false) }
    var didFinishCall by remember { mutableStateOf(false) }
    var requestedCallerMic by remember { mutableStateOf(false) }
    var micPermissionDenied by remember { mutableStateOf(false) }

    val finishCallOnce: () -> Unit = {
        if (!didFinishCall) {
            didFinishCall = true
            onCallFinished()
        }
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasAudioPermission = granted ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            micPermissionDenied = !hasAudioPermission
            viewModel.refreshBluetooth()
            if (hasAudioPermission && call != null) {
                if (isCaller) {
                    viewModel.ensureMediaEngineReady(false)
                } else {
                    didTriggerAutoAccept = true
                    viewModel.acceptCall(withVideo = false)
                }
            }
        }
    )

    LaunchedEffect(Unit) {
        onSetVideoCallPipEligible(false)
    }

    LaunchedEffect(call?.id, isCaller, autoAccept, hasAudioPermission, status) {
        if (call == null) return@LaunchedEffect
        if (status == CallStatus.ENDED || status == CallStatus.DECLINED || status == CallStatus.MISSED) {
            return@LaunchedEffect
        }
        val grantedNow = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        hasAudioPermission = grantedNow
        if (!grantedNow) {
            if (isCaller && !requestedCallerMic) {
                requestedCallerMic = true
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            return@LaunchedEffect
        }

        if (isCaller) {
            viewModel.ensureMediaEngineReady(false)
        } else if (autoAccept && !didTriggerAutoAccept) {
            didTriggerAutoAccept = true
            viewModel.acceptCall(withVideo = false)
        }
    }

    LaunchedEffect(status, connectionState) {
        if (status == CallStatus.ACTIVE && connectionState == WebRtcConnectionState.CONNECTED) {
            while (true) {
                delay(1000L)
                elapsedSeconds++
                viewModel.updateElapsedSeconds(elapsedSeconds)
            }
        } else if (status == CallStatus.ENDED || status == CallStatus.DECLINED || status == CallStatus.MISSED) {
            delay(1000L)
            finishCallOnce()
        }
    }

    BackHandler {
        viewModel.endCall(
            durationSeconds = elapsedSeconds,
            wasAnswered = status == CallStatus.ACTIVE,
            isCaller = isCaller,
        )
        finishCallOnce()
    }

    val pulseTransition = rememberInfiniteTransition(label = "voiceCallRingPulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.32f,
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

    val statusText = when {
        callState is UiState.Error -> "تعذر تحميل المكالمة"
        connectionFailed -> "تعذر الاتصال — انتهت المكالمة"
        status == CallStatus.ENDED -> "انتهت المكالمة"
        status == CallStatus.DECLINED -> "تم رفض المكالمة"
        status == CallStatus.MISSED -> "مكالمة فائتة"
        status == CallStatus.RINGING && isCaller ->
            if (call.offerSdp.isNullOrBlank()) "جارٍ الاتصال…" else "جارٍ الرنين…"
        status == CallStatus.RINGING && !isCaller -> "مكالمة صوتية واردة…"
        connectionState == WebRtcConnectionState.CONNECTED -> "متصل"
        connectionState == WebRtcConnectionState.RECONNECTING -> "جارٍ إعادة الاتصال…"
        else -> "جارٍ الاتصال…"
    }

    val isTerminal = status == CallStatus.ENDED || status == CallStatus.DECLINED || status == CallStatus.MISSED

    AuroraGlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
        ) {
            if (callState is UiState.Error) {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(WesalDimens.RadiusXl),
                    containerColor = glass.glassHigh,
                    elevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                        .widthIn(max = 360.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = (callState as UiState.Error).message,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = finishCallOnce,
                            modifier = Modifier.testTag("call_error_close_button"),
                        ) {
                            Text("العودة")
                        }
                    }
                }
                return@Box
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.size(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!isTerminal) {
                        Box(
                            modifier = Modifier
                                .size(134.dp)
                                .graphicsLayer {
                                    scaleX = ringScale
                                    scaleY = ringScale
                                    alpha = if (status == CallStatus.RINGING) ringAlpha else ringAlpha * 0.45f
                                }
                                .clip(CircleShape)
                                .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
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
                        elevation = 0.dp,
                        modifier = Modifier.size(128.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            WesalAvatar(
                                name = peerName,
                                size = 110.dp,
                                isGroup = false,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                FrostedGlassSurface(
                    shape = RoundedCornerShape(WesalDimens.RadiusXl),
                    containerColor = glass.glassHigh,
                    elevation = 0.dp,
                    modifier = Modifier.widthIn(max = 360.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = peerName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isTerminal) glass.missedCallRed.copy(alpha = 0.12f)
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                )
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("call_status_badge"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = null,
                                tint = if (isTerminal) glass.missedCallRed else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isTerminal) glass.missedCallRed else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (status == CallStatus.ACTIVE &&
                            (connectionState == WebRtcConnectionState.CONNECTED || connectionState == WebRtcConnectionState.RECONNECTING || elapsedSeconds > 0L)
                        ) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = formatDurationSeconds(elapsedSeconds),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("call_duration_text"),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            NetworkQualityBadge(stats = networkStats)
                        }
                        if (micPermissionDenied && !hasAudioPermission && !isTerminal) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "يلزم منح صلاحية الميكروفون للاستمرار في المكالمة",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.missedCallRed,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                modifier = Modifier.testTag("call_retry_mic_permission_button"),
                            ) {
                                Text("منح صلاحية الميكروفون")
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val showAnswerButton = !isTerminal && !isCaller && status == CallStatus.RINGING && !didTriggerAutoAccept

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
                        if (showAnswerButton) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                IconButton(
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            hasAudioPermission = true
                                            micPermissionDenied = false
                                            didTriggerAutoAccept = true
                                            viewModel.acceptCall(withVideo = false)
                                        } else {
                                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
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
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = "رد",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = "رد",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.onlinePulse,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        } else {
                            CallActionCircle(
                                icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                label = if (isMuted) "كتم" else "الميكروفون",
                                active = isMuted,
                                enabled = !isTerminal,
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
                                    enabled = !isTerminal,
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
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(
                                onClick = {
                                    viewModel.endCall(
                                        durationSeconds = elapsedSeconds,
                                        wasAnswered = status == CallStatus.ACTIVE,
                                        isCaller = isCaller,
                                    )
                                    finishCallOnce()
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
                            Text(
                                text = if (status == CallStatus.RINGING && !isCaller) "رفض" else "إنهاء",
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
) {
    val glass = LocalWesalColors.current
    val activeColor = when (stats.quality) {
        NetworkQuality.EXCELLENT -> glass.onlinePulse
        NetworkQuality.FAIR -> Color(0xFFFFB300)
        NetworkQuality.POOR -> glass.missedCallRed
        NetworkQuality.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val inactiveBarColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun CallActionCircle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean = true,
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
            enabled = enabled,
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(
                    if (active) MaterialTheme.colorScheme.primary
                    else glass.surfaceTierInner
                )
                .border(
                    width = 0.8.dp,
                    color = if (active) Color.White.copy(alpha = 0.24f) else glass.glassBorderSubtle,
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
