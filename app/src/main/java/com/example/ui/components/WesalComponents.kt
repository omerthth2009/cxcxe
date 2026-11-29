package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.ui.graphics.RectangleShape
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
import com.example.ui.theme.WesalMotion
import com.example.ui.theme.WesalThemeTokens
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

fun Modifier.wesalPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = WesalMotion.PressScaleButton,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = WesalMotion.tactileSpring(),
        label = "wesalPressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

fun Modifier.wesalInteractiveTilt(
    maxTiltDegrees: Float = 4f,
    pressScale: Float = WesalMotion.PressScaleSubtle,
): Modifier = composed {
    var targetRotX by remember { mutableFloatStateOf(0f) }
    var targetRotY by remember { mutableFloatStateOf(0f) }
    var isTouched by remember { mutableStateOf(false) }

    val animRotX by animateFloatAsState(
        targetValue = targetRotX,
        animationSpec = WesalMotion.snappySpring(),
        label = "tiltRotX",
    )
    val animRotY by animateFloatAsState(
        targetValue = targetRotY,
        animationSpec = WesalMotion.snappySpring(),
        label = "tiltRotY",
    )
    val animScale by animateFloatAsState(
        targetValue = if (isTouched) pressScale else 1f,
        animationSpec = WesalMotion.tactileSpring(),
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
fun WesalCanvasBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    AuroraGlassBackground(modifier = modifier, content = content)
}

@Composable
fun AuroraGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = WesalThemeTokens.colors
    val glass = LocalWesalColors.current
    val baseColor = tokens.canvasBase
    val accentGlow = tokens.accentSolid
    val secondaryGlow = glass.orbBlue
    val isDark = tokens.isDark

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val topGlow = Brush.radialGradient(
                    colors = listOf(
                        accentGlow.copy(alpha = if (isDark) 0.10f else 0.08f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.50f, size.height * -0.05f),
                    radius = size.maxDimension * 0.65f,
                )
                val lowerDepth = Brush.radialGradient(
                    colors = listOf(
                        secondaryGlow.copy(alpha = if (isDark) 0.35f else 0.45f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.15f, size.height * 0.90f),
                    radius = size.maxDimension * 0.60f,
                )
                onDrawBehind {
                    drawRect(baseColor)
                    drawRect(topGlow)
                    drawRect(lowerDepth)
                }
            },
        content = content,
    )
}

@Composable
fun FrostedGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(WesalDimens.RadiusLg),
    containerColor: Color = WesalThemeTokens.colors.surfaceGrouped,
    borderHighlight: Boolean = true,
    elevation: Dp = WesalDimens.ElevationNone,
    enableBackdropBlur: Boolean = false,
    blurRadius: Int = 16,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = WesalThemeTokens.colors
    val glass = LocalWesalColors.current
    val nativeSafe = isWesalNativeGpuSafe()
    val interactionSource = remember { MutableInteractionSource() }
    val borderBrush = if (borderHighlight) {
        Brush.verticalGradient(
            colors = listOf(
                tokens.borderHairline,
                tokens.borderSubtle,
            )
        )
    } else {
        val subtle = tokens.borderSubtle.copy(alpha = 0.7f)
        Brush.verticalGradient(colors = listOf(subtle, subtle))
    }
    val topSheenColor = tokens.rimHighlight
    val shadowMod = if (elevation > 0.dp) {
        Modifier.shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = tokens.shadowAmbient,
            spotColor = tokens.shadowAmbient,
        )
    } else {
        Modifier
    }
    val pressMod = if (onClick != null) {
        Modifier.wesalPressScale(interactionSource = interactionSource, pressedScale = WesalMotion.PressScaleSubtle)
    } else {
        Modifier
    }
    val resolvedContainerColor = if (
        enableBackdropBlur &&
        nativeSafe &&
        LocalWesalSky.current != null &&
        !LocalWesalInsideSkySource.current
    ) {
        containerColor.copy(alpha = (containerColor.alpha * 0.78f).coerceIn(0.62f, 0.88f))
    } else {
        containerColor
    }
    val outerMod = modifier
        .then(pressMod)
        .then(shadowMod)
        .clip(shape)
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

    CompositionLocalProvider(LocalContentColor provides tokens.inkPrimary) {
        Box(modifier = outerMod) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .wesalBackdropBlur(radius = blurRadius, enabled = enableBackdropBlur)
                    .background(resolvedContainerColor)
                    .drawBehind {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(topSheenColor, Color.Transparent),
                                endY = (size.height * 0.35f).coerceAtLeast(1f),
                            )
                        )
                    },
            )
            content()
        }
    }
}

