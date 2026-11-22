package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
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
) {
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
            entries.firstOrNull { it.name == raw } ?: AURORA_LAVENDER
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
    ),
    SOFT_DARK_GLASS(
        displayName = "ليلي زجاجي",
        primary = Color(0xFF2DD4BF),
        primaryContainer = Color(0xFF134E4A),
        onPrimaryContainer = Color(0xFFCCFBF1),
        secondary = Color(0xFF38BDF8),
        secondaryContainer = Color(0xFF0C4A6E),
        onSecondaryContainer = Color(0xFFE0F2FE),
        tertiary = Color(0xFFA78BFA),
        sentBubbleStart = Color(0xFF0D9488),
        sentBubbleEnd = Color(0xFF0284C7),
        orbViolet = Color(0xFF113537),
        orbBlue = Color(0xFF0E1D2F),
        orbIndigo = Color(0xFF1A2238),
        isDark = true,
    );

    companion object {
        fun fromRaw(raw: String?): AppAccentPalette =
            entries.firstOrNull { it.name == raw } ?: EMERALD_PEARL
    }
}

enum class BubbleStylePreset(
    val displayName: String,
    val primaryCornerDp: Float,
    val tailCornerDp: Float,
) {
    GLASS_PILL("زجاجي منساب", 22f, 6f),
    CRISP_MODERN("عصري محدد", 14f, 4f),
    SOFT_ROUND("دائري ناعم", 26f, 18f);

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
    val glassTintViolet: Color,
    val glassBorderHighlight: Color,
    val glassBorderSubtle: Color,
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
    val accentPalette: AppAccentPalette = AppAccentPalette.EMERALD_PEARL,
    val bubbleStyle: BubbleStylePreset = BubbleStylePreset.GLASS_PILL,
    val fontScale: Float = 1f,
    val isDark: Boolean = false,
)

