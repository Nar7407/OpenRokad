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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Edit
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
import com.example.data.service.AutoBackupStatus
import com.example.data.service.PairedPrinterInfo
import com.example.data.sync.LanSyncState
import com.example.data.sync.SyncStatusSnapshot
import com.example.domain.model.ShopRole
import com.example.domain.repository.DataHealthReport
import com.example.domain.util.EzyCalculators
import com.example.domain.util.FootwearUtils
import com.example.domain.util.Formatters
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.BarcodeStickerPrintDialog
import com.example.ui.components.FootwearItemMatrixSection
import com.example.ui.components.StaffPayrollSection
import com.example.ui.components.StockItemFormPayload
import com.example.ui.theme.AccountingMode
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularAmountStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.ui.theme.localizedFootwearColor
import com.example.ui.theme.localizedFootwearGroup
import com.example.ui.theme.localizedRole
import com.example.ui.theme.localizedRoleShort
import com.example.ui.theme.localizedSystemText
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
    onSaveItem: (StockItemFormPayload) -> Unit,
    onToggleDeadStock: (ItemEntity) -> Unit,
    onTransferGodown: (ItemEntity, String, String, Double) -> Unit,
    onRunBomProduction: (String, ItemEntity, Double, ItemEntity, Double, ItemEntity?, Double) -> Unit,
    onBulkUpdateGstAndRates: (Double, Double) -> Unit,
    onPrintBarcodeStickers: (ItemEntity, Int, Boolean, Boolean, Boolean, Boolean, String?) -> Unit = { _, _, _, _, _, _, _ -> },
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
    autoBackupStatus: AutoBackupStatus = AutoBackupStatus(),
    onRestoreLatestAutoBackup: () -> Unit = {},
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
    var editingItem by remember { mutableStateOf<ItemEntity?>(null) }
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
                        2 to strings.t("Health", "स्वास्थ्य"),
                        3 to strings.t("Sync", "सिंक"),
                        4 to strings.adminTab,
                        5 to strings.t("Payroll", "वेतन")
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
                                    Text(strings.t("Item", "सामान"), maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showGodownSheet = true },
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(strings.t("Godown", "गोदाम"), maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showBomSheet = true },
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Icon(Icons.Filled.Factory, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(strings.t("BOM", "उत्पादन"), maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showBulkSheet = true },
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = strings.t("Bulk GST/Rate Updater", "बल्क जीएसटी व भाव अपडेट"), modifier = Modifier.size(16.dp))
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
                                    text = strings.t(
                                        "Counter Operator Mode: Read-only stock & sale rate check. Purchase rates & bulk updates are restricted.",
                                        "काउंटर ऑपरेटर मोड: केवल स्टॉक व बिक्री भाव देखने की अनुमति। खरीद भाव व बल्क बदलाव सीमित हैं।"
                                    ),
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
                                    text = "${strings.t("GST Slabs", "जीएसटी स्लैब")}: ${EzyCalculators.standardGstSlabs.joinToString(" · ") { "${it.toInt()}%" }}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(strings.t("Hide Dead", "निष्क्रिय छिपाएँ"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                    Text(strings.t("ITEM / HSN / GODOWN", "सामान / एचएसएन / गोदाम"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.6f))
                                    Text(strings.t("STOCK", "स्टॉक"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                    Text(strings.t("RATE", "भाव"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                                }
                                HorizontalDivider(color = rokadColors.border)

                                if (visibleItems.isEmpty()) {
                                    Text(
                                        strings.t("No inventory items yet. Tap + Item above to add your first stock item.", "अभी कोई स्टॉक सामान नहीं है। पहला सामान जोड़ने के लिए ऊपर + सामान दबाएँ।"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                } else {
                                    visibleItems.forEachIndexed { idx, item ->
                                        val isLow = item.stockInSecondaryUnits <= item.lowStockThreshold
                                        val sizeSummary = remember(item.sizeStockJson) {
                                            FootwearUtils.formatSizeSummary(item.sizeStockJson)
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp)
                                                .background(if (idx % 2 == 1) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
                                                .clickable { onToggleDeadStock(item) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1.6f)) {
                                                Text(
                                                    text = item.name + if (item.isDeadStock) strings.t(" [DEAD]", " [निष्क्रिय]") else "",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (item.isFootwearItem) {
                                                    val footwearMeta = listOfNotNull(
                                                        item.brand.takeIf { it.isNotBlank() },
                                                        item.articleNo.takeIf { it.isNotBlank() },
                                                        item.color.takeIf { it.isNotBlank() }?.let { localizedFootwearColor(it, strings.language) },
                                                        item.footwearGroup.takeIf { it.isNotBlank() && !it.equals("General", ignoreCase = true) }
                                                            ?.let { localizedFootwearGroup(it, strings.language) }
                                                    ).joinToString(" · ")
                                                    if (footwearMeta.isNotBlank()) {
                                                        Text(
                                                            text = footwearMeta,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                            color = rokadColors.navyHeader,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    if (sizeSummary.isNotBlank()) {
                                                        Text(
                                                            text = strings.t("Sizes: $sizeSummary", "साइज: $sizeSummary"),
                                                            style = TabularSmallStyle.copy(fontSize = 10.sp),
                                                            color = rokadColors.jama,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = strings.t(
                                                        "HSN ${item.hsnCode.ifBlank { "-" }} · GST ${Formatters.formatQty(item.gstRatePercent)}% · ${item.godownName}",
                                                        "एचएसएन ${item.hsnCode.ifBlank { "-" }} · जीएसटी ${Formatters.formatQty(item.gstRatePercent)}% · ${localizedSystemText(item.godownName, strings.language)}"
                                                    ),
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
                                            if (access.canEditPurchaseRates) {
                                                IconButton(
                                                    onClick = { editingItem = item },
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .testTag("edit_item_${item.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Edit,
                                                        contentDescription = strings.t("Edit Item & Sizes", "सामान व साइज संपादित करें"),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { barcodePrintItem = item },
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .testTag("print_barcode_${item.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.QrCode2,
                                                    contentDescription = strings.t("Print Barcode Stickers", "बारकोड स्टिकर प्रिंट करें"),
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
                            Text(
                                strings.t("Recent BOM Production Runs: ${bomRecipes.size}", "हालिया उत्पादन बैच: ${bomRecipes.size}"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                                        text = strings.t("GST & Final A/c Restricted", "जीएसटी व फाइनल खाते सीमित"),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = rokadColors.naam
                                    )
                                    Text(
                                        text = strings.t(
                                            "Your active role (${localizedRole(settings.shopRole, strings.language)}) does not have access to GST returns, tax-wise trading, or profit statements. Ask the Shop Owner to grant permission in Staff & Counter Access.",
                                            "आपकी सक्रिय भूमिका (${localizedRole(settings.shopRole, strings.language)}) को जीएसटी रिटर्न, कर-वार व्यापार या लाभ-हानि विवरण देखने की अनुमति नहीं है। कृपया दुकान मालिक से अनुमति प्राप्त करें।"
                                        ),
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
                            autoBackupStatus = autoBackupStatus,
                            onRestoreLatestAutoBackup = onRestoreLatestAutoBackup,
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

    if (showAddItemSheet || editingItem != null) {
        AddStockItemSheet(
            initialItem = editingItem,
            onDismiss = {
                showAddItemSheet = false
                editingItem = null
            },
            onSave = { payload ->
                onSaveItem(payload)
                showAddItemSheet = false
                editingItem = null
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
    val strings = LocalStrings.current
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
                Text(strings.t("Traditional Bahi PDF Books", "पारंपरिक बही पीडीएफ पुस्तकें"), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onExportRokadPannaPdf,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).testTag("report_rokad_panna_pdf_button")
                    ) {
                        Text(strings.t("Rokad Panna", "रोकड़ पन्ना"), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onExportJamaBahiPdf,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).testTag("report_jama_bahi_pdf_button")
                    ) {
                        Text(strings.t("Jama Bahi PDF", "जमा बही पीडीएफ"), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onExportNakalBahiPdf,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).testTag("report_nakal_bahi_pdf_button")
                    ) {
                        Text(strings.t("Nakal Bahi PDF", "नकल बही पीडीएफ"), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onExportPurjaTakadaPdf,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).testTag("report_purja_takada_pdf_button")
                    ) {
                        Text(strings.t("Purja Takada", "पुर्जा तकादा"), style = MaterialTheme.typography.labelSmall, maxLines = 1)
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
                Text(strings.t("CA & Tally Compliance Exports", "सीए व टैली अनुपालन निर्यात"), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onExportGstr1Csv, shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f).testTag("export_gstr1_csv_button")) {
                        Text(strings.t("GSTR-1 CSV", "जीएसटीआर-1 सीएसवी"), style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onExportGstr2aCsv, shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f)) {
                        Text(strings.t("GSTR-2A CSV", "जीएसटीआर-2ए सीएसवी"), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onExportDayBookCsv, shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f).testTag("export_daybook_csv_button")) {
                        Text(strings.t("Day Book CSV", "दैनिक बही सीएसवी"), style = MaterialTheme.typography.labelSmall)
                    }
                    Button(onClick = onExportTallyJson, shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f).testTag("export_tally_json_button")) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.t("Tally JSON", "टैली जेसन"), style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedButton(
                    onClick = onOpenBankReconcile,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().testTag("reports_bank_csv_reconcile_button")
                ) {
                    Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.t("Bank Statement CSV Import & Auto-Reconcile", "बैंक स्टेटमेंट सीएसवी आयात व मिलान"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold))
                }
                OutlinedButton(
                    onClick = onOpenGstr2bReconcile,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().testTag("reports_gstr2b_reconcile_button")
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.t("GSTR-2B JSON/CSV Import & ITC Reconciliation", "जीएसटीआर-2बी आयात व आईटीसी मिलान"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold))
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
                Text(strings.t("GSTR-3B Tax Liability & ITC", "जीएसटीआर-3बी कर देयता व आईटीसी"), style = MaterialTheme.typography.titleMedium)
                DenseReportLine(
                    strings.t(
                        "Outward Sales (${summary.totalSaleInvoices} bills · B2B ${summary.b2bCount}/B2C ${summary.b2cCount})",
                        "कुल बिक्री (${summary.totalSaleInvoices} बिल · बी2बी ${summary.b2bCount}/बी2सी ${summary.b2cCount})"
                    ),
                    Formatters.formatInr(summary.taxableSales)
                )
                DenseReportLine(
                    strings.t("Inward Purchases (${summary.totalPurchaseInvoices} bills)", "कुल खरीद (${summary.totalPurchaseInvoices} बिल)"),
                    Formatters.formatInr(summary.taxablePurchases)
                )
                DenseReportLine(
                    strings.t("Output GST (CGST + SGST + IGST)", "आउटपुट जीएसटी (सीजीएसटी + एसजीएसटी + आईजीएसटी)"),
                    Formatters.formatInr(summary.totalCgstOut + summary.totalSgstOut + summary.totalIgstOut)
                )
                DenseReportLine(
                    strings.t("Input Tax Credit (GSTR-2A ITC)", "इनपुट टैक्स क्रेडिट (जीएसटीआर-2ए आईटीसी)"),
                    "-${Formatters.formatInr(summary.totalItcInput)}",
                    rokadColors.jama
                )
                HorizontalDivider(color = rokadColors.border)
                DenseReportLine(strings.t("Net GST Payable", "शुद्ध देय जीएसटी"), Formatters.formatInr(summary.netGstPayable), rokadColors.naam, bold = true)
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
                Text(strings.t("Automatic Tax-Wise Trading A/c", "स्वचालित कर-वार व्यापार खाता"), style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(6.dp)
                ) {
                    Text(strings.t("TAX BUCKET", "कर श्रेणी"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.4f))
                    Text(strings.t("SALES", "बिक्री"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    Text(strings.t("PURCHASE", "खरीद"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                }
                summary.taxWiseTrading.forEach { slab ->
                    val localizedSlabLabel = if (strings.isHindi) {
                        slab.gstLabel
                            .replace("Exempt", "कर-मुक्त")
                            .replace("GST", "जीएसटी")
                            .replace("Slab", "स्लैब")
                    } else {
                        slab.gstLabel
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
                        Text(localizedSlabLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.4f))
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
                    Text(strings.t("Profit & Loss Statement", "लाभ व हानि विवरण"), style = MaterialTheme.typography.titleMedium)
                    DenseReportLine(strings.t("Est. Gross Profit", "अनुमानित सकल लाभ"), Formatters.formatInr(summary.estimatedGrossProfit))
                    DenseReportLine(strings.t("Freight / Hamali Income", "भाड़ा / हमाली आय"), "+${Formatters.formatInr(summary.freightIncome)}")
                    DenseReportLine(strings.t("Shop Expenses + Holayti", "दुकान खर्च व होलायती"), "-${Formatters.formatInr(summary.shopExpenses)}")
                    DenseReportLine(strings.t("Kasar / Discounts Allowed", "कसर / दी गई छूट"), "-${Formatters.formatInr(summary.discountsAllowed)}")
                    HorizontalDivider(color = rokadColors.border)
                    DenseReportLine(strings.t("Estimated Net Profit", "अनुमानित शुद्ध लाभ"), Formatters.formatInr(summary.estimatedNetProfit), rokadColors.jama, bold = true)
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
    val strings = LocalStrings.current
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
                Text(strings.t("Accounting Terminology Mode", "लेखा शब्दावली प्रणाली"), style = MaterialTheme.typography.titleMedium)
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
                                text = if (strings.isHindi) mode.labelHi else mode.labelEn,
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
                        Text(strings.t("Multi-Company Books (${companies.size})", "बहु-कंपनी बही (${companies.size})"), style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(onClick = { showNewCompanySheet = true }, shape = RoundedCornerShape(6.dp), modifier = Modifier.height(34.dp)) {
                        Text(strings.t("+ Company", "+ नई फर्म"), style = MaterialTheme.typography.labelSmall)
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
                                Text(
                                    strings.t(
                                        "FY ${co.financialYear} · ${co.gstin.ifBlank { "Non-GST" }}",
                                        "वित्तीय वर्ष ${co.financialYear} · ${co.gstin.ifBlank { "गैर-जीएसटी" }}"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (active) Text(strings.t("ACTIVE", "सक्रिय"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = rokadColors.jama)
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
                    Text(strings.t("Data Freezing & Role Permissions", "डेटा लॉक व भूमिका अनुमतियाँ"), style = MaterialTheme.typography.titleMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = freezeDateInput,
                        onValueChange = { freezeDateInput = it },
                        label = { Text(strings.t("Freeze Entries <= Date (yyyy-MM-dd)", "इस तिथि तक प्रविष्टि लॉक (वर्ष-माह-दिन)")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onSetFrozenDate(freezeDateInput) },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(50.dp)
                    ) { Text(strings.t("Apply", "लागू करें")) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(strings.t("Active 4-Role Access Profile", "सक्रिय 4-भूमिका अधिकार प्रोफ़ाइल"), style = MaterialTheme.typography.labelMedium)
                }
                val isCloudBoundStaff = settings.cloudShopId.isNotBlank() && settings.shopRole != ShopRole.OWNER
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    ShopRole.entries.forEach { role ->
                        FilterChip(
                            selected = settings.shopRole == role,
                            enabled = !isCloudBoundStaff,
                            onClick = { onSetShopRole(role) },
                            label = { Text(localizedRoleShort(role, strings.language), maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenStaffAccessTab,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().height(40.dp).testTag("admin_open_staff_access_button")
                ) {
                    Text(strings.t("Open Staff & Counter Access (Invite Codes & Permissions)", "स्टाफ व काउंटर अधिकार खोलें (आमंत्रण कोड व अनुमतियाँ)"))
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
                Text(strings.shopProfile)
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
                Text(strings.t("${settings.printerWidthMm}mm Printer", "${settings.printerWidthMm} मिमी प्रिंटर"))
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
    initialItem: ItemEntity? = null,
    onDismiss: () -> Unit,
    onSave: (StockItemFormPayload) -> Unit
) {
    val strings = LocalStrings.current
    var name by remember(initialItem?.id) { mutableStateOf(initialItem?.name ?: "") }
    var hindiName by remember(initialItem?.id) { mutableStateOf(initialItem?.hindiName ?: "") }
    var barcode by remember(initialItem?.id) { mutableStateOf(initialItem?.barcode ?: "") }
    var hsn by remember(initialItem?.id) { mutableStateOf(initialItem?.hsnCode ?: "") }
    var primaryUnit by remember(initialItem?.id) { mutableStateOf(initialItem?.primaryUnit ?: strings.t("Box", "बोरी")) }
    var secondaryUnit by remember(initialItem?.id) { mutableStateOf(initialItem?.secondaryUnit ?: strings.t("Pcs", "नग")) }
    var factor by remember(initialItem?.id) { mutableStateOf(initialItem?.conversionFactor?.let { Formatters.formatQty(it) } ?: "12") }
    var saleSec by remember(initialItem?.id) { mutableStateOf(initialItem?.saleRateSecondary?.takeIf { it > 0 }?.let { Formatters.formatQty(it) } ?: "") }
    var salePri by remember(initialItem?.id) { mutableStateOf(initialItem?.saleRatePrimary?.takeIf { it > 0 }?.let { Formatters.formatQty(it) } ?: "") }
    var wholesaleSec by remember(initialItem?.id) { mutableStateOf(initialItem?.wholesaleRate?.takeIf { it > 0 }?.let { Formatters.formatQty(it) } ?: "") }
    var mrpText by remember(initialItem?.id) { mutableStateOf(initialItem?.mrp?.takeIf { it > 0 }?.let { Formatters.formatQty(it) } ?: "") }
    var purSec by remember(initialItem?.id) { mutableStateOf(initialItem?.purchaseRateSecondary?.takeIf { it > 0 }?.let { Formatters.formatQty(it) } ?: "") }
    var gst by remember(initialItem?.id) { mutableStateOf(initialItem?.gstRatePercent?.let { Formatters.formatQty(it) } ?: "5") }
    var stock by remember(initialItem?.id) { mutableStateOf(initialItem?.stockInSecondaryUnits?.let { Formatters.formatQty(it) } ?: "0") }
    var low by remember(initialItem?.id) { mutableStateOf(initialItem?.lowStockThreshold?.let { Formatters.formatQty(it) } ?: "10") }
    var godown by remember(initialItem?.id) { mutableStateOf(initialItem?.godownName ?: strings.t("Main Shop", "मुख्य दुकान")) }
    var taxInclusive by remember(initialItem?.id) { mutableStateOf(initialItem?.isTaxInclusive ?: false) }
    var trackSerials by remember(initialItem?.id) { mutableStateOf(initialItem?.trackSerials ?: false) }
    var isServiceItem by remember(initialItem?.id) { mutableStateOf(initialItem?.isServiceItem ?: false) }
    var isFixedAsset by remember(initialItem?.id) { mutableStateOf(initialItem?.isFixedAsset ?: false) }
    var gstSlabThreshold by remember(initialItem?.id) { mutableStateOf(initialItem?.gstSlabThreshold?.takeIf { it > 0 }?.let { Formatters.formatQty(it) } ?: "") }
    var gstRateAbove by remember(initialItem?.id) { mutableStateOf(initialItem?.gstRateAboveThreshold?.takeIf { it > 0 }?.let { Formatters.formatQty(it) } ?: "") }
    var showScanner by remember { mutableStateOf(false) }

    // Optional Additive Footwear Mode fields
    var footwearMode by remember(initialItem?.id) { mutableStateOf(initialItem?.isFootwearItem ?: false) }
    var brand by remember(initialItem?.id) { mutableStateOf(initialItem?.brand ?: "") }
    var articleNo by remember(initialItem?.id) { mutableStateOf(initialItem?.articleNo ?: "") }
    var color by remember(initialItem?.id) { mutableStateOf(initialItem?.color ?: "") }
    var footwearGroup by remember(initialItem?.id) { mutableStateOf(initialItem?.footwearGroup?.ifBlank { "Gents" } ?: "Gents") }
    var pairsPerCarton by remember(initialItem?.id) { mutableIntStateOf(initialItem?.pairsPerCarton?.coerceAtLeast(1) ?: 12) }
    var sizeStock by remember(initialItem?.id) { mutableStateOf(FootwearUtils.parseSizeStock(initialItem?.sizeStockJson ?: "")) }

    val isFootwearSlabActive = (gstSlabThreshold.toDoubleOrNull() == 1000.0 && gstRateAbove.toDoubleOrNull() == 18.0 && gst.toDoubleOrNull() == 5.0)

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                if (initialItem == null) strings.t("Add Stock Item", "नया स्टॉक सामान जोड़ें")
                else strings.t("Edit Stock Item", "स्टॉक सामान संपादित करें"),
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.t("Item Name", "सामान का नाम")) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("new_item_name_input"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text(strings.scanBarcode) }, singleLine = true, modifier = Modifier.weight(1f))
                IconButton(onClick = { showScanner = true }) { Icon(Icons.Filled.QrCodeScanner, contentDescription = strings.t("Scan", "स्कैन")) }
            }

            // Optional Footwear Size-Run Matrix Section
            FootwearItemMatrixSection(
                enabled = footwearMode,
                onEnabledChange = { turnedOn ->
                    footwearMode = turnedOn
                    if (turnedOn && initialItem == null) {
                        primaryUnit = "Carton"
                        secondaryUnit = "Pair"
                        factor = pairsPerCarton.toString()
                    }
                },
                brand = brand,
                onBrandChange = { brand = it },
                articleNo = articleNo,
                onArticleNoChange = { articleNo = it },
                color = color,
                onColorChange = { color = it },
                footwearGroup = footwearGroup,
                onFootwearGroupChange = { footwearGroup = it },
                pairsPerCarton = pairsPerCarton,
                onPairsPerCartonChange = { pack ->
                    pairsPerCarton = pack
                    if (footwearMode) factor = pack.toString()
                },
                sizeStock = sizeStock,
                onSizeStockChange = { updated ->
                    sizeStock = updated
                    stock = FootwearUtils.totalPairs(updated).toString()
                },
                footwearGstSlabActive = isFootwearSlabActive,
                onToggleFootwearGstSlab = { enable ->
                    if (enable) {
                        gst = "5"
                        gstSlabThreshold = "1000"
                        gstRateAbove = "18"
                    } else {
                        gstSlabThreshold = ""
                        gstRateAbove = ""
                    }
                }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = primaryUnit, onValueChange = { primaryUnit = it }, label = { Text(strings.t("Primary (Bag/Box)", "मुख्य (बोरी/पेटी)")) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = secondaryUnit, onValueChange = { secondaryUnit = it }, label = { Text(strings.t("Loose (Kg/Pcs)", "खुदरा (किग्रा/नग)")) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = factor, onValueChange = { factor = it }, label = { Text(strings.t("Factor", "गुणांक")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(0.7f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = saleSec, onValueChange = { saleSec = it }, label = { Text(strings.t("Loose Rate", "खुदरा भाव")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = salePri, onValueChange = { salePri = it }, label = { Text(strings.t("Primary Rate", "थोक पैक भाव")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = purSec, onValueChange = { purSec = it }, label = { Text(strings.t("Pur. Rate", "खरीद भाव")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = wholesaleSec, onValueChange = { wholesaleSec = it }, label = { Text(strings.t("Wholesale Rate", "थोक भाव")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = mrpText, onValueChange = { mrpText = it }, label = { Text(strings.t("MRP (₹)", "एमआरपी (₹)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = hsn, onValueChange = { hsn = it }, label = { Text(strings.t("HSN", "एचएसएन")) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = gst, onValueChange = { gst = it }, label = { Text(strings.t("GST %", "जीएसटी %")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(0.8f))
                OutlinedTextField(value = godown, onValueChange = { godown = it }, label = { Text(strings.t("Godown", "गोदाम")) }, singleLine = true, modifier = Modifier.weight(1.2f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = if (footwearMode && sizeStock.isNotEmpty()) FootwearUtils.totalPairs(sizeStock).toString() else stock,
                    onValueChange = { stock = it },
                    enabled = !(footwearMode && sizeStock.isNotEmpty()),
                    label = { Text(strings.t("Opening Stock", "प्रारंभिक स्टॉक")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(value = low, onValueChange = { low = it }, label = { Text(strings.t("Low Alert", "कम स्टॉक सीमा")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(strings.t("MRP / Tax Inclusive Rate", "कर सहित भाव (एमआरपी)"), style = MaterialTheme.typography.bodySmall)
                Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = trackSerials,
                    onClick = { trackSerials = !trackSerials },
                    label = { Text(strings.t("IMEI / SN", "आईएमईआई / क्रम")) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isServiceItem,
                    onClick = { isServiceItem = !isServiceItem; if (isServiceItem) isFixedAsset = false },
                    label = { Text(strings.t("Service", "सेवा")) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isFixedAsset,
                    onClick = { isFixedAsset = !isFixedAsset; if (isFixedAsset) isServiceItem = false },
                    label = { Text(strings.t("Fixed Asset", "स्थायी संपत्ति")) },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = gstSlabThreshold, onValueChange = { gstSlabThreshold = it }, label = { Text(strings.t("Slab GST > ₹ (opt)", "स्लैब सीमा > ₹")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = gstRateAbove, onValueChange = { gstRateAbove = it }, label = { Text(strings.t("Alt GST % (opt)", "दूसरी जीएसटी %")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            Button(
                onClick = {
                    val f = factor.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 1.0
                    val ss = saleSec.toDoubleOrNull() ?: 0.0
                    val sp = salePri.toDoubleOrNull() ?: (ss * f)
                    val encodedSizes = if (footwearMode) FootwearUtils.encodeSizeStock(sizeStock) else ""
                    val computedStock = if (isServiceItem || isFixedAsset) 0.0
                    else if (footwearMode && encodedSizes.isNotBlank()) FootwearUtils.totalPairs(sizeStock).toDouble()
                    else (stock.toDoubleOrNull() ?: 0.0)
                    onSave(
                        StockItemFormPayload(
                            existingId = initialItem?.id,
                            name = name,
                            hindiName = hindiName,
                            barcode = barcode,
                            hsnCode = hsn,
                            primaryUnit = primaryUnit,
                            secondaryUnit = secondaryUnit,
                            conversionFactor = f,
                            saleRatePrimary = sp,
                            saleRateSecondary = ss,
                            purchaseRateSecondary = purSec.toDoubleOrNull() ?: 0.0,
                            gstRatePercent = gst.toDoubleOrNull() ?: 0.0,
                            stockInSecondaryUnits = computedStock,
                            lowStockThreshold = low.toDoubleOrNull() ?: 10.0,
                            godownName = godown,
                            isTaxInclusive = taxInclusive,
                            wholesaleRate = wholesaleSec.toDoubleOrNull() ?: 0.0,
                            mrp = mrpText.toDoubleOrNull() ?: 0.0,
                            trackSerials = trackSerials,
                            isServiceItem = isServiceItem,
                            isFixedAsset = isFixedAsset,
                            gstSlabThreshold = gstSlabThreshold.toDoubleOrNull() ?: 0.0,
                            gstRateAboveThreshold = gstRateAbove.toDoubleOrNull() ?: 0.0,
                            brand = if (footwearMode) brand.trim() else "",
                            articleNo = if (footwearMode) articleNo.trim() else "",
                            color = if (footwearMode) color.trim() else "",
                            footwearGroup = if (footwearMode) footwearGroup.trim() else "",
                            sizeStockJson = encodedSizes,
                            pairsPerCarton = pairsPerCarton.coerceAtLeast(1)
                        )
                    )
                },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp).testTag("save_stock_item_button")
            ) { Text(strings.t("Save Item", "सामान सहेजें")) }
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
    val strings = LocalStrings.current
    var selectedItem by remember { mutableStateOf(items.first()) }
    var fromGodown by remember { mutableStateOf(selectedItem.godownName) }
    var toGodown by remember { mutableStateOf(strings.t("Godown B", "गोदाम बी")) }
    var qty by remember { mutableStateOf("10") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.t("Godown Stock Transfer", "गोदाम स्टॉक स्थानांतरण"), style = MaterialTheme.typography.titleLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(items, key = { it.id }) { item ->
                    FilterChip(selected = selectedItem.id == item.id, onClick = { selectedItem = item; fromGodown = item.godownName }, label = { Text(item.name.take(16)) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = fromGodown, onValueChange = { fromGodown = it }, label = { Text(strings.t("From Godown", "स्रोत गोदाम")) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = toGodown, onValueChange = { toGodown = it }, label = { Text(strings.t("To Godown", "लक्ष्य गोदाम")) }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text(strings.t("Qty (${selectedItem.secondaryUnit})", "मात्रा (${selectedItem.secondaryUnit})")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            if (godownStocks.isNotEmpty()) {
                Text(
                    strings.t("Current Locations", "वर्तमान स्थान") + ": " +
                        godownStocks.filter { it.itemId == selectedItem.id }.joinToString { "${localizedSystemText(it.godownName, strings.language)}: ${Formatters.formatQty(it.qtySecondary)}" },
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Button(onClick = { onTransfer(selectedItem, fromGodown, toGodown, qty.toDoubleOrNull() ?: 0.0) }, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                Text(strings.t("Post Stock Transfer", "स्टॉक स्थानांतरण दर्ज करें"))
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
    val strings = LocalStrings.current
    var recipeName by remember { mutableStateOf(strings.t("Mill Batch Run", "मिल उत्पादन बैच")) }
    var rawItem by remember { mutableStateOf(items.first()) }
    var finishedItem by remember { mutableStateOf(items.getOrElse(1) { items.first() }) }
    var byProduct by remember { mutableStateOf<ItemEntity?>(items.getOrNull(2)) }
    var rawQty by remember { mutableStateOf("20") }
    var finQty by remember { mutableStateOf("18") }
    var byQty by remember { mutableStateOf("2") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(strings.t("BOM Auto-Production (Finished + By-Product)", "स्वचालित उत्पादन (तैयार माल व उप-उत्पाद)"), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = recipeName, onValueChange = { recipeName = it }, label = { Text(strings.t("Batch / Recipe Name", "बैच / नुस्खा नाम")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text(strings.t("Raw Material Consumed: ${rawItem.name}", "कच्चा माल खपत: ${rawItem.name}"), style = MaterialTheme.typography.labelMedium)
            OutlinedTextField(value = rawQty, onValueChange = { rawQty = it }, label = { Text(strings.t("Raw Qty Consumed", "कच्चे माल की मात्रा")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            Text(strings.t("Finished Good Produced: ${finishedItem.name}", "तैयार माल उत्पादन: ${finishedItem.name}"), style = MaterialTheme.typography.labelMedium)
            OutlinedTextField(value = finQty, onValueChange = { finQty = it }, label = { Text(strings.t("Finished Qty Produced", "तैयार माल की मात्रा")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            if (byProduct != null) {
                Text(strings.t("By-Product Recovered: ${byProduct!!.name}", "प्राप्त उप-उत्पाद: ${byProduct!!.name}"), style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(value = byQty, onValueChange = { byQty = it }, label = { Text(strings.t("By-Product Qty", "उप-उत्पाद मात्रा")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            Button(
                onClick = { onRun(recipeName, rawItem, rawQty.toDoubleOrNull() ?: 0.0, finishedItem, finQty.toDoubleOrNull() ?: 0.0, byProduct, byQty.toDoubleOrNull() ?: 0.0) },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) { Text(strings.t("Run BOM Production", "उत्पादन दर्ज करें")) }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BulkGstRateSheet(onDismiss: () -> Unit, onApply: (Double, Double) -> Unit) {
    val strings = LocalStrings.current
    var gstText by remember { mutableStateOf("5") }
    var pctText by remember { mutableStateOf("0") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.t("Bulk GST & Rate Updater", "बल्क जीएसटी व भाव अपडेट"), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = gstText, onValueChange = { gstText = it }, label = { Text(strings.t("Set GST % for All Active Items", "सभी सक्रिय सामान के लिए जीएसटी %")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = pctText, onValueChange = { pctText = it }, label = { Text(strings.t("Adjust Sale Rates by % (e.g. +5 or -2)", "बिक्री भाव में % बदलाव (जैसे +5 या -2)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { onApply(gstText.toDoubleOrNull() ?: 5.0, pctText.toDoubleOrNull() ?: 0.0) }, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                Text(strings.t("Apply Bulk Update", "बल्क अपडेट लागू करें"))
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewCompanySheet(onDismiss: () -> Unit, onCreate: (String, String, String, String, String, Double) -> Unit) {
    val strings = LocalStrings.current
    var name by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var upi by remember { mutableStateOf("") }
    var opening by remember { mutableStateOf("0") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(strings.t("Create New Company Book", "नई कंपनी बही बनाएँ"), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.shopNameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = gstin, onValueChange = { gstin = it }, label = { Text(strings.t("GSTIN", "जीएसटीआईएन")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phone) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(strings.t("Address", "पता")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = upi, onValueChange = { upi = it }, label = { Text(strings.t("UPI ID", "यूपीआई आईडी")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = opening, onValueChange = { opening = it }, label = { Text(strings.openingCashLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { onCreate(name, gstin, phone, address, upi, opening.toDoubleOrNull() ?: 0.0) }, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                Text(strings.t("Create & Switch Company", "फर्म बनाएँ व बदलें"))
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShopProfileSheet(settings: ShopSettings, onDismiss: () -> Unit, onSave: (String, String, String, String, String, Double) -> Unit) {
    val strings = LocalStrings.current
    var name by remember { mutableStateOf(settings.shopName) }
    var phone by remember { mutableStateOf(settings.shopPhone) }
    var gstin by remember { mutableStateOf(settings.shopGstin) }
    var addr by remember { mutableStateOf(settings.shopAddress) }
    var upi by remember { mutableStateOf(settings.shopUpiId) }
    var open by remember { mutableStateOf(Formatters.formatQty(settings.baseOpeningCash)) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(strings.t("Shop Profile & UPI Settings", "दुकान प्रोफ़ाइल व यूपीआई सेटिंग्स"), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.shopNameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phone) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = gstin, onValueChange = { gstin = it }, label = { Text(strings.t("GSTIN", "जीएसटीआईएन")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text(strings.t("Address", "पता")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = upi, onValueChange = { upi = it }, label = { Text(strings.t("Shop UPI ID", "दुकान की यूपीआई आईडी")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = open, onValueChange = { open = it }, label = { Text(strings.openingCashLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { onSave(name, phone, gstin, addr, upi, open.toDoubleOrNull() ?: 0.0) }, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                Text(strings.t("Save Shop Profile", "दुकान प्रोफ़ाइल सहेजें"))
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
    val strings = LocalStrings.current
    var width by remember { mutableStateOf(settings.printerWidthMm) }
    var name by remember { mutableStateOf(settings.lastPrinterName) }
    var address by remember { mutableStateOf(settings.lastPrinterAddress) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.t("Bluetooth Thermal Printer", "ब्लूटूथ थर्मल प्रिंटर"), style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(selected = width == 58, onClick = { width = 58 }, label = { Text(strings.t("58mm (2\")", "58 मिमी (2 इंच)")) }, modifier = Modifier.weight(1f))
                FilterChip(selected = width == 80, onClick = { width = 80 }, label = { Text(strings.t("80mm (3\")", "80 मिमी (3 इंच)")) }, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(strings.t("Paired Bluetooth Devices", "जुड़े हुए ब्लूटूथ उपकरण"), style = MaterialTheme.typography.titleSmall)
                OutlinedButton(onClick = onRefresh, shape = RoundedCornerShape(6.dp)) { Text(strings.t("Refresh", "ताज़ा करें")) }
            }
            if (pairedPrinters.isEmpty()) {
                Text(strings.t("No paired Bluetooth printers found.", "कोई जुड़ा हुआ ब्लूटूथ प्रिंटर नहीं मिला।"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                pairedPrinters.forEach { p ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${p.name} (${p.address})", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { name = p.name; address = p.address }, shape = RoundedCornerShape(6.dp)) {
                            Text(if (address == p.address) strings.t("Selected", "चयनित") else strings.t("Select", "चुनें"))
                        }
                    }
                }
            }
            Button(onClick = { onSave(width, name, address) }, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                Text(strings.t("Save Printer", "प्रिंटर सहेजें"))
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
