package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.auth.GoogleUserSession
import com.example.data.local.ShopSettings
import com.example.data.local.entity.BomRecipeEntity
import com.example.data.local.entity.CompanyEntity
import com.example.data.local.entity.GodownStockEntity
import com.example.data.local.entity.ItemEntity
import com.example.data.local.entity.ShopInviteEntity
import com.example.data.local.entity.ShopMemberEntity
import com.example.data.local.entity.StaffPayrollEntity
import com.example.data.service.PairedPrinterInfo
import com.example.data.sync.LanSyncState
import com.example.data.sync.SyncStatusSnapshot
import com.example.domain.model.ShopRole
import com.example.domain.repository.DataHealthReport
import com.example.domain.util.EzyCalculators
import com.example.domain.util.Formatters
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.BarcodeStickerPrintDialog
import com.example.ui.components.StaffPayrollSection
import com.example.ui.theme.AccountingMode
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularAmountStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.ui.viewmodel.CaReportSummary

@Composable
fun MoreHubScreen(
    initialSubTab: Int = 0,
    items: List<ItemEntity>,
    companies: List<CompanyEntity>,
    godownStocks: List<GodownStockEntity>,
    bomRecipes: List<BomRecipeEntity>,
    caReportSummary: CaReportSummary,
    dataHealthReport: DataHealthReport?,
    googleSession: GoogleUserSession,
    syncStatus: SyncStatusSnapshot,
    shopMembers: List<ShopMemberEntity>,
    shopInvites: List<ShopInviteEntity>,
    settings: ShopSettings,
    pendingSyncCount: Int,
    isSyncing: Boolean,
    lanSyncState: LanSyncState,
    pairedPrinters: List<PairedPrinterInfo>,
    staffPayroll: List<StaffPayrollEntity> = emptyList(),
    onSaveItem: (String, String, String, String, String, String, Double, Double, Double, Double, Double, Double, Double, String, Boolean, Double, Double, Boolean, Boolean, Boolean, Double, Double) -> Unit,
    onToggleDeadStock: (ItemEntity) -> Unit,
    onTransferGodown: (ItemEntity, String, String, Double) -> Unit,
    onRunBomProduction: (String, ItemEntity, Double, ItemEntity, Double, ItemEntity?, Double) -> Unit,
    onBulkUpdateGstAndRates: (Double, Double) -> Unit,
    onPrintBarcodeStickers: (ItemEntity, Int, Boolean, Boolean, Boolean) -> Unit = { _, _, _, _, _ -> },
    onOpenBankReconcile: () -> Unit = {},
    onOpenGstr2bReconcile: () -> Unit = {},
    onSaveStaffPayroll: (String?, String, String, String, Double, Double, Double, Double, String, String) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onPostStaffPayrollToRokad: (StaffPayrollEntity, String) -> Unit = { _, _ -> },
    onDeleteStaffPayroll: (StaffPayrollEntity) -> Unit = {},
    onExportGstr1Csv: () -> Unit,
    onExportGstr2aCsv: () -> Unit,
    onExportDayBookCsv: () -> Unit,
    onExportTallyJson: () -> Unit,
    onExportRokadPannaPdf: () -> Unit,
    onExportJamaBahiPdf: () -> Unit,
    onExportNakalBahiPdf: () -> Unit,
    onExportPurjaTakadaPdf: () -> Unit,
    onRunDataHealthAudit: () -> Unit,
    onRecompileLedger: () -> Unit,
    onYearEndCarryForward: (String) -> Unit,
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
    onSyncWithLanPeer: (String, Int, String) -> Unit,
    onSetBackgroundSyncEnabled: (Boolean) -> Unit,
    onTriggerRemoteSync: () -> Unit,
    onExportOtgPack: () -> Unit,
    onImportOtgPack: (Uri, Boolean) -> Unit,
    onSetAutoBackupOnClose: (Boolean) -> Unit,
    onExportEncryptedJson: (String) -> Unit,
    onImportEncryptedJson: (Uri, String) -> Unit,
    onExportSqliteDb: () -> Unit,
    onCreateCompany: (String, String, String, String, String, Double) -> Unit,
    onSwitchCompany: (CompanyEntity) -> Unit,
    onSetAccountingMode: (AccountingMode) -> Unit,
    onSetShopRole: (ShopRole) -> Unit,
    onSetFrozenDate: (String) -> Unit,
    onRefreshPrinters: () -> Unit,
    onSavePrinterSettings: (Int, String, String) -> Unit,
    onSaveShopProfile: (String, String, String, String, String, Double) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    val access = settings.effectiveAccess
    var selectedTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab) }
    var hideDeadStock by remember { mutableStateOf(true) }
    var showAddItemSheet by remember { mutableStateOf(false) }
    var showGodownSheet by remember { mutableStateOf(false) }
    var showBomSheet by remember { mutableStateOf(false) }
    var showBulkSheet by remember { mutableStateOf(false) }
    var barcodePrintItem by remember { mutableStateOf<ItemEntity?>(null) }

    val visibleItems = remember(items, hideDeadStock) {
        if (hideDeadStock) items.filter { !it.isDeadStock } else items
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Compact 5-SubTab Strip: Stock | Reports | Health | Sync | Admin
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf(
                        0 to strings.stockToolsTab,
                        1 to strings.caReportsTab,
                        2 to "Health",
                        3 to "Sync",
                        4 to strings.adminTab,
                        5 to "Payroll"
                    ).forEach { (idx, label) ->
                        val active = selectedTab == idx
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTab = idx }
                                .padding(vertical = 6.dp)
                                .testTag("more_subtab_$idx"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            if (active) {
                                Spacer(Modifier.height(2.dp))
                                Box(Modifier.width(24.dp).height(2.dp).background(MaterialTheme.colorScheme.primary))
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = rokadColors.border)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    // Stock Power-Tools Bar (Rate/Item edits guarded for Counter Operator)
                    if (access.canEditPurchaseRates) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { showAddItemSheet = true },
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier.weight(1f).height(40.dp).testTag("add_stock_item_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Item", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showGodownSheet = true },
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Godown", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showBomSheet = true },
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Icon(Icons.Filled.Factory, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("BOM", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showBulkSheet = true },
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = "Bulk GST/Rate Updater", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    } else {
                        item {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = rokadColors.amberTint,
                                border = BorderStroke(1.dp, rokadColors.amberBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Counter Operator Mode: Read-only stock & sale rate check. Purchase rates & bulk updates are restricted.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = rokadColors.amber,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    // Statutory GST Slabs & Hide Dead Stock Filter Strip
                    item {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, rokadColors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "GST Slabs: ${EzyCalculators.standardGstSlabs.joinToString(" · ") { "${it.toInt()}%" }}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Hide Dead", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(4.dp))
                                    Switch(checked = hideDeadStock, onCheckedChange = { hideDeadStock = it })
                                }
                            }
                        }
                    }

                    // Dense Stock Table
                    item {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, rokadColors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text("ITEM / HSN / GODOWN", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.6f))
                                    Text("STOCK", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                    Text("RATE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                                }
                                HorizontalDivider(color = rokadColors.border)

                                if (visibleItems.isEmpty()) {
                                    Text("No inventory items yet. Tap + Item above to add your first stock item.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(14.dp))
                                } else {
                                    visibleItems.forEachIndexed { idx, item ->
                                        val isLow = item.stockInSecondaryUnits <= item.lowStockThreshold
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .background(if (idx % 2 == 1) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
                                                .clickable { onToggleDeadStock(item) }
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1.6f)) {
                                                Text(
                                                    text = item.name + if (item.isDeadStock) " [DEAD]" else "",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "HSN ${item.hsnCode.ifBlank { "-" }} · GST ${Formatters.formatQty(item.gstRatePercent)}% · ${item.godownName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = Formatters.formatDoubleUnitStock(item),
                                                style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                                color = if (isLow) rokadColors.naam else rokadColors.jama,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = Formatters.formatInr(item.saleRateSecondary, false),
                                                style = TabularSmallStyle,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(0.75f)
                                            )
                                            IconButton(
                                                onClick = { barcodePrintItem = item },
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .testTag("print_barcode_${item.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.QrCode2,
                                                    contentDescription = "Print Barcode Stickers",
                                                    tint = rokadColors.navyHeader,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                        if (idx < visibleItems.lastIndex) HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                                    }
                                }
                            }
                        }
                    }

                    if (bomRecipes.isNotEmpty()) {
                        item {
                            Text("Recent BOM Production Runs: ${bomRecipes.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                1 -> {
                    item {
                        if (!access.canAccessGstAndFinalAc) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = rokadColors.naamTint,
                                border = BorderStroke(1.dp, rokadColors.naamBorder),
                                modifier = Modifier.fillMaxWidth().testTag("gst_reports_locked_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "GST & Final A/c Restricted",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = rokadColors.naam
                                    )
                                    Text(
                                        text = "Your active role (${settings.shopRole.displayLabel}) does not have access to GST returns, tax-wise trading, or profit statements. Ask the Shop Owner to grant permission in Staff & Counter Access.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            CaComplianceReportsPanel(
                                summary = caReportSummary,
                                canViewProfit = access.canViewProfitReports,
                                onOpenBankReconcile = onOpenBankReconcile,
                                onOpenGstr2bReconcile = onOpenGstr2bReconcile,
                                onExportGstr1Csv = onExportGstr1Csv,
                                onExportGstr2aCsv = onExportGstr2aCsv,
                                onExportDayBookCsv = onExportDayBookCsv,
                                onExportTallyJson = onExportTallyJson,
                                onExportRokadPannaPdf = onExportRokadPannaPdf,
                                onExportJamaBahiPdf = onExportJamaBahiPdf,
                                onExportNakalBahiPdf = onExportNakalBahiPdf,
                                onExportPurjaTakadaPdf = onExportPurjaTakadaPdf
                            )
                        }
                    }
                }

                2 -> {
                    item {
                        DataHealthPanel(
                            settings = settings,
                            report = dataHealthReport,
                            pendingSyncCount = pendingSyncCount,
                            onRunAudit = onRunDataHealthAudit,
                            onRecompileLedger = onRecompileLedger,
                            onYearEndCarryForward = onYearEndCarryForward
                        )
                    }
                }

                3 -> {
                    item {
                        SyncBackupPanel(
                            settings = settings,
                            googleSession = googleSession,
                            syncStatus = syncStatus,
                            shopMembers = shopMembers,
                            shopInvites = shopInvites,
                            pendingSyncCount = pendingSyncCount,
                            isSyncing = isSyncing,
                            lanSyncState = lanSyncState,
                            onSignInWithGoogle = onSignInWithGoogle,
                            onSignOutGoogle = onSignOutGoogle,
                            onOpenShopOnboarding = onOpenShopOnboarding,
                            onUpdateVoucherPrefix = onUpdateVoucherPrefix,
                            onGenerateInviteCode = onGenerateInviteCode,
                            onShareInviteWhatsApp = onShareInviteWhatsApp,
                            onDeactivateInvite = onDeactivateInvite,
                            onUpdateMemberPermissions = onUpdateMemberPermissions,
                            onToggleRevokeMember = onToggleRevokeMember,
                            onRefreshStaffList = onRefreshStaffList,
                            onShowCopiedToast = onShowCopiedToast,
                            onToggleLanHost = onToggleLanHost,
                            onDiscoverLanPeers = onDiscoverLanPeers,
                            onUpdateLanPin = onUpdateLanPin,
                            onSyncWithLanPeer = onSyncWithLanPeer,
                            onSetBackgroundSyncEnabled = onSetBackgroundSyncEnabled,
                            onTriggerRemoteSync = onTriggerRemoteSync,
                            onExportOtgPack = onExportOtgPack,
                            onImportOtgPack = onImportOtgPack,
                            onSetAutoBackupOnClose = onSetAutoBackupOnClose,
                            onExportEncryptedJson = onExportEncryptedJson,
                            onImportEncryptedJson = onImportEncryptedJson,
                            onExportSqliteDb = onExportSqliteDb
                        )
                    }
                }

                5 -> {
                    item {
                        StaffPayrollSection(
                            payrollEntries = staffPayroll,
                            onSavePayroll = onSaveStaffPayroll,
                            onPostToRokad = onPostStaffPayrollToRokad,
                            onDeletePayroll = onDeleteStaffPayroll
                        )
                    }
                }

                else -> {
                    item {
                        AdminControlPanel(
                            settings = settings,
                            companies = companies,
                            pairedPrinters = pairedPrinters,
                            onCreateCompany = onCreateCompany,
                            onSwitchCompany = onSwitchCompany,
                            onSetAccountingMode = onSetAccountingMode,
                            onSetShopRole = onSetShopRole,
                            onSetFrozenDate = onSetFrozenDate,
                            onRefreshPrinters = onRefreshPrinters,
                            onSavePrinterSettings = onSavePrinterSettings,
                            onSaveShopProfile = onSaveShopProfile,
                            onOpenStaffAccessTab = { selectedTab = 3 }
                        )
                    }
                }
            }
        }
    }

    if (showAddItemSheet) {
        AddStockItemSheet(
            onDismiss = { showAddItemSheet = false },
            onSave = { n, hi, bar, hsn, pU, sU, fac, sP, sS, pS, gst, stk, low, gd, incl, ws, mrp, trackSn, isSvc, isAsset, slabT, slabAlt ->
                onSaveItem(n, hi, bar, hsn, pU, sU, fac, sP, sS, pS, gst, stk, low, gd, incl, ws, mrp, trackSn, isSvc, isAsset, slabT, slabAlt)
                showAddItemSheet = false
            }
        )
    }

    if (showGodownSheet && items.isNotEmpty()) {
        GodownTransferSheet(
            items = items,
            godownStocks = godownStocks,
            onDismiss = { showGodownSheet = false },
            onTransfer = { item, from, to, qty ->
                onTransferGodown(item, from, to, qty)
                showGodownSheet = false
            }
        )
    }

    if (showBomSheet && items.size >= 2) {
        BomProductionSheet(
            items = items,
            onDismiss = { showBomSheet = false },
            onRun = { name, raw, rQty, fin, fQty, by, bQty ->
                onRunBomProduction(name, raw, rQty, fin, fQty, by, bQty)
                showBomSheet = false
            }
        )
    }

    if (showBulkSheet) {
        BulkGstRateSheet(
            onDismiss = { showBulkSheet = false },
            onApply = { gst, pct ->
                onBulkUpdateGstAndRates(gst, pct)
                showBulkSheet = false
            }
        )
    }

    barcodePrintItem?.let { item ->
        BarcodeStickerPrintDialog(
            item = item,
            shopName = settings.shopName,
            onDismiss = { barcodePrintItem = null },
            onPrintPdf = onPrintBarcodeStickers
        )
    }
}

