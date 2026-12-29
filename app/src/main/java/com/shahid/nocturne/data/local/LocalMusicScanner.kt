package com.shahid.nocturne.data.local

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.data.model.TrackSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scoped-storage safe scanner reading local MP3 / FLAC / M4A / Opus / OGG / AAC / WAV files
 * from MediaStore. Files saved into `Music/Nocturne/` are surfaced cleanly here too.
 */
@Singleton
class LocalMusicScanner @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val supportedExtensions = setOf("mp3", "flac", "m4a", "opus", "ogg", "aac", "wav")

    suspend fun scanLocalTracks(): List<Track> = withContext(Dispatchers.IO) {
        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.RELATIVE_PATH,
            MediaStore.Audio.Media.IS_MUSIC,
        )

        val selection = "${MediaStore.Audio.Media.DURATION} >= 15000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        val results = mutableListOf<Track>()

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val relPathCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
                val isMusicCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_MUSIC)

                val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

                while (cursor.moveToNext()) {
                    val isMusic = cursor.getInt(isMusicCol) != 0
                    val displayName = cursor.getString(displayNameCol).orEmpty()
                    val ext = displayName.substringAfterLast('.', "").lowercase()
                    val relPath = cursor.getString(relPathCol).orEmpty()
                    val inNocturne = relPath.contains("Nocturne", ignoreCase = true)

                    if (!isMusic && !inNocturne && ext !in supportedExtensions) continue
                    if (ext.isNotEmpty() && ext !in supportedExtensions && !mimeIsAudio(cursor.getString(mimeCol))) continue

                    val mediaId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val albumId = cursor.getLong(albumIdCol)
                    val artUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()
                    } else {
                        null
                    }
                    val rawTitle = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val rawArtist = cursor.getString(artistCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Unknown Artist"
                    val rawAlbum = cursor.getString(albumCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: if (inNocturne) "Nocturne Downloads" else "Local Files"

                    results.add(
                        Track(
                            id = "local_$mediaId",
                            title = rawTitle,
                            artist = rawArtist,
                            album = rawAlbum,
                            durationMs = cursor.getLong(durationCol),
                            artworkUrl = artUri,
                            streamUri = contentUri.toString(),
                            source = if (inNocturne) TrackSource.DOWNLOADED else TrackSource.LOCAL,
                            mimeType = cursor.getString(mimeCol),
                        ),
                    )
                }
            }
        }
        results
    }

    private fun mimeIsAudio(mime: String?): Boolean =
        mime != null && mime.startsWith("audio/", ignoreCase = true)
}
