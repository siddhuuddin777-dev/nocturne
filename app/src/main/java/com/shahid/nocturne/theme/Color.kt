package com.shahid.nocturne.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

object NocturneColors {
    val AmoledBlack = Color(0xFF000000)

    // ColorOS 17 Aquamorphic Glass layers
    val GlassSurfaceLow = Color(0x0FFFFFFF)     // ~6% white
    val GlassSurfaceMid = Color(0x14FFFFFF)     // ~8% white
    val GlassSurfaceHigh = Color(0x1AFFFFFF)    // ~10% white
    val GlassSurfacePressed = Color(0x26FFFFFF) // ~15% white
    val GlassSheetBackdrop = Color(0xEB0A0A0D)  // translucent dark sheet over AMOLED

    // Specular 1dp hairline borders
    val SpecularTop = Color(0x2BFFFFFF)
    val SpecularMid = Color(0x12FFFFFF)
    val SpecularBottom = Color(0x06FFFFFF)

    // Text hierarchy
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF9C9CA8)
    val TextTertiary = Color(0xFF63636E)

    // Default luminous nocturnal accent (subtle lavender-iris)
    val DefaultAccent = Color(0xFFB39DFF)
    val DefaultAmbient = Color(0xFF1D1533)
    val SuccessMint = Color(0xFF67E8A5)
    val DangerCoral = Color(0xFFFF6B7A)
}

/**
 * Clamps any extracted album art dominant color to low luminance so pure #000000 AMOLED
 * power efficiency and crisp text contrast are preserved.
 */
fun clampAmbientColor(rawColor: Color, maxLuminance: Float = 0.16f): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(rawColor.toArgb(), hsl)
    hsl[1] = hsl[1].coerceIn(0.20f, 0.72f)
    hsl[2] = hsl[2].coerceIn(0.08f, maxLuminance)
    return Color(ColorUtils.HSLToColor(hsl))
}

/**
 * Derives a readable luminous accent from the album art dominant color for active indicators,
 * play pill glow, and progress hairlines.
 */
fun clampAccentColor(rawColor: Color): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(rawColor.toArgb(), hsl)
    hsl[1] = hsl[1].coerceIn(0.38f, 0.85f)
    hsl[2] = hsl[2].coerceIn(0.64f, 0.82f)
    return Color(ColorUtils.HSLToColor(hsl))
}
