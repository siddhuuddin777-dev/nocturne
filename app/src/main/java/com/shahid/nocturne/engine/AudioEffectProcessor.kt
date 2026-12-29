package com.shahid.nocturne.engine

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.shahid.nocturne.data.model.AudioPreset
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages hardware/DSP audio effects tuned for GOBOULT Z60 earbuds.
 * Automatically stays disabled on `AudioPreset.PURE` so ExoPlayer Audio Offload remains active.
 */
@Singleton
class AudioEffectProcessor @Inject constructor() {
    private var audioSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var currentPreset: AudioPreset = AudioPreset.PURE

    fun attach(sessionId: Int, preset: AudioPreset) {
        if (sessionId <= 0) return
        if (audioSessionId != sessionId) {
            release()
            audioSessionId = sessionId
        }
        applyPreset(preset)
    }

    fun applyPreset(preset: AudioPreset) {
        currentPreset = preset
        if (!preset.requiresDspEffects) {
            // Release/disable DSP so hardware offload runs unhindered
            runCatching { equalizer?.enabled = false }
            runCatching { bassBoost?.enabled = false }
            runCatching { virtualizer?.enabled = false }
            return
        }

        if (audioSessionId <= 0) return
        ensureEffectsCreated(audioSessionId)

        equalizer?.let { eq ->
            runCatching {
                val bandCount = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minLevel = range[0].toInt()
                val maxLevel = range[1].toInt()
                val targets = preset.eqLevelsMb

                for (i in 0 until bandCount) {
                    val mappedIdx = if (bandCount <= 1) 0 else {
                        ((i.toFloat() / (bandCount - 1).toFloat()) * (targets.lastIndex)).toInt()
                            .coerceIn(0, targets.lastIndex)
                    }
                    val level = targets[mappedIdx].coerceIn(minLevel, maxLevel).toShort()
                    eq.setBandLevel(i.toShort(), level)
                }
                eq.enabled = true
            }
        }

        bassBoost?.let { bb ->
            runCatching {
                if (bb.strengthSupported) {
                    bb.setStrength(preset.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
                bb.enabled = preset.bassBoostStrength > 0
            }
        }

        virtualizer?.let { vz ->
            runCatching {
                if (vz.strengthSupported) {
                    vz.setStrength(preset.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
                vz.enabled = preset.virtualizerStrength > 0
            }
        }
    }

    private fun ensureEffectsCreated(sessionId: Int) {
        if (equalizer == null) {
            equalizer = runCatching { Equalizer(0, sessionId) }.getOrNull()
        }
        if (bassBoost == null) {
            bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
        }
        if (virtualizer == null) {
            virtualizer = runCatching { Virtualizer(0, sessionId) }.getOrNull()
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        audioSessionId = 0
    }
}
