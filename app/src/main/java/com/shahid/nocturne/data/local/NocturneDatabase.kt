package com.shahid.nocturne.data.local

import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.RoomDatabase
import com.shahid.nocturne.data.model.DownloadStatus
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.data.model.TrackSource

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val streamUri: String? = null,
    val source: String = TrackSource.YOUTUBE_MUSIC.name,
    val videoId: String? = null,
    val mimeType: String? = null,
    val isExplicit: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun toDomain(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        artworkUrl = artworkUrl,
        streamUri = streamUri,
        source = runCatching { TrackSource.valueOf(source) }.getOrDefault(TrackSource.YOUTUBE_MUSIC),
        videoId = videoId,
        mimeType = mimeType,
        isExplicit = isExplicit,
    )
}

fun Track.toEntity(): TrackEntity = TrackEntity(
    id = id,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    artworkUrl = artworkUrl,
    streamUri = streamUri,
    source = source.name,
    videoId = videoId,
    mimeType = mimeType,
    isExplicit = isExplicit,
)

@Entity(tableName = "liked_tracks")
data class LikedTrackEntity(
    @PrimaryKey val trackId: String,
    val likedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "play_history",
    indices = [Index("trackId"), Index("playedAt")],
)
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val entryId: Long = 0L,
    val trackId: String,
    val playedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val artworkUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId"), Index("trackId")],
)
data class PlaylistTrackCrossRef(
    val playlistId: String,
    val trackId: String,
    val position: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val trackId: String,
    val status: String = DownloadStatus.QUEUED.name,
    val progress: Int = 0,
    val localUri: String? = null,
    val fileName: String? = null,
    val fileSizeBytes: Long = 0L,
    val errorMessage: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val trackId: String,
    val payloadJson: String,
    val fetchedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "sponsor_cache")
data class SponsorBlockCacheEntity(
    @PrimaryKey val videoId: String,
    val segmentsJson: String,
    val fetchedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "resume_state")
data class ResumeStateEntity(
    @PrimaryKey val id: Int = 1,
    val currentTrackId: String? = null,
    val queueJson: String = "[]",
    val positionMs: Long = 0L,
    val currentIndex: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Database(
    entities = [
        TrackEntity::class,
        LikedTrackEntity::class,
        PlayHistoryEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        DownloadEntity::class,
        LyricsCacheEntity::class,
        SponsorBlockCacheEntity::class,
        ResumeStateEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class NocturneDatabase : RoomDatabase() {
    abstract fun dao(): NocturneDao
}
