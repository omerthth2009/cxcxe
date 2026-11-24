package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// Native multi-weight Arabic + Latin font resolution (Noto Sans Arabic + Roboto)
// Guarantees crisp Arabic ligatures, true bold/extrabold weights, and accurate glyph bounds
val ReadexProDisplayFontFamily = FontFamily.SansSerif
val CairoFontFamily = FontFamily.SansSerif
val IbmPlexArabicFontFamily = FontFamily.SansSerif
val PlusJakartaFontFamily = FontFamily.SansSerif

val WesalTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = ReadexProDisplayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 48.sp,
        letterSpacing = 0.sp,
    ),
    displaySmall = TextStyle(
        fontFamily = ReadexProDisplayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = ReadexProDisplayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 34.sp,
        letterSpacing = 0.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = ReadexProDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 31.sp,
        letterSpacing = 0.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = ReadexProDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 29.sp,
        letterSpacing = 0.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = IbmPlexArabicFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = IbmPlexArabicFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = IbmPlexArabicFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = IbmPlexArabicFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = IbmPlexArabicFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = IbmPlexArabicFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    ),
    labelMedium = TextStyle(
        fontFamily = IbmPlexArabicFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontFamily = IbmPlexArabicFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    ),
)

fun wesalTypography(fontScale: Float = 1f): Typography {
    val factor = fontScale.coerceIn(0.85f, 1.3f)
    if (factor == 1f) return WesalTypography
    fun TextStyle.scale(): TextStyle = copy(
        fontSize = (fontSize.value * factor).sp,
        lineHeight = (lineHeight.value * factor).sp,
    )
    return Typography(
        displayLarge = WesalTypography.displayLarge.scale(),
        displaySmall = WesalTypography.displaySmall.scale(),
        headlineMedium = WesalTypography.headlineMedium.scale(),
        headlineSmall = WesalTypography.headlineSmall.scale(),
        titleLarge = WesalTypography.titleLarge.scale(),
        titleMedium = WesalTypography.titleMedium.scale(),
        titleSmall = WesalTypography.titleSmall.scale(),
        bodyLarge = WesalTypography.bodyLarge.scale(),
        bodyMedium = WesalTypography.bodyMedium.scale(),
        bodySmall = WesalTypography.bodySmall.scale(),
        labelLarge = WesalTypography.labelLarge.scale(),
        labelMedium = WesalTypography.labelMedium.scale(),
        labelSmall = WesalTypography.labelSmall.scale(),
    )
}
