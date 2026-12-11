package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.auth.GoogleUserSession
import com.example.data.local.RemoteBackendType
import com.example.data.local.ShopSettings
import com.example.data.sync.SyncBadgeStatus
import com.example.data.sync.SyncStatusSnapshot
import com.example.domain.util.Formatters
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.TabularSmallStyle

/**
 * Compact, high-trust Sync & Google Account bottom sheet opened from the Deep Navy top app bar.
 * Shows the signed-in Google account, live connectivity & outbox queue, last sync timestamp,
 * Sync Now action, and Sync Mode toggle (Google Drive Auto-Sync vs. Custom Cloud Server).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncStatusBottomSheet(
    session: GoogleUserSession,
    syncStatus: SyncStatusSnapshot,
    settings: ShopSettings,
    onDismiss: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onGrantDriveAccess: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onSyncNow: () -> Unit,
    onSelectSyncMode: (useGoogleDrive: Boolean) -> Unit,
    onOpenFullSyncSettings: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    val isDriveMode = settings.remoteBackendType == RemoteBackendType.GOOGLE_DRIVE

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (syncStatus.isOnline) Icons.Filled.CloudSync else Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = if (syncStatus.isOnline) rokadColors.navyHeader else rokadColors.amber,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Cloud Sync & Google Account",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Continuous Android ↔ Web ledger sync",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Network Pill
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (syncStatus.isOnline) rokadColors.jamaTint else rokadColors.amberTint,
                    border = BorderStroke(1.dp, if (syncStatus.isOnline) rokadColors.jamaBorder else rokadColors.border)
                ) {
                    Text(
                        text = if (syncStatus.isOnline) "ONLINE" else "OFFLINE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = if (syncStatus.isOnline) rokadColors.jama else rokadColors.amber,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // 1. Google Account Identity Card
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = rokadColors.rowAlt,
                border = BorderStroke(1.dp, rokadColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (session.isSignedIn) {
                    val initials = session.displayName.trim()
                        .split(" ")
                        .take(2)
                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                        .joinToString("")
                        .ifEmpty { session.email.firstOrNull()?.uppercaseChar()?.toString() ?: "G" }

                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(rokadColors.navyHeader),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.displayName.ifBlank { "Google Account" },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = session.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onSignOutGoogle,
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("sync_sheet_sign_out_button")
                            ) {
                                Icon(Icons.Filled.Logout, contentDescription = "Sign out", modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sign Out", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        if (isDriveMode && !session.driveAuthorized) {
                            OutlinedButton(
                                onClick = onGrantDriveAccess,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, rokadColors.jamaBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .testTag("sync_sheet_grant_drive_button")
                            ) {
                                Icon(Icons.Filled.CloudDone, contentDescription = null, tint = rokadColors.jama, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Grant Google Drive Auto-Sync Permission",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = rokadColors.jama
                                )
                            }
                        } else if (isDriveMode) {
                            Text(
                                text = "Google Drive appDataFolder linked · Offline session saved securely",
                                style = MaterialTheme.typography.labelSmall,
                                color = rokadColors.jama
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Not Signed In",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Sign in with your Google account to sync Android & Web automatically. Offline billing always works.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = onSignInWithGoogle,
                            colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("sync_sheet_google_sign_in_button")
                        ) {
                            Text(
                                text = "Sign in with Google",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // 2. Sync Telemetry & Last Sync Strip
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, rokadColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Outbox Queue",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (syncStatus.pendingCount == 0) "0 pending (All Synced)" else "${syncStatus.pendingCount} pending change(s)",
                            style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                            color = if (syncStatus.pendingCount == 0) rokadColors.jama else rokadColors.amber
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Last Synced",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (syncStatus.lastSyncedAt > 0L) Formatters.formatDateTime(syncStatus.lastSyncedAt) else "Not yet synced",
                            style = TabularSmallStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (syncStatus.lastSyncMessage.isNotBlank()) {
                        HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                        Text(
                            text = syncStatus.lastSyncMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (syncStatus.status == SyncBadgeStatus.ERROR) rokadColors.naam else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 3. Sync Mode Toggle: Google Drive Auto-Sync vs. Custom Cloud Server
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "SYNC MODE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SyncModeOptionCard(
                        title = "Google Drive",
                        subtitle = "Auto-Sync (Default)",
                        selected = isDriveMode,
                        icon = Icons.Filled.CloudDone,
                        tag = "sync_mode_google_drive",
                        onClick = { onSelectSyncMode(true) },
                        modifier = Modifier.weight(1f)
                    )
                    SyncModeOptionCard(
                        title = "Custom Cloud",
                        subtitle = "Supabase / PocketBase",
                        selected = !isDriveMode,
                        icon = Icons.Filled.Dns,
                        tag = "sync_mode_custom_cloud",
                        onClick = { onSelectSyncMode(false) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. Primary Actions: Sync Now + Advanced Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSyncNow,
                    enabled = !syncStatus.isSyncing,
                    colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(46.dp)
                        .testTag("sync_sheet_sync_now_button")
                ) {
                    if (syncStatus.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Syncing...", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    } else {
                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sync Now", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenFullSyncSettings()
                    },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("sync_sheet_open_settings_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Settings", maxLines = 1)
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SyncModeOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rokadColors = LocalRokadColors.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) rokadColors.navyHeader else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) rokadColors.navyHeader else rokadColors.border),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (selected) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
