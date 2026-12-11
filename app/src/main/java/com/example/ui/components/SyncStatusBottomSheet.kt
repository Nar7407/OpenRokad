package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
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
import com.example.data.local.ShopSettings
import com.example.data.sync.SyncBadgeStatus
import com.example.data.sync.SyncStatusSnapshot
import com.example.domain.util.Formatters
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.TabularSmallStyle

/**
 * Compact daylight-first Multi-User Cloud Sync & Account Bottom Sheet opened from the top bar
 * sync pill or the bottom-left Role badge.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncStatusBottomSheet(
    session: GoogleUserSession,
    syncStatus: SyncStatusSnapshot,
    settings: ShopSettings,
    onDismiss: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onOpenShopOnboarding: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenStaffAndSyncSettings: () -> Unit
) {
    val rokadColors = LocalRokadColors.current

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
                            text = "Multi-User Live Shop Sync",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Role: ${settings.shopRole.displayLabel} · Prefix ${settings.resolvedVoucherPrefix}-",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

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

            // 1. Personal @gmail.com Account & Shop Membership Card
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

                        if (settings.cloudShopId.isBlank()) {
                            Button(
                                onClick = {
                                    onDismiss()
                                    onOpenShopOnboarding()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .testTag("sync_sheet_connect_shop_button")
                            ) {
                                Icon(Icons.Filled.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create My Shop or Join with Code", color = Color.White)
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Shop: ${settings.shopName.ifBlank { "My Shop" }} · ${settings.shopRole.displayLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (settings.isAccessRevoked) rokadColors.naam else rokadColors.jama
                                )
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenShopOnboarding()
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text("Switch / Join", style = MaterialTheme.typography.labelSmall)
                                }
                            }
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
                                    text = "Sign in with Personal @gmail.com",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Zero setup: create your shop as Owner or join with an Owner's 6-character code. Offline billing always works.",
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

            // 2. Supabase Live Sync Telemetry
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
                            text = "Cloud Engine",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (syncStatus.isSupabaseConfigured) "Supabase Live Realtime" else "100% Local Offline SQLite",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (syncStatus.isSupabaseConfigured) rokadColors.jama else rokadColors.navyHeader
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Offline Outbox Queue",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (syncStatus.pendingCount == 0) "0 queued (All Synced)" else "${syncStatus.pendingCount} queued",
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
                    if (!syncStatus.isSupabaseConfigured) {
                        HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                        Text(
                            text = "Running smoothly in offline Room SQLite mode. Add SUPABASE_URL and SUPABASE_ANON_KEY in Secrets to turn on live multi-device shop sync.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (syncStatus.lastSyncMessage.isNotBlank()) {
                        HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                        Text(
                            text = syncStatus.lastSyncMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (syncStatus.status == SyncBadgeStatus.ERROR || syncStatus.status == SyncBadgeStatus.ACCESS_REVOKED) {
                                rokadColors.naam
                            } else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 3. Primary Actions: Sync Now + Staff & Counter Access
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSyncNow,
                    enabled = !syncStatus.isSyncing && !settings.isAccessRevoked,
                    colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1.2f)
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
                        onOpenStaffAndSyncSettings()
                    },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(46.dp)
                        .testTag("sync_sheet_open_settings_button")
                ) {
                    Icon(
                        imageVector = if (settings.effectiveAccess.canViewStaffList) Icons.Filled.GroupAdd else Icons.Filled.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(if (settings.effectiveAccess.canViewStaffList) "Staff & Sync" else "Sync", maxLines = 1)
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}
