package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object WesalSpacing {
    val ScreenHorizontal = 16.dp
    val CardPadding = 16.dp
    val ItemGap = 10.dp
    val SectionGap = 16.dp
    val TouchMin = 48.dp
    val NavIcon = 24.dp
    val ActionIcon = 22.dp
    val HeaderHeight = 64.dp
}

enum class WallpaperPreset(
    val displayName: String,
    val primaryTint: Color,
    val secondaryTint: Color,
    val patternAlpha: Float,
    val isDarkWallpaper: Boolean = false,
) {
    OBSIDIAN_EMERALD(
        displayName = "زمردي أوبسيديان",
        primaryTint = Color(0xFF0A2A24),
        secondaryTint = Color(0xFF091B26),
        patternAlpha = 0.36f,
        isDarkWallpaper = true,
    ),
    MIDNIGHT_SAPPHIRE(
        displayName = "ياقوت ليلي",
        primaryTint = Color(0xFF0B2239),
        secondaryTint = Color(0xFF101935),
        patternAlpha = 0.34f,
        isDarkWallpaper = true,
    ),
    VELVET_AMETHYST(
        displayName = "جمشت داكن",
        primaryTint = Color(0xFF1E1336),
        secondaryTint = Color(0xFF0D1E2E),
        patternAlpha = 0.34f,
        isDarkWallpaper = true,
    ),
    AURORA_LAVENDER(
        displayName = "زمردي لؤلؤي",
        primaryTint = Color(0xFFD9F7EE),
        secondaryTint = Color(0xFFE6F9F5),
        patternAlpha = 0.24f,
    ),
    GLACIER_SKY(
        displayName = "أزرق سماوي",
        primaryTint = Color(0xFFDBEAFE),
        secondaryTint = Color(0xFFE0F2FE),
        patternAlpha = 0.22f,
    ),
    VIOLET_BLOOM(
        displayName = "نعناع هادئ",
        primaryTint = Color(0xFFD1FAE5),
        secondaryTint = Color(0xFFCCFBF1),
        patternAlpha = 0.22f,
    ),
    PEARL_MINIMAL(
        displayName = "لؤلؤي نقي",
        primaryTint = Color(0xFFF7FAF8),
        secondaryTint = Color(0xFFEFF5F2),
        patternAlpha = 0.14f,
    );

    companion object {
        fun fromRaw(raw: String?): WallpaperPreset =
            entries.firstOrNull { it.name == raw } ?: OBSIDIAN_EMERALD
    }
}

