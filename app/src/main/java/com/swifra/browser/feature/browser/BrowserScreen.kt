package com.swifra.browser.feature.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.swifra.browser.core.data.BookmarkEntity
import com.swifra.browser.core.data.HistoryEntity
import com.swifra.browser.core.engine.MediaFormat
import com.swifra.browser.core.media.sniffer.SwifraJsBridge
import com.swifra.browser.core.media.sniffer.VideoSnifferScript
import com.swifra.browser.feature.downloads.DetectedVideosSheet
import com.swifra.browser.feature.downloads.DownloadManagerScreen
import com.swifra.browser.feature.manage.AddressesScreen
import com.swifra.browser.feature.manage.BookmarksScreen
import com.swifra.browser.feature.manage.HistoryScreen
import com.swifra.browser.feature.manage.PasswordsScreen
import com.swifra.browser.feature.menu.BrowserMenuSheet
import com.swifra.browser.feature.player.SwifraVideoPlayerScreen
import com.swifra.browser.feature.sync.CloudSyncScreen
import com.swifra.browser.feature.tabs.TabSwitcherSheet
import com.swifra.browser.feature.vault.PrivateVaultScreen
import com.swifra.browser.ui.theme.LocalReducedMotion
import com.swifra.browser.ui.theme.SwifraMotion
import com.swifra.browser.ui.theme.SwifraTheme
import kotlinx.coroutines.launch

private val AuroraCyan = Color(0xFF22D3EE)
private val AuroraBlue = Color(0xFF3B82F6)
private val AuroraIndigo = Color(0xFF6366F1)
private val ObsidianBg = Color(0xFF090D16)

private enum class ActiveOverlayScreen {
    NONE,
    DOWNLOADS,
    PRIVATE_VAULT,
    CLOUD_SYNC,
    VIDEO_PLAYER,
    BOOKMARKS,
    HISTORY,
    PASSWORDS,
    ADDRESSES
}

