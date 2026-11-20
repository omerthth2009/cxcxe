package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.media.MediaCompressor
import com.example.data.media.PlaybackState
import com.example.data.model.Message
import com.example.data.model.MessageType
import com.example.ui.theme.LocalWesalColors
import kotlin.math.abs
import kotlin.math.roundToInt

val QuickReactionEmojis = listOf("❤️", "👍", "😂", "😮", "😢", "🙏", "🔥")

val ComposerEmojiPalette = listOf(
    "❤️", "😂", "😍", "🥰", "😊", "🙌", "👍", "🔥",
    "✨", "🎉", "🙏", "👏", "💯", "🌟", "😎", "🤔",
    "😢", "😮", "🤝", "💐", "🫶", "🚀", "🎧", "📷",
)

@Composable
fun GlassDateSeparator(label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        FrostedGlassSurface(
            shape = RoundedCornerShape(18.dp),
            containerColor = LocalWesalColors.current.glassHigh,
            elevation = 3.dp,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun UnreadMessagesDivider(count: Int, modifier: Modifier = Modifier) {
    FrostedGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        elevation = 0.dp,
    ) {
        Text(
            text = if (count == 1) "رسالة واحدة غير مقروءة" else "$count رسائل غير مقروءة",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(vertical = 6.dp),
        )
    }
}

@Composable
fun PinnedMessageGlassBar(
    preview: String,
    onClick: () -> Unit,
    onUnpin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FrostedGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        containerColor = LocalWesalColors.current.glassHigh,
        elevation = 4.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(32.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            GlassIconContainer(
                icon = Icons.Rounded.PushPin,
                tint = MaterialTheme.colorScheme.primary,
                containerSize = 34.dp,
                iconSize = 18.dp,
                shape = CircleShape,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "رسالة مثبتة",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onUnpin,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "إلغاء التثبيت",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun GlassMessageBubble(
    message: Message,
    isMine: Boolean,
    isGroupChat: Boolean,
    currentUserId: String,
    selectionMode: Boolean,
    isSelected: Boolean,
    isHighlighted: Boolean,
    playbackState: PlaybackState,
    onToggleAudio: () -> Unit,
    onOpenImage: (String) -> Unit,
    onOpenFile: () -> Unit,
    onReplySwipe: () -> Unit,
    onReplyPreviewClick: () -> Unit,
    onReactionClick: (String) -> Unit,
    onLongClick: () -> Unit,
    onSelectToggle: () -> Unit,
    modifier: Modifier = Modifier,
    isChannelChat: Boolean = false,
    isAdminUser: Boolean = false,
    onOpenVideo: (Message) -> Unit = {},
    onVotePoll: (Message, Int) -> Unit = { _, _ -> },
    onClosePoll: (Message) -> Unit = {},
    onChannelPostSeen: (Message) -> Unit = {},
) {
    if (message.resolvedType() == MessageType.SYSTEM) {
        GlassDateSeparator(label = message.text, modifier = modifier)
        return
    }
    if (isChannelChat) {
        LaunchedEffect(message.id) {
            onChannelPostSeen(message)
        }
    }
    val glass = LocalWesalColors.current
    val haptic = LocalHapticFeedback.current
    var dragOffset by remember(message.id) { mutableFloatStateOf(0f) }
    val animatedOffset by animateFloatAsState(
        targetValue = dragOffset,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "swipeOffset",
    )
    var triggeredSwipeHaptic by remember(message.id) { mutableStateOf(false) }

    val shape = RoundedCornerShape(
        topStart = if (isMine) 22.dp else 8.dp,
        topEnd = if (isMine) 8.dp else 22.dp,
        bottomStart = 22.dp,
        bottomEnd = 22.dp,
    )
    val alignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart

    val bubbleModifier = if (isMine) {
        Modifier
            .shadow(
                elevation = if (isHighlighted) 12.dp else 5.dp,
                shape = shape,
                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(glass.sentBubbleStart, glass.sentBubbleEnd),
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.30f), shape)
    } else {
        Modifier
            .shadow(
                elevation = if (isHighlighted) 10.dp else 3.dp,
                shape = shape,
                ambientColor = glass.glassShadow,
                spotColor = glass.glassShadow,
            )
            .clip(shape)
            .background(glass.receivedBubble)
            .border(1.dp, glass.receivedBubbleBorder, shape)
    }

    val textColor = if (isMine) glass.sentBubbleText else MaterialTheme.colorScheme.onSurface
    val subTextColor = if (isMine) glass.sentBubbleSubtext else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelected) Modifier.background(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    RoundedCornerShape(16.dp),
                ) else Modifier
            )
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode) {
            IconButton(
                onClick = onSelectToggle,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = "تحديد",
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = !message.deleted && !selectionMode,
                    state = rememberDraggableState { delta ->
                        val next = (dragOffset + delta).coerceIn(-96f, 96f)
                        dragOffset = next
                        if (abs(next) >= 60f && !triggeredSwipeHaptic) {
                            triggeredSwipeHaptic = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragStopped = {
                        if (abs(dragOffset) >= 60f) {
                            onReplySwipe()
                        }
                        dragOffset = 0f
                        triggeredSwipeHaptic = false
                    },
                ),
            contentAlignment = alignment,
        ) {
            if (abs(animatedOffset) > 10f) {
                val replyProgress = (abs(animatedOffset) / 60f).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .align(if (isMine) Alignment.CenterStart else Alignment.CenterEnd)
                        .padding(horizontal = 12.dp)
                        .size(36.dp)
                        .graphicsLayer {
                            scaleX = 0.7f + replyProgress * 0.35f
                            scaleY = 0.7f + replyProgress * 0.35f
                            alpha = replyProgress
                        }
                        .clip(CircleShape)
                        .background(glass.glassHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(
                horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                modifier = Modifier.offset { IntOffset(animatedOffset.roundToInt(), 0) },
            ) {
                Box(
                    modifier = bubbleModifier
                        .widthIn(min = 112.dp, max = 312.dp)
                        .combinedClickable(
                            onClick = {
                                if (selectionMode) {
                                    onSelectToggle()
                                } else {
                                    when (message.resolvedType()) {
                                        MessageType.IMAGE -> message.mediaBase64?.let(onOpenImage)
                                        MessageType.VIDEO -> onOpenVideo(message)
                                        MessageType.FILE -> onOpenFile()
                                        MessageType.AUDIO -> onToggleAudio()
                                        else -> {}
                                    }
                                }
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongClick()
                            },
                        ),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        if (!message.forwardedFrom.isNullOrBlank() && !message.deleted) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(bottom = 4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Forward,
                                    contentDescription = null,
                                    tint = subTextColor,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "محوّلة من ${message.forwardedFrom}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subTextColor,
                                    fontStyle = FontStyle.Italic,
                                )
                            }
                        }

                        if (!isMine && isGroupChat) {
                            Text(
                                text = message.senderName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                        }

                        if (!message.replyPreview.isNullOrBlank() && !message.deleted) {
                            Surface(
                                color = if (isMine) Color.White.copy(alpha = 0.20f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                                    .clickable(onClick = onReplyPreviewClick),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(28.dp)
                                            .background(
                                                if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                RoundedCornerShape(2.dp),
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = message.replyPreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isMine) Color.White.copy(alpha = 0.94f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        if (message.deleted) {
                            Text(
                                text = "🚫 تم حذف هذه الرسالة",
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = subTextColor,
                            )
                        } else {
                            when (message.resolvedType()) {
                                MessageType.IMAGE -> {
                                    val bmp = remember(message.mediaBase64) {
                                        MediaCompressor.decodeBase64ToBitmap(message.mediaBase64)
                                    }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "صورة مرسلة",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(204.dp)
                                                .clip(RoundedCornerShape(16.dp)),
                                        )
                                    }
                                    if (message.text.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = message.text,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = textColor,
                                        )
                                    }
                                }

                                MessageType.AUDIO -> {
                                    val isPlayingThis =
                                        playbackState.playingMessageId == message.id && playbackState.isPlaying
                                    val progress =
                                        if (playbackState.playingMessageId == message.id) playbackState.progress else 0f
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.widthIn(min = 228.dp),
                                    ) {
                                        IconButton(
                                            onClick = onToggleAudio,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(if (isMine) Color.White.copy(alpha = 0.24f) else MaterialTheme.colorScheme.primary),
                                        ) {
                                            Icon(
                                                imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = "تشغيل الرسالة الصوتية",
                                                tint = Color.White,
                                                modifier = Modifier.size(24.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            WaveformBars(
                                                amplitudes = message.waveform ?: emptyList(),
                                                progress = progress,
                                                activeColor = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                inactiveColor = if (isMine) Color.White.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = formatDurationMillis(message.durationMs ?: 0L),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = subTextColor,
                                            )
                                        }
                                    }
                                }

                                MessageType.FILE -> {
                                    Surface(
                                        color = if (isMine) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(if (isMine) Color.White.copy(alpha = 0.24f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Description,
                                                    contentDescription = null,
                                                    tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(23.dp),
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = message.fileName ?: "مستند",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = textColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = formatFileSize(message.fileSizeBytes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = subTextColor,
                                                )
                                            }
                                        }
                                    }
                                }

                                MessageType.VIDEO -> {
                                    VideoMessageContent(
                                        message = message,
                                        isMine = isMine,
                                        onPlayClick = { onOpenVideo(message) },
                                    )
                                }

                                MessageType.POLL -> {
                                    PollMessageContent(
                                        message = message,
                                        currentUserId = currentUserId,
                                        isMine = isMine,
                                        canClosePoll = isMine || isAdminUser,
                                        onVote = { optionIdx -> onVotePoll(message, optionIdx) },
                                        onClosePoll = { onClosePoll(message) },
                                    )
                                }

                                else -> {
                                    Text(
                                        text = message.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = textColor,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (isChannelChat && !message.deleted) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = "المشاهدات",
                                    tint = subTextColor,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "${message.effectiveViewCount()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subTextColor,
                                )
                            }
                            if (message.edited && !message.deleted) {
                                Text(
                                    text = "معدّلة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subTextColor.copy(alpha = 0.92f),
                                    fontStyle = FontStyle.Italic,
                                )
                            }
                            Text(
                                text = formatTimeShort(message.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = subTextColor,
                            )
                            if (isMine && !message.deleted && !isChannelChat) {
                                val readByOther = message.readBy.size > 1
                                Icon(
                                    imageVector = if (readByOther) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                    contentDescription = if (readByOther) "تمت القراءة" else "تم الإرسال",
                                    tint = if (readByOther) glass.readCheckSky else subTextColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Reactions row
                val reactions = message.groupedReactions()
                AnimatedVisibility(
                    visible = reactions.isNotEmpty() && !message.deleted,
                    enter = scaleIn(spring()) + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                ) {
                    FlowRow(
                        modifier = Modifier.padding(top = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        reactions.forEach { (emoji, count) ->
                            val myReacted = message.reactions[currentUserId] == emoji
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (myReacted) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else glass.glassHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (myReacted) MaterialTheme.colorScheme.primary else glass.glassBorderSubtle,
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onReactionClick(emoji) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(text = emoji, fontSize = 14.sp)
                                    if (count > 1) {
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (myReacted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MessageContextOverlay(
    message: Message,
    currentUserId: String,
    isPinned: Boolean,
    isBookmarked: Boolean = false,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onEdit: () -> Unit,
    onPinToggle: () -> Unit,
    onBookmarkToggle: () -> Unit = {},
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = LocalWesalColors.current
    val isMine = message.senderId == currentUserId

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x7AEAF0FF))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 368.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!message.deleted) {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(30.dp),
                        containerColor = glass.glassHigh,
                        elevation = 14.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            QuickReactionEmojis.forEach { emoji ->
                                val selected = message.reactions[currentUserId] == emoji
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                            else Color.Transparent
                                        )
                                        .clickable { onReact(emoji) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(text = emoji, fontSize = 23.sp)
                                }
                            }
                        }
                    }
                }

                FrostedGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    containerColor = glass.glassHigh,
                    elevation = 8.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                    ) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = when {
                                message.deleted -> "🚫 رسالة محذوفة"
                                message.resolvedType() == MessageType.POLL -> "📊 ${message.pollQuestion ?: message.text}"
                                message.resolvedType() == MessageType.VIDEO -> "🎬 ${message.text.ifBlank { "مقطع فيديو" }}"
                                message.text.isNotBlank() -> message.text
                                message.resolvedType() == MessageType.IMAGE -> "📷 صورة"
                                message.resolvedType() == MessageType.AUDIO -> "🎤 رسالة صوتية"
                                message.resolvedType() == MessageType.FILE -> "📎 ${message.fileName ?: "ملف"}"
                                else -> "رسالة"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                FrostedGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    containerColor = glass.glassHigh,
                    elevation = 16.dp,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (!message.deleted) {
                            ContextMenuItem(Icons.AutoMirrored.Rounded.Reply, "رد", MaterialTheme.colorScheme.primary, onClick = onReply)
                            if (message.text.isNotBlank()) {
                                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                                ContextMenuItem(Icons.Rounded.ContentCopy, "نسخ النص", MaterialTheme.colorScheme.primary, onClick = onCopy)
                            }
                            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                            ContextMenuItem(Icons.AutoMirrored.Rounded.Forward, "إعادة توجيه", MaterialTheme.colorScheme.secondary, onClick = onForward)
                            if (isMine && message.resolvedType() == MessageType.TEXT) {
                                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                                ContextMenuItem(Icons.Rounded.Edit, "تعديل الرسالة", MaterialTheme.colorScheme.primary, onClick = onEdit)
                            }
                            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                            ContextMenuItem(
                                Icons.Rounded.PushPin,
                                if (isPinned) "إلغاء تثبيت الرسالة" else "تثبيت الرسالة",
                                MaterialTheme.colorScheme.tertiary,
                                onClick = onPinToggle,
                            )
                            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                            ContextMenuItem(
                                Icons.Rounded.Star,
                                if (isBookmarked) "إزالة التمييز بنجمة" else "تمييز الرسالة بنجمة",
                                if (isBookmarked) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFF59E0B),
                                onClick = onBookmarkToggle,
                            )
                            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                            ContextMenuItem(Icons.Rounded.CheckBox, "تحديد متعدد", MaterialTheme.colorScheme.primary, onClick = onSelect)
                        }
                        if (isMine && !message.deleted) {
                            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                            ContextMenuItem(
                                icon = Icons.Rounded.Delete,
                                label = "حذف لدى الجميع",
                                tint = MaterialTheme.colorScheme.error,
                                onClick = onDelete,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextMenuItem(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    val labelColor = if (tint == MaterialTheme.colorScheme.error) tint else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GlassIconContainer(
            icon = icon,
            tint = tint,
            containerSize = 36.dp,
            iconSize = 20.dp,
            shape = RoundedCornerShape(11.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = labelColor,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FloatingGlassComposer(
    text: String,
    onTextChange: (String) -> Unit,
    replyingTo: Message?,
    editingMessage: Message?,
    onCancelReplyOrEdit: () -> Unit,
    showEmojiDrawer: Boolean,
    onToggleEmojiDrawer: () -> Unit,
    onEmojiSelected: (String) -> Unit,
    onAttachClick: () -> Unit,
    onSendOrSaveClick: () -> Unit,
    onMicClick: () -> Unit,
) {
    val glass = LocalWesalColors.current
    val hasText = text.isNotBlank()
    val isEditing = editingMessage != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(
            visible = replyingTo != null || editingMessage != null,
            enter = expandVertically(spring()) + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            val title = if (isEditing) "تعديل الرسالة" else replyingTo?.senderName.orEmpty()
            val body = if (isEditing) editingMessage?.text.orEmpty() else replyingTo?.text?.ifBlank { "مرفق وسائط" }.orEmpty()
            FrostedGlassSurface(
                shape = RoundedCornerShape(18.dp),
                containerColor = glass.glassHigh,
                elevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .height(34.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onCancelReplyOrEdit, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "إلغاء", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FrostedGlassSurface(
                shape = RoundedCornerShape(26.dp),
                containerColor = glass.glassHigh,
                elevation = 8.dp,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 52.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    IconButton(
                        onClick = onToggleEmojiDrawer,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("emoji_drawer_button"),
                    ) {
                        Icon(
                            imageVector = if (showEmojiDrawer) Icons.Rounded.Keyboard else Icons.Rounded.Mood,
                            contentDescription = "الرموز التعبيرية",
                            tint = if (showEmojiDrawer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (text.isEmpty()) {
                            Text(
                                text = stringResource(id = R.string.type_message_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            )
                        }
                        BasicTextField(
                            value = text,
                            onValueChange = onTextChange,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("message_text_input"),
                        )
                    }

                    if (!isEditing) {
                        IconButton(
                            onClick = onAttachClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("attach_media_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = "إرفاق صورة أو ملف",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(23.dp),
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(52.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(glass.sentBubbleStart, glass.sentBubbleEnd),
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(
                    onClick = { if (hasText || isEditing) onSendOrSaveClick() else onMicClick() },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(if (hasText || isEditing) "send_message_button" else "record_voice_button"),
                ) {
                    AnimatedContent(
                        targetState = hasText || isEditing,
                        label = "MicOrSend",
                        transitionSpec = {
                            ContentTransform(fadeIn(spring()), fadeOut(spring()))
                        },
                    ) { sendMode ->
                        Icon(
                            imageVector = when {
                                isEditing -> Icons.Rounded.Done
                                sendMode -> Icons.AutoMirrored.Rounded.Send
                                else -> Icons.Rounded.Mic
                            },
                            contentDescription = when {
                                isEditing -> "حفظ التعديل"
                                sendMode -> "إرسال"
                                else -> "تسجيل صوتي"
                            },
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showEmojiDrawer,
            enter = expandVertically(spring()) + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            FrostedGlassSurface(
                shape = RoundedCornerShape(24.dp),
                containerColor = glass.glassHigh,
                elevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = 8,
                ) {
                    ComposerEmojiPalette.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable { onEmojiSelected(emoji) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = emoji, fontSize = 23.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlassRecordingBar(
    durationMs: Long,
    amplitudes: List<Long>,
    onCancel: () -> Unit,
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
                onClick = onCancel,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("cancel_recording_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "إلغاء التسجيل",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = formatDurationMillis(durationMs),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold,
            )
            WaveformBars(
                amplitudes = amplitudes,
                progress = 1f,
                activeColor = MaterialTheme.colorScheme.primary,
                inactiveColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                modifier = Modifier.weight(1f),
            )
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
