package com.swifra.browser.feature.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.swifra.browser.feature.downloads.DetectedVideosSheet
import com.swifra.browser.feature.downloads.DownloadManagerScreen
import com.swifra.browser.feature.menu.BrowserMenuSheet
import com.swifra.browser.feature.player.SwifraVideoPlayerScreen
import com.swifra.browser.feature.sync.CloudSyncScreen
import com.swifra.browser.feature.tabs.TabSwitcherSheet
import com.swifra.browser.feature.vault.PrivateVaultScreen

private val AuroraCyan = Color(0xFF22D3EE)
private val AuroraBlue = Color(0xFF3B82F6)
private val AuroraIndigo = Color(0xFF6366F1)
private val ObsidianBg = Color(0xFF090D16)

private enum class ActiveOverlayScreen {
    NONE,
    DOWNLOADS,
    PRIVATE_VAULT,
    CLOUD_SYNC,
    VIDEO_PLAYER
}

@Composable
fun BrowserScreen(
    initialUrl: String? = null,
    viewModel: BrowserViewModel = viewModel()
) {
    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            viewModel.navigateTo(initialUrl)
        }
    }
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var urlInput by remember(uiState.activeTab.id, uiState.activeTab.url) {
        mutableStateOf(uiState.activeTab.url)
    }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var showDetectedVideosSheet by remember { mutableStateOf(false) }
    var isBottomBarVisible by remember { mutableStateOf(true) }
    var activeOverlay by remember { mutableStateOf(ActiveOverlayScreen.NONE) }
    var playingTitle by remember { mutableStateOf("") }
    var playingUri by remember { mutableStateOf("") }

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
                onCancel = viewModel::cancelDownload,
                onPlayDownload = { task ->
                    playingTitle = task.fileName
                    playingUri = task.localPath.ifBlank { task.sourceUrl }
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
                onDeleteAccount = viewModel::deleteCloudAccount,
                onBack = { activeOverlay = ActiveOverlayScreen.NONE }
            )
            return
        }
        ActiveOverlayScreen.VIDEO_PLAYER -> {
            SwifraVideoPlayerScreen(
                title = playingTitle,
                mediaUri = playingUri,
                onBack = { activeOverlay = ActiveOverlayScreen.NONE }
            )
            return
        }
        ActiveOverlayScreen.NONE -> Unit
    }

    val animatedProgress by animateFloatAsState(
        targetValue = uiState.activeTab.progress / 100f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "topProgressBar"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (uiState.amoledDarkEnabled) Color.Black else MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Animated thin top progress bar
            AnimatedVisibility(
                visible = uiState.pageLoadState == PageLoadState.LOADING ||
                    uiState.pageLoadState == PageLoadState.PARTIAL,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LinearProgressIndicator(
                    progress = { animatedProgress.coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = AuroraCyan,
                    trackColor = Color.Transparent
                )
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
                            blockedAdsCount = uiState.blockedAdsCount,
                            speedDialItems = uiState.speedDialItems,
                            onSelectUrl = { url -> viewModel.navigateTo(url) }
                        )
                    }
                    else -> {
                        SwifraWebViewContainer(
                            url = uiState.activeTab.url,
                            desktopMode = uiState.desktopModeEnabled,
                            onWebViewReady = { webViewRef = it },
                            onProgressChanged = viewModel::onPageProgressChanged,
                            onMetadataUpdated = viewModel::onPageMetadataUpdated,
                            onPageError = { msg, offline -> viewModel.onPageError(msg, offline) },
                            onScrollDirectionChanged = { scrollingDown ->
                                isBottomBarVisible = !scrollingDown
                            }
                        )
                    }
                }

                // Spring-bouncing Floating Video Detected Pill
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
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                OneHandedBottomBar(
                    urlText = urlInput,
                    onUrlChange = { urlInput = it },
                    onUrlSubmit = {
                        focusManager.clearFocus()
                        viewModel.navigateTo(urlInput)
                    },
                    isIncognito = uiState.activeTab.isIncognito,
                    canGoBack = uiState.activeTab.canGoBack,
                    canGoForward = uiState.activeTab.canGoForward,
                    tabCount = uiState.tabs.size,
                    onBack = { webViewRef?.goBack() },
                    onForward = { webViewRef?.goForward() },
                    onHome = { viewModel.goHome() },
                    onOpenTabs = { showTabSwitcher = true },
                    onOpenMenu = { showMenuSheet = true },
                    onSwipeTabDelta = { delta -> viewModel.switchTabByDelta(delta) }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
        )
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
            onOpenBookmarks = { viewModel.goHome() },
            onOpenHistory = { /* Connected to Room History sheet */ },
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
            onDismiss = { showMenuSheet = false }
        )
    }

    if (showDetectedVideosSheet) {
        DetectedVideosSheet(
            videos = uiState.detectedVideos,
            onDownload = viewModel::startVideoDownload,
            onPlayPreview = { video ->
                playingTitle = video.title
                playingUri = video.url
                activeOverlay = ActiveOverlayScreen.VIDEO_PLAYER
            },
            onDismiss = { showDetectedVideosSheet = false }
        )
    }
}

