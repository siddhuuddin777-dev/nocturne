package com.shahid.nocturne.engine

import com.shahid.nocturne.data.model.AudioPreset
import kotlin.math.pow

/**
 * Pure Kotlin audio offload policy and sleep timer fade-out math.
 */
object AudioOffloadPolicy {
    /**
     * Enables Snapdragon hardware Audio Offload by default when no DSP effects
     * (EQ, bass boost, wide-stage virtualizer) or volume crossfade ramps are active.
     */
    fun shouldEnableOffload(
        userOffloadPreference: Boolean,
        preset: AudioPreset,
        crossfadeSeconds: Int,
    ): Boolean {
        return userOffloadPreference && !preset.requiresDspEffects && crossfadeSeconds == 0
    }
}

object SleepTimerMath {
    const val FADE_WINDOW_MS = 30_000L

    /**
     * Returns smooth perceptual volume multiplier [0f..1f] during the final 30 seconds
     * of the sleep timer. Uses a quadratic curve for a natural fade-out to silence.
     */
    fun fadeOutVolume(remainingMs: Long, fadeWindowMs: Long = FADE_WINDOW_MS): Float {
        if (remainingMs <= 0L) return 0f
        if (remainingMs >= fadeWindowMs) return 1f
        val linear = (remainingMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0f, 1f)
        return linear.toDouble().pow(1.8).toFloat().coerceIn(0f, 1f)
    }
}
