package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.GoogleAuthManager
import com.example.data.auth.GoogleUserSession
import com.example.data.local.PreferencesManager
import com.example.data.local.RemoteBackendType
import com.example.data.local.RokadDatabase
import com.example.data.local.ShopSettings
import com.example.data.local.entity.BomRecipeEntity
import com.example.data.local.entity.CompanyEntity
import com.example.data.local.entity.GodownStockEntity
import com.example.data.local.entity.HoldBillCartEntity
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.InvoiceLineEntity
import com.example.data.local.entity.ItemEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.PartyEntity
import com.example.data.local.entity.PartyItemRateEntity
import com.example.data.local.entity.ReminderTodoEntity
import com.example.data.local.entity.RokadEntryEntity
import com.example.data.local.entity.ShopInviteEntity
import com.example.data.local.entity.ShopMemberEntity
import com.example.data.local.entity.StaffPayrollEntity
import com.example.data.service.BackupCryptoService
import com.example.data.service.BillPrintFormat
import com.example.data.service.PairedPrinterInfo
import com.example.data.service.PdfExportService
import com.example.data.service.ThermalPrinterService
import com.example.data.supabase.ResolvedShopMembership
import com.example.data.supabase.SupabaseClient
import com.example.data.sync.LanSyncEngine
import com.example.data.sync.LanSyncState
import com.example.data.local.dao.HistoricalDealRate
import com.example.data.sync.RemoteSyncManager
import com.example.data.sync.SyncStatusSnapshot
import com.example.domain.model.ShopRole
import com.example.domain.model.StaffPermissions
import com.example.domain.model.StartupOnboardingState
import com.example.domain.repository.AccountingRepository
import com.example.domain.repository.DataHealthReport
import com.example.domain.util.BankStatementReconciler
import com.example.domain.util.BankStatementRow
import com.example.domain.util.BillLineDraft
import com.example.domain.util.BillTotals
import com.example.domain.util.EwayBillGenerator
import com.example.domain.util.Formatters
import com.example.domain.util.GstCalculator
import com.example.domain.util.GstinValidator
import com.example.domain.util.Gstr2bReconcileRow
import com.example.domain.util.Gstr2bReconcileSummary
import com.example.domain.util.Gstr2bReconciler
import com.example.domain.util.PartyFardiSummary
import com.example.domain.util.TakadaFardiKpis
import com.example.domain.util.TalpatiParser
import com.example.domain.util.round2
import com.example.ui.theme.AccountingMode
import com.example.ui.theme.AppLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.util.UUID
import javax.inject.Inject

data class RokadDayState(
    val dateIso: String = Formatters.todayIso(),
    val bookType: String = "ROKAD",
    val openingCash: Double = 0.0,
    val todaysJama: Double = 0.0,
    val todaysNaam: Double = 0.0,
    val todaysCashJama: Double = 0.0,
    val todaysCashNaam: Double = 0.0,
    val todaysUpiBankJama: Double = 0.0,
    val closingCash: Double = 0.0,
    val entries: List<RokadEntryEntity> = emptyList()
)

data class MonthDaySummary(
    val dateIso: String,
    val jamaTotal: Double,
    val naamTotal: Double,
    val netChange: Double,
    val entryCount: Int
)

data class QuickBillUiState(
    val voucherType: String = "SALE", // SALE, VIKRAY_PARCHI, ESTIMATE, CHALLAN, SALE_ORDER, PURCHASE, PURCHASE_ORDER, INVENTORY_ONLY
    val selectedParty: PartyEntity? = null,
    val walkInName: String = "",
    val walkInPhone: String = "",
    val selectedGodown: String = "Main Shop",
    val isFastBillingMode: Boolean = true,
    val lines: List<BillLineDraft> = emptyList(),
    val isInterstate: Boolean = false,
    val isTaxInclusive: Boolean = false,
    val isRcm: Boolean = false,
    val billDiscountText: String = "",
    val freightText: String = "",
    val hamaliText: String = "",
    val mandiTaxText: String = "",
    val brokerageText: String = "",
    val paidAmountText: String = "",
    val paymentMode: String = "CASH",
    val cashTenderedText: String = "",
    val attachmentUri: String = "",
    val lastGeneratedBill: Pair<InvoiceEntity, List<InvoiceLineEntity>>? = null
) {
    val billDiscount: Double get() = billDiscountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val freightAmount: Double get() = freightText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val hamaliAmount: Double get() = hamaliText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val mandiTaxAmount: Double get() = mandiTaxText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val brokerageAmount: Double get() = brokerageText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val paidAmount: Double get() = paidAmountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val cashTendered: Double get() = cashTenderedText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val totals: BillTotals
        get() = GstCalculator.computeBillTotals(
            lines = lines,
            isInterstate = isInterstate,
            isTaxInclusive = isTaxInclusive,
            isRcm = isRcm,
            billDiscount = billDiscount,
            freightAmount = freightAmount,
            hamaliAmount = hamaliAmount,
            mandiTaxAmount = mandiTaxAmount,
            brokerageAmount = brokerageAmount,
            paidAmount = paidAmount,
            cashTendered = cashTendered
        )
}

@Serializable
private data class QuickBillDraftPayload(
    val voucherType: String = "SALE",
    val partyId: String? = null,
    val walkInName: String = "",
    val walkInPhone: String = "",
    val selectedGodown: String = "Main Shop",
    val isFastBillingMode: Boolean = true,
    val lines: List<BillLineDraft> = emptyList(),
    val isInterstate: Boolean = false,
    val isTaxInclusive: Boolean = false,
    val isRcm: Boolean = false,
    val billDiscountText: String = "",
    val freightText: String = "",
    val hamaliText: String = "",
    val mandiTaxText: String = "",
    val brokerageText: String = "",
    val paidAmountText: String = "",
    val paymentMode: String = "CASH",
    val cashTenderedText: String = "",
    val attachmentUri: String = ""
)

data class TaxSlabSummary(
    val gstLabel: String,
    val salesTaxable: Double,
    val purchaseTaxable: Double
)

data class CaReportSummary(
    val totalSaleInvoices: Int = 0,
    val totalPurchaseInvoices: Int = 0,
    val b2bCount: Int = 0,
    val b2cCount: Int = 0,
    val taxableSales: Double = 0.0,
    val taxablePurchases: Double = 0.0,
    val totalCgstOut: Double = 0.0,
    val totalSgstOut: Double = 0.0,
    val totalIgstOut: Double = 0.0,
    val totalItcInput: Double = 0.0,
    val netGstPayable: Double = 0.0,
    val totalGrandSales: Double = 0.0,
    val shopExpenses: Double = 0.0,
    val discountsAllowed: Double = 0.0,
    val freightIncome: Double = 0.0,
    val estimatedGrossProfit: Double = 0.0,
    val estimatedNetProfit: Double = 0.0,
    val taxWiseTrading: List<TaxSlabSummary> = emptyList()
)

sealed interface RokadUiEvent {
    data class ShowMessage(val message: String) : RokadUiEvent
    data class LaunchIntent(val intent: Intent) : RokadUiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RokadViewModel @Inject constructor(
    private val repository: AccountingRepository,
    private val db: RokadDatabase,
    private val prefs: PreferencesManager,
    private val authManager: GoogleAuthManager,
    private val supabaseClient: SupabaseClient,
    private val remoteSyncManager: RemoteSyncManager,
    private val lanSyncEngine: LanSyncEngine,
    private val backupCryptoService: BackupCryptoService,
    private val pdfExportService: PdfExportService,
    private val thermalPrinterService: ThermalPrinterService
) : ViewModel() {

    private val _events = MutableSharedFlow<RokadUiEvent>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    val settings: StateFlow<ShopSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ShopSettings())

