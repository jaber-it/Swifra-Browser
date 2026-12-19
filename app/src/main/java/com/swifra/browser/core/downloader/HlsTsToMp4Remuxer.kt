package com.swifra.browser.core.downloader

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/**
 * Remuxes concatenated MPEG-TS (.ts) HLS streams into a clean, universally
 * playable MP4 container using Android MediaExtractor + MediaMuxer
 * (adapted from FastDM TransportMp4).
 */
object HlsTsToMp4Remuxer {

    @Synchronized
    fun remuxToMp4(inputTs: File, outputMp4: File): Boolean {
        if (!inputTs.exists() || inputTs.length() <= 0L) return false
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            extractor.setDataSource(inputTs.absolutePath)
            val trackCount = extractor.trackCount
            if (trackCount <= 0) return false

            val writer = MediaMuxer(outputMp4.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = writer

            val trackMap = IntArray(trackCount) { -1 }
            var maxBufSize = 256 * 1024
            var addedTracks = 0

            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    trackMap[i] = writer.addTrack(format)
                    extractor.selectTrack(i)
                    addedTracks++
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBufSize = maxOf(maxBufSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                }
            }

            if (addedTracks == 0) return false

            writer.start()
            val buffer = ByteBuffer.allocateDirect(maxBufSize)
            val info = MediaCodec.BufferInfo()

            while (true) {
                val sampleTrack = extractor.sampleTrackIndex
                if (sampleTrack < 0) break
                val outTrack = trackMap[sampleTrack]
                if (outTrack < 0) {
                    extractor.advance()
                    continue
                }
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                info.flags = extractor.sampleFlags
                writer.writeSampleData(outTrack, buffer, info)
                extractor.advance()
            }

            writer.stop()
            outputMp4.exists() && outputMp4.length() > 0L
        } catch (_: Throwable) {
            runCatching { outputMp4.delete() }
            false
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }
}
