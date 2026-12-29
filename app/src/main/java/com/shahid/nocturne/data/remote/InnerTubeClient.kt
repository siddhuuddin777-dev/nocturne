package com.shahid.nocturne.data.remote

import com.shahid.nocturne.data.model.MoodCategory
import com.shahid.nocturne.data.model.SearchFilter
import com.shahid.nocturne.data.model.SearchResults
import com.shahid.nocturne.data.model.StreamInfo
import com.shahid.nocturne.data.model.StreamQuality
import com.shahid.nocturne.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight, standalone YouTube Music InnerTube API client — zero API keys, zero ads.
 * Supports global, Bollywood, Pakistani, indie, and slowed+reverb tracks.
 */
@Singleton
class InnerTubeClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val ytMusicBase = "https://music.youtube.com/youtubei/v1"
    private val youtubeBase = "https://www.youtube.com/youtubei/v1"

    @Volatile
    private var cachedVisitorData: String? = null

    private data class ClientProfile(
        val clientName: String,
        val clientId: String,
        val clientVersion: String,
        val userAgent: String,
        val endpointBase: String,
        val extraFields: Map<String, String> = emptyMap(),
    )

    private val webRemix = ClientProfile(
        clientName = "WEB_REMIX",
        clientId = "67",
        clientVersion = "1.20261201.01.00",
        userAgent = "Mozilla/5.0 (Linux; Android 17; A059) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/142.0.0.0 Mobile Safari/537.36",
        endpointBase = ytMusicBase,
    )

    private val streamProfiles = listOf(
        ClientProfile(
            clientName = "ANDROID_VR",
            clientId = "28",
            clientVersion = "1.65.10",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            endpointBase = youtubeBase,
            extraFields = mapOf("deviceMake" to "Oculus", "deviceModel" to "Quest 3", "osName" to "Android", "osVersion" to "12L"),
        ),
        ClientProfile(
            clientName = "IOS",
            clientId = "5",
            clientVersion = "20.10.4",
            userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_0 like Mac OS X;)",
            endpointBase = youtubeBase,
            extraFields = mapOf("deviceMake" to "Apple", "deviceModel" to "iPhone16,2", "osName" to "iPhone", "osVersion" to "18.3.0.22D63"),
        ),
        ClientProfile(
            clientName = "ANDROID_MUSIC",
            clientId = "21",
            clientVersion = "8.10.52",
            userAgent = "com.google.android.apps.youtube.music/8.10.52 (Linux; U; Android 17) gzip",
            endpointBase = ytMusicBase,
            extraFields = mapOf("osName" to "Android", "osVersion" to "17"),
        ),
    )

    suspend fun search(query: String, filter: SearchFilter = SearchFilter.ALL): SearchResults =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext SearchResults()
            val payload = buildJsonObject {
                putContext(webRemix)
                put("query", query.trim())
                filter.ytMusicParams?.let { put("params", it) }
            }
            val root = postJson("${webRemix.endpointBase}/search?prettyPrint=false", payload, webRemix)
                ?: return@withContext SearchResults()
            InnerTubeParser.parseSearchResults(root)
        }

    suspend fun getQuickPicks(mood: MoodCategory = MoodCategory.LATE_NIGHT): List<Track> =
        withContext(Dispatchers.IO) {
            val seed = mood.queries.firstOrNull() ?: "late night chill music"
            val results = search(seed, SearchFilter.SONGS)
            if (results.songs.isNotEmpty()) {
                results.songs.take(20)
            } else {
                search(seed, SearchFilter.ALL).songs.take(20)
            }
        }

    suspend fun getVibeMatchQueue(videoId: String, title: String, artist: String): List<Track> =
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject {
                putContext(webRemix)
                put("videoId", videoId)
                put("playlistId", "RDAMVM$videoId")
                put("isAudioOnly", true)
                put("enablePersistentPlaylistPanel", true)
            }
            val root = postJson("${webRemix.endpointBase}/next?prettyPrint=false", payload, webRemix)
            val fromRadio = root?.let { InnerTubeParser.parseQueueTracks(it) }.orEmpty()
                .filterNot { it.id == videoId }
            if (fromRadio.size >= 4) {
                return@withContext fromRadio
            }
            val fallbackQuery = "$artist $title vibe mix"
            search(fallbackQuery, SearchFilter.SONGS).songs.filterNot { it.id == videoId }
        }

    suspend fun getCollectionTracks(browseId: String, fallbackArtist: String = "", fallbackAlbum: String = ""): List<Track> =
        withContext(Dispatchers.IO) {
            val normalizedId = if (browseId.startsWith("PL") || browseId.startsWith("OLAK")) "VL$browseId" else browseId
            val payload = buildJsonObject {
                putContext(webRemix)
                put("browseId", normalizedId)
            }
            val root = postJson("${webRemix.endpointBase}/browse?prettyPrint=false", payload, webRemix)
                ?: return@withContext emptyList()
            InnerTubeParser.parseBrowseTracks(root, fallbackArtist, fallbackAlbum)
        }

    suspend fun getFallbackPlainLyrics(videoId: String): String = withContext(Dispatchers.IO) {
        val nextPayload = buildJsonObject {
            putContext(webRemix)
            put("videoId", videoId)
            put("isAudioOnly", true)
        }
        val nextRoot = postJson("${webRemix.endpointBase}/next?prettyPrint=false", nextPayload, webRemix)
            ?: return@withContext ""
        val lyricsBrowseId = InnerTubeParser.parseLyricsBrowseId(nextRoot) ?: return@withContext ""

        val browsePayload = buildJsonObject {
            putContext(webRemix)
            put("browseId", lyricsBrowseId)
        }
        val browseRoot = postJson("${webRemix.endpointBase}/browse?prettyPrint=false", browsePayload, webRemix)
            ?: return@withContext ""
        InnerTubeParser.parseBrowseLyrics(browseRoot)
    }

    /**
     * Resolves a direct, ad-free audio stream URL for a YouTube Music videoId using our
     * client fallback chain.
     */
    suspend fun resolveStream(
        videoId: String,
        quality: StreamQuality = StreamQuality.AUTO,
    ): StreamInfo? = withContext(Dispatchers.IO) {
        ensureVisitorData()
        for (profile in streamProfiles) {
            val payload = buildJsonObject {
                putContext(profile)
                put("videoId", videoId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
                putJsonObject("playbackContext") {
                    putJsonObject("contentPlaybackContext") {
                        put("html5Preference", "HTML5_PREF_WANTS")
                    }
                }
            }
            val root = postJson("${profile.endpointBase}/player?prettyPrint=false", payload, profile)
                ?: continue
            val selected = InnerTubeParser.selectBestAudioStream(
                playerRoot = root,
                quality = quality,
                userAgent = profile.userAgent,
            )
            if (selected != null) return@withContext selected
        }
        null
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.putContext(profile: ClientProfile) {
        putJsonObject("context") {
            putJsonObject("client") {
                put("clientName", profile.clientName)
                put("clientVersion", profile.clientVersion)
                put("hl", "en")
                put("gl", "IN")
                cachedVisitorData?.let { put("visitorData", it) }
                profile.extraFields.forEach { (k, v) -> put(k, v) }
            }
        }
    }

    private fun ensureVisitorData() {
        if (!cachedVisitorData.isNullOrBlank()) return
        runCatching {
            val req = Request.Builder()
                .url("https://music.youtube.com/sw.js_data")
                .header("User-Agent", webRemix.userAgent)
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val match = Regex("\"visitorData\"\\s*:\\s*\"([^\"]+)\"").find(body)
                    ?: Regex("Cgt[0-9A-Za-z_\\-]{20,}").find(body)
                if (match != null) {
                    cachedVisitorData = if (match.groupValues.size > 1) match.groupValues[1] else match.value
                }
            }
        }
    }

    private fun postJson(url: String, payload: JsonObject, profile: ClientProfile): JsonObject? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", profile.userAgent)
                .header("Content-Type", "application/json")
                .header("X-YouTube-Client-Name", profile.clientId)
                .header("X-YouTube-Client-Version", profile.clientVersion)
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .apply {
                    cachedVisitorData?.let { header("X-Goog-Visitor-Id", it) }
                }
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) return@use null
                val parsed = json.parseToJsonElement(raw).jsonObject
                parsed["responseContext"]?.let { rc ->
                    (rc as? JsonObject)?.get("visitorData")?.toString()?.trim('"')?.takeIf { it.isNotBlank() }?.let {
                        cachedVisitorData = it
                    }
                }
                parsed
            }
        }.getOrNull()
    }
}
