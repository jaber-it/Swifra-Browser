package com.swifra.browser.core.engine

import android.content.Context
import android.view.View
import kotlinx.coroutines.flow.StateFlow

enum class MediaFormat(val label: String, val extension: String) {
    MP4("MP4", "mp4"),
    WEBM("WEBM", "webm"),
    HLS("HLS (m3u8)", "mp4"),
    DASH("DASH (mpd)", "mp4"),
    UNKNOWN("Video", "mp4")
}

data class DetectedMedia(
    val id: String,
    val url: String,
    val title: String,
    val format: MediaFormat,
    val mimeType: String = "video/mp4",
    val qualityLabel: String = "Auto",
    val fileSizeBytes: Long = -1L,
    val posterUrl: String = "",
    val durationSeconds: Double = -1.0,
    val headers: Map<String, String> = emptyMap(),
    val pageUrl: String = "",
    val detectedAtMs: Long = System.currentTimeMillis()
)

data class TabInfo(
    val id: String,
    val title: String = "New Tab",
    val url: String = "about:blank",
    val isIncognito: Boolean = false,
    val isActive: Boolean = false,
    val lastAccessedAt: Long = System.currentTimeMillis()
)

data class BrowserState(
    val currentUrl: String = "about:blank",
    val title: String = "Swifra",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isForceDarkEnabled: Boolean = true,
    val isReaderModeActive: Boolean = false,
    val isIncognito: Boolean = false,
    val blockedAdsCount: Int = 0,
    val errorMessage: String? = null,
    val isOffline: Boolean = false,
    val findInPageActiveMatch: Int = 0,
    val findInPageTotalMatches: Int = 0
)

/**
 * Clean abstraction over the underlying browser rendering engine.
 * Enables swapping Android WebView for GeckoView in future releases without
 * touching the feature/ UI layer.
 */
interface BrowserEngine {
    val state: StateFlow<BrowserState>
    val detectedMedia: StateFlow<List<DetectedMedia>>

    fun createView(context: Context): View
    fun loadUrl(url: String)
    fun reload()
    fun stopLoading()
    fun goBack(): Boolean
    fun goForward(): Boolean

    fun setDesktopMode(enabled: Boolean)
    fun setForceDarkMode(enabled: Boolean)
    fun setAdBlockEnabled(enabled: Boolean)
    fun setIncognitoMode(enabled: Boolean)
    fun toggleReaderMode()

    fun findInPage(query: String)
    fun findNext(forward: Boolean)
    fun clearFindInPage()

    fun exportToPdf(context: Context, jobName: String)
    fun clearDetectedMedia()
    fun clearSessionData()
    fun destroy()
}
