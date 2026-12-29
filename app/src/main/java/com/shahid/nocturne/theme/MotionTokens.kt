package com.shahid.nocturne.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset

/**
 * Centralized 120Hz motion specs tuned for Nothing Phone (4a)'s high-refresh AMOLED display.
 * Drive transforms with `Modifier.graphicsLayer` so animations stay on the render thread.
 */
object MotionTokens {
    val FluidEase = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

    // Smooth morphing between detached Glass Mini-Player and full Hero Now Playing
    val PlayerMorphSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 380f,
    )

    // Snappy, zero-jank press feedback on pills, cards, and play controls
    val TactilePressSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.72f,
        stiffness = 700f,
    )

    // Swipe-to-skip snapback on the Mini-Player
    val MiniSwipeSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.78f,
        stiffness = 520f,
    )

    // Album art cross-morph and ambient glow fade
    val AmbientGlowTweenMs = 680

    // Lyrics line scroll and scale spring
    val LyricsScrollSpring: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 280f,
    )

    val LyricsOffsetSpring: AnimationSpec<IntOffset> = spring(
        dampingRatio = 0.88f,
        stiffness = 340f,
    )

    // Scrubber thickness morph on touch/drag
    val ScrubberDpSpring: FiniteAnimationSpec<Dp> = spring(
        dampingRatio = 0.70f,
        stiffness = 620f,
    )

    // Cross-fade for album art / lyrics toggle
    fun <T> artLyricsFadeSpec(durationMs: Int = 320): FiniteAnimationSpec<T> = tween(
        durationMillis = durationMs,
        easing = FluidEase,
    )
}
