package com.example.ui.components

import android.os.Build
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.statusBarsPadding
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
    val orbBlurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(56.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        glass.canvasBase,
                        glass.wallpaperPreset.primaryTint.copy(alpha = 0.36f),
                        glass.wallpaperPreset.secondaryTint.copy(alpha = 0.24f),
                        glass.canvasBase,
                    )
                )
            )
    ) {
        // Static ambient aurora orbs (lightweight GPU backdrop)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(orbBlurModifier)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbViolet.copy(alpha = 0.48f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.08f),
                        radius = size.width * 0.65f,
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.88f, size.height * 0.08f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbBlue.copy(alpha = 0.46f), Color.Transparent),
                        center = Offset(size.width * 0.10f, size.height * 0.34f),
                        radius = size.width * 0.60f,
                    ),
                    radius = size.width * 0.60f,
                    center = Offset(size.width * 0.10f, size.height * 0.34f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbIndigo.copy(alpha = 0.40f), Color.Transparent),
                        center = Offset(size.width * 0.76f, size.height * 0.84f),
                        radius = size.width * 0.62f,
                    ),
                    radius = size.width * 0.62f,
                    center = Offset(size.width * 0.76f, size.height * 0.84f),
                )
            }
        }
        content()
    }
}

@Composable
fun FrostedGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    containerColor: Color = LocalWesalColors.current.glassHigh,
    borderHighlight: Boolean = true,
    elevation: Dp = 8.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = LocalWesalColors.current
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            glass.glassBorderHighlight,
            glass.glassBorderSubtle,
        )
    )
    val baseMod = modifier
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = glass.glassShadow,
            spotColor = glass.glassShadow,
        )
        .clip(shape)
        .background(containerColor)
        .then(
            if (borderHighlight) Modifier.border(BorderStroke(1.dp, borderBrush), shape)
            else Modifier.border(BorderStroke(0.8.dp, glass.glassBorderSubtle), shape)
        )
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    Box(modifier = baseMod, content = content)
}

@Composable
fun GlassIconContainer(
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    backgroundColor: Color = tint.copy(alpha = 0.13f),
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
    val glass = LocalWesalColors.current
    val gradient = if (enabled) {
        Brush.linearGradient(listOf(glass.sentBubbleStart, glass.sentBubbleEnd))
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.20f),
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
            disabledContentColor = Color.White.copy(alpha = 0.7f),
        ),
        modifier = modifier
            .height(52.dp)
            .then(
                if (enabled) Modifier.shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(18.dp),
                    ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                ) else Modifier
            )
            .clip(RoundedCornerShape(18.dp))
            .background(gradient),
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

data class TopBarOverflowAction(
    val label: String,
    val icon: ImageVector? = null,
    val onClick: () -> Unit,
)

@Composable
fun WhatsApp2026TopBar(
    title: String,
    isBrandHome: Boolean = false,
    subtitle: String? = null,
    onCameraClick: (() -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    secondaryActionIcon: ImageVector? = null,
    secondaryActionDescription: String? = null,
    onSecondaryActionClick: (() -> Unit)? = null,
    overflowActions: List<TopBarOverflowAction> = emptyList(),
    extraContent: @Composable () -> Unit = {},
) {
    val glass = LocalWesalColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    FrostedGlassSurface(
        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
        containerColor = glass.glassHigh,
        elevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 62.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = if (isBrandHome) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                        color = if (isBrandHome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (secondaryActionIcon != null && onSecondaryActionClick != null) {
                        IconButton(
                            onClick = onSecondaryActionClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("topbar_secondary_action"),
                        ) {
                            Icon(
                                imageVector = secondaryActionIcon,
                                contentDescription = secondaryActionDescription ?: "",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(23.dp),
                            )
                        }
                    }

                    if (onCameraClick != null) {
                        IconButton(
                            onClick = onCameraClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("topbar_camera_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "الكاميرا",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(23.dp),
                            )
                        }
                    }

                    if (onSearchClick != null) {
                        IconButton(
                            onClick = onSearchClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("topbar_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "بحث",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(23.dp),
                            )
                        }
                    }

                    if (overflowActions.isNotEmpty()) {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("topbar_overflow_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "المزيد من الخيارات",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                containerColor = glass.glassHigh,
                            ) {
                                overflowActions.forEach { action ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = action.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        },
                                        leadingIcon = action.icon?.let { ic ->
                                            {
                                                Icon(
                                                    imageVector = ic,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            action.onClick()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            extraContent()
        }
    }
}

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
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        FrostedGlassSurface(
            shape = RoundedCornerShape(28.dp),
            containerColor = glass.glassHigh,
            elevation = 14.dp,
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
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dockBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dockTint",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dockScale",
    )

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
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
                        .border(1.5.dp, Color.White, RoundedCornerShape(9.dp))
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
    modifier: Modifier = Modifier,
) {
    val primaryColor = if (isSavedMessages) MaterialTheme.colorScheme.primary else AvatarPalette[abs(colorIndex) % AvatarPalette.size]
    val secondaryColor = if (isSavedMessages) MaterialTheme.colorScheme.secondary else AvatarPalette[(abs(colorIndex) + 3) % AvatarPalette.size]
    val initials = rememberInitials(name, isGroup)
    val glass = LocalWesalColors.current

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
            if (isSavedMessages) {
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = "الرسائل المحفوظة",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.48f),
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
    val patternColor = MaterialTheme.colorScheme.primary.copy(alpha = preset.patternAlpha * 0.25f)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        glass.canvasBase,
                        preset.primaryTint.copy(alpha = 0.52f),
                        preset.secondaryTint.copy(alpha = 0.58f),
                        glass.canvasBase,
                    ),
                    start = Offset.Zero,
                    end = Offset(1200f, 1800f),
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 68.dp.toPx()
            val stroke = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
            var row = 0
            var y = step / 2f
            while (y < size.height + step) {
                var x = if (row % 2 == 0) 0f else step / 2f
                while (x < size.width + step) {
                    when ((row + (x / step).toInt()) % 4) {
                        0 -> drawCircle(
                            color = patternColor,
                            radius = 6.dp.toPx(),
                            center = Offset(x, y),
                            style = stroke,
                        )
                        1 -> drawRoundRect(
                            color = patternColor,
                            topLeft = Offset(x - 7.dp.toPx(), y - 5.dp.toPx()),
                            size = Size(14.dp.toPx(), 10.dp.toPx()),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                            style = stroke,
                        )
                        2 -> {
                            val r = 5.5.dp.toPx()
                            drawLine(patternColor, Offset(x - r, y), Offset(x + r, y), strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
                            drawLine(patternColor, Offset(x, y - r), Offset(x, y + r), strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
                        }
                        else -> drawArc(
                            color = patternColor,
                            startAngle = 20f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(x - 8.dp.toPx(), y - 5.dp.toPx()),
                            size = Size(16.dp.toPx(), 10.dp.toPx()),
                            style = stroke,
                        )
                    }
                    x += step
                }
                y += step
                row++
            }
        }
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
) {
    val bars = if (amplitudes.isEmpty()) List(26) { idx -> 25L + ((idx * 19) % 55) } else amplitudes
    Row(
        modifier = modifier.height(28.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        bars.forEachIndexed { index, amp ->
            val fraction = (index + 1).toFloat() / bars.size.toFloat()
            val color = if (fraction <= progress) activeColor else inactiveColor
            val barHeight = (5f + (amp.coerceIn(10L, 100L) / 100f) * 21f).dp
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
                elevation = 2.dp,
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
