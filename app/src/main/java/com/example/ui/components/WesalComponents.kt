package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

fun Modifier.wesalPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.968f,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "wesalPressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

fun Modifier.wesalInteractiveTilt(
    maxTiltDegrees: Float = 5f,
    pressScale: Float = 0.986f,
): Modifier = composed {
    var targetRotX by remember { mutableFloatStateOf(0f) }
    var targetRotY by remember { mutableFloatStateOf(0f) }
    var isTouched by remember { mutableStateOf(false) }

    val animRotX by animateFloatAsState(
        targetValue = targetRotX,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "tiltRotX",
    )
    val animRotY by animateFloatAsState(
        targetValue = targetRotY,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "tiltRotY",
    )
    val animScale by animateFloatAsState(
        targetValue = if (isTouched) pressScale else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "tiltScale",
    )

    this
        .pointerInput(maxTiltDegrees) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val active = event.changes.firstOrNull { it.pressed }
                    if (active != null && size.width > 0 && size.height > 0) {
                        val nx = ((active.position.x / size.width.toFloat()) * 2f - 1f).coerceIn(-1f, 1f)
                        val ny = ((active.position.y / size.height.toFloat()) * 2f - 1f).coerceIn(-1f, 1f)
                        isTouched = true
                        targetRotX = -ny * maxTiltDegrees
                        targetRotY = nx * maxTiltDegrees
                    } else {
                        isTouched = false
                        targetRotX = 0f
                        targetRotY = 0f
                    }
                }
            }
        }
        .graphicsLayer {
            rotationX = animRotX
            rotationY = animRotY
            scaleX = animScale
            scaleY = animScale
            cameraDistance = 14f * density
        }
}

@Composable
fun AuroraGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = LocalWesalColors.current
    val baseColor = glass.canvasBase
    val orb1 = glass.orbViolet
    val orb2 = glass.orbBlue
    val orb3 = glass.orbIndigo
    val isDark = glass.isDark
    val orbAlpha1 = if (isDark) 0.55f else 0.72f
    val orbAlpha2 = if (isDark) 0.45f else 0.62f
    val orbAlpha3 = if (isDark) 0.35f else 0.48f

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val r1 = size.maxDimension * 0.62f
                val r2 = size.maxDimension * 0.58f
                val r3 = size.maxDimension * 0.48f
                val b1 = Brush.radialGradient(
                    colors = listOf(orb1.copy(alpha = orbAlpha1), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.08f),
                    radius = r1,
                )
                val b2 = Brush.radialGradient(
                    colors = listOf(orb2.copy(alpha = orbAlpha2), Color.Transparent),
                    center = Offset(size.width * 0.10f, size.height * 0.78f),
                    radius = r2,
                )
                val b3 = Brush.radialGradient(
                    colors = listOf(orb3.copy(alpha = orbAlpha3), Color.Transparent),
                    center = Offset(size.width * 0.52f, size.height * 0.42f),
                    radius = r3,
                )
                onDrawBehind {
                    drawRect(baseColor)
                    drawRect(b1)
                    drawRect(b2)
                    drawRect(b3)
                }
            },
    ) {
        WesalMirageAuroraLayer(
            primaryGlow = orb1.copy(alpha = 0.24f),
            secondaryGlow = orb2.copy(alpha = 0.22f),
            tertiaryGlow = orb3.copy(alpha = 0.18f),
            intensity = if (isDark) 0.28f else 0.20f,
            modifier = Modifier.matchParentSize(),
        )
        content()
    }
}