enum class AppAccentPalette(
    val displayName: String,
    val primary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val sentBubbleStart: Color,
    val sentBubbleEnd: Color,
    val orbViolet: Color,
    val orbBlue: Color,
    val orbIndigo: Color,
    val isDark: Boolean = false,
) {
    SOFT_DARK_GLASS(
        displayName = "فخامة زمردية ليلية",
        primary = Color(0xFF10B981),
        primaryContainer = Color(0xFF0A3D32),
        onPrimaryContainer = Color(0xFFA7F3D0),
        secondary = Color(0xFF2DD4BF),
        secondaryContainer = Color(0xFF0C3B40),
        onSecondaryContainer = Color(0xFFCCFBF1),
        tertiary = Color(0xFF38BDF8),
        sentBubbleStart = Color(0xFF059669),
        sentBubbleEnd = Color(0xFF0D9488),
        orbViolet = Color(0xFF0D4A3E),
        orbBlue = Color(0xFF0B2F3F),
        orbIndigo = Color(0xFF103B38),
        isDark = true,
    ),
    MIDNIGHT_SAPPHIRE(
        displayName = "سماوي ليلي فاخر",
        primary = Color(0xFF38BDF8),
        primaryContainer = Color(0xFF0C3454),
        onPrimaryContainer = Color(0xFFBAE6FD),
        secondary = Color(0xFF2DD4BF),
        secondaryContainer = Color(0xFF0F3B42),
        onSecondaryContainer = Color(0xFFCCFBF1),
        tertiary = Color(0xFF818CF8),
        sentBubbleStart = Color(0xFF0284C7),
        sentBubbleEnd = Color(0xFF0D9488),
        orbViolet = Color(0xFF0B3252),
        orbBlue = Color(0xFF112142),
        orbIndigo = Color(0xFF0C3F44),
        isDark = true,
    ),
    ABYSSAL_GOLD(
        displayName = "زمرد وذهب ليلي",
        primary = Color(0xFF34D399),
        primaryContainer = Color(0xFF0B3B2E),
        onPrimaryContainer = Color(0xFFD1FAE5),
        secondary = Color(0xFFF59E0B),
        secondaryContainer = Color(0xFF422806),
        onSecondaryContainer = Color(0xFFFEF3C7),
        tertiary = Color(0xFF2DD4BF),
        sentBubbleStart = Color(0xFF047857),
        sentBubbleEnd = Color(0xFFB45309),
        orbViolet = Color(0xFF0B4435),
        orbBlue = Color(0xFF31220B),
        orbIndigo = Color(0xFF0E2B2E),
        isDark = true,
    ),
    EMERALD_PEARL(
        displayName = "زمردي لؤلؤي",
        primary = Color(0xFF00A884),
        primaryContainer = Color(0xFFD8F7EE),
        onPrimaryContainer = Color(0xFF043B2E),
        secondary = Color(0xFF0D9488),
        secondaryContainer = Color(0xFFCCFBF1),
        onSecondaryContainer = Color(0xFF0A3834),
        tertiary = Color(0xFF0284C7),
        sentBubbleStart = Color(0xFF00A884),
        sentBubbleEnd = Color(0xFF0D9488),
        orbViolet = Color(0xFFD1FAE5),
        orbBlue = Color(0xFFCCFBF1),
        orbIndigo = Color(0xFFE0F2FE),
    ),
    SAPPHIRE_SKY(
        displayName = "أزرق ياقوتي",
        primary = Color(0xFF0284C7),
        primaryContainer = Color(0xFFE0F2FE),
        onPrimaryContainer = Color(0xFF0C4A6E),
        secondary = Color(0xFF2563EB),
        secondaryContainer = Color(0xFFDBEAFE),
        onSecondaryContainer = Color(0xFF1E3A8A),
        tertiary = Color(0xFF0D9488),
        sentBubbleStart = Color(0xFF0284C7),
        sentBubbleEnd = Color(0xFF2563EB),
        orbViolet = Color(0xFFBAE6FD),
        orbBlue = Color(0xFFDBEAFE),
        orbIndigo = Color(0xFFE0F2FE),
    ),
    AMETHYST_BLOOM(
        displayName = "جمشت أرجواني",
        primary = Color(0xFF7C3AED),
        primaryContainer = Color(0xFFEDE9FE),
        onPrimaryContainer = Color(0xFF4C1D95),
        secondary = Color(0xFF6366F1),
        secondaryContainer = Color(0xFFE0E7FF),
        onSecondaryContainer = Color(0xFF312E81),
        tertiary = Color(0xFF0284C7),
        sentBubbleStart = Color(0xFF7C3AED),
        sentBubbleEnd = Color(0xFF6366F1),
        orbViolet = Color(0xFFEDE9FE),
        orbBlue = Color(0xFFE0E7FF),
        orbIndigo = Color(0xFFF3E8FF),
    ),
    SUNSET_CORAL(
        displayName = "مرجان دافئ",
        primary = Color(0xFFE11D48),
        primaryContainer = Color(0xFFFFE4E6),
        onPrimaryContainer = Color(0xFF881337),
        secondary = Color(0xFFF97316),
        secondaryContainer = Color(0xFFFFEDD5),
        onSecondaryContainer = Color(0xFF7C2D12),
        tertiary = Color(0xFFEC4899),
        sentBubbleStart = Color(0xFFE11D48),
        sentBubbleEnd = Color(0xFFF97316),
        orbViolet = Color(0xFFFFE4E6),
        orbBlue = Color(0xFFFFEDD5),
        orbIndigo = Color(0xFFFDF2F8),
    );

    companion object {
        fun fromRaw(raw: String?): AppAccentPalette =
            entries.firstOrNull { it.name == raw } ?: SOFT_DARK_GLASS
    }
}

