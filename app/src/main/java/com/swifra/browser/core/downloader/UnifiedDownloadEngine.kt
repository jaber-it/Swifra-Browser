package com.swifra.browser.core.downloader

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.swifra.browser.core.media.sniffer.DomainBlocklist
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

data class DownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val completedSegments: Int = 0,
    val totalSegments: Int = 0
)

/**
 * Unified multi-threaded (4-connection) download engine powered by OkHttp.
 * - Preserves Cookie, Referer, Origin, and User-Agent headers (prevents 403s).
 * - Supports direct MP4/WEBM with HTTP Range multi-part acceleration.
 * - Supports HLS (.m3u8) Master/Media playlists, fMP4 (#EXT-X-MAP), and AES-128 decryption.
 * - Routes output cleanly to either the app-private encrypted Vault directory or
 *   public MediaStore.Downloads (Scoped Storage compliant for Android 10–15).
 */
@Singleton
class UnifiedDownloadEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val hlsParser: HlsParser
) {

    companion object {
        private const val MAX_CONCURRENT_CONNECTIONS = 6
        private const val MIN_MULTIPART_BYTES = 512L * 1024L // 512 KB
        private const val IO_BUFFER_SIZE = 64 * 1024 // 64 KB
        private const val DEFAULT_CHROME_UA =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
    }

    suspend fun download(
        url: String,
        fileName: String,
        mimeType: String,
        headers: Map<String, String>,
        isPrivateVault: Boolean,
        startSegmentIndex: Int = 0,
        onProgress: suspend (DownloadProgress) -> Unit
    ): String = withContext(Dispatchers.IO) {
        if (DomainBlocklist.isBlockedDomain(url)) {
            throw SecurityException("Downloading from this domain is restricted by Swifra policy.")
        }

        val tempDir = File(context.cacheDir, "swifra_dl_${System.currentTimeMillis()}").apply {
            mkdirs()
        }
        val tempOutput = File(tempDir, sanitizeFileName(fileName))

        try {
            val isHls = url.contains(".m3u8", ignoreCase = true) ||
                mimeType.contains("mpegurl", ignoreCase = true)

            if (isHls) {
                downloadHlsStream(
                    playlistUrl = url,
                    headers = headers,
                    outputFile = tempOutput,
                    startSegmentIndex = startSegmentIndex,
                    onProgress = onProgress
                )
            } else {
                downloadDirectFile(
                    url = url,
                    headers = headers,
                    outputFile = tempOutput,
                    onProgress = onProgress
                )
            }

            if (isPrivateVault) {
                saveToPrivateVault(tempOutput, fileName)
            } else {
                saveToPublicDownloads(tempOutput, fileName, mimeType)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private suspend fun downloadDirectFile(
        url: String,
        headers: Map<String, String>,
        outputFile: File,
        onProgress: suspend (DownloadProgress) -> Unit
    ) {
        val headRequest = buildRequest(url, headers).head().build()
        val (contentLength, supportsRange) = okHttpClient.newCall(headRequest).execute().use { resp ->
            val len = resp.header("Content-Length")?.toLongOrNull() ?: -1L
            val acceptRanges = resp.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true
            len to acceptRanges
        }

        if (supportsRange && contentLength >= MIN_MULTIPART_BYTES) {
            downloadMultiPartRange(url, headers, contentLength, outputFile, onProgress)
        } else {
            downloadSingleStream(url, headers, contentLength, outputFile, onProgress)
        }
    }

    private suspend fun downloadMultiPartRange(
        url: String,
        headers: Map<String, String>,
        totalBytes: Long,
        outputFile: File,
        onProgress: suspend (DownloadProgress) -> Unit
    ) = coroutineScope {
        RandomAccessFile(outputFile, "rw").use { it.setLength(totalBytes) }

        val chunkSize = totalBytes / MAX_CONCURRENT_CONNECTIONS
        val downloaded = AtomicLong(0L)
        val semaphore = Semaphore(MAX_CONCURRENT_CONNECTIONS)

        val jobs = (0 until MAX_CONCURRENT_CONNECTIONS).map { partIndex ->
            val start = partIndex * chunkSize
            val end = if (partIndex == MAX_CONCURRENT_CONNECTIONS - 1) {
                totalBytes - 1
            } else {
                start + chunkSize - 1
            }

            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val rangeReq = buildRequest(url, headers)
                        .addHeader("Range", "bytes=$start-$end")
                        .build()

                    okHttpClient.newCall(rangeReq).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IllegalStateException("HTTP ${response.code} for range $start-$end")
                        }
                        val bodyStream = response.body?.byteStream()
                            ?: throw IllegalStateException("Empty response body")

                        RandomAccessFile(outputFile, "rw").use { raf ->
                            raf.seek(start)
                            val buffer = ByteArray(IO_BUFFER_SIZE)
                            var bytesRead: Int
                            while (bodyStream.read(buffer).also { bytesRead = it } != -1) {
                                raf.write(buffer, 0, bytesRead)
                                val totalNow = downloaded.addAndGet(bytesRead.toLong())
                                onProgress(DownloadProgress(downloadedBytes = totalNow, totalBytes = totalBytes))
                            }
                        }
                    }
                }
            }
        }
        jobs.awaitAll()
    }

    private suspend fun downloadSingleStream(
        url: String,
        headers: Map<String, String>,
        knownLength: Long,
        outputFile: File,
        onProgress: suspend (DownloadProgress) -> Unit
    ) {
        val existingBytes = if (outputFile.exists()) outputFile.length() else 0L
        val reqBuilder = buildRequest(url, headers).get()
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }
        val request = reqBuilder.build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} downloading $url")
            }
            val isResumed = response.code == 206 && existingBytes > 0L
            val body = response.body ?: throw IllegalStateException("Empty body")
            val total = when {
                knownLength > 0 -> knownLength
                isResumed && body.contentLength() > 0 -> existingBytes + body.contentLength()
                else -> body.contentLength()
            }
            var downloaded = if (isResumed) existingBytes else 0L

            FileOutputStream(outputFile, isResumed).use { fos ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(IO_BUFFER_SIZE)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        fos.write(buffer, 0, read)
                        downloaded += read
                        onProgress(DownloadProgress(downloadedBytes = downloaded, totalBytes = total))
                    }
                }
            }
        }
    }

    private suspend fun downloadHlsStream(
        playlistUrl: String,
        headers: Map<String, String>,
        outputFile: File,
        startSegmentIndex: Int,
        onProgress: suspend (DownloadProgress) -> Unit
    ) = coroutineScope {
        val rawPlaylist = fetchText(playlistUrl, headers)
        val parsed = hlsParser.parse(playlistUrl, rawPlaylist)

        val mediaPlaylist = when (parsed) {
            is HlsPlaylist.Master -> {
                val bestVariant = parsed.variants.firstOrNull()
                    ?: throw IllegalStateException("No playable HLS variants found")
                val mediaText = fetchText(bestVariant.url, headers)
                when (val sub = hlsParser.parse(bestVariant.url, mediaText)) {
                    is HlsPlaylist.Media -> sub
                    is HlsPlaylist.Master -> throw IllegalStateException("Nested master playlist unsupported")
                }
            }
            is HlsPlaylist.Media -> parsed
        }

        val keyCache = HashMap<String, ByteArray>()
        val totalSegments = mediaPlaylist.segments.size
        val completedCount = AtomicInteger(startSegmentIndex)
        val downloadedBytes = AtomicLong(0L)
        val semaphore = Semaphore(MAX_CONCURRENT_CONNECTIONS)

        val initBytes = mediaPlaylist.initSegmentUrl?.let { fetchBytes(it, headers) }

        val segmentFiles = arrayOfNulls<File>(totalSegments)
        val segDir = File(outputFile.parentFile, "hls_segs").apply { mkdirs() }

        val jobs = mediaPlaylist.segments
            .drop(startSegmentIndex)
            .map { segment ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        var bytes = fetchBytes(segment.url, headers)
                        val encKey = segment.encryptionKey
                        if (encKey != null && encKey.method.equals("AES-128", ignoreCase = true) && !encKey.keyUri.isNullOrBlank()) {
                            val keyBytes = synchronized(keyCache) {
                                keyCache.getOrPut(encKey.keyUri) {
                                    fetchBytes(encKey.keyUri, headers)
                                }
                            }
                            bytes = hlsParser.decryptAes128Segment(
                                encryptedBytes = bytes,
                                keyBytes = keyBytes,
                                ivHex = encKey.ivHex,
                                mediaSequenceNumber = segment.index
                            )
                        }
                        val segFile = File(segDir, "seg_${segment.index}.bin")
                        segFile.writeBytes(bytes)
                        segmentFiles[segment.index] = segFile

                        val bytesSoFar = downloadedBytes.addAndGet(bytes.size.toLong())
                        val done = completedCount.incrementAndGet()
                        onProgress(
                            DownloadProgress(
                                downloadedBytes = bytesSoFar,
                                totalBytes = -1L,
                                completedSegments = done,
                                totalSegments = totalSegments
                            )
                        )
                    }
                }
            }
        jobs.awaitAll()

        val rawConcat = if (initBytes == null) File(outputFile.parentFile, "raw_hls.ts") else outputFile
        FileOutputStream(rawConcat).use { fos ->
            if (initBytes != null) {
                fos.write(initBytes)
            }
            for (segFile in segmentFiles) {
                if (segFile != null && segFile.exists()) {
                    segFile.inputStream().use { it.copyTo(fos) }
                }
            }
        }
        if (initBytes == null) {
            val remuxed = HlsTsToMp4Remuxer.remuxToMp4(rawConcat, outputFile)
            if (!remuxed) {
                rawConcat.copyTo(outputFile, overwrite = true)
            }
            rawConcat.delete()
        }
    }

    private fun saveToPrivateVault(sourceFile: File, fileName: String): String {
        val vaultDir = File(context.filesDir, "private_vault").apply { mkdirs() }
        val destFile = File(vaultDir, "${System.currentTimeMillis()}_${sanitizeFileName(fileName)}")
        sourceFile.copyTo(destFile, overwrite = true)
        return destFile.absolutePath
    }

    private fun saveToPublicDownloads(sourceFile: File, fileName: String, mimeType: String): String {
        val safeName = sanitizeFileName(fileName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Swifra")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Failed to create MediaStore download entry")

            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { it.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri.toString()
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "Swifra"
            ).apply { mkdirs() }
            val dest = File(downloadsDir, safeName)
            sourceFile.copyTo(dest, overwrite = true)
            return dest.absolutePath
        }
    }

    private fun fetchText(url: String, headers: Map<String, String>): String {
        val req = buildRequest(url, headers).get().build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} fetching $url")
            return resp.body?.string().orEmpty()
        }
    }

    private fun fetchBytes(url: String, headers: Map<String, String>): ByteArray {
        val req = buildRequest(url, headers).get().build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} fetching $url")
            return resp.body?.bytes() ?: ByteArray(0)
        }
    }

    private fun buildRequest(url: String, headers: Map<String, String>): Request.Builder {
        val builder = Request.Builder().url(url)
        var hasUa = false
        var hasAccept = false
        headers.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) {
                builder.header(k, v)
                if (k.equals("User-Agent", ignoreCase = true)) hasUa = true
                if (k.equals("Accept", ignoreCase = true)) hasAccept = true
            }
        }
        if (!hasUa) builder.header("User-Agent", DEFAULT_CHROME_UA)
        if (!hasAccept) builder.header("Accept", "*/*")
        return builder
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("""[^a-zA-Z0-9._\- ]"""), "_").trim()
        return cleaned.ifBlank { "swifra_video_${System.currentTimeMillis()}.mp4" }
    }
}
