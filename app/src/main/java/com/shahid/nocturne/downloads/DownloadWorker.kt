package com.shahid.nocturne.downloads

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.shahid.nocturne.R
import com.shahid.nocturne.data.local.DownloadEntity
import com.shahid.nocturne.data.local.NocturneDao
import com.shahid.nocturne.data.model.DownloadStatus
import com.shahid.nocturne.data.repository.MusicRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Downloads online tracks cleanly into `Music/Nocturne/` using scoped-storage MediaStore APIs.
 * Files stay permanent, appear in the phone's Music folder, and play seamlessly offline.
 */
@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val dao: NocturneDao,
    private val repository: MusicRepository,
    private val okHttpClient: OkHttpClient,
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_TRACK_ID = "track_id"
        const val CHANNEL_ID = "nocturne_downloads"
        private const val NOTIFICATION_BASE_ID = 4200
    }

    override suspend fun doWork(): Result {
        val trackId = inputData.getString(KEY_TRACK_ID) ?: return Result.failure()
        val trackEntity = dao.getTrackById(trackId) ?: return Result.failure()
        val track = trackEntity.toDomain()

        ensureChannel()
        val notifId = NOTIFICATION_BASE_ID + (trackId.hashCode() and 0x3FF)

        setForegroundSafe(notifId, track.title, 0)
        dao.upsertDownload(
            DownloadEntity(
                trackId = trackId,
                status = DownloadStatus.DOWNLOADING.name,
                progress = 0,
            ),
        )

        var insertedUri: Uri? = null
        return try {
            val stream = repository.resolveStreamInfo(track)
                ?: throw IOException("Could not resolve stream URL.")

            val isWebm = stream.mimeType.contains("webm", ignoreCase = true) || stream.mimeType.contains("opus", ignoreCase = true)
            val extension = if (isWebm) "opus" else "m4a"
            val storeMime = if (isWebm) "audio/ogg" else "audio/mp4"
            val safeName = sanitizeFileName("${track.artist} - ${track.title}") + ".$extension"

            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Audio.Media.TITLE, track.title)
                put(MediaStore.Audio.Media.ARTIST, track.artist)
                put(MediaStore.Audio.Media.ALBUM, track.album.ifBlank { "Nocturne" })
                put(MediaStore.Audio.Media.MIME_TYPE, storeMime)
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Nocturne")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
            }

            val resolver = applicationContext.contentResolver
            val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            insertedUri = resolver.insert(collection, values)
                ?: throw IOException("Failed to create MediaStore entry in Music/Nocturne/.")

            val req = Request.Builder()
                .url(stream.url)
                .apply { stream.userAgent?.let { header("User-Agent", it) } }
                .get()
                .build()

            var writtenBytes = 0L
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} while downloading audio.")
                val body = resp.body ?: throw IOException("Empty download body.")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: stream.contentLength
                var lastReported = -1

                resolver.openOutputStream(insertedUri)?.use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            if (isStopped) throw IOException("Download cancelled.")
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            writtenBytes += read
                            if (totalBytes > 0L) {
                                val pct = ((writtenBytes * 100L) / totalBytes).toInt().coerceIn(0, 99)
                                if (pct != lastReported && pct % 4 == 0) {
                                    lastReported = pct
                                    setForegroundSafe(notifId, track.title, pct)
                                    dao.upsertDownload(
                                        DownloadEntity(
                                            trackId = trackId,
                                            status = DownloadStatus.DOWNLOADING.name,
                                            progress = pct,
                                            localUri = insertedUri.toString(),
                                            fileName = safeName,
                                            fileSizeBytes = writtenBytes,
                                        ),
                                    )
                                }
                            }
                        }
                        out.flush()
                    }
                } ?: throw IOException("Could not open MediaStore output stream.")
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                resolver.update(insertedUri, doneValues, null, null)
            }

            dao.upsertDownload(
                DownloadEntity(
                    trackId = trackId,
                    status = DownloadStatus.COMPLETED.name,
                    progress = 100,
                    localUri = insertedUri.toString(),
                    fileName = safeName,
                    fileSizeBytes = writtenBytes,
                ),
            )
            Result.success()
        } catch (e: Exception) {
            insertedUri?.let { runCatching { applicationContext.contentResolver.delete(it, null, null) } }
            dao.upsertDownload(
                DownloadEntity(
                    trackId = trackId,
                    status = DownloadStatus.FAILED.name,
                    progress = 0,
                    errorMessage = e.message ?: "Download failed",
                ),
            )
            Result.failure()
        }
    }

    private suspend fun setForegroundSafe(notifId: Int, title: String, progress: Int) {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Downloading to Music/Nocturne")
            .setContentText(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, progress == 0)
            .build()

        val foregroundInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notifId, notification)
        }
        runCatching { setForeground(foregroundInfo) }
    }

    private fun ensureChannel() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                applicationContext.getString(R.string.download_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = applicationContext.getString(R.string.download_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun sanitizeFileName(raw: String): String = raw
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(80)
        .ifBlank { "nocturne_track" }
}
