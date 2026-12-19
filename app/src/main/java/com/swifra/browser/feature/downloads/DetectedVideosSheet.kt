package com.swifra.browser.feature.downloads

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.swifra.browser.feature.browser.DetectedVideoUi
import com.swifra.browser.feature.browser.DownloadDestination
import com.swifra.browser.feature.browser.VideoQualityOption

private val AuroraCyan = Color(0xFF22D3EE)
private val VaultAmber = Color(0xFFF59E0B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetectedVideosSheet(
    videos: List<DetectedVideoUi>,
    onDownload: (DetectedVideoUi, VideoQualityOption, DownloadDestination) -> Unit,
    onPlayPreview: (DetectedVideoUi) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Detected Videos (${videos.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Choose quality & destination. DRM-protected and restricted sites are automatically skipped.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))

            if (videos.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("No downloadable videos detected on this page")
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(videos, key = { it.id }) { video ->
                        DetectedVideoCard(
                            video = video,
                            onDownload = { quality, destination ->
                                onDownload(video, quality, destination)
                                onDismiss()
                            },
                            onPlayPreview = {
                                onDismiss()
                                onPlayPreview(video)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetectedVideoCard(
    video: DetectedVideoUi,
    onDownload: (VideoQualityOption, DownloadDestination) -> Unit,
    onPlayPreview: () -> Unit
) {
    var selectedQuality by remember(video.id) {
        mutableStateOf(video.qualities.first())
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${if (video.isHls) "HLS Stream" else video.mimeType.uppercase()} • ${video.durationLabel} • ${selectedQuality.estimatedSize}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onPlayPreview) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Preview video",
                        tint = AuroraCyan
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Quality & Format selector chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(video.qualities) { option ->
                    val isSelected = option.label == selectedQuality.label
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedQuality = option },
                        label = {
                            Text(
                                text = "${option.label} (${option.estimatedSize})",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AuroraCyan.copy(alpha = 0.2f),
                            selectedLabelColor = AuroraCyan
                        )
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Dual destination buttons: Save to Downloads vs Save to Private Vault
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onDownload(selectedQuality, DownloadDestination.PUBLIC_DOWNLOADS) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AuroraCyan,
                        contentColor = Color(0xFF090D16)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Downloads", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { onDownload(selectedQuality, DownloadDestination.PRIVATE_VAULT) },
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, VaultAmber.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = VaultAmber),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Private Vault", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
