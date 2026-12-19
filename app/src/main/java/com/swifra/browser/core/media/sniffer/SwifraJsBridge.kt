package com.swifra.browser.core.media.sniffer

import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import com.swifra.browser.core.engine.DetectedMedia
import com.swifra.browser.core.engine.MediaFormat
import java.util.UUID

/**
 * Dual-layer media sniffer bridge:
 * 1. Receives DOM/JS-detected media via @JavascriptInterface.
 * 2. Inspects network requests in shouldInterceptRequest, preserving
 *    Cookie, Referer, Origin, and User-Agent headers to prevent 403 errors
 *    when handing off to UnifiedDownloadEngine.
 */
class SwifraJsBridge(
    private val defaultUserAgentProvider: () -> String,
    private val currentPageUrlProvider: () -> String,
    private val currentPageTitleProvider: () -> String,
    private val onMediaFound: (DetectedMedia) -> Unit
) {

    private val mediaUrlRegex = Regex(
        pattern = """\.(mp4|m3u8|webm|mpd)(\?.*|#.*)?$""",
        option = RegexOption.IGNORE_CASE
    )

    @JavascriptInterface
    fun onMediaDetected(
        url: String?,
        title: String?,
        mimeType: String?,
        pageUrl: String?,
        posterUrl: String?,
        durationSeconds: Double
    ) {
        if (url.isNullOrBlank()) return
        val resolvedPageUrl = pageUrl.orEmpty().ifBlank { currentPageUrlProvider() }
        if (DomainBlocklist.isBlocked(url, resolvedPageUrl)) return
        if (DomainBlocklist.isDrmProtected(url)) return

        val headers = buildAuthHeaders(url = url, pageUrl = resolvedPageUrl, requestHeaders = emptyMap())
        val format = detectFormat(url, mimeType.orEmpty())
        val media = DetectedMedia(
            id = UUID.randomUUID().toString(),
            url = url,
            title = title.orEmpty().ifBlank { currentPageTitleProvider().ifBlank { "Video" } },
            format = format,
            mimeType = mimeType.orEmpty().ifBlank { defaultMimeFor(format) },
            posterUrl = posterUrl.orEmpty(),
            durationSeconds = durationSeconds,
            headers = headers,
            pageUrl = resolvedPageUrl
        )
        onMediaFound(media)
    }

    /**
     * Network-layer sniffer called from WebViewClient.shouldInterceptRequest.
     * Captures exact Cookie, Referer, Origin, and User-Agent headers.
     */
    fun inspectInterceptedRequest(request: WebResourceRequest) {
        val url = request.url?.toString().orEmpty()
        if (url.isBlank()) return
        val pageUrl = currentPageUrlProvider()
        if (DomainBlocklist.isBlocked(url, pageUrl)) return
        if (DomainBlocklist.isDrmProtected(url)) return

        val acceptHeader = request.requestHeaders["Accept"].orEmpty()
        val isMediaUrl = mediaUrlRegex.containsMatchIn(url) ||
            acceptHeader.contains("video/", ignoreCase = true) ||
            url.contains("application/vnd.apple.mpegurl", ignoreCase = true)

        if (!isMediaUrl) return

        val headers = buildAuthHeaders(
            url = url,
            pageUrl = pageUrl,
            requestHeaders = request.requestHeaders.orEmpty()
        )
        val format = detectFormat(url, acceptHeader)
        val media = DetectedMedia(
            id = UUID.randomUUID().toString(),
            url = url,
            title = currentPageTitleProvider().ifBlank { "Video" },
            format = format,
            mimeType = defaultMimeFor(format),
            headers = headers,
            pageUrl = pageUrl
        )
        onMediaFound(media)
    }

    private fun buildAuthHeaders(
        url: String,
        pageUrl: String,
        requestHeaders: Map<String, String>
    ): Map<String, String> {
        val result = linkedMapOf<String, String>()

        val userAgent = requestHeaders["User-Agent"]
            ?: requestHeaders["user-agent"]
            ?: defaultUserAgentProvider()
        if (userAgent.isNotBlank()) result["User-Agent"] = userAgent

        val referer = requestHeaders["Referer"]
            ?: requestHeaders["referer"]
            ?: pageUrl
        if (referer.isNotBlank()) result["Referer"] = referer

        val origin = requestHeaders["Origin"] ?: requestHeaders["origin"]
        if (!origin.isNullOrBlank()) result["Origin"] = origin

        val cookie = try {
            CookieManager.getInstance().getCookie(url)
                ?: CookieManager.getInstance().getCookie(pageUrl)
        } catch (_: Exception) {
            null
        }
        if (!cookie.isNullOrBlank()) {
            result["Cookie"] = cookie
        }

        return result
    }

    private fun detectFormat(url: String, mime: String): MediaFormat {
        val lowerUrl = url.lowercase()
        val lowerMime = mime.lowercase()
        return when {
            lowerUrl.contains(".m3u8") || lowerMime.contains("mpegurl") -> MediaFormat.HLS
            lowerUrl.contains(".mpd") || lowerMime.contains("dash+xml") -> MediaFormat.DASH
            lowerUrl.contains(".webm") || lowerMime.contains("webm") -> MediaFormat.WEBM
            lowerUrl.contains(".mp4") || lowerMime.contains("mp4") -> MediaFormat.MP4
            else -> MediaFormat.UNKNOWN
        }
    }

    private fun defaultMimeFor(format: MediaFormat): String = when (format) {
        MediaFormat.MP4 -> "video/mp4"
        MediaFormat.WEBM -> "video/webm"
        MediaFormat.HLS -> "application/vnd.apple.mpegurl"
        MediaFormat.DASH -> "application/dash+xml"
        MediaFormat.UNKNOWN -> "video/mp4"
    }
}
