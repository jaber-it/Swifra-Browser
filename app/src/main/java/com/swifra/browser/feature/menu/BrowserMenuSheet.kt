package com.swifra.browser.feature.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val AuroraCyan = Color(0xFF22D3EE)
private val EmeraldSafe = Color(0xFF10B981)
private val RoseDestructive = Color(0xFFF43F5E)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    adBlockEnabled: Boolean,
    blockedAdsCount: Int,
    readerModeEnabled: Boolean,
    desktopModeEnabled: Boolean,
    amoledDarkEnabled: Boolean,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPasswords: () -> Unit,
    onOpenAddresses: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPrivateVault: () -> Unit,
    onOpenCloudSync: () -> Unit,
    onToggleReaderMode: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleAmoledDark: () -> Unit,
    onToggleAdBlock: () -> Unit,
    onFindInPage: () -> Unit,
    onSavePdf: () -> Unit,
    onOpenSettings: () -> Unit,
    onExitApp: () -> Unit = {},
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
            // AdBlock status pill
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onToggleAdBlock),
                shape = RoundedCornerShape(16.dp),
                color = if (adBlockEnabled) EmeraldSafe.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (adBlockEnabled) EmeraldSafe else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.size(10.dp))
                        Column {
                            Text(
                                text = if (adBlockEnabled) "Swifra Shield Active" else "Swifra Shield Paused",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$blockedAdsCount ads & trackers blocked this session",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = if (adBlockEnabled) "ON" else "OFF",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (adBlockEnabled) EmeraldSafe else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Row 1: Primary Destinations
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MenuTile(
                    icon = Icons.Rounded.Bookmark,
                    label = "Bookmarks",
                    onClick = { onDismiss(); onOpenBookmarks() },
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    icon = Icons.Rounded.History,
                    label = "History",
                    onClick = { onDismiss(); onOpenHistory() },
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    icon = Icons.Rounded.Download,
                    label = "Downloads",
                    onClick = { onDismiss(); onOpenDownloads() },
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    icon = Icons.Rounded.Lock,
                    label = "Vault",
                    onClick = { onDismiss(); onOpenPrivateVault() },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            // Row 2: Modes & Sync
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MenuTile(
                    icon = Icons.Rounded.CloudSync,
                    label = "Cloud Sync",
                    onClick = { onDismiss(); onOpenCloudSync() },
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    icon = Icons.Rounded.AutoStories,
                    label = "Reader",
                    isActive = readerModeEnabled,
                    onClick = { onToggleReaderMode(); onDismiss() },
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    icon = Icons.Rounded.DesktopWindows,
                    label = "Desktop",
                    isActive = desktopModeEnabled,
                    onClick = { onToggleDesktopMode(); onDismiss() },
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    icon = Icons.Rounded.DarkMode,
                    label = "AMOLED",
                    isActive = amoledDarkEnabled,
                    onClick = { onToggleAmoledDark(); onDismiss() },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            Spacer(Modifier.height(12.dp))

            // Row 3: Autofill & Page Utilities
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MenuTile(
                    icon = Icons.Rounded.Key,
                    label = "Passwords",
                    onClick = { onDismiss(); onOpenPasswords() },
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    icon = Icons.Rounded.LocationOn,
                    label = "Addresses",
                    onClick = { onDismiss(); onOpenAddresses() },
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    icon = Icons.Rounded.FindInPage,
                    label = "Find",
                    onClick = { onDismiss(); onFindInPage() },
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    icon = Icons.Rounded.Settings,
                    label = "Settings",
                    onClick = { onDismiss(); onOpenSettings() },
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    icon = Icons.Rounded.PowerSettingsNew,
                    label = "Exit",
                    tintOverride = RoseDestructive,
                    onClick = { onDismiss(); onExitApp() },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MenuTile(
    icon: ImageVector,
    label: String,
    isActive: Boolean = false,
    tintOverride: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTint = tintOverride ?: if (isActive) AuroraCyan else MaterialTheme.colorScheme.onSurface
    val containerColor = when {
        tintOverride != null -> tintOverride.copy(alpha = 0.16f)
        isActive -> AuroraCyan.copy(alpha = 0.2f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    color = containerColor,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = activeTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tintOverride ?: if (isActive) AuroraCyan else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (isActive || tintOverride != null) FontWeight.SemiBold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