@Composable
private fun CaComplianceReportsPanel(
    summary: CaReportSummary,
    canViewProfit: Boolean,
    onOpenBankReconcile: () -> Unit = {},
    onOpenGstr2bReconcile: () -> Unit = {},
    onExportGstr1Csv: () -> Unit,
    onExportGstr2aCsv: () -> Unit,
    onExportDayBookCsv: () -> Unit,
    onExportTallyJson: () -> Unit,
    onExportRokadPannaPdf: () -> Unit,
    onExportJamaBahiPdf: () -> Unit,
    onExportNakalBahiPdf: () -> Unit,
    onExportPurjaTakadaPdf: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Traditional Bahi PDF Exports (Rokad Panna 2-Col, Jama Bahi, Nakal Bahi, Purja Takada)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Traditional Bahi PDF Books", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onExportRokadPannaPdf,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).testTag("report_rokad_panna_pdf_button")
                    ) {
                        Text("Rokad Panna", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onExportJamaBahiPdf,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).testTag("report_jama_bahi_pdf_button")
                    ) {
                        Text("Jama Bahi PDF", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onExportNakalBahiPdf,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).testTag("report_nakal_bahi_pdf_button")
                    ) {
                        Text("Nakal Bahi PDF", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onExportPurjaTakadaPdf,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).testTag("report_purja_takada_pdf_button")
                    ) {
                        Text("Purja Takada", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }

        // Export Action Strip (GSTR-1, GSTR-2A, Day Book, Tally JSON)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CA & Tally Compliance Exports", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onExportGstr1Csv, shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f).testTag("export_gstr1_csv_button")) {
                        Text("GSTR-1 CSV", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onExportGstr2aCsv, shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f)) {
                        Text("GSTR-2A CSV", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onExportDayBookCsv, shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f).testTag("export_daybook_csv_button")) {
                        Text("Day Book CSV", style = MaterialTheme.typography.labelSmall)
                    }
                    Button(onClick = onExportTallyJson, shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f).testTag("export_tally_json_button")) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tally JSON", style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedButton(
                    onClick = onOpenBankReconcile,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().testTag("reports_bank_csv_reconcile_button")
                ) {
                    Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bank Statement CSV Import & Auto-Reconcile", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold))
                }
                OutlinedButton(
                    onClick = onOpenGstr2bReconcile,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().testTag("reports_gstr2b_reconcile_button")
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("GSTR-2B JSON/CSV Import & ITC Reconciliation", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }

        // GSTR-3B Net Tax Summary
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("GSTR-3B Tax Liability & ITC", style = MaterialTheme.typography.titleMedium)
                DenseReportLine("Outward Sales (${summary.totalSaleInvoices} bills · B2B ${summary.b2bCount}/B2C ${summary.b2cCount})", Formatters.formatInr(summary.taxableSales))
                DenseReportLine("Inward Purchases (${summary.totalPurchaseInvoices} bills)", Formatters.formatInr(summary.taxablePurchases))
                DenseReportLine("Output GST (CGST + SGST + IGST)", Formatters.formatInr(summary.totalCgstOut + summary.totalSgstOut + summary.totalIgstOut))
                DenseReportLine("Input Tax Credit (GSTR-2A ITC)", "-${Formatters.formatInr(summary.totalItcInput)}", rokadColors.jama)
                HorizontalDivider(color = rokadColors.border)
                DenseReportLine("Net GST Payable", Formatters.formatInr(summary.netGstPayable), rokadColors.naam, bold = true)
            }
        }

        // Automatic Tax-Wise Trading A/c (No Separate Tax Ledgers Required)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Automatic Tax-Wise Trading A/c", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(6.dp)
                ) {
                    Text("TAX BUCKET", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.4f))
                    Text("SALES", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    Text("PURCHASE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                }
                summary.taxWiseTrading.forEach { slab ->
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
                        Text(slab.gstLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.4f))
                        Text(Formatters.formatInr(slab.salesTaxable, false), style = TabularSmallStyle, color = rokadColors.jama, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        Text(Formatters.formatInr(slab.purchaseTaxable, false), style = TabularSmallStyle, color = rokadColors.naam, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Profit & Loss Statement (strictly guarded by canViewProfit permission)
        if (canViewProfit) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, rokadColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Profit & Loss Statement", style = MaterialTheme.typography.titleMedium)
                    DenseReportLine("Est. Gross Profit", Formatters.formatInr(summary.estimatedGrossProfit))
                    DenseReportLine("Freight / Hamali Income", "+${Formatters.formatInr(summary.freightIncome)}")
                    DenseReportLine("Shop Expenses + Holayti", "-${Formatters.formatInr(summary.shopExpenses)}")
                    DenseReportLine("Kasar / Discounts Allowed", "-${Formatters.formatInr(summary.discountsAllowed)}")
                    HorizontalDivider(color = rokadColors.border)
                    DenseReportLine("Estimated Net Profit", Formatters.formatInr(summary.estimatedNetProfit), rokadColors.jama, bold = true)
                }
            }
        }
    }
}

