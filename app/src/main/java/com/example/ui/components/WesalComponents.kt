package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.media.MediaCompressor
import com.example.data.model.AvatarFramePreset
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.LocalWesalColors
import com.example.ui.theme.WallpaperPreset
import com.example.ui.theme.WesalDimens
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

@Composable
fun AuroraGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = LocalWesalColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.canvasBase),
        content = content,
    )
}

@Composable
fun FrostedGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(WesalDimens.RadiusLg),
    containerColor: Color = LocalWesalColors.current.glassHigh,
    borderHighlight: Boolean = true,
    @Suppress("UNUSED_PARAMETER")
    elevation: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val borderColor = if (borderHighlight) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }
    val baseMod = modifier
        .clip(shape)
        .background(containerColor)
        .border(BorderStroke(WesalDimens.HairlineWidth, borderColor), shape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(modifier = baseMod, content = content)
    }
}

@Composable
fun GlassIconContainer(
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    backgroundColor: Color = tint.copy(alpha = 0.11f),
    containerSize: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    shape: Shape = RoundedCornerShape(WesalDimens.RadiusSm),
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(containerSize)
            .clip(shape)
            .background(backgroundColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun GlassGradientButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(WesalDimens.RadiusMd),
        contentPadding = PaddingValues(horizontal = 20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f),
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = modifier.height(48.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

data class DockTabItem(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0,
    val testTag: String,
)

@Composable
fun FloatingGlassBottomDock(
    items: List<DockTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalWesalColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = glass.canvasSecondary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(
                thickness = WesalDimens.DividerThickness,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WesalDimens.BottomBarHeight)
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    GlassNavDockItem(
                        label = item.title,
                        icon = if (selectedIndex == index) item.selectedIcon else item.unselectedIcon,
                        selected = selectedIndex == index,
                        badgeCount = item.badgeCount,
                        barBg = glass.canvasSecondary,
                        onClick = { onSelect(index) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(item.testTag),
                    )
                }
            }
        }
    }
}

@Composable
fun GlassNavDockItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    barBg: Color = LocalWesalColors.current.canvasSecondary,
) {
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = tween(180),
        label = "dockIndicatorBg",
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 54.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 460f),
        label = "dockIndicatorWidth",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "dockIconScale",
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(160),
        label = "dockIconTint",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(160),
        label = "dockLabelTint",
    )

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = WesalDimens.TouchMin)
            .clip(RoundedCornerShape(WesalDimens.RadiusMd))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .width(54.dp)
                .height(28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(indicatorWidth)
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(indicatorColor),
            )
            BadgedBox(
                badge = {
                    if (badgeCount > 0) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White,
                            modifier = Modifier.border(1.5.dp, barBg, CircleShape),
                        ) {
                            Text(
                                text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                },
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconColor,
                    modifier = Modifier
                        .size(WesalDimens.IconLg)
                        .graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        },
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = labelColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun WesalAvatar(
    name: String,
    colorIndex: Int = abs(name.hashCode()) % AvatarPalette.size,
    size: Dp = WesalDimens.AvatarRow,
    online: Boolean = false,
    isGroup: Boolean = false,
    isSavedMessages: Boolean = false,
    photoBase64: String? = null,
    modifier: Modifier = Modifier,
    framePreset: AvatarFramePreset = AvatarFramePreset.CLASSIC,
    frameGapColor: Color? = null,
    photoUrl: String? = null,
) {
    val primaryColor = if (isSavedMessages) MaterialTheme.colorScheme.primary else AvatarPalette[abs(colorIndex) % AvatarPalette.size]
    val secondaryColor = if (isSavedMessages) MaterialTheme.colorScheme.tertiary else AvatarPalette[(abs(colorIndex) + 3) % AvatarPalette.size]
    val initials = rememberInitials(name, isGroup)
    val glass = LocalWesalColors.current
    val resolvedGapColor = frameGapColor ?: glass.canvasSecondary
    val hasCustomFrame = !isSavedMessages && framePreset != AvatarFramePreset.CLASSIC
    val outerRingWidth = if (hasCustomFrame) (size.value * 0.056f).dp.coerceIn(2.dp, 4.dp) else 0.8.dp
    val innerGapWidth = if (hasCustomFrame) (size.value * 0.028f).dp.coerceIn(1.2.dp, 2.2.dp) else 0.dp
    val avatarBitmap by androidx.compose.runtime.produceState(
        initialValue = if (isSavedMessages) null else MediaCompressor.getCachedBitmap(photoBase64),
        key1 = photoBase64,
        key2 = isSavedMessages,
    ) {
        value = if (isSavedMessages || photoBase64.isNullOrBlank()) {
            null
        } else {
            MediaCompressor.decodeBase64ToBitmapAsync(photoBase64)
        }
    }

    val frameBrush = if (hasCustomFrame) {
        Brush.sweepGradient(
            colors = listOf(
                Color(framePreset.startColorLong),
                Color(framePreset.endColorLong),
                Color(framePreset.startColorLong).copy(alpha = 0.88f),
                Color(framePreset.endColorLong),
                Color(framePreset.startColorLong),
            )
        )
    } else {
        val rim = MaterialTheme.colorScheme.outlineVariant
        Brush.linearGradient(colors = listOf(rim, rim))
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(outerRingWidth, frameBrush, CircleShape)
                .then(
                    if (hasCustomFrame) {
                        Modifier
                            .padding(outerRingWidth)
                            .clip(CircleShape)
                            .background(resolvedGapColor)
                            .padding(innerGapWidth)
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(primaryColor, secondaryColor),
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = avatarBitmap
            val cleanPhotoUrl = photoUrl?.trim()?.takeIf { it.isNotEmpty() }
            val fallbackContent: @Composable () -> Unit = {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (isGroup && name.isBlank()) {
                    Icon(
                        imageVector = Icons.Rounded.Group,
                        contentDescription = "مجموعة",
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.46f),
                    )
                } else {
                    Text(
                        text = initials,
                        color = Color.White,
                        style = when {
                            size >= 72.dp -> MaterialTheme.typography.headlineSmall
                            size >= 52.dp -> MaterialTheme.typography.titleLarge
                            else -> MaterialTheme.typography.titleMedium
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (isSavedMessages) {
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = "الرسائل المحفوظة",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.46f),
                )
            } else if (cleanPhotoUrl != null) {
                val context = LocalContext.current
                SubcomposeAsyncImage(
                    model = remember(cleanPhotoUrl) {
                        ImageRequest.Builder(context)
                            .data(cleanPhotoUrl)
                            .crossfade(true)
                            .build()
                    },
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { fallbackContent() },
                    error = { fallbackContent() },
                )
            } else {
                fallbackContent()
            }
        }
        if (online && !isSavedMessages) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size.value * 0.25f).dp.coerceIn(10.dp, 16.dp))
                    .clip(CircleShape)
                    .background(glass.onlinePulse)
                    .border(2.dp, resolvedGapColor, CircleShape)
            )
        }
    }
}

