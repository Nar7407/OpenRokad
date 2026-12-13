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
import com.example.data.service.AutoBackupStatus
import com.example.domain.util.Formatters
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.localizedRole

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
    autoBackupStatus: AutoBackupStatus = AutoBackupStatus(),
    onRestoreLatestAutoBackup: () -> Unit = {},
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
                        Text(strings.t("Live Shop Account & Sync", "लाइव दुकान खाता व सिंक"), style = MaterialTheme.typography.titleMedium)
                    }
                    if (isSyncing) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }

                Text(
                    text = if (pendingSyncCount > 0) {
                        strings.t(
                            "$pendingSyncCount queued offline event(s) · Last Sync: ${if (settings.lastSyncedAt > 0L) Formatters.formatDateTime(settings.lastSyncedAt) else "Never"}",
                            "$pendingSyncCount ऑफ़लाइन प्रविष्टि कतार में · अंतिम सिंक: ${if (settings.lastSyncedAt > 0L) Formatters.formatDateTime(settings.lastSyncedAt) else "कभी नहीं"}"
                        )
                    } else {
                        strings.t(
                            "0 queued · Last Sync: ${if (settings.lastSyncedAt > 0L) Formatters.formatDateTime(settings.lastSyncedAt) else "Ready"}",
                            "0 लंबित · अंतिम सिंक: ${if (settings.lastSyncedAt > 0L) Formatters.formatDateTime(settings.lastSyncedAt) else "तैयार"}"
                        )
                    },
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
                            Text(googleSession.displayName.ifBlank { strings.t("Google Account", "गूगल खाता") }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("${googleSession.email} · ${localizedRole(settings.shopRole, strings.language)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = onSignOutGoogle, shape = RoundedCornerShape(6.dp), modifier = Modifier.height(34.dp)) {
                            Text(strings.t("Sign Out", "साइन आउट"), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                } else {
                    Button(
                        onClick = onSignInWithGoogle,
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp).testTag("sync_panel_google_sign_in_button")
                    ) {
                        Text(strings.t("Sign in with Personal @gmail.com", "व्यक्तिगत जीमेल से साइन-इन करें"), color = Color.White)
                    }
                }

                if (!syncStatus.isSupabaseConfigured) {
                    Text(
                        text = strings.t(
                            "Running in 100% offline local mode. Cloud sync activates automatically when server credentials are configured.",
                            "100% ऑफ़लाइन स्थानीय मोड में चल रहा है। क्लाउड सर्वर जुड़ते ही लाइव सिंक अपने आप शुरू हो जाएगा।"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.t("Automatic Background Sync", "स्वचालित बैकग्राउंड सिंक"), style = MaterialTheme.typography.bodySmall)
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
                    ) { Text(strings.t("Create / Join Shop", "दुकान बनाएँ / जुड़ें"), maxLines = 1) }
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
                    Text(strings.t("USB OTG / Pen-Drive Merge", "यूएसबी ओटीजी / पेन-ड्राइव मिलान"), style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = strings.t(
                        "Transfer unified event-sourced JSON files to/from companion Web/Pen-Drive app offline.",
                        "बिना इंटरनेट के पेन-ड्राइव या वेब ऐप से खाता डेटा फ़ाइल का आदान-प्रदान करें।"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.t("Auto-delete transferred queue after merge", "मिलान के बाद भेजी गई कतार स्वतः हटाएँ"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = autoDeleteOtgAfterMerge, onCheckedChange = { autoDeleteOtgAfterMerge = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onExportOtgPack,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("export_otg_pack_button")
                    ) {
                        Text(strings.t("Export OTG Pack", "ओटीजी पैक निर्यात"), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { otgImportLauncher.launch(arrayOf("application/json", "*/*")) },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("import_otg_pack_button")
                    ) {
                        Text(strings.t("Merge OTG File", "ओटीजी फ़ाइल मिलाएँ"), maxLines = 1)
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
                    Text(strings.t("Shop Wi-Fi LAN Sync", "दुकान वाई-फ़ाई लोकल सिंक"), style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = if (lanSyncState.isServerRunning) {
                        strings.t(
                            "Active Host: http://${lanSyncState.localIp}:${lanSyncState.port} (PIN ${settings.lanSyncPin})",
                            "सक्रिय होस्ट: http://${lanSyncState.localIp}:${lanSyncState.port} (पिन ${settings.lanSyncPin})"
                        )
                    } else {
                        strings.t(
                            "Zero-internet real-time sync with shop counters on local Wi-Fi.",
                            "दुकान के स्थानीय वाई-फ़ाई पर बिना इंटरनेट के तुरंत काउंटर सिंक करें।"
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (lanSyncState.isServerRunning) rokadColors.jama else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = pinText,
                        onValueChange = { pinText = it.filter(Char::isDigit).take(6) },
                        label = { Text(strings.t("LAN PIN", "लोकल पिन")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { onUpdateLanPin(pinText) }, shape = RoundedCornerShape(6.dp), modifier = Modifier.height(50.dp)) {
                        Text(strings.t("Set PIN", "पिन सेट करें"))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onToggleLanHost,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("toggle_lan_host_button")
                    ) {
                        Text(if (lanSyncState.isServerRunning) strings.t("Stop Host", "होस्ट रोकें") else strings.t("Start LAN Host", "लोकल होस्ट शुरू"))
                    }
                    OutlinedButton(
                        onClick = onDiscoverLanPeers,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("discover_lan_peers_button")
                    ) {
                        Text(strings.t("Scan Wi-Fi", "वाई-फ़ाई खोजें"))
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
                            Text(strings.t("Sync", "सिंक"))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = manualHostIp,
                        onValueChange = { manualHostIp = it },
                        label = { Text(strings.t("Peer IP (e.g. 192.168.1.12)", "अन्य उपकरण का आईपी (जैसे 192.168.1.12)")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { if (manualHostIp.isNotBlank()) onSyncWithLanPeer(manualHostIp, 8765, pinText) },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(50.dp)
                    ) { Text(strings.t("Sync IP", "आईपी सिंक")) }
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
                    Text(strings.t("Encrypted Backup & Auto-Backup", "सुरक्षित बैकअप व स्वचालित बैकअप"), style = MaterialTheme.typography.titleMedium)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(strings.t("Auto-Backup locally on App Close", "ऐप बंद करने पर स्वतः स्थानीय बैकअप"), style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = if (autoBackupStatus.snapshotCount > 0) {
                                strings.t(
                                    "${autoBackupStatus.snapshotCount} snapshots · ${autoBackupStatus.latestEventCount} records · ${Formatters.formatTime(autoBackupStatus.latestTimestamp)}",
                                    "${autoBackupStatus.snapshotCount} स्नैपशॉट · ${autoBackupStatus.latestEventCount} अभिलेख · ${Formatters.formatTime(autoBackupStatus.latestTimestamp)}"
                                )
                            } else {
                                strings.t("Saves rolling snapshots automatically on minimize/exit", "ऐप बंद या छोटा करने पर स्वतः सुरक्षित स्नैपशॉट बनता है")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = settings.autoBackupOnClose, onCheckedChange = onSetAutoBackupOnClose)
                }
                if (autoBackupStatus.snapshotCount > 0) {
                    OutlinedButton(
                        onClick = onRestoreLatestAutoBackup,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth().height(38.dp).testTag("restore_auto_backup_button")
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            strings.t("Restore Latest Auto-Backup Snapshot", "नवीनतम स्वचालित बैकअप पुनर्स्थापित करें"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
                OutlinedTextField(
                    value = backupPassphrase,
                    onValueChange = { backupPassphrase = it },
                    label = { Text(strings.t("Backup Passphrase (min 4 chars)", "बैकअप पासवर्ड (कम से कम 4 अक्षर)")) },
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
                    ) { Text(strings.t("Export Backup", "बैकअप निर्यात")) }
                    OutlinedButton(
                        onClick = { restoreEncryptedLauncher.launch(arrayOf("application/json", "*/*")) },
                        enabled = backupPassphrase.length >= 4,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.t("Restore", "पुनर्स्थापित"))
                    }
                }
                OutlinedButton(
                    onClick = onExportSqliteDb,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().height(42.dp).testTag("export_sqlite_db_button")
                ) {
                    Icon(Icons.Filled.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.t("Export Raw Database (.db)", "पूर्ण डेटाबेस फ़ाइल (.db) निर्यात"))
                }
            }
        }
    }
}
