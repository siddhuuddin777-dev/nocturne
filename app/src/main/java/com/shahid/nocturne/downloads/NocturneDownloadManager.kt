package com.shahid.nocturne.downloads

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.shahid.nocturne.data.local.DownloadEntity
import com.shahid.nocturne.data.local.NocturneDao
import com.shahid.nocturne.data.local.toEntity
import com.shahid.nocturne.data.model.DownloadStatus
import com.shahid.nocturne.data.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NocturneDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: NocturneDao,
) {
    private val workManager = WorkManager.getInstance(context)

    suspend fun enqueueDownload(track: Track) = withContext(Dispatchers.IO) {
        if (track.isLocalOrDownloaded) return@withContext
        dao.upsertTrack(track.toEntity())
        dao.upsertDownload(
            DownloadEntity(
                trackId = track.id,
                status = DownloadStatus.QUEUED.name,
                progress = 0,
            ),
        )
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setInputData(workDataOf(DownloadWorker.KEY_TRACK_ID to track.id))
            .addTag("download_${track.id}")
            .build()

        workManager.enqueueUniqueWork(
            "nocturne_dl_${track.id}",
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    suspend fun removeDownload(trackId: String) = withContext(Dispatchers.IO) {
        workManager.cancelUniqueWork("nocturne_dl_$trackId")
        val existing = dao.getDownload(trackId)
        existing?.localUri?.let { uriStr ->
            runCatching { context.contentResolver.delete(Uri.parse(uriStr), null, null) }
        }
        dao.deleteDownload(trackId)
    }
}
