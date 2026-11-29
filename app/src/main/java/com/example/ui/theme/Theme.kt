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
        displayName = "أوبسيديان زمردي",
        primaryTint = Color(0xFF0E1217),
        secondaryTint = Color(0xFF131A20),
        patternAlpha = 0.05f,
        isDarkWallpaper = true,
    ),
    MIDNIGHT_SAPPHIRE(
        displayName = "سليت ليلي",
        primaryTint = Color(0xFF0E131B),
        secondaryTint = Color(0xFF131A24),
        patternAlpha = 0.05f,
        isDarkWallpaper = true,
    ),
    VELVET_AMETHYST(
        displayName = "فحمي دافئ",
        primaryTint = Color(0xFF121318),
        secondaryTint = Color(0xFF171920),
        patternAlpha = 0.045f,
        isDarkWallpaper = true,
    ),
    AURORA_LAVENDER(
        displayName = "لؤلؤي زمردي",
        primaryTint = Color(0xFFF3F6F5),
        secondaryTint = Color(0xFFECF2F0),
        patternAlpha = 0.05f,
    ),
    GLACIER_SKY(
        displayName = "ثلجي هادئ",
        primaryTint = Color(0xFFF1F5F8),
        secondaryTint = Color(0xFFEAF0F5),
        patternAlpha = 0.05f,
    ),
    VIOLET_BLOOM(
        displayName = "ضباب رمادي",
        primaryTint = Color(0xFFF3F4F6),
        secondaryTint = Color(0xFFECEEF2),
        patternAlpha = 0.045f,
    ),
    PEARL_MINIMAL(
        displayName = "فاتح محايد",
        primaryTint = Color(0xFFF7F8FA),
        secondaryTint = Color(0xFFF0F2F5),
        patternAlpha = 0.04f,
    );

    companion object {
        fun fromRaw(raw: String?): WallpaperPreset =
            entries.firstOrNull { it.name == raw } ?: OBSIDIAN_EMERALD
    }
}