@Composable
fun GlassIconContainer(
    icon: ImageVector,
    tint: Color = WesalThemeTokens.colors.accentInk,
    backgroundColor: Color = tint.copy(alpha = 0.12f),
    containerSize: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    shape: Shape = RoundedCornerShape(WesalDimens.RadiusSm),
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = WesalThemeTokens.colors
    Box(
        modifier = modifier
            .size(containerSize)
            .clip(shape)
            .background(backgroundColor)
            .border(
                width = WesalDimens.HairlineWidth,
                color = tint.copy(alpha = if (tokens.isDark) 0.22f else 0.16f),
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
    WesalPrimaryButton(
        text = text,
        icon = icon,
        enabled = enabled,
        onClick = onClick,
        modifier = modifier,
    )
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
    val tokens = WesalThemeTokens.colors
    val nativeSafe = isWesalNativeGpuSafe()
    val hasSky = LocalWesalSky.current != null
    val dockContainerColor = if (nativeSafe && hasSky) {
        tokens.surfaceBase.copy(alpha = if (tokens.isDark) 0.76f else 0.84f)
    } else {
        tokens.surfaceBase.copy(alpha = if (tokens.isDark) 0.97f else 0.98f)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = WesalDimens.ElevationHigh,
                shape = RectangleShape,
                clip = false,
                ambientColor = tokens.shadowAmbient,
                spotColor = tokens.shadowAmbient,
            ),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .wesalLiquidGlassLens(blurRadius = 20, enabled = nativeSafe && hasSky)
                .background(dockContainerColor),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(tokens.rimHighlight, Color.Transparent),
                            endY = 20.dp.toPx(),
                        )
                    )
                }
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(
                thickness = WesalDimens.DividerThickness,
                color = tokens.borderHairline,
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
                        barBg = tokens.surfaceBase,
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
    barBg: Color = WesalThemeTokens.colors.surfaceBase,
) {
    val tokens = WesalThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) tokens.accentSoft else Color.Transparent,
        animationSpec = WesalMotion.fastTween(),
        label = "dockIndicatorBg",
    )
    val indicatorBorderColor by animateColorAsState(
        targetValue = if (selected) tokens.accentInk.copy(alpha = 0.32f) else Color.Transparent,
        animationSpec = WesalMotion.fastTween(),
        label = "dockIndicatorBorder",
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 56.dp else 28.dp,
        animationSpec = WesalMotion.tactileSpring(),
        label = "dockIndicatorWidth",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1f,
        animationSpec = WesalMotion.tactileSpring(),
        label = "dockIconScale",
    )
    val itemLiftY by animateFloatAsState(
        targetValue = if (selected) -2f else 0f,
        animationSpec = WesalMotion.tactileSpring(),
        label = "dockLiftY",
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) tokens.accentInk else tokens.inkSecondary,
        animationSpec = WesalMotion.fastTween(),
        label = "dockIconTint",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) tokens.accentInk else tokens.inkMuted,
        animationSpec = WesalMotion.fastTween(),
        label = "dockLabelTint",
    )

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = WesalDimens.TouchMin)
            .wesalPressScale(interactionSource = interactionSource, pressedScale = WesalMotion.PressScaleCompact)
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
                    .border(WesalDimens.HairlineWidth, indicatorBorderColor, CircleShape),
            )
            BadgedBox(
                badge = {
                    if (badgeCount > 0) {
                        Badge(
                            containerColor = tokens.accentSolid,
                            contentColor = tokens.onAccentSolid,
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
            style = MaterialTheme.typography.labelSmall,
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
    val tokens = WesalThemeTokens.colors
    val primaryColor = if (isSavedMessages) tokens.accentSolid else AvatarPalette[abs(colorIndex) % AvatarPalette.size]
    val secondaryColor = if (isSavedMessages) MaterialTheme.colorScheme.tertiary else AvatarPalette[(abs(colorIndex) + 3) % AvatarPalette.size]
    val initials = rememberInitials(name, isGroup)
    val resolvedGapColor = frameGapColor ?: tokens.surfaceBase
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
        val rim = tokens.borderHairline
        Brush.linearGradient(colors = listOf(rim, rim))
    }

    val avatarShadowMod = if (hasCustomFrame || size >= 52.dp) {
        Modifier.shadow(
            elevation = if (hasCustomFrame) 4.dp else 2.dp,
            shape = CircleShape,
            clip = false,
            ambientColor = tokens.shadowAmbient,
            spotColor = tokens.shadowAmbient,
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
                        tint = tokens.onAccentSolid,
                        modifier = Modifier.size(size * 0.46f),
                    )
                } else {
                    Text(
                        text = initials,
                        color = tokens.onAccentSolid,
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
                    tint = tokens.onAccentSolid,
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val canvasSize = this@drawWithCache.size
                        val sheen = Brush.radialGradient(
                            colors = listOf(tokens.rimHighlight, Color.Transparent),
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
            val dotSize = (size.value * 0.25f).dp.coerceIn(10.dp, 15.dp)
            val pulseTransition = rememberInfiniteTransition(label = "onlinePulseRing")
            val haloScale by pulseTransition.animateFloat(
                initialValue = 1f,
                targetValue = 1.48f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "haloScale",
            )
            val haloAlpha by pulseTransition.animateFloat(
                initialValue = 0.42f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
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
                        .background(tokens.statusSuccess)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(tokens.statusSuccess)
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
    val tokens = WesalThemeTokens.colors
    val count = segmentCount.coerceAtLeast(1)
    val unseenColor = tokens.accentInk
    val unseenSecondary = MaterialTheme.colorScheme.tertiary
    val unseenBrush = Brush.sweepGradient(
        colors = listOf(unseenColor, unseenSecondary, unseenColor)
    )
    val seenBrush = Brush.sweepGradient(
        colors = listOf(tokens.inkMuted.copy(alpha = 0.48f), tokens.inkMuted.copy(alpha = 0.48f))
    )
    val ringRotation = if (hasUnseen) {
        val transition = rememberInfiniteTransition(label = "statusRingShimmer")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8000, easing = LinearEasing),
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
            val strokePx = 2.4.dp.toPx()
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
    val tokens = WesalThemeTokens.colors
    val glass = LocalWesalColors.current
    val primaryBase = remember(preset, tokens.canvasBase, tokens.isDark) {
        if (tokens.isDark == preset.isDarkWallpaper) preset.primaryTint else tokens.canvasBase
    }
    val secondaryBase = remember(preset, tokens.surfaceBase, tokens.isDark) {
        if (tokens.isDark == preset.isDarkWallpaper) preset.secondaryTint else tokens.surfaceBase
    }
    val accentOrb1 = glass.orbViolet
    val accentOrb2 = glass.orbBlue
    val glowAlpha = (preset.patternAlpha * 3.8f).coerceIn(0.10f, 0.28f)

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
                    center = Offset(size.width * 0.85f, size.height * 0.14f),
                    radius = size.maxDimension * 0.56f,
                )
                val radial2 = Brush.radialGradient(
                    colors = listOf(accentOrb2.copy(alpha = glowAlpha * 0.8f), Color.Transparent),
                    center = Offset(size.width * 0.15f, size.height * 0.86f),
                    radius = size.maxDimension * 0.52f,
                )
                onDrawBehind {
                    drawRect(bgGrad)
                    drawRect(radial1)
                    drawRect(radial2)
                }
            },
    )
}

@Composable
fun AnimatedTypingDots(
    color: Color = WesalThemeTokens.colors.accentInk,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "typingDots")
    val dotOffsets = List(3) { index ->
        transition.animateFloat(
            initialValue = 0f,
            targetValue = -3.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 460, delayMillis = index * 130, easing = FastOutSlowInEasing),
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
                animationSpec = tween(durationMillis = WesalMotion.DurationInstant),
                label = "waveBarColor",
            )
            val span = (maxBarHeightDp - 3.5f).coerceAtLeast(4f)
            val barHeight = (3.5f + (amp.coerceIn(8L, 100L) / 100f) * span).coerceIn(3.5f, maxBarHeightDp).dp
            val animatedScaleY = if (isPlaying) {
                val wave = sin(eqPhase + index * 0.72f)
                val boost = if (isPlayhead) 0.22f else if (isActive) 0.13f else 0.05f
                (1f + wave * boost).coerceIn(0.74f, 1.24f)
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
    val tokens = WesalThemeTokens.colors
    val accent = if (isError) tokens.statusError else tokens.accentInk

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
                modifier = Modifier.size(80.dp),
                contentAlignment = Alignment.Center,
            ) {
                WesalRiveInteractiveEmptyOrb(
                    isError = isError,
                    size = 80.dp,
                )
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                        .border(WesalDimens.HairlineWidth, accent.copy(alpha = 0.30f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isError) Icons.Rounded.ErrorOutline else icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.inkPrimary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.inkSecondary,
                textAlign = TextAlign.Center,
            )
            if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                Spacer(modifier = Modifier.height(18.dp))
                WesalPrimaryButton(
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
    val tokens = WesalThemeTokens.colors
    val transition = rememberInfiniteTransition(label = "skeletonShimmer")
    val shimmerProgress by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(WesalMotion.DurationShimmer, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "skeletonSweep",
    )
    val baseColor = tokens.inkMuted
    val dimAlpha = if (tokens.isDark) 0.14f else 0.10f
    val brightAlpha = if (tokens.isDark) 0.28f else 0.20f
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
                WesalListDivider(startIndent = 76.dp, endIndent = 16.dp)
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

fun parseHexColor(hex: String, fallback: Color = Color(0xFF12866B)): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}