@Composable
fun BrowserScreen(
    initialUrl: String? = null,
    viewModel: BrowserViewModel = hiltViewModel()
) {
    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            viewModel.navigateTo(initialUrl)
        }
    }
    val uiState by viewModel.uiState.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    val history by viewModel.history.collectAsState()
    val passwords by viewModel.passwords.collectAsState()
    val addresses by viewModel.addresses.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val activity = context as? Activity
    val appContext = context.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customFullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // Pause WebView timers & rendering when app is backgrounded to save battery & data
    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    webViewRef?.onPause()
                    webViewRef?.pauseTimers()
                }
                Lifecycle.Event.ON_RESUME -> {
                    webViewRef?.onResume()
                    webViewRef?.resumeTimers()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    var urlInput by remember(uiState.activeTab.id, uiState.activeTab.url) {
        mutableStateOf(uiState.activeTab.url)
    }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var showDetectedVideosSheet by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    var pendingDuplicateVideo by remember { mutableStateOf<Triple<DetectedVideoUi, VideoQualityOption, DownloadDestination>?>(null) }
    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    var isBottomBarVisible by remember { mutableStateOf(true) }
    var isUrlOverlayOpen by remember { mutableStateOf(false) }
    val urlFocusRequester = remember { FocusRequester() }
    var activeOverlay by remember { mutableStateOf(ActiveOverlayScreen.NONE) }
    var playingTitle by remember { mutableStateOf("") }
    var playingUri by remember { mutableStateOf("") }
    var playingPosterUrl by remember { mutableStateOf("") }
    var playingRefererUrl by remember { mutableStateOf("") }

    BackHandler(enabled = true) {
        when {
            customFullscreenView != null -> {
                customFullscreenCallback?.onCustomViewHidden()
                customFullscreenCallback = null
                customFullscreenView = null
            }
            showExitDialog -> showExitDialog = false
            isUrlOverlayOpen -> {
                isUrlOverlayOpen = false
                focusManager.clearFocus()
            }
            activeOverlay != ActiveOverlayScreen.NONE -> activeOverlay = ActiveOverlayScreen.NONE
            showTabSwitcher -> showTabSwitcher = false
            showMenuSheet -> showMenuSheet = false
            showDetectedVideosSheet -> showDetectedVideosSheet = false
            uiState.isFindInPageActive -> {
                webViewRef?.clearMatches()
                viewModel.toggleFindInPage(false)
            }
            !uiState.activeTab.isHome && webViewRef?.canGoBack() == true -> {
                webViewRef?.goBack()
            }
            !uiState.activeTab.isHome -> {
                viewModel.goHome()
            }
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressTime <= 2000L) {
                    showExitDialog = true
                    lastBackPressTime = 0L
                } else {
                    lastBackPressTime = now
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("Press Back again to exit")
                    }
                }
            }
        }
    }

    LaunchedEffect(uiState.statusBannerMessage) {
        uiState.statusBannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    // Full-screen feature overlays
    when (activeOverlay) {
        ActiveOverlayScreen.DOWNLOADS -> {
            DownloadManagerScreen(
                downloads = uiState.downloads,
                isOffline = uiState.isOffline,
                onPauseResume = viewModel::pauseOrResumeDownload,
                onRetry = { id -> viewModel.retryDownload(appContext, id) },
                onCancel = viewModel::cancelDownload,
                onRefreshUrl = { targetUrl ->
                    activeOverlay = ActiveOverlayScreen.NONE
                    isBottomBarVisible = true
                    isUrlOverlayOpen = false
                    customFullscreenCallback = null
                    customFullscreenView = null
                    if (targetUrl.isNotBlank()) {
                        urlInput = targetUrl
                        viewModel.navigateTo(targetUrl)
                    } else {
                        viewModel.goHome()
                    }
                },
                onPauseResumeSelected = { ids -> viewModel.pauseOrResumeSelectedDownloads(appContext, ids) },
                onRetrySelected = { ids -> viewModel.retrySelectedDownloads(appContext, ids) },
                onDeleteSelected = viewModel::deleteSelectedDownloads,
                onPlayDownload = { task ->
                    playingTitle = task.fileName
                    playingUri = task.localPath.ifBlank { task.sourceUrl }
                    playingPosterUrl = task.thumbnailUrl
                    playingRefererUrl = task.sourcePageUrl
                    activeOverlay = ActiveOverlayScreen.VIDEO_PLAYER
                },
                onBack = { activeOverlay = ActiveOverlayScreen.NONE }
            )
            return
        }
        ActiveOverlayScreen.PRIVATE_VAULT -> {
            PrivateVaultScreen(
                vaultVideos = uiState.vaultVideos,
                onPlayVideo = { task ->
                    playingTitle = task.fileName
                    playingUri = task.localPath.ifBlank { task.sourceUrl }
                    activeOverlay = ActiveOverlayScreen.VIDEO_PLAYER
                },
                onDeleteVideo = viewModel::deleteVaultVideo,
                onBack = { activeOverlay = ActiveOverlayScreen.NONE }
            )
            return
        }
        ActiveOverlayScreen.CLOUD_SYNC -> {
            CloudSyncScreen(
                syncState = uiState.syncSettings,
                onSignInEmail = { email -> viewModel.signInSync(email) },
                onSignInGoogleOneTap = { viewModel.signInSync("user@gmail.com", "Google Account") },
                onConfigurePassphrase = viewModel::configureSyncPassphrase,
                onToggleBookmarks = { viewModel.updateSyncToggle(bookmarks = it) },
                onToggleHistory = { viewModel.updateSyncToggle(history = it) },
                onToggleTabs = { viewModel.updateSyncToggle(tabs = it) },
                onToggleSettings = { viewModel.updateSyncToggle(settings = it) },
                onTogglePasswords = { viewModel.updateSyncToggle(passwords = it) },
                onTriggerSync = viewModel::triggerManualSync,
                onRestoreBackup = viewModel::restoreCloudBackup,
                onDeleteAccount = viewModel::deleteCloudAccount,
                onBack = { activeOverlay = ActiveOverlayScreen.NONE }
            )
            return
        }
        ActiveOverlayScreen.VIDEO_PLAYER -> {
            SwifraVideoPlayerScreen(
                title = playingTitle,
                mediaUri = playingUri,
                onDownload = {
                    if (playingUri.startsWith("http://") || playingUri.startsWith("https://")) {
                        viewModel.startDirectFileDownload(
                            context = appContext,
                            url = playingUri,
                            userAgent = null,
                            contentDisposition = null,
                            mimeType = "video/mp4",
                            contentLength = -1L,
                            refererUrl = playingRefererUrl.ifBlank { uiState.activeTab.url },
                            thumbnailUrl = playingPosterUrl
                        )
                    }
                },
                onBack = { activeOverlay = ActiveOverlayScreen.NONE }
            )
            return
        }
        ActiveOverlayScreen.BOOKMARKS -> {
            BookmarksScreen(
                bookmarks = bookmarks,
                currentPageTitle = uiState.activeTab.title,
                currentPageUrl = uiState.activeTab.url,
                onOpenUrl = { url ->
                    activeOverlay = ActiveOverlayScreen.NONE
                    viewModel.navigateTo(url)
                },
                onSaveBookmark = viewModel::saveBookmark,
                onDeleteBookmark = viewModel::deleteBookmark,
                onBack = { activeOverlay = ActiveOverlayScreen.NONE }
            )
            return
        }
        ActiveOverlayScreen.HISTORY -> {
            HistoryScreen(
                history = history,
                onOpenUrl = { url ->
                    activeOverlay = ActiveOverlayScreen.NONE
                    viewModel.navigateTo(url)
                },
                onDeleteItem = viewModel::deleteHistoryItem,
                onClearAll = viewModel::clearAllHistory,
                onBack = { activeOverlay = ActiveOverlayScreen.NONE }
            )
            return
        }
        ActiveOverlayScreen.PASSWORDS -> {
            PasswordsScreen(
                passwords = passwords,
                onSavePassword = viewModel::savePassword,
                onDeletePassword = viewModel::deletePassword,
                onBack = { activeOverlay = ActiveOverlayScreen.NONE }
            )
            return
        }
        ActiveOverlayScreen.ADDRESSES -> {
            AddressesScreen(
                addresses = addresses,
                onSaveAddress = viewModel::saveAddress,
                onDeleteAddress = viewModel::deleteAddress,
                onBack = { activeOverlay = ActiveOverlayScreen.NONE }
            )
            return
        }
        ActiveOverlayScreen.NONE -> Unit
    }

    val animatedProgress by animateFloatAsState(
        targetValue = uiState.activeTab.progress / 100f,
        animationSpec = SwifraMotion.standardSpring(),
        label = "topProgressBar"
    )
    val reducedMotion = LocalReducedMotion.current
    val webViewSurfaceArgb = MaterialTheme.colorScheme.surface.toArgb()
    val isCurrentPageBookmarked = remember(bookmarks, uiState.activeTab.url) {
        uiState.activeTab.url.isNotBlank() && bookmarks.any { it.url == uiState.activeTab.url }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (uiState.amoledDarkEnabled) Color.Black else MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top URL / Omnibox bar (ALWAYS visible when !activeTab.isHome, or when Search/URL overlay is active on Home)
            if (!uiState.activeTab.isHome || isUrlOverlayOpen) {
                TopUrlBar(
                    urlText = urlInput,
                    committedUrl = uiState.activeTab.url,
                    onUrlChange = { urlInput = it },
                    onUrlSubmit = {
                        isUrlOverlayOpen = false
                        focusManager.clearFocus()
                        if (urlInput == uiState.activeTab.url && !uiState.activeTab.isHome) {
                            webViewRef?.reload()
                        } else {
                            viewModel.navigateTo(urlInput)
                        }
                    },
                    isIncognito = uiState.activeTab.isIncognito,
                    isBookmarked = isCurrentPageBookmarked,
                    onToggleBookmark = viewModel::toggleBookmarkCurrentPage,
                    isLoading = uiState.pageLoadState == PageLoadState.LOADING ||
                        uiState.pageLoadState == PageLoadState.PARTIAL,
                    progress = animatedProgress.coerceIn(0.08f, 1f),
                    onReloadOrStop = {
                        if (uiState.pageLoadState == PageLoadState.LOADING ||
                            uiState.pageLoadState == PageLoadState.PARTIAL
                        ) {
                            webViewRef?.stopLoading()
                        } else if (!uiState.activeTab.isHome) {
                            webViewRef?.reload()
                        }
                    },
                    onNewTab = {
                        isUrlOverlayOpen = false
                        focusManager.clearFocus()
                        viewModel.addNewTab()
                    },
                    onSwipeTabDelta = { delta -> viewModel.switchTabByDelta(delta) },
                    focusRequester = urlFocusRequester,
                    onFocusChanged = { focused ->
                        if (focused) {
                            isUrlOverlayOpen = true
                        }
                    }
                )
            }

            LaunchedEffect(isUrlOverlayOpen) {
                if (isUrlOverlayOpen) {
                    runCatching { urlFocusRequester.requestFocus() }
                }
            }

            // Find in Page bar
            AnimatedVisibility(visible = uiState.isFindInPageActive) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = uiState.findInPageQuery,
                            onValueChange = { q ->
                                viewModel.updateFindInPageQuery(q)
                                webViewRef?.findAllAsync(q)
                            },
                            singleLine = true,
                            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                            cursorBrush = SolidColor(AuroraCyan),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (uiState.findInPageQuery.isEmpty()) {
                                    Text("Find in page...", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                                }
                                inner()
                            }
                        )
                        IconButton(onClick = { webViewRef?.findNext(true) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                webViewRef?.clearMatches()
                                viewModel.toggleFindInPage(false)
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Find", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Main Content Area (Speed Dial / WebView / Offline / Error)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    uiState.pageLoadState == PageLoadState.OFFLINE -> {
                        BrowserStateCard(
                            icon = Icons.Rounded.CloudOff,
                            title = "You're Offline",
                            message = "Check your internet connection. Saved downloads and Private Vault videos remain available offline.",
                            actionLabel = "Retry",
                            onAction = {
                                viewModel.setOfflineState(false)
                                webViewRef?.reload()
                            }
                        )
                    }
                    uiState.pageLoadState == PageLoadState.ERROR -> {
                        BrowserStateCard(
                            icon = Icons.Rounded.ErrorOutline,
                            title = "Page Couldn't Load",
                            message = uiState.pageErrorMessage ?: "The server took too long to respond or the address was unreachable.",
                            actionLabel = "Reload Page",
                            onAction = {
                                viewModel.navigateTo(uiState.activeTab.url)
                                webViewRef?.reload()
                            }
                        )
                    }
                    uiState.activeTab.isHome -> {
                        SpeedDialHomeScreen(
                            isIncognito = uiState.activeTab.isIncognito,
                            adBlockEnabled = uiState.adBlockEnabled,
                            blockedAdsCount = uiState.blockedAdsCount,
                            speedDialItems = uiState.speedDialItems,
                            recentHistory = history,
                            onSearchPillClick = {
                                urlInput = ""
                                isUrlOverlayOpen = true
                            },
                            onToggleAdBlock = viewModel::toggleAdBlock,
                            onOpenDownloads = { activeOverlay = ActiveOverlayScreen.DOWNLOADS },
                            onOpenVault = { activeOverlay = ActiveOverlayScreen.PRIVATE_VAULT },
                            onOpenHistory = { activeOverlay = ActiveOverlayScreen.HISTORY },
                            onOpenBookmarks = { activeOverlay = ActiveOverlayScreen.BOOKMARKS },
                            onSelectUrl = { url ->
                                isUrlOverlayOpen = false
                                viewModel.navigateTo(url)
                            }
                        )
                    }
                    else -> {
                        SwifraWebViewContainer(
                            url = uiState.activeTab.url,
                            desktopMode = uiState.desktopModeEnabled,
                            surfaceColorArgb = webViewSurfaceArgb,
                            onWebViewReady = { webViewRef = it },
                            onPageStarted = {
                                viewModel.clearDetectedVideos()
                            },
                            onProgressChanged = viewModel::onPageProgressChanged,
                            onMetadataUpdated = viewModel::onPageMetadataUpdated,
                            onPageError = { msg, offline -> viewModel.onPageError(msg, offline) },
                            onScrollDirectionChanged = { scrollingDown ->
                                isBottomBarVisible = !scrollingDown
                            },
                            onVideoDetected = viewModel::onVideoDetected,
                            onFileDownloadRequested = { dlUrl, ua, disposition, mime, length ->
                                viewModel.startDirectFileDownload(
                                    context = appContext,
                                    url = dlUrl,
                                    userAgent = ua,
                                    contentDisposition = disposition,
                                    mimeType = mime,
                                    contentLength = length
                                )
                            },
                            onShowCustomView = { view, callback ->
                                customFullscreenView = view
                                customFullscreenCallback = callback
                            },
                            onHideCustomView = {
                                customFullscreenCallback?.onCustomViewHidden()
                                customFullscreenCallback = null
                                customFullscreenView = null
                            }
                        )
                    }
                }

                // Dynamic UC-style History & Bookmarks Suggestions Overlay when URL bar is focused
                androidx.compose.animation.AnimatedVisibility(
                    visible = isUrlOverlayOpen,
                    enter = fadeIn(if (reducedMotion) SwifraMotion.reducedMotionTween() else SwifraMotion.enterTween()),
                    exit = fadeOut(if (reducedMotion) SwifraMotion.reducedMotionTween() else SwifraMotion.exitTween()),
                    modifier = Modifier.fillMaxSize()
                ) {
                    UrlSuggestionsOverlay(
                        query = urlInput,
                        committedUrl = uiState.activeTab.url,
                        history = history,
                        bookmarks = bookmarks,
                        onSelectUrl = { selectedUrl ->
                            urlInput = selectedUrl
                            isUrlOverlayOpen = false
                            focusManager.clearFocus()
                            viewModel.navigateTo(selectedUrl)
                        },
                        onAutofillUrl = { autofillUrl ->
                            urlInput = autofillUrl
                        },
                        onDismiss = {
                            isUrlOverlayOpen = false
                            focusManager.clearFocus()
                        }
                    )
                }

                // UC-style floating middle-right Download icon when a video is actively playing in-page (auto-downloads)
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.hasDetectedVideos && !uiState.activeTab.isHome,
                    enter = scaleIn() + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 14.dp)
                ) {
                    Surface(
                        onClick = {
                            val activeVideo = uiState.detectedVideos.firstOrNull()
                            if (activeVideo != null) {
                                val bestQuality = activeVideo.qualities.firstOrNull()
                                if (bestQuality != null) {
                                    val targetUrl = bestQuality.streamUrl.ifBlank { activeVideo.url }
                                    if (viewModel.isDuplicateDownload(targetUrl)) {
                                        pendingDuplicateVideo = Triple(activeVideo, bestQuality, DownloadDestination.PUBLIC_DOWNLOADS)
                                    } else {
                                        viewModel.startVideoDownload(
                                            context = appContext,
                                            video = activeVideo,
                                            quality = bestQuality,
                                            destination = DownloadDestination.PUBLIC_DOWNLOADS
                                        )
                                    }
                                }
                            }
                        },
                        shape = CircleShape,
                        color = ObsidianBg.copy(alpha = 0.82f),
                        border = BorderStroke(1.2.dp, AuroraCyan),
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Download playing video",
                                tint = AuroraCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Spring-bouncing Floating Video Detected Pill (fast 150ms pop-in whenever playing video(s) are detected)
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.hasDetectedVideos && !uiState.activeTab.isHome,
                    enter = scaleIn(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 16.dp)
                ) {
                    Surface(
                        onClick = { showDetectedVideosSheet = true },
                        shape = RoundedCornerShape(999.dp),
                        color = ObsidianBg,
                        border = BorderStroke(
                            1.5.dp,
                            Brush.horizontalGradient(listOf(AuroraCyan, AuroraBlue, AuroraIndigo))
                        ),
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Download detected video",
                                tint = AuroraCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Video (${uiState.detectedVideos.size})",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // One-handed compact auto-hide bottom bar
            AnimatedVisibility(
                visible = isBottomBarVisible,
                enter = if (reducedMotion) {
                    fadeIn(SwifraMotion.reducedMotionTween())
                } else {
                    slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = SwifraMotion.snappySpring()
                    ) + fadeIn(SwifraMotion.enterTween())
                },
                exit = if (reducedMotion) {
                    fadeOut(SwifraMotion.reducedMotionTween())
                } else {
                    slideOutVertically(
                        targetOffsetY = { it },
                        animationSpec = SwifraMotion.exitTween()
                    ) + fadeOut(SwifraMotion.exitTween())
                }
            ) {
                OneHandedBottomBar(
                    isIncognito = uiState.activeTab.isIncognito,
                    canGoBack = uiState.activeTab.canGoBack,
                    canGoForward = uiState.activeTab.canGoForward,
                    tabCount = uiState.tabs.size,
                    onBack = { webViewRef?.goBack() },
                    onForward = { webViewRef?.goForward() },
                    onHome = { viewModel.goHome() },
                    onOpenTabs = { showTabSwitcher = true },
                    onOpenMenu = { showMenuSheet = true }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 62.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(14.dp),
                containerColor = Color(0xFF131C31),
                contentColor = Color(0xFFF1F5F9),
                actionColor = AuroraCyan
            )
        }

        // Fullscreen HTML5 Custom Video View overlay (for embedded web players) with UC-style middle-right Download button
        customFullscreenView?.let { fsView ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            setBackgroundColor(android.graphics.Color.BLACK)
                            (fsView.parent as? ViewGroup)?.removeView(fsView)
                            addView(
                                fsView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // UC-style floating middle-right Download button on fullscreen browser video (auto-downloads active video)
                Surface(
                    onClick = {
                        val activeVideo = uiState.detectedVideos.firstOrNull()
                        if (activeVideo != null) {
                            val bestQuality = activeVideo.qualities.firstOrNull()
                            if (bestQuality != null) {
                                viewModel.startVideoDownload(
                                    context = appContext,
                                    video = activeVideo,
                                    quality = bestQuality,
                                    destination = DownloadDestination.PUBLIC_DOWNLOADS
                                )
                            }
                        } else {
                            webViewRef?.evaluateJavascript(VideoSnifferScript.VIDEO_SNIFFER_JS, null)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Play the video to start downloading")
                            }
                        }
                    },
                    shape = CircleShape,
                    color = ObsidianBg.copy(alpha = 0.82f),
                    border = BorderStroke(1.2.dp, AuroraCyan),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 14.dp)
                        .size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download video",
                            tint = AuroraCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    // Sheets
    if (showTabSwitcher) {
        TabSwitcherSheet(
            tabs = uiState.tabs,
            activeTabId = uiState.activeTab.id,
            recentlyClosedTab = uiState.recentlyClosedTab,
            onSelectTab = viewModel::selectTab,
            onCloseTab = viewModel::closeTab,
            onAddTab = { incognito -> viewModel.addNewTab(incognito = incognito) },
            onUndoCloseTab = viewModel::undoCloseTab,
            onDismiss = { showTabSwitcher = false }
        )
    }

    if (showMenuSheet) {
        BrowserMenuSheet(
            adBlockEnabled = uiState.adBlockEnabled,
            blockedAdsCount = uiState.blockedAdsCount,
            readerModeEnabled = uiState.readerModeEnabled,
            desktopModeEnabled = uiState.desktopModeEnabled,
            amoledDarkEnabled = uiState.amoledDarkEnabled,
            onOpenBookmarks = { activeOverlay = ActiveOverlayScreen.BOOKMARKS },
            onOpenHistory = { activeOverlay = ActiveOverlayScreen.HISTORY },
            onOpenPasswords = { activeOverlay = ActiveOverlayScreen.PASSWORDS },
            onOpenAddresses = { activeOverlay = ActiveOverlayScreen.ADDRESSES },
            onOpenDownloads = { activeOverlay = ActiveOverlayScreen.DOWNLOADS },
            onOpenPrivateVault = { activeOverlay = ActiveOverlayScreen.PRIVATE_VAULT },
            onOpenCloudSync = { activeOverlay = ActiveOverlayScreen.CLOUD_SYNC },
            onToggleReaderMode = viewModel::toggleReaderMode,
            onToggleDesktopMode = viewModel::toggleDesktopMode,
            onToggleAmoledDark = viewModel::toggleAmoledDark,
            onToggleAdBlock = viewModel::toggleAdBlock,
            onFindInPage = { viewModel.toggleFindInPage(true) },
            onSavePdf = { /* Triggers PrintManager PDF export */ },
            onOpenSettings = { activeOverlay = ActiveOverlayScreen.CLOUD_SYNC },
            onExitApp = { activity?.finishAndRemoveTask() },
            onDismiss = { showMenuSheet = false }
        )
    }

    pendingDuplicateVideo?.let { (dupVideo, dupQuality, dupDest) ->
        AlertDialog(
            onDismissRequest = { pendingDuplicateVideo = null },
            containerColor = Color(0xFF131C31),
            titleContentColor = Color(0xFFF1F5F9),
            textContentColor = Color(0xFF94A3B8),
            shape = RoundedCornerShape(18.dp),
            title = { Text("Duplicate File Detected") },
            text = {
                Text("\"${dupVideo.title}\" is already in your Downloads list. Do you want to download it again?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDuplicateVideo = null
                        viewModel.startVideoDownload(
                            context = appContext,
                            video = dupVideo,
                            quality = dupQuality,
                            destination = dupDest
                        )
                    }
                ) {
                    Text("Download Again", color = AuroraCyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDuplicateVideo = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Exit Swifra Browser?", fontWeight = FontWeight.Bold) },
            text = { Text("Do you want to close Swifra Browser?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitDialog = false
                        activity?.finishAndRemoveTask()
                    }
                ) {
                    Text("Exit", color = Color(0xFFF43F5E), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDetectedVideosSheet) {
        DetectedVideosSheet(
            videos = uiState.detectedVideos,
            onDownload = { video, quality, destination ->
                viewModel.startVideoDownload(appContext, video, quality, destination)
            },
            onPlayPreview = { video ->
                playingTitle = video.title
                playingUri = video.url
                playingPosterUrl = video.posterUrl
                playingRefererUrl = video.pageReferer.ifBlank { uiState.activeTab.url }
                activeOverlay = ActiveOverlayScreen.VIDEO_PLAYER
            },
            onDismiss = { showDetectedVideosSheet = false }
        )
    }
}

@Composable
private fun rememberPressScale(interactionSource: MutableInteractionSource): Float {
    val reducedMotion = LocalReducedMotion.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (!reducedMotion && isPressed) SwifraMotion.PressScale else 1f,
        animationSpec = SwifraMotion.pressSpring(),
        label = "pressScale"
    )
    return scale
}

@Composable
private fun TactileIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource)
    IconButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .size(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        content = content
    )
}

@Composable
private fun KineticAuroraProgressBar(
    progress: Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val shimmerOffset = if (reducedMotion) {
        0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "auroraShimmer")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 600f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "auroraOffset"
        )
        anim
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(AuroraCyan.copy(alpha = 0.14f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0.08f, 1f))
                .height(2.5.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(AuroraCyan, AuroraBlue, AuroraIndigo, AuroraCyan),
                        startX = shimmerOffset - 300f,
                        endX = shimmerOffset + 300f
                    )
                )
        )
    }
}

