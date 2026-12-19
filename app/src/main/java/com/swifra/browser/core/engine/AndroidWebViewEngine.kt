package com.swifra.browser.core.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.swifra.browser.core.adblock.AdBlockEngine
import com.swifra.browser.core.media.sniffer.SwifraJsBridge
import com.swifra.browser.core.media.sniffer.VideoSnifferScript
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * Production Android WebView implementation of [BrowserEngine].
 * Features:
 * - EasyList AdBlock + Popup Blocker
 * - Dual-layer Play-Store-safe Video Sniffer (JS + shouldInterceptRequest)
 * - Desktop Mode UA switching
 * - Force AMOLED Dark Mode via AndroidX WebSettingsCompat
 * - Reader Mode JS injection
 * - Find in Page
 * - PDF Print/Export via Android PrintManager
 */
class AndroidWebViewEngine @Inject constructor(
    private val adBlockEngine: AdBlockEngine
) : BrowserEngine {

    private val _state = MutableStateFlow(BrowserState())
    override val state: StateFlow<BrowserState> = _state.asStateFlow()

    private val _detectedMedia = MutableStateFlow<List<DetectedMedia>>(emptyList())
    override val detectedMedia: StateFlow<List<DetectedMedia>> = _detectedMedia.asStateFlow()

    private var webView: WebView? = null
    private var defaultUserAgent: String = ""

    private val jsBridge = SwifraJsBridge(
        defaultUserAgentProvider = { webView?.settings?.userAgentString ?: defaultUserAgent },
        currentPageUrlProvider = { _state.value.currentUrl },
        currentPageTitleProvider = { _state.value.title },
        onMediaFound = { media -> addDetectedMedia(media) }
    )

    @SuppressLint("SetJavaScriptEnabled")
    override fun createView(context: Context): View {
        webView?.let { return it }

        val wv = WebView(context).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                loadWithOverviewMode = true
                useWideViewPort = true
                builtInZoomControls = true
                displayZoomControls = false
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                setSupportMultipleWindows(false)
                defaultUserAgent = userAgentString
            }

            addJavascriptInterface(jsBridge, VideoSnifferScript.JS_BRIDGE_NAME)

            setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
                _state.update {
                    it.copy(
                        findInPageActiveMatch = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0,
                        findInPageTotalMatches = numberOfMatches
                    )
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val targetUrl = request?.url?.toString().orEmpty()
                    if (adBlockEngine.isPopupBlocked(targetUrl)) {
                        _state.update { it.copy(blockedAdsCount = adBlockEngine.getBlockedCount()) }
                        return true
                    }
                    return false
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    if (request == null) return null
                    val url = request.url?.toString().orEmpty()

                    if (adBlockEngine.shouldBlock(url)) {
                        _state.update { it.copy(blockedAdsCount = adBlockEngine.getBlockedCount()) }
                        return adBlockEngine.createEmptyResponse()
                    }

                    jsBridge.inspectInterceptedRequest(request)
                    return super.shouldInterceptRequest(view, request)
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    val safeUrl = url.orEmpty()
                    _detectedMedia.value = emptyList()
                    _state.update {
                        it.copy(
                            currentUrl = safeUrl,
                            isLoading = true,
                            progress = 10,
                            isSecure = safeUrl.startsWith("https://"),
                            isReaderModeActive = false,
                            errorMessage = null,
                            isOffline = false,
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false
                        )
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    val safeUrl = url.orEmpty()
                    _state.update {
                        it.copy(
                            currentUrl = safeUrl,
                            title = view?.title.orEmpty().ifBlank { safeUrl },
                            isLoading = false,
                            progress = 100,
                            isSecure = safeUrl.startsWith("https://"),
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false
                        )
                    }
                    view?.evaluateJavascript(VideoSnifferScript.VIDEO_SNIFFER_JS, null)
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        val isOfflineError = error?.errorCode == ERROR_HOST_LOOKUP ||
                            error?.errorCode == ERROR_CONNECT ||
                            error?.errorCode == ERROR_TIMEOUT
                        _state.update {
                            it.copy(
                                isLoading = false,
                                isOffline = isOfflineError,
                                errorMessage = error?.description?.toString() ?: "Page failed to load"
                            )
                        }
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    _state.update {
                        it.copy(
                            progress = newProgress,
                            isLoading = newProgress in 1..99
                        )
                    }
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) {
                        _state.update { it.copy(title = title) }
                    }
                }
            }
        }

        webView = wv
        applyForceDark(_state.value.isForceDarkEnabled)
        return wv
    }

    override fun loadUrl(url: String) {
        val normalized = normalizeUrl(url)
        webView?.loadUrl(normalized)
    }

    override fun reload() {
        webView?.reload()
    }

    override fun stopLoading() {
        webView?.stopLoading()
        _state.update { it.copy(isLoading = false) }
    }

    override fun goBack(): Boolean {
        val wv = webView ?: return false
        if (wv.canGoBack()) {
            wv.goBack()
            return true
        }
        return false
    }

    override fun goForward(): Boolean {
        val wv = webView ?: return false
        if (wv.canGoForward()) {
            wv.goForward()
            return true
        }
        return false
    }

    override fun setDesktopMode(enabled: Boolean) {
        _state.update { it.copy(isDesktopMode = enabled) }
        webView?.settings?.apply {
            userAgentString = if (enabled) DESKTOP_USER_AGENT else defaultUserAgent
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        webView?.reload()
    }

    override fun setForceDarkMode(enabled: Boolean) {
        _state.update { it.copy(isForceDarkEnabled = enabled) }
        applyForceDark(enabled)
    }

    override fun setAdBlockEnabled(enabled: Boolean) {
        adBlockEngine.isEnabled = enabled
    }

    override fun setIncognitoMode(enabled: Boolean) {
        _state.update { it.copy(isIncognito = enabled) }
        val wv = webView ?: return
        wv.settings.cacheMode = if (enabled) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        CookieManager.getInstance().setAcceptCookie(!enabled)
        if (enabled) {
            clearSessionData()
        }
    }

    override fun toggleReaderMode() {
        val next = !_state.value.isReaderModeActive
        _state.update { it.copy(isReaderModeActive = next) }
        webView?.evaluateJavascript(VideoSnifferScript.READER_MODE_JS, null)
    }

    override fun findInPage(query: String) {
        if (query.isBlank()) {
            clearFindInPage()
        } else {
            webView?.findAllAsync(query)
        }
    }

    override fun findNext(forward: Boolean) {
        webView?.findNext(forward)
    }

    override fun clearFindInPage() {
        webView?.clearMatches()
        _state.update { it.copy(findInPageActiveMatch = 0, findInPageTotalMatches = 0) }
    }

    override fun exportToPdf(context: Context, jobName: String) {
        val wv = webView ?: return
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = wv.createPrintDocumentAdapter(jobName)
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    override fun clearDetectedMedia() {
        _detectedMedia.value = emptyList()
    }

    override fun clearSessionData() {
        webView?.clearCache(true)
        webView?.clearHistory()
        webView?.clearFormData()
        WebStorage.getInstance().deleteAllData()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
    }

    override fun destroy() {
        webView?.apply {
            stopLoading()
            removeJavascriptInterface(VideoSnifferScript.JS_BRIDGE_NAME)
            destroy()
        }
        webView = null
    }

    private fun applyForceDark(enabled: Boolean) {
        val settings = webView?.settings ?: return
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, enabled)
        } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            @Suppress("DEPRECATION")
            WebSettingsCompat.setForceDark(
                settings,
                if (enabled) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF
            )
        }
    }

    private fun addDetectedMedia(media: DetectedMedia) {
        _detectedMedia.update { current ->
            if (current.any { it.url == media.url }) current else current + media
        }
    }

    private fun normalizeUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return "about:blank"
        return when {
            trimmed.startsWith("http://") ||
                trimmed.startsWith("https://") ||
                trimmed.startsWith("about:") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${android.net.Uri.encode(trimmed)}"
        }
    }

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"
    }
}
