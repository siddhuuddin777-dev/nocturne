package com.shahid.nocturne.data.remote

import com.shahid.nocturne.data.model.AlbumItem
import com.shahid.nocturne.data.model.ArtistItem
import com.shahid.nocturne.data.model.PlaylistItem
import com.shahid.nocturne.data.model.SearchResults
import com.shahid.nocturne.data.model.StreamInfo
import com.shahid.nocturne.data.model.StreamQuality
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.data.model.TrackSource
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Pure Kotlin parser for YouTube Music InnerTube JSON payloads.
 * Zero Android dependencies so all edge cases are covered by fast JVM unit tests.
 */
object InnerTubeParser {

    fun parseSearchResults(root: JsonObject): SearchResults {
        val songs = mutableListOf<Track>()
        val artists = mutableListOf<ArtistItem>()
        val albums = mutableListOf<AlbumItem>()
        val playlists = mutableListOf<PlaylistItem>()

        val sectionContents = root
            .obj("contents")
            ?.obj("tabbedSearchResultsRenderer")
            ?.arr("tabs")
            ?.firstOrNull()
            ?.asObj()
            ?.obj("tabRenderer")
            ?.obj("content")
            ?.obj("sectionListRenderer")
            ?.arr("contents")
            .orEmpty()

        for (section in sectionContents) {
            val secObj = section.asObj() ?: continue

            secObj.obj("musicCardShelfRenderer")?.let { card ->
                parseCardShelfTopResult(card, songs, artists, albums, playlists)
            }

            secObj.obj("musicShelfRenderer")?.let { shelf ->
                val shelfTitle = shelf.textFrom("title").lowercase()
                val items = shelf.arr("contents").orEmpty()
                for (entry in items) {
                    val item = entry.asObj()?.obj("musicResponsiveListItemRenderer") ?: continue
                    parseListItem(item, shelfTitle, songs, artists, albums, playlists)
                }
            }
        }

        return SearchResults(
            songs = songs.distinctBy { it.id },
            artists = artists.distinctBy { it.browseId },
            albums = albums.distinctBy { it.browseId },
            playlists = playlists.distinctBy { it.browseId },
        )
    }

    private fun parseCardShelfTopResult(
        card: JsonObject,
        songs: MutableList<Track>,
        artists: MutableList<ArtistItem>,
        albums: MutableList<AlbumItem>,
        playlists: MutableList<PlaylistItem>,
    ) {
        val title = card.textFrom("title")
        if (title.isBlank()) return
        val subtitleRuns = card.obj("subtitle")?.arr("runs")?.mapNotNull {
            it.asObj()?.str("text")
        }.orEmpty()
        val subtitle = subtitleRuns.joinToString("").trim()
        val art = card.obj("thumbnail")?.bestThumbnailUrl()
        val watchId = card.obj("title")?.firstWatchVideoId()
            ?: card.obj("onTap")?.obj("watchEndpoint")?.str("videoId")
        val browseEndpoint = card.obj("title")?.firstBrowseEndpoint()
            ?: card.obj("onTap")?.obj("browseEndpoint")
        val browseId = browseEndpoint?.str("browseId")
        val pageType = browseEndpoint
            ?.obj("browseEndpointContextSupportedConfigs")
            ?.obj("browseEndpointContextMusicConfig")
            ?.str("pageType")

        when {
            !watchId.isNullOrBlank() -> {
                val (artist, album, dur) = splitMetadataTokens(subtitleRuns)
                songs.add(
                    Track(
                        id = watchId,
                        title = title,
                        artist = artist.ifBlank { "Unknown Artist" },
                        album = album,
                        durationMs = dur,
                        artworkUrl = upgradeArtworkResolution(art),
                        source = TrackSource.YOUTUBE_MUSIC,
                        videoId = watchId,
                    ),
                )
            }

            pageType == "MUSIC_PAGE_TYPE_ARTIST" && !browseId.isNullOrBlank() -> {
                artists.add(ArtistItem(browseId = browseId, name = title, subtitle = subtitle, artworkUrl = art))
            }

            pageType == "MUSIC_PAGE_TYPE_ALBUM" && !browseId.isNullOrBlank() -> {
                val (artist, _, _) = splitMetadataTokens(subtitleRuns)
                albums.add(AlbumItem(browseId = browseId, title = title, artist = artist, artworkUrl = upgradeArtworkResolution(art)))
            }

            pageType == "MUSIC_PAGE_TYPE_PLAYLIST" && !browseId.isNullOrBlank() -> {
                playlists.add(PlaylistItem(browseId = browseId, title = title, subtitle = subtitle, artworkUrl = upgradeArtworkResolution(art)))
            }
        }
    }

