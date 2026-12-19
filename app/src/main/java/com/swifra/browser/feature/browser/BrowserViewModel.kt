package com.swifra.browser.feature.browser

import android.content.Context
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.URLUtil
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.swifra.browser.core.crypto.EncryptedPayload
import com.swifra.browser.core.crypto.SyncCryptoManager
import com.swifra.browser.core.data.AddressDao
import com.swifra.browser.core.data.AddressEntity
import com.swifra.browser.core.data.BookmarkDao
import com.swifra.browser.core.data.BookmarkEntity
import com.swifra.browser.core.data.HistoryDao
import com.swifra.browser.core.data.HistoryEntity
import com.swifra.browser.core.data.PasswordDao
import com.swifra.browser.core.data.PasswordEntity
import com.swifra.browser.core.data.UserPreferencesRepository
import com.swifra.browser.core.downloader.HlsParser
import com.swifra.browser.core.downloader.UnifiedDownloadEngine
import com.swifra.browser.core.firebase.FirebaseSyncManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Represents the 6 canonical UI states for Swifra Browser surfaces.
 */
enum class PageLoadState {
    IDLE,       // Empty / Home Speed Dial
    LOADING,    // Actively loading page
    PARTIAL,    // Partial content / slow connection
    SUCCESS,    // Page loaded successfully
    ERROR,      // HTTP / SSL / render error
    OFFLINE     // No network connectivity
}

data class BrowserTabUi(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Tab",
    val url: String = "",
    val isIncognito: Boolean = false,
    val isHome: Boolean = true,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val lastUpdatedMs: Long = System.currentTimeMillis()
)

data class DetectedVideoUi(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val mimeType: String = "video/mp4",
    val isHls: Boolean = false,
    val qualities: List<VideoQualityOption> = listOf(
        VideoQualityOption("1080p Full HD", "1920x1080", "48.2 MB"),
        VideoQualityOption("720p HD", "1280x720", "24.6 MB"),
        VideoQualityOption("480p SD", "854x480", "12.1 MB")
    ),
    val durationLabel: String = "03:42",
    val posterUrl: String = "",
    val fileSizeLabel: String = "",
    val pageReferer: String = "",
    val headers: Map<String, String> = emptyMap()
)

data class VideoQualityOption(
    val label: String,
    val resolution: String,
    val estimatedSize: String,
    val streamUrl: String = ""
)

enum class DownloadDestination {
    PUBLIC_DOWNLOADS,
    PRIVATE_VAULT
}

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELED
}

data class DownloadTaskUi(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val sourceUrl: String,
    val qualityLabel: String,
    val destination: DownloadDestination,
    val status: DownloadStatus = DownloadStatus.DOWNLOADING,
    val progress: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 25_000_000L,
    val speedLabel: String = "3.4 MB/s",
    val localPath: String = "",
    val errorMessage: String? = null,
    val mimeType: String = "video/mp4",
    val sourcePageUrl: String = "",
    val thumbnailUrl: String = "",
    val headers: Map<String, String> = emptyMap()
)

data class SpeedDialItem(
    val id: String,
    val title: String,
    val url: String,
    val badgeLetter: String,
    val badgeColorHex: Long
)

data class SyncSettingsUi(
    val isSignedIn: Boolean = false,
    val userEmail: String? = null,
    val displayName: String? = null,
    val hasPassphraseConfigured: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncedLabel: String = "Never synced",
    val syncBookmarks: Boolean = true,
    val syncHistory: Boolean = true,
    val syncTabs: Boolean = true,
    val syncSettings: Boolean = true,
    val syncPasswords: Boolean = false,
    val errorMessage: String? = null
)

data class BrowserUiState(
    val tabs: List<BrowserTabUi> = listOf(BrowserTabUi()),
    val activeTabIndex: Int = 0,
    val recentlyClosedTab: BrowserTabUi? = null,
    val pageLoadState: PageLoadState = PageLoadState.IDLE,
    val pageErrorMessage: String? = null,
    val isOffline: Boolean = false,
    val detectedVideos: List<DetectedVideoUi> = emptyList(),
    val adBlockEnabled: Boolean = true,
    val blockedAdsCount: Int = 0,
    val readerModeEnabled: Boolean = false,
    val desktopModeEnabled: Boolean = false,
    val amoledDarkEnabled: Boolean = true,
    val isFindInPageActive: Boolean = false,
    val findInPageQuery: String = "",
    val speedDialItems: List<SpeedDialItem> = defaultSpeedDial(),
    val downloads: List<DownloadTaskUi> = emptyList(),
    val vaultVideos: List<DownloadTaskUi> = emptyList(),
    val syncSettings: SyncSettingsUi = SyncSettingsUi(),
    val statusBannerMessage: String? = null
) {
    val activeTab: BrowserTabUi
        get() = tabs.getOrElse(activeTabIndex) { tabs.first() }

    val normalTabs: List<BrowserTabUi>
        get() = tabs.filter { !it.isIncognito }

    val incognitoTabs: List<BrowserTabUi>
        get() = tabs.filter { it.isIncognito }

    val hasDetectedVideos: Boolean
        get() = detectedVideos.isNotEmpty()
}

private fun defaultSpeedDial(): List<SpeedDialItem> = listOf(
    SpeedDialItem("sd_1", "Google", "https://www.google.com", "G", 0xFF4285F4),
    SpeedDialItem("sd_2", "Wikipedia", "https://en.wikipedia.org", "W", 0xFF3366CC),
    SpeedDialItem("sd_3", "GitHub", "https://github.com", "G", 0xFF6366F1),
    SpeedDialItem("sd_4", "MDN Docs", "https://developer.mozilla.org", "M", 0xFF0EA5E9),
    SpeedDialItem("sd_5", "News", "https://news.ycombinator.com", "N", 0xFFF59E0B),
    SpeedDialItem("sd_6", "Archive", "https://archive.org", "A", 0xFF10B981),
    SpeedDialItem("sd_7", "Vimeo", "https://vimeo.com", "V", 0xFF22D3EE),
    SpeedDialItem("sd_8", "Weather", "https://wttr.in", "T", 0xFF8B5CF6)
)

