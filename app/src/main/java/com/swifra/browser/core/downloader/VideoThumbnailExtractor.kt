package com.swifra.browser.core.downloader

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

data class ExtractedThumbMeta(
    val image: ImageBitmap?,
    val durationLabel: String
)

/**
 * Extracts and caches real video frame thumbnails and duration metadata
 * from downloaded content:// URIs or local files (adapted from FastDM ThumbCache).
 */
object VideoThumbnailExtractor {
    private val cache = object : LruCache<String, ExtractedThumbMeta>(48) {}
    private val gate = Semaphore(2)

    fun peek(key: String): ExtractedThumbMeta? = cache.get(key)

    private fun formatMs(ms: Long): String {
        if (ms <= 0L) return ""
        val sec = (ms + 500L) / 1000L
        val h = sec / 3600L
        val m = (sec % 3600L) / 60L
        val s = sec % 60L
        return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    suspend fun load(context: Context, localPath: String, fileName: String): ExtractedThumbMeta =
        withContext(Dispatchers.IO) {
            if (localPath.isBlank()) return@withContext ExtractedThumbMeta(null, "")
            val key = "$localPath:$fileName"
            cache.get(key)?.let { return@withContext it }

            gate.withPermit {
                cache.get(key)?.let { return@withPermit it }
                var bmp: ImageBitmap? = null
                var duration = ""
                val ext = fileName.substringAfterLast('.', "").lowercase()
                val isVideo = ext in setOf("mp4", "m4v", "mkv", "webm", "ts", "ogv", "3gp")

                if (localPath.startsWith("content://")) {
                    val uri = runCatching { localPath.toUri() }.getOrNull()
                    if (uri != null) {
                        val ms = runCatching {
                            context.contentResolver.query(
                                uri,
                                arrayOf(MediaStore.MediaColumns.DURATION),
                                null, null, null
                            )?.use { c ->
                                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L
                            } ?: 0L
                        }.getOrDefault(0L)
                        if (ms > 0L) duration = formatMs(ms)

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            bmp = runCatching {
                                context.contentResolver.loadThumbnail(uri, Size(240, 136), null)
                                    .asImageBitmap()
                            }.getOrNull()
                        }

                        if ((bmp == null || duration.isEmpty()) && isVideo) {
                            val mmr = MediaMetadataRetriever()
                            try {
                                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                                    mmr.setDataSource(pfd.fileDescriptor)
                                    if (duration.isEmpty()) {
                                        duration = formatMs(
                                            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                                ?.toLongOrNull() ?: 0L
                                        )
                                    }
                                    if (bmp == null) {
                                        bmp = mmr.getFrameAtTime(
                                            1_000_000L,
                                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                                        )?.scale(240, 136)?.asImageBitmap()
                                    }
                                }
                            } catch (_: Throwable) {
                            } finally {
                                runCatching { mmr.release() }
                            }
                        }
                    }
                } else if (isVideo) {
                    val file = File(localPath)
                    if (file.exists()) {
                        val mmr = MediaMetadataRetriever()
                        try {
                            mmr.setDataSource(file.absolutePath)
                            duration = formatMs(
                                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                    ?.toLongOrNull() ?: 0L
                            )
                            bmp = mmr.getFrameAtTime(
                                1_000_000L,
                                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                            )?.scale(240, 136)?.asImageBitmap()
                        } catch (_: Throwable) {
                        } finally {
                            runCatching { mmr.release() }
                        }
                    }
                }

                ExtractedThumbMeta(bmp, duration).also {
                    if (bmp != null || duration.isNotEmpty()) cache.put(key, it)
                }
            }
        }
}
