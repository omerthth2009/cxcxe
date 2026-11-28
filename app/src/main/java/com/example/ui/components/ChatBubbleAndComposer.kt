package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.draw.drawBehind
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
import com.example.ui.theme.SemanticWarning
import com.example.ui.theme.WesalDimens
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
            color = glass.canvasSecondary,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun UnreadMessagesDivider(count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.75.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        )
        Text(
            text = if (count == 1) "رسالة واحدة غير مقروءة" else "$count رسائل غير مقروءة",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.75.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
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
    val glass = LocalWesalColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(glass.canvasSecondary)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(28.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "رسالة مثبتة",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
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
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "إلغاء التثبيت",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        HorizontalDivider(
            thickness = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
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
    isFirstInCluster: Boolean = true,
    isLastInCluster: Boolean = true,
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
    val clusterPinchCorner = (glass.bubbleStyle.tailCornerDp + 2f).coerceAtMost(glass.bubbleStyle.primaryCornerDp).dp
    val shape = RoundedCornerShape(
        topStart = when {
            isMine -> primaryCorner
            isFirstInCluster -> tailCorner
            else -> clusterPinchCorner
        },
        topEnd = when {
            !isMine -> primaryCorner
            isFirstInCluster -> tailCorner
            else -> clusterPinchCorner
        },
        bottomStart = if (!isMine && !isLastInCluster) clusterPinchCorner else primaryCorner,
        bottomEnd = if (isMine && !isLastInCluster) clusterPinchCorner else primaryCorner,
    )
    val alignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart
    val isImportant = message.important && !message.deleted
    val goldAccent = SemanticWarning

    val bubbleInteraction = remember(message.id) { MutableInteractionSource() }
    val sentTopSheen = Color.White.copy(alpha = if (glass.isDark) 0.08f else 0.14f)
    val recvTopSheen = Color.White.copy(alpha = if (glass.isDark) 0.045f else 0.42f)

    val bubbleModifier = if (isMine) {
        Modifier
            .wesalPressScale(interactionSource = bubbleInteraction, pressedScale = 0.984f)
            .shadow(
                elevation = if (isImportant || isHighlighted) 5.dp else 2.5.dp,
                shape = shape,
                clip = false,
                ambientColor = glass.glassShadow,
                spotColor = glass.glassShadow,
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(glass.sentBubbleStart, glass.sentBubbleEnd)
                )
            )
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(sentTopSheen, Color.Transparent),
                        endY = (size.height * 0.40f).coerceAtLeast(1f),
                    )
                )
            }
            .then(
                when {
                    isImportant -> Modifier.border(1.4.dp, goldAccent, shape)
                    isHighlighted -> Modifier.border(1.4.dp, Color.White.copy(alpha = 0.7f), shape)
                    else -> Modifier.border(0.6.dp, Color.White.copy(alpha = 0.15f), shape)
                }
            )
    } else {
        Modifier
            .wesalPressScale(interactionSource = bubbleInteraction, pressedScale = 0.984f)
            .shadow(
                elevation = if (isImportant || isHighlighted) 4.dp else 1.8.dp,
                shape = shape,
                clip = false,
                ambientColor = glass.glassShadow,
                spotColor = glass.glassShadow,
            )
            .clip(shape)
            .background(glass.receivedBubble)
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(recvTopSheen, Color.Transparent),
                        endY = (size.height * 0.36f).coerceAtLeast(1f),
                    )
                )
            }
            .border(
                width = if (isImportant || isHighlighted) 1.4.dp else 0.7.dp,
                color = when {
                    isImportant -> goldAccent
                    isHighlighted -> MaterialTheme.colorScheme.primary
                    else -> glass.receivedBubbleBorder
                },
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
                    RoundedCornerShape(12.dp),
                ) else Modifier
            )
            .padding(
                start = 4.dp,
                end = 4.dp,
                top = if (isFirstInCluster) 3.dp else 1.dp,
                bottom = if (isLastInCluster) 3.dp else 1.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode) {
            IconButton(
                onClick = onSelectToggle,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = "تحديد",
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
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

                val isAudioFrame = resolvedMsgType == MessageType.AUDIO && !message.deleted && !(isEphemeralMedia && !isMine)
                Box(
                    modifier = bubbleModifier
                        .widthIn(min = if (isAudioFrame) 232.dp else 104.dp, max = 308.dp)
                        .combinedClickable(
                            interactionSource = bubbleInteraction,
                            indication = LocalIndication.current,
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
                            horizontal = when {
                                isMediaFrame -> 4.dp
                                isAudioFrame -> 8.dp
                                else -> 12.dp
                            },
                            vertical = when {
                                isMediaFrame -> 4.dp
                                isAudioFrame -> 4.dp
                                else -> 8.dp
                            },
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

                        if (!isMine && isGroupChat && isFirstInCluster) {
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
                            Row(
                                modifier = innerTextPad
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isMine) Color.White.copy(alpha = 0.14f) else glass.surfaceTierInner)
                                    .clickable(onClick = onReplyPreviewClick)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .height(24.dp)
                                        .background(
                                            if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(2.dp),
                                        )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = message.replyPreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isMine) Color.White.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFF131720)),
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
                                    val inlineTranscript = message.text.takeIf { it.isNotBlank() }
                                        ?: voiceTranscriptState?.transcript?.takeIf { it.isNotBlank() }
                                    val canTranscribe = aiOptInEnabled && onTranscribeAudio != null &&
                                        (!message.mediaUrl.isNullOrBlank() || !message.mediaBase64.isNullOrBlank())

                                    Column(
                                        modifier = Modifier.widthIn(min = 224.dp, max = 288.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            val playBtnScale by animateFloatAsState(
                                                targetValue = if (isPlayingThis) 1.07f else 1f,
                                                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                                                label = "audioPlayCircleScale",
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .clickable(onClick = onToggleAudio)
                                                    .testTag("audio_play_button_${message.id}"),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .graphicsLayer {
                                                            scaleX = playBtnScale
                                                            scaleY = playBtnScale
                                                        }
                                                        .shadow(
                                                            elevation = if (isPlayingThis) 4.dp else 1.5.dp,
                                                            shape = CircleShape,
                                                            clip = false,
                                                            ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                                            spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                                        )
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isMine) {
                                                                Brush.linearGradient(
                                                                    colors = listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.16f))
                                                                )
                                                            } else {
                                                                Brush.linearGradient(
                                                                    colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                                                                )
                                                            }
                                                        )
                                                        .border(
                                                            width = if (isPlayingThis) 1.dp else 0.6.dp,
                                                            color = Color.White.copy(alpha = if (isPlayingThis) 0.45f else 0.22f),
                                                            shape = CircleShape,
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (isLoadingThis) {
                                                        CircularProgressIndicator(
                                                            color = Color.White,
                                                            strokeWidth = 2.dp,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                    } else {
                                                        Icon(
                                                            imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                            contentDescription = if (isPlayingThis) "إيقاف مؤقت" else "تشغيل الرسالة الصوتية",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(19.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                WaveformBars(
                                                    amplitudes = message.waveform ?: emptyList(),
                                                    progress = progress,
                                                    activeColor = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                    inactiveColor = if (isMine) Color.White.copy(alpha = 0.34f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                                                    isPlaying = isPlayingThis,
                                                    height = 17.dp,
                                                    maxBarHeightDp = 15f,
                                                    onSeek = if (isActiveAudio) onSeekAudio else null,
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Row(
                                                        modifier = Modifier.weight(1f, fill = false),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        val totalMs = (message.durationMs ?: playbackState.durationMs).coerceAtLeast(0L)
                                                        val posLabel = if (isActiveAudio && playbackState.positionMs > 0L) {
                                                            formatDurationMillis(playbackState.positionMs)
                                                        } else {
                                                            formatDurationMillis(totalMs)
                                                        }
                                                        Text(
                                                            text = posLabel,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                            color = subTextColor,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .height(19.dp)
                                                                .clip(RoundedCornerShape(5.dp))
                                                                .background(if (isMine) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                                                .clickable(onClick = onCycleAudioSpeed)
                                                                .padding(horizontal = 5.dp)
                                                                .testTag("audio_speed_button_${message.id}"),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Text(
                                                                text = playbackState.speedLabel(),
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                                color = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                            )
                                                        }
                                                        Box(
                                                            modifier = Modifier
                                                                .size(20.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isMine) Color.White.copy(alpha = 0.14f) else glass.surfaceTierInner)
                                                                .clickable(onClick = onDownloadAudio)
                                                                .testTag("audio_download_button_${message.id}"),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Download,
                                                                contentDescription = "تنزيل الرسالة الصوتية",
                                                                tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(13.dp),
                                                            )
                                                        }
                                                        if (inlineTranscript != null && voiceTranscriptState == null) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .height(19.dp)
                                                                    .clip(RoundedCornerShape(5.dp))
                                                                    .background(if (isMine) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                                                                    .clickable { showTranscript = !showTranscript }
                                                                    .padding(horizontal = 5.dp),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                Text(
                                                                    text = if (showTranscript) "إخفاء" else "النص",
                                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                                    color = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    maxLines = 1,
                                                                    softWrap = false,
                                                                )
                                                            }
                                                        } else if (inlineTranscript == null && canTranscribe) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(20.dp)
                                                                    .clip(CircleShape)
                                                                    .background(if (isMine) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                                                .clickable(
                                                                    enabled = voiceTranscriptState?.isLoading != true,
                                                                    onClick = onTranscribeAudio,
                                                                )
                                                                .testTag("audio_transcribe_button_${message.id}"),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                if (voiceTranscriptState?.isLoading == true) {
                                                                    CircularProgressIndicator(
                                                                        modifier = Modifier.size(11.dp),
                                                                        strokeWidth = 1.6.dp,
                                                                        color = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                                    )
                                                                } else {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.RecordVoiceOver,
                                                                        contentDescription = "تفريغ النص ذكياً",
                                                                        tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                                        modifier = Modifier.size(13.dp),
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }

                                                    // Inline timestamp and ticks so voice bubble stays compact single-strip height
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                        modifier = Modifier.padding(start = 4.dp),
                                                    ) {
                                                        if (isImportant) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Star,
                                                                contentDescription = "رسالة مهمة",
                                                                tint = SemanticWarning,
                                                                modifier = Modifier.size(12.dp),
                                                            )
                                                        }
                                                        Text(
                                                            text = formatTimeShort(message.createdAt).ifBlank {
                                                                if (message.pendingSync) "الآن" else ""
                                                            },
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                                            color = subTextColor,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                        )
                                                        if (isMine && !message.deleted && !isChannelChat) {
                                                            val readByOther = message.readBy.any { it != currentUserId }
                                                            val deliveredToOther = message.deliveredTo.any { it != currentUserId }
                                                            val deliveryStage = when {
                                                                message.pendingSync -> 0
                                                                readByOther -> 2
                                                                deliveredToOther -> 1
                                                                else -> 3
                                                            }
                                                            AnimatedContent(
                                                                targetState = deliveryStage,
                                                                transitionSpec = {
                                                                    (scaleIn(
                                                                        initialScale = 0.78f,
                                                                        animationSpec = spring(dampingRatio = 0.76f, stiffness = 500f),
                                                                    ) + fadeIn(tween(130))) togetherWith fadeOut(tween(100))
                                                                },
                                                                label = "audioDeliveryStage",
                                                            ) { stage ->
                                                                Icon(
                                                                    imageVector = when (stage) {
                                                                        0 -> Icons.Rounded.Schedule
                                                                        1, 2 -> Icons.Rounded.DoneAll
                                                                        else -> Icons.Rounded.Done
                                                                    },
                                                                    contentDescription = when (stage) {
                                                                        0 -> "في انتظار المزامنة"
                                                                        2 -> "تمت القراءة"
                                                                        1 -> "تم التسليم"
                                                                        else -> "تم الإرسال"
                                                                    },
                                                                    tint = when (stage) {
                                                                        2 -> glass.readCheckSky
                                                                        else -> subTextColor
                                                                    },
                                                                    modifier = Modifier.size(14.dp),
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        if (!playbackError.isNullOrBlank()) {
                                            Surface(
                                                onClick = onToggleAudio,
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isMine) {
                                                    Color(0xFFFEE2E2).copy(alpha = 0.22f)
                                                } else {
                                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                                                },
                                                modifier = Modifier.testTag("audio_retry_button_${message.id}"),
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

                                        if ((showTranscript || voiceTranscriptState?.transcript?.isNotBlank() == true) && inlineTranscript != null) {
                                            Text(
                                                text = inlineTranscript,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = textColor,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (isMine) Color.White.copy(alpha = 0.12f) else glass.surfaceTierInner)
                                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                            )
                                        } else if (voiceTranscriptState?.error != null && canTranscribe) {
                                            Surface(
                                                onClick = onTranscribeAudio,
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(
                                                    text = "تعذر التفريغ • إعادة المحاولة",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                MessageType.FILE -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isMine) Color.White.copy(alpha = 0.20f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Description,
                                                contentDescription = null,
                                                tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(21.dp),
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
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        if (lat != null && lng != null) {
                                            LocationMapPreviewBox(
                                                lat = lat,
                                                lng = lng,
                                                label = locTitle,
                                                height = 132.dp,
                                                modifier = Modifier.testTag("message_location_map_preview_${message.id}"),
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 2.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isMine) Color.White.copy(alpha = 0.20f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.LocationOn,
                                                    contentDescription = null,
                                                    tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = locTitle,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = textColor,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (lat != null && lng != null) {
                                                    Text(
                                                        text = String.format(java.util.Locale.US, "%.4f, %.4f", lat, lng),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = subTextColor,
                                                    )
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

                        if (!isAudioFrame) {
                            Spacer(modifier = Modifier.height(3.dp))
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
                                        tint = SemanticWarning,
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
                                    val deliveryStage = when {
                                        message.pendingSync -> 0
                                        readByOther -> 2
                                        deliveredToOther -> 1
                                        else -> 3
                                    }
                                    AnimatedContent(
                                        targetState = deliveryStage,
                                        transitionSpec = {
                                            (scaleIn(
                                                initialScale = 0.78f,
                                                animationSpec = spring(dampingRatio = 0.76f, stiffness = 500f),
                                            ) + fadeIn(tween(130))) togetherWith fadeOut(tween(100))
                                        },
                                        label = "textDeliveryStage",
                                    ) { stage ->
                                        Icon(
                                            imageVector = when (stage) {
                                                0 -> Icons.Rounded.Schedule
                                                1, 2 -> Icons.Rounded.DoneAll
                                                else -> Icons.Rounded.Done
                                            },
                                            contentDescription = when (stage) {
                                                0 -> "في انتظار المزامنة"
                                                2 -> "تمت القراءة"
                                                1 -> "تم التسليم"
                                                else -> "تم الإرسال"
                                            },
                                            tint = when (stage) {
                                                2 -> glass.readCheckSky
                                                else -> subTextColor
                                            },
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (replyCount > 0 && !message.deleted) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isMine) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                                    .clickable(onClick = onOpenThread)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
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
                .background(if (glass.isDark) Color(0xAA0A0C0F) else Color(0x77111418))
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
                        enableBackdropBlur = true,
                        blurRadius = 22,
                        modifier = Modifier.wesalLiquidGlassLens(blurRadius = 22),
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
                                            .wesalMirageLiquidMetal(enabled = selected)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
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
                    enableBackdropBlur = true,
                    blurRadius = 18,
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
                    enableBackdropBlur = true,
                    blurRadius = 20,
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
                                SemanticWarning,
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
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = labelColor,
            fontWeight = FontWeight.Medium,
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
    isSending: Boolean = false,
    sentSuccessNonce: Int = 0,
) {
    val glass = LocalWesalColors.current
    val nativeSafe = isWesalNativeGpuSafe()
    val hasSky = LocalWesalSky.current != null
    val haptics = LocalHapticFeedback.current
    val hasText = text.isNotBlank()
    val canSend = hasText || hasAttachments
    val isEditing = editingMessage != null
    val actionInteractionSource = remember { MutableInteractionSource() }
    val isActionPressed by actionInteractionSource.collectIsPressedAsState()
    val actionScale by animateFloatAsState(
        targetValue = if (isActionPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "sendActionScale",
    )
    val composerBorderColor by animateColorAsState(
        targetValue = if (canSend || isEditing) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(180),
        label = "composerBorderTint",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wesalBackdropBlur(radius = 18, enabled = nativeSafe && hasSky)
            .background(
                if (nativeSafe && hasSky) glass.canvasSecondary.copy(alpha = if (glass.isDark) 0.74f else 0.78f)
                else glass.canvasSecondary
            ),
    ) {
        HorizontalDivider(
            thickness = WesalDimens.DividerThickness,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        AnimatedVisibility(
            visible = replyingTo != null || editingMessage != null,
            enter = expandVertically(
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            ) + fadeIn(tween(150)),
            exit = shrinkVertically(tween(140)) + fadeOut(tween(120)),
        ) {
            val title = if (isEditing) "تعديل الرسالة" else replyingTo?.senderName.orEmpty()
            val body = if (isEditing) editingMessage.text else replyingTo?.text?.ifBlank { "مرفق وسائط" }.orEmpty()
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(30.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onCancelReplyOrEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "إلغاء", modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(
                    thickness = WesalDimens.DividerThickness,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(glass.surfaceTierInner)
                    .border(0.8.dp, composerBorderColor, RoundedCornerShape(24.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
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
                        modifier = Modifier.size(22.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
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
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                    if (isSpeechSupported && onToggleDictation != null) {
                        IconButton(
                            onClick = onToggleDictation,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dictation_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = if (isDictating) "إيقاف الإملاء الصوتي" else "تحويل الكلام إلى نص",
                                tint = if (isDictating) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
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
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .graphicsLayer {
                        scaleX = actionScale
                        scaleY = actionScale
                    }
                    .shadow(4.dp, CircleShape, clip = false, ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f), spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f))
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                        )
                    )
                    .border(0.7.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (canSend || isEditing) onSendOrSaveClick() else onMicClick()
                    },
                    interactionSource = actionInteractionSource,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(if (canSend || isEditing) "send_message_button" else "record_voice_button"),
                ) {
                    if (isSending) {
                        WesalRiveSendStateIndicator(
                            isSending = true,
                            sentNonce = sentSuccessNonce,
                            size = 26.dp,
                        )
                    } else {
                        AnimatedContent(
                            targetState = canSend || isEditing,
                            label = "MicOrSend",
                            transitionSpec = {
                                (scaleIn(
                                    initialScale = 0.78f,
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
                                ) + fadeIn(tween(140))) togetherWith (scaleOut(
                                    targetScale = 0.8f,
                                    animationSpec = tween(110),
                                ) + fadeOut(tween(110)))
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
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showEmojiDrawer,
            enter = expandVertically(
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            ) + fadeIn(tween(150)),
            exit = shrinkVertically(tween(130)) + fadeOut(tween(110)),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = WesalDimens.DividerThickness, color = MaterialTheme.colorScheme.outlineVariant)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    maxItemsInEachRow = 8,
                ) {
                    ComposerEmojiPalette.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onEmojiSelected(emoji)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = emoji, fontSize = 22.sp)
                        }
                    }
                }
            }
        }
    }
}