@Composable
private fun TopUrlBar(
    urlText: String,
    committedUrl: String = urlText,
    onUrlChange: (String) -> Unit,
    onUrlSubmit: () -> Unit,
    isIncognito: Boolean,
    isBookmarked: Boolean = false,
    onToggleBookmark: () -> Unit = {},
    isLoading: Boolean = false,
    progress: Float = 0f,
    onReloadOrStop: () -> Unit = {},
    onNewTab: () -> Unit,
    onSwipeTabDelta: (Int) -> Unit,
    initialFocused: Boolean = false,
    focusRequester: FocusRequester? = null,
    onFocusChanged: (Boolean) -> Unit = {}
) {
    var accumulatedDrag by remember { mutableFloatStateOf(0f) }
    var isUrlFocused by remember { mutableStateOf(initialFocused) }
    val reducedMotion = LocalReducedMotion.current

    val barSurfaceColor = if (isIncognito) Color(0xFF160F24) else MaterialTheme.colorScheme.surface
    val hairlineColor = if (isIncognito) {
        Color(0xFFA855F7).copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }
    val inputBorderColor = when {
        isUrlFocused -> AuroraCyan
        isIncognito -> Color(0xFFA855F7).copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(barSurfaceColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Compact 10.dp rounded URL / Search input (supports horizontal swipe-to-switch tabs)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(if (isUrlFocused) 1.5.dp else 1.dp, inputBorderColor),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (accumulatedDrag > 90f) onSwipeTabDelta(-1)
                                else if (accumulatedDrag < -90f) onSwipeTabDelta(1)
                                accumulatedDrag = 0f
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                accumulatedDrag += dragAmount
                            }
                        )
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 10.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isHttps = urlText.startsWith("https://")
                    Icon(
                        imageVector = if (isHttps) Icons.Rounded.Lock else Icons.Rounded.Search,
                        contentDescription = if (isHttps) "Secure HTTPS" else "Search",
                        tint = if (isHttps) Color(0xFF10B981) else AuroraCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = urlText,
                        onValueChange = onUrlChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp
                        ),
                        cursorBrush = SolidColor(AuroraCyan),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { onUrlSubmit() }),
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                                else Modifier
                            )
                            .onFocusChanged {
                                isUrlFocused = it.isFocused
                                onFocusChanged(it.isFocused)
                            },
                        decorationBox = { inner ->
                            if (urlText.isEmpty()) {
                                Text(
                                    text = if (isIncognito) "Search privately..." else "Search or enter URL...",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 14.sp
                                )
                            }
                            inner()
                        }
                    )
                    AnimatedVisibility(
                        visible = isUrlFocused && urlText.isNotEmpty(),
                        enter = if (reducedMotion) {
                            fadeIn(SwifraMotion.reducedMotionTween())
                        } else {
                            scaleIn(SwifraMotion.snappySpring()) + fadeIn(SwifraMotion.enterTween())
                        },
                        exit = if (reducedMotion) {
                            fadeOut(SwifraMotion.reducedMotionTween())
                        } else {
                            scaleOut(SwifraMotion.exitTween()) + fadeOut(SwifraMotion.exitTween())
                        }
                    ) {
                        IconButton(
                            onClick = { onUrlChange("") },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear URL",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = !isUrlFocused,
                        enter = if (reducedMotion) {
                            fadeIn(SwifraMotion.reducedMotionTween())
                        } else {
                            scaleIn(SwifraMotion.snappySpring()) + fadeIn(SwifraMotion.enterTween())
                        },
                        exit = if (reducedMotion) {
                            fadeOut(SwifraMotion.reducedMotionTween())
                        } else {
                            scaleOut(SwifraMotion.exitTween()) + fadeOut(SwifraMotion.exitTween())
                        }
                    ) {
                        IconButton(
                            onClick = onReloadOrStop,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = if (isLoading) "Stop Loading" else "Reload",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            TactileIconButton(
                onClick = onToggleBookmark,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = "Bookmark page",
                    tint = if (isBookmarked) AuroraCyan else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            TactileIconButton(
                onClick = onNewTab,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "New Tab",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(
                visible = isUrlFocused || urlText.trim() != committedUrl.trim(),
                enter = if (reducedMotion) {
                    fadeIn(SwifraMotion.reducedMotionTween())
                } else {
                    fadeIn(SwifraMotion.enterTween()) + expandHorizontally(SwifraMotion.snappySpring())
                },
                exit = if (reducedMotion) {
                    fadeOut(SwifraMotion.reducedMotionTween())
                } else {
                    fadeOut(SwifraMotion.exitTween()) + shrinkHorizontally(SwifraMotion.exitTween())
                }
            ) {
                TactileIconButton(
                    onClick = onUrlSubmit,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(AuroraCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Go",
                            tint = AuroraCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Thin 1.dp bottom hairline divider
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(hairlineColor)
        )

        // Overlaid Kinetic Aurora progress bar at bottom edge — zero layout height shift
        AnimatedVisibility(
            visible = isLoading,
            enter = fadeIn(if (reducedMotion) SwifraMotion.reducedMotionTween() else SwifraMotion.enterTween()),
            exit = fadeOut(if (reducedMotion) SwifraMotion.reducedMotionTween() else SwifraMotion.exitTween()),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            KineticAuroraProgressBar(
                progress = progress,
                reducedMotion = reducedMotion
            )
        }
    }
}

@Composable
private fun OneHandedBottomBar(
    isIncognito: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val tabInteractionSource = remember { MutableInteractionSource() }
    val tabScale = rememberPressScale(tabInteractionSource)
    val barSurfaceColor = if (isIncognito) Color(0xFF160F24) else MaterialTheme.colorScheme.surface
    val hairlineColor = if (isIncognito) {
        Color(0xFFA855F7).copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }

    Surface(
        color = barSurfaceColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Thin 1.dp top hairline divider
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(hairlineColor)
            )
            // Compact edge-to-edge action row (fixed 52.dp height): Back, Forward, Home, Tab Counter, Menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TactileIconButton(onClick = onBack, enabled = canGoBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                TactileIconButton(onClick = onForward, enabled = canGoForward) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward")
                }
                TactileIconButton(onClick = onHome) {
                    Icon(Icons.Rounded.Home, contentDescription = "Home")
                }
                // Tab counter badge (44dp touch target)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            scaleX = tabScale
                            scaleY = tabScale
                        }
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = tabInteractionSource,
                            indication = null,
                            onClick = onOpenTabs
                        )
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface),
                        color = Color.Transparent,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (tabCount > 99) "∞" else tabCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                TactileIconButton(onClick = onOpenMenu) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Menu")
                }
            }
        }
    }
}

