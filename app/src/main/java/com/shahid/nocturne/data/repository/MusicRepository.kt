package com.shahid.nocturne.data.repository

import com.shahid.nocturne.data.local.LocalMusicScanner
import com.shahid.nocturne.data.local.LikedTrackEntity
import com.shahid.nocturne.data.local.LyricsCacheEntity
import com.shahid.nocturne.data.local.NocturneDao
import com.shahid.nocturne.data.local.NocturneSettings
import com.shahid.nocturne.data.local.PlaylistEntity
import com.shahid.nocturne.data.local.PlaylistTrackCrossRef
import com.shahid.nocturne.data.local.ResumeStateEntity
import com.shahid.nocturne.data.local.SettingsDataStore
import com.shahid.nocturne.data.local.SponsorBlockCacheEntity
import com.shahid.nocturne.data.local.toEntity
import com.shahid.nocturne.data.model.AudioPreset
import com.shahid.nocturne.data.model.DownloadItem
import com.shahid.nocturne.data.model.DownloadStatus
import com.shahid.nocturne.data.model.ImportedLink
import com.shahid.nocturne.data.model.LyricsData
import com.shahid.nocturne.data.model.MoodCategory
import com.shahid.nocturne.data.model.PlaylistItem
import com.shahid.nocturne.data.model.SearchFilter
import com.shahid.nocturne.data.model.SearchResults
import com.shahid.nocturne.data.model.SponsorSegment
import com.shahid.nocturne.data.model.StreamInfo
import com.shahid.nocturne.data.model.StreamQuality
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.data.model.TrackSource
import com.shahid.nocturne.data.remote.InnerTubeClient
import com.shahid.nocturne.data.remote.LinkImporter
import com.shahid.nocturne.data.remote.LinkParser
import com.shahid.nocturne.data.remote.LrclibClient
import com.shahid.nocturne.data.remote.SponsorBlockClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class ResumePayload(
    val track: Track,
    val queue: List<Track>,
    val currentIndex: Int,
    val positionMs: Long,
)

