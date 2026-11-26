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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.MessageTranslationUiState
import com.example.data.model.MessageType
import com.example.data.model.VoiceTranscriptUiState
import com.example.ui.theme.LocalWesalColors
import kotlin.math.abs
import kotlin.math.roundToInt

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.ui.platform.LocalContext
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.media.ChatMediaManager

val QuickReactionEmojis = listOf("❤️", "👍", "😂", "😮", "😢", "🙏")
val ExtraReactionEmojis = listOf("🔥", "👏", "🎉", "💯", "🤝", "🥰", "🤔", "🚀")

val ComposerEmojiPalette = listOf(
    "❤️", "😂", "😍", "🥰", "😊", "🙌", "👍", "🔥",
    "✨", "🎉", "🙏", "👏", "💯", "🌟", "😎", "🤔",
    "😢", "😮", "🤝", "💐", "🫶", "🚀", "🎧", "📷",
)

@Composable
fun GlassDateSeparator(label: String, modifier: Modifier = Modifier) {
    val glass = LocalWesalColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = glass.glassHigh.copy(alpha = if (glass.isDark) 0.84f else 0.90f),
            border = BorderStroke(0.75.dp, glass.glassBorderSubtle.copy(alpha = 0.45f)),
            shadowElevation = 2.dp,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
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
    onOpenImage: (String) -> Unit = {},
    onOpenImageMessage: (Message) -> Unit = { msg -> msg.mediaBase64?.let(onOpenImage) },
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
    replyCount: Int = 0,
    onOpenThread: () -> Unit = {},
    onViewEditHistory: () -> Unit = {},
    onSeekAudio: (Float) -> Unit = {},
    onCycleAudioSpeed: () -> Unit = {},
    onDownloadAudio: () -> Unit = {},
    onRevealEphemeral: (Message) -> Unit = {},
    onOpenLocation: (Double, Double, String) -> Unit = { _, _, _ -> },
    translationState: MessageTranslationUiState? = null,
    onChangeTranslationLang: (String) -> Unit = {},
    onCopyTranslation: (String) -> Unit = {},
    onDismissTranslation: () -> Unit = {},
    voiceTranscriptState: VoiceTranscriptUiState? = null,
    aiOptInEnabled: Boolean = false,
    onTranscribeAudio: (() -> Unit)? = null,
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

    val primaryCorner = glass.bubbleStyle.primaryCornerDp.dp
    val tailCorner = glass.bubbleStyle.tailCornerDp.dp
    val shape = RoundedCornerShape(
        topStart = if (isMine) primaryCorner else tailCorner,
        topEnd = if (isMine) tailCorner else primaryCorner,
        bottomStart = primaryCorner,
        bottomEnd = primaryCorner,
    )
    val alignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart
    val isImportant = message.important && !message.deleted
    val goldAccent = Color(0xFFF59E0B)

    val bubbleModifier = if (isMine) {
        Modifier
            .shadow(
                elevation = if (isHighlighted || isImportant) 12.dp else 7.dp,
                shape = shape,
                ambientColor = if (isImportant) goldAccent.copy(alpha = 0.45f) else glass.emeraldGlow.copy(alpha = 0.36f),
                spotColor = if (isImportant) goldAccent.copy(alpha = 0.45f) else glass.emeraldGlow.copy(alpha = 0.36f),
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(glass.sentBubbleStart, glass.sentBubbleEnd),
                )
            )
            .border(
                width = if (isImportant) 1.6.dp else 1.dp,
                brush = Brush.verticalGradient(
                    colors = if (isImportant) {
                        listOf(goldAccent, goldAccent.copy(alpha = 0.7f))
                    } else {
                        listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.14f))
                    }
                ),
                shape = shape,
            )
    } else {
        Modifier
            .shadow(
                elevation = if (isHighlighted || isImportant) 10.dp else 5.dp,
                shape = shape,
                ambientColor = if (isImportant) goldAccent.copy(alpha = 0.38f) else glass.glassShadow,
                spotColor = if (isImportant) goldAccent.copy(alpha = 0.38f) else glass.glassShadow,
            )
            .clip(shape)
            .background(glass.receivedBubble)
            .border(
                width = if (isImportant) 1.6.dp else 1.dp,
                brush = Brush.verticalGradient(
                    colors = if (isImportant) {
                        listOf(goldAccent, goldAccent.copy(alpha = 0.7f))
                    } else {
                        listOf(glass.glassBorderHighlight, glass.receivedBubbleBorder)
                    }
                ),
                shape = shape,
            )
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
                val resolvedMsgType = message.resolvedType()
                val isEphemeralMedia = message.ephemeral &&
                    resolvedMsgType in listOf(MessageType.IMAGE, MessageType.VIDEO, MessageType.AUDIO)
                val isEphemeralConsumedByMe = isEphemeralMedia && !isMine && (currentUserId in message.revealedBy)

                val isMediaFrame = (resolvedMsgType == MessageType.IMAGE || resolvedMsgType == MessageType.VIDEO) &&
                    !message.deleted &&
                    !(isEphemeralMedia && !isMine)
                val innerTextPad = if (isMediaFrame) Modifier.padding(horizontal = 9.dp) else Modifier

                Box(
                    modifier = bubbleModifier
                        .widthIn(min = 112.dp, max = 312.dp)
                        .combinedClickable(
                            onClick = {
                                if (selectionMode) {
                                    onSelectToggle()
                                } else if (!message.deleted) {
                                    if (isEphemeralConsumedByMe) {
                                        return@combinedClickable
                                    }
                                    if (isEphemeralMedia && !isMine) {
                                        onRevealEphemeral(message)
                                    }
                                    when (resolvedMsgType) {
                                        MessageType.IMAGE -> if (message.hasRenderableMedia()) onOpenImageMessage(message)
                                        MessageType.VIDEO -> onOpenVideo(message)
                                        MessageType.FILE -> onOpenFile()
                                        MessageType.AUDIO -> onToggleAudio()
                                        MessageType.LOCATION -> {
                                            val lat = message.locationLat
                                            val lng = message.locationLng
                                            if (lat != null && lng != null) {
                                                onOpenLocation(lat, lng, message.locationLabel ?: message.text)
                                            }
                                        }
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
                    Column(
                        modifier = Modifier.padding(
                            horizontal = if (isMediaFrame) 5.dp else 14.dp,
                            vertical = if (isMediaFrame) 5.dp else 10.dp,
                        ),
                    ) {
                        if (!message.forwardedFrom.isNullOrBlank() && !message.deleted) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = innerTextPad.padding(bottom = 4.dp),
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
                                modifier = innerTextPad,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                        }

                        if (!message.replyPreview.isNullOrBlank() && !message.deleted) {
                            Surface(
                                color = if (isMine) Color.White.copy(alpha = 0.18f) else glass.surfaceTierInner,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    0.7.dp,
                                    if (isMine) Color.White.copy(alpha = 0.22f) else glass.glassBorderSubtle,
                                ),
                                modifier = innerTextPad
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
                        } else if (isEphemeralMedia && !isMine) {
                            if (isEphemeralConsumedByMe) {
                                Surface(
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VisibilityOff,
                                            contentDescription = null,
                                            tint = subTextColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "تمت مشاهدة الوسائط المؤقتة لمرة واحدة",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontStyle = FontStyle.Italic,
                                            color = subTextColor,
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "✨ وسائط للعرض لمرة واحدة",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = when (resolvedMsgType) {
                                                    MessageType.IMAGE -> "انقر لعرض الصورة مرة واحدة"
                                                    MessageType.VIDEO -> "انقر لتشغيل الفيديو مرة واحدة"
                                                    MessageType.AUDIO -> "انقر للاستماع للرسالة الصوتية مرة واحدة"
                                                    else -> "انقر للعرض"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = textColor,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            if (isEphemeralMedia && isMine) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = innerTextPad.padding(bottom = 6.dp),
                                ) {
                                    Text(
                                        text = "✨ وسائط مؤقتة (عرض لمرة واحدة)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            when (message.resolvedType()) {
                                MessageType.IMAGE -> {
                                    val bubbleContext = LocalContext.current
                                        val thumbOrUrl = message.thumbnailUrl?.takeIf { it.isNotBlank() }
                                            ?: message.mediaUrl?.takeIf { it.isNotBlank() }
                                        val storageForImage = if (!message.thumbnailUrl.isNullOrBlank() && !message.thumbnailStoragePath.isNullOrBlank()) {
                                            message.thumbnailStoragePath
                                        } else {
                                            message.storagePath
                                        }
                                        val legacyBmp = remember(thumbOrUrl, message.mediaBase64) {
                                            if (thumbOrUrl == null) MediaCompressor.decodeBase64ToBitmap(message.mediaBase64) else null
                                        }
                                        val ratio = message.resolvedAspectRatio(defaultRatio = 4f / 3f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(ratio)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(Color(0xFF0B1220))
                                                .border(
                                                    1.dp,
                                                    Color.White.copy(alpha = 0.22f),
                                                    RoundedCornerShape(16.dp),
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            when {
                                                thumbOrUrl != null || !storageForImage.isNullOrBlank() -> {
                                                    SupabaseStorageAsyncImage(
                                                        mediaUrl = thumbOrUrl,
                                                        storagePath = storageForImage,
                                                        contentDescription = "صورة مرسلة",
                                                        contentScale = ContentScale.Crop,
                                                        sizePx = 720,
                                                        modifier = Modifier.fillMaxSize(),
                                                        loading = {
                                                            Box(
                                                                modifier = Modifier.fillMaxSize(),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                CircularProgressIndicator(
                                                                    color = Color.White.copy(alpha = 0.78f),
                                                                    strokeWidth = 2.dp,
                                                                    modifier = Modifier.size(24.dp),
                                                                )
                                                            }
                                                        },
                                                        error = {
                                                            Box(
                                                                modifier = Modifier.fillMaxSize(),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.BrokenImage,
                                                                    contentDescription = "تعذر تحميل الصورة",
                                                                    tint = Color.White.copy(alpha = 0.7f),
                                                                    modifier = Modifier.size(32.dp),
                                                                )
                                                            }
                                                        },
                                                    )
                                                }
                                            legacyBmp != null -> {
                                                Image(
                                                    bitmap = legacyBmp.asImageBitmap(),
                                                    contentDescription = "صورة مرسلة",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            else -> {
                                                Icon(
                                                    imageVector = Icons.Rounded.BrokenImage,
                                                    contentDescription = "صورة غير متاحة",
                                                    tint = Color.White.copy(alpha = 0.6f),
                                                    modifier = Modifier.size(32.dp),
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .align(Alignment.BottomCenter)
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.44f))
                                                    )
                                                )
                                        )
                                        if ((message.fileSizeBytes ?: 0L) > 0L) {
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.64f),
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.18f)),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(8.dp),
                                            ) {
                                                Text(
                                                    text = ChatMediaManager.formatReadableSize(message.fileSizeBytes ?: 0L),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (message.text.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = message.text,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = textColor,
                                            modifier = Modifier.padding(horizontal = 9.dp),
                                        )
                                    }
                                }

                                MessageType.AUDIO -> {
                                    val isActiveAudio = playbackState.playingMessageId == message.id
                                    val isPlayingThis = isActiveAudio && playbackState.isPlaying
                                    val isLoadingThis = isActiveAudio && playbackState.isLoading
                                    val playbackError = if (isActiveAudio) playbackState.errorMessage else null
                                    val progress = if (isActiveAudio) playbackState.progress else 0f
                                    var showTranscript by remember(message.id) { mutableStateOf(false) }
                                    Column(
                                        modifier = Modifier.widthIn(min = 240.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            IconButton(
                                                onClick = onToggleAudio,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isMine) Color.White.copy(alpha = 0.24f) else MaterialTheme.colorScheme.primary)
                                                    .testTag("audio_play_button_${message.id}"),
                                            ) {
                                                if (isLoadingThis) {
                                                    CircularProgressIndicator(
                                                        color = Color.White,
                                                        strokeWidth = 2.dp,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                        contentDescription = if (isPlayingThis) "إيقاف مؤقت" else "تشغيل الرسالة الصوتية",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(24.dp),
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                WaveformBars(
                                                    amplitudes = message.waveform ?: emptyList(),
                                                    progress = progress,
                                                    activeColor = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                    inactiveColor = if (isMine) Color.White.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                                    isPlaying = isPlayingThis,
                                                    onSeek = if (isActiveAudio) onSeekAudio else null,
                                                )
                                                if (!playbackError.isNullOrBlank()) {
                                                    Surface(
                                                        onClick = onToggleAudio,
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = if (isMine) {
                                                            Color(0xFFFEE2E2).copy(alpha = 0.22f)
                                                        } else {
                                                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                                                        },
                                                        modifier = Modifier
                                                            .padding(top = 4.dp)
                                                            .testTag("audio_retry_button_${message.id}"),
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Refresh,
                                                                contentDescription = "إعادة تحميل البصمة الصوتية",
                                                                tint = if (isMine) Color(0xFFFEE2E2) else MaterialTheme.colorScheme.onErrorContainer,
                                                                modifier = Modifier.size(14.dp),
                                                            )
                                                            Text(
                                                                text = "$playbackError • إعادة المحاولة",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (isMine) Color(0xFFFEE2E2) else MaterialTheme.colorScheme.onErrorContainer,
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    val totalMs = (message.durationMs ?: playbackState.durationMs).coerceAtLeast(0L)
                                                    val posLabel = if (isActiveAudio && playbackState.positionMs > 0L) {
                                                        "${formatDurationMillis(playbackState.positionMs)} / ${formatDurationMillis(totalMs)}"
                                                    } else {
                                                        formatDurationMillis(totalMs)
                                                    }
                                                    Text(
                                                        text = posLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = subTextColor,
                                                    )
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                                .clip(RoundedCornerShape(12.dp))
                                                                .clickable(onClick = onCycleAudioSpeed)
                                                                .testTag("audio_speed_button_${message.id}"),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Surface(
                                                                shape = RoundedCornerShape(10.dp),
                                                                color = if (isMine) Color.White.copy(alpha = 0.20f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                                            ) {
                                                                Text(
                                                                    text = playbackState.speedLabel(),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                                )
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = onDownloadAudio,
                                                            modifier = Modifier
                                                                .size(48.dp)
                                                                .testTag("audio_download_button_${message.id}"),
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Download,
                                                                contentDescription = "تنزيل الرسالة الصوتية",
                                                                tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(19.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        val inlineTranscript = message.text.takeIf { it.isNotBlank() }
                                            ?: voiceTranscriptState?.transcript?.takeIf { it.isNotBlank() }
                                        if (inlineTranscript != null) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isMine) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { showTranscript = !showTranscript },
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    contentAlignment = Alignment.CenterStart,
                                                ) {
                                                    Text(
                                                        text = if (showTranscript || voiceTranscriptState != null) inlineTranscript else "عرض النص المفرّغ ▾",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = textColor,
                                                    )
                                                }
                                            }
                                        } else if (aiOptInEnabled && onTranscribeAudio != null && (!message.mediaUrl.isNullOrBlank() || !message.mediaBase64.isNullOrBlank())) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isMine) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(
                                                        enabled = voiceTranscriptState?.isLoading != true,
                                                        onClick = onTranscribeAudio,
                                                    )
                                                    .testTag("audio_transcribe_button_${message.id}"),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    if (voiceTranscriptState?.isLoading == true) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(16.dp),
                                                            strokeWidth = 2.dp,
                                                            color = if (isMine) Color.White else MaterialTheme.colorScheme.secondary,
                                                        )
                                                        Text(
                                                            text = "جارٍ تفريغ الصوت…",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = textColor,
                                                        )
                                                    } else {
                                                        Icon(
                                                            imageVector = Icons.Rounded.RecordVoiceOver,
                                                            contentDescription = null,
                                                            tint = if (isMine) Color.White else MaterialTheme.colorScheme.secondary,
                                                            modifier = Modifier.size(17.dp),
                                                        )
                                                        Text(
                                                            text = voiceTranscriptState?.error?.let { "تعذر التفريغ • إعادة المحاولة" } ?: "تفريغ النص ذكياً",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = textColor,
                                                            fontWeight = FontWeight.SemiBold,
                                                        )
                                                    }
                                                }
                                            }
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

                                MessageType.LOCATION -> {
                                    val lat = message.locationLat
                                    val lng = message.locationLng
                                    val locTitle = message.locationLabel?.takeIf { it.isNotBlank() } ?: "موقع مشارَك"
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        if (lat != null && lng != null) {
                                            LocationMapPreviewBox(
                                                lat = lat,
                                                lng = lng,
                                                label = locTitle,
                                                height = 134.dp,
                                                modifier = Modifier.testTag("message_location_map_preview_${message.id}"),
                                            )
                                        }
                                        Surface(
                                            color = if (isMine) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isMine) Color.White.copy(alpha = 0.24f) else MaterialTheme.colorScheme.primary),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.LocationOn,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(22.dp),
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = locTitle,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = textColor,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    if (lat != null && lng != null) {
                                                        Text(
                                                            text = String.format(java.util.Locale.US, "%.4f, %.4f • معاينة الخريطة", lat, lng),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = subTextColor,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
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
                            modifier = innerTextPad
                                .then(if (isMediaFrame) Modifier.padding(bottom = 3.dp) else Modifier)
                                .align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (isImportant) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "رسالة مهمة",
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            if (message.expiresAt != null && !message.deleted) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = "رسالة مؤقتة",
                                    tint = subTextColor,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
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
                                    text = if (message.editHistory.isNotEmpty()) "معدّلة ⓘ" else "معدّلة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subTextColor.copy(alpha = 0.94f),
                                    fontStyle = FontStyle.Italic,
                                    modifier = if (message.editHistory.isNotEmpty()) {
                                        Modifier.clickable(onClick = onViewEditHistory)
                                    } else Modifier,
                                )
                            }
                            Text(
                                text = formatTimeShort(message.createdAt).ifBlank {
                                    if (message.pendingSync) "الآن" else ""
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = subTextColor,
                            )
                            if (isMine && !message.deleted && !isChannelChat) {
                                val readByOther = message.readBy.any { it != currentUserId }
                                val deliveredToOther = message.deliveredTo.any { it != currentUserId }
                                Icon(
                                    imageVector = when {
                                        message.pendingSync -> Icons.Rounded.Schedule
                                        readByOther || deliveredToOther -> Icons.Rounded.DoneAll
                                        else -> Icons.Rounded.Done
                                    },
                                    contentDescription = when {
                                        message.pendingSync -> "في انتظار المزامنة"
                                        readByOther -> "تمت القراءة"
                                        deliveredToOther -> "تم التسليم"
                                        else -> "تم الإرسال"
                                    },
                                    tint = when {
                                        message.pendingSync -> subTextColor
                                        readByOther -> glass.readCheckSky
                                        else -> subTextColor
                                    },
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        if (replyCount > 0 && !message.deleted) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isMine) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenThread),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Forum,
                                        contentDescription = null,
                                        tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = if (replyCount == 1) "رد واحد • عرض السلسلة" else "$replyCount ردود • عرض السلسلة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }

                // Inline separate translation sub-card (always preserves original message above)
                AnimatedVisibility(
                    visible = translationState != null && !message.deleted,
                    enter = expandVertically(spring()) + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    if (translationState != null) {
                        val langs = listOf("العربية", "الإنجليزية", "الفرنسية", "الإسبانية", "التركية")
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            containerColor = glass.glassHigh,
                            elevation = 4.dp,
                            modifier = Modifier
                                .widthIn(min = 180.dp, max = 312.dp)
                                .padding(top = 5.dp)
                                .testTag("translated_bubble_${message.id}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Translate,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "مترجمة إلى ${translationState.targetLang}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (translationState.translatedText.isNotBlank()) {
                                            IconButton(
                                                onClick = { onCopyTranslation(translationState.translatedText) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("copy_translation_${message.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ContentCopy,
                                                    contentDescription = "نسخ الترجمة",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = onDismissTranslation,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("dismiss_translation_${message.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "إخفاء الترجمة",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    langs.forEach { lang ->
                                        val selected = translationState.targetLang == lang
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) MaterialTheme.colorScheme.secondary else glass.glassLow,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onChangeTranslationLang(lang) }
                                                .testTag("translate_lang_chip_$lang"),
                                        ) {
                                            Text(
                                                text = lang,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }

                                when {
                                    translationState.isLoading -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(vertical = 4.dp),
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            Text(
                                                text = "جارٍ الترجمة…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    !translationState.error.isNullOrBlank() -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = translationState.error,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.weight(1f),
                                            )
                                            TextButton(onClick = { onChangeTranslationLang(translationState.targetLang) }) {
                                                Text("إعادة")
                                            }
                                        }
                                    }
                                    translationState.translatedText.isNotBlank() -> {
                                        Text(
                                            text = translationState.translatedText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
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

@OptIn(ExperimentalLayoutApi::class)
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
    onOpenThread: () -> Unit = {},
    onToggleImportant: () -> Unit = {},
    onSetReminder: () -> Unit = {},
    onViewEditHistory: () -> Unit = {},
    aiOptInEnabled: Boolean = false,
    onTranslateMessage: () -> Unit = {},
    onSummarizeMessage: (() -> Unit)? = null,
) {
    val glass = LocalWesalColors.current
    val isMine = message.senderId == currentUserId
    var expandedReactions by remember { mutableStateOf(false) }
    var visibleAnim by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visibleAnim = true }
    val scaleAnim by animateFloatAsState(
        targetValue = if (visibleAnim) 1f else 0.90f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "contextScale",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (glass.isDark) Color(0x99060D12) else Color(0x88E5F3F0))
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
                    .graphicsLayer {
                        scaleX = scaleAnim
                        scaleY = scaleAnim
                        alpha = if (visibleAnim) 1f else 0f
                    }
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
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                QuickReactionEmojis.forEach { emoji ->
                                    val selected = message.reactions[currentUserId] == emoji
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                else Color.Transparent
                                            )
                                            .clickable { onReact(emoji) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(text = emoji, fontSize = 22.sp)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                        .clickable { expandedReactions = !expandedReactions },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (expandedReactions) Icons.Rounded.Close else Icons.Rounded.Add,
                                        contentDescription = "المزيد من التفاعلات",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            AnimatedVisibility(visible = expandedReactions) {
                                FlowRow(
                                    modifier = Modifier.padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    ExtraReactionEmojis.forEach { emoji ->
                                        val selected = message.reactions[currentUserId] == emoji
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                    else Color.Transparent
                                                )
                                                .clickable { onReact(emoji) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(text = emoji, fontSize = 20.sp)
                                        }
                                    }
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
                                message.ephemeral && !isMine -> "✨ وسائط للعرض لمرة واحدة"
                                message.resolvedType() == MessageType.LOCATION -> "📍 ${message.locationLabel ?: "موقع مشارَك"}"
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        if (!message.deleted) {
                            ContextMenuItem(Icons.AutoMirrored.Rounded.Reply, "رد", MaterialTheme.colorScheme.primary, onClick = onReply)
                            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                            ContextMenuItem(Icons.Rounded.Forum, "فتح سلسلة الردود", MaterialTheme.colorScheme.secondary, onClick = onOpenThread)
                            if (message.text.isNotBlank()) {
                                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                                ContextMenuItem(Icons.Rounded.ContentCopy, "نسخ النص", MaterialTheme.colorScheme.primary, onClick = onCopy)
                                if (aiOptInEnabled) {
                                    HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                                    ContextMenuItem(Icons.Rounded.Translate, "ترجمة ذكية", MaterialTheme.colorScheme.secondary, onClick = onTranslateMessage)
                                    if (onSummarizeMessage != null && message.text.length >= 120) {
                                        HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                                        ContextMenuItem(Icons.Rounded.AutoAwesome, "تلخيص واستخلاص النقاط", MaterialTheme.colorScheme.primary, onClick = onSummarizeMessage)
                                    }
                                }
                            }
                            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                            ContextMenuItem(Icons.AutoMirrored.Rounded.Forward, "إعادة توجيه", MaterialTheme.colorScheme.secondary, onClick = onForward)
                            if (isMine && message.resolvedType() == MessageType.TEXT) {
                                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                                ContextMenuItem(Icons.Rounded.Edit, "تعديل الرسالة", MaterialTheme.colorScheme.primary, onClick = onEdit)
                            }
                            if (message.editHistory.isNotEmpty()) {
                                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                                ContextMenuItem(Icons.Rounded.History, "سجل التعديلات (${message.editHistory.size})", MaterialTheme.colorScheme.tertiary, onClick = onViewEditHistory)
                            }
                            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                            ContextMenuItem(
                                Icons.Rounded.Star,
                                if (message.important) "إزالة تمييز الأهمية" else "تمييز كرسالة مهمة",
                                Color(0xFFF59E0B),
                                onClick = onToggleImportant,
                            )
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
                                if (isBookmarked) "إزالة من المفضلة" else "حفظ في المفضلة",
                                if (isBookmarked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                onClick = onBookmarkToggle,
                            )
                            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                            ContextMenuItem(Icons.Rounded.Alarm, "تذكير لاحقاً", MaterialTheme.colorScheme.secondary, onClick = onSetReminder)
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
    onScheduleClick: (() -> Unit)? = null,
    isSpeechSupported: Boolean = false,
    isDictating: Boolean = false,
    onToggleDictation: (() -> Unit)? = null,
    hasAttachments: Boolean = false,
    showAttachButton: Boolean = true,
) {
    val glass = LocalWesalColors.current
    val hasText = text.isNotBlank()
    val canSend = hasText || hasAttachments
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
                shape = RoundedCornerShape(28.dp),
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
                                text = if (hasAttachments) "أضف تعليقاً… (اختياري)" else stringResource(id = R.string.type_message_hint),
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
                        if (hasText && onScheduleClick != null) {
                            IconButton(
                                onClick = onScheduleClick,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("schedule_message_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = "جدولة الرسالة",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        if (isSpeechSupported && onToggleDictation != null) {
                            IconButton(
                                onClick = onToggleDictation,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("dictation_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = if (isDictating) "إيقاف الإملاء الصوتي" else "تحويل الكلام إلى نص",
                                    tint = if (isDictating) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                        if (showAttachButton) {
                            IconButton(
                                onClick = onAttachClick,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("attach_media_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AttachFile,
                                    contentDescription = "خيارات ومرفقات المحادثة",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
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
                        ambientColor = glass.emeraldGlow.copy(alpha = 0.50f),
                        spotColor = glass.emeraldGlow.copy(alpha = 0.50f),
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(glass.sentBubbleStart, glass.sentBubbleEnd),
                        )
                    )
                    .border(1.1.dp, Color.White.copy(alpha = 0.36f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(
                    onClick = { if (canSend || isEditing) onSendOrSaveClick() else onMicClick() },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(if (canSend || isEditing) "send_message_button" else "record_voice_button"),
                ) {
                    AnimatedContent(
                        targetState = canSend || isEditing,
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
