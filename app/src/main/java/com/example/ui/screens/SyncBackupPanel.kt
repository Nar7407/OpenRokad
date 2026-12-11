package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.auth.GoogleUserSession
import com.example.data.local.ShopSettings
import com.example.data.local.entity.ShopInviteEntity
import com.example.data.local.entity.ShopMemberEntity
import com.example.data.sync.LanSyncState
import com.example.data.sync.SyncStatusSnapshot
import com.example.domain.model.ShopRole
import com.example.domain.util.Formatters
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings

@Composable
fun SyncBackupPanel(
    settings: ShopSettings,
    googleSession: GoogleUserSession,
    syncStatus: SyncStatusSnapshot,
    shopMembers: List<ShopMemberEntity>,
    shopInvites: List<ShopInviteEntity>,
    pendingSyncCount: Int,
    isSyncing: Boolean,
    lanSyncState: LanSyncState,
    onSignInWithGoogle: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onOpenShopOnboarding: () -> Unit,
    onUpdateVoucherPrefix: (String) -> Unit,
    onGenerateInviteCode: (ShopRole, Boolean) -> Unit,
    onShareInviteWhatsApp: (ShopInviteEntity) -> Unit,
    onDeactivateInvite: (ShopInviteEntity) -> Unit,
    onUpdateMemberPermissions: (ShopMemberEntity) -> Unit,
    onToggleRevokeMember: (ShopMemberEntity) -> Unit,
    onRefreshStaffList: () -> Unit,
    onShowCopiedToast: (String) -> Unit,
    onToggleLanHost: () -> Unit,
    onDiscoverLanPeers: () -> Unit,
    onUpdateLanPin: (String) -> Unit,
    onSyncWithLanPeer: (host: String, port: Int, pin: String) -> Unit,
    onSetBackgroundSyncEnabled: (Boolean) -> Unit,
    onTriggerRemoteSync: () -> Unit,
    onExportOtgPack: () -> Unit,
    onImportOtgPack: (Uri, Boolean) -> Unit,
    onSetAutoBackupOnClose: (Boolean) -> Unit,
    onExportEncryptedJson: (String) -> Unit,
    onImportEncryptedJson: (Uri, String) -> Unit,
    onExportSqliteDb: () -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current

    var pinText by remember(settings.lanSyncPin) { mutableStateOf(settings.lanSyncPin) }
    var manualHostIp by remember { mutableStateOf("") }
    var autoDeleteOtgAfterMerge by remember { mutableStateOf(true) }
    var backupPassphrase by remember { mutableStateOf("") }

    val otgImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportOtgPack(uri, autoDeleteOtgAfterMerge)
    }

    val restoreEncryptedLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && backupPassphrase.length >= 4) onImportEncryptedJson(uri, backupPassphrase)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Live Multi-User Supabase Account & Outbox Summary
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.CloudSync, contentDescription = null, tint = rokadColors.navyHeader, modifier = Modifier.size(18.dp))
                        Text("Live Shop Account & Sync", style = MaterialTheme.typography.titleMedium)
                    }
                    if (isSyncing) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }

                Text(
                    text = if (pendingSyncCount > 0) "$pendingSyncCount queued offline event(s) · Last Sync: ${if (settings.lastSyncedAt > 0L) Formatters.formatDateTime(settings.lastSyncedAt) else "Never"}"
                    else "0 queued · Last Sync: ${if (settings.lastSyncedAt > 0L) Formatters.formatDateTime(settings.lastSyncedAt) else "Ready"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pendingSyncCount > 0) rokadColors.amber else rokadColors.jama
                )

                if (googleSession.isSignedIn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(googleSession.displayName.ifBlank { "Google Account" }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("${googleSession.email} · ${settings.shopRole.displayLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = onSignOutGoogle, shape = RoundedCornerShape(6.dp), modifier = Modifier.height(34.dp)) {
                            Text("Sign Out", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                } else {
                    Button(
                        onClick = onSignInWithGoogle,
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp).testTag("sync_panel_google_sign_in_button")
                    ) {
                        Text("Sign in with Personal @gmail.com", color = Color.White)
                    }
                }

                if (!syncStatus.isSupabaseConfigured) {
                    Text(
                        text = "Running in 100% offline Room SQLite mode. Add SUPABASE_URL & SUPABASE_ANON_KEY in AI Studio Secrets for zero-setup multi-device shop sync.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Automatic Background Sync (WorkManager)", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = settings.backgroundSyncEnabled,
                        onCheckedChange = onSetBackgroundSyncEnabled
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onOpenShopOnboarding,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) { Text("Create / Join Shop", maxLines = 1) }
                    Button(
                        onClick = onTriggerRemoteSync,
                        enabled = !isSyncing && !settings.isAccessRevoked,
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("remote_sync_now_button")
                    ) { Text(strings.syncNow) }
                }
            }
        }

        // 2. Staff & Counter Access (Unlimited Owner Invite Codes + Live Permission Matrix + Device Prefix)
        StaffAccessPanel(
            settings = settings,
            googleSession = googleSession,
            shopMembers = shopMembers,
            shopInvites = shopInvites,
            onUpdateVoucherPrefix = onUpdateVoucherPrefix,
            onGenerateInviteCode = onGenerateInviteCode,
            onShareInviteWhatsApp = onShareInviteWhatsApp,
            onDeactivateInvite = onDeactivateInvite,
            onUpdateMemberPermissions = onUpdateMemberPermissions,
            onToggleRevokeMember = onToggleRevokeMember,
            onRefreshStaffList = onRefreshStaffList,
            onOpenShopOnboarding = onOpenShopOnboarding,
            onShowCopiedToast = onShowCopiedToast
        )

        // 3. USB OTG / Pen-Drive File Transfer Merge
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Usb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("USB OTG / Pen-Drive Merge", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = "Transfer unified event-sourced JSON files to/from companion Web/Pen-Drive app offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-delete transferred queue after merge", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = autoDeleteOtgAfterMerge, onCheckedChange = { autoDeleteOtgAfterMerge = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onExportOtgPack,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("export_otg_pack_button")
                    ) {
                        Text("Export OTG Pack", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { otgImportLauncher.launch(arrayOf("application/json", "*/*")) },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("import_otg_pack_button")
                    ) {
                        Text("Merge OTG File", maxLines = 1)
                    }
                }
            }
        }

        // 4. Local Shop Wi-Fi LAN Sync (Ktor + NSD)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Shop Wi-Fi LAN Sync (Ktor + NSD)", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = if (lanSyncState.isServerRunning) "Active Host: http://${lanSyncState.localIp}:${lanSyncState.port} (PIN ${settings.lanSyncPin})" else "Zero-internet real-time sync with shop counters on local Wi-Fi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (lanSyncState.isServerRunning) rokadColors.jama else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = pinText,
                        onValueChange = { pinText = it.filter(Char::isDigit).take(6) },
                        label = { Text("LAN PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { onUpdateLanPin(pinText) }, shape = RoundedCornerShape(6.dp), modifier = Modifier.height(50.dp)) {
                        Text("Set PIN")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onToggleLanHost,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("toggle_lan_host_button")
                    ) {
                        Text(if (lanSyncState.isServerRunning) "Stop Host" else "Start LAN Host")
                    }
                    OutlinedButton(
                        onClick = onDiscoverLanPeers,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("discover_lan_peers_button")
                    ) {
                        Text("Scan Wi-Fi")
                    }
                }
                lanSyncState.discoveredPeers.forEach { peer ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${peer.serviceName} (${peer.host})", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { onSyncWithLanPeer(peer.host, peer.port, pinText) }, shape = RoundedCornerShape(6.dp)) {
                            Text("Sync")
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = manualHostIp, onValueChange = { manualHostIp = it }, label = { Text("Peer IP (e.g. 192.168.1.12)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = { if (manualHostIp.isNotBlank()) onSyncWithLanPeer(manualHostIp, 8765, pinText) },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(50.dp)
                    ) { Text("Sync IP") }
                }
            }
        }

        // 5. Encrypted AES-256 Backup, Auto-Backup on Close & SQLite Export
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Encrypted Backup & Auto-Backup", style = MaterialTheme.typography.titleMedium)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Auto-Backup locally on App Close", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = settings.autoBackupOnClose, onCheckedChange = onSetAutoBackupOnClose)
                }
                OutlinedTextField(
                    value = backupPassphrase,
                    onValueChange = { backupPassphrase = it },
                    label = { Text("AES-256 Passphrase (min 4 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("backup_passphrase_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onExportEncryptedJson(backupPassphrase) },
                        enabled = backupPassphrase.length >= 4,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("export_encrypted_json_button")
                    ) { Text("Export JSON") }
                    OutlinedButton(
                        onClick = { restoreEncryptedLauncher.launch(arrayOf("application/json", "*/*")) },
                        enabled = backupPassphrase.length >= 4,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restore")
                    }
                }
                OutlinedButton(
                    onClick = onExportSqliteDb,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().height(42.dp).testTag("export_sqlite_db_button")
                ) {
                    Icon(Icons.Filled.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export Raw SQLite (.db)")
                }
            }
        }
    }
}
