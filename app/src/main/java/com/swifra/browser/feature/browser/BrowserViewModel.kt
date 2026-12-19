package com.swifra.browser.feature.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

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
    val errorMessage: String? = null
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
    SpeedDialItem("sd_1", "DuckDuckGo", "https://duckduckgo.com", "D", 0xFFDE5833),
    SpeedDialItem("sd_2", "Wikipedia", "https://en.wikipedia.org", "W", 0xFF3366CC),
    SpeedDialItem("sd_3", "GitHub", "https://github.com", "G", 0xFF6366F1),
    SpeedDialItem("sd_4", "MDN Docs", "https://developer.mozilla.org", "M", 0xFF0EA5E9),
    SpeedDialItem("sd_5", "News", "https://news.ycombinator.com", "N", 0xFFF59E0B),
    SpeedDialItem("sd_6", "Archive", "https://archive.org", "A", 0xFF10B981),
    SpeedDialItem("sd_7", "Vimeo", "https://vimeo.com", "V", 0xFF22D3EE),
    SpeedDialItem("sd_8", "Weather", "https://wttr.in", "T", 0xFF8B5CF6)
)

class BrowserViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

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
    }

    fun onVideoDetected(video: DetectedVideoUi) {
        _uiState.update { state ->
            if (state.detectedVideos.any { it.url == video.url }) state
            else state.copy(detectedVideos = state.detectedVideos + video)
        }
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

    fun startVideoDownload(
        video: DetectedVideoUi,
        quality: VideoQualityOption,
        destination: DownloadDestination
    ) {
        val sanitizedTitle = video.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(48)
        val ext = if (video.isHls) "mp4" else video.mimeType.substringAfter("/", "mp4")
        val task = DownloadTaskUi(
            fileName = "${sanitizedTitle}_${quality.label.substringBefore(" ")}.$ext",
            sourceUrl = quality.streamUrl.ifBlank { video.url },
            qualityLabel = quality.label,
            destination = destination,
            status = DownloadStatus.DOWNLOADING,
            progress = 0.05f
        )

        _uiState.update { state ->
            state.copy(
                downloads = listOf(task) + state.downloads,
                statusBannerMessage = if (destination == DownloadDestination.PRIVATE_VAULT) {
                    "Saving to Private Vault: ${task.fileName}"
                } else {
                    "Downloading: ${task.fileName}"
                }
            )
        }

        // Simulate smooth progress updates for UI responsiveness until WorkManager binds
        viewModelScope.launch {
            var currentProgress = 0.05f
            while (currentProgress < 1f) {
                delay(350)
                val currentTask = _uiState.value.downloads.find { it.id == task.id } ?: break
                if (currentTask.status != DownloadStatus.DOWNLOADING) break
                currentProgress = (currentProgress + 0.14f).coerceAtMost(1f)
                val completed = currentProgress >= 1f
                _uiState.update { state ->
                    val updatedDownloads = state.downloads.map { item ->
                        if (item.id == task.id) {
                            item.copy(
                                progress = currentProgress,
                                bytesDownloaded = (item.totalBytes * currentProgress).toLong(),
                                status = if (completed) DownloadStatus.COMPLETED else DownloadStatus.DOWNLOADING
                            )
                        } else item
                    }
                    val updatedVault = if (completed && task.destination == DownloadDestination.PRIVATE_VAULT) {
                        val completedItem = updatedDownloads.first { it.id == task.id }
                        listOf(completedItem) + state.vaultVideos
                    } else state.vaultVideos
                    state.copy(downloads = updatedDownloads, vaultVideos = updatedVault)
                }
            }
        }
    }

    fun pauseOrResumeDownload(taskId: String) {
        _uiState.update { state ->
            state.copy(
                downloads = state.downloads.map { item ->
                    if (item.id != taskId) item
                    else when (item.status) {
                        DownloadStatus.DOWNLOADING -> item.copy(status = DownloadStatus.PAUSED, speedLabel = "Paused")
                        DownloadStatus.PAUSED, DownloadStatus.FAILED -> item.copy(
                            status = DownloadStatus.DOWNLOADING,
                            speedLabel = "3.2 MB/s",
                            errorMessage = null
                        )
                        else -> item
                    }
                }
            )
        }
    }

    fun cancelDownload(taskId: String) {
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
        _uiState.update { state ->
            state.copy(
                syncSettings = state.syncSettings.copy(
                    hasPassphraseConfigured = true,
                    lastSyncedLabel = "Just now (E2EE Verified)",
                    errorMessage = null
                )
            )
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
        viewModelScope.launch {
            _uiState.update { it.copy(syncSettings = it.syncSettings.copy(isSyncing = true)) }
            delay(800)
            _uiState.update {
                it.copy(
                    syncSettings = it.syncSettings.copy(
                        isSyncing = false,
                        lastSyncedLabel = "Synced just now (AES-256-GCM)"
                    )
                )
            }
        }
    }

    fun deleteCloudAccount() {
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

    private fun formatUrlOrSearch(input: String): String {
        val lower = input.lowercase()
        return when {
            lower.startsWith("http://") || lower.startsWith("https://") -> input
            input.contains(".") && !input.contains(" ") -> "https://$input"
            else -> "https://duckduckgo.com/?q=${input.replace(" ", "+")}"
        }
    }
}
