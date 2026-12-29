package com.shahid.nocturne

import com.shahid.nocturne.data.model.AudioPreset
import com.shahid.nocturne.data.model.SponsorSegment
import com.shahid.nocturne.data.remote.SponsorBlockLogic
import com.shahid.nocturne.engine.AudioOffloadPolicy
import com.shahid.nocturne.engine.SleepTimerMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioAndSponsorBlockTest {

    @Test
    fun `sponsor block skips active intro and ignores already skipped segments`() {
        val segments = listOf(
            SponsorSegment(uuid = "s1", startMs = 0L, endMs = 15_000L, category = "intro"),
            SponsorSegment(uuid = "s2", startMs = 180_000L, endMs = 210_000L, category = "music_offtopic"),
        )

        val intro = SponsorBlockLogic.findSkipTarget(segments, 4_000L, 220_000L)
        assertNotNull(intro)
        assertEquals("s1", intro!!.uuid)

        val skippedAlready = SponsorBlockLogic.findSkipTarget(segments, 4_000L, 220_000L, setOf("s1"))
        assertNull(skippedAlready)

        val musicBody = SponsorBlockLogic.findSkipTarget(segments, 90_000L, 220_000L)
        assertNull(musicBody)

        val offtopic = SponsorBlockLogic.findSkipTarget(segments, 185_000L, 220_000L)
        assertNotNull(offtopic)
        assertEquals("non-music section", SponsorBlockLogic.readableCategory(offtopic!!.category))
    }

    @Test
    fun `audio offload stays enabled only for pure flat without crossfade`() {
        assertTrue(AudioOffloadPolicy.shouldEnableOffload(true, AudioPreset.PURE, 0))
        assertFalse(AudioOffloadPolicy.shouldEnableOffload(false, AudioPreset.PURE, 0))
        assertFalse(AudioOffloadPolicy.shouldEnableOffload(true, AudioPreset.LATE_NIGHT_VOCAL, 0))
        assertFalse(AudioOffloadPolicy.shouldEnableOffload(true, AudioPreset.DEEP_BASS, 0))
        assertFalse(AudioOffloadPolicy.shouldEnableOffload(true, AudioPreset.WIDE_STAGE_8D, 0))
        assertFalse(AudioOffloadPolicy.shouldEnableOffload(true, AudioPreset.PURE, 3))
    }

    @Test
    fun `sleep timer applies smooth 30 second fade out curve`() {
        assertEquals(1f, SleepTimerMath.fadeOutVolume(45_000L), 0.001f)
        assertEquals(1f, SleepTimerMath.fadeOutVolume(30_000L), 0.001f)
        val mid = SleepTimerMath.fadeOutVolume(15_000L)
        assertTrue(mid > 0.1f && mid < 0.5f)
        assertEquals(0f, SleepTimerMath.fadeOutVolume(0L), 0.001f)
    }
}