private fun rememberInitials(name: String, isGroup: Boolean): String {
    val clean = name.trim()
    if (clean.isEmpty()) return if (isGroup) "م" else "و"
    val parts = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
    return if (parts.size >= 2) {
        "${parts[0].first()}${parts[1].first()}"
    } else {
        clean.take(2)
    }
}

@Composable
fun SegmentedStatusRing(
    segmentCount: Int,
    hasUnseen: Boolean,
    size: Dp = 60.dp,
    content: @Composable () -> Unit,
) {
    val glass = LocalWesalColors.current
    val count = segmentCount.coerceAtLeast(1)
    val unseenColor = MaterialTheme.colorScheme.primary
    val unseenSecondary = MaterialTheme.colorScheme.tertiary
    val unseenBrush = Brush.sweepGradient(
        colors = listOf(unseenColor, unseenSecondary, unseenColor)
    )
    val seenBrush = Brush.sweepGradient(
        colors = listOf(glass.statusSeenMuted.copy(alpha = 0.5f), glass.statusSeenMuted.copy(alpha = 0.5f))
    )

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 2.5.dp.toPx()
            val gapDegrees = if (count == 1) 0f else 10f
            val sweepPerSegment = (360f - count * gapDegrees) / count
            for (i in 0 until count) {
                val startAngle = -90f + i * (sweepPerSegment + gapDegrees)
                drawArc(
                    brush = if (hasUnseen) unseenBrush else seenBrush,
                    startAngle = startAngle,
                    sweepAngle = sweepPerSegment,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Box(modifier = Modifier.size(size - 8.dp), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
fun ChatAuroraWallpaper(
    preset: WallpaperPreset = LocalWesalColors.current.wallpaperPreset,
    modifier: Modifier = Modifier,
) {
    val glass = LocalWesalColors.current
    val dotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (glass.isDark) 0.032f else 0.035f)
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val bgBrush = Brush.verticalGradient(
                    colors = listOf(
                        glass.canvasBase,
                        preset.primaryTint,
                        preset.secondaryTint,
                        glass.canvasBase,
                    )
                )
                val step = 28.dp.toPx()
                val radius = 1.1.dp.toPx()
                onDrawBehind {
                    drawRect(brush = bgBrush)
                    var y = step / 2f
                    while (y < size.height) {
                        var x = step / 2f
                        while (x < size.width) {
                            drawCircle(
                                color = dotColor,
                                radius = radius,
                                center = Offset(x, y),
                            )
                            x += step
                        }
                        y += step
                    }
                }
            }
    )
}

@Composable
fun AnimatedTypingDots(
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "typingDots")
    val dotOffsets = List(3) { index ->
        transition.animateFloat(
            initialValue = 0f,
            targetValue = -3.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 450, delayMillis = index * 130, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dot$index",
        )
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dotOffsets.forEach { offsetState ->
            Box(
                modifier = Modifier
                    .size(4.5.dp)
                    .graphicsLayer { translationY = offsetState.value }
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun WaveformBars(
    amplitudes: List<Long>,
    progress: Float,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER")
    isPlaying: Boolean = false,
    height: Dp = 20.dp,
    maxBarHeightDp: Float = 18f,
    onSeek: ((Float) -> Unit)? = null,
) {
    val bars = if (amplitudes.isEmpty()) List(26) { 18L } else amplitudes
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val seekModifier = if (onSeek != null) {
        Modifier
            .pointerInput(onSeek, isRtl) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val raw = (offset.x / w).coerceIn(0f, 1f)
                    onSeek(if (isRtl) 1f - raw else raw)
                }
            }
            .pointerInput(onSeek, isRtl) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val raw = (change.position.x / w).coerceIn(0f, 1f)
                    onSeek(if (isRtl) 1f - raw else raw)
                }
            }
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .height(height)
            .then(seekModifier),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        bars.forEachIndexed { index, amp ->
            val fraction = (index + 1).toFloat() / bars.size.toFloat()
            val isActive = fraction <= progress
            val color by animateColorAsState(
                targetValue = if (isActive) activeColor else inactiveColor,
                animationSpec = tween(durationMillis = 100),
                label = "waveBarColor",
            )
            val span = (maxBarHeightDp - 3.5f).coerceAtLeast(4f)
            val barHeight = (3.5f + (amp.coerceIn(8L, 100L) / 100f) * span).coerceIn(3.5f, maxBarHeightDp).dp
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(barHeight)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    onActionClick: (() -> Unit)? = null,
    isError: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val accent = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isError) Icons.Rounded.ErrorOutline else icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                Spacer(modifier = Modifier.height(18.dp))
                GlassGradientButton(
                    text = actionLabel,
                    icon = actionIcon,
                    onClick = onActionClick,
                )
            }
        }
    }
}

