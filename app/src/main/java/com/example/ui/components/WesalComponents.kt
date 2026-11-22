package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.data.media.MediaCompressor
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.LocalWesalColors
import com.example.ui.theme.WallpaperPreset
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
            .drawWithCache {
                val bgBrush = if (glass.isDark) {
                    Brush.verticalGradient(
                        colors = listOf(
                            glass.canvasBase,
                            glass.canvasSecondary,
                            glass.wallpaperPreset.primaryTint.copy(alpha = 0.28f),
                            glass.canvasBase,
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            glass.canvasBase,
                            glass.wallpaperPreset.primaryTint.copy(alpha = 0.36f),
                            glass.wallpaperPreset.secondaryTint.copy(alpha = 0.24f),
                            glass.canvasBase,
                        )
                    )
                }
                val c1 = Offset(size.width * 0.86f, size.height * 0.08f)
                val r1 = (size.width * 0.72f).coerceAtLeast(1f)
                val orb1Brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to glass.orbViolet.copy(alpha = if (glass.isDark) 0.26f else 0.36f),
                        0.48f to glass.orbViolet.copy(alpha = if (glass.isDark) 0.09f else 0.14f),
                        1.0f to Color.Transparent,
                    ),
                    center = c1,
                    radius = r1,
                )
                val c2 = Offset(size.width * 0.12f, size.height * 0.38f)
                val r2 = (size.width * 0.66f).coerceAtLeast(1f)
                val orb2Brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to glass.orbBlue.copy(alpha = if (glass.isDark) 0.22f else 0.34f),
                        0.48f to glass.orbBlue.copy(alpha = if (glass.isDark) 0.08f else 0.12f),
                        1.0f to Color.Transparent,
                    ),
                    center = c2,
                    radius = r2,
                )
                val c3 = Offset(size.width * 0.78f, size.height * 0.86f)
                val r3 = (size.width * 0.68f).coerceAtLeast(1f)
                val orb3Brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to glass.orbIndigo.copy(alpha = if (glass.isDark) 0.20f else 0.30f),
                        0.48f to glass.orbIndigo.copy(alpha = if (glass.isDark) 0.07f else 0.10f),
                        1.0f to Color.Transparent,
                    ),
                    center = c3,
                    radius = r3,
                )
                val topSheenBrush = Brush.linearGradient(
                    colors = listOf(
                        glass.emeraldGlow.copy(alpha = if (glass.isDark) 0.06f else 0.04f),
                        Color.Transparent,
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width * 0.75f, size.height * 0.35f),
                )
                onDrawBehind {
                    drawRect(brush = bgBrush)
                    drawCircle(brush = orb1Brush, radius = r1, center = c1)
                    drawCircle(brush = orb2Brush, radius = r2, center = c2)
                    drawCircle(brush = orb3Brush, radius = r3, center = c3)
                    drawRect(brush = topSheenBrush)
                }
            },
        content = content,
    )
}

