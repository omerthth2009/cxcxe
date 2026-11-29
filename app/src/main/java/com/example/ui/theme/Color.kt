package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// -----------------------------------------------------------------------------
// Wesal Unified Color Palette — Obsidian Slate & Emerald-Jade Luxury System
// -----------------------------------------------------------------------------

// Dark Surface Ladder (Layered Obsidian Slate)
val ObsidianCanvasVoid = Color(0xFF0A0C0F)       // Deepest app canvas & scrim base
val ObsidianCanvasBase = Color(0xFF0E1116)       // Primary screen background
val ObsidianSurfaceBase = Color(0xFF14181F)      // Header / navigation dock / base containers
val ObsidianSurfaceGrouped = Color(0xFF171C24)   // Grouped panels & list sections
val ObsidianSurfaceElevated = Color(0xFF1D232D)  // Bottom sheets, dialogs, popovers
val ObsidianSurfaceOverlay = Color(0xFF232A36)   // Pressed/active elevated controls
val ObsidianSurfaceInput = Color(0xFF12161C)     // Recessed text inputs & search pills

// Dark Hairlines & Lighting
val ObsidianBorderHairline = Color(0xFF262D38)
val ObsidianBorderSubtle = Color(0xFF1D232C)
val ObsidianShadowAmbient = Color(0x4D000000)

// Dark Ink Hierarchy (High-contrast neutral silver/alabaster — never muddy gray)
val ObsidianInkPrimary = Color(0xFFF3F5F8)       // Headings, display names, message body
val ObsidianInkSecondary = Color(0xFFA7B1BF)     // Subtitles, message previews, descriptions
val ObsidianInkMuted = Color(0xFF758090)         // Timestamps, captions, metadata counters
val ObsidianInkDisabled = Color(0xFF4C5563)      // Disabled labels & controls

// Signature Restrained Accent (Emerald-Jade)
val EmeraldJadeSolid = Color(0xFF12866B)         // Primary buttons, active FAB, unread pill (high contrast w/ white)
val EmeraldJadeInk = Color(0xFF34D3AE)           // Active nav text, @handles, focused borders, interactive icons
val EmeraldJadeBright = Color(0xFF26B896)        // Subtle gradient end / shimmer accent
val EmeraldJadeSoft = Color(0xFF142B26)          // Selected chip & tonal container fill
val EmeraldJadeOnSoft = Color(0xFFA7F3E0)        // Ink inside tonal container

// Light Surface Ladder (Warm Alabaster — only when light preset is selected)
val AlabasterCanvasBase = Color(0xFFF6F7F9)
val AlabasterSurfaceBase = Color(0xFFFFFFFF)
val AlabasterSurfaceGrouped = Color(0xFFFFFFFF)
val AlabasterSurfaceElevated = Color(0xFFFDFDFE)
val AlabasterSurfaceInput = Color(0xFFEEF1F5)

val AlabasterBorderHairline = Color(0xFFE1E6EE)
val AlabasterBorderSubtle = Color(0xFFEAEFF5)
val AlabasterShadowAmbient = Color(0x140F172A)

val AlabasterInkPrimary = Color(0xFF11151C)
val AlabasterInkSecondary = Color(0xFF525D6D)
val AlabasterInkMuted = Color(0xFF7B8696)
val AlabasterInkDisabled = Color(0xFFA7B0BD)

val AlabasterAccentSolid = Color(0xFF0E7C62)
val AlabasterAccentInk = Color(0xFF0C6E57)

// Message Bubble Tokens
val SentBubbleContent = Color(0xFFF7FFFC)
val SentBubbleSubtext = Color(0xFFCCEBE2)

// Semantic State Colors (Consistent across every screen)
val SemanticSuccess = Color(0xFF2EA043)
val SemanticWarning = Color(0xFFD98A2B)
val SemanticError = Color(0xFFE5484D)
val SemanticInfo = Color(0xFF38BDF8)
val ReadCheckTint = Color(0xFF7CE8CE)
val StatusSeenMuted = Color(0xFF758090)
val ReactionChipBgDark = Color(0xFF1D232D)
val MediaScrimDark = Color(0xD6080A0D)

// Harmonized muted avatar hues (restrained editorial tones when user has no photo)
val AvatarPalette = listOf(
    Color(0xFF147D64),
    Color(0xFF1D6FA3),
    Color(0xFF2B6CB0),
    Color(0xFF0E7490),
    Color(0xFF2F855A),
    Color(0xFF475569),
    Color(0xFF9C6615),
    Color(0xFF9B3B5A),
    Color(0xFF5A529B),
    Color(0xFF0F766E),
    Color(0xFF334155),
    Color(0xFF6B4F3B),
)