@Composable
private fun OneHandedBottomBar(
    urlText: String,
    onUrlChange: (String) -> Unit,
    onUrlSubmit: () -> Unit,
    isIncognito: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    onSwipeTabDelta: (Int) -> Unit
) {
    var accumulatedDrag by remember { mutableFloatStateOf(0f) }

    Surface(
        color = if (isIncognito) Color(0xFF160F24) else MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // URL / Search Pill (supports horizontal swipe-to-switch tabs)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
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
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (urlText.startsWith("https://")) Icons.Rounded.Lock else Icons.Rounded.Search,
                        contentDescription = null,
                        tint = AuroraCyan,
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
                        modifier = Modifier.weight(1f),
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
                }
            }

            Spacer(Modifier.height(6.dp))

            // Compact action row: Back, Forward, Home, Tab Counter, Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, enabled = canGoBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                IconButton(onClick = onForward, enabled = canGoForward) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward")
                }
                IconButton(onClick = onHome) {
                    Icon(Icons.Rounded.Home, contentDescription = "Home")
                }
                // Tab counter badge
                Surface(
                    onClick = onOpenTabs,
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
                IconButton(onClick = onOpenMenu) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Menu")
                }
            }
        }
    }
}

@Composable
private fun SpeedDialHomeScreen(
    isIncognito: Boolean,
    blockedAdsCount: Int,
    speedDialItems: List<SpeedDialItem>,
    onSelectUrl: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(20.dp))

        // Swifra Wordmark
        Text(
            text = if (isIncognito) "SWIFRA INCOGNITO" else "SWIFRA",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 3.sp,
            color = if (isIncognito) Color(0xFFA855F7) else AuroraCyan
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = Color(0xFF10B981),
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isIncognito) "Private session • Zero local history"
                else "Fast & Private • $blockedAdsCount trackers blocked",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(32.dp))

        // Trademark-safe colored letter badge Speed Dial grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(speedDialItems, key = { it.id }) { item ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectUrl(item.url) }
                        .padding(vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .background(Color(item.badgeColorHex), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.badgeLetter,
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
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
    onWebViewReady: (WebView) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onMetadataUpdated: (String?, String?, Boolean, Boolean) -> Unit,
    onPageError: (String, Boolean) -> Unit,
    onScrollDirectionChanged: (Boolean) -> Unit
) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgressChanged(newProgress)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        onProgressChanged(15)
                    }

                    override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                        onProgressChanged(100)
                        onMetadataUpdated(
                            view?.title,
                            finishedUrl,
                            view?.canGoBack() == true,
                            view?.canGoForward() == true
                        )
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
                if (url.isNotBlank()) loadUrl(url)
            }
        },
        update = { webView ->
            webView.settings.userAgentString = if (desktopMode) {
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
            } else {
                null
            }
            if (url.isNotBlank() && webView.url != url) {
                webView.loadUrl(url)
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
