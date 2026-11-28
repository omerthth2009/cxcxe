package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppAccentPalette
import com.example.ui.theme.BubbleStylePreset
import com.example.ui.theme.LocalWesalColors
import com.example.ui.theme.WallpaperPreset
import com.example.ui.theme.WesalDimens
import kotlin.math.roundToInt

@Composable
fun AppearanceSettingsCard(
    wallpaperPreset: WallpaperPreset,
    accentPalette: AppAccentPalette,
    bubbleStyle: BubbleStylePreset,
    fontScale: Float,
    onSelectWallpaper: (WallpaperPreset) -> Unit,
    onSelectAccent: (AppAccentPalette) -> Unit,
    onSelectBubbleStyle: (BubbleStylePreset) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalWesalColors.current
    val primaryCorner = bubbleStyle.primaryCornerDp.dp
    val tailCorner = bubbleStyle.tailCornerDp.dp

    FrostedGlassSurface(
        shape = RoundedCornerShape(WesalDimens.RadiusLg),
        containerColor = glass.glassHigh,
        elevation = 4.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(WesalDimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassIconContainer(
                    icon = Icons.Rounded.Palette,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "المظهر والخط والفقاعات",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${accentPalette.displayName} • ${bubbleStyle.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                WesalCrystalScene3D(
                    interactiveOrbit = true,
                    modifier = Modifier.size(44.dp),
                )
            }

            // Live Chat Preview with interactive depth & Mirage metallic rim sheen
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wesalInteractiveTilt(maxTiltDegrees = 3.5f, pressScale = 0.992f)
                    .heightIn(min = 110.dp)
                    .shadow(4.dp, RoundedCornerShape(WesalDimens.RadiusMd), clip = false, ambientColor = glass.glassShadow, spotColor = glass.glassShadow)
                    .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                    .wesalMirageLiquidMetal()
                    .border(
                        width = WesalDimens.HairlineWidth,
                        color = glass.glassBorderHighlight,
                        shape = RoundedCornerShape(WesalDimens.RadiusMd),
                    ),
            ) {
                ChatAuroraWallpaper(
                    preset = wallpaperPreset,
                    modifier = Modifier.matchParentSize(),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val receivedShape = RoundedCornerShape(
                        topStart = primaryCorner,
                        topEnd = primaryCorner,
                        bottomEnd = primaryCorner,
                        bottomStart = tailCorner,
                    )
                    val sentShape = RoundedCornerShape(
                        topStart = primaryCorner,
                        topEnd = primaryCorner,
                        bottomStart = primaryCorner,
                        bottomEnd = tailCorner,
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.Start)
                            .shadow(2.dp, receivedShape, clip = false, ambientColor = glass.glassShadow, spotColor = glass.glassShadow)
                            .clip(receivedShape)
                            .background(glass.receivedBubble)
                            .border(WesalDimens.HairlineWidth, glass.receivedBubbleBorder, receivedShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "أهلاً! تبدو ألوان المحادثة واضحة ومريحة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.End)
                            .shadow(3.dp, sentShape, clip = false, ambientColor = accentPalette.primary.copy(alpha = 0.35f), spotColor = accentPalette.primary.copy(alpha = 0.35f))
                            .clip(sentShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(accentPalette.sentBubbleStart, accentPalette.sentBubbleEnd)
                                )
                            )
                            .border(0.6.dp, Color.White.copy(alpha = 0.16f), sentShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "معاينة فورية للألوان وحجم الخط",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                        )
                    }
                }
            }

            Text(
                text = "لوحة الألوان",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(AppAccentPalette.entries) { palette ->
                    val selected = accentPalette == palette
                    val swatchScale by animateFloatAsState(
                        targetValue = if (selected) 1.07f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                        label = "accentSwatchScale",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                            .clickable { onSelectAccent(palette) }
                            .padding(4.dp)
                            .testTag("accent_palette_${palette.name.lowercase()}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer {
                                    scaleX = swatchScale
                                    scaleY = swatchScale
                                }
                                .shadow(if (selected) 4.dp else 1.dp, CircleShape, clip = false, ambientColor = palette.primary.copy(alpha = 0.35f), spotColor = palette.primary.copy(alpha = 0.35f))
                                .clip(CircleShape)
                                .wesalMirageLiquidMetal(enabled = selected)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(palette.primary, palette.tertiary)
                                    )
                                )
                                .border(
                                    width = if (selected) 2.5.dp else WesalDimens.HairlineWidth,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "محدد",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Text(
                            text = palette.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = WesalDimens.DividerThickness, color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "نمط فقاعات الرسائل",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BubbleStylePreset.entries.forEach { style ->
                    val selected = bubbleStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectBubbleStyle(style) },
                        label = {
                            Text(
                                text = style.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bubble_style_${style.name.lowercase()}"),
                    )
                }
            }

            HorizontalDivider(thickness = WesalDimens.DividerThickness, color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "حجم الخط (${(fontScale * 100).roundToInt()}%)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "ينطبق على القوائم ونصوص المحادثات",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (fontScale != 1f) {
                    IconButton(
                        onClick = { onFontScaleChange(1f) },
                        modifier = Modifier.size(WesalDimens.TouchMin),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "إعادة الحجم الافتراضي",
                        )
                    }
                }
            }
            Slider(
                value = fontScale.coerceIn(0.85f, 1.25f),
                onValueChange = onFontScaleChange,
                valueRange = 0.85f..1.25f,
                steps = 7,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("font_scale_slider"),
            )

            HorizontalDivider(thickness = WesalDimens.DividerThickness, color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "خلفية المحادثة",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(WallpaperPreset.entries) { preset ->
                    val selected = wallpaperPreset == preset
                    val swatchScale by animateFloatAsState(
                        targetValue = if (selected) 1.06f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                        label = "wallpaperSwatchScale",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                            .clickable { onSelectWallpaper(preset) }
                            .padding(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .graphicsLayer {
                                    scaleX = swatchScale
                                    scaleY = swatchScale
                                }
                                .shadow(if (selected) 3.dp else 1.dp, RoundedCornerShape(WesalDimens.RadiusMd), clip = false, ambientColor = glass.glassShadow, spotColor = glass.glassShadow)
                                .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(preset.primaryTint, preset.secondaryTint)
                                    )
                                )
                                .border(
                                    width = if (selected) 2.dp else WesalDimens.HairlineWidth,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(WesalDimens.RadiusMd),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "محدد",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = preset.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
