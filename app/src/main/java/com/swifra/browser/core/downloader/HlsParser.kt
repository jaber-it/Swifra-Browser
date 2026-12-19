package com.swifra.browser.core.downloader

import com.swifra.browser.core.media.sniffer.DomainBlocklist
import java.net.URI
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

data class HlsVariant(
    val url: String,
    val bandwidth: Long,
    val resolution: String?,
    val qualityLabel: String
)

data class HlsEncryptionKey(
    val method: String,
    val keyUri: String?,
    val ivHex: String?
)

data class HlsSegment(
    val index: Int,
    val url: String,
    val durationSeconds: Double,
    val encryptionKey: HlsEncryptionKey? = null
)

sealed class HlsPlaylist {
    data class Master(val variants: List<HlsVariant>) : HlsPlaylist()
    data class Media(
        val initSegmentUrl: String?,
        val segments: List<HlsSegment>,
        val isFmp4: Boolean
    ) : HlsPlaylist()
}

class DrmStreamException(message: String) : IllegalStateException(message)

/**
 * RFC 8216 compliant HLS playlist parser supporting:
 * - Master playlists with quality variants (1080p / 720p / 480p / etc.)
 * - Media playlists with MPEG-TS (.ts) and fMP4 (.m4s + #EXT-X-MAP init segments)
 * - AES-128 segment decryption (explicitly rejecting DRM SAMPLE-AES streams)
 */
@Singleton
class HlsParser @Inject constructor() {

    fun parse(playlistUrl: String, content: String): HlsPlaylist {
        if (DomainBlocklist.isDrmProtected(content)) {
            throw DrmStreamException("DRM-protected HLS stream (SAMPLE-AES / Widevine) is not supported.")
        }

        val lines = content.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        return if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) {
            parseMasterPlaylist(playlistUrl, lines)
        } else {
            parseMediaPlaylist(playlistUrl, lines)
        }
    }

    private fun parseMasterPlaylist(baseUrl: String, lines: List<String>): HlsPlaylist.Master {
        val variants = mutableListOf<HlsVariant>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                val attrs = line.removePrefix("#EXT-X-STREAM-INF:")
                val bandwidth = extractAttribute(attrs, "BANDWIDTH")?.toLongOrNull() ?: 0L
                val resolution = extractAttribute(attrs, "RESOLUTION")
                val nextUrlLine = lines.drop(i + 1).firstOrNull { !it.startsWith("#") }
                if (nextUrlLine != null) {
                    val resolved = resolveUrl(baseUrl, nextUrlLine)
                    val qualityLabel = buildQualityLabel(resolution, bandwidth)
                    variants += HlsVariant(
                        url = resolved,
                        bandwidth = bandwidth,
                        resolution = resolution,
                        qualityLabel = qualityLabel
                    )
                }
            }
            i++
        }
        return HlsPlaylist.Master(variants.sortedByDescending { it.bandwidth })
    }

    private fun parseMediaPlaylist(baseUrl: String, lines: List<String>): HlsPlaylist.Media {
        var initSegmentUrl: String? = null
        var currentKey: HlsEncryptionKey? = null
        var pendingDuration = 0.0
        var segmentIndex = 0
        val segments = mutableListOf<HlsSegment>()

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-MAP:") -> {
                    val uri = extractQuotedAttribute(line, "URI")
                    if (!uri.isNullOrBlank()) {
                        initSegmentUrl = resolveUrl(baseUrl, uri)
                    }
                }

                line.startsWith("#EXT-X-KEY:") -> {
                    val method = extractAttribute(line, "METHOD").orEmpty()
                    if (method.equals("SAMPLE-AES", ignoreCase = true) ||
                        method.startsWith("SAMPLE-AES", ignoreCase = true)
                    ) {
                        throw DrmStreamException("SAMPLE-AES DRM streams cannot be downloaded.")
                    }
                    if (method.equals("NONE", ignoreCase = true) || method.isBlank()) {
                        currentKey = null
                    } else if (method.equals("AES-128", ignoreCase = true)) {
                        val keyUri = extractQuotedAttribute(line, "URI")?.let { resolveUrl(baseUrl, it) }
                        val ivHex = extractAttribute(line, "IV")
                        currentKey = HlsEncryptionKey(method = method, keyUri = keyUri, ivHex = ivHex)
                    }
                }

                line.startsWith("#EXTINF:") -> {
                    val durStr = line.removePrefix("#EXTINF:").substringBefore(",").trim()
                    pendingDuration = durStr.toDoubleOrNull() ?: 0.0
                }

                !line.startsWith("#") -> {
                    val segUrl = resolveUrl(baseUrl, line)
                    segments += HlsSegment(
                        index = segmentIndex++,
                        url = segUrl,
                        durationSeconds = pendingDuration,
                        encryptionKey = currentKey
                    )
                    pendingDuration = 0.0
                }
            }
        }

        val isFmp4 = initSegmentUrl != null ||
            segments.any { it.url.contains(".m4s", ignoreCase = true) || it.url.contains(".mp4", ignoreCase = true) }

        return HlsPlaylist.Media(
            initSegmentUrl = initSegmentUrl,
            segments = segments,
            isFmp4 = isFmp4
        )
    }

    /**
     * Decrypts an AES-128-CBC HLS segment using the 16-byte key and either the explicit
     * playlist IV or the RFC 8216 media sequence number as a big-endian 16-byte IV.
     */
    fun decryptAes128Segment(
        encryptedBytes: ByteArray,
        keyBytes: ByteArray,
        ivHex: String?,
        mediaSequenceNumber: Int
    ): ByteArray {
        val ivBytes = if (!ivHex.isNullOrBlank()) {
            hexToBytes(ivHex.removePrefix("0x").removePrefix("0X"))
        } else {
            ByteArray(16).apply {
                this[12] = ((mediaSequenceNumber ushr 24) and 0xFF).toByte()
                this[13] = ((mediaSequenceNumber ushr 16) and 0xFF).toByte()
                this[14] = ((mediaSequenceNumber ushr 8) and 0xFF).toByte()
                this[15] = (mediaSequenceNumber and 0xFF).toByte()
            }
        }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(ivBytes))
        return cipher.doFinal(encryptedBytes)
    }

    fun resolveUrl(baseUrl: String, relativeUrl: String): String {
        if (relativeUrl.startsWith("http://") || relativeUrl.startsWith("https://")) {
            return relativeUrl
        }
        return try {
            URI(baseUrl).resolve(relativeUrl).toString()
        } catch (_: Exception) {
            relativeUrl
        }
    }

    private fun extractAttribute(line: String, key: String): String? {
        val regex = Regex("""$key=([^,\s]+)""")
        return regex.find(line)?.groupValues?.getOrNull(1)?.trim('"')
    }

    private fun extractQuotedAttribute(line: String, key: String): String? {
        val regex = Regex("""$key="([^"]+)"""")
        return regex.find(line)?.groupValues?.getOrNull(1)
    }

    private fun buildQualityLabel(resolution: String?, bandwidth: Long): String {
        val height = resolution?.substringAfter("x")?.toIntOrNull()
        return when {
            height != null && height >= 2160 -> "4K (${height}p)"
            height != null -> "${height}p"
            bandwidth >= 3_500_000L -> "1080p (est.)"
            bandwidth >= 1_800_000L -> "720p (est.)"
            bandwidth >= 800_000L -> "480p (est.)"
            else -> "Auto"
        }
    }

    private fun hexToBytes(hex: String): ByteArray {
        val padded = hex.padStart(32, '0')
        return ByteArray(16) { i ->
            padded.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
