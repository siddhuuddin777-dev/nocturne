package com.shahid.nocturne.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class PlaylistWithCount(
    @Embedded val playlist: PlaylistEntity,
    val trackCount: Int,
)

data class DownloadWithTrack(
    @Embedded val download: DownloadEntity,
    @Embedded(prefix = "t_") val track: TrackEntity,
)

@Dao
interface NocturneDao {

    // Tracks
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrack(track: TrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: String): TrackEntity?

    // Likes
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLike(entity: LikedTrackEntity)

    @Query("DELETE FROM liked_tracks WHERE trackId = :trackId")
    suspend fun deleteLike(trackId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM liked_tracks WHERE trackId = :trackId)")
    fun observeIsLiked(trackId: String): Flow<Boolean>

    @Query("SELECT trackId FROM liked_tracks")
    fun observeLikedIds(): Flow<List<String>>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN liked_tracks l ON l.trackId = t.id
        ORDER BY l.likedAt DESC
        """,
    )
    fun observeLikedTracks(): Flow<List<TrackEntity>>

    // History
    @Insert
    suspend fun insertHistory(entity: PlayHistoryEntity)

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN (
            SELECT trackId, MAX(playedAt) AS lastPlayed
            FROM play_history
            GROUP BY trackId
        ) h ON h.trackId = t.id
        ORDER BY h.lastPlayed DESC
        LIMIT :limit
        """,
    )
    fun observeRecentlyPlayed(limit: Int = 24): Flow<List<TrackEntity>>

    @Query("DELETE FROM play_history")
    suspend fun clearHistory()

    // Playlists
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query(
        """
        SELECT p.*, COUNT(pt.trackId) AS trackCount
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON pt.playlistId = p.id
        GROUP BY p.id
        ORDER BY p.createdAt DESC
        """,
    )
    fun observePlaylists(): Flow<List<PlaylistWithCount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(ref: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removePlaylistTrack(playlistId: String, trackId: String)

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_tracks pt ON pt.trackId = t.id
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC, pt.addedAt DESC
        """,
    )
    fun observePlaylistTracks(playlistId: String): Flow<List<TrackEntity>>

    @Query("SELECT COALESCE(MAX(position), 0) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextPlaylistPosition(playlistId: String): Int

    // Downloads
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(download: DownloadEntity)

    @Query("DELETE FROM downloads WHERE trackId = :trackId")
    suspend fun deleteDownload(trackId: String)

    @Query("SELECT * FROM downloads WHERE trackId = :trackId LIMIT 1")
    suspend fun getDownload(trackId: String): DownloadEntity?

    @Query(
        """
        SELECT d.*,
               t.id AS t_id, t.title AS t_title, t.artist AS t_artist, t.album AS t_album,
               t.durationMs AS t_durationMs, t.artworkUrl AS t_artworkUrl, t.streamUri AS t_streamUri,
               t.source AS t_source, t.videoId AS t_videoId, t.mimeType AS t_mimeType,
               t.isExplicit AS t_isExplicit, t.updatedAt AS t_updatedAt
        FROM downloads d
        INNER JOIN tracks t ON t.id = d.trackId
        ORDER BY d.updatedAt DESC
        """,
    )
    fun observeDownloads(): Flow<List<DownloadWithTrack>>

    @Query("SELECT localUri FROM downloads WHERE trackId = :trackId AND status = 'COMPLETED' LIMIT 1")
    suspend fun getCompletedDownloadUri(trackId: String): String?

    // Lyrics & SponsorBlock Cache
    @Query("SELECT * FROM lyrics_cache WHERE trackId = :trackId LIMIT 1")
    suspend fun getCachedLyrics(trackId: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyricsCache(entity: LyricsCacheEntity)

    @Query("SELECT * FROM sponsor_cache WHERE videoId = :videoId LIMIT 1")
    suspend fun getCachedSponsorSegments(videoId: String): SponsorBlockCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSponsorCache(entity: SponsorBlockCacheEntity)

    // Resume State
    @Query("SELECT * FROM resume_state WHERE id = 1 LIMIT 1")
    suspend fun getResumeState(): ResumeStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveResumeState(state: ResumeStateEntity)

    @Transaction
    suspend fun recordPlay(track: TrackEntity) {
        upsertTrack(track)
        insertHistory(PlayHistoryEntity(trackId = track.id))
    }
}