    private fun parseListItem(
        item: JsonObject,
        shelfTitle: String,
        songs: MutableList<Track>,
        artists: MutableList<ArtistItem>,
        albums: MutableList<AlbumItem>,
        playlists: MutableList<PlaylistItem>,
    ) {
        val flexColumns = item.arr("flexColumns").orEmpty()
        val titleCol = flexColumns.getOrNull(0)?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
        val title = titleCol?.runsText().orEmpty().trim()
        if (title.isBlank()) return

        val metaRuns = flexColumns.getOrNull(1)?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
            ?.arr("runs")
            ?.mapNotNull { it.asObj()?.str("text") }
            .orEmpty()

        val art = upgradeArtworkResolution(item.obj("thumbnail")?.bestThumbnailUrl())
        val videoId = item.obj("playlistItemData")?.str("videoId")
            ?: titleCol?.firstWatchVideoId()
            ?: item.obj("overlay")
                ?.obj("musicItemThumbnailOverlayRenderer")
                ?.obj("content")
                ?.obj("musicPlayButtonRenderer")
                ?.obj("playNavigationEndpoint")
                ?.obj("watchEndpoint")
                ?.str("videoId")

        val navBrowse = item.obj("navigationEndpoint")?.obj("browseEndpoint")
            ?: titleCol?.firstBrowseEndpoint()
        val browseId = navBrowse?.str("browseId")
        val pageType = navBrowse
            ?.obj("browseEndpointContextSupportedConfigs")
            ?.obj("browseEndpointContextMusicConfig")
            ?.str("pageType")

        val typeHint = metaRuns.firstOrNull()?.lowercase().orEmpty()
        val isArtist = shelfTitle.contains("artist") || pageType == "MUSIC_PAGE_TYPE_ARTIST" || typeHint == "artist"
        val isAlbum = shelfTitle.contains("album") || pageType == "MUSIC_PAGE_TYPE_ALBUM" || typeHint == "album" || typeHint == "ep" || typeHint == "single"
        val isPlaylist = shelfTitle.contains("playlist") || pageType == "MUSIC_PAGE_TYPE_PLAYLIST" || typeHint == "playlist"

        when {
            !videoId.isNullOrBlank() && (shelfTitle.contains("song") || shelfTitle.contains("video") || (!isArtist && !isAlbum && !isPlaylist)) -> {
                val (artist, album, durationMs) = splitMetadataTokens(metaRuns)
                val explicit = item.arr("badges")?.any {
                    it.asObj()?.obj("musicInlineBadgeRenderer")?.obj("icon")?.str("iconType") == "MUSIC_EXPLICIT_BADGE"
                } == true
                songs.add(
                    Track(
                        id = videoId,
                        title = title,
                        artist = artist.ifBlank { "YouTube Music" },
                        album = album,
                        durationMs = durationMs,
                        artworkUrl = art,
                        source = TrackSource.YOUTUBE_MUSIC,
                        videoId = videoId,
                        isExplicit = explicit,
                    ),
                )
            }

            isArtist && !browseId.isNullOrBlank() -> {
                artists.add(
                    ArtistItem(
                        browseId = browseId,
                        name = title,
                        subtitle = metaRuns.joinToString("").trim(),
                        artworkUrl = art,
                    ),
                )
            }

            isAlbum && !browseId.isNullOrBlank() -> {
                val (artist, _, _) = splitMetadataTokens(metaRuns)
                val year = metaRuns.firstOrNull { it.trim().matches(Regex("\\d{4}")) }.orEmpty()
                albums.add(
                    AlbumItem(
                        browseId = browseId,
                        title = title,
                        artist = artist,
                        year = year,
                        artworkUrl = art,
                    ),
                )
            }

            isPlaylist && !browseId.isNullOrBlank() -> {
                playlists.add(
                    PlaylistItem(
                        browseId = browseId,
                        title = title,
                        subtitle = metaRuns.joinToString("").trim(),
                        artworkUrl = art,
                    ),
                )
            }
        }
    }

