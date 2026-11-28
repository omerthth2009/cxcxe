package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.media.PlaybackState
import com.example.data.media.RecordedVoiceNote
import com.example.ui.theme.LocalWesalColors
import com.example.ui.theme.WesalDimens

@Composable
fun GlassRecordingBar(
    durationMs: Long,
    amplitudes: List<Long>,
    onCancel: () -> Unit,
    onSend: () -> Unit,
    onPreview: (() -> Unit)? = null,
    isPaused: Boolean = false,
    maxDurationMs: Long = 120_000L,
    onTogglePauseResume: (() -> Unit)? = null,
) {
    val glass = LocalWesalColors.current
    val nativeSafe = isWesalNativeGpuSafe()
    val hasSky = LocalWesalSky.current != null
    val sendInteraction = remember { MutableInteractionSource() }
    val liveIntensity = ((amplitudes.lastOrNull() ?: 24L).toFloat() / 100f).coerceIn(0.15f, 1f)
    val pulseTransition = rememberInfiniteTransition(label = "recDotPulse")
    val recDotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "recDotAlpha",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wesalBackdropBlur(radius = 18, enabled = nativeSafe && hasSky)
            .background(
                if (nativeSafe && hasSky) glass.canvasSecondary.copy(alpha = 0.78f) else glass.canvasSecondary
            ),
    ) {
        HorizontalDivider(
            thickness = WesalDimens.DividerThickness,
            color = glass.glassBorderHighlight,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .size(WesalDimens.TouchMin)
                    .testTag("cancel_recording_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "إلغاء التسجيل",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(WesalDimens.IconLg),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WesalRiveVoicePulse(
                    isRecording = !isPaused,
                    isPlaying = false,
                    intensity = if (isPaused) 0.15f else liveIntensity,
                    size = 24.dp,
                )
                Column(horizontalAlignment = Alignment.Start) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .graphicsLayer { alpha = if (isPaused) 0.35f else recDotAlpha }
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error),
                        )
                        Text(
                            text = formatDurationMillis(durationMs),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isPaused) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "/ ${formatDurationMillis(maxDurationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            WaveformBars(
                amplitudes = amplitudes,
                progress = (durationMs.toFloat() / maxDurationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
                activeColor = MaterialTheme.colorScheme.primary,
                inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                isPlaying = !isPaused,
                height = 24.dp,
                maxBarHeightDp = 22f,
                modifier = Modifier.weight(1f),
            )
            if (onTogglePauseResume != null) {
                IconButton(
                    onClick = onTogglePauseResume,
                    modifier = Modifier
                        .size(WesalDimens.TouchMin)
                        .testTag("pause_resume_recording_button"),
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (isPaused) "استئناف التسجيل" else "إيقاف مؤقت للتسجيل",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(WesalDimens.IconLg),
                    )
                }
            }
            if (onPreview != null) {
                IconButton(
                    onClick = onPreview,
                    modifier = Modifier
                        .size(WesalDimens.TouchMin)
                        .testTag("preview_recording_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = "معاينة التسجيل قبل الإرسال",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(WesalDimens.IconLg),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(WesalDimens.TouchMin)
                    .wesalPressScale(sendInteraction, pressedScale = 0.90f)
                    .testTag("send_recording_button")
                    .clickable(
                        interactionSource = sendInteraction,
                        indication = null,
                        onClick = onSend,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(4.dp, CircleShape, clip = false, ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                            )
                        )
                        .border(0.7.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "إرسال التسجيل",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun GlassVoicePreviewBar(
    recording: RecordedVoiceNote,
    isPlaying: Boolean,
    progress: Float,
    onTogglePlay: () -> Unit,
    onDiscard: () -> Unit,
    onSend: () -> Unit,
) {
    val glass = LocalWesalColors.current
    val nativeSafe = isWesalNativeGpuSafe()
    val hasSky = LocalWesalSky.current != null
    val sendInteraction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wesalBackdropBlur(radius = 18, enabled = nativeSafe && hasSky)
            .background(
                if (nativeSafe && hasSky) glass.canvasSecondary.copy(alpha = 0.78f) else glass.canvasSecondary
            ),
    ) {
        HorizontalDivider(
            thickness = WesalDimens.DividerThickness,
            color = glass.glassBorderHighlight,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(
                onClick = onDiscard,
                modifier = Modifier
                    .size(WesalDimens.TouchMin)
                    .testTag("discard_voice_preview_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "حذف المعاينة",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(WesalDimens.IconLg),
                )
            }
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier
                    .size(WesalDimens.TouchMin)
                    .testTag("play_voice_preview_button"),
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "إيقاف المعاينة" else "استماع للمعاينة",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                WaveformBars(
                    amplitudes = recording.waveform,
                    progress = progress,
                    activeColor = MaterialTheme.colorScheme.primary,
                    inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                    isPlaying = isPlaying,
                    height = 22.dp,
                    maxBarHeightDp = 20f,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WesalRiveVoicePulse(
                        isRecording = false,
                        isPlaying = isPlaying,
                        intensity = if (isPlaying) 0.78f else 0.22f,
                        size = 18.dp,
                    )
                    Text(
                        text = "معاينة • ${formatDurationMillis(recording.durationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(WesalDimens.TouchMin)
                    .wesalPressScale(sendInteraction, pressedScale = 0.90f)
                    .testTag("send_voice_preview_button")
                    .clickable(
                        interactionSource = sendInteraction,
                        indication = null,
                        onClick = onSend,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(4.dp, CircleShape, clip = false, ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                            )
                        )
                        .border(0.7.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "إرسال الرسالة الصوتية",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun MiniVoicePlayerBanner(
    playbackState: PlaybackState,
    onTogglePlay: () -> Unit,
    onCycleSpeed: () -> Unit,
    onStop: () -> Unit,
    onOpenChat: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val glass = LocalWesalColors.current
    val nativeSafe = isWesalNativeGpuSafe()
    val hasSky = LocalWesalSky.current != null
    val animProgress by animateFloatAsState(
        targetValue = playbackState.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "miniPlayerProgress",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .wesalLiquidGlassLens(blurRadius = 18, enabled = nativeSafe && hasSky)
            .background(
                if (nativeSafe && hasSky) glass.canvasSecondary.copy(alpha = 0.74f) else glass.canvasSecondary
            )
            .then(if (onOpenChat != null) Modifier.clickable(onClick = onOpenChat) else Modifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(WesalDimens.TouchMin)) {
                Icon(
                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playbackState.isPlaying) "إيقاف مؤقت" else "تشغيل",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            WesalRiveVoicePulse(
                isRecording = false,
                isPlaying = playbackState.isPlaying,
                intensity = if (playbackState.isPlaying) 0.85f else 0.25f,
                size = 24.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playbackState.title.ifBlank { "رسالة صوتية" },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${formatDurationMillis(playbackState.positionMs)} / ${formatDurationMillis(playbackState.durationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = WesalDimens.TouchMin, minHeight = WesalDimens.TouchMin)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCycleSpeed),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = glass.surfaceTierInner,
                    modifier = Modifier.border(WesalDimens.HairlineWidth, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                ) {
                    Text(
                        text = playbackState.speedLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            IconButton(onClick = onStop, modifier = Modifier.size(WesalDimens.TouchMin)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "إغلاق المشغل",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animProgress)
                    .height(2.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                        )
                    ),
            )
        }
    }
}