enum class AppAccentPalette(
    val displayName: String,
    val primary: Color,
    val primaryInk: Color,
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
        displayName = "زمردي فحمي",
        primary = EmeraldJadeSolid,
        primaryInk = EmeraldJadeInk,
        primaryContainer = EmeraldJadeSoft,
        onPrimaryContainer = EmeraldJadeOnSoft,
        secondary = ObsidianInkSecondary,
        secondaryContainer = Color(0xFF1E242E),
        onSecondaryContainer = ObsidianInkPrimary,
        tertiary = EmeraldJadeBright,
        sentBubbleStart = Color(0xFF135C4B),
        sentBubbleEnd = Color(0xFF0E493C),
        orbViolet = Color(0xFF132220),
        orbBlue = Color(0xFF121922),
        orbIndigo = Color(0xFF151C24),
        isDark = true,
    ),
    MIDNIGHT_SAPPHIRE(
        displayName = "فيروزي ليلي",
        primary = Color(0xFF157A8C),
        primaryInk = Color(0xFF38BDF8),
        primaryContainer = Color(0xFF132C36),
        onPrimaryContainer = Color(0xFFBCE8F7),
        secondary = ObsidianInkSecondary,
        secondaryContainer = Color(0xFF1E252F),
        onSecondaryContainer = ObsidianInkPrimary,
        tertiary = Color(0xFF2398AD),
        sentBubbleStart = Color(0xFF145364),
        sentBubbleEnd = Color(0xFF104352),
        orbViolet = Color(0xFF122129),
        orbBlue = Color(0xFF111923),
        orbIndigo = Color(0xFF151D26),
        isDark = true,
    ),
    ABYSSAL_GOLD(
        displayName = "عنبر داكن",
        primary = Color(0xFFB3761C),
        primaryInk = Color(0xFFE7AD48),
        primaryContainer = Color(0xFF2E2414),
        onPrimaryContainer = Color(0xFFF9E5BA),
        secondary = ObsidianInkSecondary,
        secondaryContainer = Color(0xFF22242A),
        onSecondaryContainer = ObsidianInkPrimary,
        tertiary = Color(0xFFC98A2B),
        sentBubbleStart = Color(0xFF563E18),
        sentBubbleEnd = Color(0xFF453112),
        orbViolet = Color(0xFF211C14),
        orbBlue = Color(0xFF181A1F),
        orbIndigo = Color(0xFF1D1B18),
        isDark = true,
    ),
    EMERALD_PEARL(
        displayName = "أبيض زمردي",
        primary = AlabasterAccentSolid,
        primaryInk = AlabasterAccentInk,
        primaryContainer = Color(0xFFE2F4EF),
        onPrimaryContainer = Color(0xFF084A3B),
        secondary = AlabasterInkSecondary,
        secondaryContainer = Color(0xFFEAECEF),
        onSecondaryContainer = AlabasterInkPrimary,
        tertiary = Color(0xFF169678),
        sentBubbleStart = Color(0xFF0E7C62),
        sentBubbleEnd = Color(0xFF0B6852),
        orbViolet = Color(0xFFE7F3F0),
        orbBlue = Color(0xFFEDF2F7),
        orbIndigo = Color(0xFFF1F4F7),
    ),
    SAPPHIRE_SKY(
        displayName = "أبيض فيروزي",
        primary = Color(0xFF136F8A),
        primaryInk = Color(0xFF0F5E76),
        primaryContainer = Color(0xFFE3F2F7),
        onPrimaryContainer = Color(0xFF0A3C4C),
        secondary = AlabasterInkSecondary,
        secondaryContainer = Color(0xFFEAF0F5),
        onSecondaryContainer = AlabasterInkPrimary,
        tertiary = Color(0xFF1D89A8),
        sentBubbleStart = Color(0xFF136F8A),
        sentBubbleEnd = Color(0xFF0F5B72),
        orbViolet = Color(0xFFE4F1F6),
        orbBlue = Color(0xFFEDF4F8),
        orbIndigo = Color(0xFFF0F4F8),
    ),
    AMETHYST_BLOOM(
        displayName = "رمادي أردوازي",
        primary = Color(0xFF3E526E),
        primaryInk = Color(0xFF32445D),
        primaryContainer = Color(0xFFEAEFF5),
        onPrimaryContainer = Color(0xFF1E293B),
        secondary = AlabasterInkSecondary,
        secondaryContainer = Color(0xFFECEEF2),
        onSecondaryContainer = AlabasterInkPrimary,
        tertiary = Color(0xFF516A8C),
        sentBubbleStart = Color(0xFF3E526E),
        sentBubbleEnd = Color(0xFF33445C),
        orbViolet = Color(0xFFE9EEF4),
        orbBlue = Color(0xFFF0F3F7),
        orbIndigo = Color(0xFFF3F5F8),
    ),
    SUNSET_CORAL(
        displayName = "طيني دافئ",
        primary = Color(0xFF9C4B38),
        primaryInk = Color(0xFF873E2D),
        primaryContainer = Color(0xFFF8EBE8),
        onPrimaryContainer = Color(0xFF572216),
        secondary = AlabasterInkSecondary,
        secondaryContainer = Color(0xFFF1ECEA),
        onSecondaryContainer = AlabasterInkPrimary,
        tertiary = Color(0xFFB55A44),
        sentBubbleStart = Color(0xFF9C4B38),
        sentBubbleEnd = Color(0xFF833D2D),
        orbViolet = Color(0xFFF5ECEA),
        orbBlue = Color(0xFFF8F2F0),
        orbIndigo = Color(0xFFF5F3F2),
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

/**
 * Single source of truth for semantic UI tokens across every screen and component.
 * Eliminates arbitrary hardcoded colors and random accent drift.
 */
@Immutable
data class WesalTokens(
    val canvasVoid: Color,
    val canvasBase: Color,
    val surfaceBase: Color,
    val surfaceGrouped: Color,
    val surfaceElevated: Color,
    val surfaceOverlay: Color,
    val surfaceInput: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val inkDisabled: Color,
    val accentSolid: Color,
    val accentInk: Color,
    val accentSoft: Color,
    val onAccentSolid: Color,
    val onAccentSoft: Color,
    val borderHairline: Color,
    val borderSubtle: Color,
    val rimHighlight: Color,
    val statusSuccess: Color,
    val statusWarning: Color,
    val statusError: Color,
    val statusInfo: Color,
    val mediaScrim: Color,
    val shadowAmbient: Color,
    val isDark: Boolean,
)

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

private val DefaultDarkWesalTokens = WesalTokens(
    canvasVoid = ObsidianCanvasVoid,
    canvasBase = ObsidianCanvasBase,
    surfaceBase = ObsidianSurfaceBase,
    surfaceGrouped = ObsidianSurfaceGrouped,
    surfaceElevated = ObsidianSurfaceElevated,
    surfaceOverlay = ObsidianSurfaceOverlay,
    surfaceInput = ObsidianSurfaceInput,
    inkPrimary = ObsidianInkPrimary,
    inkSecondary = ObsidianInkSecondary,
    inkMuted = ObsidianInkMuted,
    inkDisabled = ObsidianInkDisabled,
    accentSolid = EmeraldJadeSolid,
    accentInk = EmeraldJadeInk,
    accentSoft = EmeraldJadeSoft,
    onAccentSolid = Color.White,
    onAccentSoft = EmeraldJadeOnSoft,
    borderHairline = ObsidianBorderHairline,
    borderSubtle = ObsidianBorderSubtle,
    rimHighlight = Color.White.copy(alpha = 0.06f),
    statusSuccess = SemanticSuccess,
    statusWarning = SemanticWarning,
    statusError = SemanticError,
    statusInfo = SemanticInfo,
    mediaScrim = MediaScrimDark,
    shadowAmbient = ObsidianShadowAmbient,
    isDark = true,
)

val LocalWesalTokens = staticCompositionLocalOf { DefaultDarkWesalTokens }

val LocalWesalColors = staticCompositionLocalOf {
    WesalGlassColors(
        canvasBase = ObsidianCanvasBase,
        canvasSecondary = ObsidianSurfaceBase,
        glassHigh = ObsidianSurfaceGrouped,
        glassMedium = ObsidianSurfaceElevated,
        glassLow = ObsidianSurfaceInput,
        surfaceTierInner = ObsidianSurfaceInput,
        glassTintViolet = EmeraldJadeSolid.copy(alpha = 0.12f),
        glassBorderHighlight = ObsidianBorderHairline,
        glassBorderBottom = ObsidianBorderSubtle,
        glassBorderSubtle = ObsidianBorderHairline,
        emeraldGlow = EmeraldJadeInk,
        glassShadow = ObsidianShadowAmbient,
        orbViolet = AppAccentPalette.SOFT_DARK_GLASS.orbViolet,
        orbBlue = AppAccentPalette.SOFT_DARK_GLASS.orbBlue,
        orbIndigo = AppAccentPalette.SOFT_DARK_GLASS.orbIndigo,
        sentBubbleStart = AppAccentPalette.SOFT_DARK_GLASS.sentBubbleStart,
        sentBubbleEnd = AppAccentPalette.SOFT_DARK_GLASS.sentBubbleEnd,
        sentBubbleText = SentBubbleContent,
        sentBubbleSubtext = SentBubbleSubtext,
        receivedBubble = Color(0xFF181D25),
        receivedBubbleBorder = ObsidianBorderHairline,
        readCheckSky = ReadCheckTint,
        onlinePulse = SemanticSuccess,
        unreadBadge = EmeraldJadeSolid,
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

object WesalThemeTokens {
    val colors: WesalTokens
        @Composable get() = LocalWesalTokens.current
}

private val WesalShapes = Shapes(
    extraSmall = RoundedCornerShape(WesalDimens.RadiusXs),
    small = RoundedCornerShape(WesalDimens.RadiusSm),
    medium = RoundedCornerShape(WesalDimens.RadiusMd),
    large = RoundedCornerShape(WesalDimens.RadiusLg),
    extraLarge = RoundedCornerShape(WesalDimens.RadiusXl),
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

    val tokens = remember(accentPalette) {
        if (accentPalette.isDark) {
            WesalTokens(
                canvasVoid = ObsidianCanvasVoid,
                canvasBase = ObsidianCanvasBase,
                surfaceBase = ObsidianSurfaceBase,
                surfaceGrouped = ObsidianSurfaceGrouped,
                surfaceElevated = ObsidianSurfaceElevated,
                surfaceOverlay = ObsidianSurfaceOverlay,
                surfaceInput = ObsidianSurfaceInput,
                inkPrimary = ObsidianInkPrimary,
                inkSecondary = ObsidianInkSecondary,
                inkMuted = ObsidianInkMuted,
                inkDisabled = ObsidianInkDisabled,
                accentSolid = accentPalette.primary,
                accentInk = accentPalette.primaryInk,
                accentSoft = accentPalette.primaryContainer,
                onAccentSolid = Color.White,
                onAccentSoft = accentPalette.onPrimaryContainer,
                borderHairline = ObsidianBorderHairline,
                borderSubtle = ObsidianBorderSubtle,
                rimHighlight = Color.White.copy(alpha = 0.06f),
                statusSuccess = SemanticSuccess,
                statusWarning = SemanticWarning,
                statusError = SemanticError,
                statusInfo = SemanticInfo,
                mediaScrim = MediaScrimDark,
                shadowAmbient = ObsidianShadowAmbient,
                isDark = true,
            )
        } else {
            WesalTokens(
                canvasVoid = AlabasterCanvasBase,
                canvasBase = AlabasterCanvasBase,
                surfaceBase = AlabasterSurfaceBase,
                surfaceGrouped = AlabasterSurfaceGrouped,
                surfaceElevated = AlabasterSurfaceElevated,
                surfaceOverlay = Color(0xFFE7ECF3),
                surfaceInput = AlabasterSurfaceInput,
                inkPrimary = AlabasterInkPrimary,
                inkSecondary = AlabasterInkSecondary,
                inkMuted = AlabasterInkMuted,
                inkDisabled = AlabasterInkDisabled,
                accentSolid = accentPalette.primary,
                accentInk = accentPalette.primaryInk,
                accentSoft = accentPalette.primaryContainer,
                onAccentSolid = Color.White,
                onAccentSoft = accentPalette.onPrimaryContainer,
                borderHairline = AlabasterBorderHairline,
                borderSubtle = AlabasterBorderSubtle,
                rimHighlight = Color.White.copy(alpha = 0.72f),
                statusSuccess = SemanticSuccess,
                statusWarning = SemanticWarning,
                statusError = SemanticError,
                statusInfo = Color(0xFF0284C7),
                mediaScrim = MediaScrimDark,
                shadowAmbient = AlabasterShadowAmbient,
                isDark = false,
            )
        }
    }

    val glassColors = remember(wallpaperPreset, accentPalette, bubbleStyle, cleanScale, tokens) {
        WesalGlassColors(
            canvasBase = tokens.canvasBase,
            canvasSecondary = tokens.surfaceBase,
            glassHigh = tokens.surfaceGrouped,
            glassMedium = tokens.surfaceElevated,
            glassLow = tokens.surfaceInput,
            surfaceTierInner = tokens.surfaceInput,
            glassTintViolet = accentPalette.primary.copy(alpha = if (tokens.isDark) 0.12f else 0.08f),
            glassBorderHighlight = tokens.borderHairline,
            glassBorderBottom = tokens.borderSubtle,
            glassBorderSubtle = tokens.borderHairline,
            emeraldGlow = tokens.accentInk,
            glassShadow = tokens.shadowAmbient,
            orbViolet = accentPalette.orbViolet,
            orbBlue = accentPalette.orbBlue,
            orbIndigo = accentPalette.orbIndigo,
            sentBubbleStart = accentPalette.sentBubbleStart,
            sentBubbleEnd = accentPalette.sentBubbleEnd,
            sentBubbleText = SentBubbleContent,
            sentBubbleSubtext = SentBubbleSubtext,
            receivedBubble = if (tokens.isDark) Color(0xFF181D25) else AlabasterSurfaceBase,
            receivedBubbleBorder = tokens.borderHairline,
            readCheckSky = if (tokens.isDark) ReadCheckTint else Color(0xFFB5EFE0),
            onlinePulse = SemanticSuccess,
            unreadBadge = accentPalette.primary,
            missedCallRed = SemanticError,
            statusSeenMuted = tokens.inkMuted,
            reactionChipBg = if (tokens.isDark) tokens.surfaceElevated else tokens.surfaceInput,
            wallpaperPreset = wallpaperPreset,
            accentPalette = accentPalette,
            bubbleStyle = bubbleStyle,
            fontScale = cleanScale,
            isDark = tokens.isDark,
        )
    }

    val colorScheme = remember(accentPalette, tokens) {
        if (accentPalette.isDark) {
            darkColorScheme(
                primary = accentPalette.primary,
                onPrimary = Color.White,
                primaryContainer = accentPalette.primaryContainer,
                onPrimaryContainer = accentPalette.onPrimaryContainer,
                secondary = accentPalette.secondary,
                onSecondary = ObsidianCanvasVoid,
                secondaryContainer = accentPalette.secondaryContainer,
                onSecondaryContainer = accentPalette.onSecondaryContainer,
                tertiary = accentPalette.tertiary,
                onTertiary = Color.White,
                background = tokens.canvasBase,
                onBackground = tokens.inkPrimary,
                surface = tokens.surfaceBase,
                onSurface = tokens.inkPrimary,
                surfaceVariant = tokens.surfaceInput,
                onSurfaceVariant = tokens.inkSecondary,
                surfaceContainerLowest = tokens.canvasVoid,
                surfaceContainerLow = tokens.canvasBase,
                surfaceContainer = tokens.surfaceGrouped,
                surfaceContainerHigh = tokens.surfaceElevated,
                surfaceContainerHighest = tokens.surfaceOverlay,
                surfaceDim = tokens.canvasBase,
                surfaceBright = tokens.surfaceOverlay,
                inverseSurface = tokens.inkPrimary,
                inverseOnSurface = tokens.canvasBase,
                outline = Color(0xFF353D4B),
                outlineVariant = tokens.borderHairline,
                error = SemanticError,
                onError = Color.White,
                errorContainer = Color(0xFF3E181B),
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
                background = tokens.canvasBase,
                onBackground = tokens.inkPrimary,
                surface = tokens.surfaceBase,
                onSurface = tokens.inkPrimary,
                surfaceVariant = tokens.surfaceInput,
                onSurfaceVariant = tokens.inkSecondary,
                surfaceContainerLowest = tokens.surfaceBase,
                surfaceContainerLow = Color(0xFFFAFBFD),
                surfaceContainer = tokens.surfaceInput,
                surfaceContainerHigh = Color(0xFFE9EDF3),
                surfaceContainerHighest = Color(0xFFE1E6EE),
                outline = Color(0xFFC8D0DC),
                outlineVariant = tokens.borderHairline,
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
        LocalWesalTokens provides tokens,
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