@Composable
fun GlassSkeletonList(
    count: Int = 5,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "skeletonPulse")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    val baseFill = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = modifier.fillMaxWidth()) {
        repeat(count) { idx ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WesalDimens.RowHorizontal, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(WesalDimens.AvatarRow)
                        .clip(CircleShape)
                        .background(baseFill.copy(alpha = alpha * 0.28f))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (idx % 2 == 0) 0.42f else 0.56f)
                            .height(13.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(baseFill.copy(alpha = alpha * 0.28f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(baseFill.copy(alpha = alpha * 0.18f))
                    )
                }
            }
            if (idx < count - 1) {
                HorizontalDivider(
                    thickness = WesalDimens.DividerThickness,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(start = 76.dp, end = 16.dp),
                )
            }
        }
    }
}

fun formatTimeShort(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return ""
    val fmt = SimpleDateFormat("hh:mm a", Locale("ar"))
    return fmt.format(date)
}

fun formatChatListTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return ""
    val calNow = Calendar.getInstance()
    val calMsg = Calendar.getInstance().apply { time = date }
    return if (
        calNow.get(Calendar.YEAR) == calMsg.get(Calendar.YEAR) &&
        calNow.get(Calendar.DAY_OF_YEAR) == calMsg.get(Calendar.DAY_OF_YEAR)
    ) {
        SimpleDateFormat("hh:mm a", Locale("ar")).format(date)
    } else {
        SimpleDateFormat("dd/MM", Locale("ar")).format(date)
    }
}

fun formatDateSeparator(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "اليوم"
    val calNow = Calendar.getInstance()
    val calMsg = Calendar.getInstance().apply { time = date }
    val sameYear = calNow.get(Calendar.YEAR) == calMsg.get(Calendar.YEAR)
    val dayDiff = calNow.get(Calendar.DAY_OF_YEAR) - calMsg.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> "اليوم"
        sameYear && dayDiff == 1 -> "أمس"
        sameYear -> SimpleDateFormat("d MMMM", Locale("ar")).format(date)
        else -> SimpleDateFormat("d MMMM yyyy", Locale("ar")).format(date)
    }
}

fun formatLastSeen(online: Boolean, lastSeenAt: Timestamp?): String {
    if (online) return "متصل الآن"
    val date = lastSeenAt?.toDate() ?: return "متصل عبر وصال"
    val diffMinutes = ((System.currentTimeMillis() - date.time) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMinutes < 2L -> "آخر ظهور قبل لحظات"
        diffMinutes < 60L -> "آخر ظهور منذ $diffMinutes د"
        diffMinutes < 1440L -> "آخر ظهور الساعة ${SimpleDateFormat("hh:mm a", Locale("ar")).format(date)}"
        else -> "آخر ظهور ${SimpleDateFormat("dd/MM", Locale("ar")).format(date)}"
    }
}

fun formatDurationMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

fun formatDurationSeconds(seconds: Long): String {
    val mins = seconds / 60L
    val secs = seconds % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

fun formatFileSize(bytes: Long?): String {
    val b = bytes ?: return ""
    return if (b < 1024) "$b B" else "${b / 1024} KB"
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF5B7CFA)): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}
