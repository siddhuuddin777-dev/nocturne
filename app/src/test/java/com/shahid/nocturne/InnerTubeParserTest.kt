package com.shahid.nocturne

import com.shahid.nocturne.data.model.StreamQuality
import com.shahid.nocturne.data.remote.InnerTubeParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class InnerTubeParserTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `parses songs artists albums and playlists from search json`() {
        val sample = """
        {
          "contents": {
            "tabbedSearchResultsRenderer": {
              "tabs": [
                {
                  "tabRenderer": {
                    "content": {
                      "sectionListRenderer": {
                        "contents": [
                          {
                            "musicShelfRenderer": {
                              "title": { "runs": [ { "text": "Songs" } ] },
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "playlistItemData": { "videoId": "abcDEF12345" },
                                    "thumbnail": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": {
                                          "thumbnails": [
                                            { "url": "https://lh3.googleusercontent.com/art=w120-h120" }
                                          ]
                                        }
                                      }
                                    },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Midnight Rain" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": {
                                            "runs": [
                                              { "text": "Song" },
                                              { "text": " • " },
                                              { "text": "Test Artist" },
                                              { "text": " • " },
                                              { "text": "Night Album" },
                                              { "text": " • " },
                                              { "text": "3:42" }
                                            ]
                                          }
                                        }
                                      }
                                    ]
                                  }
                                }
                              ]
                            }
                          },
                          {
                            "musicShelfRenderer": {
                              "title": { "runs": [ { "text": "Artists" } ] },
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "navigationEndpoint": {
                                      "browseEndpoint": { "browseId": "UC123456" }
                                    },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Atif Aslam" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Artist • 15M monthly audience" } ] }
                                        }
                                      }
                                    ]
                                  }
                                }
                              ]
                            }
                          }
                        ]
                      }
                    }
                  }
                }
              ]
            }
          }
        }
        """.trimIndent()

        val root = json.parseToJsonElement(sample).jsonObject
        val results = InnerTubeParser.parseSearchResults(root)

        assertEquals(1, results.songs.size)
        val song = results.songs.first()
        assertEquals("abcDEF12345", song.id)
        assertEquals("Midnight Rain", song.title)
        assertEquals("Test Artist", song.artist)
        assertEquals("Night Album", song.album)
        assertEquals(222_000L, song.durationMs)
        assertEquals("https://lh3.googleusercontent.com/art=w544-h544", song.artworkUrl)

        assertEquals(1, results.artists.size)
        assertEquals("UC123456", results.artists.first().browseId)
        assertEquals("Atif Aslam", results.artists.first().name)
    }

    @Test
    fun `selects highest opus audio stream within quality cap`() {
        val sample = """
        {
          "streamingData": {
            "adaptiveFormats": [
              { "itag": 137, "mimeType": "video/mp4; codecs=\"avc1\"", "bitrate": 4500000, "url": "https://example.com/v" },
              { "itag": 140, "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"", "averageBitrate": 129000, "url": "https://example.com/140" },
              { "itag": 251, "mimeType": "audio/webm; codecs=\"opus\"", "averageBitrate": 158000, "url": "https://example.com/251" },
              { "itag": 249, "mimeType": "audio/webm; codecs=\"opus\"", "averageBitrate": 56000, "url": "https://example.com/249" }
            ]
          }
        }
        """.trimIndent()

        val root = json.parseToJsonElement(sample).jsonObject
        val auto = InnerTubeParser.selectBestAudioStream(root, StreamQuality.AUTO, "NocturneTest")
        assertNotNull(auto)
        assertEquals(251, auto!!.itag)
        assertEquals("https://example.com/251", auto.url)

        val saver = InnerTubeParser.selectBestAudioStream(root, StreamQuality.DATA_SAVER)
        assertNotNull(saver)
        assertEquals(249, saver!!.itag)
    }

    @Test
    fun `returns null when only ciphered streams exist`() {
        val sample = """
        {
          "streamingData": {
            "adaptiveFormats": [
              { "itag": 251, "mimeType": "audio/webm", "bitrate": 160000, "signatureCipher": "s=abc" }
            ]
          }
        }
        """.trimIndent()
        val root = json.parseToJsonElement(sample).jsonObject
        assertNull(InnerTubeParser.selectBestAudioStream(root))
    }

    @Test
    fun `parses durations in mm ss and h mm ss`() {
        assertEquals(225_000L, InnerTubeParser.parseDurationMs("3:45"))
        assertEquals(3_661_000L, InnerTubeParser.parseDurationMs("1:01:01"))
        assertEquals(0L, InnerTubeParser.parseDurationMs(""))
    }
}
