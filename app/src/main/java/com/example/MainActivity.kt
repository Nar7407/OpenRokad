package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Shield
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
import com.example.data.local.ShopSettings
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.InvoiceLineEntity
import com.example.domain.model.ShopRole
import com.example.domain.model.StartupOnboardingState
import com.example.ui.components.BankReconcileSheet
import com.example.ui.components.CompanySetupDialog
import com.example.ui.components.EwayBillDialog
import com.example.ui.components.GeneratedBillReceiptSheet
import com.example.ui.components.Gstr2bReconcileSheet
import com.example.ui.components.RokadTopAppBar
import com.example.ui.components.ShopOnboardingModal
import com.example.ui.components.SignedOutWelcomeModal
import com.example.ui.components.SyncStatusBottomSheet
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.screens.QuickBillScreen
import com.example.ui.screens.RokadPannaScreen
import com.example.ui.theme.BilingualStrings
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.MonoNumeralFontFamily
import com.example.ui.theme.RokadKhataTheme
import com.example.ui.theme.localizedRole
import com.example.ui.theme.localizedRoleShort
import com.example.ui.theme.t
import com.example.ui.viewmodel.RokadUiEvent
import com.example.ui.viewmodel.RokadViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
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

    private val oauthCallbackUriFlow = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.WHITE, AndroidColor.WHITE)
        )
        extractOAuthCallbackUri(intent)
        setContent {
            val callbackUri by oauthCallbackUriFlow.collectAsStateWithLifecycle()
            RokadKhataAppRoot(
                pendingOAuthCallbackUri = callbackUri,
                onConsumeOAuthCallbackUri = { oauthCallbackUriFlow.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractOAuthCallbackUri(intent)
    }

    private fun extractOAuthCallbackUri(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "rokadkhata" && data.host == "auth-callback") {
            oauthCallbackUriFlow.value = data
        }
    }
}

