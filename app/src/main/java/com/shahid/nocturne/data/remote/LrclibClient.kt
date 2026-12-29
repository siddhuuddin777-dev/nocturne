package com.shahid.nocturne.data.remote

import com.shahid.nocturne.data.model.LyricLine
import com.shahid.nocturne.data.model.LyricWord
import com.shahid.nocturne.data.model.LyricsData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Pure Kotlin LRC parser supporting standard line-synced `[mm:ss.xx]` and enhanced
 * word-synced `<mm:ss.xx> word` tags.
 */
object LrcParser {
    private val lineTimestampRegex = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val wordTimestampRegex = Regex("<(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?>\\s*([^<]+)")

    fun parse(rawLrc: String?, plainLyrics: String = "", source: String = "LRCLIB"): LyricsData {
        if (rawLrc.isNullOrBlank()) {
            return LyricsData(plainLyrics = plainLyrics.trim(), source = source)
        }

        val lines = mutableListOf<LyricLine>()
        var hasWords = false

        rawLrc.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach
            // Skip metadata headers like [ar:...], [ti:...], [al:...], [length:...]
            if (trimmed.matches(Regex("^\\[[a-zA-Z]+:.*]$"))) return@forEach

            val matches = lineTimestampRegex.findAll(trimmed).toList()
            if (matches.isEmpty()) return@forEach

            val content = trimmed.replace(lineTimestampRegex, "").trim()
            val wordMatches = wordTimestampRegex.findAll(content).toList()
            val parsedWords = if (wordMatches.isNotEmpty()) {
                hasWords = true
                wordMatches.map { wm ->
                    val wordTime = toMillis(wm.groupValues[1], wm.groupValues[2], wm.groupValues[3])
                    LyricWord(timeMs = wordTime, text = wm.groupValues[4].trim())
                }.filter { it.text.isNotEmpty() }
            } else {
                emptyList()
            }

            val cleanText = if (parsedWords.isNotEmpty()) {
                parsedWords.joinToString(" ") { it.text }
            } else {
                content
            }

            for (m in matches) {
                val ms = toMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                if (cleanText.isNotEmpty()) {
                    lines.add(LyricLine(timeMs = ms, text = cleanText, words = parsedWords))
                }
            }
        }

        val sorted = lines.sortedBy { it.timeMs }
        return LyricsData(
            syncedLines = sorted,
            plainLyrics = plainLyrics.ifBlank { sorted.joinToString("\n") { it.text } }.trim(),
            source = source,
            isWordSynced = hasWords,
        )
    }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var low = 0
        var high = lines.lastIndex
        var ans = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs + 120L) {
                ans = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return ans
    }

    fun findActiveWordIndex(line: LyricLine, positionMs: Long): Int {
        if (line.words.isEmpty()) return -1
        var active = 0
        for (i in line.words.indices) {
            if (line.words[i].timeMs <= positionMs + 60L) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    private fun toMillis(minStr: String, secStr: String, fracStr: String): Long {
        val min = minStr.toLongOrNull() ?: 0L
        val sec = secStr.toLongOrNull() ?: 0L
        val fracMs = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return (min * 60L + sec) * 1000L + fracMs
    }
}

@Serializable
private data class LrclibResponse(
    val trackName: String? = null,
    val artistName: String? = null,
    val duration: Double? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
)

@Singleton
class LrclibClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    private val userAgent = "Nocturne/1.0.0 (Android; open-source)"

    suspend fun fetchLyrics(title: String, artist: String, durationMs: Long): LyricsData? =
        withContext(Dispatchers.IO) {
            val cleanTitle = cleanTrackQuery(title)
            val cleanArtist = artist.split(",", "&", "feat.", "ft.", ignoreCase = true).firstOrNull()?.trim().orEmpty()
            val durationSec = (durationMs / 1000L).takeIf { it > 0L }

            // 1. Exact get endpoint
            if (cleanTitle.isNotBlank() && cleanArtist.isNotBlank()) {
                val url = buildString {
                    append("https://lrclib.net/api/get?track_name=")
                    append(encode(cleanTitle))
                    append("&artist_name=")
                    append(encode(cleanArtist))
                    if (durationSec != null) {
                        append("&duration=").append(durationSec)
                    }
                }
                requestObject(url)?.let { dto ->
                    val parsed = LrcParser.parse(dto.syncedLyrics, dto.plainLyrics.orEmpty(), "LRCLIB")
                    if (parsed.hasAny) return@withContext parsed
                }
            }

            // 2. Fuzzy search fallback
            val q = "$cleanTitle $cleanArtist".trim()
            if (q.isNotBlank()) {
                val list = requestList("https://lrclib.net/api/search?q=${encode(q)}")
                val best = list
                    .sortedWith(
                        compareByDescending<LrclibResponse> { !it.syncedLyrics.isNullOrBlank() }
                            .thenBy { dto ->
                                if (durationSec != null && dto.duration != null) {
                                    abs(dto.duration - durationSec)
                                } else {
                                    999.0
                                }
                            },
                    )
                    .firstOrNull()
                if (best != null) {
                    val parsed = LrcParser.parse(best.syncedLyrics, best.plainLyrics.orEmpty(), "LRCLIB")
                    if (parsed.hasAny) return@withContext parsed
                }
            }
            null
        }

    private fun requestObject(url: String): LrclibResponse? = runCatching {
        val req = Request.Builder().url(url).header("User-Agent", userAgent).get().build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return@use null
            json.decodeFromString<LrclibResponse>(body)
        }
    }.getOrNull()

    private fun requestList(url: String): List<LrclibResponse> = runCatching {
        val req = Request.Builder().url(url).header("User-Agent", userAgent).get().build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return@use emptyList()
            json.decodeFromString<List<LrclibResponse>>(body)
        }
    }.getOrDefault(emptyList())

    private fun cleanTrackQuery(raw: String): String = raw
        .replace(Regex("\\((official|music video|lyric|lyrics|audio|4k|hd|slowed|reverb|feat\\.?[^)]*)\\)", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\[[^]]*]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