    fun parseQueueTracks(root: JsonObject): List<Track> {
        val result = mutableListOf<Track>()
        val tabs = root
            .obj("contents")
            ?.obj("singleColumnMusicWatchNextResultsRenderer")
            ?.obj("tabbedRenderer")
            ?.obj("watchNextTabbedResultsRenderer")
            ?.arr("tabs")
            .orEmpty()

        val contents = tabs
            .firstOrNull()
            ?.asObj()
            ?.obj("tabRenderer")
            ?.obj("content")
            ?.obj("musicQueueRenderer")
            ?.obj("content")
            ?.obj("playlistPanelRenderer")
            ?.arr("contents")
            .orEmpty()

        for (entry in contents) {
            val video = entry.asObj()?.obj("playlistPanelVideoRenderer") ?: continue
            val videoId = video.str("videoId") ?: continue
            val title = video.textFrom("title")
            if (title.isBlank()) continue
            val bylineRuns = video.obj("shortBylineText")?.arr("runs")
                ?.mapNotNull { it.asObj()?.str("text") }
                ?: video.obj("longBylineText")?.arr("runs")?.mapNotNull { it.asObj()?.str("text") }
                .orEmpty()
            val (artist, album, _) = splitMetadataTokens(bylineRuns)
            val durationMs = parseDurationMs(video.textFrom("lengthText"))
            val art = upgradeArtworkResolution(video.obj("thumbnail")?.bestThumbnailUrl())
            result.add(
                Track(
                    id = videoId,
                    title = title,
                    artist = artist.ifBlank { "YouTube Music" },
                    album = album,
                    durationMs = durationMs,
                    artworkUrl = art,
                    source = TrackSource.YOUTUBE_MUSIC,
                    videoId = videoId,
                ),
            )
        }
        return result.distinctBy { it.id }
    }

    fun parseLyricsBrowseId(nextRoot: JsonObject): String? {
        val tabs = nextRoot
            .obj("contents")
            ?.obj("singleColumnMusicWatchNextResultsRenderer")
            ?.obj("tabbedRenderer")
            ?.obj("watchNextTabbedResultsRenderer")
            ?.arr("tabs")
            .orEmpty()

        for (tab in tabs) {
            val renderer = tab.asObj()?.obj("tabRenderer") ?: continue
            val title = renderer.str("title").orEmpty()
            val endpoint = renderer.obj("endpoint")?.obj("browseEndpoint") ?: continue
            val pageType = endpoint
                .obj("browseEndpointContextSupportedConfigs")
                ?.obj("browseEndpointContextMusicConfig")
                ?.str("pageType")
            if (title.equals("Lyrics", ignoreCase = true) || pageType == "MUSIC_PAGE_TYPE_TRACK_LYRICS") {
                return endpoint.str("browseId")
            }
        }
        return null
    }

    fun parseBrowseLyrics(root: JsonObject): String {
        val contents = root
            .obj("contents")
            ?.obj("sectionListRenderer")
            ?.arr("contents")
            .orEmpty()

        for (section in contents) {
            val shelf = section.asObj()?.obj("musicDescriptionShelfRenderer") ?: continue
            val text = shelf.textFrom("description")
            if (text.isNotBlank()) return text.trim()
        }
        return ""
    }

