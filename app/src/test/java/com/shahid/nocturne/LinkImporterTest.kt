package com.shahid.nocturne

import com.shahid.nocturne.data.model.ImportedLink
import com.shahid.nocturne.data.remote.LinkParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkImporterTest {

    @Test
    fun `parses youtube music watch and short links`() {
        val ytMusic = LinkParser.parse("https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RDAMVM")
        assertEquals(ImportedLink.YouTubeTrack("dQw4w9WgXcQ"), ytMusic)

        val shortUrl = LinkParser.parse("https://youtu.be/dQw4w9WgXcQ?si=123")
        assertEquals(ImportedLink.YouTubeTrack("dQw4w9WgXcQ"), shortUrl)
    }

    @Test
    fun `parses youtube playlist links`() {
        val pl = LinkParser.parse("https://music.youtube.com/playlist?list=PLabcdef123456")
        assertEquals(ImportedLink.YouTubePlaylist("PLabcdef123456"), pl)
    }

    @Test
    fun `parses spotify track album and playlist links`() {
        val track = LinkParser.parse("https://open.spotify.com/track/4uLU6hMCjMI75M1A2tKUQC?si=abc")
        assertTrue(track is ImportedLink.SpotifyUrl)
        assertEquals("track", (track as ImportedLink.SpotifyUrl).kind)
        assertEquals("4uLU6hMCjMI75M1A2tKUQC", track.id)

        val intlPlaylist = LinkParser.parse("https://open.spotify.com/intl-en/playlist/37i9dQZF1DXcBWIGoYBM5M")
        assertTrue(intlPlaylist is ImportedLink.SpotifyUrl)
        assertEquals("playlist", (intlPlaylist as ImportedLink.SpotifyUrl).kind)
    }

    @Test
    fun `rejects invalid strings`() {
        assertTrue(LinkParser.parse("not a link") is ImportedLink.Invalid)
        assertTrue(LinkParser.parse("") is ImportedLink.Invalid)
    }
}