@Composable
fun FrostedGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(WesalDimens.RadiusLg),
    containerColor: Color = LocalWesalColors.current.glassHigh,
    borderHighlight: Boolean = true,
    elevation: Dp = 0.dp,
    enableBackdropBlur: Boolean = false,
    blurRadius: Int = 16,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = LocalWesalColors.current
    val nativeSafe = isWesalNativeGpuSafe()
    val interactionSource = remember { MutableInteractionSource() }
    val borderBrush = if (borderHighlight) {
        Brush.verticalGradient(
            colors = listOf(
                glass.glassBorderHighlight.copy(alpha = if (glass.isDark) 0.55f else 0.75f),
                glass.glassBorderBottom.copy(alpha = if (glass.isDark) 0.35f else 0.45f),
            )
        )
    } else {
        val subtle = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
        Brush.verticalGradient(colors = listOf(subtle, subtle))
    }
    val topSheenColor = Color.White.copy(alpha = if (glass.isDark) 0.048f else 0.44f)
    val shadowMod = if (elevation > 0.dp) {
        Modifier.shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = glass.glassShadow,
            spotColor = glass.glassShadow,
        )
    } else {
        Modifier
    }
    val pressMod = if (onClick != null) {
        Modifier.wesalPressScale(interactionSource = interactionSource, pressedScale = 0.985f)
    } else {
        Modifier
    }
    val resolvedContainerColor = if (enableBackdropBlur && nativeSafe && LocalWesalSky.current != null) {
        containerColor.copy(alpha = (containerColor.alpha * 0.76f).coerceIn(0.54f, 0.84f))
    } else {
        containerColor
    }
    val baseMod = modifier
        .then(pressMod)
        .then(shadowMod)
        .clip(shape)
        .wesalBackdropBlur(radius = blurRadius, enabled = enableBackdropBlur)
        .background(resolvedContainerColor)
        .drawBehind {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(topSheenColor, Color.Transparent),
                    endY = (size.height * 0.42f).coerceAtLeast(1f),
                )
            )
        }
        .border(BorderStroke(WesalDimens.HairlineWidth, borderBrush), shape)
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                )
            } else {
                Modifier
            }
        )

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
    val glass = LocalWesalColors.current
    Box(
        modifier = modifier
            .size(containerSize)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        backgroundColor.copy(alpha = (backgroundColor.alpha * 1.35f).coerceAtMost(0.32f)),
                        backgroundColor,
                    )
                )
            )
            .border(
                width = WesalDimens.HairlineWidth,
                color = tint.copy(alpha = if (glass.isDark) 0.24f else 0.16f),
                shape = shape,
            ),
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
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(WesalDimens.RadiusMd)
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val activeBrush = Brush.linearGradient(colors = listOf(primary, tertiary))

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        contentPadding = PaddingValues(0.dp),
        border = if (enabled) BorderStroke(0.75.dp, Color.White.copy(alpha = 0.24f)) else null,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = if (enabled) 4.dp else 0.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (enabled) Color.Transparent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f),
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f),
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = modifier
            .wesalPressScale(interactionSource = interactionSource, pressedScale = 0.962f)
            .height(48.dp),
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .then(
                    if (enabled) {
                        Modifier
                            .background(activeBrush)
                            .drawBehind {
                                drawRect(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                                        endY = size.height * 0.5f,
                                    )
                                )
                            }
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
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
    val nativeSafe = isWesalNativeGpuSafe()
    val hasSky = LocalWesalSky.current != null
    val dockContainerColor = if (nativeSafe && hasSky) {
        glass.canvasSecondary.copy(alpha = if (glass.isDark) 0.68f else 0.74f)
    } else {
        glass.canvasSecondary.copy(alpha = if (glass.isDark) 0.96f else 0.97f)
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .wesalLiquidGlassLens(blurRadius = 20, enabled = nativeSafe && hasSky),
        color = dockContainerColor,
        shadowElevation = 10.dp,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (glass.isDark) 0.04f else 0.55f),
                                Color.Transparent,
                            ),
                            endY = 24.dp.toPx(),
                        )
                    )
                }
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(
                thickness = WesalDimens.DividerThickness,
                color = glass.glassBorderHighlight,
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
    val glass = LocalWesalColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = tween(180),
        label = "dockIndicatorBg",
    )
    val indicatorBorderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = if (glass.isDark) 0.34f else 0.20f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(180),
        label = "dockIndicatorBorder",
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 56.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "dockIndicatorWidth",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.09f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
        label = "dockIconScale",
    )
    val itemLiftY by animateFloatAsState(
        targetValue = if (selected) -3.5f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 460f),
        label = "dockLiftY",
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
            .wesalPressScale(interactionSource = interactionSource, pressedScale = 0.92f)
            .clip(RoundedCornerShape(WesalDimens.RadiusMd))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(28.dp)
                .graphicsLayer { translationY = itemLiftY },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(indicatorWidth)
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(indicatorColor)
                    .border(0.7.dp, indicatorBorderColor, CircleShape),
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

    val avatarShadowMod = if (hasCustomFrame || size >= 52.dp) {
        Modifier.shadow(
            elevation = if (hasCustomFrame) 6.dp else 3.dp,
            shape = CircleShape,
            clip = false,
            ambientColor = if (hasCustomFrame) Color(framePreset.startColorLong).copy(alpha = 0.45f) else glass.glassShadow,
            spotColor = if (hasCustomFrame) Color(framePreset.endColorLong).copy(alpha = 0.45f) else glass.glassShadow,
        )
    } else {
        Modifier
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(avatarShadowMod)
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
                        colors = listOf(primaryColor, secondaryColor.copy(alpha = 0.92f))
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
            // Subtle glass rim reflection over avatar sphere
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val canvasSize = this@drawWithCache.size
                        val sheen = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(canvasSize.width * 0.28f, canvasSize.height * 0.22f),
                            radius = canvasSize.maxDimension * 0.65f,
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(sheen)
                        }
                    }
            )
        }
        if (online && !isSavedMessages) {
            val dotSize = (size.value * 0.25f).dp.coerceIn(10.dp, 16.dp)
            val pulseTransition = rememberInfiniteTransition(label = "onlinePulseRing")
            val haloScale by pulseTransition.animateFloat(
                initialValue = 1f,
                targetValue = 1.55f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "haloScale",
            )
            val haloAlpha by pulseTransition.animateFloat(
                initialValue = 0.48f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "haloAlpha",
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = haloScale
                            scaleY = haloScale
                            alpha = haloAlpha
                        }
                        .clip(CircleShape)
                        .background(glass.onlinePulse)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(glass.onlinePulse)
                        .border(2.dp, resolvedGapColor, CircleShape)
                )
            }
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
    val ringRotation = if (hasUnseen) {
        val transition = rememberInfiniteTransition(label = "statusRingShimmer")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "statusRingRot",
        ).value
    } else {
        0f
    }

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = ringRotation },
        ) {
            val strokePx = 2.6.dp.toPx()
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
    val primaryBase = remember(preset, glass.canvasBase, glass.isDark) {
        if (glass.isDark == preset.isDarkWallpaper) preset.primaryTint else glass.canvasBase
    }
    val secondaryBase = remember(preset, glass.canvasSecondary, glass.isDark) {
        if (glass.isDark == preset.isDarkWallpaper) preset.secondaryTint else glass.canvasSecondary
    }
    val accentOrb1 = glass.orbViolet
    val accentOrb2 = glass.orbBlue
    val glowAlpha = (preset.patternAlpha * 4.5f).coerceIn(0.14f, 0.42f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val bgGrad = Brush.linearGradient(
                    colors = listOf(primaryBase, secondaryBase, primaryBase),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
                val radial1 = Brush.radialGradient(
                    colors = listOf(accentOrb1.copy(alpha = glowAlpha), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.16f),
                    radius = size.maxDimension * 0.58f,
                )
                val radial2 = Brush.radialGradient(
                    colors = listOf(accentOrb2.copy(alpha = glowAlpha * 0.85f), Color.Transparent),
                    center = Offset(size.width * 0.15f, size.height * 0.84f),
                    radius = size.maxDimension * 0.54f,
                )
                onDrawBehind {
                    drawRect(bgGrad)
                    drawRect(radial1)
                    drawRect(radial2)
                }
            },
    ) {
        WesalMirageAuroraLayer(
            primaryGlow = accentOrb1.copy(alpha = glowAlpha),
            secondaryGlow = accentOrb2.copy(alpha = glowAlpha * 0.9f),
            tertiaryGlow = MaterialTheme.colorScheme.tertiary.copy(alpha = glowAlpha * 0.72f),
            intensity = if (glass.isDark) 0.26f else 0.19f,
            modifier = Modifier.matchParentSize(),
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
    isPlaying: Boolean = false,
    height: Dp = 20.dp,
    maxBarHeightDp: Float = 18f,
    onSeek: ((Float) -> Unit)? = null,
) {
    val bars = if (amplitudes.isEmpty()) List(26) { 18L } else amplitudes
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val eqPhase = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "waveformEq")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 820, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "waveformEqPhase",
        ).value
    } else {
        0f
    }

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
            val isPlayhead = isPlaying && abs(fraction - progress) < (1.6f / bars.size.toFloat())
            val color by animateColorAsState(
                targetValue = if (isActive) activeColor else inactiveColor,
                animationSpec = tween(durationMillis = 100),
                label = "waveBarColor",
            )
            val span = (maxBarHeightDp - 3.5f).coerceAtLeast(4f)
            val barHeight = (3.5f + (amp.coerceIn(8L, 100L) / 100f) * span).coerceIn(3.5f, maxBarHeightDp).dp
            val animatedScaleY = if (isPlaying) {
                val wave = sin(eqPhase + index * 0.72f)
                val boost = if (isPlayhead) 0.24f else if (isActive) 0.14f else 0.05f
                (1f + wave * boost).coerceIn(0.72f, 1.28f)
            } else {
                1f
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(barHeight)
                    .graphicsLayer { scaleY = animatedScaleY }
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
                modifier = Modifier.size(84.dp),
                contentAlignment = Alignment.Center,
            ) {
                WesalRiveInteractiveEmptyOrb(
                    isError = isError,
                    size = 84.dp,
                )
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .shadow(4.dp, CircleShape, clip = false, ambientColor = accent.copy(alpha = 0.22f), spotColor = accent.copy(alpha = 0.22f))
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.10f))
                            )
                        )
                        .border(0.8.dp, accent.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isError) Icons.Rounded.ErrorOutline else icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp),
                    )
                }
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
    val glass = LocalWesalColors.current
    val transition = rememberInfiniteTransition(label = "skeletonShimmer")
    val shimmerProgress by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "skeletonSweep",
    )
    val baseColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dimAlpha = if (glass.isDark) 0.11f else 0.09f
    val brightAlpha = if (glass.isDark) 0.24f else 0.19f
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            baseColor.copy(alpha = dimAlpha),
            baseColor.copy(alpha = brightAlpha),
            baseColor.copy(alpha = dimAlpha),
        ),
        start = Offset(shimmerProgress * 650f - 220f, 0f),
        end = Offset(shimmerProgress * 650f + 180f, 180f),
    )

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
                        .background(shimmerBrush)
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
                            .background(shimmerBrush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(shimmerBrush)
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
