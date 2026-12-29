package com.shahid.nocturne.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

enum class TrackSource {
    YOUTUBE_MUSIC,
    DOWNLOADED,
    LOCAL,
}

@Immutable
@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val streamUri: String? = null,
    val source: TrackSource = TrackSource.YOUTUBE_MUSIC,
    val videoId: String? = null,
    val mimeType: String? = null,
    val isExplicit: Boolean = false,
) {
    val isLocalOrDownloaded: Boolean
        get() = source == TrackSource.LOCAL || source == TrackSource.DOWNLOADED
}

@Immutable
data class ArtistItem(
    val browseId: String,
    val name: String,
    val subtitle: String = "",
    val artworkUrl: String? = null,
)

@Immutable
data class AlbumItem(
    val browseId: String,
    val title: String,
    val artist: String = "",
    val year: String = "",
    val artworkUrl: String? = null,
)

@Immutable
data class PlaylistItem(
    val browseId: String,
    val title: String,
    val subtitle: String = "",
    val artworkUrl: String? = null,
    val isUserPlaylist: Boolean = false,
    val trackCount: Int = 0,
)

@Immutable
data class SearchResults(
    val songs: List<Track> = emptyList(),
    val artists: List<ArtistItem> = emptyList(),
    val albums: List<AlbumItem> = emptyList(),
    val playlists: List<PlaylistItem> = emptyList(),
)

enum class SearchFilter(val label: String, val ytMusicParams: String?) {
    ALL("All", null),
    SONGS("Songs", "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"),
    ARTISTS("Artists", "EgWKAQIgAWoKEAkQBRAKEAMQBA%3D%3D"),
    ALBUMS("Albums", "EgWKAQIYAWoKEAkQBRAKEAMQBA%3D%3D"),
    PLAYLISTS("Playlists", "EgeKAQQoAEABagoQAxAEEAoQCRAF"),
}

enum class MoodCategory(val label: String, val queries: List<String>) {
    LATE_NIGHT(
        label = "Late Night",
        queries = listOf(
            "late night slowed reverb hindi english",
            "midnight chill pakistani indie songs",
            "after hours moody r&b playlist",
        ),
    ),
    ROMANTIC(
        label = "Romantic",
        queries = listOf(
            "bollywood romantic acoustic songs",
            "pakistani love songs coke studio",
            "soft indie romantic night songs",
        ),
    ),
    CHILL(
        label = "Chill",
        queries = listOf(
            "chill lofi indie hindi english",
            "relaxed sunset acoustic songs",
            "indie folk chill vibes",
        ),
    ),
    FOCUS(
        label = "Focus",
        queries = listOf(
            "deep focus ambient instrumental",
            "study lofi beats no lyrics",
            "minimal piano ambient coding",
        ),
    ),
}

@Immutable
@Serializable
data class LyricWord(
    val timeMs: Long,
    val text: String,
)

@Immutable
@Serializable
data class LyricLine(
    val timeMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
)

@Immutable
@Serializable
data class LyricsData(
    val syncedLines: List<LyricLine> = emptyList(),
    val plainLyrics: String = "",
    val source: String = "LRCLIB",
    val isWordSynced: Boolean = false,
) {
    val hasSynced: Boolean get() = syncedLines.isNotEmpty()
    val hasAny: Boolean get() = syncedLines.isNotEmpty() || plainLyrics.isNotBlank()
}

@Immutable
@Serializable
data class SponsorSegment(
    val uuid: String = "",
    val startMs: Long,
    val endMs: Long,
    val category: String,
)

enum class StreamQuality(val label: String, val maxBitrateKbps: Int) {
    AUTO("Auto (Best Opus/M4A)", 320),
    HIGH("High (160–256 kbps)", 256),
    BALANCED("Balanced (128 kbps)", 128),
    DATA_SAVER("Data Saver (64 kbps)", 72),
}

enum class AudioPreset(
    val label: String,
    val subtitle: String,
    val eqLevelsMb: IntArray, // 5-band target mapped onto device Equalizer bands
    val bassBoostStrength: Int, // 0..1000
    val virtualizerStrength: Int, // 0..1000
    val subtleAutoPan: Boolean = false,
) {
    PURE(
        label = "Pure (Flat)",
        subtitle = "Offload active · Uncolored Z60 response",
        eqLevelsMb = intArrayOf(0, 0, 0, 0, 0),
        bassBoostStrength = 0,
        virtualizerStrength = 0,
        subtleAutoPan = false,
    ),
    LATE_NIGHT_VOCAL(
        label = "Late-Night Vocal",
        subtitle = "Soft warm clarity · Gentle low end",
        eqLevelsMb = intArrayOf(-150, 120, 260, 180, -80),
        bassBoostStrength = 100,
        virtualizerStrength = 200,
        subtleAutoPan = false,
    ),
    DEEP_BASS(
        label = "Deep Bass",
        subtitle = "Sub-bass punch tuned for GOBOULT Z60",
        eqLevelsMb = intArrayOf(380, 220, -40, 80, 140),
        bassBoostStrength = 520,
        virtualizerStrength = 120,
        subtleAutoPan = false,
    ),
    WIDE_STAGE_8D(
        label = "8D / Wide Stage",
        subtitle = "Subtle stereo widening · Spatial drift",
        eqLevelsMb = intArrayOf(120, 60, 40, 180, 240),
        bassBoostStrength = 180,
        virtualizerStrength = 760,
        subtleAutoPan = true,
    );

    val requiresDspEffects: Boolean
        get() = this != PURE
}

enum class SleepTimerOption(val label: String, val durationMinutes: Int?) {
    OFF("Off", null),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_45("45 min", 45),
    END_OF_TRACK("End of Track", -1),
}

enum class RepeatModeState {
    OFF,
    ALL,
    ONE,
}

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
}

@Immutable
data class DownloadItem(
    val track: Track,
    val status: DownloadStatus,
    val progress: Int = 0,
    val localUri: String? = null,
    val fileSizeBytes: Long = 0L,
    val errorMessage: String? = null,
)

@Immutable
data class StreamInfo(
    val url: String,
    val mimeType: String,
    val bitrateKbps: Int,
    val itag: Int,
    val contentLength: Long = 0L,
    val userAgent: String? = null,
)

sealed interface ImportedLink {
    data class YouTubeTrack(val videoId: String) : ImportedLink
    data class YouTubePlaylist(val playlistId: String) : ImportedLink
    data class SpotifyUrl(val url: String, val kind: String, val id: String) : ImportedLink
    data class Invalid(val raw: String) : ImportedLink
}

@Immutable
data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val audioPreset: AudioPreset = AudioPreset.PURE,
    val offloadActive: Boolean = true,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepTimerRemainingMs: Long = 0L,
    val sponsorBlockSkipNotice: String? = null,
    val errorMessage: String? = null,
    val connectedOutputName: String? = null,
)
