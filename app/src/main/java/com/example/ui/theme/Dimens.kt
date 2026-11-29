package com.example.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Unified spatial, radius, stroke, icon, and elevation tokens for the Wesal design system.
 * Strictly follows an 8dp-aligned rhythmic grid with crisp hairline boundaries.
 */
object WesalDimens {
    // Screen & section rhythm
    val ScreenHorizontal = 16.dp
    val SectionGap = 16.dp
    val GroupGap = 12.dp
    val ItemGap = 8.dp
    val CompactGap = 6.dp
    val TightGap = 4.dp

    // Row & panel padding
    val RowHorizontal = 16.dp
    val RowVertical = 11.dp
    val CardPadding = 16.dp
    val CardPaddingCompact = 12.dp
    val SheetPadding = 20.dp

    // Corner radii scale
    val RadiusXs = 6.dp
    val RadiusSm = 10.dp
    val RadiusMd = 12.dp
    val RadiusLg = 16.dp
    val RadiusXl = 20.dp
    val RadiusPill = 24.dp

    // Hairline borders & dividers
    val HairlineWidth = 0.8.dp
    val HairlineFocusedWidth = 1.2.dp
    val DividerThickness = 0.6.dp

    // Elevation ladder
    val ElevationNone = 0.dp
    val ElevationLow = 2.dp
    val ElevationMedium = 4.dp
    val ElevationHigh = 8.dp

    // Icons & accessible touch targets
    val TouchMin = 48.dp
    val ButtonHeight = 48.dp
    val ButtonHeightLg = 52.dp
    val ChipHeight = 36.dp
    val IconXs = 14.dp
    val IconSm = 16.dp
    val IconMd = 20.dp
    val IconLg = 22.dp
    val IconXl = 24.dp

    // Avatars
    val AvatarSm = 34.dp
    val AvatarHeader = 38.dp
    val AvatarCompact = 44.dp
    val AvatarRow = 48.dp
    val AvatarProfile = 80.dp

    // Chrome & component heights
    val TopBarHeight = 56.dp
    val BottomBarHeight = 64.dp
    val VoiceBubbleMaxHeight = 64.dp
    val MaxContentWidth = 600.dp
    val MaxWideContentWidth = 720.dp
}
