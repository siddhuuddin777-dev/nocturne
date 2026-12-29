package com.shahid.nocturne.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object NocturneShapes {
    val Card = RoundedCornerShape(24.dp)
    val SmallCard = RoundedCornerShape(18.dp)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Pill = RoundedCornerShape(999.dp)
    val Artwork = RoundedCornerShape(24.dp)
}

/**
 * ColorOS 17 Aquamorphic Glass surface: translucent white tint + 1dp specular hairline border.
 * Automatically simplifies to crisp flat AMOLED in Power Save Mode.
 */
fun Modifier.aquamorphicGlass(
    shape: Shape = NocturneShapes.Card,
    surfaceAlpha: Float = 0.075f,
    borderWidth: Dp = 1.dp,
    tint: Color? = null,
    powerSaveMode: Boolean = false,
): Modifier = composed {
    if (powerSaveMode) {
        this
            .clip(shape)
            .background(Color(0xFF0A0A0C), shape)
            .border(
                width = 0.75.dp,
                color = Color(0x1FFFFFFF),
                shape = shape,
            )
    } else {
        val baseFill = if (tint != null) {
            Brush.verticalGradient(
                listOf(
                    tint.copy(alpha = 0.16f),
                    Color.White.copy(alpha = surfaceAlpha),
                    Color.White.copy(alpha = (surfaceAlpha * 0.65f)),
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = surfaceAlpha + 0.02f),
                    Color.White.copy(alpha = surfaceAlpha),
                    Color.White.copy(alpha = (surfaceAlpha * 0.60f)),
                ),
            )
        }
        val borderBrush = Brush.verticalGradient(
            listOf(
                NocturneColors.SpecularTop,
                NocturneColors.SpecularMid,
                NocturneColors.SpecularBottom,
            ),
        )
        this
            .clip(shape)
            .background(baseFill, shape)
            .border(width = borderWidth, brush = borderBrush, shape = shape)
    }
}

/**
 * Subtle radial ambient glow painted behind the root #000000 AMOLED canvas.
 * Pauses completely when Power Save Mode is enabled.
 */
@Composable
fun Modifier.ambientGlowBackdrop(
    color: Color,
    powerSaveMode: Boolean,
    intensity: Float = 0.55f,
    centerYFraction: Float = 0.16f,
): Modifier = drawBehind {
    drawRect(color = NocturneColors.AmoledBlack)
    if (!powerSaveMode) {
        val radius = maxOf(size.width, size.height) * 0.78f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to color.copy(alpha = intensity),
                    0.45f to color.copy(alpha = intensity * 0.38f),
                    1.0f to Color.Transparent,
                ),
                center = Offset(size.width * 0.5f, size.height * centerYFraction),
                radius = radius,
            ),
            radius = radius,
            center = Offset(size.width * 0.5f, size.height * centerYFraction),
        )
    }
}
