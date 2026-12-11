package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.CompanySetupDialog
import com.example.ui.components.GeneratedBillReceiptSheet
import com.example.ui.components.RokadTopAppBar
import com.example.ui.components.SyncStatusBottomSheet
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.screens.QuickBillScreen
import com.example.ui.screens.RokadPannaScreen
import com.example.ui.theme.BilingualStrings
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.RokadKhataTheme
import com.example.ui.viewmodel.RokadUiEvent
import com.example.ui.viewmodel.RokadViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.serialization.Serializable

@Serializable
data object RokadRoute

@Serializable
data object QuickBillRoute

@Serializable
data object PartiesRoute

@Serializable
data object ReportsRoute

private data class TopLevelTab(
    val route: Any,
    val labelSelector: (BilingualStrings) -> String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.WHITE, AndroidColor.WHITE)
        )
        setContent {
            RokadKhataAppRoot()
        }
    }
}

@Composable
fun RokadKhataAppRoot(
    viewModel: RokadViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isSettingsLoaded by viewModel.isSettingsLoaded.collectAsStateWithLifecycle()
    val companies by viewModel.companies.collectAsStateWithLifecycle()
    val activeBookType by viewModel.activeBookType.collectAsStateWithLifecycle()
    val rokadDayState by viewModel.rokadDayState.collectAsStateWithLifecycle()
    val unsettledUchanti by viewModel.unsettledUchanti.collectAsStateWithLifecycle()
    val monthBookSummaries by viewModel.monthBookSummaries.collectAsStateWithLifecycle()
    val parties by viewModel.parties.collectAsStateWithLifecycle()
    val recentPaymentsByParty by viewModel.recentPaymentsByParty.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val godownStocks by viewModel.godownStocks.collectAsStateWithLifecycle()
    val bomRecipes by viewModel.bomRecipes.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val quickBillState by viewModel.quickBillState.collectAsStateWithLifecycle()
    val partyLast3DealsByItem by viewModel.partyLast3DealsByItem.collectAsStateWithLifecycle()
    val selectedParty by viewModel.selectedParty.collectAsStateWithLifecycle()
    val selectedPartyLedger by viewModel.selectedPartyLedger.collectAsStateWithLifecycle()
    val caReportSummary by viewModel.caReportSummary.collectAsStateWithLifecycle()
    val dataHealthReport by viewModel.dataHealthReport.collectAsStateWithLifecycle()
    val googleSession by viewModel.googleSession.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val lanSyncState by viewModel.lanSyncState.collectAsStateWithLifecycle()
    val pairedPrinters by viewModel.pairedPrinters.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    var moreInitialSubTab by remember { mutableIntStateOf(0) }
    var showSyncStatusSheet by remember { mutableStateOf(false) }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onDriveConsentActivityResult(result.data)
    }

    // Continuous lifecycle sync triggers: ON_RESUME pull+push & realtime, ON_STOP pause + silent auto-backup
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onAppForegrounded()
                Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppBackgrounded()
                    viewModel.performSilentAutoBackupIfEnabled()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is RokadUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is RokadUiEvent.LaunchIntent -> {
                    runCatching { context.startActivity(event.intent) }
                        .onFailure { snackbarHostState.showSnackbar("No app available to handle this action.") }
                }
                is RokadUiEvent.LaunchIntentSender -> {
                    runCatching {
                        driveConsentLauncher.launch(IntentSenderRequest.Builder(event.intentSender).build())
                    }.onFailure {
                        snackbarHostState.showSnackbar("Unable to launch Google Drive consent prompt.")
                    }
                }
            }
        }
    }

    val tabs = remember {
        listOf(
            TopLevelTab(
                route = RokadRoute,
                labelSelector = { it.tabRokad },
                selectedIcon = Icons.Filled.AccountBalanceWallet,
                unselectedIcon = Icons.Outlined.AccountBalanceWallet,
                testTag = "nav_tab_rokad"
            ),
            TopLevelTab(
                route = QuickBillRoute,
                labelSelector = { it.tabBill },
                selectedIcon = Icons.Filled.ReceiptLong,
                unselectedIcon = Icons.Outlined.ReceiptLong,
                testTag = "nav_tab_quick_bill"
            ),
            TopLevelTab(
                route = PartiesRoute,
                labelSelector = { it.tabParties },
                selectedIcon = Icons.Filled.Groups,
                unselectedIcon = Icons.Outlined.Groups,
                testTag = "nav_tab_parties"
            ),
            TopLevelTab(
                route = ReportsRoute,
                labelSelector = { it.tabMore },
                selectedIcon = Icons.Filled.GridView,
                unselectedIcon = Icons.Outlined.GridView,
                testTag = "nav_tab_reports"
            )
        )
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    RokadKhataTheme(
        language = settings.language,
        accountingMode = settings.accountingMode
    ) {
        val strings = LocalStrings.current
        val rokadColors = LocalRokadColors.current
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    RokadTopAppBar(
                        shopName = settings.shopName,
                        syncStatus = syncStatus,
                        onSelectLanguage = viewModel::setLanguage,
                        onSyncBadgeClick = { showSyncStatusSheet = true }
                    )
                },
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail) {
                        CrispBottomNavBar(
                            tabs = tabs,
                            currentDestination = currentDestination,
                            strings = strings,
                            onSelectTab = { route -> navigateTopLevel(route) }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .navigationBarsPadding(),
                            containerColor = Color.White
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentDestination?.hasRoute(tab.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.labelSelector(strings),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.labelSelector(strings),
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = rokadColors.navyHeader,
                                        selectedTextColor = rokadColors.navyHeader,
                                        indicatorColor = Color(0xFFF1F5F9),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                        VerticalDivider(thickness = 1.dp, color = rokadColors.border)
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = RokadRoute
                        ) {
                            composable<RokadRoute> {
                                RokadPannaScreen(
                                    dayState = rokadDayState,
                                    activeBookType = activeBookType,
                                    unsettledUchanti = unsettledUchanti,
                                    monthSummaries = monthBookSummaries,
                                    parties = parties,
                                    onSelectBookType = viewModel::setBookType,
                                    onShiftDate = viewModel::shiftRokadDate,
                                    onSelectDate = viewModel::setDateIso,
                                    onJumpToday = viewModel::jumpToToday,
                                    onSaveEntry = viewModel::saveRokadEntry,
                                    onDeleteEntry = viewModel::deleteRokadEntry,
                                    onSettleUchanti = viewModel::settleUchantiAdvance,
                                    onExportRokadPdf = viewModel::exportRokadPannaPdf,
                                    onCreatePartyInline = viewModel::createPartyInline,
                                    onQuickBillNavigate = { navigateTopLevel(QuickBillRoute) }
                                )
                            }

                            composable<QuickBillRoute> {
                                QuickBillScreen(
                                    billState = quickBillState,
                                    parties = parties,
                                    items = items,
                                    recentInvoices = invoices,
                                    partyLast3DealsByItem = partyLast3DealsByItem,
                                    onSetVoucherType = viewModel::setBillVoucherType,
                                    onSelectParty = viewModel::selectBillParty,
                                    onUpdateWalkIn = viewModel::updateBillWalkIn,
                                    onUpdateFlags = viewModel::updateBillFlags,
                                    onAttachDocument = viewModel::attachDocumentToBill,
                                    onAddItem = { viewModel.addItemToBill(it) },
                                    onCreatePartyInline = viewModel::createPartyInline,
                                    onCreateItemInline = viewModel::createItemInlineAndAddToBill,
                                    onBarcodeScanned = viewModel::onBarcodeScanned,
                                    onUpdateTalpati = viewModel::updateBillLineTalpati,
                                    onUpdateRate = viewModel::updateBillLineRate,
                                    onToggleUnit = viewModel::toggleBillLineUnit,
                                    onRemoveLine = viewModel::removeBillLine,
                                    onUpdateFinancials = viewModel::updateBillFinancials,
                                    onFillFullPaid = viewModel::fillFullPaidAmount,
                                    onSaveBill = viewModel::saveQuickBill,
                                    onOpenRecentInvoice = viewModel::openInvoicePreview
                                )
                            }

                            composable<PartiesRoute> {
                                PartiesScreen(
                                    parties = parties,
                                    reminders = reminders,
                                    recentPaymentsByParty = recentPaymentsByParty,
                                    selectedParty = selectedParty,
                                    selectedPartyLedger = selectedPartyLedger,
                                    onSelectParty = viewModel::selectPartyForLedger,
                                    onSaveParty = { name, nick, phone, gstin, addr, city, state, dealer, type, openBal, days ->
                                        viewModel.saveParty(
                                            name = name,
                                            nickname = nick,
                                            phone = phone,
                                            gstin = gstin,
                                            address = addr,
                                            cityArea = city,
                                            stateName = state,
                                            dealerType = dealer,
                                            partyType = type,
                                            openingBalance = openBal,
                                            creditDaysLimit = days
                                        )
                                    },
                                    onClearPartyAccount = { viewModel.clearPartyAccount(it) },
                                    onSendReminder = viewModel::sendTakadaWhatsAppReminder,
                                    onExportLedgerPdf = viewModel::sharePartyLedgerPdf,
                                    onExportPurjaPdf = viewModel::exportPurjaTakadaPdf,
                                    onQuickCollectJama = { party, amt, mode ->
                                        viewModel.saveRokadEntry(
                                            flowType = "JAMA",
                                            party = party,
                                            walkInName = party.name,
                                            amount = amt,
                                            discountOrExpense = 0.0,
                                            paymentMode = mode,
                                            narration = "Takada Vasuli"
                                        )
                                    },
                                    onAddReminder = viewModel::addReminderTodo,
                                    onToggleReminderDone = viewModel::toggleReminderDone,
                                    onDeleteReminder = viewModel::deleteReminder
                                )
                            }

                            composable<ReportsRoute> {
                                MoreHubScreen(
                                    initialSubTab = moreInitialSubTab,
                                    items = items,
                                    companies = companies,
                                    godownStocks = godownStocks,
                                    bomRecipes = bomRecipes,
                                    caReportSummary = caReportSummary,
                                    dataHealthReport = dataHealthReport,
                                    googleSession = googleSession,
                                    settings = settings,
                                    pendingSyncCount = pendingSyncCount,
                                    isSyncing = isSyncing,
                                    lanSyncState = lanSyncState,
                                    pairedPrinters = pairedPrinters,
                                    onSaveItem = { name, hi, bar, hsn, pU, sU, fac, sP, sS, pS, gst, stk, low, godown, taxInc ->
                                        viewModel.saveStockItem(
                                            name = name,
                                            hindiName = hi,
                                            barcode = bar,
                                            hsnCode = hsn,
                                            primaryUnit = pU,
                                            secondaryUnit = sU,
                                            conversionFactor = fac,
                                            saleRatePrimary = sP,
                                            saleRateSecondary = sS,
                                            purchaseRateSecondary = pS,
                                            gstRatePercent = gst,
                                            stockInSecondaryUnits = stk,
                                            lowStockThreshold = low,
                                            godownName = godown,
                                            isTaxInclusive = taxInc
                                        )
                                    },
                                    onToggleDeadStock = viewModel::toggleItemDeadStock,
                                    onTransferGodown = viewModel::transferGodown,
                                    onRunBomProduction = viewModel::runBomProduction,
                                    onBulkUpdateGstAndRates = viewModel::bulkUpdateGstAndRates,
                                    onExportGstr1Csv = viewModel::exportGstr1Csv,
                                    onExportGstr2aCsv = viewModel::exportGstr2aCsv,
                                    onExportDayBookCsv = viewModel::exportDayBookCsv,
                                    onExportTallyJson = viewModel::exportTallyJson,
                                    onExportRokadPannaPdf = viewModel::exportRokadPannaPdf,
                                    onExportJamaBahiPdf = viewModel::exportJamaBahiPdf,
                                    onExportNakalBahiPdf = viewModel::exportNakalBahiPdf,
                                    onExportPurjaTakadaPdf = { viewModel.exportPurjaTakadaPdf("ALL") },
                                    onRunDataHealthAudit = viewModel::runDataHealthAudit,
                                    onRecompileLedger = viewModel::recompileAndRepairLedger,
                                    onYearEndCarryForward = viewModel::performYearEndCarryForward,
                                    onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
                                    onGrantDriveAccess = { viewModel.requestGoogleDriveAccess(context) },
                                    onSignOutGoogle = { viewModel.signOutGoogle(context) },
                                    onToggleLanHost = viewModel::toggleLanHostServer,
                                    onDiscoverLanPeers = viewModel::discoverLanPeers,
                                    onUpdateLanPin = viewModel::updateLanPin,
                                    onSyncWithLanPeer = viewModel::syncWithLanPeer,
                                    onSaveRemoteConfig = viewModel::saveRemoteSyncConfig,
                                    onTriggerRemoteSync = viewModel::triggerRemoteSyncNow,
                                    onExportOtgPack = viewModel::exportOtgPack,
                                    onImportOtgPack = viewModel::importOtgPack,
                                    onSetAutoBackupOnClose = viewModel::setAutoBackupOnClose,
                                    onExportEncryptedJson = viewModel::exportEncryptedJson,
                                    onImportEncryptedJson = viewModel::importEncryptedJson,
                                    onExportSqliteDb = viewModel::exportSqliteDb,
                                    onCreateCompany = viewModel::createAndSwitchCompany,
                                    onSwitchCompany = viewModel::switchCompany,
                                    onSetAccountingMode = viewModel::setAccountingMode,
                                    onSetUserRole = viewModel::setUserRole,
                                    onSetFrozenDate = viewModel::setFrozenBeforeDate,
                                    onRefreshPrinters = viewModel::refreshPairedPrinters,
                                    onSavePrinterSettings = viewModel::savePrinterSettings,
                                    onSaveShopProfile = viewModel::updateShopProfile
                                )
                            }
                        }
                    }
                }
            }

            // First-launch compact Company Setup modal (starts with clean ₹0.00 ledger)
            if (isSettingsLoaded && !settings.isCompanySetupComplete) {
                CompanySetupDialog(
                    initialFinancialYear = settings.financialYear,
                    onCompleteSetup = { shopName, gstin, fy, openingCash ->
                        viewModel.completeCompanySetup(
                            shopName = shopName,
                            gstin = gstin,
                            financialYear = fy,
                            openingCash = openingCash
                        )
                    }
                )
            }

            // Interactive Sync Status & Google Account Bottom Sheet from Top App Bar chip
            if (showSyncStatusSheet) {
                SyncStatusBottomSheet(
                    session = googleSession,
                    syncStatus = syncStatus,
                    settings = settings,
                    onDismiss = { showSyncStatusSheet = false },
                    onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
                    onGrantDriveAccess = { viewModel.requestGoogleDriveAccess(context) },
                    onSignOutGoogle = { viewModel.signOutGoogle(context) },
                    onSyncNow = viewModel::triggerRemoteSyncNow,
                    onSelectSyncMode = viewModel::switchSyncMode,
                    onOpenFullSyncSettings = {
                        moreInitialSubTab = 3
                        navigateTopLevel(ReportsRoute)
                    }
                )
            }

            // Instant Receipt Preview & Share Sheet after saving or tapping a Bill
            quickBillState.lastGeneratedBill?.let { (invoice, lines) ->
                GeneratedBillReceiptSheet(
                    invoice = invoice,
                    lines = lines,
                    settings = settings,
                    receiptPreviewText = viewModel.formatReceiptPreview(invoice, lines),
                    onDismiss = viewModel::dismissGeneratedBillSheet,
                    onPrintThermal = { viewModel.printThermalReceipt(invoice, lines) },
                    onShareWhatsApp = { viewModel.shareInvoiceWhatsApp(invoice, lines) },
                    onShareSms = { viewModel.shareInvoiceSms(invoice, lines) },
                    onShareEmail = { viewModel.shareInvoiceEmail(invoice, lines) },
                    onSharePdf = { viewModel.shareInvoicePdf(invoice, lines) }
                )
            }
        }
    }
}

/**
 * Crisp 60.dp daylight-first bottom navigation bar:
 * Pure white surface, 1.dp #E2E8F0 top hairline, 22.dp icons, and short 1-word 11.sp labels
 * that never truncate on 360dp screens.
 */
@Composable
private fun CrispBottomNavBar(
    tabs: List<TopLevelTab>,
    currentDestination: androidx.navigation.NavDestination?,
    strings: BilingualStrings,
    onSelectTab: (Any) -> Unit
) {
    val rokadColors = LocalRokadColors.current

    Surface(
        color = Color.White,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(thickness = 1.dp, color = rokadColors.border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = currentDestination?.hasRoute(tab.route::class) == true
                    val label = tab.labelSelector(strings)
                    val activeTint = rokadColors.navyHeader
                    val inactiveTint = Color(0xFF64748B)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSelectTab(tab.route) }
                            .testTag(tab.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (selected) activeTint else Color.Transparent)
                        )
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = label,
                            tint = if (selected) activeTint else inactiveTint,
                            modifier = Modifier
                                .padding(top = 5.dp, bottom = 2.dp)
                                .size(22.dp)
                        )
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) activeTint else inactiveTint,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}
