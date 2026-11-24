package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.media.PlaybackState
import com.example.data.media.RecordedVoiceNote
import com.example.ui.theme.LocalWesalColors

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
    FrostedGlassSurface(
        shape = RoundedCornerShape(28.dp),
        containerColor = glass.glassHigh,
        elevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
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
                    .size(48.dp)
                    .testTag("cancel_recording_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "إلغاء التسجيل",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    text = formatDurationMillis(durationMs),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isPaused) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "/ ${formatDurationMillis(maxDurationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            WaveformBars(
                amplitudes = amplitudes,
                progress = (durationMs.toFloat() / maxDurationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
                activeColor = MaterialTheme.colorScheme.primary,
                inactiveColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                isPlaying = !isPaused,
                modifier = Modifier.weight(1f),
            )
            if (onTogglePauseResume != null) {
                IconButton(
                    onClick = onTogglePauseResume,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f))
                        .testTag("pause_resume_recording_button"),
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (isPaused) "استئناف التسجيل" else "إيقاف مؤقت للتسجيل",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            if (onPreview != null) {
                IconButton(
                    onClick = onPreview,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .testTag("preview_recording_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = "معاينة التسجيل قبل الإرسال",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            IconButton(
                onClick = onSend,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(glass.sentBubbleStart, glass.sentBubbleEnd)))
                    .testTag("send_recording_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "إرسال التسجيل",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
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
    FrostedGlassSurface(
        shape = RoundedCornerShape(28.dp),
        containerColor = glass.glassHigh,
        elevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onDiscard,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("discard_voice_preview_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "حذف المعاينة",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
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
                    inactiveColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    isPlaying = isPlaying,
                )
                Text(
                    text = "معاينة • ${formatDurationMillis(recording.durationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onSend,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(glass.sentBubbleStart, glass.sentBubbleEnd)))
                    .testTag("send_voice_preview_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "إرسال الرسالة الصوتية",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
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
    FrostedGlassSurface(
        shape = RoundedCornerShape(18.dp),
        containerColor = glass.glassHigh,
        elevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .then(if (onOpenChat != null) Modifier.clickable(onClick = onOpenChat) else Modifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playbackState.isPlaying) "إيقاف مؤقت" else "تشغيل",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playbackState.title.ifBlank { "رسالة صوتية" },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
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
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onCycleSpeed),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = playbackState.speedLabel(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            IconButton(onClick = onStop, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "إغلاق المشغل",
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
