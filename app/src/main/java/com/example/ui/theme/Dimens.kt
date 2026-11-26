package com.example.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Unified spatial, sizing, and stroke tokens for the Wesal messaging design system.
 * Enforces restrained alignment, consistent touch targets, and crisp hairline hierarchy.
 */
object WesalDimens {
    // Screen & section rhythm (8dp grid)
    val ScreenHorizontal = 16.dp
    val SectionGap = 16.dp
    val GroupGap = 12.dp
    val ItemGap = 8.dp
    val CompactGap = 6.dp
    val TightGap = 4.dp

    // List row & card padding
    val RowHorizontal = 16.dp
    val RowVertical = 10.dp
    val CardPadding = 14.dp
    val CardPaddingCompact = 12.dp

    // Corner radii (restrained contemporary scale)
    val RadiusXs = 6.dp
    val RadiusSm = 10.dp
    val RadiusMd = 12.dp
    val RadiusLg = 16.dp
    val RadiusXl = 20.dp

    // Hairline borders & dividers
    val HairlineWidth = 0.8.dp
    val DividerThickness = 0.6.dp

    // Icons & touch targets
    val TouchMin = 48.dp
    val IconXs = 14.dp
    val IconSm = 16.dp
    val IconMd = 20.dp
    val IconLg = 22.dp

    // Avatars
    val AvatarHeader = 38.dp
    val AvatarCompact = 44.dp
    val AvatarRow = 48.dp
    val AvatarProfile = 76.dp

    // Chrome & component heights
    val TopBarHeight = 56.dp
    val BottomBarHeight = 64.dp
    val VoiceBubbleMaxHeight = 64.dp
    val MaxContentWidth = 600.dp
}