@Composable
fun RokadKhataAppRoot(
    pendingOAuthCallbackUri: Uri? = null,
    onConsumeOAuthCallbackUri: () -> Unit = {},
    viewModel: RokadViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isSettingsLoaded by viewModel.isSettingsLoaded.collectAsStateWithLifecycle()
    val companies by viewModel.companies.collectAsStateWithLifecycle()
    val shopMembers by viewModel.shopMembers.collectAsStateWithLifecycle()
    val shopInvites by viewModel.shopInvites.collectAsStateWithLifecycle()
    val onboardingState by viewModel.onboardingState.collectAsStateWithLifecycle()
    val isOnboardingBusy by viewModel.isOnboardingBusy.collectAsStateWithLifecycle()
    val onboardingError by viewModel.onboardingError.collectAsStateWithLifecycle()
    val activeBookType by viewModel.activeBookType.collectAsStateWithLifecycle()
    val rokadDayState by viewModel.rokadDayState.collectAsStateWithLifecycle()
    val unsettledUchanti by viewModel.unsettledUchanti.collectAsStateWithLifecycle()
    val monthBookSummaries by viewModel.monthBookSummaries.collectAsStateWithLifecycle()
    val parties by viewModel.parties.collectAsStateWithLifecycle()
    val recentPaymentsByParty by viewModel.recentPaymentsByParty.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val godownStocks by viewModel.godownStocks.collectAsStateWithLifecycle()
    val availableGodowns by viewModel.availableGodowns.collectAsStateWithLifecycle()
    val bankReconcileRows by viewModel.bankReconcileRows.collectAsStateWithLifecycle()
    val gstr2bRows by viewModel.gstr2bRows.collectAsStateWithLifecycle()
    val gstr2bSummary by viewModel.gstr2bSummary.collectAsStateWithLifecycle()
    val staffPayroll by viewModel.staffPayroll.collectAsStateWithLifecycle()
    val bomRecipes by viewModel.bomRecipes.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val journals by viewModel.journals.collectAsStateWithLifecycle()
    val holdCarts by viewModel.holdCarts.collectAsStateWithLifecycle()
    val activeHoldSlot by viewModel.activeHoldSlot.collectAsStateWithLifecycle()
    val quickBillState by viewModel.quickBillState.collectAsStateWithLifecycle()
    val partyLast3DealsByItem by viewModel.partyLast3DealsByItem.collectAsStateWithLifecycle()
    val itemLast5PurchaseRates by viewModel.itemLast5PurchaseRates.collectAsStateWithLifecycle()
    val selectedParty by viewModel.selectedParty.collectAsStateWithLifecycle()
    val selectedPartyLedger by viewModel.selectedPartyLedger.collectAsStateWithLifecycle()
    val selectedPartyRates by viewModel.selectedPartyRates.collectAsStateWithLifecycle()
    val caReportSummary by viewModel.caReportSummary.collectAsStateWithLifecycle()
    val dataHealthReport by viewModel.dataHealthReport.collectAsStateWithLifecycle()
    val autoBackupStatus by viewModel.autoBackupStatus.collectAsStateWithLifecycle()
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
    var showBankReconcileSheet by remember { mutableStateOf(false) }
    var showGstr2bSheet by remember { mutableStateOf(false) }
    var ewayBillTarget by remember { mutableStateOf<Pair<InvoiceEntity, List<InvoiceLineEntity>>?>(null) }

    LaunchedEffect(pendingOAuthCallbackUri) {
        pendingOAuthCallbackUri?.let { uri ->
            viewModel.handleOAuthCallbackUri(uri)
            onConsumeOAuthCallbackUri()
        }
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
                        .onFailure {
                            snackbarHostState.showSnackbar(
                                t(
                                    viewModel.settings.value.language,
                                    "No app available to handle this action.",
                                    "इस कार्य के लिए कोई ऐप उपलब्ध नहीं है।"
                                )
                            )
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
                        companies = companies,
                        activeCompanyId = settings.activeCompanyId,
                        onSwitchCompany = viewModel::switchCompany,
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
                            settings = settings,
                            userEmail = googleSession.email,
                            onSelectTab = { route -> navigateTopLevel(route) },
                            onRoleBadgeClick = { showSyncStatusSheet = true }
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
                            Spacer(Modifier.weight(1f))
                            CompactRailRoleBadge(
                                settings = settings,
                                onClick = { showSyncStatusSheet = true }
                            )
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
                                    effectiveAccess = settings.effectiveAccess,
                                    onSelectBookType = viewModel::setBookType,
                                    onShiftDate = viewModel::shiftRokadDate,
                                    onSelectDate = viewModel::setDateIso,
                                    onJumpToday = viewModel::jumpToToday,
                                    onSaveEntry = viewModel::saveRokadEntry,
                                    onDeleteEntry = viewModel::deleteRokadEntry,
                                    onSwapEntryFlow = viewModel::swapRokadEntryFlow,
                                    onBulkTransferDate = viewModel::bulkTransferRokadDate,
                                    onSettleUchanti = viewModel::settleUchantiAdvance,
                                    onExportRokadPdf = viewModel::exportRokadPannaPdf,
                                    onOpenBankReconcile = { showBankReconcileSheet = true },
                                    onCreatePartyInline = viewModel::createPartyInline,
                                    onQuickBillNavigate = { navigateTopLevel(QuickBillRoute) }
                                )
                            }

                            composable<QuickBillRoute> {
                                QuickBillScreen(
                                    billState = quickBillState,
                                    holdCarts = holdCarts,
                                    activeHoldSlot = activeHoldSlot,
                                    parties = parties,
                                    items = items,
                                    recentInvoices = invoices,
                                    partyLast3DealsByItem = partyLast3DealsByItem,
                                    itemLast5PurchaseRates = itemLast5PurchaseRates,
                                    godowns = availableGodowns,
                                    effectiveAccess = settings.effectiveAccess,
                                    onSelectHoldSlot = viewModel::selectHoldCartSlot,
                                    onAddHoldSlot = viewModel::addNewHoldCartSlot,
                                    onCloseHoldSlot = viewModel::closeHoldCartSlot,
                                    onSetVoucherType = viewModel::setBillVoucherType,
                                    onSelectGodown = viewModel::setBillGodown,
                                    onToggleFastBillingMode = viewModel::toggleFastBillingMode,
                                    onQuickBarcodeSubmit = viewModel::submitQuickBarcodeOrSku,
                                    onSelectParty = viewModel::selectBillParty,
                                    onUpdateWalkIn = viewModel::updateBillWalkIn,
                                    onUpdateFlags = viewModel::updateBillFlags,
                                    onAttachDocument = viewModel::attachDocumentToBill,
                                    onAddItem = { viewModel.addItemToBill(it) },
                                    onAddLooseItem = viewModel::addLooseItemToBill,
                                    onCreatePartyInline = viewModel::createPartyInline,
                                    onCreateItemInline = { p ->
                                        viewModel.createItemInlineAndAddToBill(
                                            name = p.name,
                                            hindiName = p.hindiName,
                                            barcode = p.barcode,
                                            hsnCode = p.hsnCode,
                                            primaryUnit = p.primaryUnit,
                                            secondaryUnit = p.secondaryUnit,
                                            conversionFactor = p.conversionFactor,
                                            saleRatePrimary = p.saleRatePrimary,
                                            saleRateSecondary = p.saleRateSecondary,
                                            purchaseRateSecondary = p.purchaseRateSecondary,
                                            gstRatePercent = p.gstRatePercent,
                                            stockInSecondaryUnits = p.stockInSecondaryUnits,
                                            lowStockThreshold = p.lowStockThreshold,
                                            godownName = p.godownName,
                                            isTaxInclusive = p.isTaxInclusive,
                                            wholesaleRate = p.wholesaleRate,
                                            mrp = p.mrp,
                                            trackSerials = p.trackSerials,
                                            isServiceItem = p.isServiceItem,
                                            isFixedAsset = p.isFixedAsset,
                                            gstSlabThreshold = p.gstSlabThreshold,
                                            gstRateAboveThreshold = p.gstRateAboveThreshold,
                                            brand = p.brand,
                                            articleNo = p.articleNo,
                                            color = p.color,
                                            footwearGroup = p.footwearGroup,
                                            sizeStockJson = p.sizeStockJson,
                                            pairsPerCarton = p.pairsPerCarton
                                        )
                                    },
                                    onBarcodeScanned = viewModel::onBarcodeScanned,
                                    onUpdateTalpati = viewModel::updateBillLineTalpati,
                                    onUpdateRate = viewModel::updateBillLineRate,
                                    onToggleUnit = viewModel::toggleBillLineUnit,
                                    onToggleLineReturn = viewModel::toggleBillLineReturn,
                                    onToggleLineTaxInclusive = viewModel::toggleBillLineTaxInclusive,
                                    onUpdateLineCascadeDiscount = viewModel::updateBillLineCascadeDiscount,
                                    onUpdateLineSerials = viewModel::updateBillLineSerials,
                                    onUpdateLineMarka = viewModel::updateBillLineMarka,
                                    onUpdateLineGodown = viewModel::updateBillLineGodown,
                                    onUpdateLineSize = viewModel::updateBillLineSize,
                                    onApplyPurchaseSizeSet = viewModel::applyPurchaseSizeDistribution,
                                    onApplySizeExchange = viewModel::applyFootwearSizeExchange,
                                    onRemoveLine = viewModel::removeBillLine,
                                    onUpdateFinancials = viewModel::updateBillFinancials,
                                    onUpdateMandiCharges = viewModel::updateBillMandiCharges,
                                    onFillFullPaid = viewModel::fillFullPaidAmount,
                                    onSaveBill = viewModel::saveQuickBill,
                                    onOpenRecentInvoice = viewModel::openInvoicePreview,
                                    onConvertRecentToGstBill = viewModel::convertVoucherToGstBill
                                )
                            }

                            composable<PartiesRoute> {
                                PartiesScreen(
                                    parties = parties,
                                    items = items,
                                    invoices = invoices,
                                    journals = journals,
                                    reminders = reminders,
                                    recentPaymentsByParty = recentPaymentsByParty,
                                    selectedParty = selectedParty,
                                    selectedPartyLedger = selectedPartyLedger,
                                    selectedPartyRates = selectedPartyRates,
                                    effectiveAccess = settings.effectiveAccess,
                                    onSelectParty = viewModel::selectPartyForLedger,
                                    onSaveParty = { existingId, name, nick, phone, gstin, addr, city, state, dealer, type, openBal, days, monthlyRate ->
                                        viewModel.saveParty(
                                            existingId = existingId,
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
                                            creditDaysLimit = days,
                                            monthlyInterestRate = monthlyRate
                                        )
                                    },
                                    onClearPartyAccount = { viewModel.clearPartyAccount(it) },
                                    onSendReminder = viewModel::sendTakadaWhatsAppReminder,
                                    onSendFardiWhatsAppReminder = viewModel::sendFardiWhatsAppReminder,
                                    onShareTakadaFardi = viewModel::shareTakadaFardiWhatsApp,
                                    onPrintTakadaFardi = viewModel::printTakadaFardiPdf,
                                    onPostByajDebit = viewModel::postByajDebit,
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
                                    onSavePartyRate = viewModel::savePartyItemRate,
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
                                    syncStatus = syncStatus,
                                    shopMembers = shopMembers,
                                    shopInvites = shopInvites,
                                    settings = settings,
                                    pendingSyncCount = pendingSyncCount,
                                    isSyncing = isSyncing,
                                    lanSyncState = lanSyncState,
                                    pairedPrinters = pairedPrinters,
                                    staffPayroll = staffPayroll,
                                    onSaveItem = { p ->
                                        viewModel.saveStockItem(
                                            existingId = p.existingId,
                                            name = p.name,
                                            hindiName = p.hindiName,
                                            barcode = p.barcode,
                                            hsnCode = p.hsnCode,
                                            primaryUnit = p.primaryUnit,
                                            secondaryUnit = p.secondaryUnit,
                                            conversionFactor = p.conversionFactor,
                                            saleRatePrimary = p.saleRatePrimary,
                                            saleRateSecondary = p.saleRateSecondary,
                                            purchaseRateSecondary = p.purchaseRateSecondary,
                                            gstRatePercent = p.gstRatePercent,
                                            stockInSecondaryUnits = p.stockInSecondaryUnits,
                                            lowStockThreshold = p.lowStockThreshold,
                                            godownName = p.godownName,
                                            isTaxInclusive = p.isTaxInclusive,
                                            wholesaleRate = p.wholesaleRate,
                                            mrp = p.mrp,
                                            trackSerials = p.trackSerials,
                                            isServiceItem = p.isServiceItem,
                                            isFixedAsset = p.isFixedAsset,
                                            gstSlabThreshold = p.gstSlabThreshold,
                                            gstRateAboveThreshold = p.gstRateAboveThreshold,
                                            brand = p.brand,
                                            articleNo = p.articleNo,
                                            color = p.color,
                                            footwearGroup = p.footwearGroup,
                                            sizeStockJson = p.sizeStockJson,
                                            pairsPerCarton = p.pairsPerCarton
                                        )
                                    },
                                    onToggleDeadStock = viewModel::toggleItemDeadStock,
                                    onTransferGodown = viewModel::transferGodown,
                                    onRunBomProduction = viewModel::runBomProduction,
                                    onBulkUpdateGstAndRates = viewModel::bulkUpdateGstAndRates,
                                    onPrintBarcodeStickers = viewModel::printBarcodeStickersPdf,
                                    onOpenBankReconcile = { showBankReconcileSheet = true },
                                    onOpenGstr2bReconcile = { showGstr2bSheet = true },
                                    onSaveStaffPayroll = viewModel::saveStaffPayroll,
                                    onPostStaffPayrollToRokad = viewModel::postStaffPayrollToRokad,
                                    onDeleteStaffPayroll = viewModel::deleteStaffPayroll,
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
                                    onSignOutGoogle = { viewModel.signOutGoogle(context) },
                                    onOpenShopOnboarding = viewModel::openShopOnboarding,
                                    onUpdateVoucherPrefix = viewModel::updateDeviceVoucherPrefix,
                                    onGenerateInviteCode = viewModel::generateInviteCode,
                                    onShareInviteWhatsApp = viewModel::shareInviteOnWhatsApp,
                                    onDeactivateInvite = viewModel::deactivateInvite,
                                    onUpdateMemberPermissions = viewModel::updateMemberPermissions,
                                    onToggleRevokeMember = viewModel::toggleRevokeMember,
                                    onRefreshStaffList = viewModel::refreshStaffAndInvites,
                                    onShowCopiedToast = viewModel::showToastMessage,
                                    onToggleLanHost = viewModel::toggleLanHostServer,
                                    onDiscoverLanPeers = viewModel::discoverLanPeers,
                                    onUpdateLanPin = viewModel::updateLanPin,
                                    onSyncWithLanPeer = viewModel::syncWithLanPeer,
                                    onSetBackgroundSyncEnabled = viewModel::setBackgroundSyncEnabled,
                                    onTriggerRemoteSync = viewModel::triggerRemoteSyncNow,
                                    onExportOtgPack = viewModel::exportOtgPack,
                                    onImportOtgPack = viewModel::importOtgPack,
                                    onSetAutoBackupOnClose = viewModel::setAutoBackupOnClose,
                                    autoBackupStatus = autoBackupStatus,
                                    onRestoreLatestAutoBackup = viewModel::restoreLatestAutoBackup,
                                    onExportEncryptedJson = viewModel::exportEncryptedJson,
                                    onImportEncryptedJson = viewModel::importEncryptedJson,
                                    onExportSqliteDb = viewModel::exportSqliteDb,
                                    onCreateCompany = viewModel::createAndSwitchCompany,
                                    onSwitchCompany = viewModel::switchCompany,
                                    onSetAccountingMode = viewModel::setAccountingMode,
                                    onSetShopRole = viewModel::setShopRole,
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

            // Explicit 4-state Startup Onboarding State Machine (Company Setup NEVER auto-opens)
            if (isSettingsLoaded) {
                when (onboardingState) {
                    StartupOnboardingState.SIGNED_OUT -> {
                        SignedOutWelcomeModal(
                            isBusy = isOnboardingBusy,
                            onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
                            onContinueOfflineLocalMode = viewModel::continueInOfflineLocalMode
                        )
                    }
                    StartupOnboardingState.NEEDS_SHOP_CHOICE -> {
                        ShopOnboardingModal(
                            userEmail = googleSession.email,
                            defaultDisplayName = googleSession.displayName,
                            isBusy = isOnboardingBusy,
                            errorMessage = onboardingError,
                            onChooseCreateOwnerShop = viewModel::chooseCreateOwnerShop,
                            onJoinShopWithCode = viewModel::joinShopWithInviteCode,
                            onContinueOfflineLocal = viewModel::continueInOfflineLocalMode
                        )
                    }
                    StartupOnboardingState.OWNER_COMPANY_SETUP -> {
                        CompanySetupDialog(
                            initialFinancialYear = settings.financialYear,
                            isBusy = isOnboardingBusy,
                            errorMessage = onboardingError,
                            onBackToChoice = viewModel::backToShopChoice,
                            onCompleteSetup = { shopName, gstin, fy, openingCash ->
                                viewModel.completeOwnerCompanySetup(
                                    shopName = shopName,
                                    gstin = gstin,
                                    financialYear = fy,
                                    openingCash = openingCash
                                )
                            }
                        )
                    }
                    StartupOnboardingState.READY -> Unit
                }
            }

            // Interactive Sync Status & Multi-User Account Bottom Sheet from Top Bar or Role Badge
            if (showSyncStatusSheet) {
                SyncStatusBottomSheet(
                    session = googleSession,
                    syncStatus = syncStatus,
                    settings = settings,
                    onDismiss = { showSyncStatusSheet = false },
                    onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
                    onSignOutGoogle = { viewModel.signOutGoogle(context) },
                    onOpenShopOnboarding = viewModel::openShopOnboarding,
                    onSyncNow = viewModel::triggerRemoteSyncNow,
                    onOpenStaffAndSyncSettings = {
                        moreInitialSubTab = 3
                        navigateTopLevel(ReportsRoute)
                    }
                )
            }

            // Bank Statement CSV Import & Auto-Reconciliation Sheet
            if (showBankReconcileSheet) {
                BankReconcileSheet(
                    rows = bankReconcileRows,
                    onDismiss = { showBankReconcileSheet = false },
                    onPickCsvUri = { uri -> viewModel.importBankStatementCsv(context, uri) },
                    onPostRow = viewModel::postBankReconcileRow,
                    onPostAllUnmatched = viewModel::postAllUnmatchedBankRows,
                    onClearRows = viewModel::clearBankReconcileRows
                )
            }

            // GSTR-2B JSON/CSV ITC Reconciliation Sheet
            if (showGstr2bSheet) {
                Gstr2bReconcileSheet(
                    rows = gstr2bRows,
                    summary = gstr2bSummary,
                    onImportFile = { uri -> viewModel.importGstr2bFile(context, uri) },
                    onClear = viewModel::clearGstr2bReconcile,
                    onDismiss = { showGstr2bSheet = false }
                )
            }

            // NIC E-Way Bill JSON Generator Dialog (for Sales Invoices >= ₹50,000)
            ewayBillTarget?.let { (inv, invLines) ->
                EwayBillDialog(
                    invoice = inv,
                    onDismiss = { ewayBillTarget = null },
                    onExportJson = { tName, tId, vehNo, distKm ->
                        viewModel.exportEwayBillJson(inv, invLines, tName, tId, vehNo, distKm)
                    }
                )
            }

            // Instant Receipt Preview, 4-Size Print (A4/A5/80mm/58mm), Convert-to-GST, Clone, E-Way & Share Sheet
            quickBillState.lastGeneratedBill?.let { (invoice, lines) ->
                val isConvertible = invoice.voucherType in setOf("ESTIMATE", "CHALLAN", "SALE_ORDER", "PURCHASE_ORDER", "VIKRAY_PARCHI")
                val canViewAudit = settings.shopRole == ShopRole.OWNER || settings.shopRole == ShopRole.ACCOUNTANT
                GeneratedBillReceiptSheet(
                    invoice = invoice,
                    lines = lines,
                    settings = settings,
                    receiptPreviewText = viewModel.formatReceiptPreview(invoice, lines),
                    onDismiss = viewModel::dismissGeneratedBillSheet,
                    onPrintThermal = { viewModel.printThermalReceipt(invoice, lines) },
                    onPrintFormat = { fmt -> viewModel.printInvoiceFormat(invoice, lines, fmt) },
                    onConvertToGstBill = if (isConvertible) {
                        { viewModel.convertVoucherToGstBill(invoice) }
                    } else null,
                    onCloneBill = {
                        viewModel.cloneInvoiceToDraft(invoice, lines, convertPurchaseToSale = false)
                        navigateTopLevel(QuickBillRoute)
                    },
                    onCopyPurchaseToSale = if (invoice.voucherType == "PURCHASE") {
                        {
                            viewModel.cloneInvoiceToDraft(invoice, lines, convertPurchaseToSale = true)
                            navigateTopLevel(QuickBillRoute)
                        }
                    } else null,
                    onGenerateEwayBill = if (invoice.voucherType == "SALE" && invoice.grandTotal >= 50000.0) {
                        { ewayBillTarget = invoice to lines }
                    } else null,
                    canViewAuditInfo = canViewAudit,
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
 * Crisp daylight-first bottom navigation bar with an always-visible compact bottom-left
 * Role Badge (`Role: Owner` / `Manager` / `Accountant` / `Counter` · `Prefix`) strip.
 */
@Composable
private fun CrispBottomNavBar(
    tabs: List<TopLevelTab>,
    currentDestination: androidx.navigation.NavDestination?,
    strings: BilingualStrings,
    settings: ShopSettings,
    userEmail: String,
    onSelectTab: (Any) -> Unit,
    onRoleBadgeClick: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    val roleColor = when {
        settings.isAccessRevoked -> rokadColors.naam
        settings.shopRole == ShopRole.OWNER -> rokadColors.navyHeader
        settings.shopRole == ShopRole.MANAGER -> rokadColors.jama
        settings.shopRole == ShopRole.ACCOUNTANT -> Color(0xFF1D4ED8)
        else -> rokadColors.amber
    }

    Surface(
        color = Color.White,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(thickness = 1.dp, color = rokadColors.border)
            // Compact bottom-left Role Badge & Device Prefix Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(rokadColors.rowAlt)
                    .clickable(onClick = onRoleBadgeClick)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("bottom_role_badge"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(roleColor)
                    )
                    Text(
                        text = if (settings.isAccessRevoked) {
                            strings.t("Role: Revoked", "भूमिका: निरस्त")
                        } else {
                            "${strings.t("Role", "भूमिका")}: ${localizedRoleShort(settings.shopRole, strings.language)}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = roleColor
                    )
                    Text(
                        text = "· ${settings.resolvedVoucherPrefix}-",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontFamily = MonoNumeralFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = userEmail.ifBlank { strings.t("Local Mode", "स्थानीय मोड") },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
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
                                .padding(top = 4.dp, bottom = 2.dp)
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

@Composable
private fun CompactRailRoleBadge(
    settings: ShopSettings,
    onClick: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    val strings = LocalStrings.current
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = rokadColors.rowAlt,
        border = BorderStroke(1.dp, rokadColors.border),
        modifier = Modifier
            .padding(horizontal = 6.dp, vertical = 10.dp)
            .clickable(onClick = onClick)
            .testTag("bottom_role_badge")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                Icons.Filled.Shield,
                contentDescription = "${strings.t("Role", "भूमिका")} ${localizedRole(settings.shopRole, strings.language)}",
                tint = if (settings.isAccessRevoked) rokadColors.naam else rokadColors.navyHeader,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (settings.isAccessRevoked) {
                    strings.t("Revoked", "निरस्त")
                } else {
                    localizedRoleShort(settings.shopRole, strings.language)
                },
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = rokadColors.navyHeader,
                maxLines = 1
            )
            Text(
                text = "${settings.resolvedVoucherPrefix}-",
                fontSize = 9.sp,
                fontFamily = MonoNumeralFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