    fun parseBrowseTracks(root: JsonObject, fallbackArtist: String = "", fallbackAlbum: String = ""): List<Track> {
        val tracks = mutableListOf<Track>()
        val headerArt = upgradeArtworkResolution(
            root.obj("contents")?.obj("twoColumnBrowseResultsRenderer")
                ?.arr("tabs")?.firstOrNull()?.asObj()
                ?.obj("tabRenderer")?.obj("content")
                ?.obj("sectionListRenderer")?.arr("contents")
                ?.firstOrNull()?.asObj()?.obj("musicResponsiveHeaderRenderer")
                ?.obj("thumbnail")?.bestThumbnailUrl()
                ?: root.obj("header")?.obj("musicDetailHeaderRenderer")?.obj("thumbnail")?.bestThumbnailUrl()
                ?: root.obj("header")?.obj("musicImmersiveHeaderRenderer")?.obj("thumbnail")?.bestThumbnailUrl(),
        )

        val sections = root.obj("contents")?.obj("twoColumnBrowseResultsRenderer")
            ?.obj("secondaryContents")?.obj("sectionListRenderer")?.arr("contents")
            ?: root.obj("contents")?.obj("singleColumnBrowseResultsRenderer")
                ?.arr("tabs")?.firstOrNull()?.asObj()?.obj("tabRenderer")
                ?.obj("content")?.obj("sectionListRenderer")?.arr("contents")
            ?: JsonArray(emptyList())

        for (section in sections) {
            val sObj = section.asObj() ?: continue
            val shelfItems = sObj.obj("musicShelfRenderer")?.arr("contents")
                ?: sObj.obj("musicPlaylistShelfRenderer")?.arr("contents")
                ?: continue
            for (item in shelfItems) {
                val renderer = item.asObj()?.obj("musicResponsiveListItemRenderer") ?: continue
                val flex = renderer.arr("flexColumns").orEmpty()
                val titleCol = flex.getOrNull(0)?.asObj()
                    ?.obj("musicResponsiveListItemFlexColumnRenderer")?.obj("text")
                val title = titleCol?.runsText().orEmpty().trim()
                val videoId = renderer.obj("playlistItemData")?.str("videoId")
                    ?: titleCol?.firstWatchVideoId()
                    ?: continue
                if (title.isBlank()) continue
                val metaRuns = flex.getOrNull(1)?.asObj()
                    ?.obj("musicResponsiveListItemFlexColumnRenderer")?.obj("text")
                    ?.arr("runs")?.mapNotNull { it.asObj()?.str("text") }.orEmpty()
                val fixedDur = renderer.arr("fixedColumns")?.firstOrNull()?.asObj()
                    ?.obj("musicResponsiveListItemFixedColumnRenderer")?.obj("text")?.runsText().orEmpty()
                val (artist, album, metaDur) = splitMetadataTokens(metaRuns)
                val dur = parseDurationMs(fixedDur).takeIf { it > 0L } ?: metaDur
                val art = upgradeArtworkResolution(renderer.obj("thumbnail")?.bestThumbnailUrl()) ?: headerArt

                tracks.add(
                    Track(
                        id = videoId,
                        title = title,
                        artist = artist.ifBlank { fallbackArtist.ifBlank { "YouTube Music" } },
                        album = album.ifBlank { fallbackAlbum },
                        durationMs = dur,
                        artworkUrl = art,
                        source = TrackSource.YOUTUBE_MUSIC,
                        videoId = videoId,
                    ),
                )
            }
        }
        return tracks.distinctBy { it.id }
    }

