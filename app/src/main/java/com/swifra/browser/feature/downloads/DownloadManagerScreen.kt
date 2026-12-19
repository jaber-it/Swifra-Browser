package com.swifra.browser.feature.downloads

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.swifra.browser.core.downloader.ExtractedThumbMeta
import com.swifra.browser.core.downloader.VideoThumbnailExtractor
import com.swifra.browser.feature.browser.DownloadDestination
import com.swifra.browser.feature.browser.DownloadStatus
import com.swifra.browser.feature.browser.DownloadTaskUi

private val AuroraCyan = Color(0xFF22D3EE)
private val EmeraldSafe = Color(0xFF10B981)
private val VaultAmber = Color(0xFFF59E0B)

private enum class DownloadFilter { ALL, ACTIVE, COMPLETED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadManagerScreen(
    downloads: List<DownloadTaskUi>,
    isOffline: Boolean,
    onPauseResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRefreshUrl: (String) -> Unit,
    onPauseResumeSelected: (Set<String>) -> Unit,
    onRetrySelected: (Set<String>) -> Unit,
    onDeleteSelected: (Set<String>) -> Unit,
    onPlayDownload: (DownloadTaskUi) -> Unit,
    onBack: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(DownloadFilter.ALL) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val filteredDownloads = remember(downloads, selectedFilter) {
        when (selectedFilter) {
            DownloadFilter.ALL -> downloads
            DownloadFilter.ACTIVE -> downloads.filter {
                it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.PAUSED ||
                    it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.FAILED
            }
            DownloadFilter.COMPLETED -> downloads.filter { it.status == DownloadStatus.COMPLETED }
        }
    }

    val allSelected = filteredDownloads.isNotEmpty() &&
        filteredDownloads.all { it.id in selectedIds }

    Scaffold(
        modifier = Modifier.navigationBarsPadding(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Download Manager", fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isOffline) "Offline — active downloads paused"
                            else "3 concurrent • 6x range acceleration • Auto-retry",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOffline) VaultAmber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (filteredDownloads.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                selectedIds = if (allSelected) {
                                    emptySet()
                                } else {
                                    filteredDownloads.map { it.id }.toSet()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SelectAll,
                                contentDescription = "Select All",
                                tint = AuroraCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (allSelected) "Deselect All" else "Select All",
                                color = AuroraCyan,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                DownloadFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                when (filter) {
                                    DownloadFilter.ALL -> "All (${downloads.size})"
                                    DownloadFilter.ACTIVE -> "Active"
                                    DownloadFilter.COMPLETED -> "Completed"
                                }
                            )
                        }
                    )
                }
            }

            // Batch Action Toolbar when >= 1 item is selected
            AnimatedVisibility(visible = selectedIds.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AuroraCyan.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AuroraCyan.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${selectedIds.size} selected",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = AuroraCyan
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onPauseResumeSelected(selectedIds) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Pause,
                                    contentDescription = "Pause/Resume Selected",
                                    tint = AuroraCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRetrySelected(selectedIds) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry Selected",
                                    tint = AuroraCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    onDeleteSelected(selectedIds)
                                    selectedIds = emptySet()
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete Selected",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (filteredDownloads.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = AuroraCyan,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "No downloads yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Detected videos and files you download will appear here with 6x range acceleration and auto-retry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredDownloads, key = { it.id }) { task ->
                        val isChecked = task.id in selectedIds
                        DownloadItemCard(
                            task = task,
                            isSelected = isChecked,
                            onToggleSelect = {
                                selectedIds = if (isChecked) selectedIds - task.id else selectedIds + task.id
                            },
                            onPauseResume = { onPauseResume(task.id) },
                            onRetry = { onRetry(task.id) },
                            onRefreshUrl = {
                                val target = task.sourcePageUrl.ifBlank { task.sourceUrl }
                                if (target.isNotBlank()) onRefreshUrl(target)
                            },
                            onCancel = {
                                selectedIds = selectedIds - task.id
                                onCancel(task.id)
                            },
                            onPlay = { onPlayDownload(task) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadItemCard(
    task: DownloadTaskUi,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onPauseResume: () -> Unit,
    onRetry: () -> Unit,
    onRefreshUrl: () -> Unit,
    onCancel: () -> Unit,
    onPlay: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var showMenu by remember { mutableStateOf(false) }
    val animatedProgress by animateFloatAsState(
        targetValue = task.progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "downloadProgress"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = if (isSelected) BorderStroke(1.5.dp, AuroraCyan) else null
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    colors = CheckboxDefaults.colors(checkedColor = AuroraCyan)
                )

                // Video thumbnail preview
                Box(
                    modifier = Modifier
                        .width(54.dp)
                        .height(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0F172A), Color(0xFF1E293B))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val ctx = LocalContext.current
                    var extractedThumb by remember(task.localPath) {
                        mutableStateOf(
                            if (task.localPath.isNotBlank()) VideoThumbnailExtractor.peek("${task.localPath}:${task.fileName}") else null
                        )
                    }
                    LaunchedEffect(task.localPath, task.status) {
                        if (task.localPath.isNotBlank() && extractedThumb?.image == null) {
                            extractedThumb = VideoThumbnailExtractor.load(ctx, task.localPath, task.fileName)
                        }
                    }

                    val thumbBmp = extractedThumb?.image
                    if (thumbBmp != null) {
                        Image(
                            bitmap = thumbBmp,
                            contentDescription = "Video thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (task.thumbnailUrl.isNotBlank()) {
                        AsyncImage(
                            model = task.thumbnailUrl,
                            contentDescription = "Download thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = AuroraCyan.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (task.destination == DownloadDestination.PRIVATE_VAULT) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Private Vault",
                                tint = VaultAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = task.fileName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    val sizeSummary = buildSizeAndRemaining(task.bytesDownloaded, task.totalBytes, task.status)
                    Text(
                        text = buildString {
                            if (sizeSummary.isNotBlank()) {
                                append(sizeSummary)
                                append(" • ")
                            }
                            when (task.status) {
                                DownloadStatus.DOWNLOADING -> append("${(task.progress * 100).toInt()}% • ${task.speedLabel}")
                                DownloadStatus.PAUSED -> append("Paused")
                                DownloadStatus.COMPLETED -> append("Completed")
                                DownloadStatus.FAILED -> append(task.errorMessage ?: "Failed")
                                DownloadStatus.QUEUED -> append("Queued")
                                DownloadStatus.CANCELED -> append("Canceled")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = when (task.status) {
                            DownloadStatus.COMPLETED -> EmeraldSafe
                            DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (task.status == DownloadStatus.COMPLETED) {
                    IconButton(onClick = onPlay, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play video",
                            tint = AuroraCyan
                        )
                    }
                } else if (task.status == DownloadStatus.FAILED) {
                    IconButton(onClick = onRetry, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Retry",
                            tint = AuroraCyan
                        )
                    }
                }

                // 3-Dot More Options Menu
                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Play / Open") },
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                            onClick = { showMenu = false; onPlay() }
                        )
                        DropdownMenuItem(
                            text = { Text("Reload / Retry") },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                            onClick = { showMenu = false; onRetry() }
                        )
                        DropdownMenuItem(
                            text = { Text("Refresh URL (Open Source Site)") },
                            leadingIcon = { Icon(Icons.Rounded.OpenInBrowser, contentDescription = null) },
                            onClick = { showMenu = false; onRefreshUrl() }
                        )
                        DropdownMenuItem(
                            text = { Text(if (task.status == DownloadStatus.DOWNLOADING) "Pause" else "Resume") },
                            leadingIcon = {
                                Icon(
                                    if (task.status == DownloadStatus.DOWNLOADING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                showMenu = false
                                if (task.status == DownloadStatus.FAILED) onRetry() else onPauseResume()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Copy URL") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                clipboard.setText(AnnotatedString(task.sourceUrl))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            onClick = { showMenu = false; onCancel() }
                        )
                    }
                }
            }

            if (task.status != DownloadStatus.COMPLETED) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .height(5.dp),
                    color = if (task.status == DownloadStatus.PAUSED) VaultAmber else AuroraCyan,
                    trackColor = MaterialTheme.colorScheme.background.copy(alpha = 0.5f)
                )
            }
        }
    }
}

private fun buildSizeAndRemaining(downloaded: Long, total: Long, status: DownloadStatus): String {
    fun fmt(b: Long): String = when {
        b >= 1_073_741_824L -> String.format("%.2f GB", b / 1_073_741_824.0)
        b >= 1_048_576L -> String.format("%.1f MB", b / 1_048_576.0)
        b >= 1024L -> String.format("%.0f KB", b / 1024.0)
        b > 0L -> "$b B"
        else -> ""
    }
    if (status == DownloadStatus.COMPLETED) {
        val finalSize = if (total > 0L) fmt(total) else fmt(downloaded)
        return finalSize
    }
    val dlStr = fmt(downloaded)
    val totStr = fmt(total)
    val remaining = (total - downloaded).coerceAtLeast(0L)
    val remStr = if (total > 0L && remaining > 0L) "${fmt(remaining)} left" else ""
    return when {
        dlStr.isNotBlank() && totStr.isNotBlank() && remStr.isNotBlank() -> "$dlStr / $totStr ($remStr)"
        dlStr.isNotBlank() && totStr.isNotBlank() -> "$dlStr / $totStr"
        totStr.isNotBlank() -> totStr
        dlStr.isNotBlank() -> dlStr
        else -> ""
    }
}