enum class BubbleStylePreset(
    val displayName: String,
    val primaryCornerDp: Float,
    val tailCornerDp: Float,
) {
    GLASS_PILL("منحوت متوازن", 22f, 6f),
    CRISP_MODERN("هندسي حاد", 14f, 4f),
    SOFT_ROUND("دائري انسيابي", 26f, 16f);

    companion object {
        fun fromRaw(raw: String?): BubbleStylePreset =
            entries.firstOrNull { it.name == raw } ?: GLASS_PILL
    }
}

@Immutable
data class WesalGlassColors(
    val canvasBase: Color,
    val canvasSecondary: Color,
    val glassHigh: Color,
    val glassMedium: Color,
    val glassLow: Color,
    val surfaceTierInner: Color,
    val glassTintViolet: Color,
    val glassBorderHighlight: Color,
    val glassBorderBottom: Color,
    val glassBorderSubtle: Color,
    val emeraldGlow: Color,
    val glassShadow: Color,
    val orbViolet: Color,
    val orbBlue: Color,
    val orbIndigo: Color,
    val sentBubbleStart: Color,
    val sentBubbleEnd: Color,
    val sentBubbleText: Color,
    val sentBubbleSubtext: Color,
    val receivedBubble: Color,
    val receivedBubbleBorder: Color,
    val readCheckSky: Color,
    val onlinePulse: Color,
    val unreadBadge: Color,
    val missedCallRed: Color,
    val statusSeenMuted: Color,
    val reactionChipBg: Color,
    val wallpaperPreset: WallpaperPreset,
    val accentPalette: AppAccentPalette = AppAccentPalette.SOFT_DARK_GLASS,
    val bubbleStyle: BubbleStylePreset = BubbleStylePreset.GLASS_PILL,
    val fontScale: Float = 1f,
    val isDark: Boolean = true,
)

val LocalWesalColors = staticCompositionLocalOf {
    WesalGlassColors(
        canvasBase = ObsidianCanvasBase,
        canvasSecondary = ObsidianCanvasSecondary,
        glassHigh = ObsidianGlassHigh,
        glassMedium = ObsidianGlassMedium,
        glassLow = ObsidianGlassLow,
        surfaceTierInner = ObsidianInnerLayer,
        glassTintViolet = ObsidianEmeraldPrimary.copy(alpha = 0.16f),
        glassBorderHighlight = ObsidianBorderSpecular,
        glassBorderBottom = ObsidianBorderBottom,
        glassBorderSubtle = ObsidianBorderSubtle,
        emeraldGlow = ObsidianEmeraldGlow,
        glassShadow = ObsidianShadowAmbient,
        orbViolet = AppAccentPalette.SOFT_DARK_GLASS.orbViolet,
        orbBlue = AppAccentPalette.SOFT_DARK_GLASS.orbBlue,
        orbIndigo = AppAccentPalette.SOFT_DARK_GLASS.orbIndigo,
        sentBubbleStart = AppAccentPalette.SOFT_DARK_GLASS.sentBubbleStart,
        sentBubbleEnd = AppAccentPalette.SOFT_DARK_GLASS.sentBubbleEnd,
        sentBubbleText = Color.White,
        sentBubbleSubtext = Color(0xFFD9FFF5),
        receivedBubble = Color(0xF7112026),
        receivedBubbleBorder = Color(0x4734D399),
        readCheckSky = ReadCheckSky,
        onlinePulse = OnlineEmeraldPulse,
        unreadBadge = ObsidianEmeraldPrimary,
        missedCallRed = DestructiveRose,
        statusSeenMuted = StatusSeenMuted,
        reactionChipBg = ReactionChipBg,
        wallpaperPreset = WallpaperPreset.OBSIDIAN_EMERALD,
        accentPalette = AppAccentPalette.SOFT_DARK_GLASS,
        bubbleStyle = BubbleStylePreset.GLASS_PILL,
        fontScale = 1f,
        isDark = true,
    )
}