@Composable
private fun DenseReportLine(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = if (bold) TabularAmountStyle else TabularSmallStyle, color = color)
    }
}

@Composable
private fun AdminControlPanel(
    settings: ShopSettings,
    companies: List<CompanyEntity>,
    pairedPrinters: List<PairedPrinterInfo>,
    onCreateCompany: (String, String, String, String, String, Double) -> Unit,
    onSwitchCompany: (CompanyEntity) -> Unit,
    onSetAccountingMode: (AccountingMode) -> Unit,
    onSetShopRole: (ShopRole) -> Unit,
    onSetFrozenDate: (String) -> Unit,
    onRefreshPrinters: () -> Unit,
    onSavePrinterSettings: (Int, String, String) -> Unit,
    onSaveShopProfile: (String, String, String, String, String, Double) -> Unit,
    onOpenStaffAccessTab: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    var freezeDateInput by remember(settings.frozenBeforeDate) { mutableStateOf(settings.frozenBeforeDate) }
    var showNewCompanySheet by remember { mutableStateOf(false) }
    var showShopSheet by remember { mutableStateOf(false) }
    var showPrinterSheet by remember { mutableStateOf(false) }

    val btLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            onRefreshPrinters()
            showPrinterSheet = true
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Dual Accounting Mode Toggle (Mahajani vs Western Dr/Cr)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Accounting Terminology Mode", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AccountingMode.entries.forEach { mode ->
                        val active = settings.accountingMode == mode
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (active) rokadColors.navyHeader else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSetAccountingMode(mode) }
                                .testTag("accounting_mode_${mode.name}")
                        ) {
                            Text(
                                text = mode.labelEn,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Multi-Company Switcher
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Business, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Multi-Company Books (${companies.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(onClick = { showNewCompanySheet = true }, shape = RoundedCornerShape(6.dp), modifier = Modifier.height(34.dp)) {
                        Text("+ Company", style = MaterialTheme.typography.labelSmall)
                    }
                }
                companies.forEach { co ->
                    val active = co.id == settings.activeCompanyId
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (active) rokadColors.jamaTint else rokadColors.rowAlt,
                        border = BorderStroke(1.dp, if (active) rokadColors.jamaBorder else rokadColors.border),
                        modifier = Modifier.fillMaxWidth().clickable { onSwitchCompany(co) }
                    ) {
                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(co.name, style = MaterialTheme.typography.titleSmall)
                                Text("FY ${co.financialYear} · ${co.gstin.ifBlank { "Non-GST" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (active) Text("ACTIVE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = rokadColors.jama)
                        }
                    }
                }
            }
        }

        // 3. Data Freezing & User Role Permissions
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.LockClock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Data Freezing & Role Permissions", style = MaterialTheme.typography.titleMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = freezeDateInput,
                        onValueChange = { freezeDateInput = it },
                        label = { Text("Freeze Entries <= Date (yyyy-MM-dd)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onSetFrozenDate(freezeDateInput) },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(50.dp)
                    ) { Text("Apply") }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Active 4-Role Access Profile", style = MaterialTheme.typography.labelMedium)
                }
                val isCloudBoundStaff = settings.cloudShopId.isNotBlank() && settings.shopRole != ShopRole.OWNER
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    ShopRole.entries.forEach { role ->
                        FilterChip(
                            selected = settings.shopRole == role,
                            enabled = !isCloudBoundStaff,
                            onClick = { onSetShopRole(role) },
                            label = { Text(role.shortBadge, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenStaffAccessTab,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().height(40.dp).testTag("admin_open_staff_access_button")
                ) {
                    Text("Open Staff & Counter Access (Invite Codes & Permissions)")
                }
            }
        }

        // 4. Shop Profile & Thermal Printer Buttons
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { showShopSheet = true },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1f).height(44.dp).testTag("open_shop_profile_button")
            ) {
                Icon(Icons.Filled.Store, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Shop & UPI")
            }
            OutlinedButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) btLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    else {
                        onRefreshPrinters()
                        showPrinterSheet = true
                    }
                },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1f).height(44.dp).testTag("open_printer_settings_button")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("${settings.printerWidthMm}mm Printer")
            }
        }
    }

    if (showNewCompanySheet) {
        NewCompanySheet(
            onDismiss = { showNewCompanySheet = false },
            onCreate = { n, g, p, a, u, o ->
                onCreateCompany(n, g, p, a, u, o)
                showNewCompanySheet = false
            }
        )
    }

    if (showShopSheet) {
        ShopProfileSheet(
            settings = settings,
            onDismiss = { showShopSheet = false },
            onSave = { n, p, g, a, u, o ->
                onSaveShopProfile(n, p, g, a, u, o)
                showShopSheet = false
            }
        )
    }

    if (showPrinterSheet) {
        PrinterConfigSheet(
            settings = settings,
            pairedPrinters = pairedPrinters,
            onDismiss = { showPrinterSheet = false },
            onRefresh = onRefreshPrinters,
            onSave = { w, n, a ->
                onSavePrinterSettings(w, n, a)
                showPrinterSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddStockItemSheet(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, Double, Double, Double, Double, Double, Double, Double, String, Boolean, Double, Double, Boolean, Boolean, Boolean, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var hindiName by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var hsn by remember { mutableStateOf("") }
    var primaryUnit by remember { mutableStateOf("Box") }
    var secondaryUnit by remember { mutableStateOf("Pcs") }
    var factor by remember { mutableStateOf("12") }
    var saleSec by remember { mutableStateOf("") }
    var salePri by remember { mutableStateOf("") }
    var wholesaleSec by remember { mutableStateOf("") }
    var mrpText by remember { mutableStateOf("") }
    var purSec by remember { mutableStateOf("") }
    var gst by remember { mutableStateOf("5") }
    var stock by remember { mutableStateOf("0") }
    var low by remember { mutableStateOf("10") }
    var godown by remember { mutableStateOf("Main Shop") }
    var taxInclusive by remember { mutableStateOf(false) }
    var trackSerials by remember { mutableStateOf(false) }
    var isServiceItem by remember { mutableStateOf(false) }
    var isFixedAsset by remember { mutableStateOf(false) }
    var gstSlabThreshold by remember { mutableStateOf("") }
    var gstRateAbove by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Add Stock Item", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("new_item_name_input"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("Barcode") }, singleLine = true, modifier = Modifier.weight(1f))
                IconButton(onClick = { showScanner = true }) { Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = primaryUnit, onValueChange = { primaryUnit = it }, label = { Text("Primary (Bag/Box)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = secondaryUnit, onValueChange = { secondaryUnit = it }, label = { Text("Loose (Kg/Pcs)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = factor, onValueChange = { factor = it }, label = { Text("Factor") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(0.7f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = saleSec, onValueChange = { saleSec = it }, label = { Text("Loose Rate") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = salePri, onValueChange = { salePri = it }, label = { Text("Primary Rate") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = purSec, onValueChange = { purSec = it }, label = { Text("Pur. Rate") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = wholesaleSec, onValueChange = { wholesaleSec = it }, label = { Text("Wholesale Rate") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = mrpText, onValueChange = { mrpText = it }, label = { Text("MRP (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = hsn, onValueChange = { hsn = it }, label = { Text("HSN") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = gst, onValueChange = { gst = it }, label = { Text("GST %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(0.8f))
                OutlinedTextField(value = godown, onValueChange = { godown = it }, label = { Text("Godown") }, singleLine = true, modifier = Modifier.weight(1.2f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = stock, onValueChange = { stock = it }, label = { Text("Opening Stock") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = low, onValueChange = { low = it }, label = { Text("Low Alert") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("MRP / Tax Inclusive Rate", style = MaterialTheme.typography.bodySmall)
                Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = trackSerials,
                    onClick = { trackSerials = !trackSerials },
                    label = { Text("IMEI / SN") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isServiceItem,
                    onClick = { isServiceItem = !isServiceItem; if (isServiceItem) isFixedAsset = false },
                    label = { Text("Service") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isFixedAsset,
                    onClick = { isFixedAsset = !isFixedAsset; if (isFixedAsset) isServiceItem = false },
                    label = { Text("Fixed Asset") },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = gstSlabThreshold, onValueChange = { gstSlabThreshold = it }, label = { Text("Slab GST > ₹ (opt)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = gstRateAbove, onValueChange = { gstRateAbove = it }, label = { Text("Alt GST % (opt)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            Button(
                onClick = {
                    val f = factor.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 1.0
                    val ss = saleSec.toDoubleOrNull() ?: 0.0
                    val sp = salePri.toDoubleOrNull() ?: (ss * f)
                    onSave(
                        name, hindiName, barcode, hsn, primaryUnit, secondaryUnit, f, sp, ss,
                        purSec.toDoubleOrNull() ?: 0.0, gst.toDoubleOrNull() ?: 0.0,
                        if (isServiceItem || isFixedAsset) 0.0 else (stock.toDoubleOrNull() ?: 0.0),
                        low.toDoubleOrNull() ?: 10.0,
                        godown, taxInclusive,
                        wholesaleSec.toDoubleOrNull() ?: 0.0,
                        mrpText.toDoubleOrNull() ?: 0.0,
                        trackSerials, isServiceItem, isFixedAsset,
                        gstSlabThreshold.toDoubleOrNull() ?: 0.0,
                        gstRateAbove.toDoubleOrNull() ?: 0.0
                    )
                },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp).testTag("save_stock_item_button")
            ) { Text("Save Item") }
            Spacer(Modifier.height(14.dp))
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(onDismiss = { showScanner = false }, onBarcodeDetected = { barcode = it })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GodownTransferSheet(
    items: List<ItemEntity>,
    godownStocks: List<GodownStockEntity>,
    onDismiss: () -> Unit,
    onTransfer: (ItemEntity, String, String, Double) -> Unit
) {
    var selectedItem by remember { mutableStateOf(items.first()) }
    var fromGodown by remember { mutableStateOf(selectedItem.godownName) }
    var toGodown by remember { mutableStateOf("Godown B") }
    var qty by remember { mutableStateOf("10") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Godown Stock Transfer", style = MaterialTheme.typography.titleLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(items, key = { it.id }) { item ->
                    FilterChip(selected = selectedItem.id == item.id, onClick = { selectedItem = item; fromGodown = item.godownName }, label = { Text(item.name.take(16)) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = fromGodown, onValueChange = { fromGodown = it }, label = { Text("From Godown") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = toGodown, onValueChange = { toGodown = it }, label = { Text("To Godown") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Qty (${selectedItem.secondaryUnit})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            if (godownStocks.isNotEmpty()) {
                Text("Current Locations: ${godownStocks.filter { it.itemId == selectedItem.id }.joinToString { "${it.godownName}: ${Formatters.formatQty(it.qtySecondary)}" }}", style = MaterialTheme.typography.labelSmall)
            }
            Button(onClick = { onTransfer(selectedItem, fromGodown, toGodown, qty.toDoubleOrNull() ?: 0.0) }, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                Text("Post Stock Transfer")
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BomProductionSheet(
    items: List<ItemEntity>,
    onDismiss: () -> Unit,
    onRun: (String, ItemEntity, Double, ItemEntity, Double, ItemEntity?, Double) -> Unit
) {
    var recipeName by remember { mutableStateOf("Mill Batch Run") }
    var rawItem by remember { mutableStateOf(items.first()) }
    var finishedItem by remember { mutableStateOf(items.getOrElse(1) { items.first() }) }
    var byProduct by remember { mutableStateOf<ItemEntity?>(items.getOrNull(2)) }
    var rawQty by remember { mutableStateOf("20") }
    var finQty by remember { mutableStateOf("18") }
    var byQty by remember { mutableStateOf("2") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("BOM Auto-Production (Finished + By-Product)", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = recipeName, onValueChange = { recipeName = it }, label = { Text("Batch / Recipe Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Raw Material Consumed: ${rawItem.name}", style = MaterialTheme.typography.labelMedium)
            OutlinedTextField(value = rawQty, onValueChange = { rawQty = it }, label = { Text("Raw Qty Consumed") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Finished Good Produced: ${finishedItem.name}", style = MaterialTheme.typography.labelMedium)
            OutlinedTextField(value = finQty, onValueChange = { finQty = it }, label = { Text("Finished Qty Produced") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            if (byProduct != null) {
                Text("By-Product Recovered: ${byProduct!!.name}", style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(value = byQty, onValueChange = { byQty = it }, label = { Text("By-Product Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            Button(
                onClick = { onRun(recipeName, rawItem, rawQty.toDoubleOrNull() ?: 0.0, finishedItem, finQty.toDoubleOrNull() ?: 0.0, byProduct, byQty.toDoubleOrNull() ?: 0.0) },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) { Text("Run BOM Production") }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BulkGstRateSheet(onDismiss: () -> Unit, onApply: (Double, Double) -> Unit) {
    var gstText by remember { mutableStateOf("5") }
    var pctText by remember { mutableStateOf("0") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Bulk GST & Rate Updater", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = gstText, onValueChange = { gstText = it }, label = { Text("Set GST % for All Active Items") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = pctText, onValueChange = { pctText = it }, label = { Text("Adjust Sale Rates by % (e.g. +5 or -2)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { onApply(gstText.toDoubleOrNull() ?: 5.0, pctText.toDoubleOrNull() ?: 0.0) }, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                Text("Apply Bulk Update")
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewCompanySheet(onDismiss: () -> Unit, onCreate: (String, String, String, String, String, Double) -> Unit) {
    var name by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var upi by remember { mutableStateOf("") }
    var opening by remember { mutableStateOf("0") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Create New Company Book", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Firm / Company Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = gstin, onValueChange = { gstin = it }, label = { Text("GSTIN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = upi, onValueChange = { upi = it }, label = { Text("UPI ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = opening, onValueChange = { opening = it }, label = { Text("Opening Cash (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { onCreate(name, gstin, phone, address, upi, opening.toDoubleOrNull() ?: 0.0) }, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                Text("Create & Switch Company")
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShopProfileSheet(settings: ShopSettings, onDismiss: () -> Unit, onSave: (String, String, String, String, String, Double) -> Unit) {
    var name by remember { mutableStateOf(settings.shopName) }
    var phone by remember { mutableStateOf(settings.shopPhone) }
    var gstin by remember { mutableStateOf(settings.shopGstin) }
    var addr by remember { mutableStateOf(settings.shopAddress) }
    var upi by remember { mutableStateOf(settings.shopUpiId) }
    var open by remember { mutableStateOf(Formatters.formatQty(settings.baseOpeningCash)) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Shop Profile & UPI Settings", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Shop Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = gstin, onValueChange = { gstin = it }, label = { Text("GSTIN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = upi, onValueChange = { upi = it }, label = { Text("Shop UPI ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = open, onValueChange = { open = it }, label = { Text("Opening Cash (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { onSave(name, phone, gstin, addr, upi, open.toDoubleOrNull() ?: 0.0) }, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                Text("Save Shop Profile")
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrinterConfigSheet(
    settings: ShopSettings,
    pairedPrinters: List<PairedPrinterInfo>,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSave: (Int, String, String) -> Unit
) {
    var width by remember { mutableStateOf(settings.printerWidthMm) }
    var name by remember { mutableStateOf(settings.lastPrinterName) }
    var address by remember { mutableStateOf(settings.lastPrinterAddress) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Bluetooth ESC/POS Thermal Printer", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(selected = width == 58, onClick = { width = 58 }, label = { Text("58mm (2\")") }, modifier = Modifier.weight(1f))
                FilterChip(selected = width == 80, onClick = { width = 80 }, label = { Text("80mm (3\")") }, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Paired Bluetooth Devices", style = MaterialTheme.typography.titleSmall)
                OutlinedButton(onClick = onRefresh, shape = RoundedCornerShape(6.dp)) { Text("Refresh") }
            }
            if (pairedPrinters.isEmpty()) {
                Text("No paired Bluetooth printers found.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                pairedPrinters.forEach { p ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${p.name} (${p.address})", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { name = p.name; address = p.address }, shape = RoundedCornerShape(6.dp)) {
                            Text(if (address == p.address) "Selected" else "Select")
                        }
                    }
                }
            }
            Button(onClick = { onSave(width, name, address) }, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                Text("Save Printer")
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