@Composable
fun FrostedGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = LocalWesalColors.current.glassHigh,
    borderHighlight: Boolean = true,
    elevation: Dp = 8.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = LocalWesalColors.current
    val borderBrush = remember(glass.glassBorderHighlight, glass.glassBorderBottom, glass.glassBorderSubtle) {
        Brush.verticalGradient(
            colors = listOf(
                glass.glassBorderHighlight,
                glass.glassBorderSubtle,
                glass.glassBorderBottom,
            )
        )
    }
    val cappedElevation = if (elevation >= 4.dp) elevation.coerceAtMost(8.dp) else 0.dp
    val baseMod = modifier
        .then(
            if (cappedElevation > 0.dp) {
                Modifier.shadow(
                    elevation = cappedElevation,
                    shape = shape,
                    clip = false,
                    ambientColor = if (glass.isDark) glass.emeraldGlow.copy(alpha = 0.20f) else glass.glassShadow,
                    spotColor = if (glass.isDark) glass.emeraldGlow.copy(alpha = 0.24f) else glass.glassShadow,
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .background(containerColor)
        .then(
            if (borderHighlight) Modifier.border(BorderStroke(1.1.dp, borderBrush), shape)
            else Modifier.border(BorderStroke(0.85.dp, glass.glassBorderSubtle), shape)
        )
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(modifier = baseMod, content = content)
    }
}

@Composable
fun GlassIconContainer(
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    backgroundColor: Color = tint.copy(alpha = 0.16f),
    containerSize: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    shape: Shape = RoundedCornerShape(14.dp),
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(containerSize)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        backgroundColor,
                        tint.copy(alpha = 0.08f),
                    )
                )
            )
            .border(0.9.dp, tint.copy(alpha = 0.32f), shape),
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
    val glass = LocalWesalColors.current
    val gradient = if (enabled) {
        Brush.linearGradient(listOf(glass.sentBubbleStart, glass.sentBubbleEnd))
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f),
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f),
            )
        )
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = Color.White.copy(alpha = 0.65f),
        ),
        modifier = modifier
            .height(52.dp)
            .then(
                if (enabled) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(18.dp),
                        ambientColor = glass.emeraldGlow.copy(alpha = 0.45f),
                        spotColor = glass.emeraldGlow.copy(alpha = 0.45f),
                    )
                } else Modifier
            )
            .clip(RoundedCornerShape(18.dp))
            .background(gradient)
            .border(
                width = 1.dp,
                color = if (enabled) Color.White.copy(alpha = 0.28f) else glass.glassBorderSubtle,
                shape = RoundedCornerShape(18.dp),
            ),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(21.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        FrostedGlassSurface(
            shape = RoundedCornerShape(30.dp),
            containerColor = glass.glassHigh,
            elevation = 12.dp,
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    GlassNavDockItem(
                        label = item.title,
                        icon = if (selectedIndex == index) item.selectedIcon else item.unselectedIcon,
                        selected = selectedIndex == index,
                        badgeCount = item.badgeCount,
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
) {
    val glass = LocalWesalColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = if (glass.isDark) 0.18f else 0.14f)
        } else {
            Color.Transparent
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dockBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dockTint",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.09f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dockScale",
    )

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(bgColor)
            .then(
                if (selected) Modifier.border(
                    width = 0.9.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(22.dp),
                ) else Modifier
            )
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .width(if (selected) 18.dp else 0.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
        Box(
            modifier = Modifier.height(26.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier
                    .size(23.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 10.dp, y = (-3).dp)
                        .widthIn(min = 17.dp)
                        .height(17.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .border(1.5.dp, glass.canvasBase, RoundedCornerShape(9.dp))
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = contentColor,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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
    size: Dp = 50.dp,
    online: Boolean = false,
    isGroup: Boolean = false,
    isSavedMessages: Boolean = false,
    photoBase64: String? = null,
    modifier: Modifier = Modifier,
) {
    val primaryColor = if (isSavedMessages) MaterialTheme.colorScheme.primary else AvatarPalette[abs(colorIndex) % AvatarPalette.size]
    val secondaryColor = if (isSavedMessages) MaterialTheme.colorScheme.secondary else AvatarPalette[(abs(colorIndex) + 3) % AvatarPalette.size]
    val initials = rememberInitials(name, isGroup)
    val glass = LocalWesalColors.current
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

    val pulseScale = if (online) {
        val infiniteTransition = rememberInfiniteTransition(label = "onlinePulse")
        val scale by infiniteTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.14f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "onlineScale",
        )
        scale
    } else 1f

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(primaryColor, secondaryColor),
                    )
                )
                .border(1.5.dp, Color.White.copy(alpha = 0.78f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = avatarBitmap
            if (isSavedMessages) {
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = "الرسائل المحفوظة",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.48f),
                )
            } else if (bmp != null) {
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
                    modifier = Modifier.size(size * 0.48f),
                )
            } else {
                Text(
                    text = initials,
                    color = Color.White,
                    style = when {
                        size >= 72.dp -> MaterialTheme.typography.headlineSmall
                        size >= 54.dp -> MaterialTheme.typography.titleLarge
                        else -> MaterialTheme.typography.titleMedium
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (online && !isSavedMessages) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size.value * 0.27f).dp.coerceIn(11.dp, 18.dp))
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
                    .clip(CircleShape)
                    .background(glass.onlinePulse)
                    .border(2.dp, Color.White, CircleShape)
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
    size: Dp = 66.dp,
    content: @Composable () -> Unit,
) {
    val glass = LocalWesalColors.current
    val count = segmentCount.coerceAtLeast(1)
    val unseenBrush = Brush.sweepGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.primary,
        )
    )
    val seenBrush = Brush.sweepGradient(
        colors = listOf(glass.statusSeenMuted.copy(alpha = 0.55f), glass.statusSeenMuted.copy(alpha = 0.55f))
    )

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 3.dp.toPx()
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
        Box(modifier = Modifier.size(size - 9.dp), contentAlignment = Alignment.Center) {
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
    val useDarkTexture = glass.isDark || preset.isDarkWallpaper
    val patternColor = if (useDarkTexture) {
        MaterialTheme.colorScheme.primary.copy(alpha = preset.patternAlpha * 0.16f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = preset.patternAlpha * 0.25f)
    }
    Box(modifier = modifier.fillMaxSize()) {
        if (useDarkTexture) {
            Image(
                painter = painterResource(id = R.drawable.img_nocturnal_wallpaper),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.14f,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val bgBrush = if (useDarkTexture) {
                        Brush.linearGradient(
                            colors = listOf(
                                glass.canvasBase.copy(alpha = 0.94f),
                                preset.primaryTint.copy(alpha = 0.80f),
                                preset.secondaryTint.copy(alpha = 0.76f),
                                glass.canvasBase.copy(alpha = 0.94f),
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f)),
                        )
                    } else {
                        Brush.linearGradient(
                            colors = listOf(
                                glass.canvasBase,
                                preset.primaryTint.copy(alpha = 0.52f),
                                preset.secondaryTint.copy(alpha = 0.58f),
                                glass.canvasBase,
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f)),
                        )
                    }
                    val step = 68.dp.toPx()
                    val stroke = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
                    val path = Path().apply {
                        val circleR = 6.dp.toPx()
                        val halfRectW = 7.dp.toPx()
                        val halfRectH = 5.dp.toPx()
                        val rectRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        val crossR = 5.5.dp.toPx()
                        val arcW = 16.dp.toPx()
                        val arcH = 10.dp.toPx()
                        val arcHalfW = 8.dp.toPx()
                        val arcHalfH = 5.dp.toPx()
                        var row = 0
                        var y = step / 2f
                        while (y < size.height + step) {
                            var x = if (row % 2 == 0) 0f else step / 2f
                            while (x < size.width + step) {
                                when ((row + (x / step).toInt()) % 4) {
                                    0 -> addOval(Rect(x - circleR, y - circleR, x + circleR, y + circleR))
                                    1 -> addRoundRect(
                                        RoundRect(
                                            left = x - halfRectW,
                                            top = y - halfRectH,
                                            right = x + halfRectW,
                                            bottom = y + halfRectH,
                                            cornerRadius = rectRadius,
                                        )
                                    )
                                    2 -> {
                                        moveTo(x - crossR, y)
                                        lineTo(x + crossR, y)
                                        moveTo(x, y - crossR)
                                        lineTo(x, y + crossR)
                                    }
                                    else -> addArc(
                                        oval = Rect(
                                            left = x - arcHalfW,
                                            top = y - arcHalfH,
                                            right = x - arcHalfW + arcW,
                                            bottom = y - arcHalfH + arcH,
                                        ),
                                        startAngleDegrees = 20f,
                                        sweepAngleDegrees = 140f,
                                    )
                                }
                                x += step
                            }
                            y += step
                            row++
                        }
                    }
                    onDrawBehind {
                        drawRect(brush = bgBrush)
                        drawPath(path = path, color = patternColor, style = stroke)
                    }
                }
        )
    }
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
            targetValue = -4f,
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
                    .size(5.dp)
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
    isPlaying: Boolean = false,
    onSeek: ((Float) -> Unit)? = null,
) {
    val bars = if (amplitudes.isEmpty()) List(26) { idx -> 25L + ((idx * 19) % 55) } else amplitudes
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val pulseTransition = rememberInfiniteTransition(label = "waveformPulse")
    val wavePhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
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
            .height(30.dp)
            .then(seekModifier),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        bars.forEachIndexed { index, amp ->
            val fraction = (index + 1).toFloat() / bars.size.toFloat()
            val isActive = fraction <= progress
            val color = if (isActive) activeColor else inactiveColor
            val baseHeight = 5f + (amp.coerceIn(10L, 100L) / 100f) * 21f
            val animatedDelta = if (isPlaying) {
                (kotlin.math.sin((wavePhase + index * 0.55f).toDouble()).toFloat() * 3.5f)
            } else {
                0f
            }
            val barHeight = (baseHeight + animatedDelta).coerceIn(4f, 28f).dp
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(barHeight)
                    .clip(RoundedCornerShape(3.dp))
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
    val accentSecondary = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        FrostedGlassSurface(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            containerColor = LocalWesalColors.current.glassHigh,
            elevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.16f),
                                    accentSecondary.copy(alpha = 0.18f),
                                )
                            )
                        )
                        .border(1.dp, accent.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isError) Icons.Rounded.ErrorOutline else icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(38.dp),
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                    Spacer(modifier = Modifier.height(20.dp))
                    GlassGradientButton(
                        text = actionLabel,
                        icon = actionIcon,
                        onClick = onActionClick,
                    )
                }
            }
        }
    }
}

@Composable
fun GlassSkeletonList(
    count: Int = 5,
    modifier: Modifier = Modifier,
) {
    val glass = LocalWesalColors.current
    val transition = rememberInfiniteTransition(label = "skeletonPulse")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(count) { idx ->
            FrostedGlassSurface(
                shape = RoundedCornerShape(22.dp),
                containerColor = glass.glassMedium,
                elevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha * 0.25f))
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (idx % 2 == 0) 0.45f else 0.6f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha * 0.24f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .height(11.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha * 0.16f))
                        )
                    }
                }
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

fun parseHexColor(hex: String, fallback: Color = Color(0xFF00A884)): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}