val LocalWesalColors = staticCompositionLocalOf {
    WesalGlassColors(
        canvasBase = SnowCanvasBase,
        canvasSecondary = SnowCanvasSecondary,
        glassHigh = GlassSurfaceHigh,
        glassMedium = GlassSurfaceMedium,
        glassLow = GlassSurfaceLow,
        glassTintViolet = GlassSurfaceTintViolet,
        glassBorderHighlight = GlassBorderHighlight,
        glassBorderSubtle = GlassBorderSubtle,
        glassShadow = GlassShadowAmbient,
        orbViolet = OrchidGlowOrb,
        orbBlue = PeriwinkleGlowOrb,
        orbIndigo = IceMintGlowOrb,
        sentBubbleStart = SentBubbleStart,
        sentBubbleEnd = SentBubbleEnd,
        sentBubbleText = SentBubbleContent,
        sentBubbleSubtext = SentBubbleSubtext,
        receivedBubble = ReceivedBubbleGlass,
        receivedBubbleBorder = ReceivedBubbleBorder,
        readCheckSky = ReadCheckSky,
        onlinePulse = OnlineEmeraldPulse,
        unreadBadge = UnreadVioletBadge,
        missedCallRed = DestructiveRose,
        statusSeenMuted = StatusSeenMuted,
        reactionChipBg = ReactionChipBg,
        wallpaperPreset = WallpaperPreset.AURORA_LAVENDER,
        accentPalette = AppAccentPalette.EMERALD_PEARL,
        bubbleStyle = BubbleStylePreset.GLASS_PILL,
        fontScale = 1f,
        isDark = false,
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
    wallpaperPreset: WallpaperPreset = WallpaperPreset.AURORA_LAVENDER,
    accentPalette: AppAccentPalette = AppAccentPalette.EMERALD_PEARL,
    bubbleStyle: BubbleStylePreset = BubbleStylePreset.GLASS_PILL,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val cleanScale = fontScale.coerceIn(0.85f, 1.3f)
    val glassColors = remember(wallpaperPreset, accentPalette, bubbleStyle, cleanScale) {
        if (accentPalette.isDark) {
            WesalGlassColors(
                canvasBase = Color(0xFF0A1216),
                canvasSecondary = Color(0xFF122029),
                glassHigh = Color(0xEA14222B),
                glassMedium = Color(0xCC192933),
                glassLow = Color(0xA81D2F3B),
                glassTintViolet = accentPalette.primary.copy(alpha = 0.14f),
                glassBorderHighlight = Color(0x36FFFFFF),
                glassBorderSubtle = accentPalette.primary.copy(alpha = 0.30f),
                glassShadow = Color(0x40000000),
                orbViolet = accentPalette.orbViolet,
                orbBlue = accentPalette.orbBlue,
                orbIndigo = accentPalette.orbIndigo,
                sentBubbleStart = accentPalette.sentBubbleStart,
                sentBubbleEnd = accentPalette.sentBubbleEnd,
                sentBubbleText = Color.White,
                sentBubbleSubtext = Color(0xFFE0F7F4),
                receivedBubble = Color(0xEB172731),
                receivedBubbleBorder = Color(0x3D38BDF8),
                readCheckSky = ReadCheckSky,
                onlinePulse = OnlineEmeraldPulse,
                unreadBadge = accentPalette.primary,
                missedCallRed = Color(0xFFFB7185),
                statusSeenMuted = Color(0xFF94A3B8),
                reactionChipBg = Color(0xE01B2C36),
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
                glassTintViolet = accentPalette.primary.copy(alpha = 0.09f),
                glassBorderHighlight = GlassBorderHighlight,
                glassBorderSubtle = accentPalette.secondary.copy(alpha = 0.24f),
                glassShadow = GlassShadowAmbient,
                orbViolet = accentPalette.orbViolet,
                orbBlue = accentPalette.orbBlue,
                orbIndigo = accentPalette.orbIndigo,
                sentBubbleStart = accentPalette.sentBubbleStart,
                sentBubbleEnd = accentPalette.sentBubbleEnd,
                sentBubbleText = SentBubbleContent,
                sentBubbleSubtext = SentBubbleSubtext,
                receivedBubble = ReceivedBubbleGlass,
                receivedBubbleBorder = accentPalette.secondary.copy(alpha = 0.22f),
                readCheckSky = ReadCheckSky,
                onlinePulse = OnlineEmeraldPulse,
                unreadBadge = accentPalette.primary,
                missedCallRed = DestructiveRose,
                statusSeenMuted = StatusSeenMuted,
                reactionChipBg = ReactionChipBg,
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
                onPrimary = Color(0xFF042F2E),
                primaryContainer = accentPalette.primaryContainer,
                onPrimaryContainer = accentPalette.onPrimaryContainer,
                secondary = accentPalette.secondary,
                onSecondary = Color(0xFF082F49),
                secondaryContainer = accentPalette.secondaryContainer,
                onSecondaryContainer = accentPalette.onSecondaryContainer,
                tertiary = accentPalette.tertiary,
                background = Color(0xFF0A1216),
                onBackground = Color(0xFFF1F5F9),
                surface = Color(0xFF132028),
                onSurface = Color(0xFFF1F5F9),
                surfaceVariant = Color(0xFF1A2B35),
                onSurfaceVariant = Color(0xFF9FB3C0),
                outline = Color(0x4D2DD4BF),
                error = Color(0xFFFB7185),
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
                background = SnowCanvasBase,
                onBackground = InkPrimary,
                surface = GlacierPearl,
                onSurface = InkPrimary,
                surfaceVariant = SnowCanvasSecondary,
                onSurfaceVariant = InkSecondary,
                outline = accentPalette.secondary.copy(alpha = 0.24f),
                error = DestructiveRose,
            )
        }
    }

    val scaledTypography = remember(cleanScale) {
        wesalTypography(fontScale = cleanScale)
    }

    CompositionLocalProvider(LocalWesalColors provides glassColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = scaledTypography,
            shapes = WesalShapes,
            content = content,
        )
    }
}
