package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.media.MediaCompressor
import com.example.data.media.MediaUploadProgress
import com.example.data.media.PlaybackState
import com.example.data.model.Message
import com.example.data.model.MessageTranslationUiState
import com.example.data.model.MessageType
import com.example.data.model.VoiceTranscriptUiState
import com.example.ui.theme.LocalWesalColors
import com.example.ui.theme.WesalDimens
import com.example.ui.theme.WesalMotion
import com.example.ui.theme.WesalThemeTokens
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.LinearProgressIndicator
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
    val tokens = WesalThemeTokens.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = tokens.surfaceGrouped,
            border = BorderStroke(WesalDimens.HairlineWidth, tokens.borderHairline),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.inkSecondary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun UnreadMessagesDivider(count: Int, modifier: Modifier = Modifier) {
    val tokens = WesalThemeTokens.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = WesalDimens.DividerThickness,
            color = tokens.accentInk.copy(alpha = 0.40f),
        )
        Text(
            text = if (count == 1) "رسالة واحدة غير مقروءة" else "$count رسائل غير مقروءة",
            style = MaterialTheme.typography.labelSmall,
            color = tokens.accentInk,
            fontWeight = FontWeight.SemiBold,
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = WesalDimens.DividerThickness,
            color = tokens.accentInk.copy(alpha = 0.40f),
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
    val tokens = WesalThemeTokens.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(tokens.surfaceBase)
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
                    .background(tokens.accentInk, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = null,
                tint = tokens.accentInk,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "رسالة مثبتة",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accentInk,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.inkPrimary,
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
                    tint = tokens.inkSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        WesalListDivider(startIndent = 0.dp, endIndent = 0.dp)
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
    uploadProgress: MediaUploadProgress? = null,
    onRetryUpload: (() -> Unit)? = null,
    onCancelUpload: (() -> Unit)? = null,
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
    val tokens = WesalThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    var dragOffset by remember(message.id) { mutableFloatStateOf(0f) }
    val animatedOffset by animateFloatAsState(
        targetValue = dragOffset,
        animationSpec = WesalMotion.snappySpring(),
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
    val goldAccent = tokens.statusWarning

    val bubbleInteraction = remember(message.id) { MutableInteractionSource() }
    val sentTopSheen = tokens.onAccentSolid.copy(alpha = if (tokens.isDark) 0.08f else 0.14f)
    val recvTopSheen = tokens.rimHighlight

    val sentBgBrush = remember(glass.sentBubbleStart, glass.sentBubbleEnd) {
        Brush.linearGradient(
            colors = listOf(glass.sentBubbleStart, glass.sentBubbleEnd)
        )
    }

    val bubbleModifier = if (isMine) {
        Modifier
            .wesalPressScale(interactionSource = bubbleInteraction, pressedScale = 0.984f)
            .shadow(
                elevation = if (isImportant || isHighlighted) 4.dp else 2.dp,
                shape = shape,
                clip = false,
                ambientColor = tokens.shadowAmbient,
                spotColor = tokens.shadowAmbient,
            )
            .clip(shape)
            .background(sentBgBrush)
            .drawWithCache {
                val sheen = Brush.verticalGradient(
                    colors = listOf(sentTopSheen, Color.Transparent),
                    endY = (size.height * 0.40f).coerceAtLeast(1f),
                )
                onDrawBehind {
                    drawRect(sheen)
                }
            }
            .then(
                when {
                    isImportant -> Modifier.border(1.3.dp, goldAccent, shape)
                    isHighlighted -> Modifier.border(1.3.dp, tokens.onAccentSolid.copy(alpha = 0.72f), shape)
                    else -> Modifier.border(WesalDimens.HairlineWidth, tokens.onAccentSolid.copy(alpha = 0.14f), shape)
                }
            )
    } else {
        Modifier
            .wesalPressScale(interactionSource = bubbleInteraction, pressedScale = 0.984f)
            .shadow(
                elevation = if (isImportant || isHighlighted) 3.dp else 1.5.dp,
                shape = shape,
                clip = false,
                ambientColor = tokens.shadowAmbient,
                spotColor = tokens.shadowAmbient,
            )
            .clip(shape)
            .background(glass.receivedBubble)
            .drawWithCache {
                val sheen = Brush.verticalGradient(
                    colors = listOf(recvTopSheen, Color.Transparent),
                    endY = (size.height * 0.36f).coerceAtLeast(1f),
                )
                onDrawBehind {
                    drawRect(sheen)
                }
            }
            .border(
                width = if (isImportant || isHighlighted) 1.3.dp else WesalDimens.HairlineWidth,
                color = when {
                    isImportant -> goldAccent
                    isHighlighted -> tokens.accentInk
                    else -> glass.receivedBubbleBorder
                },
                shape = shape,
            )
    }

    val textColor = if (isMine) glass.sentBubbleText else tokens.inkPrimary
    val subTextColor = if (isMine) glass.sentBubbleSubtext else tokens.inkSecondary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelected) Modifier.background(
                    tokens.accentSoft.copy(alpha = 0.45f),
                    RoundedCornerShape(WesalDimens.RadiusSm),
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
                    tint = if (isSelected) tokens.accentInk else tokens.inkSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        BoxWithConstraints(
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
            val bubbleMaxWidth = (maxWidth * if (maxWidth >= 520.dp) 0.62f else 0.78f)
                .coerceIn(220.dp, 384.dp)
            val audioMinWidth = minOf(216.dp, bubbleMaxWidth)
            val audioMaxWidth = minOf(296.dp, bubbleMaxWidth)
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
                        .background(tokens.surfaceElevated)
                        .border(WesalDimens.HairlineWidth, tokens.borderHairline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = null,
                        tint = tokens.accentInk,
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
                val minBubbleWidth = when {
                    isAudioFrame -> audioMinWidth
                    resolvedMsgType in listOf(MessageType.POLL, MessageType.LOCATION, MessageType.FILE) -> 184.dp
                    isMediaFrame -> 160.dp
                    else -> 64.dp
                }
                Box(
                    modifier = bubbleModifier
                        .widthIn(min = minBubbleWidth, max = bubbleMaxWidth)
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
                                color = tokens.accentInk,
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
                                    .clip(RoundedCornerShape(WesalDimens.RadiusXs))
                                    .background(if (isMine) tokens.onAccentSolid.copy(alpha = 0.14f) else tokens.surfaceInput)
                                    .clickable(onClick = onReplyPreviewClick)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .height(24.dp)
                                        .background(
                                            if (isMine) tokens.onAccentSolid else tokens.accentInk,
                                            RoundedCornerShape(2.dp),
                                        )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = message.replyPreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isMine) tokens.onAccentSolid.copy(alpha = 0.92f) else tokens.inkSecondary,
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
                                    color = tokens.surfaceInput,
                                    shape = RoundedCornerShape(WesalDimens.RadiusMd),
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
                                    color = tokens.accentSoft,
                                    shape = RoundedCornerShape(WesalDimens.RadiusMd),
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
                                                .background(tokens.accentSolid),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = tokens.onAccentSolid,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "وسائط للعرض لمرة واحدة",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = tokens.accentInk,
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
                                    color = tokens.onAccentSolid.copy(alpha = 0.20f),
                                    shape = RoundedCornerShape(WesalDimens.RadiusXs),
                                    modifier = innerTextPad.padding(bottom = 6.dp),
                                ) {
                                    Text(
                                        text = "وسائط مؤقتة (عرض لمرة واحدة)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.onAccentSolid,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            when (message.resolvedType()) {
                                MessageType.IMAGE -> {
                                        val thumbOrUrl = message.thumbnailUrl?.takeIf { it.isNotBlank() }
                                            ?: message.mediaUrl?.takeIf { it.isNotBlank() }
                                        val storageForImage = if (!message.thumbnailUrl.isNullOrBlank() && !message.thumbnailStoragePath.isNullOrBlank()) {
                                            message.thumbnailStoragePath
                                        } else {
                                            message.storagePath
                                        }
                                        val legacyBmp by produceState(
                                            initialValue = if (thumbOrUrl == null) MediaCompressor.getCachedBitmap(message.mediaBase64) else null,
                                            key1 = thumbOrUrl,
                                            key2 = message.mediaBase64,
                                        ) {
                                            value = if (thumbOrUrl == null && !message.mediaBase64.isNullOrBlank()) {
                                                MediaCompressor.decodeBase64ToBitmapAsync(message.mediaBase64)
                                            } else {
                                                null
                                            }
                                        }
                                        val ratio = message.resolvedAspectRatio(defaultRatio = 4f / 3f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(ratio)
                                                .clip(RoundedCornerShape(WesalDimens.RadiusSm))
                                                .background(tokens.canvasVoid),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            val localImageFile = (
                                                message.localThumbnailPath?.takeIf { it.isNotBlank() }
                                                    ?: message.localFilePath?.takeIf { it.isNotBlank() }
                                                )?.let { File(it) }?.takeIf { it.exists() }
                                            when {
                                                thumbOrUrl != null || !storageForImage.isNullOrBlank() -> {
                                                    SupabaseStorageAsyncImage(
                                                        mediaUrl = thumbOrUrl,
                                                        storagePath = storageForImage,
                                                        contentDescription = "صورة مرسلة",
                                                        contentScale = ContentScale.Crop,
                                                        sizePx = 720,
                                                        modifier = Modifier.fillMaxSize(),
                                                        chatId = message.chatId,
                                                        messageId = message.effectiveMessageId(),
                                                        loading = {
                                                            Box(
                                                                modifier = Modifier.fillMaxSize(),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                CircularProgressIndicator(
                                                                    color = tokens.onAccentSolid.copy(alpha = 0.78f),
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
                                                                    tint = tokens.onAccentSolid.copy(alpha = 0.7f),
                                                                    modifier = Modifier.size(32.dp),
                                                                )
                                                            }
                                                        },
                                                    )
                                                }
                                                localImageFile != null -> {
                                                    AsyncImage(
                                                        model = ImageRequest.Builder(LocalContext.current)
                                                            .data(localImageFile)
                                                            .size(720)
                                                            .crossfade(true)
                                                            .build(),
                                                        contentDescription = "صورة قيد الرفع",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                }
                                                legacyBmp != null -> {
                                                    val readyLegacyBmp = legacyBmp
                                                    if (readyLegacyBmp != null) {
                                                        Image(
                                                            bitmap = readyLegacyBmp.asImageBitmap(),
                                                            contentDescription = "صورة مرسلة",
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize(),
                                                        )
                                                    }
                                                }
                                                else -> {
                                                    Icon(
                                                        imageVector = Icons.Rounded.BrokenImage,
                                                        contentDescription = "صورة غير متاحة",
                                                        tint = tokens.onAccentSolid.copy(alpha = 0.6f),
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
                                                        listOf(Color.Transparent, tokens.mediaScrim.copy(alpha = 0.68f))
                                                    )
                                                )
                                        )
                                        if ((message.fileSizeBytes ?: 0L) > 0L) {
                                            Surface(
                                                color = tokens.mediaScrim,
                                                shape = RoundedCornerShape(WesalDimens.RadiusXs),
                                                border = BorderStroke(WesalDimens.HairlineWidth, tokens.onAccentSolid.copy(alpha = 0.18f)),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(8.dp),
                                            ) {
                                                Text(
                                                    text = ChatMediaManager.formatReadableSize(message.fileSizeBytes ?: 0L),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.onAccentSolid,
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
                                    val isActiveAudio = playbackState.playingMessageId == message.effectiveMessageId() ||
                                        playbackState.playingMessageId == message.id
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
                                        modifier = Modifier.widthIn(min = audioMinWidth, max = audioMaxWidth),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            val playBtnScale by animateFloatAsState(
                                                targetValue = if (isPlayingThis) 1.07f else 1f,
                                                animationSpec = WesalMotion.tactileSpring(),
                                                label = "audioPlayCircleScale",
                                            )
                                            val audioPlayBrush = remember(isMine, tokens.onAccentSolid, tokens.accentSolid) {
                                                if (isMine) {
                                                    Brush.linearGradient(
                                                        colors = listOf(tokens.onAccentSolid.copy(alpha = 0.28f), tokens.onAccentSolid.copy(alpha = 0.16f))
                                                    )
                                                } else {
                                                    Brush.linearGradient(
                                                        colors = listOf(tokens.accentSolid, tokens.accentSolid.copy(alpha = 0.85f))
                                                    )
                                                }
                                            }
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
                                                            ambientColor = tokens.shadowAmbient,
                                                            spotColor = tokens.shadowAmbient,
                                                        )
                                                        .clip(CircleShape)
                                                        .background(audioPlayBrush)
                                                        .border(
                                                            width = if (isPlayingThis) 1.dp else WesalDimens.HairlineWidth,
                                                            color = tokens.onAccentSolid.copy(alpha = if (isPlayingThis) 0.45f else 0.22f),
                                                            shape = CircleShape,
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (isLoadingThis) {
                                                        CircularProgressIndicator(
                                                            color = tokens.onAccentSolid,
                                                            strokeWidth = 2.dp,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                    } else {
                                                        Icon(
                                                            imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                            contentDescription = if (isPlayingThis) "إيقاف مؤقت" else "تشغيل الرسالة الصوتية",
                                                            tint = tokens.onAccentSolid,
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
                                                    activeColor = if (isMine) tokens.onAccentSolid else tokens.accentInk,
                                                    inactiveColor = if (isMine) tokens.onAccentSolid.copy(alpha = 0.34f) else tokens.inkSecondary.copy(alpha = 0.30f),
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
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, lineHeight = 12.sp),
                                                            color = subTextColor,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .height(19.dp)
                                                                .clip(RoundedCornerShape(5.dp))
                                                                .background(if (isMine) tokens.onAccentSolid.copy(alpha = 0.18f) else tokens.accentSoft)
                                                                .clickable(onClick = onCycleAudioSpeed)
                                                                .padding(horizontal = 5.dp)
                                                                .testTag("audio_speed_button_${message.id}"),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Text(
                                                                text = playbackState.speedLabel(),
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                                color = if (isMine) tokens.onAccentSolid else tokens.accentInk,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                            )
                                                        }
                                                        Box(
                                                            modifier = Modifier
                                                                .size(20.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isMine) tokens.onAccentSolid.copy(alpha = 0.14f) else tokens.surfaceInput)
                                                                .clickable(onClick = onDownloadAudio)
                                                                .testTag("audio_download_button_${message.id}"),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Download,
                                                                contentDescription = "تنزيل الرسالة الصوتية",
                                                                tint = if (isMine) tokens.onAccentSolid else tokens.accentInk,
                                                                modifier = Modifier.size(13.dp),
                                                            )
                                                        }
                                                        if (inlineTranscript != null && voiceTranscriptState == null) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .height(19.dp)
                                                                    .clip(RoundedCornerShape(5.dp))
                                                                    .background(if (isMine) tokens.onAccentSolid.copy(alpha = 0.16f) else tokens.accentSoft)
                                                                    .clickable { showTranscript = !showTranscript }
                                                                    .padding(horizontal = 5.dp),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                Text(
                                                                    text = if (showTranscript) "إخفاء" else "النص",
                                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                                    color = if (isMine) tokens.onAccentSolid else tokens.accentInk,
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
                                                                    .background(if (isMine) tokens.onAccentSolid.copy(alpha = 0.18f) else tokens.accentSoft)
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
                                                                        color = if (isMine) tokens.onAccentSolid else tokens.accentInk,
                                                                    )
                                                                } else {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.RecordVoiceOver,
                                                                        contentDescription = "تفريغ النص ذكياً",
                                                                        tint = if (isMine) tokens.onAccentSolid else tokens.accentInk,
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
                                                                tint = tokens.statusWarning,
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
                                                                !message.sendFailedError.isNullOrBlank() || message.deliveryStatus == "FAILED" -> -1
                                                                message.pendingSync || message.deliveryStatus == "SENDING" || message.deliveryStatus == "PENDING" -> 0
                                                                readByOther -> 2
                                                                deliveredToOther -> 1
                                                                else -> 3
                                                            }
                                                            AnimatedContent(
                                                                targetState = deliveryStage,
                                                                transitionSpec = { WesalMotion.fabSwapTransition },
                                                                label = "audioDeliveryStage",
                                                            ) { stage ->
                                                                Icon(
                                                                    imageVector = when (stage) {
                                                                        -1 -> Icons.Rounded.ErrorOutline
                                                                        0 -> Icons.Rounded.Schedule
                                                                        1, 2 -> Icons.Rounded.DoneAll
                                                                        else -> Icons.Rounded.Done
                                                                    },
                                                                    contentDescription = when (stage) {
                                                                        -1 -> "تعذر الإرسال"
                                                                        0 -> "قيد الإرسال"
                                                                        2 -> "تمت القراءة"
                                                                        1 -> "تم التسليم"
                                                                        else -> "تم الإرسال"
                                                                    },
                                                                    tint = when (stage) {
                                                                        -1 -> tokens.statusError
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
                                                shape = RoundedCornerShape(WesalDimens.RadiusXs),
                                                color = if (isMine) {
                                                    tokens.statusError.copy(alpha = 0.24f)
                                                } else {
                                                    tokens.statusError.copy(alpha = 0.14f)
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
                                                        tint = if (isMine) tokens.onAccentSolid else tokens.statusError,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Text(
                                                        text = "$playbackError • إعادة المحاولة",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isMine) tokens.onAccentSolid else tokens.statusError,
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
                                                    .clip(RoundedCornerShape(WesalDimens.RadiusXs))
                                                    .background(if (isMine) tokens.onAccentSolid.copy(alpha = 0.12f) else tokens.surfaceInput)
                                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                            )
                                        } else if (voiceTranscriptState?.error != null && canTranscribe) {
                                            Surface(
                                                onClick = onTranscribeAudio,
                                                shape = RoundedCornerShape(WesalDimens.RadiusXs),
                                                color = tokens.statusError.copy(alpha = 0.14f),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(
                                                    text = "تعذر التفريغ • إعادة المحاولة",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.statusError,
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
                                                .clip(RoundedCornerShape(WesalDimens.RadiusSm))
                                                .background(if (isMine) tokens.onAccentSolid.copy(alpha = 0.20f) else tokens.accentSoft),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Description,
                                                contentDescription = null,
                                                tint = if (isMine) tokens.onAccentSolid else tokens.accentInk,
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
                                                    .background(if (isMine) tokens.onAccentSolid.copy(alpha = 0.20f) else tokens.accentSoft),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.LocationOn,
                                                    contentDescription = null,
                                                    tint = if (isMine) tokens.onAccentSolid else tokens.accentInk,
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
                                        tint = tokens.statusWarning,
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
                                        !message.sendFailedError.isNullOrBlank() || message.deliveryStatus == "FAILED" -> -1
                                        message.pendingSync || message.deliveryStatus == "SENDING" || message.deliveryStatus == "PENDING" -> 0
                                        readByOther -> 2
                                        deliveredToOther -> 1
                                        else -> 3
                                    }
                                    AnimatedContent(
                                        targetState = deliveryStage,
                                        transitionSpec = { WesalMotion.fabSwapTransition },
                                        label = "textDeliveryStage",
                                    ) { stage ->
                                        Icon(
                                            imageVector = when (stage) {
                                                -1 -> Icons.Rounded.ErrorOutline
                                                0 -> Icons.Rounded.Schedule
                                                1, 2 -> Icons.Rounded.DoneAll
                                                else -> Icons.Rounded.Done
                                            },
                                            contentDescription = when (stage) {
                                                -1 -> "تعذر الإرسال"
                                                0 -> "قيد الإرسال"
                                                2 -> "تمت القراءة"
                                                1 -> "تم التسليم"
                                                else -> "تم الإرسال"
                                            },
                                            tint = when (stage) {
                                                -1 -> tokens.statusError
                                                2 -> glass.readCheckSky
                                                else -> subTextColor
                                            },
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (isMine && !message.deleted && (uploadProgress != null || !message.sendFailedError.isNullOrBlank() || message.deliveryStatus == "FAILED")) {
                            Spacer(modifier = Modifier.height(5.dp))
                            if (!message.sendFailedError.isNullOrBlank() || message.deliveryStatus == "FAILED") {
                                Surface(
                                    shape = RoundedCornerShape(WesalDimens.RadiusXs),
                                    color = tokens.statusError.copy(alpha = 0.22f),
                                    modifier = innerTextPad.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = tokens.onAccentSolid,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = message.sendFailedError?.takeIf { it.isNotBlank() } ?: "تعذر إرسال الرسالة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.onAccentSolid,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (onRetryUpload != null) {
                                            Text(
                                                text = "إعادة",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.onAccentSolid,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(tokens.onAccentSolid.copy(alpha = 0.2f))
                                                    .clickable(onClick = onRetryUpload)
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                                    .testTag("bubble_retry_send_${message.id}"),
                                            )
                                        }
                                        if (onCancelUpload != null) {
                                            Text(
                                                text = "حذف",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.onAccentSolid.copy(alpha = 0.9f),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable(onClick = onCancelUpload)
                                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                                                    .testTag("bubble_cancel_send_${message.id}"),
                                            )
                                        }
                                    }
                                }
                            } else if (uploadProgress != null) {
                                Column(
                                    modifier = innerTextPad.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = uploadProgress.formattedHeaderLabel(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.onAccentSolid.copy(alpha = 0.9f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (onCancelUpload != null) {
                                            Text(
                                                text = "إلغاء",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.onAccentSolid,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable(onClick = onCancelUpload)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    .testTag("bubble_cancel_upload_${message.id}"),
                                            )
                                        }
                                    }
                                    if (uploadProgress.isIndeterminate) {
                                        LinearProgressIndicator(
                                            color = tokens.onAccentSolid,
                                            trackColor = tokens.onAccentSolid.copy(alpha = 0.24f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(CircleShape),
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            progress = { uploadProgress.fraction.coerceIn(0f, 1f) },
                                            color = tokens.onAccentSolid,
                                            trackColor = tokens.onAccentSolid.copy(alpha = 0.24f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(CircleShape),
                                        )
                                    }
                                }
                            }
                        }

                        if (replyCount > 0 && !message.deleted) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(WesalDimens.RadiusXs))
                                    .background(if (isMine) tokens.onAccentSolid.copy(alpha = 0.16f) else tokens.accentSoft)
                                    .clickable(onClick = onOpenThread)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forum,
                                    contentDescription = null,
                                    tint = if (isMine) tokens.onAccentSolid else tokens.accentInk,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (replyCount == 1) "رد واحد • عرض السلسلة" else "$replyCount ردود • عرض السلسلة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isMine) tokens.onAccentSolid else tokens.accentInk,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                // Inline separate translation sub-card (always preserves original message above)
                AnimatedVisibility(
                    visible = translationState != null && !message.deleted,
                    enter = WesalMotion.bannerEnter,
                    exit = WesalMotion.bannerExit,
                ) {
                    if (translationState != null) {
                        val langs = listOf("العربية", "الإنجليزية", "الفرنسية", "الإسبانية", "التركية")
                        WesalPanel(
                            shape = RoundedCornerShape(WesalDimens.RadiusLg),
                            containerColor = tokens.surfaceGrouped,
                            elevation = WesalDimens.ElevationMedium,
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
                                            tint = tokens.accentInk,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "مترجمة إلى ${translationState.targetLang}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tokens.accentInk,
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
                                                    tint = tokens.accentInk,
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
                                                tint = tokens.inkSecondary,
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
                                        WesalFilterPill(
                                            label = lang,
                                            selected = selected,
                                            onClick = { onChangeTranslationLang(lang) },
                                            modifier = Modifier.testTag("translate_lang_chip_$lang"),
                                        )
                                    }
                                }

                                when {
                                    translationState.isLoading -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(vertical = 4.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = tokens.accentInk,
                                            )
                                            Text(
                                                text = "جارٍ الترجمة…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.inkSecondary,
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
                                                color = tokens.statusError,
                                                modifier = Modifier.weight(1f),
                                            )
                                            TextButton(onClick = { onChangeTranslationLang(translationState.targetLang) }) {
                                                Text("إعادة", color = tokens.accentInk)
                                            }
                                        }
                                    }
                                    translationState.translatedText.isNotBlank() -> {
                                        Text(
                                            text = translationState.translatedText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = tokens.inkPrimary,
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
                    enter = WesalMotion.modalEnter,
                    exit = WesalMotion.modalExit,
                ) {
                    FlowRow(
                        modifier = Modifier.padding(top = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        reactions.forEach { (emoji, count) ->
                            val myReacted = message.reactions[currentUserId] == emoji
                            Surface(
                                shape = RoundedCornerShape(WesalDimens.RadiusMd),
                                color = if (myReacted) tokens.accentSoft else tokens.surfaceGrouped,
                                border = BorderStroke(
                                    WesalDimens.HairlineWidth,
                                    if (myReacted) tokens.accentInk.copy(alpha = 0.55f) else tokens.borderHairline,
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(WesalDimens.RadiusMd))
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
                                            color = if (myReacted) tokens.onAccentSoft else tokens.inkPrimary,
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
    val tokens = WesalThemeTokens.colors
    val isMine = message.senderId == currentUserId
    var expandedReactions by remember { mutableStateOf(false) }
    var visibleAnim by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visibleAnim = true }
    val scaleAnim by animateFloatAsState(
        targetValue = if (visibleAnim) 1f else 0.92f,
        animationSpec = WesalMotion.snappySpring(),
        label = "contextScale",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(
            LocalWesalSky provides null,
            LocalWesalInsideSkySource provides false,
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.mediaScrim)
                .systemBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!message.deleted) {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(30.dp),
                        containerColor = tokens.surfaceElevated,
                        elevation = WesalDimens.ElevationHigh,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                QuickReactionEmojis.forEach { emoji ->
                                    val selected = message.reactions[currentUserId] == emoji
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) tokens.accentSoft else Color.Transparent)
                                            .then(
                                                if (selected) Modifier.border(WesalDimens.HairlineWidth, tokens.accentInk.copy(alpha = 0.55f), CircleShape)
                                                else Modifier
                                            )
                                            .clickable { onReact(emoji) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(text = emoji, fontSize = 20.sp)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(tokens.accentSoft)
                                        .clickable { expandedReactions = !expandedReactions },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (expandedReactions) Icons.Rounded.Close else Icons.Rounded.Add,
                                        contentDescription = "المزيد من التفاعلات",
                                        tint = tokens.accentInk,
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
                                                    if (selected) tokens.accentSoft else Color.Transparent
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
                    shape = RoundedCornerShape(WesalDimens.RadiusXl),
                    containerColor = tokens.surfaceElevated,
                    elevation = WesalDimens.ElevationMedium,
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
                            color = tokens.accentInk,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = when {
                                message.deleted -> "🚫 رسالة محذوفة"
                                message.ephemeral && !isMine -> "وسائط للعرض لمرة واحدة"
                                message.resolvedType() == MessageType.LOCATION -> "موقع: ${message.locationLabel ?: "موقع مشارَك"}"
                                message.resolvedType() == MessageType.POLL -> "استطلاع: ${message.pollQuestion ?: message.text}"
                                message.resolvedType() == MessageType.VIDEO -> message.text.ifBlank { "مقطع فيديو" }
                                message.text.isNotBlank() -> message.text
                                message.resolvedType() == MessageType.IMAGE -> "صورة"
                                message.resolvedType() == MessageType.AUDIO -> "رسالة صوتية"
                                message.resolvedType() == MessageType.FILE -> message.fileName ?: "ملف"
                                else -> "رسالة"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.inkPrimary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                FrostedGlassSurface(
                    shape = RoundedCornerShape(WesalDimens.RadiusXl),
                    containerColor = tokens.surfaceElevated,
                    elevation = WesalDimens.ElevationHigh,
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
                            ContextMenuItem(Icons.AutoMirrored.Rounded.Reply, "رد", tokens.accentInk, onClick = onReply)
                            WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                            ContextMenuItem(Icons.Rounded.Forum, "فتح سلسلة الردود", tokens.inkSecondary, onClick = onOpenThread)
                            if (message.text.isNotBlank()) {
                                WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                                ContextMenuItem(Icons.Rounded.ContentCopy, "نسخ النص", tokens.inkSecondary, onClick = onCopy)
                                if (aiOptInEnabled) {
                                    WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                                    ContextMenuItem(Icons.Rounded.Translate, "ترجمة ذكية", tokens.accentInk, onClick = onTranslateMessage)
                                    if (onSummarizeMessage != null && message.text.length >= 120) {
                                        WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                                        ContextMenuItem(Icons.Rounded.AutoAwesome, "تلخيص واستخلاص النقاط", tokens.accentInk, onClick = onSummarizeMessage)
                                    }
                                }
                            }
                            WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                            ContextMenuItem(Icons.AutoMirrored.Rounded.Forward, "إعادة توجيه", tokens.inkSecondary, onClick = onForward)
                            if (isMine && message.resolvedType() == MessageType.TEXT) {
                                WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                                ContextMenuItem(Icons.Rounded.Edit, "تعديل الرسالة", tokens.accentInk, onClick = onEdit)
                            }
                            if (message.editHistory.isNotEmpty()) {
                                WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                                ContextMenuItem(Icons.Rounded.History, "سجل التعديلات (${message.editHistory.size})", tokens.inkSecondary, onClick = onViewEditHistory)
                            }
                            WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                            ContextMenuItem(
                                Icons.Rounded.Star,
                                if (message.important) "إزالة تمييز الأهمية" else "تمييز كرسالة مهمة",
                                tokens.statusWarning,
                                onClick = onToggleImportant,
                            )
                            WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                            ContextMenuItem(
                                Icons.Rounded.PushPin,
                                if (isPinned) "إلغاء تثبيت الرسالة" else "تثبيت الرسالة",
                                tokens.inkSecondary,
                                onClick = onPinToggle,
                            )
                            WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                            ContextMenuItem(
                                Icons.Rounded.Star,
                                if (isBookmarked) "إزالة من المفضلة" else "حفظ في المفضلة",
                                if (isBookmarked) tokens.statusWarning else tokens.inkSecondary,
                                onClick = onBookmarkToggle,
                            )
                            WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                            ContextMenuItem(Icons.Rounded.Alarm, "تذكير لاحقاً", tokens.inkSecondary, onClick = onSetReminder)
                            WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                            ContextMenuItem(Icons.Rounded.CheckBox, "تحديد متعدد", tokens.inkSecondary, onClick = onSelect)
                        }
                        if (isMine && !message.deleted) {
                            WesalListDivider(startIndent = 16.dp, endIndent = 16.dp)
                            ContextMenuItem(
                                icon = Icons.Rounded.Delete,
                                label = "حذف لدى الجميع",
                                tint = tokens.statusError,
                                isDestructive = true,
                                onClick = onDelete,
                            )
                        }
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
    tint: Color,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val tokens = WesalThemeTokens.colors
    val labelColor = if (isDestructive) tokens.statusError else tokens.inkPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = WesalDimens.TouchMin)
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
    val tokens = WesalThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val hasText = text.isNotBlank()
    val canSend = hasText || hasAttachments
    val isEditing = editingMessage != null
    val actionInteractionSource = remember { MutableInteractionSource() }
    val isActionPressed by actionInteractionSource.collectIsPressedAsState()
    val actionScale by animateFloatAsState(
        targetValue = if (isActionPressed) WesalMotion.PressScaleButton else 1f,
        animationSpec = WesalMotion.snappySpring(),
        label = "sendActionScale",
    )
    val composerBorderColor by animateColorAsState(
        targetValue = when {
            isEditing -> tokens.accentInk.copy(alpha = 0.60f)
            canSend -> tokens.accentInk.copy(alpha = 0.42f)
            tokens.isDark -> tokens.rimHighlight.copy(alpha = 0.55f)
            else -> tokens.borderHairline
        },
        animationSpec = WesalMotion.fastTween(),
        label = "composerBorderTint",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(tokens.surfaceBase.copy(alpha = 0.97f))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        WesalListDivider(startIndent = 0.dp, endIndent = 0.dp)
        AnimatedVisibility(
            visible = replyingTo != null || editingMessage != null,
            enter = WesalMotion.bannerEnter,
            exit = WesalMotion.bannerExit,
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
                            .background(tokens.accentInk, RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.accentInk,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onCancelReplyOrEdit, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إلغاء",
                            tint = tokens.inkSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                WesalListDivider(startIndent = 0.dp, endIndent = 0.dp)
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            val isNarrow = maxWidth < 360.dp
            val pillIconWidth = WesalDimens.TouchMin

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(WesalDimens.RadiusPill))
                        .background(tokens.surfaceInput)
                        .border(WesalDimens.HairlineWidth, composerBorderColor, RoundedCornerShape(WesalDimens.RadiusPill))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    IconButton(
                        onClick = onToggleEmojiDrawer,
                        modifier = Modifier
                            .defaultMinSize(minWidth = pillIconWidth, minHeight = 48.dp)
                            .size(width = pillIconWidth, height = 48.dp)
                            .testTag("emoji_drawer_button"),
                    ) {
                        Icon(
                            imageVector = if (showEmojiDrawer) Icons.Rounded.Keyboard else Icons.Rounded.Mood,
                            contentDescription = "الرموز التعبيرية",
                            tint = if (showEmojiDrawer) tokens.accentInk else tokens.inkSecondary,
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
                                color = tokens.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = text,
                            onValueChange = onTextChange,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = tokens.inkPrimary,
                            ),
                            cursorBrush = SolidColor(tokens.accentInk),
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
                                    .size(width = pillIconWidth, height = 48.dp)
                                    .testTag("schedule_message_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = "جدولة الرسالة",
                                    tint = tokens.accentInk,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                        if (!hasText && isSpeechSupported && onToggleDictation != null && !isNarrow) {
                            IconButton(
                                onClick = onToggleDictation,
                                modifier = Modifier
                                    .size(width = pillIconWidth, height = 48.dp)
                                    .testTag("dictation_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = if (isDictating) "إيقاف الإملاء الصوتي" else "تحويل الكلام إلى نص",
                                    tint = if (isDictating) tokens.statusError else tokens.inkSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (showAttachButton) {
                            IconButton(
                                onClick = onAttachClick,
                                modifier = Modifier
                                    .size(width = pillIconWidth, height = 48.dp)
                                    .testTag("attach_media_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AttachFile,
                                    contentDescription = "خيارات ومرفقات المحادثة",
                                    tint = tokens.inkSecondary,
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
                    .shadow(3.dp, CircleShape, clip = false, ambientColor = tokens.shadowAmbient, spotColor = tokens.shadowAmbient)
                    .clip(CircleShape)
                    .background(tokens.accentSolid)
                    .border(WesalDimens.HairlineWidth, tokens.onAccentSolid.copy(alpha = 0.22f), CircleShape),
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
                            transitionSpec = { WesalMotion.fabSwapTransition },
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
                                tint = tokens.onAccentSolid,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
            }
        }

        AnimatedVisibility(
            visible = showEmojiDrawer,
            enter = WesalMotion.bannerEnter,
            exit = WesalMotion.bannerExit,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                WesalListDivider(startIndent = 0.dp, endIndent = 0.dp)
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