@HiltViewModel
class BrowserViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val bookmarkDao: BookmarkDao,
    private val historyDao: HistoryDao,
    private val passwordDao: PasswordDao,
    private val addressDao: AddressDao,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val syncCryptoManager: SyncCryptoManager,
    private val firebaseSyncManager: FirebaseSyncManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    val bookmarks: StateFlow<List<BookmarkEntity>> = bookmarkDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history: StateFlow<List<HistoryEntity>> = historyDao.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val passwords: StateFlow<List<PasswordEntity>> = passwordDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val addresses: StateFlow<List<AddressEntity>> = addressDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var lastRecordedHistoryUrl: String = ""

    init {
        viewModelScope.launch(Dispatchers.IO) {
            restoreSavedTabs()
            firebaseSyncManager.fetchRemoteConfig()
            val fbEmail = firebaseSyncManager.currentEmail()
            val unlocked = syncCryptoManager.unlockFromLocalKeystore()
            if (unlocked || !fbEmail.isNullOrBlank()) {
                _uiState.update { state ->
                    state.copy(
                        syncSettings = state.syncSettings.copy(
                            isSignedIn = !fbEmail.isNullOrBlank() || state.syncSettings.isSignedIn,
                            userEmail = fbEmail ?: state.syncSettings.userEmail,
                            hasPassphraseConfigured = unlocked || state.syncSettings.hasPassphraseConfigured
                        )
                    )
                }
            }
        }
    }

    private suspend fun restoreSavedTabs() {
        val raw = userPreferencesRepository.getSavedTabsJson() ?: return
        try {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("tabs") ?: return
            if (arr.length() == 0) return
            val restored = mutableListOf<BrowserTabUi>()
            var activeIdx = 0
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val url = obj.optString("url", "")
                val isHome = url.isBlank()
                if (obj.optBoolean("isActive", false)) activeIdx = i
                restored += BrowserTabUi(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    title = obj.optString("title", if (isHome) "New Tab" else url),
                    url = url,
                    isIncognito = false,
                    isHome = isHome,
                    progress = if (isHome) 0 else 100
                )
            }
            if (restored.isNotEmpty()) {
                val safeActive = activeIdx.coerceIn(0, restored.lastIndex)
                val activeTab = restored[safeActive]
                _uiState.update { state ->
                    state.copy(
                        tabs = restored,
                        activeTabIndex = safeActive,
                        pageLoadState = if (activeTab.isHome) PageLoadState.IDLE else PageLoadState.LOADING
                    )
                }
            }
        } catch (_: Exception) {
            // Ignore malformed saved session
        }
    }

    private fun persistOpenTabs() {
        val state = _uiState.value
        val activeId = state.activeTab.id
        val normalTabs = state.tabs.filter { !it.isIncognito }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val arr = JSONArray()
                normalTabs.forEach { tab ->
                    arr.put(
                        JSONObject().apply {
                            put("id", tab.id)
                            put("title", tab.title)
                            put("url", tab.url)
                            put("isActive", tab.id == activeId)
                        }
                    )
                }
                val root = JSONObject().put("tabs", arr)
                userPreferencesRepository.saveTabsJson(root.toString())
            } catch (_: Exception) {
            }
        }
    }

    private val activeDownloadJobs = mutableMapOf<String, Job>()
    private val downloadSemaphore = Semaphore(3)
    private var downloadEngine: UnifiedDownloadEngine? = null
    private val headClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private fun getOrCreateDownloadEngine(context: Context): UnifiedDownloadEngine {
        return downloadEngine ?: UnifiedDownloadEngine(
            context = context.applicationContext,
            okHttpClient = OkHttpClient.Builder()
                .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build(),
            hlsParser = HlsParser()
        ).also { downloadEngine = it }
    }

    fun navigateTo(input: String) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        val formattedUrl = formatUrlOrSearch(trimmed)

        _uiState.update { state ->
            val updatedTabs = state.tabs.toMutableList()
            val current = state.activeTab.copy(
                url = formattedUrl,
                title = formattedUrl.removePrefix("https://").removePrefix("http://").substringBefore("/"),
                isHome = false,
                progress = 15,
                lastUpdatedMs = System.currentTimeMillis()
            )
            updatedTabs[state.activeTabIndex] = current
            state.copy(
                tabs = updatedTabs,
                pageLoadState = if (state.isOffline) PageLoadState.OFFLINE else PageLoadState.LOADING,
                pageErrorMessage = null,
                detectedVideos = emptyList()
            )
        }
        persistOpenTabs()
    }

    fun onPageProgressChanged(progress: Int) {
        _uiState.update { state ->
            val updatedTabs = state.tabs.toMutableList()
            val active = state.activeTab.copy(progress = progress.coerceIn(0, 100))
            updatedTabs[state.activeTabIndex] = active
            val nextLoadState = when {
                state.isOffline -> PageLoadState.OFFLINE
                progress >= 100 -> PageLoadState.SUCCESS
                progress in 40..99 -> PageLoadState.PARTIAL
                else -> PageLoadState.LOADING
            }
            state.copy(tabs = updatedTabs, pageLoadState = nextLoadState)
        }
    }

    fun onPageMetadataUpdated(
        title: String?,
        url: String?,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        _uiState.update { state ->
            val updatedTabs = state.tabs.toMutableList()
            val active = state.activeTab.copy(
                title = title?.takeIf { it.isNotBlank() } ?: state.activeTab.title,
                url = url?.takeIf { it.isNotBlank() } ?: state.activeTab.url,
                canGoBack = canGoBack,
                canGoForward = canGoForward
            )
            updatedTabs[state.activeTabIndex] = active
            state.copy(tabs = updatedTabs)
        }
        val activeTab = _uiState.value.activeTab
        val resolvedUrl = url?.takeIf { it.isNotBlank() } ?: activeTab.url
        if (!activeTab.isIncognito && resolvedUrl.startsWith("http") && resolvedUrl != lastRecordedHistoryUrl) {
            lastRecordedHistoryUrl = resolvedUrl
            viewModelScope.launch(Dispatchers.IO) {
                historyDao.insert(
                    HistoryEntity(
                        title = title?.takeIf { it.isNotBlank() } ?: resolvedUrl,
                        url = resolvedUrl
                    )
                )
            }
        }
        persistOpenTabs()
    }

    fun onPageError(message: String, isOfflineError: Boolean = false) {
        _uiState.update { state ->
            state.copy(
                pageLoadState = if (isOfflineError) PageLoadState.OFFLINE else PageLoadState.ERROR,
                pageErrorMessage = message,
                isOffline = isOfflineError
            )
        }
    }

    fun setOfflineState(offline: Boolean) {
        _uiState.update { state ->
            state.copy(
                isOffline = offline,
                pageLoadState = if (offline) PageLoadState.OFFLINE else {
                    if (state.activeTab.isHome) PageLoadState.IDLE else PageLoadState.SUCCESS
                }
            )
        }
    }

    fun goHome() {
        _uiState.update { state ->
            val updatedTabs = state.tabs.toMutableList()
            updatedTabs[state.activeTabIndex] = state.activeTab.copy(
                title = if (state.activeTab.isIncognito) "Incognito" else "New Tab",
                url = "",
                isHome = true,
                progress = 0
            )
            state.copy(
                tabs = updatedTabs,
                pageLoadState = PageLoadState.IDLE,
                pageErrorMessage = null,
                detectedVideos = emptyList(),
                isFindInPageActive = false
            )
        }
        persistOpenTabs()
    }

    fun addNewTab(incognito: Boolean = false, initialUrl: String? = null) {
        val newTab = BrowserTabUi(
            title = if (incognito) "Incognito" else "New Tab",
            url = initialUrl.orEmpty(),
            isIncognito = incognito,
            isHome = initialUrl.isNullOrBlank()
        )
        _uiState.update { state ->
            val updated = state.tabs + newTab
            state.copy(
                tabs = updated,
                activeTabIndex = updated.lastIndex,
                pageLoadState = if (newTab.isHome) PageLoadState.IDLE else PageLoadState.LOADING,
                detectedVideos = emptyList()
            )
        }
        persistOpenTabs()
    }

    fun selectTab(tabId: String) {
        _uiState.update { state ->
            val idx = state.tabs.indexOfFirst { it.id == tabId }
            if (idx == -1) state else {
                val target = state.tabs[idx]
                state.copy(
                    activeTabIndex = idx,
                    pageLoadState = if (target.isHome) PageLoadState.IDLE else PageLoadState.SUCCESS,
                    detectedVideos = emptyList()
                )
            }
        }
        persistOpenTabs()
    }

    fun switchTabByDelta(delta: Int) {
        _uiState.update { state ->
            if (state.tabs.size <= 1) return@update state
            val nextIdx = (state.activeTabIndex + delta).coerceIn(0, state.tabs.lastIndex)
            if (nextIdx == state.activeTabIndex) return@update state
            val target = state.tabs[nextIdx]
            state.copy(
                activeTabIndex = nextIdx,
                pageLoadState = if (target.isHome) PageLoadState.IDLE else PageLoadState.SUCCESS
            )
        }
        persistOpenTabs()
    }

    fun closeTab(tabId: String) {
        _uiState.update { state ->
            val idx = state.tabs.indexOfFirst { it.id == tabId }
            if (idx == -1) return@update state
            val closed = state.tabs[idx]
            val remaining = state.tabs.toMutableList().apply { removeAt(idx) }
            if (remaining.isEmpty()) {
                val fresh = BrowserTabUi(isIncognito = closed.isIncognito)
                state.copy(
                    tabs = listOf(fresh),
                    activeTabIndex = 0,
                    recentlyClosedTab = closed,
                    pageLoadState = PageLoadState.IDLE,
                    detectedVideos = emptyList()
                )
            } else {
                val newActive = state.activeTabIndex.coerceAtMost(remaining.lastIndex)
                state.copy(
                    tabs = remaining,
                    activeTabIndex = newActive,
                    recentlyClosedTab = closed,
                    pageLoadState = if (remaining[newActive].isHome) PageLoadState.IDLE else PageLoadState.SUCCESS
                )
            }
        }
        persistOpenTabs()
    }

    fun undoCloseTab() {
        _uiState.update { state ->
            val tabToRestore = state.recentlyClosedTab ?: return@update state
            val updated = state.tabs + tabToRestore
            state.copy(
                tabs = updated,
                activeTabIndex = updated.lastIndex,
                recentlyClosedTab = null,
                pageLoadState = if (tabToRestore.isHome) PageLoadState.IDLE else PageLoadState.SUCCESS
            )
        }
        persistOpenTabs()
    }

    fun clearDetectedVideos() {
        _uiState.update { it.copy(detectedVideos = emptyList()) }
    }

    fun onVideoDetected(video: DetectedVideoUi) {
        var added = false
        _uiState.update { state ->
            if (state.detectedVideos.any { it.url == video.url }) state
            else {
                added = true
                state.copy(detectedVideos = state.detectedVideos + video)
            }
        }
        if (added && video.fileSizeLabel.isBlank() && !video.isHls && video.url.startsWith("http")) {
            viewModelScope.launch(Dispatchers.IO) {
                val sizeBytes = fetchRemoteContentLength(video.url, video.headers)
                if (sizeBytes > 0L) {
                    val formatted = formatByteSize(sizeBytes)
                    _uiState.update { state ->
                        state.copy(
                            detectedVideos = state.detectedVideos.map { item ->
                                if (item.url == video.url) item.copy(fileSizeLabel = formatted) else item
                            }
                        )
                    }
                }
            }
        }
    }

    private fun fetchRemoteContentLength(url: String, headers: Map<String, String>): Long {
        return try {
            val reqBuilder = Request.Builder().url(url).head()
            headers.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) reqBuilder.header(k, v) }
            headClient.newCall(reqBuilder.build()).execute().use { resp ->
                resp.header("Content-Length")?.toLongOrNull() ?: -1L
            }
        } catch (_: Exception) {
            -1L
        }
    }

    private fun formatByteSize(bytes: Long): String = when {
        bytes >= 1_073_741_824L -> String.format("%.2f GB", bytes / 1_073_741_824.0)
        bytes >= 1_048_576L -> String.format("%.1f MB", bytes / 1_048_576.0)
        bytes >= 1024L -> String.format("%.0f KB", bytes / 1024.0)
        bytes > 0L -> "$bytes B"
        else -> ""
    }

    fun incrementBlockedAds(count: Int = 1) {
        _uiState.update { it.copy(blockedAdsCount = it.blockedAdsCount + count) }
    }

    fun toggleAdBlock() {
        _uiState.update { it.copy(adBlockEnabled = !it.adBlockEnabled) }
    }

    fun toggleReaderMode() {
        _uiState.update { it.copy(readerModeEnabled = !it.readerModeEnabled) }
    }

    fun toggleDesktopMode() {
        _uiState.update { it.copy(desktopModeEnabled = !it.desktopModeEnabled) }
    }

    fun toggleAmoledDark() {
        _uiState.update { it.copy(amoledDarkEnabled = !it.amoledDarkEnabled) }
    }

    fun toggleFindInPage(active: Boolean) {
        _uiState.update {
            it.copy(
                isFindInPageActive = active,
                findInPageQuery = if (active) it.findInPageQuery else ""
            )
        }
    }

    fun updateFindInPageQuery(query: String) {
        _uiState.update { it.copy(findInPageQuery = query) }
    }

    fun isDuplicateDownload(sourceUrl: String, fileName: String = ""): Boolean {
        return _uiState.value.downloads.any { existing ->
            existing.sourceUrl == sourceUrl ||
                (fileName.isNotBlank() && existing.fileName.equals(fileName, ignoreCase = true))
        }
    }

    fun startVideoDownload(
        context: Context,
        video: DetectedVideoUi,
        quality: VideoQualityOption,
        destination: DownloadDestination
    ) {
        val sanitizedTitle = video.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(48).ifBlank { "swifra_video" }
        val ext = if (video.isHls) "mp4" else video.mimeType.substringAfter("/", "mp4").substringBefore(";")
        val fileName = "${sanitizedTitle}_${quality.label.substringBefore(" ")}.$ext"
        val sourceUrl = quality.streamUrl.ifBlank { video.url }
        val mimeType = if (video.isHls) "video/mp4" else video.mimeType.ifBlank { "video/mp4" }
        val referer = video.pageReferer.ifBlank { _uiState.value.activeTab.url }
        val enrichedHeaders = buildBrowserDownloadHeaders(sourceUrl, referer, video.headers)

        enqueueRealDownload(
            context = context,
            fileName = fileName,
            sourceUrl = sourceUrl,
            mimeType = mimeType,
            qualityLabel = quality.label,
            destination = destination,
            headers = enrichedHeaders,
            knownContentLength = -1L,
            sourcePageUrl = referer,
            thumbnailUrl = video.posterUrl
        )
    }

    fun startDirectFileDownload(
        context: Context,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
        refererUrl: String? = null,
        thumbnailUrl: String = ""
    ) {
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
        val guessedName = URLUtil.guessFileName(url, contentDisposition, resolvedMime)
            .ifBlank { "swifra_download_${System.currentTimeMillis()}" }
        val resolvedReferer = refererUrl?.takeIf { it.isNotBlank() } ?: _uiState.value.activeTab.url
        val baseHeaders = buildMap {
            if (!userAgent.isNullOrBlank()) put("User-Agent", userAgent)
        }
        val enrichedHeaders = buildBrowserDownloadHeaders(url, resolvedReferer, baseHeaders)
        enqueueRealDownload(
            context = context,
            fileName = guessedName,
            sourceUrl = url,
            mimeType = resolvedMime,
            qualityLabel = "Direct",
            destination = DownloadDestination.PUBLIC_DOWNLOADS,
            headers = enrichedHeaders,
            knownContentLength = contentLength,
            sourcePageUrl = resolvedReferer,
            thumbnailUrl = thumbnailUrl
        )
    }

    private fun buildBrowserDownloadHeaders(
        url: String,
        referer: String,
        existing: Map<String, String>
    ): Map<String, String> {
        val result = linkedMapOf<String, String>()
        result.putAll(existing)
        if (!result.keys.any { it.equals("User-Agent", ignoreCase = true) }) {
            result["User-Agent"] =
                "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
        }
        if (!result.keys.any { it.equals("Accept", ignoreCase = true) }) {
            result["Accept"] = "*/*"
        }
        if (referer.startsWith("http") && !result.keys.any { it.equals("Referer", ignoreCase = true) }) {
            result["Referer"] = referer
            val origin = try {
                val uri = java.net.URI(referer)
                if (uri.scheme != null && uri.host != null) "${uri.scheme}://${uri.host}" else ""
            } catch (_: Exception) {
                ""
            }
            if (origin.isNotBlank() && !result.keys.any { it.equals("Origin", ignoreCase = true) }) {
                result["Origin"] = origin
            }
        }
        if (!result.keys.any { it.equals("Cookie", ignoreCase = true) }) {
            val cookie = try {
                val cm = CookieManager.getInstance()
                val c1 = cm.getCookie(url)
                val c2 = if (referer.startsWith("http")) cm.getCookie(referer) else null
                listOfNotNull(c1?.takeIf { it.isNotBlank() }, c2?.takeIf { it.isNotBlank() })
                    .distinct()
                    .joinToString("; ")
            } catch (_: Exception) {
                ""
            }
            if (cookie.isNotBlank()) result["Cookie"] = cookie
        }
        return result
    }

    private fun enqueueRealDownload(
        context: Context,
        fileName: String,
        sourceUrl: String,
        mimeType: String,
        qualityLabel: String,
        destination: DownloadDestination,
        headers: Map<String, String>,
        knownContentLength: Long,
        sourcePageUrl: String = "",
        thumbnailUrl: String = "",
        existingTaskId: String? = null
    ) {
        val taskId = existingTaskId ?: UUID.randomUUID().toString()
        val task = DownloadTaskUi(
            id = taskId,
            fileName = fileName,
            sourceUrl = sourceUrl,
            qualityLabel = qualityLabel,
            destination = destination,
            status = DownloadStatus.QUEUED,
            progress = 0.0f,
            bytesDownloaded = 0L,
            totalBytes = if (knownContentLength > 0L) knownContentLength else 0L,
            speedLabel = "Queued",
            mimeType = mimeType,
            sourcePageUrl = sourcePageUrl,
            thumbnailUrl = thumbnailUrl,
            headers = headers
        )

        _uiState.update { state ->
            val updatedList = if (existingTaskId != null) {
                state.downloads.map { if (it.id == existingTaskId) task else it }
            } else {
                listOf(task) + state.downloads
            }
            state.copy(
                downloads = updatedList,
                statusBannerMessage = if (destination == DownloadDestination.PRIVATE_VAULT) {
                    "Saving to Private Vault: ${task.fileName}"
                } else {
                    "Queued download: ${task.fileName}"
                }
            )
        }

        val engine = getOrCreateDownloadEngine(context)

        val job = viewModelScope.launch(Dispatchers.IO) {
            downloadSemaphore.withPermit {
                _uiState.update { state ->
                    state.copy(
                        downloads = state.downloads.map { item ->
                            if (item.id == taskId) item.copy(
                                status = DownloadStatus.DOWNLOADING,
                                progress = 0.02f,
                                speedLabel = "Starting..."
                            ) else item
                        }
                    )
                }

                val maxAttempts = 3
                var lastError: Exception? = null
                var savedLocation: String? = null

                for (attempt in 1..maxAttempts) {
                    val startTimeMs = System.currentTimeMillis()
                    var lastUiUpdateMs = 0L
                    try {
                        savedLocation = engine.download(
                            url = sourceUrl,
                            fileName = fileName,
                            mimeType = mimeType,
                            headers = headers,
                            isPrivateVault = destination == DownloadDestination.PRIVATE_VAULT,
                            onProgress = { prog ->
                                val now = System.currentTimeMillis()
                                if (now - lastUiUpdateMs < 150L) return@download
                                lastUiUpdateMs = now
                                val elapsedSec = ((now - startTimeMs) / 1000.0).coerceAtLeast(0.2)
                                val bytesPerSec = prog.downloadedBytes / elapsedSec
                                val speedStr = when {
                                    bytesPerSec >= 1_048_576 -> String.format("%.1f MB/s", bytesPerSec / 1_048_576.0)
                                    bytesPerSec >= 1024 -> String.format("%.0f KB/s", bytesPerSec / 1024.0)
                                    else -> "${bytesPerSec.toLong()} B/s"
                                }
                                val fraction = when {
                                    prog.totalSegments > 0 -> (prog.completedSegments.toFloat() / prog.totalSegments.toFloat()).coerceIn(0.02f, 0.99f)
                                    prog.totalBytes > 0L -> (prog.downloadedBytes.toFloat() / prog.totalBytes.toFloat()).coerceIn(0.02f, 0.99f)
                                    else -> 0.5f
                                }
                                _uiState.update { state ->
                                    state.copy(
                                        downloads = state.downloads.map { item ->
                                            if (item.id == taskId) {
                                                item.copy(
                                                    progress = fraction,
                                                    bytesDownloaded = prog.downloadedBytes,
                                                    totalBytes = if (prog.totalBytes > 0L) prog.totalBytes else item.totalBytes,
                                                    speedLabel = speedStr
                                                )
                                            } else item
                                        }
                                    )
                                }
                            }
                        )
                        lastError = null
                        break
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                        if (attempt < maxAttempts) {
                            _uiState.update { state ->
                                state.copy(
                                    downloads = state.downloads.map { item ->
                                        if (item.id == taskId) item.copy(speedLabel = "Retrying ($attempt/$maxAttempts)...")
                                        else item
                                    }
                                )
                            }
                            delay(1200L * attempt)
                        }
                    }
                }

                if (savedLocation != null) {
                    _uiState.update { state ->
                        val updatedDownloads = state.downloads.map { item ->
                            if (item.id == taskId) {
                                item.copy(
                                    progress = 1f,
                                    status = DownloadStatus.COMPLETED,
                                    speedLabel = "Completed",
                                    localPath = savedLocation,
                                    errorMessage = null
                                )
                            } else item
                        }
                        val updatedVault = if (destination == DownloadDestination.PRIVATE_VAULT) {
                            val completedItem = updatedDownloads.firstOrNull { it.id == taskId }
                            if (completedItem != null) listOf(completedItem) + state.vaultVideos else state.vaultVideos
                        } else state.vaultVideos
                        state.copy(
                            downloads = updatedDownloads,
                            vaultVideos = updatedVault,
                            statusBannerMessage = "Downloaded: ${task.fileName}"
                        )
                    }
                } else {
                    val errMsg = lastError?.message ?: "Download failed after $maxAttempts attempts"
                    _uiState.update { state ->
                        state.copy(
                            downloads = state.downloads.map { item ->
                                if (item.id == taskId) {
                                    item.copy(
                                        status = DownloadStatus.FAILED,
                                        speedLabel = "Failed",
                                        errorMessage = errMsg
                                    )
                                } else item
                            },
                            statusBannerMessage = "Download failed: $errMsg"
                        )
                    }
                }
            }
            activeDownloadJobs.remove(taskId)
        }
        activeDownloadJobs[taskId] = job
    }

    fun retryDownload(context: Context, taskId: String) {
        val existing = _uiState.value.downloads.firstOrNull { it.id == taskId } ?: return
        activeDownloadJobs.remove(taskId)?.cancel()
        enqueueRealDownload(
            context = context,
            fileName = existing.fileName,
            sourceUrl = existing.sourceUrl,
            mimeType = existing.mimeType,
            qualityLabel = existing.qualityLabel,
            destination = existing.destination,
            headers = buildBrowserDownloadHeaders(existing.sourceUrl, existing.sourcePageUrl, existing.headers),
            knownContentLength = existing.totalBytes,
            sourcePageUrl = existing.sourcePageUrl,
            thumbnailUrl = existing.thumbnailUrl,
            existingTaskId = existing.id
        )
    }

    fun deleteSelectedDownloads(ids: Set<String>) {
        ids.forEach { activeDownloadJobs.remove(it)?.cancel() }
        _uiState.update { state ->
            state.copy(downloads = state.downloads.filterNot { it.id in ids })
        }
    }

    fun pauseOrResumeSelectedDownloads(context: Context, ids: Set<String>) {
        val targets = _uiState.value.downloads.filter { it.id in ids }
        val anyDownloading = targets.any { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
        if (anyDownloading) {
            targets.forEach { t ->
                if (t.status == DownloadStatus.DOWNLOADING || t.status == DownloadStatus.QUEUED) {
                    pauseOrResumeDownload(t.id)
                }
            }
        } else {
            targets.forEach { t ->
                if (t.status == DownloadStatus.PAUSED || t.status == DownloadStatus.FAILED) {
                    retryDownload(context, t.id)
                }
            }
        }
    }

    fun retrySelectedDownloads(context: Context, ids: Set<String>) {
        ids.forEach { id ->
            val item = _uiState.value.downloads.firstOrNull { it.id == id }
            if (item != null && item.status != DownloadStatus.COMPLETED) {
                retryDownload(context, id)
            }
        }
    }

    fun pauseOrResumeDownload(taskId: String) {
        _uiState.update { state ->
            state.copy(
                downloads = state.downloads.map { item ->
                    if (item.id != taskId) item
                    else when (item.status) {
                        DownloadStatus.DOWNLOADING -> {
                            activeDownloadJobs.remove(taskId)?.cancel()
                            item.copy(status = DownloadStatus.PAUSED, speedLabel = "Paused")
                        }
                        DownloadStatus.PAUSED, DownloadStatus.FAILED -> item.copy(
                            status = DownloadStatus.DOWNLOADING,
                            speedLabel = "Resuming...",
                            errorMessage = null
                        )
                        else -> item
                    }
                }
            )
        }
    }

    fun cancelDownload(taskId: String) {
        activeDownloadJobs.remove(taskId)?.cancel()
        _uiState.update { state ->
            state.copy(downloads = state.downloads.filterNot { it.id == taskId })
        }
    }

    fun deleteVaultVideo(taskId: String) {
        _uiState.update { state ->
            state.copy(vaultVideos = state.vaultVideos.filterNot { it.id == taskId })
        }
    }

    fun signInSync(email: String, displayName: String = "Swifra User") {
        _uiState.update { state ->
            state.copy(
                syncSettings = state.syncSettings.copy(
                    isSignedIn = true,
                    userEmail = email,
                    displayName = displayName,
                    errorMessage = null
                )
            )
        }
    }

    fun configureSyncPassphrase(passphrase: String) {
        if (passphrase.length < 8) {
            _uiState.update { state ->
                state.copy(
                    syncSettings = state.syncSettings.copy(
                        errorMessage = "Passphrase must be at least 8 characters for Zero-Knowledge E2EE."
                    )
                )
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(syncSettings = it.syncSettings.copy(isSyncing = true, errorMessage = null)) }
            try {
                syncCryptoManager.initializeNewSyncVault(passphrase.toCharArray())
                _uiState.update { state ->
                    state.copy(
                        syncSettings = state.syncSettings.copy(
                            hasPassphraseConfigured = true,
                            isSyncing = false,
                            lastSyncedLabel = "E2EE Key Ready (AES-256-GCM)",
                            errorMessage = null
                        ),
                        statusBannerMessage = "E2EE Sync Key derived & cached securely"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        syncSettings = state.syncSettings.copy(
                            isSyncing = false,
                            errorMessage = e.message ?: "Failed to derive encryption key"
                        )
                    )
                }
            }
        }
    }

    fun updateSyncToggle(
        bookmarks: Boolean? = null,
        history: Boolean? = null,
        tabs: Boolean? = null,
        settings: Boolean? = null,
        passwords: Boolean? = null
    ) {
        _uiState.update { state ->
            val current = state.syncSettings
            state.copy(
                syncSettings = current.copy(
                    syncBookmarks = bookmarks ?: current.syncBookmarks,
                    syncHistory = history ?: current.syncHistory,
                    syncTabs = tabs ?: current.syncTabs,
                    syncSettings = settings ?: current.syncSettings,
                    syncPasswords = passwords ?: current.syncPasswords
                )
            )
        }
    }

    fun triggerManualSync() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(syncSettings = it.syncSettings.copy(isSyncing = true, errorMessage = null)) }
            try {
                if (!syncCryptoManager.isUnlocked()) {
                    syncCryptoManager.unlockFromLocalKeystore()
                }
                val bList = bookmarkDao.observeAll().first()
                val hList = historyDao.observeRecent().first()
                val pList = passwordDao.observeAll().first()
                val aList = addressDao.observeAll().first()
                val tList = _uiState.value.tabs.filter { !it.isIncognito }

                val snapshot = JSONObject().apply {
                    put("bookmarks", JSONArray().apply {
                        bList.forEach { b ->
                            put(JSONObject().put("id", b.id).put("title", b.title).put("url", b.url).put("folder", b.folder))
                        }
                    })
                    put("history", JSONArray().apply {
                        hList.forEach { h ->
                            put(JSONObject().put("title", h.title).put("url", h.url).put("visitedAt", h.visitedAt))
                        }
                    })
                    put("passwords", JSONArray().apply {
                        pList.forEach { p ->
                            put(
                                JSONObject().put("id", p.id)
                                    .put("originDomain", p.originDomain)
                                    .put("username", p.username)
                                    .put("encryptedPasswordBase64", p.encryptedPasswordBase64)
                                    .put("ivBase64", p.ivBase64)
                            )
                        }
                    })
                    put("addresses", JSONArray().apply {
                        aList.forEach { a ->
                            put(
                                JSONObject().put("id", a.id)
                                    .put("label", a.label)
                                    .put("fullName", a.fullName)
                                    .put("street", a.street)
                                    .put("city", a.city)
                                    .put("postalCode", a.postalCode)
                                    .put("country", a.country)
                                    .put("phone", a.phone)
                            )
                        }
                    })
                    put("tabs", JSONArray().apply {
                        tList.forEach { t ->
                            put(JSONObject().put("id", t.id).put("title", t.title).put("url", t.url))
                        }
                    })
                }

                val encrypted = syncCryptoManager.encrypt(snapshot.toString(), aad = "swifra_cloud_sync")
                val file = File(appContext.filesDir, "swifra_cloud_sync.enc")
                val wrapper = JSONObject()
                    .put("ct", encrypted.ciphertextBase64)
                    .put("iv", encrypted.ivBase64)
                file.writeText(wrapper.toString())

                val uploadedToCloud = firebaseSyncManager.uploadEncryptedSnapshot(encrypted).getOrDefault(false)
                val targetLabel = if (uploadedToCloud) "Firestore + Local (AES-256-GCM)" else "Encrypted backup saved (AES-256-GCM)"

                _uiState.update {
                    it.copy(
                        syncSettings = it.syncSettings.copy(
                            isSyncing = false,
                            lastSyncedLabel = targetLabel
                        ),
                        statusBannerMessage = "Synced ${bList.size} bookmarks, ${hList.size} history, ${tList.size} tabs (AES-256-GCM)"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        syncSettings = it.syncSettings.copy(
                            isSyncing = false,
                            errorMessage = e.message ?: "Sync failed"
                        ),
                        statusBannerMessage = "Sync failed: ${e.message ?: "Unknown error"}"
                    )
                }
            }
        }
    }

    fun restoreCloudBackup() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(syncSettings = it.syncSettings.copy(isSyncing = true, errorMessage = null)) }
            try {
                if (!syncCryptoManager.isUnlocked()) {
                    syncCryptoManager.unlockFromLocalKeystore()
                }
                val cloudPayload = firebaseSyncManager.downloadEncryptedSnapshot().getOrNull()
                val payload = if (cloudPayload != null) {
                    cloudPayload
                } else {
                    val file = File(appContext.filesDir, "swifra_cloud_sync.enc")
                    if (!file.exists()) {
                        _uiState.update {
                            it.copy(
                                syncSettings = it.syncSettings.copy(isSyncing = false),
                                statusBannerMessage = "No encrypted backup found yet. Tap Sync Now first."
                            )
                        }
                        return@launch
                    }
                    val wrapper = JSONObject(file.readText())
                    EncryptedPayload(
                        ciphertextBase64 = wrapper.getString("ct"),
                        ivBase64 = wrapper.getString("iv")
                    )
                }
                val decryptedJson = syncCryptoManager.decrypt(payload, aad = "swifra_cloud_sync")
                val root = JSONObject(decryptedJson)

                var bCount = 0
                root.optJSONArray("bookmarks")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        bookmarkDao.upsert(
                            BookmarkEntity(
                                id = o.getString("id"),
                                title = o.getString("title"),
                                url = o.getString("url"),
                                folder = o.optString("folder", "Default")
                            )
                        )
                        bCount++
                    }
                }

                var hCount = 0
                root.optJSONArray("history")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        historyDao.insert(
                            HistoryEntity(
                                title = o.getString("title"),
                                url = o.getString("url"),
                                visitedAt = o.optLong("visitedAt", System.currentTimeMillis())
                            )
                        )
                        hCount++
                    }
                }

                var pCount = 0
                root.optJSONArray("passwords")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        passwordDao.upsert(
                            PasswordEntity(
                                id = o.getString("id"),
                                originDomain = o.getString("originDomain"),
                                username = o.getString("username"),
                                encryptedPasswordBase64 = o.getString("encryptedPasswordBase64"),
                                ivBase64 = o.getString("ivBase64")
                            )
                        )
                        pCount++
                    }
                }

                var aCount = 0
                root.optJSONArray("addresses")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        addressDao.upsert(
                            AddressEntity(
                                id = o.getString("id"),
                                label = o.optString("label", "Home"),
                                fullName = o.getString("fullName"),
                                street = o.getString("street"),
                                city = o.optString("city", ""),
                                postalCode = o.optString("postalCode", ""),
                                country = o.optString("country", ""),
                                phone = o.optString("phone", "")
                            )
                        )
                        aCount++
                    }
                }

                var tCount = 0
                root.optJSONArray("tabs")?.let { arr ->
                    val restoredTabs = mutableListOf<BrowserTabUi>()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val url = o.optString("url", "")
                        val isHome = url.isBlank()
                        restoredTabs += BrowserTabUi(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            title = o.optString("title", if (isHome) "New Tab" else url),
                            url = url,
                            isIncognito = false,
                            isHome = isHome,
                            progress = if (isHome) 0 else 100
                        )
                        tCount++
                    }
                    if (restoredTabs.isNotEmpty()) {
                        _uiState.update { s ->
                            s.copy(tabs = restoredTabs, activeTabIndex = 0)
                        }
                        persistOpenTabs()
                    }
                }

                _uiState.update {
                    it.copy(
                        syncSettings = it.syncSettings.copy(
                            isSyncing = false,
                            lastSyncedLabel = "Restored from AES-256-GCM backup"
                        ),
                        statusBannerMessage = "Restored $bCount bookmarks, $hCount history, $pCount passwords, $aCount addresses, $tCount tabs"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        syncSettings = it.syncSettings.copy(
                            isSyncing = false,
                            errorMessage = e.message ?: "Restore failed"
                        ),
                        statusBannerMessage = "Restore failed: ${e.message ?: "Unknown error"}"
                    )
                }
            }
        }
    }

    fun deleteCloudAccount() {
        viewModelScope.launch(Dispatchers.IO) {
            firebaseSyncManager.deleteCloudAccount()
        }
        syncCryptoManager.clearLocalKeystoreCache()
        runCatching { File(appContext.filesDir, "swifra_cloud_sync.enc").delete() }
        _uiState.update { state ->
            state.copy(
                syncSettings = SyncSettingsUi(),
                statusBannerMessage = "Cloud account and encrypted sync data deleted."
            )
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    // --- Room-persisted Bookmarks, History, Passwords, Addresses ---

    fun saveBookmark(id: String?, title: String, url: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            bookmarkDao.upsert(
                BookmarkEntity(
                    id = id ?: UUID.randomUUID().toString(),
                    title = title.ifBlank { url },
                    url = url,
                    updatedAt = now
                )
            )
            _uiState.update { it.copy(statusBannerMessage = "Bookmark saved") }
        }
    }

    fun deleteBookmark(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            bookmarkDao.deleteById(id)
        }
    }

    fun toggleBookmarkCurrentPage() {
        val tab = _uiState.value.activeTab
        val url = tab.url.trim()
        if (url.isBlank() || tab.isHome) {
            _uiState.update { it.copy(statusBannerMessage = "Open a page first to bookmark it") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val existing = bookmarks.value.firstOrNull { it.url == url }
            if (existing != null) {
                bookmarkDao.deleteById(existing.id)
                _uiState.update { it.copy(statusBannerMessage = "Removed from Bookmarks") }
            } else {
                val title = tab.title.ifBlank { url }
                bookmarkDao.upsert(
                    BookmarkEntity(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        url = url,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                _uiState.update { it.copy(statusBannerMessage = "Bookmarked: $title") }
            }
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            historyDao.deleteById(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            historyDao.clearAll()
            lastRecordedHistoryUrl = ""
            _uiState.update { it.copy(statusBannerMessage = "Browsing history cleared") }
        }
    }

    fun savePassword(id: String?, domain: String, username: String, rawPassword: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val encoded = Base64.encodeToString(rawPassword.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            passwordDao.upsert(
                PasswordEntity(
                    id = id ?: UUID.randomUUID().toString(),
                    originDomain = domain,
                    username = username,
                    encryptedPasswordBase64 = encoded,
                    ivBase64 = UUID.randomUUID().toString().take(16),
                    updatedAt = System.currentTimeMillis()
                )
            )
            _uiState.update { it.copy(statusBannerMessage = "Password saved") }
        }
    }

    fun deletePassword(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            passwordDao.deleteById(id)
        }
    }

    fun saveAddress(
        id: String?,
        label: String,
        fullName: String,
        street: String,
        city: String,
        postalCode: String,
        country: String,
        phone: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            addressDao.upsert(
                AddressEntity(
                    id = id ?: UUID.randomUUID().toString(),
                    label = label,
                    fullName = fullName,
                    street = street,
                    city = city,
                    postalCode = postalCode,
                    country = country,
                    phone = phone,
                    updatedAt = System.currentTimeMillis()
                )
            )
            _uiState.update { it.copy(statusBannerMessage = "Address saved") }
        }
    }

    fun deleteAddress(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            addressDao.deleteById(id)
        }
    }

    private fun formatUrlOrSearch(input: String): String {
        val lower = input.lowercase()
        return when {
            lower.startsWith("http://") || lower.startsWith("https://") -> input
            input.contains(".") && !input.contains(" ") -> "https://$input"
            else -> "https://www.google.com/search?q=${android.net.Uri.encode(input)}"
        }
    }
}