private data class UrlSuggestionItem(
    val title: String,
    val url: String,
    val isBookmark: Boolean
)

@Composable
private fun UrlSuggestionsOverlay(
    query: String,
    committedUrl: String,
    history: List<HistoryEntity>,
    bookmarks: List<BookmarkEntity>,
    onSelectUrl: (String) -> Unit,
    onAutofillUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val trimmedQuery = query.trim()
    val showAllRecent = trimmedQuery.isEmpty() || trimmedQuery.equals(committedUrl.trim(), ignoreCase = true)

    val suggestions = remember(trimmedQuery, showAllRecent, history, bookmarks) {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<UrlSuggestionItem>()

        fun matches(title: String, url: String): Boolean {
            if (showAllRecent) return true
            return title.contains(trimmedQuery, ignoreCase = true) ||
                url.contains(trimmedQuery, ignoreCase = true)
        }

        for (b in bookmarks) {
            if (b.url.isNotBlank() && matches(b.title, b.url) && seen.add(b.url)) {
                result += UrlSuggestionItem(
                    title = b.title.ifBlank { b.url },
                    url = b.url,
                    isBookmark = true
                )
            }
            if (result.size >= 12) break
        }
        for (h in history) {
            if (h.url.isNotBlank() && matches(h.title, h.url) && seen.add(h.url)) {
                result += UrlSuggestionItem(
                    title = h.title.ifBlank { h.url },
                    url = h.url,
                    isBookmark = false
                )
            }
            if (result.size >= 15) break
        }
        result
    }

    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.98f),
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (suggestions.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (trimmedQuery.isNotEmpty()) onSelectUrl(trimmedQuery)
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = AuroraCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = if (trimmedQuery.isEmpty()) "Start typing a URL or search query"
                        else "Search \"$trimmedQuery\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    lazyItems(suggestions, key = { it.url }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectUrl(item.url) }
                                .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (item.isBookmark) AuroraCyan.copy(alpha = 0.14f)
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (item.isBookmark) Icons.Rounded.Bookmark else Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = if (item.isBookmark) AuroraCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onAutofillUrl(item.url) },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NorthWest,
                                    contentDescription = "Autofill URL",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f),
                            modifier = Modifier.padding(start = 62.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedDialHomeScreen(
    isIncognito: Boolean,
    adBlockEnabled: Boolean = true,
    blockedAdsCount: Int,
    speedDialItems: List<SpeedDialItem>,
    recentHistory: List<HistoryEntity> = emptyList(),
    onSearchPillClick: () -> Unit = {},
    onToggleAdBlock: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onSelectUrl: (String) -> Unit
) {
    var showRecently by remember { mutableStateOf(true) }
    val scrollState = rememberScrollState()
    val recentFour = remember(recentHistory) { recentHistory.take(4) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(14.dp))

        // Centered Swifra Browser Brand Title
        Text(
            text = if (isIncognito) "Swifra Incognito" else "Swifra Browser",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
            color = if (isIncognito) Color(0xFFA855F7) else AuroraCyan
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = Color(0xFF10B981),
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (isIncognito) "Private session • Zero local history"
                else "Fast & Private • $blockedAdsCount trackers blocked",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(20.dp))

        // Prominent UC-style Search / URL Pill
        Surface(
            onClick = onSearchPillClick,
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
            border = BorderStroke(
                1.dp,
                if (isIncognito) Color(0xFFA855F7).copy(alpha = 0.4f)
                else AuroraCyan.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (isIncognito) Color(0xFFA855F7).copy(alpha = 0.2f)
                            else AuroraCyan.copy(alpha = 0.18f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "S",
                        color = if (isIncognito) Color(0xFFA855F7) else AuroraCyan,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (isIncognito) "Search privately or enter URL" else "Search or Enter URL",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = if (isIncognito) Color(0xFFA855F7) else AuroraCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // 5 Quick-Tool Icon Row: Shield, Downloader, Vault, History, Bookmark
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            HomeQuickToolItem(
                icon = Icons.Rounded.Shield,
                label = "Shield",
                tint = if (adBlockEnabled) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onToggleAdBlock,
                modifier = Modifier.weight(1f)
            )
            HomeQuickToolItem(
                icon = Icons.Rounded.Download,
                label = "Downloads",
                tint = AuroraCyan,
                onClick = onOpenDownloads,
                modifier = Modifier.weight(1f)
            )
            HomeQuickToolItem(
                icon = Icons.Rounded.Lock,
                label = "Vault",
                tint = Color(0xFFF59E0B),
                onClick = onOpenVault,
                modifier = Modifier.weight(1f)
            )
            HomeQuickToolItem(
                icon = Icons.Rounded.History,
                label = "History",
                tint = AuroraBlue,
                onClick = onOpenHistory,
                modifier = Modifier.weight(1f)
            )
            HomeQuickToolItem(
                icon = Icons.Rounded.Bookmark,
                label = "Bookmarks",
                tint = AuroraIndigo,
                onClick = onOpenBookmarks,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(22.dp))

        // Speed Dial Grid (4 columns, 2 rows)
        val rows = remember(speedDialItems) { speedDialItems.chunked(4) }
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { item ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectUrl(item.url) }
                                .padding(vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .background(Color(item.badgeColorHex), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = item.badgeLetter,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    repeat(4 - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Dynamic "Recently" Card (with eye toggle to hide/show last 4 visited pages)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Recently",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = { showRecently = !showRecently },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = if (showRecently) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = if (showRecently) "Hide recently visited" else "Show recently visited",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showRecently) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (recentFour.isEmpty()) {
                            Text(
                                text = "Pages you visit will appear here for quick access.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            recentFour.forEachIndexed { index, entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectUrl(entry.url) }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = AuroraCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title.ifBlank { entry.url },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = entry.url,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (index < recentFour.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun HomeQuickToolItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BrowserStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = AuroraCyan, modifier = Modifier.size(52.dp))
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(
                containerColor = AuroraCyan,
                contentColor = ObsidianBg
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(actionLabel, fontWeight = FontWeight.Bold)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SwifraWebViewContainer(
    url: String,
    desktopMode: Boolean,
    surfaceColorArgb: Int,
    onWebViewReady: (WebView) -> Unit,
    onPageStarted: () -> Unit,
    onProgressChanged: (Int) -> Unit,
    onMetadataUpdated: (String?, String?, Boolean, Boolean) -> Unit,
    onPageError: (String, Boolean) -> Unit,
    onScrollDirectionChanged: (Boolean) -> Unit,
    onVideoDetected: (DetectedVideoUi) -> Unit,
    onFileDownloadRequested: (String, String?, String?, String?, Long) -> Unit,
    onShowCustomView: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onHideCustomView: () -> Unit
) {
    val mobileChromeUa =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
    val desktopChromeUa =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

    var lastRequestedUrl by remember { mutableStateOf("") }
    var lastPageUrl by remember { mutableStateOf(url) }
    var lastDesktopMode by remember { mutableStateOf(desktopMode) }

    AndroidView(
        factory = { context ->
            val mainHandler = Handler(Looper.getMainLooper())
            WebView(context).apply {
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                setBackgroundColor(surfaceColorArgb)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.loadsImagesAutomatically = true
                settings.blockNetworkImage = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.userAgentString = if (desktopMode) desktopChromeUa else mobileChromeUa
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                var lastPageTitle = ""
                val defaultUa = settings.userAgentString.orEmpty()

                val jsBridge = SwifraJsBridge(
                    defaultUserAgentProvider = { defaultUa },
                    currentPageUrlProvider = { lastPageUrl },
                    currentPageTitleProvider = { lastPageTitle },
                    onMediaFound = { media ->
                        val isHls = media.format == MediaFormat.HLS
                        val durationText = if (media.durationSeconds > 0) {
                            val totalSec = media.durationSeconds.toLong()
                            "%02d:%02d".format(totalSec / 60, totalSec % 60)
                        } else {
                            if (isHls) "HLS" else "Video"
                        }
                        val detected = DetectedVideoUi(
                            id = media.id,
                            title = media.title.ifBlank { "Video" },
                            url = media.url,
                            mimeType = media.mimeType,
                            isHls = isHls,
                            qualities = listOf(
                                VideoQualityOption(
                                    label = if (isHls) "HLS Best" else "Original",
                                    resolution = if (isHls) "Adaptive" else "Direct",
                                    estimatedSize = if (isHls) "Stream" else "Direct MP4",
                                    streamUrl = media.url
                                )
                            ),
                            durationLabel = durationText,
                            posterUrl = media.posterUrl,
                            pageReferer = media.pageUrl,
                            headers = media.headers
                        )
                        mainHandler.post { onVideoDetected(detected) }
                    }
                )
                addJavascriptInterface(jsBridge, VideoSnifferScript.JS_BRIDGE_NAME)

                setDownloadListener { downloadUrl, userAgent, contentDisposition, mimetype, contentLength ->
                    mainHandler.post {
                        onFileDownloadRequested(downloadUrl, userAgent, contentDisposition, mimetype, contentLength)
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgressChanged(newProgress)
                    }

                    override fun onPermissionRequest(request: PermissionRequest?) {
                        if (request == null) return
                        val protectedMedia = request.resources.filter {
                            it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                        }
                        if (protectedMedia.isNotEmpty()) {
                            request.grant(protectedMedia.toTypedArray())
                        } else {
                            request.deny()
                        }
                    }

                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        if (view != null && callback != null) {
                            mainHandler.post { onShowCustomView(view, callback) }
                        }
                    }

                    override fun onHideCustomView() {
                        mainHandler.post { onHideCustomView() }
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        if (!url.isNullOrBlank()) {
                            lastPageUrl = url
                        }
                        mainHandler.post { onPageStarted() }
                        onProgressChanged(15)
                    }

                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                        super.doUpdateVisitedHistory(view, url, isReload)
                        if (!url.isNullOrBlank()) {
                            lastPageUrl = url
                        }
                    }

                    override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                        if (!finishedUrl.isNullOrBlank()) {
                            lastPageUrl = finishedUrl
                        }
                        if (!view?.title.isNullOrBlank()) lastPageTitle = view?.title.orEmpty()
                        onProgressChanged(100)
                        onMetadataUpdated(
                            view?.title,
                            finishedUrl,
                            view?.canGoBack() == true,
                            view?.canGoForward() == true
                        )
                        view?.evaluateJavascript(VideoSnifferScript.VIDEO_SNIFFER_JS, null)
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        if (request != null) {
                            jsBridge.inspectInterceptedRequest(request)
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            val desc = error?.description?.toString() ?: "Unable to load page"
                            val isOffline = desc.contains("INTERNET_DISCONNECTED", ignoreCase = true) ||
                                desc.contains("NAME_NOT_RESOLVED", ignoreCase = true)
                            onPageError(desc, isOffline)
                        }
                    }
                }
                setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                    if (scrollY - oldScrollY > 24) onScrollDirectionChanged(true)
                    else if (oldScrollY - scrollY > 24) onScrollDirectionChanged(false)
                }
                onWebViewReady(this)
                if (url.isNotBlank()) {
                    lastRequestedUrl = url
                    loadUrl(url)
                }
            }
        },
        update = { webView ->
            if (desktopMode != lastDesktopMode) {
                lastDesktopMode = desktopMode
                webView.settings.userAgentString = if (desktopMode) desktopChromeUa else mobileChromeUa
            }
            if (url.isNotBlank() && url != lastRequestedUrl && url != lastPageUrl) {
                lastRequestedUrl = url
                if (webView.url != url) {
                    webView.loadUrl(url)
                }
            } else if (url == lastPageUrl) {
                lastRequestedUrl = url
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Preview(showBackground = true)
@Composable
private fun TopUrlBarIdlePreview() {
    SwifraTheme(darkTheme = true) {
        TopUrlBar(
            urlText = "",
            onUrlChange = {},
            onUrlSubmit = {},
            isIncognito = false,
            onNewTab = {},
            onSwipeTabDelta = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TopUrlBarFocusedPreview() {
    SwifraTheme(darkTheme = true) {
        TopUrlBar(
            urlText = "https://example.com",
            onUrlChange = {},
            onUrlSubmit = {},
            isIncognito = false,
            onNewTab = {},
            onSwipeTabDelta = {},
            initialFocused = true
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun OneHandedBottomBarPreview() {
    SwifraTheme(darkTheme = true) {
        OneHandedBottomBar(
            isIncognito = false,
            canGoBack = true,
            canGoForward = false,
            tabCount = 3,
            onBack = {},
            onForward = {},
            onHome = {},
            onOpenTabs = {},
            onOpenMenu = {}
        )
    }
}