    val isSettingsLoaded: StateFlow<Boolean> = prefs.settingsFlow
        .map { true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val activeCompanyIdFlow = settings.map { it.activeCompanyId }.distinctUntilChanged()
    private val activeShopIdFlow = settings.map { it.effectiveShopId }.distinctUntilChanged()

    val companies: StateFlow<List<CompanyEntity>> = repository.observeCompanies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shopMembers: StateFlow<List<ShopMemberEntity>> = activeShopIdFlow
        .flatMapLatest { repository.observeShopMembers(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shopInvites: StateFlow<List<ShopInviteEntity>> = activeShopIdFlow
        .flatMapLatest { repository.observeShopInvites(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val draftJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _manualOnboardingOverride = MutableStateFlow<StartupOnboardingState?>(null)

    private val _isOnboardingBusy = MutableStateFlow(false)
    val isOnboardingBusy: StateFlow<Boolean> = _isOnboardingBusy.asStateFlow()

    private val _onboardingError = MutableStateFlow<String?>(null)
    val onboardingError: StateFlow<String?> = _onboardingError.asStateFlow()

    private val _selectedDate = MutableStateFlow(Formatters.todayIso())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val _activeBookType = MutableStateFlow("ROKAD") // ROKAD or HOLAYTI
    val activeBookType: StateFlow<String> = _activeBookType.asStateFlow()

    val parties: StateFlow<List<PartyEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeParties(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val items: StateFlow<List<ItemEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeItems(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val godownStocks: StateFlow<List<GodownStockEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeGodownStocks(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val availableGodowns: StateFlow<List<String>> = combine(godownStocks, items) { stocks, catalog ->
        val set = linkedSetOf("Main Shop")
        stocks.forEach { if (it.godownName.isNotBlank()) set.add(it.godownName.trim()) }
        catalog.forEach { if (it.godownName.isNotBlank()) set.add(it.godownName.trim()) }
        set.toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("Main Shop"))

    private val _bankReconcileRows = MutableStateFlow<List<BankStatementRow>>(emptyList())
    val bankReconcileRows: StateFlow<List<BankStatementRow>> = _bankReconcileRows.asStateFlow()

    private val _gstr2bRows = MutableStateFlow<List<Gstr2bReconcileRow>>(emptyList())
    val gstr2bRows: StateFlow<List<Gstr2bReconcileRow>> = _gstr2bRows.asStateFlow()

    private val _gstr2bSummary = MutableStateFlow<Gstr2bReconcileSummary?>(null)
    val gstr2bSummary: StateFlow<Gstr2bReconcileSummary?> = _gstr2bSummary.asStateFlow()

    val staffPayroll: StateFlow<List<StaffPayrollEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeStaffPayroll(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bomRecipes: StateFlow<List<BomRecipeEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeBomRecipes(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderTodoEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeReminders(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoices: StateFlow<List<InvoiceEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeInvoices(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val journals: StateFlow<List<JournalEntryEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeJournals(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val holdCarts: StateFlow<List<HoldBillCartEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeHoldCarts(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeHoldSlot = MutableStateFlow(1)
    val activeHoldSlot: StateFlow<Int> = _activeHoldSlot.asStateFlow()

    val pendingSyncCount: StateFlow<Int> = repository.observePendingSyncCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val googleSession: StateFlow<GoogleUserSession> = authManager.sessionFlow

    /**
     * Explicit 4-state startup onboarding state machine:
     * 1. SIGNED_OUT -> Show Sign in with Google or Continue in Offline Local Mode
     * 2. NEEDS_SHOP_CHOICE -> Signed-in user has no shop membership -> Create Shop (Owner) / Join with Code (Staff)
     * 3. OWNER_COMPANY_SETUP -> Triggered ONLY when user explicitly taps "Create My Shop (Owner)"
     * 4. READY -> Active shop member or offline local user -> straight to Rokad Panna
     */
    val onboardingState: StateFlow<StartupOnboardingState> = combine(
        isSettingsLoaded,
        settings,
        googleSession,
        _manualOnboardingOverride
    ) { loaded, shopSettings, session, override ->
        if (!loaded) {
            StartupOnboardingState.READY
        } else if (override != null) {
            override
        } else if (
            shopSettings.cloudShopId.isNotBlank() ||
            shopSettings.isCompanySetupComplete ||
            shopSettings.hasChosenOfflineLocalMode
        ) {
            StartupOnboardingState.READY
        } else if (session.isSignedIn) {
            StartupOnboardingState.NEEDS_SHOP_CHOICE
        } else {
            StartupOnboardingState.SIGNED_OUT
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StartupOnboardingState.READY)

    val syncStatus: StateFlow<SyncStatusSnapshot> = remoteSyncManager.syncStatusFlow

    val lanSyncState: StateFlow<LanSyncState> = lanSyncEngine.state

    val rokadDayState: StateFlow<RokadDayState> = combine(
        activeCompanyIdFlow,
        _selectedDate,
        _activeBookType
    ) { coId, date, book -> Triple(coId, date, book) }
        .flatMapLatest { (coId, date, book) ->
            combine(
                settings,
                repository.observePriorCashDelta(coId, date, book),
                repository.observeRokadForDate(coId, date, book)
            ) { shopSettings, priorDelta, entries ->
                val baseCash = if (book == "ROKAD") shopSettings.baseOpeningCash else 0.0
                val opening = round2(baseCash + priorDelta)
                val jamaTotal = round2(entries.filter { it.flowType == "JAMA" }.sumOf { it.amount })
                val naamTotal = round2(entries.filter { it.flowType == "NAAM" }.sumOf { it.amount })
                val cashJama = round2(entries.filter { it.flowType == "JAMA" && it.paymentMode == "CASH" }.sumOf { it.amount })
                val cashNaam = round2(entries.filter { it.flowType == "NAAM" && it.paymentMode == "CASH" }.sumOf { it.amount })
                val upiBankJama = round2(entries.filter { it.flowType == "JAMA" && it.paymentMode != "CASH" }.sumOf { it.amount })
                val closing = round2(opening + cashJama - cashNaam)
                RokadDayState(
                    dateIso = date,
                    bookType = book,
                    openingCash = opening,
                    todaysJama = jamaTotal,
                    todaysNaam = naamTotal,
                    todaysCashJama = cashJama,
                    todaysCashNaam = cashNaam,
                    todaysUpiBankJama = upiBankJama,
                    closingCash = closing,
                    entries = entries
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RokadDayState())

    val monthBookSummaries: StateFlow<List<MonthDaySummary>> = combine(
        activeCompanyIdFlow,
        _selectedDate
    ) { coId, date -> coId to date.take(7) }
        .flatMapLatest { (coId, ym) -> repository.observeRokadForMonth(coId, ym) }
        .map { entries ->
            entries.groupBy { it.entryDate }
                .entries
                .sortedByDescending { it.key }
                .map { (date, list) ->
                    val j = round2(list.filter { it.flowType == "JAMA" }.sumOf { it.amount })
                    val n = round2(list.filter { it.flowType == "NAAM" }.sumOf { it.amount })
                    MonthDaySummary(date, j, n, round2(j - n), list.size)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _quickBillState = MutableStateFlow(QuickBillUiState())
    val quickBillState: StateFlow<QuickBillUiState> = _quickBillState.asStateFlow()

    val unsettledUchanti: StateFlow<List<RokadEntryEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeUnsettledUchanti(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentPaymentsByParty: StateFlow<Map<String, List<RokadEntryEntity>>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeAllCompanyRokad(it) }
        .map { entries ->
            entries.filter { it.flowType == "JAMA" && !it.partyId.isNullOrBlank() }
                .groupBy { it.partyId!! }
                .mapValues { (_, list) -> list.take(3) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val partyLast3DealsByItem: StateFlow<Map<String, List<HistoricalDealRate>>> = combine(
        activeCompanyIdFlow,
        _quickBillState.map { it.selectedParty?.id }.distinctUntilChanged()
    ) { coId, partyId -> coId to partyId }
        .flatMapLatest { (coId, partyId) ->
            if (partyId.isNullOrBlank()) flowOf(emptyList())
            else repository.observePartyDealHistory(coId, partyId)
        }
        .map { history ->
            history.groupBy { it.itemId }
                .mapValues { (_, deals) -> deals.take(3) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val itemLast5PurchaseRates: StateFlow<Map<String, List<HistoricalDealRate>>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeRecentPurchaseDeals(it) }
        .map { history ->
            history.groupBy { it.itemId }
                .mapValues { (_, deals) -> deals.take(5) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val partyItemRates: StateFlow<Map<String, PartyItemRateEntity>> = _quickBillState
        .flatMapLatest { state ->
            val partyId = state.selectedParty?.id
            if (partyId == null) flowOf(emptyList()) else repository.observePartyRates(partyId)
        }
        .map { rates -> rates.associateBy { it.itemId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _selectedPartyId = MutableStateFlow<String?>(null)
    val selectedParty: StateFlow<PartyEntity?> = _selectedPartyId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeParty(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedPartyLedger: StateFlow<List<JournalEntryEntity>> = _selectedPartyId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observePartyJournalEntries(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val caReportSummary: StateFlow<CaReportSummary> = activeCompanyIdFlow
        .flatMapLatest { coId ->
            combine(
                repository.observeInvoices(coId),
                repository.observeJournals(coId),
                repository.observeItems(coId)
            ) { invList, journals, itemList ->
                val sales = invList.filter { it.voucherType == "SALE" }
                val purchases = invList.filter { it.voucherType == "PURCHASE" }
                val b2b = sales.count { it.partyGstin.isNotBlank() }
                val b2c = sales.size - b2b
                val taxableSales = round2(sales.sumOf { (it.subtotal - it.discountAmount).coerceAtLeast(0.0) })
                val taxablePurchases = round2(purchases.sumOf { (it.subtotal - it.discountAmount).coerceAtLeast(0.0) })
                val cgstOut = round2(sales.sumOf { it.cgstTotal })
                val sgstOut = round2(sales.sumOf { it.sgstTotal })
                val igstOut = round2(sales.sumOf { it.igstTotal })
                val itcIn = round2(purchases.sumOf { it.cgstTotal + it.sgstTotal + it.igstTotal })
                val netGst = round2((cgstOut + sgstOut + igstOut - itcIn).coerceAtLeast(0.0))
                val grandSales = round2(sales.sumOf { it.grandTotal })
                val expenses = round2(journals.filter { it.accountHead == "SHOP_EXPENSE" }.sumOf { it.debit })
                val discounts = round2(journals.filter { it.accountHead == "DISCOUNT_ALLOWED" }.sumOf { it.debit })
                val freight = round2(journals.filter { it.accountHead == "FREIGHT_INCOME" }.sumOf { it.credit })

                val validMargins = itemList.mapNotNull { item ->
                    if (item.saleRateSecondary > 0.0 && item.purchaseRateSecondary > 0.0) {
                        ((item.saleRateSecondary - item.purchaseRateSecondary) / item.saleRateSecondary).coerceIn(0.02, 0.5)
                    } else null
                }
                val avgMargin = if (validMargins.isNotEmpty()) validMargins.average() else 0.14
                val grossProfit = round2(taxableSales * avgMargin)
                val netProfit = round2(grossProfit + freight - expenses - discounts)

                // Automatic Tax-Wise Trading A/c (without requiring separate manual tax ledgers)
                val taxGroups = listOf(
                    TaxSlabSummary(
                        gstLabel = "Intra-State (CGST+SGST)",
                        salesTaxable = round2(sales.filter { !it.isInterstate }.sumOf { it.subtotal - it.discountAmount }),
                        purchaseTaxable = round2(purchases.filter { !it.isInterstate }.sumOf { it.subtotal - it.discountAmount })
                    ),
                    TaxSlabSummary(
                        gstLabel = "Inter-State (IGST)",
                        salesTaxable = round2(sales.filter { it.isInterstate }.sumOf { it.subtotal - it.discountAmount }),
                        purchaseTaxable = round2(purchases.filter { it.isInterstate }.sumOf { it.subtotal - it.discountAmount })
                    ),
                    TaxSlabSummary(
                        gstLabel = "RCM Vouchers",
                        salesTaxable = round2(sales.filter { it.isRcm }.sumOf { it.subtotal - it.discountAmount }),
                        purchaseTaxable = round2(purchases.filter { it.isRcm }.sumOf { it.subtotal - it.discountAmount })
                    )
                )

                CaReportSummary(
                    totalSaleInvoices = sales.size,
                    totalPurchaseInvoices = purchases.size,
                    b2bCount = b2b,
                    b2cCount = b2c,
                    taxableSales = taxableSales,
                    taxablePurchases = taxablePurchases,
                    totalCgstOut = cgstOut,
                    totalSgstOut = sgstOut,
                    totalIgstOut = igstOut,
                    totalItcInput = itcIn,
                    netGstPayable = netGst,
                    totalGrandSales = grandSales,
                    shopExpenses = expenses,
                    discountsAllowed = discounts,
                    freightIncome = freight,
                    estimatedGrossProfit = grossProfit,
                    estimatedNetProfit = netProfit,
                    taxWiseTrading = taxGroups
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CaReportSummary())

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = combine(_isSyncing, remoteSyncManager.isSyncingFlow) { a, b -> a || b }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _pairedPrinters = MutableStateFlow<List<PairedPrinterInfo>>(emptyList())
    val pairedPrinters: StateFlow<List<PairedPrinterInfo>> = _pairedPrinters.asStateFlow()

    private val _dataHealthReport = MutableStateFlow<DataHealthReport?>(null)
    val dataHealthReport: StateFlow<DataHealthReport?> = _dataHealthReport.asStateFlow()

    init {
        viewModelScope.launch { repository.ensureDefaultCompanyExists() }
    }

    // --- Language, Accounting Mode & Date Navigation ---
    fun setLanguage(language: AppLanguage) = viewModelScope.launch { prefs.setLanguage(language) }
    fun setAccountingMode(mode: AccountingMode) = viewModelScope.launch {
        prefs.setAccountingMode(mode)
        emitMessage("Switched to ${mode.labelEn}")
    }
    fun setBookType(bookType: String) { _activeBookType.value = bookType }
    fun setDateIso(dateIso: String) { _selectedDate.value = dateIso }
    fun shiftRokadDate(daysDelta: Int) { _selectedDate.value = Formatters.shiftIsoDate(_selectedDate.value, daysDelta) }
    fun jumpToToday() { _selectedDate.value = Formatters.todayIso() }

    // --- Rokad Panna & Holayti CRUD ---
    fun saveRokadEntry(
        flowType: String,
        party: PartyEntity?,
        walkInName: String,
        amount: Double,
        discountOrExpense: Double,
        paymentMode: String,
        narration: String,
        attachmentUri: String = "",
        editingEntryId: String? = null
    ) = viewModelScope.launch {
        val access = settings.value.effectiveAccess
        if (access.isRevoked) {
            emitMessage("Your shop access has been revoked by the Owner.")
            return@launch
        }
        if (editingEntryId != null && !access.canEditPostedBills) {
            emitMessage("Editing posted entries is locked for ${access.role.displayLabel} role.")
            return@launch
        }
        if (amount <= 0.0) {
            emitMessage("Enter a valid amount greater than ₹0.")
            return@launch
        }
        runCatching {
            repository.postRokadEntry(
                companyId = settings.value.activeCompanyId,
                entryDate = _selectedDate.value,
                bookType = _activeBookType.value,
                flowType = flowType,
                party = party,
                walkInName = walkInName,
                amount = amount,
                discountOrExpense = discountOrExpense,
                paymentMode = paymentMode,
                narration = narration,
                attachmentUri = attachmentUri,
                editingEntryId = editingEntryId
            )
        }.onSuccess {
            val action = if (editingEntryId != null) "updated" else "saved"
            emitMessage("${if (flowType == "JAMA") "Jama" else "Naam"} ${Formatters.formatInr(amount)} $action.")
        }.onFailure { err ->
            emitMessage(err.message ?: "Unable to save entry.")
        }
    }

    fun deleteRokadEntry(entryId: String) = viewModelScope.launch {
        val access = settings.value.effectiveAccess
        if (!access.canDeletePostedBills) {
            emitMessage("Deleting posted entries is locked for ${access.role.displayLabel} role.")
            return@launch
        }
        runCatching { repository.deleteRokadEntry(entryId) }
            .onSuccess { emitMessage("Entry deleted and ledger balances adjusted.") }
            .onFailure { emitMessage(it.message ?: "Delete blocked.") }
    }

    fun swapRokadEntryFlow(entry: RokadEntryEntity) = viewModelScope.launch {
        val access = settings.value.effectiveAccess
        if (!access.canEditPostedBills) {
            emitMessage("Swapping entries is locked for ${access.role.displayLabel} role.")
            return@launch
        }
        runCatching { repository.swapRokadEntryFlow(entry.id) }
            .onSuccess { updated ->
                val side = if (updated.flowType == "JAMA") "Jama (In)" else "Naam (Out)"
                emitMessage("Swapped ${updated.partyName} to $side.")
            }
            .onFailure { emitMessage(it.message ?: "Unable to swap entry side.") }
    }

    fun bulkTransferRokadDate(targetDateIso: String) = viewModelScope.launch {
        val access = settings.value.effectiveAccess
        if (!access.canEditPostedBills) {
            emitMessage("Transferring Rokad dates is locked for ${access.role.displayLabel} role.")
            return@launch
        }
        runCatching {
            repository.bulkTransferRokadDate(
                companyId = settings.value.activeCompanyId,
                bookType = _activeBookType.value,
                fromDateIso = _selectedDate.value,
                toDateIso = targetDateIso
            )
        }.onSuccess { count ->
            if (count > 0) {
                _selectedDate.value = targetDateIso.trim()
                emitMessage("Transferred $count entry(s) to ${Formatters.formatDisplayDate(targetDateIso.trim())}.")
            } else {
                emitMessage("No entries to transfer on this date.")
            }
        }.onFailure { err ->
            emitMessage(err.message ?: "Unable to transfer date entries.")
        }
    }

    fun settleUchantiAdvance(
        advance: RokadEntryEntity,
        cashReturned: Double,
        expenseBooked: Double,
        expenseRemark: String
    ) = viewModelScope.launch {
        runCatching {
            repository.settleUchantiAdvance(
                advance = advance,
                cashReturned = cashReturned,
                expenseBooked = expenseBooked,
                expenseRemark = expenseRemark,
                settleDateIso = _selectedDate.value
            )
        }.onSuccess {
            emitMessage("Uchanti settled for ${advance.partyName}.")
        }.onFailure { err ->
            emitMessage(err.message ?: "Unable to settle Uchanti.")
        }
    }

    fun createPartyInline(
        name: String,
        nickname: String,
        phone: String,
        gstin: String,
        address: String,
        cityArea: String,
        stateName: String,
        dealerType: String,
        partyType: String,
        openingBalance: Double,
        creditDaysLimit: Int,
        monthlyInterestRate: Double = 1.5,
        onCreated: (PartyEntity) -> Unit
    ) = viewModelScope.launch {
        if (name.isBlank()) {
            emitMessage("Party name is required.")
            return@launch
        }
        val created = repository.upsertParty(
            companyId = settings.value.activeCompanyId,
            name = name, nickname = nickname, phone = phone, gstin = gstin,
            address = address, cityArea = cityArea, stateName = stateName,
            dealerType = dealerType, partyType = partyType,
            openingBalance = openingBalance, creditDaysLimit = creditDaysLimit,
            monthlyInterestRate = monthlyInterestRate
        )
        onCreated(created)
        emitMessage("Naya Khata created: ${created.name}")
    }

    fun createItemInlineAndAddToBill(
        name: String,
        hindiName: String,
        barcode: String,
        hsnCode: String,
        primaryUnit: String,
        secondaryUnit: String,
        conversionFactor: Double,
        saleRatePrimary: Double,
        saleRateSecondary: Double,
        purchaseRateSecondary: Double,
        gstRatePercent: Double,
        stockInSecondaryUnits: Double,
        lowStockThreshold: Double,
        godownName: String,
        isTaxInclusive: Boolean,
        wholesaleRate: Double = 0.0,
        mrp: Double = 0.0,
        trackSerials: Boolean = false,
        isServiceItem: Boolean = false,
        isFixedAsset: Boolean = false,
        gstSlabThreshold: Double = 0.0,
        gstRateAboveThreshold: Double = 0.0
    ) = viewModelScope.launch {
        if (name.isBlank()) {
            emitMessage("Item name is required.")
            return@launch
        }
        val created = repository.upsertItem(
            companyId = settings.value.activeCompanyId,
            name = name, hindiName = hindiName, barcode = barcode, hsnCode = hsnCode,
            primaryUnit = primaryUnit, secondaryUnit = secondaryUnit, conversionFactor = conversionFactor,
            saleRatePrimary = saleRatePrimary, saleRateSecondary = saleRateSecondary,
            purchaseRateSecondary = purchaseRateSecondary, gstRatePercent = gstRatePercent,
            stockInSecondaryUnits = stockInSecondaryUnits, lowStockThreshold = lowStockThreshold,
            godownName = godownName, isTaxInclusive = isTaxInclusive,
            wholesaleRate = wholesaleRate, mrp = mrp,
            trackSerials = trackSerials, isServiceItem = isServiceItem, isFixedAsset = isFixedAsset,
            gstSlabThreshold = gstSlabThreshold, gstRateAboveThreshold = gstRateAboveThreshold
        )
        addItemToBill(created)
        emitMessage("Naya Maal added to bill: ${created.name}")
    }

    // --- Hold-Bill Draft Cart Tabs (Up to 5 persistent drafts in Room) ---
    private fun holdCartId(companyId: String, slot: Int): String = "${companyId}_hold_$slot"

    private fun QuickBillUiState.toDraftPayload(): QuickBillDraftPayload = QuickBillDraftPayload(
        voucherType = voucherType,
        partyId = selectedParty?.id,
        walkInName = walkInName,
        walkInPhone = walkInPhone,
        selectedGodown = selectedGodown,
        isFastBillingMode = isFastBillingMode,
        lines = lines,
        isInterstate = isInterstate,
        isTaxInclusive = isTaxInclusive,
        isRcm = isRcm,
        billDiscountText = billDiscountText,
        freightText = freightText,
        hamaliText = hamaliText,
        mandiTaxText = mandiTaxText,
        brokerageText = brokerageText,
        paidAmountText = paidAmountText,
        paymentMode = paymentMode,
        cashTenderedText = cashTenderedText,
        attachmentUri = attachmentUri
    )

    private fun persistActiveHoldCart(
        slot: Int = _activeHoldSlot.value,
        state: QuickBillUiState = _quickBillState.value,
        forceCreate: Boolean = false
    ) {
        val companyId = settings.value.activeCompanyId
        val hasContent = state.lines.isNotEmpty() || state.selectedParty != null || state.walkInName.isNotBlank()
        val alreadyPersisted = holdCarts.value.any { it.slotIndex == slot }
        if (!forceCreate && !hasContent && !alreadyPersisted) return
        val label = state.selectedParty?.name?.take(12)
            ?: state.walkInName.trim().takeIf { it.isNotBlank() }?.take(12)
            ?: "Bill $slot"
        val payload = runCatching { draftJson.encodeToString(state.toDraftPayload()) }.getOrDefault("{}")
        viewModelScope.launch {
            repository.saveHoldCart(
                HoldBillCartEntity(
                    id = holdCartId(companyId, slot),
                    companyId = companyId,
                    slotIndex = slot,
                    label = label,
                    payloadJson = payload,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun selectHoldCartSlot(slot: Int) {
        if (slot == _activeHoldSlot.value) return
        persistActiveHoldCart(slot = _activeHoldSlot.value, state = _quickBillState.value, forceCreate = true)
        _activeHoldSlot.value = slot
        val target = holdCarts.value.firstOrNull { it.slotIndex == slot }
        if (target == null || target.payloadJson.isBlank()) {
            _quickBillState.value = QuickBillUiState()
            return
        }
        val decoded = runCatching {
            draftJson.decodeFromString<QuickBillDraftPayload>(target.payloadJson)
        }.getOrNull()
        if (decoded == null) {
            _quickBillState.value = QuickBillUiState()
            return
        }
        val resolvedParty = decoded.partyId?.let { id -> parties.value.firstOrNull { it.id == id } }
        _quickBillState.value = QuickBillUiState(
            voucherType = decoded.voucherType,
            selectedParty = resolvedParty,
            walkInName = decoded.walkInName,
            walkInPhone = decoded.walkInPhone,
            selectedGodown = decoded.selectedGodown.ifBlank { "Main Shop" },
            isFastBillingMode = decoded.isFastBillingMode,
            lines = decoded.lines,
            isInterstate = decoded.isInterstate,
            isTaxInclusive = decoded.isTaxInclusive,
            isRcm = decoded.isRcm,
            billDiscountText = decoded.billDiscountText,
            freightText = decoded.freightText,
            hamaliText = decoded.hamaliText,
            mandiTaxText = decoded.mandiTaxText,
            brokerageText = decoded.brokerageText,
            paidAmountText = decoded.paidAmountText,
            paymentMode = decoded.paymentMode,
            cashTenderedText = decoded.cashTenderedText,
            attachmentUri = decoded.attachmentUri
        )
    }

    fun addNewHoldCartSlot() {
        val existing = holdCarts.value.map { it.slotIndex }.toMutableSet()
        existing.add(_activeHoldSlot.value)
        val nextSlot = (1..5).firstOrNull { it !in existing }
        if (nextSlot == null) {
            emitMessage("Maximum 5 hold bill tabs active.")
            return
        }
        // Persist current tab so switching back restores it intact
        persistActiveHoldCart(slot = _activeHoldSlot.value, state = _quickBillState.value, forceCreate = true)
        _activeHoldSlot.value = nextSlot
        val fresh = QuickBillUiState()
        _quickBillState.value = fresh
        persistActiveHoldCart(slot = nextSlot, state = fresh, forceCreate = true)
    }

    fun closeHoldCartSlot(slot: Int) {
        val companyId = settings.value.activeCompanyId
        val remaining = holdCarts.value.map { it.slotIndex }.filter { it != slot }.sorted()
        viewModelScope.launch {
            repository.deleteHoldCart(holdCartId(companyId, slot))
        }
        if (slot == _activeHoldSlot.value) {
            val nextSlot = remaining.firstOrNull() ?: 1
            _activeHoldSlot.value = nextSlot
            val target = holdCarts.value.firstOrNull { it.slotIndex == nextSlot }
            val decoded = target?.payloadJson?.takeIf { it.isNotBlank() }?.let {
                runCatching { draftJson.decodeFromString<QuickBillDraftPayload>(it) }.getOrNull()
            }
            _quickBillState.value = if (decoded != null) {
                QuickBillUiState(
                    voucherType = decoded.voucherType,
                    selectedParty = decoded.partyId?.let { id -> parties.value.firstOrNull { it.id == id } },
                    walkInName = decoded.walkInName,
                    walkInPhone = decoded.walkInPhone,
                    selectedGodown = decoded.selectedGodown.ifBlank { "Main Shop" },
                    isFastBillingMode = decoded.isFastBillingMode,
                    lines = decoded.lines,
                    isInterstate = decoded.isInterstate,
                    isTaxInclusive = decoded.isTaxInclusive,
                    isRcm = decoded.isRcm,
                    billDiscountText = decoded.billDiscountText,
                    freightText = decoded.freightText,
                    hamaliText = decoded.hamaliText,
                    mandiTaxText = decoded.mandiTaxText,
                    brokerageText = decoded.brokerageText,
                    paidAmountText = decoded.paidAmountText,
                    paymentMode = decoded.paymentMode,
                    cashTenderedText = decoded.cashTenderedText,
                    attachmentUri = decoded.attachmentUri
                )
            } else {
                QuickBillUiState()
            }
        }
    }

    // --- Quick Bill (Sale / Estimate / Challan / Sale Order / Purchase / Purchase Order / Stock) ---
    fun setBillVoucherType(type: String) {
        if ((type == "PURCHASE" || type == "PURCHASE_ORDER") && !settings.value.effectiveAccess.canAccessPurchaseMode) {
            emitMessage("Purchase mode is restricted for ${settings.value.shopRole.displayLabel} role.")
            return
        }
        _quickBillState.update { it.copy(voucherType = type) }
        persistActiveHoldCart()
    }

    fun setBillGodown(godown: String) {
        val clean = godown.trim().ifBlank { "Main Shop" }
        _quickBillState.update { it.copy(selectedGodown = clean) }
        persistActiveHoldCart()
    }

    fun toggleFastBillingMode(enabled: Boolean) {
        _quickBillState.update { it.copy(isFastBillingMode = enabled) }
        persistActiveHoldCart()
    }

    fun selectBillParty(party: PartyEntity?) {
        _quickBillState.update { current ->
            val shopGstin = settings.value.shopGstin
            val autoInterstate = party != null &&
                GstinValidator.isInterstate(shopGstin, party.gstin, party.stateName)
            current.copy(
                selectedParty = party,
                walkInName = party?.name ?: current.walkInName,
                walkInPhone = party?.phone ?: current.walkInPhone,
                isInterstate = autoInterstate
            )
        }
        persistActiveHoldCart()
    }

    fun updateBillWalkIn(name: String, phone: String) {
        _quickBillState.update { it.copy(walkInName = name, walkInPhone = phone) }
        persistActiveHoldCart()
    }

    fun updateBillFlags(
        isInterstate: Boolean = _quickBillState.value.isInterstate,
        isTaxInclusive: Boolean = _quickBillState.value.isTaxInclusive,
        isRcm: Boolean = _quickBillState.value.isRcm
    ) {
        _quickBillState.update {
            it.copy(isInterstate = isInterstate, isTaxInclusive = isTaxInclusive, isRcm = isRcm)
        }
        persistActiveHoldCart()
    }

    fun attachDocumentToBill(uriPath: String) {
        _quickBillState.update { it.copy(attachmentUri = uriPath) }
        persistActiveHoldCart()
        emitMessage("Physical bill scanned & attached to voucher.")
    }

    fun updateBillFinancials(
        discount: String = _quickBillState.value.billDiscountText,
        freight: String = _quickBillState.value.freightText,
        hamali: String = _quickBillState.value.hamaliText,
        paidAmount: String = _quickBillState.value.paidAmountText,
        paymentMode: String = _quickBillState.value.paymentMode,
        cashTendered: String = _quickBillState.value.cashTenderedText
    ) {
        _quickBillState.update {
            it.copy(
                billDiscountText = discount,
                freightText = freight,
                hamaliText = hamali,
                paidAmountText = paidAmount,
                paymentMode = paymentMode,
                cashTenderedText = cashTendered
            )
        }
        persistActiveHoldCart()
    }

    fun updateBillMandiCharges(mandiTax: String, brokerage: String) {
        _quickBillState.update { it.copy(mandiTaxText = mandiTax, brokerageText = brokerage) }
        persistActiveHoldCart()
    }

    fun addItemToBill(item: ItemEntity, usePrimaryUnit: Boolean = false) {
        val stateNow = _quickBillState.value
        val isPurchase = stateNow.voucherType == "PURCHASE" || stateNow.voucherType == "PURCHASE_ORDER"
        val lastRateInfo = partyItemRates.value[item.id]
        val initialPrimary = lastRateInfo?.isPrimaryUnit ?: usePrimaryUnit
        val baseSecondaryRate = if (isPurchase && item.purchaseRateSecondary > 0.0) item.purchaseRateSecondary else item.saleRateSecondary
        val initialRate = lastRateInfo?.lastRate ?: if (initialPrimary) {
            if (!isPurchase && item.saleRatePrimary > 0.0) item.saleRatePrimary else baseSecondaryRate * item.conversionFactor
        } else {
            baseSecondaryRate
        }

        // In 1-Enter Fast Billing mode, repeated scans/adds of the same item bump Qty by +1 cleanly
        if (stateNow.isFastBillingMode) {
            val existing = stateNow.lines.lastOrNull {
                it.itemId == item.id && !it.isReturnLine && it.isPrimaryUnit == initialPrimary
            }
            if (existing != null && !existing.talpatiExpression.contains("+") && !existing.talpatiExpression.contains("*")) {
                val nextQty = round2(existing.computedQty + 1.0)
                val qtyStr = Formatters.formatQty(nextQty)
                _quickBillState.update { st ->
                    st.copy(
                        lines = st.lines.map { line ->
                            if (line.id == existing.id) {
                                line.copy(
                                    talpatiExpression = qtyStr,
                                    pieceCount = nextQty.toInt().coerceAtLeast(1),
                                    computedQty = nextQty
                                )
                            } else line
                        }
                    )
                }
                persistActiveHoldCart()
                return
            }
        }

        val draft = BillLineDraft(
            id = UUID.randomUUID().toString(),
            itemId = item.id,
            itemName = item.name,
            hsnCode = item.hsnCode,
            talpatiExpression = "1",
            pieceCount = 1,
            computedQty = 1.0,
            primaryUnit = item.primaryUnit,
            secondaryUnit = item.secondaryUnit,
            conversionFactor = item.conversionFactor,
            isPrimaryUnit = initialPrimary,
            rate = round2(initialRate),
            gstRatePercent = item.gstRatePercent,
            gstSlabThreshold = item.gstSlabThreshold,
            gstRateAboveThreshold = item.gstRateAboveThreshold,
            isTaxInclusive = stateNow.isTaxInclusive || item.isTaxInclusive,
            lastBilledRateForParty = lastRateInfo?.lastRate,
            wholesaleRate = item.wholesaleRate,
            mrp = item.mrp,
            trackSerials = item.trackSerials,
            isServiceItem = item.isServiceItem,
            isFixedAsset = item.isFixedAsset,
            godownName = stateNow.selectedGodown
        )
        _quickBillState.update { state -> state.copy(lines = state.lines + draft) }
        persistActiveHoldCart()
    }

    fun submitQuickBarcodeOrSku(query: String) = viewModelScope.launch {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@launch
        val byBarcode = repository.findItemByBarcode(settings.value.activeCompanyId, trimmed)
        val matched = byBarcode ?: items.value.firstOrNull { !it.isDeadStock && it.barcode.equals(trimmed, ignoreCase = true) }
            ?: items.value.firstOrNull { !it.isDeadStock && it.name.equals(trimmed, ignoreCase = true) }
            ?: items.value.firstOrNull { !it.isDeadStock && (it.name.contains(trimmed, ignoreCase = true) || it.hsnCode.equals(trimmed, ignoreCase = true)) }
        if (matched != null) {
            addItemToBill(matched)
            emitMessage("Fast added: ${matched.name}")
        } else {
            emitMessage("No item matched \"$trimmed\". Add it via + Item > Naya Maal.")
        }
    }

    fun onBarcodeScanned(barcode: String) = viewModelScope.launch {
        val item = repository.findItemByBarcode(settings.value.activeCompanyId, barcode)
        if (item != null) {
            addItemToBill(item)
            emitMessage("Added ${item.name} via barcode $barcode")
        } else {
            emitMessage("No item found for barcode $barcode. Add it in More > Stock.")
        }
    }

    fun updateBillLineTalpati(lineId: String, expression: String) {
        val parsed = TalpatiParser.parse(expression)
        val hasMathExpr = expression.contains("+") || expression.contains("*") || expression.contains("x", ignoreCase = true)
        _quickBillState.update { state ->
            state.copy(
                lines = state.lines.map { line ->
                    if (line.id != lineId) line
                    else {
                        val autoMarka = if (hasMathExpr && (line.markaRemarks.isBlank() || line.markaRemarks == line.talpatiExpression)) {
                            expression.trim()
                        } else {
                            line.markaRemarks
                        }
                        line.copy(
                            talpatiExpression = expression,
                            pieceCount = if (parsed.isValid) parsed.pieceCount else line.pieceCount,
                            computedQty = if (parsed.isValid) parsed.totalQty else 0.0,
                            markaRemarks = autoMarka
                        )
                    }
                }
            )
        }
        persistActiveHoldCart()
    }

    fun updateBillLineRate(lineId: String, newRateText: String) {
        val rate = newRateText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        _quickBillState.update { state ->
            state.copy(lines = state.lines.map { if (it.id == lineId) it.copy(rate = rate) else it })
        }
        persistActiveHoldCart()
    }

    fun toggleBillLineUnit(lineId: String) {
        _quickBillState.update { state ->
            val catalog = items.value.associateBy { it.id }
            state.copy(
                lines = state.lines.map { line ->
                    if (line.id != lineId) return@map line
                    val nextPrimary = !line.isPrimaryUnit
                    val catalogItem = catalog[line.itemId]
                    val nextRate = if (catalogItem != null) {
                        if (nextPrimary) catalogItem.saleRatePrimary else catalogItem.saleRateSecondary
                    } else {
                        if (nextPrimary) round2(line.rate * line.conversionFactor)
                        else round2(line.rate / line.conversionFactor.coerceAtLeast(1.0))
                    }
                    line.copy(isPrimaryUnit = nextPrimary, rate = nextRate)
                }
            )
        }
        persistActiveHoldCart()
    }

    fun toggleBillLineReturn(lineId: String) {
        _quickBillState.update { state ->
            state.copy(lines = state.lines.map { if (it.id == lineId) it.copy(isReturnLine = !it.isReturnLine) else it })
        }
        persistActiveHoldCart()
    }

    fun toggleBillLineTaxInclusive(lineId: String) {
        _quickBillState.update { state ->
            state.copy(lines = state.lines.map { if (it.id == lineId) it.copy(isTaxInclusive = !it.isTaxInclusive) else it })
        }
        persistActiveHoldCart()
    }

    fun updateBillLineCascadeDiscount(lineId: String, expr: String) {
        _quickBillState.update { state ->
            state.copy(lines = state.lines.map { if (it.id == lineId) it.copy(cascadeDiscountExpr = expr) else it })
        }
        persistActiveHoldCart()
    }

    fun updateBillLineSerials(lineId: String, serials: String) {
        _quickBillState.update { state ->
            state.copy(lines = state.lines.map { if (it.id == lineId) it.copy(serialNumbers = serials) else it })
        }
        persistActiveHoldCart()
    }

    fun updateBillLineMarka(lineId: String, marka: String) {
        _quickBillState.update { state ->
            state.copy(lines = state.lines.map { if (it.id == lineId) it.copy(markaRemarks = marka) else it })
        }
        persistActiveHoldCart()
    }

    fun removeBillLine(lineId: String) {
        _quickBillState.update { state -> state.copy(lines = state.lines.filterNot { it.id == lineId }) }
        persistActiveHoldCart()
    }

    fun fillFullPaidAmount() {
        val grand = _quickBillState.value.totals.grandTotal.coerceAtLeast(0.0)
        _quickBillState.update {
            it.copy(paidAmountText = Formatters.formatQty(grand), cashTenderedText = Formatters.formatQty(grand))
        }
        persistActiveHoldCart()
    }

    fun saveQuickBill(shareViaWhatsAppImmediately: Boolean = false) = viewModelScope.launch {
        val state = _quickBillState.value
        val validLines = state.lines.filter { it.computedQty > 0.0 }
        if (validLines.isEmpty()) {
            emitMessage("Add at least one item with a valid Talpati quantity.")
            return@launch
        }
        val activeSlot = _activeHoldSlot.value
        val companyId = settings.value.activeCompanyId
        runCatching {
            repository.postQuickBill(
                companyId = companyId,
                voucherType = state.voucherType,
                party = state.selectedParty,
                walkInName = state.walkInName,
                walkInPhone = state.walkInPhone,
                lines = validLines,
                isInterstate = state.isInterstate,
                isTaxInclusive = state.isTaxInclusive,
                isRcm = state.isRcm,
                billDiscount = state.billDiscount,
                freightAmount = state.freightAmount,
                hamaliAmount = state.hamaliAmount,
                mandiTaxAmount = state.mandiTaxAmount,
                brokerageAmount = state.brokerageAmount,
                paidAmount = state.paidAmount,
                paymentMode = state.paymentMode,
                cashTendered = state.cashTendered,
                attachmentUri = state.attachmentUri,
                godownName = state.selectedGodown
            )
        }.onSuccess { created ->
            repository.deleteHoldCart(holdCartId(companyId, activeSlot))
            _quickBillState.value = QuickBillUiState(
                selectedGodown = state.selectedGodown,
                isFastBillingMode = state.isFastBillingMode,
                lastGeneratedBill = created
            )
            emitMessage("${created.first.invoiceNumber} saved (${Formatters.formatInr(created.first.grandTotal)})")
            if (shareViaWhatsAppImmediately) {
                shareInvoiceWhatsApp(created.first, created.second)
            }
        }.onFailure { err ->
            emitMessage(err.message ?: "Unable to save voucher.")
        }
    }

    fun convertVoucherToGstBill(invoice: InvoiceEntity) = viewModelScope.launch {
        runCatching {
            repository.convertVoucherToGstSaleBill(invoice.id)
        }.onSuccess { converted ->
            _quickBillState.update { it.copy(lastGeneratedBill = converted) }
            emitMessage("Converted ${invoice.invoiceNumber} → GST Bill ${converted.first.invoiceNumber}")
        }.onFailure { err ->
            emitMessage(err.message ?: "Unable to convert voucher.")
        }
    }

    fun cloneInvoiceToDraft(
        invoice: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        convertPurchaseToSale: Boolean = false
    ) {
        val catalogById = items.value.associateBy { it.id }
        val targetVoucherType = if (convertPurchaseToSale) "SALE" else invoice.voucherType
        val resolvedParty = if (convertPurchaseToSale) null else invoice.partyId?.let { id -> parties.value.firstOrNull { it.id == id } }
        val clonedLines = lines.map { line ->
            val cat = catalogById[line.itemId]
            val useSaleRate = convertPurchaseToSale && cat != null && cat.saleRateSecondary > 0.0
            val rate = if (useSaleRate) {
                if (line.isPrimaryUnit && cat!!.saleRatePrimary > 0.0) cat.saleRatePrimary else cat!!.saleRateSecondary
            } else {
                line.rate
            }
            BillLineDraft(
                id = UUID.randomUUID().toString(),
                itemId = line.itemId,
                itemName = line.itemName,
                hsnCode = line.hsnCode,
                talpatiExpression = line.talpatiExpression.ifBlank { Formatters.formatQty(kotlin.math.abs(line.computedQty)) },
                pieceCount = line.pieceCount,
                computedQty = kotlin.math.abs(line.computedQty),
                primaryUnit = cat?.primaryUnit ?: line.unitName,
                secondaryUnit = cat?.secondaryUnit ?: line.unitName,
                conversionFactor = cat?.conversionFactor ?: 1.0,
                isPrimaryUnit = line.isPrimaryUnit,
                rate = round2(rate),
                gstRatePercent = cat?.gstRatePercent ?: line.gstRatePercent,
                gstSlabThreshold = cat?.gstSlabThreshold ?: 0.0,
                gstRateAboveThreshold = cat?.gstRateAboveThreshold ?: 0.0,
                isTaxInclusive = invoice.isTaxInclusive,
                isReturnLine = line.isReturnLine,
                cascadeDiscountExpr = line.cascadeDiscountExpr,
                markaRemarks = line.markaRemarks,
                serialNumbers = line.serialNumbers,
                trackSerials = cat?.trackSerials ?: line.serialNumbers.isNotBlank(),
                isServiceItem = cat?.isServiceItem ?: line.isServiceLine,
                isFixedAsset = cat?.isFixedAsset ?: line.isFixedAssetLine,
                godownName = line.godownName.ifBlank { "Main Shop" },
                wholesaleRate = cat?.wholesaleRate ?: 0.0,
                mrp = cat?.mrp ?: 0.0
            )
        }
        _quickBillState.value = QuickBillUiState(
            voucherType = targetVoucherType,
            selectedParty = resolvedParty,
            walkInName = if (convertPurchaseToSale) "" else invoice.partyName,
            walkInPhone = if (convertPurchaseToSale) "" else invoice.partyPhone,
            selectedGodown = clonedLines.firstOrNull()?.godownName ?: "Main Shop",
            lines = clonedLines,
            isInterstate = if (convertPurchaseToSale) false else invoice.isInterstate,
            isTaxInclusive = invoice.isTaxInclusive,
            isRcm = invoice.isRcm,
            billDiscountText = if (invoice.discountAmount > 0.0) Formatters.formatQty(invoice.discountAmount) else "",
            freightText = if (invoice.freightAmount > 0.0) Formatters.formatQty(invoice.freightAmount) else "",
            hamaliText = if (invoice.hamaliAmount > 0.0) Formatters.formatQty(invoice.hamaliAmount) else "",
            mandiTaxText = if (invoice.mandiTaxAmount > 0.0) Formatters.formatQty(invoice.mandiTaxAmount) else "",
            brokerageText = if (invoice.brokerageAmount > 0.0) Formatters.formatQty(invoice.brokerageAmount) else "",
            paymentMode = invoice.paymentMode,
            lastGeneratedBill = null
        )
        persistActiveHoldCart()
        emitMessage(
            if (convertPurchaseToSale) "Copied ${invoice.invoiceNumber} items into new Sale Bill."
            else "Cloned ${invoice.invoiceNumber} into active bill editor."
        )
    }

    fun dismissGeneratedBillSheet() { _quickBillState.update { it.copy(lastGeneratedBill = null) } }

    fun openInvoicePreview(invoice: InvoiceEntity) = viewModelScope.launch {
        val lines = repository.getInvoiceLines(invoice.id)
        _quickBillState.update { it.copy(lastGeneratedBill = invoice to lines) }
    }

    // --- Parties, Takada, Clear Account & Reminders ---
    fun selectPartyForLedger(partyId: String?) { _selectedPartyId.value = partyId }

    fun saveParty(
        existingId: String? = null,
        name: String,
        nickname: String,
        phone: String,
        gstin: String,
        address: String,
        cityArea: String,
        stateName: String,
        dealerType: String,
        partyType: String,
        openingBalance: Double,
        creditDaysLimit: Int = 15,
        monthlyInterestRate: Double = 1.5
    ) = viewModelScope.launch {
        if (name.isBlank()) {
            emitMessage("Party name is required.")
            return@launch
        }
        repository.upsertParty(
            companyId = settings.value.activeCompanyId,
            existingId = existingId,
            name = name, nickname = nickname, phone = phone, gstin = gstin,
            address = address, cityArea = cityArea, stateName = stateName,
            dealerType = dealerType, partyType = partyType,
            openingBalance = openingBalance, creditDaysLimit = creditDaysLimit,
            monthlyInterestRate = monthlyInterestRate
        )
        emitMessage(if (existingId != null) "Updated $name." else "Party $name saved.")
    }

    fun clearPartyAccount(party: PartyEntity, mode: String = "CASH") = viewModelScope.launch {
        runCatching { repository.clearPartyAccount(settings.value.activeCompanyId, party, mode) }
            .onSuccess { emitMessage("${party.name} account settled to ₹0.00.") }
            .onFailure { emitMessage(it.message ?: "Could not settle account.") }
    }

    fun sendTakadaWhatsAppReminder(party: PartyEntity) {
        val shop = settings.value
        val amount = party.currentBalance.coerceAtLeast(0.0)
        val upiLink = Formatters.buildUpiPaymentUri(shop.shopUpiId, shop.shopName, amount, "Khata ${party.name.take(18)}")
        val msg = buildString {
            appendLine("Namaste ${party.nickname.ifBlank { party.name }} Ji,")
            appendLine("Outstanding Takada reminder from ${shop.shopName}:")
            appendLine("Pending Balance: ${Formatters.formatInr(amount)}")
            if (upiLink.isNotBlank()) {
                appendLine("Pay via UPI: ${shop.shopUpiId}")
                appendLine(upiLink)
            }
            append("Dhanyavaad!")
        }
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildWhatsAppTextIntent(party.phone, msg)))
    }

    fun sendFardiWhatsAppReminder(summary: PartyFardiSummary, includeByaj: Boolean) {
        val msg = pdfExportService.buildTakadaWhatsAppReminderWithByaj(summary, settings.value, includeByaj)
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildWhatsAppTextIntent(summary.party.phone, msg)))
    }

    fun shareTakadaFardiWhatsApp(
        routeLabel: String,
        summaries: List<PartyFardiSummary>,
        kpis: TakadaFardiKpis,
        includeByaj: Boolean
    ) {
        if (summaries.isEmpty()) {
            emitMessage("No receivable parties to share in Takada Fardi.")
            return
        }
        val text = pdfExportService.buildTakadaFardiSummaryText(summaries, kpis, settings.value, routeLabel, includeByaj)
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildWhatsAppTextIntent("", text)))
    }

    fun printTakadaFardiPdf(
        routeLabel: String,
        summaries: List<PartyFardiSummary>,
        kpis: TakadaFardiKpis,
        includeByaj: Boolean
    ) = viewModelScope.launch {
        if (summaries.isEmpty()) {
            emitMessage("No receivable parties to print.")
            return@launch
        }
        runCatching {
            val uri = pdfExportService.generateTakadaFardiPrintPdf(summaries, kpis, settings.value, routeLabel, includeByaj)
            pdfExportService.buildShareFileIntent(uri, "application/pdf", "Print / Share Takada Fardi")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("Print Fardi failed: ${it.message}") }
    }

    fun postByajDebit(summary: PartyFardiSummary, narration: String) = viewModelScope.launch {
        val access = settings.value.effectiveAccess
        if (!access.canPostByaj) {
            emitMessage("Posting Byaj is restricted to Owner and Accountant roles.")
            return@launch
        }
        if (summary.calculatedByaj <= 0.01) {
            emitMessage("No overdue Byaj to post for ${summary.party.name}.")
            return@launch
        }
        runCatching {
            repository.postByajDebitVoucher(
                companyId = settings.value.activeCompanyId,
                party = summary.party,
                byajAmount = summary.calculatedByaj,
                monthlyRate = summary.effectiveMonthlyRate,
                asOfDateIso = Formatters.todayIso(),
                narration = narration
            )
        }.onSuccess {
            emitMessage("Posted BYAJ_DEBIT ${Formatters.formatInr(summary.calculatedByaj)} to ${summary.party.name} & queued for sync.")
        }.onFailure { err ->
            emitMessage(err.message ?: "Unable to post Byaj voucher.")
        }
    }

    fun sharePartyLedgerPdf(party: PartyEntity) = viewModelScope.launch {
        runCatching {
            val uri = pdfExportService.generatePartyLedgerPdf(party, selectedPartyLedger.value, settings.value)
            pdfExportService.buildShareFileIntent(uri, "application/pdf", "Share Party Ledger PDF")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("PDF error: ${it.message}") }
    }

    fun addReminderTodo(title: String, partyName: String, amount: Double, dueDateIso: String, kind: String) =
        viewModelScope.launch {
            if (title.isBlank()) return@launch
            repository.addReminderTodo(settings.value.activeCompanyId, title, partyName, amount, dueDateIso, kind)
            emitMessage("Saved to reminders.")
        }

    fun toggleReminderDone(id: String, done: Boolean) = viewModelScope.launch {
        repository.toggleReminderComplete(id, done)
    }

    fun deleteReminder(id: String) = viewModelScope.launch {
        repository.deleteReminder(id)
    }

    // --- Stock, Godown Transfer, BOM Production & Bulk Tools ---
    fun saveStockItem(
        name: String, hindiName: String, barcode: String, hsnCode: String,
        primaryUnit: String, secondaryUnit: String, conversionFactor: Double,
        saleRatePrimary: Double, saleRateSecondary: Double, purchaseRateSecondary: Double,
        gstRatePercent: Double, stockInSecondaryUnits: Double, lowStockThreshold: Double,
        godownName: String = "Main Shop", isTaxInclusive: Boolean = false,
        wholesaleRate: Double = 0.0, mrp: Double = 0.0,
        trackSerials: Boolean = false, isServiceItem: Boolean = false, isFixedAsset: Boolean = false,
        gstSlabThreshold: Double = 0.0, gstRateAboveThreshold: Double = 0.0
    ) = viewModelScope.launch {
        if (name.isBlank()) {
            emitMessage("Item name is required.")
            return@launch
        }
        repository.upsertItem(
            companyId = settings.value.activeCompanyId,
            name = name, hindiName = hindiName, barcode = barcode, hsnCode = hsnCode,
            primaryUnit = primaryUnit, secondaryUnit = secondaryUnit, conversionFactor = conversionFactor,
            saleRatePrimary = saleRatePrimary, saleRateSecondary = saleRateSecondary,
            purchaseRateSecondary = purchaseRateSecondary, gstRatePercent = gstRatePercent,
            stockInSecondaryUnits = stockInSecondaryUnits, lowStockThreshold = lowStockThreshold,
            godownName = godownName, isTaxInclusive = isTaxInclusive,
            wholesaleRate = wholesaleRate, mrp = mrp,
            trackSerials = trackSerials, isServiceItem = isServiceItem, isFixedAsset = isFixedAsset,
            gstSlabThreshold = gstSlabThreshold, gstRateAboveThreshold = gstRateAboveThreshold
        )
        emitMessage("Item $name added to stock.")
    }

    fun toggleItemDeadStock(item: ItemEntity) = viewModelScope.launch {
        repository.toggleDeadStock(item.id, !item.isDeadStock)
        emitMessage(if (!item.isDeadStock) "${item.name} marked dead/unseasonable." else "${item.name} restored to active stock.")
    }

    fun transferGodown(item: ItemEntity, fromGodown: String, toGodown: String, qty: Double) = viewModelScope.launch {
        runCatching { repository.transferGodownStock(settings.value.activeCompanyId, item, fromGodown, toGodown, qty) }
            .onSuccess { emitMessage("Transferred ${Formatters.formatQty(qty)} ${item.secondaryUnit} to $toGodown.") }
            .onFailure { emitMessage(it.message ?: "Transfer failed.") }
    }

    fun runBomProduction(
        recipeName: String,
        rawItem: ItemEntity,
        rawQty: Double,
        finishedItem: ItemEntity,
        finishedQty: Double,
        byProductItem: ItemEntity?,
        byProductQty: Double
    ) = viewModelScope.launch {
        repository.runBomProduction(
            settings.value.activeCompanyId, recipeName, rawItem, rawQty, finishedItem, finishedQty, byProductItem, byProductQty
        )
        emitMessage("BOM Production posted: +${Formatters.formatQty(finishedQty)} ${finishedItem.name}")
    }

    fun bulkUpdateGstAndRates(newGstPercent: Double, rateChangePercent: Double) = viewModelScope.launch {
        repository.bulkUpdateGstAndRates(settings.value.activeCompanyId, newGstPercent, rateChangePercent)
        emitMessage("Updated GST to ${Formatters.formatQty(newGstPercent)}% & rates by ${Formatters.formatQty(rateChangePercent)}%.")
    }

    // --- Invoice Sharing (PDF, WhatsApp, SMS, Email, Thermal Print) ---
    private fun buildPlainBillText(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>): String {
        val shop = settings.value
        val due = (invoice.grandTotal - invoice.paidAmount).coerceAtLeast(0.0)
        val upiLink = Formatters.buildUpiPaymentUri(
            shop.shopUpiId, shop.shopName, if (due > 0.0) due else invoice.grandTotal, "Bill ${invoice.invoiceNumber}"
        )
        return buildString {
            appendLine("*${shop.shopName}*")
            appendLine("${invoice.voucherType} ${invoice.invoiceNumber} | ${Formatters.formatDisplayDate(invoice.invoiceDate)}")
            appendLine("Party: ${invoice.partyName}")
            lines.forEach {
                appendLine("- ${it.itemName}: ${Formatters.formatQty(it.computedQty)} ${it.unitName} = ${Formatters.formatInr(it.lineTotal)}")
            }
            appendLine("Grand Total: ${Formatters.formatInr(invoice.grandTotal)} | Paid: ${Formatters.formatInr(invoice.paidAmount)}")
            if (due > 0.0) appendLine("Balance Due: ${Formatters.formatInr(due)}")
            if (upiLink.isNotBlank()) appendLine("UPI: ${shop.shopUpiId}\n$upiLink")
        }
    }

    fun shareInvoicePdf(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>) = viewModelScope.launch {
        printInvoiceFormat(invoice, lines, BillPrintFormat.A4)
    }

    fun printInvoiceFormat(
        invoice: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        format: BillPrintFormat
    ) = viewModelScope.launch {
        runCatching {
            repository.markInvoicePrinted(invoice.id)
            val uri = pdfExportService.generateInvoicePdf(invoice, lines, settings.value, format)
            pdfExportService.buildShareFileIntent(uri, "application/pdf", "Print / Share ${format.label} Bill")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("${format.label} print failed: ${it.message}") }
    }

    fun shareInvoiceWhatsApp(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>) {
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildWhatsAppTextIntent(invoice.partyPhone, buildPlainBillText(invoice, lines))))
    }

    fun shareInvoiceSms(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>) {
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildSmsIntent(invoice.partyPhone, buildPlainBillText(invoice, lines))))
    }

    fun shareInvoiceEmail(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>) {
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildEmailIntent("${settings.value.shopName} - ${invoice.invoiceNumber}", buildPlainBillText(invoice, lines))))
    }

    fun refreshPairedPrinters() { _pairedPrinters.value = thermalPrinterService.listPairedPrinters() }

    fun savePrinterSettings(widthMm: Int, name: String, address: String) = viewModelScope.launch {
        prefs.updatePrinterSettings(widthMm, name, address)
        emitMessage("Printer configured (${widthMm}mm).")
    }

    fun printThermalReceipt(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>) = viewModelScope.launch {
        val shop = settings.value
        thermalPrinterService.printToBluetoothPrinter(shop.lastPrinterAddress, invoice, lines, shop)
            .onSuccess {
                repository.markInvoicePrinted(invoice.id)
                emitMessage(it)
            }
            .onFailure { emitMessage(it.message ?: "Bluetooth print failed.") }
    }

    fun exportEwayBillJson(
        invoice: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        transporterName: String,
        transporterId: String,
        vehicleNo: String,
        distanceKm: Int
    ) = viewModelScope.launch {
        runCatching {
            val json = EwayBillGenerator.generateNicJson(
                invoice = invoice,
                lines = lines,
                settings = settings.value,
                transporterName = transporterName,
                transporterId = transporterId,
                vehicleNo = vehicleNo,
                distanceKm = distanceKm
            )
            val uri = pdfExportService.exportEwayBillJsonFile(invoice.invoiceNumber, json)
            pdfExportService.buildShareFileIntent(uri, "application/json", "Export E-Way Bill JSON (${invoice.invoiceNumber})")
        }.onSuccess {
            emitMessage("NIC E-Way Bill JSON ready for ${invoice.invoiceNumber}.")
            _events.emit(RokadUiEvent.LaunchIntent(it))
        }.onFailure { err ->
            emitMessage("E-Way Bill JSON failed: ${err.message}")
        }
    }

    fun formatReceiptPreview(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>): String =
        thermalPrinterService.formatReceiptPreviewText(invoice, lines, settings.value)

    // --- CA & Tally Exports ---
    fun exportGstr1Csv() = viewModelScope.launch {
        runCatching {
            val uri = pdfExportService.exportGstr1Csv(invoices.value)
            pdfExportService.buildShareFileIntent(uri, "text/csv", "Export GSTR-1 CSV")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("Export failed: ${it.message}") }
    }

    fun exportGstr2aCsv() = viewModelScope.launch {
        runCatching {
            val uri = pdfExportService.exportGstr2aCsv(invoices.value)
            pdfExportService.buildShareFileIntent(uri, "text/csv", "Export GSTR-2A Purchases CSV")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("Export failed: ${it.message}") }
    }

    fun exportDayBookCsv() = viewModelScope.launch {
        runCatching {
            val all = db.rokadDao().getAllEntriesSnapshot(settings.value.activeCompanyId)
            val uri = pdfExportService.exportDayBookCsv(all)
            pdfExportService.buildShareFileIntent(uri, "text/csv", "Export Day Book CSV")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("Export failed: ${it.message}") }
    }

    fun exportTallyJson() = viewModelScope.launch {
        runCatching {
            val uri = pdfExportService.exportTallyJson(invoices.value)
            pdfExportService.buildShareFileIntent(uri, "application/json", "Export Tally JSON")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("Tally export failed: ${it.message}") }
    }

    // --- Traditional Bahi PDF Exports ---
    fun exportRokadPannaPdf() = viewModelScope.launch {
        runCatching {
            val day = rokadDayState.value
            val uri = pdfExportService.generateRokadPannaPdf(
                dateIso = day.dateIso,
                bookType = day.bookType,
                openingCash = day.openingCash,
                closingCash = day.closingCash,
                entries = day.entries,
                settings = settings.value
            )
            pdfExportService.buildShareFileIntent(uri, "application/pdf", "Share Rokad Panna PDF")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("Rokad PDF failed: ${it.message}") }
    }

    fun exportJamaBahiPdf() = viewModelScope.launch {
        runCatching {
            val all = db.rokadDao().getAllEntriesSnapshot(settings.value.activeCompanyId)
            val uri = pdfExportService.generateJamaBahiPdf(all, settings.value)
            pdfExportService.buildShareFileIntent(uri, "application/pdf", "Share Jama Bahi PDF")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("Jama Bahi PDF failed: ${it.message}") }
    }

    fun exportNakalBahiPdf() = viewModelScope.launch {
        runCatching {
            val uri = pdfExportService.generateNakalBahiPdf(invoices.value, settings.value)
            pdfExportService.buildShareFileIntent(uri, "application/pdf", "Share Nakal Bahi PDF")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("Nakal Bahi PDF failed: ${it.message}") }
    }

    fun exportPurjaTakadaPdf(routeLabel: String = "All Routes", targetParties: List<PartyEntity> = parties.value) =
        viewModelScope.launch {
            runCatching {
                val uri = pdfExportService.generatePurjaTakadaPdf(
                    routeLabel = routeLabel,
                    parties = targetParties,
                    recentPaymentsByParty = recentPaymentsByParty.value,
                    settings = settings.value
                )
                pdfExportService.buildShareFileIntent(uri, "application/pdf", "Share Purja Takada PDF")
            }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
                .onFailure { emitMessage("Purja PDF failed: ${it.message}") }
        }

    // --- Data Health, Recompile & Year-End Carry Forward ---
    fun runDataHealthAudit() = viewModelScope.launch {
        val report = repository.runDataHealthAudit(settings.value.activeCompanyId)
        _dataHealthReport.value = report
        emitMessage(
            if (report.isHealthy) "Data Health OK: 0 mismatches found."
            else "Audit complete: ${report.issues.size} check(s) require attention."
        )
    }

    fun recompileAndRepairLedger() = viewModelScope.launch {
        val (fixed, report) = repository.recompileAndRepairLedger(settings.value.activeCompanyId)
        _dataHealthReport.value = report
        emitMessage("Recompile finished: $fixed record(s) synchronized & queued for sync.")
    }

    fun performYearEndCarryForward(nextFinancialYear: String) = viewModelScope.launch {
        runCatching {
            repository.performYearEndCarryForward(settings.value.activeCompanyId, nextFinancialYear)
        }.onSuccess { newCo ->
            _dataHealthReport.value = null
            emitMessage("Year-End Carry Forward complete! Active book: ${newCo.name}")
        }.onFailure { err ->
            emitMessage(err.message ?: "Year-End Carry Forward failed.")
        }
    }

    // --- Sync, LAN, USB OTG Merge & Encrypted Backups ---
    fun toggleLanHostServer() {
        if (lanSyncState.value.isServerRunning) lanSyncEngine.stopHostServer()
        else lanSyncEngine.startHostServer(settings.value.lanSyncPin)
    }
    fun discoverLanPeers() { lanSyncEngine.startPeerDiscovery() }
    fun updateLanPin(pin: String) = viewModelScope.launch {
        prefs.updateLanPin(pin)
        emitMessage("LAN Sync PIN updated.")
    }
    fun syncWithLanPeer(host: String, port: Int, pin: String) = viewModelScope.launch {
        _isSyncing.value = true
        val res = lanSyncEngine.syncWithPeer(host, port, pin)
        _isSyncing.value = false
        res.onSuccess { emitMessage(it.message) }.onFailure { emitMessage(it.message ?: "LAN sync failed.") }
    }
    fun onAppForegrounded() {
        remoteSyncManager.onAppForegrounded()
    }

    fun onAppBackgrounded() {
        remoteSyncManager.onAppBackgrounded()
    }

    fun signInWithGoogle(activityContext: Context) = viewModelScope.launch {
        val signInResult = authManager.signInWithGoogle(activityContext)
        signInResult.onSuccess { session ->
            resolvePostSignInShopMembership(session)
        }.onFailure { err ->
            val msg = err.message.orEmpty()
            val cancelled = msg.contains("cancelled", ignoreCase = true)
            if (!cancelled && supabaseClient.isConfigured) {
                val browserIntent = authManager.buildSupabaseBrowserOAuthIntent()
                if (browserIntent != null) {
                    emitMessage("Opening Google Sign-In in browser...")
                    _events.emit(RokadUiEvent.LaunchIntent(browserIntent))
                    return@onFailure
                }
            }
            emitMessage(msg.ifBlank { "Google Sign-In failed." })
        }
    }

    fun handleOAuthCallbackUri(uri: Uri) = viewModelScope.launch {
        authManager.handleOAuthCallbackUri(uri)
            .onSuccess { session ->
                resolvePostSignInShopMembership(session)
            }
            .onFailure { err ->
                emitMessage(err.message ?: "Google Sign-In callback failed.")
            }
    }

    private suspend fun resolvePostSignInShopMembership(session: GoogleUserSession) {
        repository.claimLocalOutboxForUser(session.userId)
        if (!supabaseClient.isConfigured) {
            _onboardingError.value = null
            if (settings.value.cloudShopId.isBlank() && !settings.value.isCompanySetupComplete) {
                _manualOnboardingOverride.value = StartupOnboardingState.NEEDS_SHOP_CHOICE
            } else {
                _manualOnboardingOverride.value = StartupOnboardingState.READY
            }
            emitMessage("Signed in as ${session.email}. Running in local offline Room mode.")
            return
        }

        val token = authManager.getFreshSupabaseAccessToken().orEmpty()
        if (token.isBlank()) {
            emitMessage("Signed in as ${session.email}. Finish shop setup when online.")
            if (settings.value.cloudShopId.isBlank()) {
                _onboardingError.value = null
                _manualOnboardingOverride.value = StartupOnboardingState.NEEDS_SHOP_CHOICE
            }
            return
        }

        supabaseClient.fetchMembershipsForEmail(token, session.email)
            .onSuccess { memberships ->
                val active = memberships.firstOrNull { !it.isRevoked }
                val revoked = memberships.firstOrNull { it.isRevoked }
                when {
                    active != null -> {
                        applyResolvedMembership(active, session)
                        _manualOnboardingOverride.value = StartupOnboardingState.READY
                        _onboardingError.value = null
                        remoteSyncManager.scheduleBackgroundSync(true)
                        remoteSyncManager.onAppForegrounded()
                        remoteSyncManager.refreshLiveShopMembersAndPermissions()
                        emitMessage("Connected to ${active.shopName} (${active.role.displayLabel}).")
                    }
                    revoked != null -> {
                        applyResolvedMembership(revoked, session)
                        _manualOnboardingOverride.value = StartupOnboardingState.READY
                        _onboardingError.value = null
                        emitMessage("Access to ${revoked.shopName} has been revoked by the Owner.")
                    }
                    else -> {
                        _onboardingError.value = null
                        _manualOnboardingOverride.value = StartupOnboardingState.NEEDS_SHOP_CHOICE
                        emitMessage("Signed in as ${session.email}. Create your shop or join with an Owner invite code.")
                    }
                }
            }
            .onFailure { err ->
                emitMessage("Signed in as ${session.email}. Could not check cloud shop: ${err.message ?: "offline"}")
                if (settings.value.cloudShopId.isBlank()) {
                    _onboardingError.value = null
                    _manualOnboardingOverride.value = StartupOnboardingState.NEEDS_SHOP_CHOICE
                }
            }
    }

    private suspend fun applyResolvedMembership(
        membership: ResolvedShopMembership,
        session: GoogleUserSession
    ) {
        prefs.bindCloudShopMembership(
            cloudShopId = membership.shopId,
            shopName = membership.shopName,
            role = membership.role,
            permissions = membership.permissions,
            voucherPrefix = membership.voucherPrefix,
            isRevoked = membership.isRevoked
        )
        // Keep active local CompanyEntity title synced with the cloud shop name
        val currentSettings = settings.value
        val existingCo = db.companyDao().getCompanyById(currentSettings.activeCompanyId)
        if (existingCo != null && membership.shopName.isNotBlank()) {
            db.companyDao().upsert(existingCo.copy(name = membership.shopName, updatedAt = System.currentTimeMillis()))
        }
        repository.claimLocalOutboxForShop(membership.shopId, session.userId, session.email)
        repository.upsertShopMemberLocal(
            ShopMemberEntity(
                id = membership.memberId,
                shopId = membership.shopId,
                userId = session.userId,
                email = session.email.lowercase(),
                displayName = session.displayName.ifBlank { session.email.substringBefore("@") },
                role = membership.role.wireValue,
                voucherPrefix = membership.voucherPrefix,
                status = if (membership.isRevoked) "REVOKED" else "ACTIVE",
                canEditBills = membership.permissions.canEditBills,
                canDeleteBills = membership.permissions.canDeleteBills,
                canGiveDiscount = membership.permissions.canGiveDiscount,
                canViewGst = membership.permissions.canViewGST,
                canViewProfit = membership.permissions.canViewProfit,
                updatedAt = System.currentTimeMillis()
            )
        )
        if (membership.role == ShopRole.COUNTER_OPERATOR && _quickBillState.value.voucherType == "PURCHASE") {
            _quickBillState.update { it.copy(voucherType = "SALE") }
        }
    }

    fun continueInOfflineLocalMode() = viewModelScope.launch {
        prefs.setOfflineLocalModeChosen(true)
        _onboardingError.value = null
        _manualOnboardingOverride.value = StartupOnboardingState.READY
    }

    fun openShopOnboarding() {
        _onboardingError.value = null
        _manualOnboardingOverride.value = if (googleSession.value.isSignedIn) {
            StartupOnboardingState.NEEDS_SHOP_CHOICE
        } else {
            StartupOnboardingState.SIGNED_OUT
        }
    }

    fun chooseCreateOwnerShop() {
        _onboardingError.value = null
        _manualOnboardingOverride.value = StartupOnboardingState.OWNER_COMPANY_SETUP
    }

    fun backToShopChoice() {
        if (!_isOnboardingBusy.value) {
            _onboardingError.value = null
            _manualOnboardingOverride.value = StartupOnboardingState.NEEDS_SHOP_CHOICE
        }
    }

    /**
     * Triggered ONLY from OWNER_COMPANY_SETUP (after the user explicitly clicks "Create My Shop (Owner)").
     * Initializes local Room company/cash and, when signed in online, creates the Supabase `shops` + OWNER `shop_members` row.
     */
    fun completeOwnerCompanySetup(
        shopName: String,
        gstin: String,
        financialYear: String,
        openingCash: Double
    ) = viewModelScope.launch {
        val cleanName = shopName.trim().ifBlank { "My Business" }
        _isOnboardingBusy.value = true
        _onboardingError.value = null
        try {
            repository.completeInitialCompanySetup(
                shopName = cleanName,
                gstin = gstin,
                financialYear = financialYear,
                openingCash = openingCash
            )
            val session = authManager.currentSession()
            val token = authManager.getFreshSupabaseAccessToken().orEmpty()
            if (supabaseClient.isConfigured && session.isSignedIn && token.isNotBlank()) {
                val res = supabaseClient.createShopAsOwner(
                    accessToken = token,
                    userId = session.userId,
                    email = session.email,
                    displayName = session.displayName,
                    shopName = cleanName
                )
                res.onSuccess { membership ->
                    applyResolvedMembership(membership, session)
                    prefs.setOfflineLocalModeChosen(false)
                    _manualOnboardingOverride.value = StartupOnboardingState.READY
                    remoteSyncManager.scheduleBackgroundSync(true)
                    remoteSyncManager.onAppForegrounded()
                    remoteSyncManager.refreshLiveShopMembersAndPermissions()
                    emitMessage("Shop '${membership.shopName}' created (FY $financialYear). Ready for live billing!")
                }.onFailure { err ->
                    _onboardingError.value = err.message ?: "Unable to create cloud shop right now."
                }
            } else {
                prefs.setShopRoleLocal(ShopRole.OWNER)
                prefs.setOfflineLocalModeChosen(true)
                val ownerPerms = StaffPermissions.defaultFor(ShopRole.OWNER)
                repository.upsertShopMemberLocal(
                    ShopMemberEntity(
                        id = "local-owner",
                        shopId = settings.value.effectiveShopId,
                        userId = session.userId.ifBlank { "local" },
                        email = session.email.ifBlank { "owner@local" },
                        displayName = session.displayName.ifBlank { "Owner" },
                        role = ShopRole.OWNER.wireValue,
                        voucherPrefix = ShopRole.OWNER.defaultVoucherPrefix,
                        status = "ACTIVE",
                        canEditBills = ownerPerms.canEditBills,
                        canDeleteBills = ownerPerms.canDeleteBills,
                        canGiveDiscount = ownerPerms.canGiveDiscount,
                        canViewGst = ownerPerms.canViewGST,
                        canViewProfit = ownerPerms.canViewProfit,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                _manualOnboardingOverride.value = StartupOnboardingState.READY
                emitMessage("Ledger ready for $cleanName (FY $financialYear).")
            }
        } finally {
            _isOnboardingBusy.value = false
        }
    }

    /**
     * Staff Invite-Code path: redeems 6-char code, persists shop_id/role/permissions, syncs shop data,
     * and transitions directly to READY — Company Setup is NEVER shown.
     */
    fun joinShopWithInviteCode(inviteCode: String, displayName: String) = viewModelScope.launch {
        val cleanCode = inviteCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
        if (cleanCode.length != 6) {
            _onboardingError.value = "Enter a valid 6-character invite code from your Shop Owner."
            return@launch
        }
        if (!supabaseClient.isConfigured) {
            _onboardingError.value = "Cloud multi-user sync is not configured in this build. Set SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets."
            return@launch
        }
        _isOnboardingBusy.value = true
        _onboardingError.value = null
        try {
            val session = authManager.currentSession()
            val token = authManager.getFreshSupabaseAccessToken().orEmpty()
            if (!session.isSignedIn || token.isBlank()) {
                _onboardingError.value = "Sign in with your personal @gmail.com account first."
                return@launch
            }
            val res = supabaseClient.redeemInviteCode(
                accessToken = token,
                inviteCode = cleanCode,
                displayName = displayName.trim().ifBlank { session.displayName.ifBlank { session.email.substringBefore("@") } }
            )
            res.onSuccess { membership ->
                applyResolvedMembership(membership, session)
                prefs.setOfflineLocalModeChosen(false)
                _manualOnboardingOverride.value = StartupOnboardingState.READY
                remoteSyncManager.scheduleBackgroundSync(true)
                remoteSyncManager.onAppForegrounded()
                remoteSyncManager.refreshLiveShopMembersAndPermissions()
                remoteSyncManager.syncNow()
                emitMessage("Joined ${membership.shopName} as ${membership.role.displayLabel} (${membership.voucherPrefix}-).")
            }.onFailure { err ->
                _onboardingError.value = err.message ?: "Invalid or expired invite code."
            }
        } finally {
            _isOnboardingBusy.value = false
        }
    }

    fun generateInviteCode(role: ShopRole, isMultiUse: Boolean) = viewModelScope.launch {
        val current = settings.value
        if (!current.effectiveAccess.canManageStaff) {
            emitMessage("Only Shop Owner can generate staff invite codes.")
            return@launch
        }
        val safeRole = if (role == ShopRole.OWNER) ShopRole.COUNTER_OPERATOR else role
        val code = generate6CharInviteCode()
        val session = authManager.currentSession()
        val invite = ShopInviteEntity(
            id = UUID.randomUUID().toString(),
            shopId = current.effectiveShopId,
            code = code,
            role = safeRole.wireValue,
            isMultiUse = isMultiUse,
            usesCount = 0,
            isActive = true,
            createdByEmail = session.email.ifBlank { "owner@local" },
            createdAt = System.currentTimeMillis()
        )
        repository.upsertShopInviteLocal(invite)

        val token = authManager.getFreshSupabaseAccessToken().orEmpty()
        if (supabaseClient.isConfigured && current.cloudShopId.isNotBlank() && token.isNotBlank()) {
            supabaseClient.createShopInvite(token, invite)
                .onSuccess { emitMessage("Invite code $code published for ${safeRole.displayLabel}.") }
                .onFailure { err -> emitMessage("Code $code saved locally (cloud publish pending: ${err.message}).") }
        } else {
            emitMessage("Invite code $code generated (${safeRole.displayLabel}).")
        }
    }

    fun shareInviteOnWhatsApp(invite: ShopInviteEntity) {
        val shopName = settings.value.shopName.ifBlank { "Our Shop" }
        val roleLabel = ShopRole.fromWire(invite.role).displayLabel
        val modeLabel = if (invite.isMultiUse) "Multi-Use" else "Single-Use"
        val text = buildString {
            appendLine("*$shopName — Staff Access Invite*")
            appendLine("Role: $roleLabel ($modeLabel)")
            appendLine("6-Character Invite Code: *${invite.code}*")
            appendLine()
            appendLine("How to join:")
            appendLine("1. Open Open Rokad / KhataPanna on your phone")
            appendLine("2. Sign in with your personal @gmail.com account")
            appendLine("3. Tap 'Join Shop with Owner's Code' and enter *${invite.code}*")
        }
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildWhatsAppTextIntent("", text)))
    }

    fun deactivateInvite(invite: ShopInviteEntity) = viewModelScope.launch {
        if (!settings.value.effectiveAccess.canManageStaff) {
            emitMessage("Only Shop Owner can deactivate invite codes.")
            return@launch
        }
        repository.deactivateShopInviteLocal(invite.id)
        val token = authManager.getFreshSupabaseAccessToken().orEmpty()
        if (supabaseClient.isConfigured && settings.value.cloudShopId.isNotBlank() && token.isNotBlank()) {
            supabaseClient.deactivateShopInvite(token, invite.id)
        }
        emitMessage("Invite code ${invite.code} deactivated.")
    }

    fun updateMemberPermissions(member: ShopMemberEntity) = viewModelScope.launch {
        if (!settings.value.effectiveAccess.canManageStaff) {
            emitMessage("Only Shop Owner can modify staff permissions.")
            return@launch
        }
        val updated = member.copy(updatedAt = System.currentTimeMillis())
        repository.upsertShopMemberLocal(updated)
        val token = authManager.getFreshSupabaseAccessToken().orEmpty()
        if (supabaseClient.isConfigured && settings.value.cloudShopId.isNotBlank() && token.isNotBlank()) {
            supabaseClient.upsertMemberPermissions(token, updated)
                .onSuccess { emitMessage("Updated permissions for ${member.displayName.ifBlank { member.email }}.") }
                .onFailure { emitMessage("Saved locally; cloud sync error: ${it.message}") }
        } else {
            emitMessage("Permissions updated for ${member.displayName.ifBlank { member.email }}.")
        }
    }

    fun toggleRevokeMember(member: ShopMemberEntity) = viewModelScope.launch {
        if (!settings.value.effectiveAccess.canManageStaff) {
            emitMessage("Only Shop Owner can revoke staff access.")
            return@launch
        }
        if (member.parsedRole == ShopRole.OWNER) {
            emitMessage("Owner account cannot be revoked.")
            return@launch
        }
        val nextStatus = if (member.isActive) "REVOKED" else "ACTIVE"
        val updated = member.copy(status = nextStatus, updatedAt = System.currentTimeMillis())
        repository.upsertShopMemberLocal(updated)
        val token = authManager.getFreshSupabaseAccessToken().orEmpty()
        if (supabaseClient.isConfigured && settings.value.cloudShopId.isNotBlank() && token.isNotBlank()) {
            supabaseClient.upsertMemberPermissions(token, updated)
        }
        val verb = if (nextStatus == "REVOKED") "revoked" else "restored"
        emitMessage("Access $verb for ${member.displayName.ifBlank { member.email }}.")
    }

    fun refreshStaffAndInvites() = viewModelScope.launch {
        remoteSyncManager.refreshLiveShopMembersAndPermissions()
        emitMessage("Staff & invite list refreshed.")
    }

    fun updateDeviceVoucherPrefix(prefix: String) = viewModelScope.launch {
        val clean = prefix.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").take(5)
        if (clean.isBlank()) return@launch
        prefs.setDeviceVoucherPrefix(clean)
        emitMessage("Counter voucher prefix set to $clean-")
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) = viewModelScope.launch {
        val cur = settings.value
        prefs.updateRemoteSyncConfig(
            backendType = cur.remoteBackendType,
            baseUrl = cur.remoteBaseUrl,
            authToken = cur.remoteAuthToken,
            collection = cur.remoteCollection,
            backgroundSyncEnabled = enabled
        )
        remoteSyncManager.scheduleBackgroundSync(enabled && cur.remoteBackendType != RemoteBackendType.NONE)
        emitMessage(if (enabled) "Continuous background sync enabled." else "Background sync paused.")
    }

    fun signOutGoogle(activityContext: Context) = viewModelScope.launch {
        authManager.signOut(activityContext)
        prefs.clearCloudShopMembership()
        remoteSyncManager.onAppBackgrounded()
        _manualOnboardingOverride.value = null
        _onboardingError.value = null
        emitMessage("Signed out. Local offline books remain safe on this device.")
    }

    fun showToastMessage(message: String) {
        emitMessage(message)
    }

    fun triggerRemoteSyncNow() = viewModelScope.launch {
        val res = remoteSyncManager.syncNow()
        res.onSuccess { emitMessage(it.message) }.onFailure { emitMessage(it.message ?: "Sync paused.") }
    }

    private fun generate6CharInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return buildString(6) {
            repeat(6) {
                append(alphabet[random.nextInt(alphabet.length)])
            }
        }
    }

    fun exportOtgPack() = viewModelScope.launch {
        runCatching {
            val uri = backupCryptoService.exportOtgTransferPack(onlyUnsynced = true)
            pdfExportService.buildShareFileIntent(uri, "application/json", "Save / Send OTG Sync Pack")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("OTG export failed: ${it.message}") }
    }

    fun importOtgPack(uri: Uri, autoDeleteTransferred: Boolean) = viewModelScope.launch {
        runCatching { backupCryptoService.importOtgTransferPack(uri, autoDeleteTransferred) }
            .onSuccess { rep ->
                val purgeNote = if (rep.purgedTransferredCount > 0) " (${rep.purgedTransferredCount} transferred queue items pruned)" else ""
                emitMessage("OTG Merge complete: ${rep.mergedCount} records applied$purgeNote.")
            }
            .onFailure { emitMessage("OTG merge failed: ${it.message}") }
    }

    fun performSilentAutoBackupIfEnabled() = viewModelScope.launch {
        if (settings.value.autoBackupOnClose) {
            runCatching { backupCryptoService.performAutoBackupOnClose() }
        }
    }

    fun exportEncryptedJson(passphrase: String) = viewModelScope.launch {
        runCatching {
            val uri = backupCryptoService.exportEncryptedJsonBackup(passphrase)
            pdfExportService.buildShareFileIntent(uri, "application/json", "Export Encrypted Backup")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage(it.message ?: "Encrypted export failed.") }
    }

    fun importEncryptedJson(uri: Uri, passphrase: String) = viewModelScope.launch {
        runCatching { backupCryptoService.importEncryptedJsonBackup(uri, passphrase) }
            .onSuccess { emitMessage("Backup restored: $it records merged.") }
            .onFailure { emitMessage("Restore failed: ${it.message}") }
    }

    fun exportSqliteDb() = viewModelScope.launch {
        runCatching {
            val uri = backupCryptoService.exportSqliteDatabaseFile()
            pdfExportService.buildShareFileIntent(uri, "application/octet-stream", "Export SQLite .db")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("SQLite export failed: ${it.message}") }
    }

    // --- Admin: Multi-Company, Data Freezing, User Roles & Shop Profile ---
    fun createAndSwitchCompany(name: String, gstin: String, phone: String, address: String, upiId: String, openingCash: Double) =
        viewModelScope.launch {
            if (name.isBlank()) return@launch
            repository.createAndSwitchCompany(name, gstin, phone, address, upiId, openingCash)
            emitMessage("Switched to new company: $name")
        }

    fun switchCompany(company: CompanyEntity) = viewModelScope.launch {
        repository.switchCompany(company)
        emitMessage("Active company: ${company.name}")
    }

    fun printBarcodeStickersPdf(
        item: ItemEntity,
        copies: Int,
        showShopName: Boolean,
        showMrp: Boolean,
        showRate: Boolean
    ) = viewModelScope.launch {
        runCatching {
            val uri = pdfExportService.generateBarcodeStickersPdf(
                item = item,
                shopName = settings.value.shopName,
                copies = copies,
                showShopName = showShopName,
                showMrp = showMrp,
                showRate = showRate
            )
            pdfExportService.buildShareFileIntent(uri, "application/pdf", "Print Barcode Stickers (${item.name})")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("Barcode sheet PDF failed: ${it.message}") }
    }

    fun importBankStatementCsv(context: Context, uri: Uri) = viewModelScope.launch {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: error("Unable to read selected CSV file.")
            val parsed = BankStatementReconciler.parseCsv(content)
            require(parsed.isNotEmpty()) { "No valid bank deposit/withdrawal rows found in CSV." }
            val existingRokad = db.rokadDao().getAllEntriesSnapshot(settings.value.activeCompanyId)
            BankStatementReconciler.reconcile(parsed, existingRokad)
        }.onSuccess { reconciled ->
            _bankReconcileRows.value = reconciled
            val summary = BankStatementReconciler.summarize(reconciled)
            emitMessage("Imported ${summary.totalRows} rows: ${summary.matchedCount} matched, ${summary.unmatchedCount} unmatched.")
        }.onFailure { err ->
            emitMessage(err.message ?: "Bank CSV import failed.")
        }
    }

    fun postBankReconcileRow(row: BankStatementRow) = viewModelScope.launch {
        if (row.isMatched) return@launch
        runCatching {
            val narration = buildString {
                append(row.narration.take(80))
                if (row.reference.isNotBlank()) append(" [Ref: ${row.reference.take(20)}]")
            }
            val mode = if (row.narration.contains("UPI", ignoreCase = true)) "UPI" else "BANK"
            repository.postRokadEntry(
                companyId = settings.value.activeCompanyId,
                entryDate = row.dateIso,
                bookType = "ROKAD",
                flowType = row.flowType,
                party = null,
                walkInName = row.narration.take(36),
                amount = row.amount,
                discountOrExpense = 0.0,
                paymentMode = mode,
                narration = narration
            )
        }.onSuccess {
            _bankReconcileRows.update { list ->
                list.map { if (it.id == row.id) it.copy(isPosted = true) else it }
            }
            emitMessage("Posted ${row.flowType} ${Formatters.formatInr(row.amount)} to Rokad.")
        }.onFailure { err ->
            emitMessage(err.message ?: "Unable to post bank entry.")
        }
    }

    fun postAllUnmatchedBankRows() = viewModelScope.launch {
        val pending = _bankReconcileRows.value.filter { !it.isMatched }
        if (pending.isEmpty()) return@launch
        var postedCount = 0
        for (row in pending) {
            val ok = runCatching {
                val narration = buildString {
                    append(row.narration.take(80))
                    if (row.reference.isNotBlank()) append(" [Ref: ${row.reference.take(20)}]")
                }
                val mode = if (row.narration.contains("UPI", ignoreCase = true)) "UPI" else "BANK"
                repository.postRokadEntry(
                    companyId = settings.value.activeCompanyId,
                    entryDate = row.dateIso,
                    bookType = "ROKAD",
                    flowType = row.flowType,
                    party = null,
                    walkInName = row.narration.take(36),
                    amount = row.amount,
                    discountOrExpense = 0.0,
                    paymentMode = mode,
                    narration = narration
                )
            }.isSuccess
            if (ok) {
                postedCount++
                _bankReconcileRows.update { list ->
                    list.map { if (it.id == row.id) it.copy(isPosted = true) else it }
                }
            }
        }
        emitMessage("Posted $postedCount unmatched bank entries into Rokad.")
    }

    fun clearBankReconcileRows() {
        _bankReconcileRows.value = emptyList()
    }

    // --- GSTR-2B ITC Reconciliation ---
    fun importGstr2bFile(context: Context, uri: Uri) = viewModelScope.launch {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: error("Unable to read selected GSTR-2B file.")
            Gstr2bReconciler.parseAndReconcile(content, invoices.value)
        }.onSuccess { (rows, summary) ->
            _gstr2bRows.value = rows
            _gstr2bSummary.value = summary
            emitMessage("GSTR-2B reconciled: ${summary.matchedCount} matched, ${summary.mismatchCount} mismatch, ${summary.missingInBooksCount} missing.")
        }.onFailure { err ->
            emitMessage("GSTR-2B import failed: ${err.message}")
        }
    }

    fun clearGstr2bReconcile() {
        _gstr2bRows.value = emptyList()
        _gstr2bSummary.value = null
    }

    // --- Staff Hajri & Salary Sheet ---
    fun saveStaffPayroll(
        existingId: String?,
        staffName: String,
        designation: String,
        wageType: String,
        baseRate: Double,
        daysOrHoursWorked: Double,
        overtimeAmount: Double,
        advanceDeducted: Double,
        monthIso: String,
        remarks: String
    ) = viewModelScope.launch {
        if (staffName.isBlank()) {
            emitMessage("Staff name is required.")
            return@launch
        }
        runCatching {
            repository.upsertStaffPayroll(
                companyId = settings.value.activeCompanyId,
                existingId = existingId,
                staffName = staffName,
                designation = designation,
                wageType = wageType,
                baseRate = baseRate,
                daysOrHoursWorked = daysOrHoursWorked,
                overtimeAmount = overtimeAmount,
                advanceDeducted = advanceDeducted,
                monthIso = monthIso,
                remarks = remarks
            )
        }.onSuccess { saved ->
            emitMessage("Salary sheet saved for ${saved.staffName} (${Formatters.formatInr(saved.netPayable)}).")
        }.onFailure { err ->
            emitMessage(err.message ?: "Unable to save payroll entry.")
        }
    }

    fun postStaffPayrollToRokad(entry: StaffPayrollEntity, paymentMode: String) = viewModelScope.launch {
        runCatching {
            repository.postStaffPayrollToRokad(entry, paymentMode)
        }.onSuccess {
            emitMessage("Posted ${entry.staffName} salary ${Formatters.formatInr(entry.netPayable)} ($paymentMode) to Rokad Panna.")
        }.onFailure { err ->
            emitMessage(err.message ?: "Unable to post salary to Rokad.")
        }
    }

    fun deleteStaffPayroll(entry: StaffPayrollEntity) = viewModelScope.launch {
        repository.deleteStaffPayroll(entry.id)
        emitMessage("Removed salary entry for ${entry.staffName}.")
    }

    fun setShopRole(role: ShopRole) = viewModelScope.launch {
        prefs.setShopRoleLocal(role)
        if (role == ShopRole.COUNTER_OPERATOR && (_quickBillState.value.voucherType == "PURCHASE" || _quickBillState.value.voucherType == "PURCHASE_ORDER")) {
            _quickBillState.update { it.copy(voucherType = "SALE") }
        }
        emitMessage("Active permission role: ${role.displayLabel} (${role.defaultVoucherPrefix}-)")
    }

    fun setFrozenBeforeDate(dateIso: String) = viewModelScope.launch {
        if (!settings.value.effectiveAccess.canModifyAdminSettings) {
            emitMessage("Only Owner role can modify Data Freezing.")
            return@launch
        }
        prefs.setFrozenBeforeDate(dateIso)
        emitMessage(if (dateIso.isBlank()) "Data Freeze unlocked." else "Books frozen on/before $dateIso.")
    }

    fun setAutoBackupOnClose(enabled: Boolean) = viewModelScope.launch {
        prefs.setAutoBackupOnClose(enabled)
    }

    fun updateShopProfile(name: String, phone: String, gstin: String, address: String, upi: String, openingCash: Double) =
        viewModelScope.launch {
            prefs.updateShopProfile(name, phone, gstin, address, upi, openingCash)
            emitMessage("Shop & UPI profile updated.")
        }

    private fun emitMessage(message: String) { _events.tryEmit(RokadUiEvent.ShowMessage(message)) }

    override fun onCleared() {
        lanSyncEngine.stopPeerDiscovery()
        lanSyncEngine.stopHostServer()
        super.onCleared()
    }
}