private val WesalShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun WesalTheme(
    wallpaperPreset: WallpaperPreset = WallpaperPreset.OBSIDIAN_EMERALD,
    accentPalette: AppAccentPalette = AppAccentPalette.SOFT_DARK_GLASS,
    bubbleStyle: BubbleStylePreset = BubbleStylePreset.GLASS_PILL,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val cleanScale = fontScale.coerceIn(0.85f, 1.3f)
    val glassColors = remember(wallpaperPreset, accentPalette, bubbleStyle, cleanScale) {
        if (accentPalette.isDark) {
            WesalGlassColors(
                canvasBase = ObsidianCanvasBase,
                canvasSecondary = ObsidianCanvasSecondary,
                glassHigh = ObsidianGlassHigh,
                glassMedium = ObsidianGlassMedium,
                glassLow = ObsidianGlassLow,
                surfaceTierInner = ObsidianInnerLayer,
                glassTintViolet = accentPalette.primary.copy(alpha = 0.16f),
                glassBorderHighlight = accentPalette.primary.copy(alpha = 0.44f),
                glassBorderBottom = accentPalette.secondary.copy(alpha = 0.16f),
                glassBorderSubtle = accentPalette.primary.copy(alpha = 0.28f),
                emeraldGlow = accentPalette.primary,
                glassShadow = Color(0x66000000),
                orbViolet = accentPalette.orbViolet,
                orbBlue = accentPalette.orbBlue,
                orbIndigo = accentPalette.orbIndigo,
                sentBubbleStart = accentPalette.sentBubbleStart,
                sentBubbleEnd = accentPalette.sentBubbleEnd,
                sentBubbleText = Color.White,
                sentBubbleSubtext = Color(0xFFE0FFF7),
                receivedBubble = Color(0xF7112026),
                receivedBubbleBorder = accentPalette.primary.copy(alpha = 0.34f),
                readCheckSky = ReadCheckSky,
                onlinePulse = OnlineEmeraldPulse,
                unreadBadge = accentPalette.primary,
                missedCallRed = DestructiveRose,
                statusSeenMuted = Color(0xFF94A3B8),
                reactionChipBg = Color(0xF515272E),
                wallpaperPreset = wallpaperPreset,
                accentPalette = accentPalette,
                bubbleStyle = bubbleStyle,
                fontScale = cleanScale,
                isDark = true,
            )
        } else {
            WesalGlassColors(
                canvasBase = SnowCanvasBase,
                canvasSecondary = wallpaperPreset.secondaryTint.copy(alpha = 0.45f),
                glassHigh = GlassSurfaceHigh,
                glassMedium = GlassSurfaceMedium,
                glassLow = GlassSurfaceLow,
                surfaceTierInner = Color(0xFFEBF5F1),
                glassTintViolet = accentPalette.primary.copy(alpha = 0.10f),
                glassBorderHighlight = GlassBorderHighlight,
                glassBorderBottom = accentPalette.secondary.copy(alpha = 0.20f),
                glassBorderSubtle = accentPalette.secondary.copy(alpha = 0.24f),
                emeraldGlow = accentPalette.primary,
                glassShadow = GlassShadowAmbient,
                orbViolet = accentPalette.orbViolet,
                orbBlue = accentPalette.orbBlue,
                orbIndigo = accentPalette.orbIndigo,
                sentBubbleStart = accentPalette.sentBubbleStart,
                sentBubbleEnd = accentPalette.sentBubbleEnd,
                sentBubbleText = SentBubbleContent,
                sentBubbleSubtext = SentBubbleSubtext,
                receivedBubble = ReceivedBubbleGlass,
                receivedBubbleBorder = accentPalette.secondary.copy(alpha = 0.24f),
                readCheckSky = ReadCheckSky,
                onlinePulse = OnlineEmeraldPulse,
                unreadBadge = accentPalette.primary,
                missedCallRed = Color(0xFFE11D48),
                statusSeenMuted = StatusSeenMuted,
                reactionChipBg = Color(0xECEDF8F4),
                wallpaperPreset = wallpaperPreset,
                accentPalette = accentPalette,
                bubbleStyle = bubbleStyle,
                fontScale = cleanScale,
                isDark = false,
            )
        }
    }

    val colorScheme = remember(accentPalette) {
        if (accentPalette.isDark) {
            darkColorScheme(
                primary = accentPalette.primary,
                onPrimary = Color(0xFF03231C),
                primaryContainer = accentPalette.primaryContainer,
                onPrimaryContainer = accentPalette.onPrimaryContainer,
                secondary = accentPalette.secondary,
                onSecondary = Color(0xFF04262A),
                secondaryContainer = accentPalette.secondaryContainer,
                onSecondaryContainer = accentPalette.onSecondaryContainer,
                tertiary = accentPalette.tertiary,
                onTertiary = Color(0xFF042230),
                background = ObsidianCanvasBase,
                onBackground = ObsidianInkPrimary,
                surface = Color(0xFF0F1D23),
                onSurface = ObsidianInkPrimary,
                surfaceVariant = Color(0xFF15272E),
                onSurfaceVariant = ObsidianInkSecondary,
                surfaceContainerLowest = Color(0xFF060C0E),
                surfaceContainerLow = Color(0xFF0B1519),
                surfaceContainer = Color(0xFF101D23),
                surfaceContainerHigh = Color(0xFF14242B),
                surfaceContainerHighest = Color(0xFF192C34),
                surfaceDim = Color(0xFF060C0E),
                surfaceBright = Color(0xFF1A2E36),
                inverseSurface = ObsidianInkPrimary,
                inverseOnSurface = Color(0xFF081418),
                outline = accentPalette.primary.copy(alpha = 0.36f),
                outlineVariant = Color(0x2834D399),
                error = DestructiveRose,
                onError = Color(0xFF3F0614),
            )
        } else {
            lightColorScheme(
                primary = accentPalette.primary,
                onPrimary = Color.White,
                primaryContainer = accentPalette.primaryContainer,
                onPrimaryContainer = accentPalette.onPrimaryContainer,
                secondary = accentPalette.secondary,
                onSecondary = Color.White,
                secondaryContainer = accentPalette.secondaryContainer,
                onSecondaryContainer = accentPalette.onSecondaryContainer,
                tertiary = accentPalette.tertiary,
                onTertiary = Color.White,
                background = SnowCanvasBase,
                onBackground = InkPrimary,
                surface = GlacierPearl,
                onSurface = InkPrimary,
                surfaceVariant = SnowCanvasSecondary,
                onSurfaceVariant = InkSecondary,
                surfaceContainerLowest = GlacierPearl,
                surfaceContainerLow = Color(0xFFF2F8F5),
                surfaceContainer = SnowCanvasSecondary,
                surfaceContainerHigh = Color(0xFFE4EFEA),
                surfaceContainerHighest = Color(0xFFDCEAE4),
                outline = accentPalette.secondary.copy(alpha = 0.24f),
                error = Color(0xFFE11D48),
                onError = Color.White,
            )
        }
    }

    val scaledTypography = remember(cleanScale) {
        wesalTypography(fontScale = cleanScale)
    }

    CompositionLocalProvider(
        LocalWesalColors provides glassColors,
        LocalContentColor provides colorScheme.onBackground,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = scaledTypography,
            shapes = WesalShapes,
            content = content,
        )
    }
}
