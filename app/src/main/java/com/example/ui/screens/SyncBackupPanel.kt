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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.auth.GoogleUserSession
import com.example.data.local.RemoteBackendType
import com.example.data.local.ShopSettings
import com.example.data.sync.LanSyncState
import com.example.domain.util.Formatters
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings

@Composable
fun SyncBackupPanel(
    settings: ShopSettings,
    googleSession: GoogleUserSession,
    pendingSyncCount: Int,
    isSyncing: Boolean,
    lanSyncState: LanSyncState,
    onSignInWithGoogle: () -> Unit,
    onGrantDriveAccess: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onToggleLanHost: () -> Unit,
    onDiscoverLanPeers: () -> Unit,
    onUpdateLanPin: (String) -> Unit,
    onSyncWithLanPeer: (host: String, port: Int, pin: String) -> Unit,
    onSaveRemoteConfig: (RemoteBackendType, String, String, String, Boolean) -> Unit,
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
    var backendType by remember(settings.remoteBackendType) { mutableStateOf(settings.remoteBackendType) }
    var remoteUrl by remember(settings.remoteBaseUrl) { mutableStateOf(settings.remoteBaseUrl) }
    var remoteToken by remember(settings.remoteAuthToken) { mutableStateOf(settings.remoteAuthToken) }
    var remoteCollection by remember(settings.remoteCollection) { mutableStateOf(settings.remoteCollection) }
    var bgSyncEnabled by remember(settings.backgroundSyncEnabled) { mutableStateOf(settings.backgroundSyncEnabled) }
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
        // Sync Queue Summary
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (pendingSyncCount > 0) "$pendingSyncCount Pending Sync Events" else "All Events Synced",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (pendingSyncCount > 0) rokadColors.amber else rokadColors.jama
                    )
                    if (isSyncing) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
                Text(
                    text = "Device: ${settings.deviceId.ifBlank { "local" }} · Last Sync: ${if (settings.lastSyncedAt > 0L) Formatters.formatDateTime(settings.lastSyncedAt) else "Never"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. USB OTG / Pen-Drive File Transfer Merge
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

        // 2. Local Shop Wi-Fi LAN Sync (Ktor + NSD)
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

        // 3. Google Account & Cloud Event Sync (Google Drive Default + Supabase / PocketBase)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Google Account & Cloud Sync", style = MaterialTheme.typography.titleMedium)
                }

                // Google Sign-In Status Row
                if (googleSession.isSignedIn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(googleSession.displayName.ifBlank { "Google Account" }, style = MaterialTheme.typography.titleSmall)
                            Text(googleSession.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = onSignOutGoogle, shape = RoundedCornerShape(6.dp), modifier = Modifier.height(34.dp)) {
                            Text("Sign Out", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (backendType == RemoteBackendType.GOOGLE_DRIVE && !googleSession.driveAuthorized) {
                        OutlinedButton(
                            onClick = onGrantDriveAccess,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth().height(40.dp)
                        ) {
                            Text("Grant Google Drive appDataFolder Access")
                        }
                    }
                } else {
                    Button(
                        onClick = onSignInWithGoogle,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp).testTag("sync_panel_google_sign_in_button")
                    ) {
                        Text("Sign in with Google (Android + Web Sync)")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        RemoteBackendType.GOOGLE_DRIVE to "Drive",
                        RemoteBackendType.SUPABASE to "Supabase",
                        RemoteBackendType.POCKETBASE to "PocketBase",
                        RemoteBackendType.NONE to "Off"
                    ).forEach { (type, label) ->
                        FilterChip(
                            selected = backendType == type,
                            onClick = { backendType = type },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (backendType == RemoteBackendType.GOOGLE_DRIVE) {
                    Text(
                        text = "Auto-syncs incremental JSON deltas in your hidden Google Drive appDataFolder on edits (1.5s debounce), reconnect, and every 15 min via WorkManager.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (backendType == RemoteBackendType.SUPABASE || backendType == RemoteBackendType.POCKETBASE) {
                    OutlinedTextField(value = remoteUrl, onValueChange = { remoteUrl = it }, label = { Text("Server Base URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = remoteToken, onValueChange = { remoteToken = it }, label = { Text("API Key / Token") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = remoteCollection, onValueChange = { remoteCollection = it }, label = { Text("Collection / Table") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }

                if (backendType != RemoteBackendType.NONE) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("WorkManager Background Sync", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = bgSyncEnabled, onCheckedChange = { bgSyncEnabled = it })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onSaveRemoteConfig(backendType, remoteUrl, remoteToken, remoteCollection, bgSyncEnabled) },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) { Text("Save Config") }
                    Button(
                        onClick = onTriggerRemoteSync,
                        enabled = backendType != RemoteBackendType.NONE && !isSyncing,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("remote_sync_now_button")
                    ) { Text(strings.syncNow) }
                }
            }
        }

        // 4. Encrypted AES-256 Backup, Auto-Backup on Close & SQLite Export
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
