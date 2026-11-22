package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppAccentPalette
import com.example.ui.theme.BubbleStylePreset
import com.example.ui.theme.LocalWesalColors
import com.example.ui.theme.WallpaperPreset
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
        shape = RoundedCornerShape(24.dp),
        containerColor = glass.glassHigh,
        elevation = 6.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassIconContainer(
                    icon = Icons.Rounded.Palette,
                    containerSize = 42.dp,
                    iconSize = 22.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "المظهر والخط والفقاعات",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${accentPalette.displayName} • ${bubbleStyle.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Live Glass Chat Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 126.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        width = 1.2.dp,
                        brush = Brush.verticalGradient(
                            listOf(glass.glassBorderHighlight, glass.glassBorderSubtle)
                        ),
                        shape = RoundedCornerShape(22.dp),
                    ),
            ) {
                ChatAuroraWallpaper(preset = wallpaperPreset)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            .clip(receivedShape)
                            .background(glass.receivedBubble)
                            .border(1.dp, glass.glassBorderHighlight, receivedShape)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "أهلاً! الفخامة الليلية الزجاجية مريحة ✨",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.End)
                            .clip(sentShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(accentPalette.sentBubbleStart, accentPalette.sentBubbleEnd)
                                )
                            )
                            .border(0.9.dp, Color.White.copy(alpha = 0.24f), sentShape)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "معاينة فورية للألوان وحجم الخط",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                        )
                    }
                }
            }

            // Accent Palettes
            Text(
                text = "لوحة الألوان المخصصة",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(AppAccentPalette.entries) { palette ->
                    val selected = accentPalette == palette
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectAccent(palette) }
                            .padding(4.dp)
                            .testTag("accent_palette_${palette.name.lowercase()}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(palette.sentBubbleStart, palette.sentBubbleEnd)
                                    )
                                )
                                .border(
                                    width = if (selected) 3.dp else 1.5.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else glass.glassBorderHighlight,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "محدد",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Text(
                            text = palette.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.22f))

            // Bubble Style Chips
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

            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.22f))

            // Font Scale Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "حجم الخط داخل التطبيق (${(fontScale * 100).roundToInt()}%)",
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
                        modifier = Modifier.size(48.dp),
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

            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.22f))

            // Wallpaper Presets
            Text(
                text = "خلفية الدردشة الزجاجية",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(WallpaperPreset.entries) { preset ->
                    val selected = wallpaperPreset == preset
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectWallpaper(preset) }
                            .padding(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(listOf(preset.primaryTint, preset.secondaryTint))
                                )
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else glass.glassBorderSubtle,
                                    shape = RoundedCornerShape(18.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(listOf(glass.sentBubbleStart, glass.sentBubbleEnd))
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "محدد",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = preset.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
