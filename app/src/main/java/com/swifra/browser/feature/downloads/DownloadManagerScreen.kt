package com.swifra.browser.feature.downloads

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    onCancel: (String) -> Unit,
    onPlayDownload: (DownloadTaskUi) -> Unit,
    onBack: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(DownloadFilter.ALL) }

    val filteredDownloads = remember(downloads, selectedFilter) {
        when (selectedFilter) {
            DownloadFilter.ALL -> downloads
            DownloadFilter.ACTIVE -> downloads.filter {
                it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.PAUSED ||
                    it.status == DownloadStatus.QUEUED
            }
            DownloadFilter.COMPLETED -> downloads.filter { it.status == DownloadStatus.COMPLETED }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Download Manager", fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isOffline) "Offline — active downloads paused"
                            else "Multi-threaded 4x accelerated engine",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOffline) VaultAmber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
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
                modifier = Modifier.padding(vertical = 8.dp)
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
                            text = "Detected videos and files you download will appear here with pause/resume support.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredDownloads, key = { it.id }) { task ->
                        DownloadItemCard(
                            task = task,
                            onPauseResume = { onPauseResume(task.id) },
                            onCancel = { onCancel(task.id) },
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
    onPauseResume: () -> Unit,
    onCancel: () -> Unit,
    onPlay: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = task.progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "downloadProgress"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (task.destination == DownloadDestination.PRIVATE_VAULT) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Private Vault",
                                tint = VaultAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = task.fileName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append(task.qualityLabel)
                            append(" • ")
                            when (task.status) {
                                DownloadStatus.DOWNLOADING -> append("${(task.progress * 100).toInt()}% • ${task.speedLabel}")
                                DownloadStatus.PAUSED -> append("Paused at ${(task.progress * 100).toInt()}%")
                                DownloadStatus.COMPLETED -> append("Completed")
                                DownloadStatus.FAILED -> append(task.errorMessage ?: "Download failed")
                                DownloadStatus.QUEUED -> append("Queued")
                                DownloadStatus.CANCELED -> append("Canceled")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = when (task.status) {
                            DownloadStatus.COMPLETED -> EmeraldSafe
                            DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                when (task.status) {
                    DownloadStatus.COMPLETED -> {
                        IconButton(onClick = onPlay) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play video",
                                tint = AuroraCyan
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Completed",
                            tint = EmeraldSafe,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DownloadStatus.FAILED -> {
                        IconButton(onClick = onPauseResume) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Retry",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    else -> {
                        IconButton(onClick = onPauseResume) {
                            Icon(
                                imageVector = if (task.status == DownloadStatus.DOWNLOADING) Icons.Rounded.Pause
                                else Icons.Rounded.PlayArrow,
                                contentDescription = if (task.status == DownloadStatus.DOWNLOADING) "Pause" else "Resume",
                                tint = AuroraCyan
                            )
                        }
                        IconButton(onClick = onCancel) {
                            Icon(
                                imageVector = Icons.Rounded.Cancel,
                                contentDescription = "Cancel",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (task.status != DownloadStatus.COMPLETED) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp),
                    color = if (task.status == DownloadStatus.PAUSED) VaultAmber else AuroraCyan,
                    trackColor = MaterialTheme.colorScheme.background.copy(alpha = 0.5f)
                )
            }
        }
    }
}
