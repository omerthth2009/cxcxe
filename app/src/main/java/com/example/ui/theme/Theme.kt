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
    val ScreenHorizontal = WesalDimens.ScreenHorizontal
    val CardPadding = WesalDimens.CardPadding
    val ItemGap = WesalDimens.ItemGap
    val SectionGap = WesalDimens.SectionGap
    val TouchMin = WesalDimens.TouchMin
    val NavIcon = WesalDimens.IconLg
    val ActionIcon = WesalDimens.IconMd
    val HeaderHeight = WesalDimens.TopBarHeight
}

enum class WallpaperPreset(
    val displayName: String,
    val primaryTint: Color,
    val secondaryTint: Color,
    val patternAlpha: Float,
    val isDarkWallpaper: Boolean = false,
) {
    OBSIDIAN_EMERALD(
        displayName = "فحمي هادئ",
        primaryTint = Color(0xFF12151B),
        secondaryTint = Color(0xFF161A22),
        patternAlpha = 0.08f,
        isDarkWallpaper = true,
    ),
    MIDNIGHT_SAPPHIRE(
        displayName = "نيلي ليلي",
        primaryTint = Color(0xFF111622),
        secondaryTint = Color(0xFF151C2C),
        patternAlpha = 0.08f,
        isDarkWallpaper = true,
    ),
    VELVET_AMETHYST(
        displayName = "رمادي ليلي",
        primaryTint = Color(0xFF16151E),
        secondaryTint = Color(0xFF1C1B26),
        patternAlpha = 0.08f,
        isDarkWallpaper = true,
    ),
    AURORA_LAVENDER(
        displayName = "نيلي فاتح",
        primaryTint = Color(0xFFEEF1FA),
        secondaryTint = Color(0xFFF4F6FC),
        patternAlpha = 0.08f,
    ),
    GLACIER_SKY(
        displayName = "ثلجي أزرق",
        primaryTint = Color(0xFFEDF4FB),
        secondaryTint = Color(0xFFF3F8FD),
        patternAlpha = 0.08f,
    ),
    VIOLET_BLOOM(
        displayName = "ضباب رمادي",
        primaryTint = Color(0xFFEFF2F6),
        secondaryTint = Color(0xFFF5F7FA),
        patternAlpha = 0.07f,
    ),
    PEARL_MINIMAL(
        displayName = "فاتح محايد",
        primaryTint = Color(0xFFF7F8FA),
        secondaryTint = Color(0xFFF1F3F7),
        patternAlpha = 0.05f,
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
        displayName = "نيلي فحمي",
        primary = Color(0xFF5B7CFA),
        primaryContainer = Color(0xFF232D4B),
        onPrimaryContainer = Color(0xFFDCE4FF),
        secondary = Color(0xFF8C9BB2),
        secondaryContainer = Color(0xFF232933),
        onSecondaryContainer = Color(0xFFD5DCE6),
        tertiary = Color(0xFF748FFC),
        sentBubbleStart = Color(0xFF2B4078),
        sentBubbleEnd = Color(0xFF253769),
        orbViolet = Color(0xFF1C2333),
        orbBlue = Color(0xFF171D29),
        orbIndigo = Color(0xFF1F2738),
        isDark = true,
    ),
    MIDNIGHT_SAPPHIRE(
        displayName = "أزرق هادئ",
        primary = Color(0xFF4DABF7),
        primaryContainer = Color(0xFF18314A),
        onPrimaryContainer = Color(0xFFD0EBFF),
        secondary = Color(0xFF8C9BB2),
        secondaryContainer = Color(0xFF212B36),
        onSecondaryContainer = Color(0xFFD5E1ED),
        tertiary = Color(0xFF748FFC),
        sentBubbleStart = Color(0xFF1C4E80),
        sentBubbleEnd = Color(0xFF18426D),
        orbViolet = Color(0xFF162536),
        orbBlue = Color(0xFF132030),
        orbIndigo = Color(0xFF1A2A3D),
        isDark = true,
    ),
    ABYSSAL_GOLD(
        displayName = "عنبر دافئ",
        primary = Color(0xFFE5A93B),
        primaryContainer = Color(0xFF3A2D15),
        onPrimaryContainer = Color(0xFFFEF0D1),
        secondary = Color(0xFFA1A8B3),
        secondaryContainer = Color(0xFF262930),
        onSecondaryContainer = Color(0xFFE2E6EC),
        tertiary = Color(0xFFD97706),
        sentBubbleStart = Color(0xFF473A22),
        sentBubbleEnd = Color(0xFF3B301B),
        orbViolet = Color(0xFF262118),
        orbBlue = Color(0xFF1E1D1B),
        orbIndigo = Color(0xFF242019),
        isDark = true,
    ),
    EMERALD_PEARL(
        displayName = "أبيض نيلي",
        primary = Color(0xFF3B5BDB),
        primaryContainer = Color(0xFFE5EBFF),
        onPrimaryContainer = Color(0xFF162459),
        secondary = Color(0xFF5A6473),
        secondaryContainer = Color(0xFFEAECEF),
        onSecondaryContainer = Color(0xFF1E242C),
        tertiary = Color(0xFF4C6EF5),
        sentBubbleStart = Color(0xFF3B5BDB),
        sentBubbleEnd = Color(0xFF364FC7),
        orbViolet = Color(0xFFE5EBFF),
        orbBlue = Color(0xFFEDF2FF),
        orbIndigo = Color(0xFFF1F3F8),
    ),
    SAPPHIRE_SKY(
        displayName = "أزرق سحابي",
        primary = Color(0xFF1971C2),
        primaryContainer = Color(0xFFE7F5FF),
        onPrimaryContainer = Color(0xFF0B3B69),
        secondary = Color(0xFF5A6473),
        secondaryContainer = Color(0xFFEAF0F6),
        onSecondaryContainer = Color(0xFF1C2936),
        tertiary = Color(0xFF228BE6),
        sentBubbleStart = Color(0xFF1971C2),
        sentBubbleEnd = Color(0xFF1864AB),
        orbViolet = Color(0xFFD0EBFF),
        orbBlue = Color(0xFFE7F5FF),
        orbIndigo = Color(0xFFEEF4FA),
    ),
    AMETHYST_BLOOM(
        displayName = "بنفسجي هادئ",
        primary = Color(0xFF5F3DC4),
        primaryContainer = Color(0xFFF3F0FF),
        onPrimaryContainer = Color(0xFF2E1A6B),
        secondary = Color(0xFF5A6473),
        secondaryContainer = Color(0xFFECEBF2),
        onSecondaryContainer = Color(0xFF232230),
        tertiary = Color(0xFF7048E8),
        sentBubbleStart = Color(0xFF5F3DC4),
        sentBubbleEnd = Color(0xFF5235A8),
        orbViolet = Color(0xFFE5DBFF),
        orbBlue = Color(0xFFF3F0FF),
        orbIndigo = Color(0xFFEEEBFA),
    ),
    SUNSET_CORAL(
        displayName = "مرجاني هادئ",
        primary = Color(0xFFC2255C),
        primaryContainer = Color(0xFFFFF0F6),
        onPrimaryContainer = Color(0xFF6B1032),
        secondary = Color(0xFF5A6473),
        secondaryContainer = Color(0xFFF2ECEF),
        onSecondaryContainer = Color(0xFF302329),
        tertiary = Color(0xFFD6336C),
        sentBubbleStart = Color(0xFFC2255C),
        sentBubbleEnd = Color(0xFFA61E4D),
        orbViolet = Color(0xFFFFDEEB),
        orbBlue = Color(0xFFFFF0F6),
        orbIndigo = Color(0xFFF8EEF2),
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
    GLASS_PILL("متوازن", 16f, 4f),
    CRISP_MODERN("حاد", 12f, 3f),
    SOFT_ROUND("ناعم", 20f, 8f);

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
        canvasBase = CharcoalCanvasBase,
        canvasSecondary = CharcoalCanvasSecondary,
        glassHigh = CharcoalCanvasSecondary,
        glassMedium = CharcoalSurfaceTier,
        glassLow = Color(0xFF121519),
        surfaceTierInner = CharcoalSurfaceTier,
        glassTintViolet = IndigoAccentPrimary.copy(alpha = 0.12f),
        glassBorderHighlight = CharcoalBorderHairline,
        glassBorderBottom = CharcoalBorderSubtle,
        glassBorderSubtle = CharcoalBorderHairline,
        emeraldGlow = IndigoAccentPrimary,
        glassShadow = CharcoalShadowAmbient,
        orbViolet = AppAccentPalette.SOFT_DARK_GLASS.orbViolet,
        orbBlue = AppAccentPalette.SOFT_DARK_GLASS.orbBlue,
        orbIndigo = AppAccentPalette.SOFT_DARK_GLASS.orbIndigo,
        sentBubbleStart = AppAccentPalette.SOFT_DARK_GLASS.sentBubbleStart,
        sentBubbleEnd = AppAccentPalette.SOFT_DARK_GLASS.sentBubbleEnd,
        sentBubbleText = SentBubbleContent,
        sentBubbleSubtext = SentBubbleSubtext,
        receivedBubble = Color(0xFF181C22),
        receivedBubbleBorder = CharcoalBorderHairline,
        readCheckSky = ReadCheckTint,
        onlinePulse = SemanticSuccess,
        unreadBadge = IndigoAccentPrimary,
        missedCallRed = SemanticError,
        statusSeenMuted = StatusSeenMuted,
        reactionChipBg = ReactionChipBgDark,
        wallpaperPreset = WallpaperPreset.OBSIDIAN_EMERALD,
        accentPalette = AppAccentPalette.SOFT_DARK_GLASS,
        bubbleStyle = BubbleStylePreset.GLASS_PILL,
        fontScale = 1f,
        isDark = true,
    )
}

