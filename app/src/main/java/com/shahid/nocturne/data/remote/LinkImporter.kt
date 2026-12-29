package com.shahid.nocturne.data.remote

import com.shahid.nocturne.data.model.ImportedLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure Kotlin URL classifier for YouTube Music / YouTube / Spotify links.
 */
object LinkParser {
    private val ytVideoRegex = Regex(
        "(?:music\\.youtube\\.com|www\\.youtube\\.com|m\\.youtube\\.com|youtube\\.com)/watch\\?[^#]*v=([A-Za-z0-9_\\-]{11})",
        RegexOption.IGNORE_CASE,
    )
    private val ytShortRegex = Regex(
        "(?:youtu\\.be/|youtube\\.com/shorts/)([A-Za-z0-9_\\-]{11})",
        RegexOption.IGNORE_CASE,
    )
    private val ytPlaylistRegex = Regex(
        "(?:music\\.youtube\\.com|www\\.youtube\\.com|youtube\\.com)/playlist\\?[^#]*list=([A-Za-z0-9_\\-]+)",
        RegexOption.IGNORE_CASE,
    )
    private val spotifyRegex = Regex(
        "open\\.spotify\\.com/(?:intl-[a-z]{2}/)?(track|album|playlist)/([A-Za-z0-9]+)",
        RegexOption.IGNORE_CASE,
    )

    fun parse(rawInput: String): ImportedLink {
        val text = rawInput.trim()
        if (text.isBlank()) return ImportedLink.Invalid(rawInput)

        ytPlaylistRegex.find(text)?.let { m ->
            return ImportedLink.YouTubePlaylist(m.groupValues[1])
        }
        ytVideoRegex.find(text)?.let { m ->
            return ImportedLink.YouTubeTrack(m.groupValues[1])
        }
        ytShortRegex.find(text)?.let { m ->
            return ImportedLink.YouTubeTrack(m.groupValues[1])
        }
        spotifyRegex.find(text)?.let { m ->
            return ImportedLink.SpotifyUrl(
                url = text.substringBefore('?'),
                kind = m.groupValues[1].lowercase(),
                id = m.groupValues[2],
            )
        }
        // Raw 11-char videoId fallback
        if (text.matches(Regex("^[A-Za-z0-9_\\-]{11}$"))) {
            return ImportedLink.YouTubeTrack(text)
        }
        return ImportedLink.Invalid(rawInput)
    }
}

@Serializable
private data class SpotifyOEmbed(
    val title: String? = null,
    val thumbnail_url: String? = null,
)

@Singleton
class LinkImporter @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    /**
     * Resolves a public Spotify track/album/playlist URL to a searchable query via Spotify's
     * free public oEmbed endpoint + HTML meta fallback — zero paid API keys.
     */
    suspend fun resolveSpotifyQuery(spotifyUrl: String): String? = withContext(Dispatchers.IO) {
        // 1. Try public Spotify oEmbed endpoint
        val encoded = URLEncoder.encode(spotifyUrl, "UTF-8")
        runCatching {
            val req = Request.Builder()
                .url("https://open.spotify.com/oembed?url=$encoded")
                .header("User-Agent", "Mozilla/5.0 (Android 17) AppleWebKit/537.36 Chrome/142.0.0.0 Mobile Safari/537.36")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val embed = json.decodeFromString<SpotifyOEmbed>(body)
                    if (!embed.title.isNullOrBlank()) {
                        // Also try fetching page description to capture artist name cleanly
                        val artistHint = fetchSpotifyArtistHint(spotifyUrl)
                        return@withContext listOfNotNull(embed.title, artistHint)
                            .joinToString(" ")
                            .trim()
                    }
                }
            }
        }
        // 2. Fallback to page <title> / og:title
        fetchSpotifyArtistHint(spotifyUrl, includeTitle = true)
    }

    private fun fetchSpotifyArtistHint(url: String, includeTitle: Boolean = false): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android 17) AppleWebKit/537.36 Chrome/142.0.0.0 Mobile Safari/537.36")
            .get()
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val html = resp.body?.string().orEmpty().take(24_000)
            val ogTitle = Regex("property=\"og:title\"\\s+content=\"([^\"]+)\"").find(html)?.groupValues?.get(1)
            val ogDesc = Regex("property=\"og:description\"\\s+content=\"([^\"]+)\"").find(html)?.groupValues?.get(1)
            val artist = ogDesc
                ?.split("·")
                ?.firstOrNull()
                ?.replace("Listen to", "", ignoreCase = true)
                ?.trim()
                ?.takeIf { it.isNotBlank() && it.length < 60 }
            if (includeTitle) {
                listOfNotNull(ogTitle, artist).joinToString(" ").trim().takeIf { it.isNotBlank() }
            } else {
                artist
            }
        }
    }.getOrNull()
}