    /**
     * Picks the best direct, non-DRM audio stream URL from a `/player` response.
     * Prefers Opus (`audio/webm`) and AAC (`audio/mp4`) within the selected quality cap.
     */
    fun selectBestAudioStream(
        playerRoot: JsonObject,
        quality: StreamQuality = StreamQuality.AUTO,
        userAgent: String? = null,
    ): StreamInfo? {
        val adaptive = playerRoot
            .obj("streamingData")
            ?.arr("adaptiveFormats")
            .orEmpty()

        val candidates = adaptive.mapNotNull { element ->
            val fmt = element.asObj() ?: return@mapNotNull null
            val mime = fmt.str("mimeType") ?: return@mapNotNull null
            if (!mime.startsWith("audio/", ignoreCase = true)) return@mapNotNull null
            val url = fmt.str("url") ?: return@mapNotNull null
            if (url.isBlank()) return@mapNotNull null
            val bitrateBps = fmt.int("averageBitrate") ?: fmt.int("bitrate") ?: 0
            val bitrateKbps = bitrateBps / 1000
            val itag = fmt.int("itag") ?: 0
            val contentLength = fmt.str("contentLength")?.toLongOrNull() ?: fmt.long("contentLength") ?: 0L
            StreamInfo(
                url = url,
                mimeType = mime.substringBefore(';').trim(),
                bitrateKbps = bitrateKbps,
                itag = itag,
                contentLength = contentLength,
                userAgent = userAgent,
            )
        }

        if (candidates.isEmpty()) return null

        val withinCap = candidates.filter { it.bitrateKbps <= quality.maxBitrateKbps }
        val pool = withinCap.ifEmpty { candidates.sortedBy { it.bitrateKbps }.take(1) }

        return pool.maxWithOrNull(
            compareBy<StreamInfo>(
                { it.mimeType.contains("webm", ignoreCase = true) || it.itag in setOf(251, 250, 249) },
                { it.bitrateKbps },
                { it.itag == 140 },
            ),
        )
    }

    fun splitMetadataTokens(runs: List<String>): Triple<String, String, Long> {
        val cleaned = runs
            .joinToString("")
            .split("•")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val typeLabels = setOf("song", "video", "album", "ep", "single", "playlist", "artist", "episode")
        val filtered = mutableListOf<String>()
        var durationMs = 0L

        for (token in cleaned) {
            val lower = token.lowercase()
            when {
                lower in typeLabels -> continue
                lower.endsWith("plays") || lower.endsWith("views") || lower.endsWith("subscribers") || lower.endsWith("monthly audience") -> continue
                token.matches(Regex("^\\d{1,2}:\\d{2}(:\\d{2})?$")) -> durationMs = parseDurationMs(token)
                token.matches(Regex("^\\d{4}$")) -> continue
                else -> filtered.add(token)
            }
        }

        val artist = filtered.getOrNull(0).orEmpty()
        val album = filtered.getOrNull(1).orEmpty()
        return Triple(artist, album, durationMs)
    }

    fun parseDurationMs(text: String): Long {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0L
        val parts = trimmed.split(':').mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60L + parts[1]) * 1000L
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
            else -> 0L
        }
    }

    fun upgradeArtworkResolution(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return url
            .replace(Regex("=w\\d+-h\\d+"), "=w544-h544")
            .replace(Regex("=s\\d+"), "=s544")
    }

    // Safe JSON helpers
    private fun JsonElement.asObj(): JsonObject? = this as? JsonObject
    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.str(key: String): String? = (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
    private fun JsonObject.int(key: String): Int? = (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.intOrNull
    private fun JsonObject.long(key: String): Long? = (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.longOrNull

    private fun JsonObject.textFrom(key: String): String =
        obj(key)?.runsText().orEmpty()

    private fun JsonObject.runsText(): String =
        arr("runs")?.joinToString("") { it.asObj()?.str("text").orEmpty() }
            ?: str("simpleText").orEmpty()

    private fun JsonObject.firstWatchVideoId(): String? {
        obj("navigationEndpoint")?.obj("watchEndpoint")?.str("videoId")?.let { return it }
        arr("runs")?.forEach { run ->
            run.asObj()?.obj("navigationEndpoint")?.obj("watchEndpoint")?.str("videoId")?.let { return it }
        }
        return null
    }

    private fun JsonObject.firstBrowseEndpoint(): JsonObject? {
        obj("navigationEndpoint")?.obj("browseEndpoint")?.let { return it }
        arr("runs")?.forEach { run ->
            run.asObj()?.obj("navigationEndpoint")?.obj("browseEndpoint")?.let { return it }
        }
        return null
    }

    private fun JsonObject.bestThumbnailUrl(): String? {
        val list = obj("musicThumbnailRenderer")?.obj("thumbnail")?.arr("thumbnails")
            ?: arr("thumbnails")
            ?: return null
        return list.lastOrNull()?.asObj()?.str("url")
    }
}
