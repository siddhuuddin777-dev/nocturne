package com.shahid.nocturne.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color

@Immutable
data class NocturneVisualState(
    val ambientColor: Color = NocturneColors.DefaultAmbient,
    val accentColor: Color = NocturneColors.DefaultAccent,
    val powerSaveMode: Boolean = false,
)

val LocalNocturneVisuals = compositionLocalOf { NocturneVisualState() }

@Composable
fun NocturneTheme(
    ambientColor: Color = NocturneColors.DefaultAmbient,
    accentColor: Color = NocturneColors.DefaultAccent,
    powerSaveMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val targetAmbient = if (powerSaveMode) NocturneColors.AmoledBlack else clampAmbientColor(ambientColor)
    val targetAccent = if (powerSaveMode) NocturneColors.DefaultAccent else clampAccentColor(accentColor)

    val animatedAmbient by animateColorAsState(
        targetValue = targetAmbient,
        animationSpec = tween(durationMillis = MotionTokens.AmbientGlowTweenMs, easing = MotionTokens.FluidEase),
        label = "ambientColor",
    )
    val animatedAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = MotionTokens.AmbientGlowTweenMs, easing = MotionTokens.FluidEase),
        label = "accentColor",
    )

    val colorScheme = darkColorScheme(
        primary = animatedAccent,
        onPrimary = NocturneColors.AmoledBlack,
        secondary = NocturneColors.TextSecondary,
        background = NocturneColors.AmoledBlack,
        onBackground = NocturneColors.TextPrimary,
        surface = NocturneColors.AmoledBlack,
        onSurface = NocturneColors.TextPrimary,
        surfaceVariant = NocturneColors.GlassSurfaceMid,
        onSurfaceVariant = NocturneColors.TextSecondary,
        error = NocturneColors.DangerCoral,
        outline = NocturneColors.SpecularMid,
    )

    CompositionLocalProvider(
        LocalNocturneVisuals provides NocturneVisualState(
            ambientColor = animatedAmbient,
            accentColor = animatedAccent,
            powerSaveMode = powerSaveMode,
        ),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NocturneTypography,
            content = content,
        )
    }
}
