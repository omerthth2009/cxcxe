package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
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
    )
}

private val WesalLightGlassScheme = lightColorScheme(
    primary = AuroraVioletPrimary,
    onPrimary = AuroraOnPrimary,
    primaryContainer = AuroraPrimaryContainer,
    onPrimaryContainer = AuroraOnPrimaryContainer,
    secondary = SapphireBlueSecondary,
    onSecondary = SapphireOnSecondary,
    secondaryContainer = SapphireSecondaryContainer,
    onSecondaryContainer = SapphireOnSecondaryContainer,
    tertiary = IrisAccentTertiary,
    background = SnowCanvasBase,
    onBackground = InkPrimary,
    surface = GlacierPearl,
    onSurface = InkPrimary,
    surfaceVariant = SnowCanvasSecondary,
    onSurfaceVariant = InkSecondary,
    outline = GlassBorderSubtle,
    error = DestructiveRose,
)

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
    content: @Composable () -> Unit,
) {
    val glassColors = WesalGlassColors(
        canvasBase = SnowCanvasBase,
        canvasSecondary = wallpaperPreset.secondaryTint.copy(alpha = 0.45f),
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
        wallpaperPreset = wallpaperPreset,
    )

    CompositionLocalProvider(LocalWesalColors provides glassColors) {
        MaterialTheme(
            colorScheme = WesalLightGlassScheme,
            typography = WesalTypography,
            shapes = WesalShapes,
            content = content,
        )
    }
}