@Singleton
class MusicRepository @Inject constructor(
    private val dao: NocturneDao,
    private val innerTubeClient: InnerTubeClient,
    private val lrclibClient: LrclibClient,
    private val sponsorBlockClient: SponsorBlockClient,
    private val linkImporter: LinkImporter,
    private val localMusicScanner: LocalMusicScanner,
    private val settingsDataStore: SettingsDataStore,
    private val json: Json,
) {
    private val moodCache = ConcurrentHashMap<MoodCategory, List<Track>>()

    val settingsFlow: Flow<NocturneSettings> = settingsDataStore.settingsFlow

    val likedTracksFlow: Flow<List<Track>> = dao.observeLikedTracks().map { list ->
        list.map { it.toDomain() }
    }

    val likedIdsFlow: Flow<Set<String>> = dao.observeLikedIds().map { it.toSet() }

    val recentlyPlayedFlow: Flow<List<Track>> = dao.observeRecentlyPlayed(24).map { list ->
        list.map { it.toDomain() }
    }

    val userPlaylistsFlow: Flow<List<PlaylistItem>> = dao.observePlaylists().map { list ->
        list.map { p ->
            PlaylistItem(
                browseId = p.playlist.id,
                title = p.playlist.name,
                subtitle = "${p.trackCount} ${if (p.trackCount == 1) "track" else "tracks"}",
                artworkUrl = p.playlist.artworkUrl,
                isUserPlaylist = true,
                trackCount = p.trackCount,
            )
        }
    }

    val downloadsFlow: Flow<List<DownloadItem>> = dao.observeDownloads().map { list ->
        list.map { row ->
            val domain = row.track.toDomain().copy(
                streamUri = row.download.localUri ?: row.track.streamUri,
                source = if (row.download.status == DownloadStatus.COMPLETED.name) {
                    TrackSource.DOWNLOADED
                } else {
                    row.track.toDomain().source
                },
            )
            DownloadItem(
                track = domain,
                status = runCatching { DownloadStatus.valueOf(row.download.status) }
                    .getOrDefault(DownloadStatus.QUEUED),
                progress = row.download.progress,
                localUri = row.download.localUri,
                fileSizeBytes = row.download.fileSizeBytes,
                errorMessage = row.download.errorMessage,
            )
        }
    }

    fun observePlaylistTracks(playlistId: String): Flow<List<Track>> =
        dao.observePlaylistTracks(playlistId).map { list -> list.map { it.toDomain() } }

    suspend fun getQuickPicks(mood: MoodCategory, forceRefresh: Boolean = false): List<Track> {
        if (!forceRefresh) {
            moodCache[mood]?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        val tracks = innerTubeClient.getQuickPicks(mood)
        if (tracks.isNotEmpty()) {
            moodCache[mood] = tracks
            dao.upsertTracks(tracks.map { it.toEntity() })
        }
        return tracks
    }

    suspend fun search(query: String, filter: SearchFilter): SearchResults {
        val results = innerTubeClient.search(query, filter)
        if (results.songs.isNotEmpty()) {
            dao.upsertTracks(results.songs.map { it.toEntity() })
        }
        return results
    }

    suspend fun getCollectionTracks(browseId: String, artist: String = "", album: String = ""): List<Track> {
        val tracks = innerTubeClient.getCollectionTracks(browseId, artist, album)
        if (tracks.isNotEmpty()) {
            dao.upsertTracks(tracks.map { it.toEntity() })
        }
        return tracks
    }

    suspend fun getVibeMatchQueue(seed: Track): List<Track> {
        val videoId = seed.videoId ?: seed.id.takeIf { seed.source == TrackSource.YOUTUBE_MUSIC }
        val results = if (!videoId.isNullOrBlank()) {
            innerTubeClient.getVibeMatchQueue(videoId, seed.title, seed.artist)
        } else {
            innerTubeClient.search("${seed.artist} ${seed.title}", SearchFilter.SONGS).songs
                .filterNot { it.id == seed.id }
        }
        if (results.isNotEmpty()) {
            dao.upsertTracks(results.map { it.toEntity() })
        }
        return results
    }

    /**
     * Imports a pasted YouTube Music / YouTube / Spotify URL and resolves it to playable tracks.
     */
    suspend fun importLink(rawUrl: String): Result<Pair<String, List<Track>>> {
        return when (val parsed = LinkParser.parse(rawUrl)) {
            is ImportedLink.YouTubeTrack -> {
                val results = innerTubeClient.search(parsed.videoId, SearchFilter.SONGS).songs
                val exact = results.firstOrNull { it.videoId == parsed.videoId || it.id == parsed.videoId }
                val queue = innerTubeClient.getVibeMatchQueue(parsed.videoId, exact?.title.orEmpty(), exact?.artist.orEmpty())
                val primary = exact ?: Track(
                    id = parsed.videoId,
                    title = "YouTube Track",
                    artist = "YouTube Music",
                    videoId = parsed.videoId,
                    artworkUrl = "https://i.ytimg.com/vi/${parsed.videoId}/hqdefault.jpg",
                    source = TrackSource.YOUTUBE_MUSIC,
                )
                val list = listOf(primary) + queue.filterNot { it.id == primary.id }.take(14)
                dao.upsertTracks(list.map { it.toEntity() })
                Result.success(primary.title to list)
            }

            is ImportedLink.YouTubePlaylist -> {
                val list = innerTubeClient.getCollectionTracks(parsed.playlistId)
                if (list.isEmpty()) {
                    Result.failure(IllegalStateException("Could not load tracks from that playlist link."))
                } else {
                    dao.upsertTracks(list.map { it.toEntity() })
                    Result.success("Imported Playlist (${list.size})" to list)
                }
            }

            is ImportedLink.SpotifyUrl -> {
                val query = linkImporter.resolveSpotifyQuery(parsed.url)
                    ?: return Result.failure(IllegalStateException("Couldn't read Spotify link metadata."))
                val songs = innerTubeClient.search(query, SearchFilter.SONGS).songs
                if (songs.isEmpty()) {
                    Result.failure(IllegalStateException("No matching track found for \"$query\"."))
                } else {
                    val output = if (parsed.kind == "track") listOf(songs.first()) else songs
                    dao.upsertTracks(output.map { it.toEntity() })
                    Result.success(query to output)
                }
            }

            is ImportedLink.Invalid -> {
                Result.failure(IllegalArgumentException("Paste a valid YouTube Music, YouTube, or Spotify URL."))
            }
        }
    }

    suspend fun resolveStreamInfo(track: Track): StreamInfo? {
        // Check completed offline download first so downloaded tracks play instantaneously offline
        dao.getCompletedDownloadUri(track.id)?.let { localUri ->
            return StreamInfo(
                url = localUri,
                mimeType = track.mimeType ?: "audio/mp4",
                bitrateKbps = 256,
                itag = 0,
            )
        }
        if (track.isLocalOrDownloaded && !track.streamUri.isNullOrBlank()) {
            return StreamInfo(
                url = track.streamUri,
                mimeType = track.mimeType ?: "audio/*",
                bitrateKbps = 256,
                itag = 0,
            )
        }
        val videoId = track.videoId ?: track.id
        val quality = settingsDataStore.settingsFlow.first().streamQuality
        return innerTubeClient.resolveStream(videoId, quality)
    }

    suspend fun getLyrics(track: Track): LyricsData {
        // Return cached lyrics if fresh (< 14 days)
        dao.getCachedLyrics(track.id)?.let { cached ->
            val ageMs = System.currentTimeMillis() - cached.fetchedAt
            if (ageMs < 14L * 24L * 60L * 60L * 1000L) {
                runCatching { json.decodeFromString<LyricsData>(cached.payloadJson) }
                    .getOrNull()
                    ?.takeIf { it.hasAny }
                    ?.let { return it }
            }
        }

        // 1. LRCLIB synced/word-synced first
        val lrclib = lrclibClient.fetchLyrics(track.title, track.artist, track.durationMs)
        if (lrclib != null && lrclib.hasAny) {
            dao.upsertLyricsCache(
                LyricsCacheEntity(trackId = track.id, payloadJson = json.encodeToString(lrclib)),
            )
            return lrclib
        }

        // 2. Fallback to YouTube Music lyrics tab
        val videoId = track.videoId ?: track.id.takeIf { track.source == TrackSource.YOUTUBE_MUSIC }
        if (!videoId.isNullOrBlank()) {
            val ytPlain = innerTubeClient.getFallbackPlainLyrics(videoId)
            if (ytPlain.isNotBlank()) {
                val data = LyricsData(plainLyrics = ytPlain, source = "YouTube Music")
                dao.upsertLyricsCache(
                    LyricsCacheEntity(trackId = track.id, payloadJson = json.encodeToString(data)),
                )
                return data
            }
        }
        return LyricsData(source = "LRCLIB")
    }

    suspend fun getSponsorSegments(videoId: String): List<SponsorSegment> {
        dao.getCachedSponsorSegments(videoId)?.let { cached ->
            val ageMs = System.currentTimeMillis() - cached.fetchedAt
            if (ageMs < 7L * 24L * 60L * 60L * 1000L) {
                runCatching { json.decodeFromString<List<SponsorSegment>>(cached.segmentsJson) }
                    .getOrNull()
                    ?.let { return it }
            }
        }
        val fetched = sponsorBlockClient.fetchSegments(videoId)
        dao.upsertSponsorCache(
            SponsorBlockCacheEntity(
                videoId = videoId,
                segmentsJson = json.encodeToString(fetched),
            ),
        )
        return fetched
    }

    suspend fun scanLocalTracks(): List<Track> {
        val local = localMusicScanner.scanLocalTracks()
        if (local.isNotEmpty()) {
            dao.upsertTracks(local.map { it.toEntity() })
        }
        return local
    }

    suspend fun recordPlay(track: Track) {
        dao.recordPlay(track.toEntity())
    }

    suspend fun toggleLike(track: Track, currentlyLiked: Boolean) {
        dao.upsertTrack(track.toEntity())
        if (currentlyLiked) {
            dao.deleteLike(track.id)
        } else {
            dao.insertLike(LikedTrackEntity(trackId = track.id))
        }
    }

    suspend fun createPlaylist(name: String, description: String = ""): String {
        val id = "user_pl_${UUID.randomUUID().toString().take(8)}"
        dao.upsertPlaylist(PlaylistEntity(id = id, name = name.trim(), description = description.trim()))
        return id
    }

    suspend fun deletePlaylist(playlistId: String) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: String, track: Track) {
        dao.upsertTrack(track.toEntity())
        val pos = dao.nextPlaylistPosition(playlistId)
        dao.insertPlaylistTrack(
            PlaylistTrackCrossRef(playlistId = playlistId, trackId = track.id, position = pos),
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        dao.removePlaylistTrack(playlistId, trackId)
    }

    suspend fun saveResumeState(track: Track?, queue: List<Track>, index: Int, positionMs: Long) {
        if (track == null) return
        dao.upsertTrack(track.toEntity())
        if (queue.isNotEmpty()) {
            dao.upsertTracks(queue.take(50).map { it.toEntity() })
        }
        dao.saveResumeState(
            ResumeStateEntity(
                id = 1,
                currentTrackId = track.id,
                queueJson = json.encodeToString(queue.take(50)),
                positionMs = positionMs.coerceAtLeast(0L),
                currentIndex = index.coerceAtLeast(0),
            ),
        )
    }

    suspend fun loadResumeState(): ResumePayload? {
        val state = dao.getResumeState() ?: return null
        val queue = runCatching { json.decodeFromString<List<Track>>(state.queueJson) }
            .getOrDefault(emptyList())
        val currentTrack = queue.getOrNull(state.currentIndex)
            ?: state.currentTrackId?.let { dao.getTrackById(it)?.toDomain() }
            ?: return null
        val finalQueue = queue.ifEmpty { listOf(currentTrack) }
        return ResumePayload(
            track = currentTrack,
            queue = finalQueue,
            currentIndex = state.currentIndex.coerceIn(0, finalQueue.lastIndex),
            positionMs = state.positionMs,
        )
    }

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun setSponsorBlockEnabled(enabled: Boolean) = settingsDataStore.setSponsorBlockEnabled(enabled)
    suspend fun setCrossfadeSeconds(seconds: Int) = settingsDataStore.setCrossfadeSeconds(seconds)
    suspend fun setAudioPreset(preset: AudioPreset) = settingsDataStore.setAudioPreset(preset)
    suspend fun setAudioOffloadEnabled(enabled: Boolean) = settingsDataStore.setAudioOffloadEnabled(enabled)
    suspend fun setStreamQuality(quality: StreamQuality) = settingsDataStore.setStreamQuality(quality)
    suspend fun setAutoPauseOnBluetoothDisconnect(enabled: Boolean) =
        settingsDataStore.setAutoPauseOnBluetoothDisconnect(enabled)
}