private val WesalShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp),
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
                canvasBase = CharcoalCanvasBase,
                canvasSecondary = CharcoalCanvasSecondary,
                glassHigh = CharcoalCanvasSecondary,
                glassMedium = CharcoalSurfaceTier,
                glassLow = Color(0xFF121519),
                surfaceTierInner = CharcoalSurfaceTier,
                glassTintViolet = accentPalette.primary.copy(alpha = 0.12f),
                glassBorderHighlight = CharcoalBorderHairline,
                glassBorderBottom = CharcoalBorderSubtle,
                glassBorderSubtle = CharcoalBorderHairline,
                emeraldGlow = accentPalette.primary,
                glassShadow = CharcoalShadowAmbient,
                orbViolet = accentPalette.orbViolet,
                orbBlue = accentPalette.orbBlue,
                orbIndigo = accentPalette.orbIndigo,
                sentBubbleStart = accentPalette.sentBubbleStart,
                sentBubbleEnd = accentPalette.sentBubbleEnd,
                sentBubbleText = SentBubbleContent,
                sentBubbleSubtext = SentBubbleSubtext,
                receivedBubble = Color(0xFF181C22),
                receivedBubbleBorder = CharcoalBorderHairline,
                readCheckSky = ReadCheckTint,
                onlinePulse = SemanticSuccess,
                unreadBadge = accentPalette.primary,
                missedCallRed = SemanticError,
                statusSeenMuted = StatusSeenMuted,
                reactionChipBg = ReactionChipBgDark,
                wallpaperPreset = wallpaperPreset,
                accentPalette = accentPalette,
                bubbleStyle = bubbleStyle,
                fontScale = cleanScale,
                isDark = true,
            )
        } else {
            WesalGlassColors(
                canvasBase = LightCanvasBase,
                canvasSecondary = LightCanvasSecondary,
                glassHigh = LightCanvasSecondary,
                glassMedium = LightSurfaceTier,
                glassLow = Color(0xFFF2F4F8),
                surfaceTierInner = LightSurfaceTier,
                glassTintViolet = accentPalette.primary.copy(alpha = 0.09f),
                glassBorderHighlight = LightBorderHairline,
                glassBorderBottom = LightBorderSubtle,
                glassBorderSubtle = LightBorderHairline,
                emeraldGlow = accentPalette.primary,
                glassShadow = LightShadowAmbient,
                orbViolet = accentPalette.orbViolet,
                orbBlue = accentPalette.orbBlue,
                orbIndigo = accentPalette.orbIndigo,
                sentBubbleStart = accentPalette.sentBubbleStart,
                sentBubbleEnd = accentPalette.sentBubbleEnd,
                sentBubbleText = SentBubbleContent,
                sentBubbleSubtext = SentBubbleSubtext,
                receivedBubble = LightCanvasSecondary,
                receivedBubbleBorder = LightBorderHairline,
                readCheckSky = Color(0xFFB8C9FF),
                onlinePulse = SemanticSuccess,
                unreadBadge = accentPalette.primary,
                missedCallRed = SemanticError,
                statusSeenMuted = StatusSeenMuted,
                reactionChipBg = LightSurfaceTier,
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
                onPrimary = Color.White,
                primaryContainer = accentPalette.primaryContainer,
                onPrimaryContainer = accentPalette.onPrimaryContainer,
                secondary = accentPalette.secondary,
                onSecondary = Color(0xFF0E1013),
                secondaryContainer = accentPalette.secondaryContainer,
                onSecondaryContainer = accentPalette.onSecondaryContainer,
                tertiary = accentPalette.tertiary,
                onTertiary = Color.White,
                background = CharcoalCanvasBase,
                onBackground = CharcoalInkPrimary,
                surface = CharcoalCanvasSecondary,
                onSurface = CharcoalInkPrimary,
                surfaceVariant = CharcoalSurfaceTier,
                onSurfaceVariant = CharcoalInkSecondary,
                surfaceContainerLowest = Color(0xFF0A0C0E),
                surfaceContainerLow = CharcoalCanvasBase,
                surfaceContainer = CharcoalCanvasSecondary,
                surfaceContainerHigh = CharcoalSurfaceTier,
                surfaceContainerHighest = Color(0xFF232830),
                surfaceDim = CharcoalCanvasBase,
                surfaceBright = Color(0xFF252A33),
                inverseSurface = CharcoalInkPrimary,
                inverseOnSurface = CharcoalCanvasBase,
                outline = Color(0xFF343B46),
                outlineVariant = CharcoalBorderHairline,
                error = SemanticError,
                onError = Color.White,
                errorContainer = Color(0xFF3F1619),
                onErrorContainer = Color(0xFFFFDADC),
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
                background = LightCanvasBase,
                onBackground = LightInkPrimary,
                surface = LightCanvasSecondary,
                onSurface = LightInkPrimary,
                surfaceVariant = LightSurfaceTier,
                onSurfaceVariant = LightInkSecondary,
                surfaceContainerLowest = LightCanvasSecondary,
                surfaceContainerLow = Color(0xFFF9FAFC),
                surfaceContainer = LightSurfaceTier,
                surfaceContainerHigh = Color(0xFFE7EBF1),
                surfaceContainerHighest = Color(0xFFE0E5EC),
                outline = Color(0xFFCBD2DC),
                outlineVariant = LightBorderHairline,
                error = SemanticError,
                onError = Color.White,
                errorContainer = Color(0xFFFFE5E6),
                onErrorContainer = Color(0xFF7A1519),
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
