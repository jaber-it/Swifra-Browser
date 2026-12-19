package com.swifra.browser.core.media.sniffer

import android.net.Uri

/**
 * Strict Google Play Store policy-compliant blocklist for video sniffing and downloading.
 * Blocks YouTube domains and DRM-protected streams (Widevine, FairPlay, PlayReady, SAMPLE-AES),
 * while allowing all other non-DRM websites.
 */
object DomainBlocklist {

    private val blockedDownloadDomains: Set<String> = hashSetOf(
        "youtube.com",
        "youtu.be",
        "m.youtube.com",
        "music.youtube.com",
        "youtube-nocookie.com",
        "googlevideo.com"
    )

    private val drmMarkers: List<String> = listOf(
        "SAMPLE-AES",
        "SAMPLE-AES-CTR",
        "SAMPLE-AES-CENC",
        "com.widevine.alpha",
        "edef8ba9-79d6-4ace-a3c8-27dcd51d21ed", // Widevine UUID
        "com.apple.fps",
        "skd://",
        "com.microsoft.playready",
        "9a04f079-9840-4286-ab92-e65be0885f95", // PlayReady UUID
        "urn:mpeg:dash:mp4protection:2011"
    )

    /**
     * Returns true if the given media URL or its originating page URL belongs to a
     * restricted domain (e.g., YouTube) where downloading is strictly prohibited.
     */
    fun isBlockedDomain(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val host = try {
            Uri.parse(url.trim().lowercase()).host.orEmpty()
        } catch (_: Exception) {
            return false
        }
        if (host.isEmpty()) return false
        if (host in blockedDownloadDomains) return true

        var dotIndex = host.indexOf('.')
        while (dotIndex != -1 && dotIndex < host.length - 1) {
            val parent = host.substring(dotIndex + 1)
            if (parent in blockedDownloadDomains) return true
            dotIndex = host.indexOf('.', dotIndex + 1)
        }
        return false
    }

    /**
     * Returns true if either the media URL or the hosting page URL is blocked.
     */
    fun isBlocked(mediaUrl: String?, pageUrl: String?): Boolean {
        return isBlockedDomain(mediaUrl) || isBlockedDomain(pageUrl)
    }

    /**
     * Inspects an HLS/DASH manifest body or URL for DRM flags (SAMPLE-AES, Widevine, etc.).
     */
    fun isDrmProtected(manifestContentOrUrl: String?): Boolean {
        if (manifestContentOrUrl.isNullOrBlank()) return false
        return drmMarkers.any { marker ->
            manifestContentOrUrl.contains(marker, ignoreCase = true)
        }
    }
}
