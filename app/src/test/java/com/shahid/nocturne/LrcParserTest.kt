package com.shahid.nocturne

import com.shahid.nocturne.data.remote.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun `parses standard line-synced LRC and finds active line`() {
        val raw = """
            [ar:Test Artist]
            [ti:Nocturne]
            [00:05.00] Soft neon lights
            [00:10.50] Drifting through the night
            [00:18.250] Nothing but the rain
        """.trimIndent()

        val data = LrcParser.parse(raw)
        assertTrue(data.hasSynced)
        assertFalse(data.isWordSynced)
        assertEquals(3, data.syncedLines.size)
        assertEquals(5_000L, data.syncedLines[0].timeMs)
        assertEquals(10_500L, data.syncedLines[1].timeMs)
        assertEquals(18_250L, data.syncedLines[2].timeMs)

        assertEquals(-1, LrcParser.findActiveLineIndex(data.syncedLines, 2_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(data.syncedLines, 6_000L))
        assertEquals(1, LrcParser.findActiveLineIndex(data.syncedLines, 11_000L))
        assertEquals(2, LrcParser.findActiveLineIndex(data.syncedLines, 25_000L))
    }

    @Test
    fun `parses enhanced word-synced LRC tags`() {
        val raw = "[00:12.00] <00:12.00> Hold <00:12.50> on <00:13.20> tight"
        val data = LrcParser.parse(raw)
        assertTrue(data.hasSynced)
        assertTrue(data.isWordSynced)
        val line = data.syncedLines.first()
        assertEquals("Hold on tight", line.text)
        assertEquals(3, line.words.size)
        assertEquals(0, LrcParser.findActiveWordIndex(line, 12_100L))
        assertEquals(1, LrcParser.findActiveWordIndex(line, 12_600L))
        assertEquals(2, LrcParser.findActiveWordIndex(line, 13_400L))
    }

    @Test
    fun `falls back gracefully to plain lyrics`() {
        val data = LrcParser.parse(null, plainLyrics = "Line one\nLine two", source = "YouTube Music")
        assertFalse(data.hasSynced)
        assertTrue(data.hasAny)
        assertEquals("YouTube Music", data.source)
    }
}
