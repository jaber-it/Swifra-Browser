package com.swifra.browser.core.downloader

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.swifra.browser.core.data.DownloadDao
import com.swifra.browser.core.data.DownloadStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

/**
 * WorkManager CoroutineWorker for reliable background media downloads.
 * - Uses Android 14/15 FOREGROUND_SERVICE_DATA_SYNC foreground service type.
 * - Checkpoints progress and completed HLS segment index to Room so downloads
 *   survive Android 15's 6-hour dataSync timeout or process death cleanly.
 */
@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val downloadDao: DownloadDao,
    private val downloadEngine: UnifiedDownloadEngine
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val downloadId = inputData.getString(KEY_DOWNLOAD_ID) ?: return Result.failure()
        val entity = downloadDao.getById(downloadId) ?: return Result.failure()

        ensureNotificationChannel()
        setForeground(createForegroundInfo(downloadId, entity.fileName, 0))

        downloadDao.updateProgress(
            id = downloadId,
            downloadedBytes = entity.downloadedBytes,
            totalBytes = entity.totalBytes,
            completedSegments = entity.completedSegments,
            totalSegments = entity.totalSegments,
            status = DownloadStatus.RUNNING.name
        )

        var lastProgressUpdateMs = 0L

        return try {
            val headers = parseHeadersJson(entity.headersJson)
            val savedPath = downloadEngine.download(
                url = entity.url,
                fileName = entity.fileName,
                mimeType = entity.mimeType,
                headers = headers,
                isPrivateVault = entity.isPrivateVault,
                startSegmentIndex = entity.completedSegments
            ) { progress ->
                val now = System.currentTimeMillis()
                if (now - lastProgressUpdateMs >= 400L) {
                    lastProgressUpdateMs = now
                    downloadDao.updateProgress(
                        id = downloadId,
                        downloadedBytes = progress.downloadedBytes,
                        totalBytes = progress.totalBytes,
                        completedSegments = progress.completedSegments,
                        totalSegments = progress.totalSegments,
                        status = DownloadStatus.RUNNING.name
                    )
                    val percent = computePercent(progress)
                    setForeground(createForegroundInfo(downloadId, entity.fileName, percent))
                }
            }

            downloadDao.updateCompletion(
                id = downloadId,
                status = DownloadStatus.COMPLETED.name,
                localPath = savedPath,
                errorMessage = null
            )
            Result.success()
        } catch (ce: CancellationException) {
            // Graceful checkpoint on Android 15 dataSync timeout or user pause
            downloadDao.updateCompletion(
                id = downloadId,
                status = DownloadStatus.PAUSED.name,
                localPath = entity.localPath,
                errorMessage = "Paused — ready to resume"
            )
            throw ce
        } catch (e: Exception) {
            downloadDao.updateCompletion(
                id = downloadId,
                status = DownloadStatus.FAILED.name,
                localPath = entity.localPath,
                errorMessage = e.message ?: "Download failed"
            )
            Result.failure()
        }
    }

    private fun computePercent(progress: DownloadProgress): Int = when {
        progress.totalSegments > 0 -> ((progress.completedSegments * 100) / progress.totalSegments).coerceIn(0, 100)
        progress.totalBytes > 0 -> ((progress.downloadedBytes * 100L) / progress.totalBytes).toInt().coerceIn(0, 100)
        else -> 0
    }

    private fun createForegroundInfo(downloadId: String, fileName: String, progress: Int): ForegroundInfo {
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Swifra Download")
            .setContentText(fileName)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, progress == 0)
            .build()

        val notificationId = downloadId.hashCode()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Swifra Downloads",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }
    }

    private fun parseHeadersJson(json: String): Map<String, String> {
        if (json.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(json)
            val result = linkedMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                result[k] = obj.optString(k)
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    companion object {
        const val KEY_DOWNLOAD_ID = "download_id"
        private const val CHANNEL_ID = "swifra_downloads_channel"
    }
}
