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
import com.example.data.service.AutoBackupStatus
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
import com.example.domain.util.FootwearUtils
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
import com.example.ui.theme.localizedPaymentMode
import com.example.ui.theme.localizedPrintFormatLabel
import com.example.ui.theme.localizedRole
import com.example.ui.theme.localizedVoucherType
import com.example.ui.theme.t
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

    val selectedPartyRates: StateFlow<List<PartyItemRateEntity>> = _selectedPartyId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observePartyRates(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val caReportSummary: StateFlow<CaReportSummary> = activeCompanyIdFlow
        .flatMapLatest { coId ->
            combine(
                repository.observeInvoices(coId),
                repository.observeJournals(coId),
                repository.observeItems(coId),
                settings.map { it.language }.distinctUntilChanged()
            ) { invList, journals, itemList, lang ->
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
                        gstLabel = t(lang, "Intra-State (CGST+SGST)", "राज्य के भीतर (सीजीएसटी+एसजीएसटी)"),
                        salesTaxable = round2(sales.filter { !it.isInterstate }.sumOf { it.subtotal - it.discountAmount }),
                        purchaseTaxable = round2(purchases.filter { !it.isInterstate }.sumOf { it.subtotal - it.discountAmount })
                    ),
                    TaxSlabSummary(
                        gstLabel = t(lang, "Inter-State (IGST)", "अंतर-राज्य (आईजीएसटी)"),
                        salesTaxable = round2(sales.filter { it.isInterstate }.sumOf { it.subtotal - it.discountAmount }),
                        purchaseTaxable = round2(purchases.filter { it.isInterstate }.sumOf { it.subtotal - it.discountAmount })
                    ),
                    TaxSlabSummary(
                        gstLabel = t(lang, "RCM Vouchers", "आरसीएम वाउचर"),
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

    private val _autoBackupStatus = MutableStateFlow(AutoBackupStatus())
    val autoBackupStatus: StateFlow<AutoBackupStatus> = _autoBackupStatus.asStateFlow()

    init {
        viewModelScope.launch { repository.ensureDefaultCompanyExists() }
        viewModelScope.launch {
            runCatching { backupCryptoService.getAutoBackupStatus() }
                .onSuccess { _autoBackupStatus.value = it }
        }
    }

    // --- Language, Accounting Mode & Date Navigation ---
    fun setLanguage(language: AppLanguage) = viewModelScope.launch { prefs.setLanguage(language) }
    fun setAccountingMode(mode: AccountingMode) = viewModelScope.launch {
        prefs.setAccountingMode(mode)
        emitLoc("Switched to ${mode.labelEn}", "${mode.labelHi} चुना गया")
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
        val lang = settings.value.language
        if (access.isRevoked) {
            emitLoc(
                "Your shop access has been revoked by the Owner.",
                "मालिक द्वारा आपकी दुकान की अनुमति निरस्त कर दी गई है।"
            )
            return@launch
        }
        if (editingEntryId != null && !access.canEditPostedBills) {
            emitLoc(
                "Editing posted entries is locked for ${localizedRole(access.role, AppLanguage.EN)} role.",
                "${localizedRole(access.role, AppLanguage.HI)} भूमिका के लिए दर्ज प्रविष्टि बदलना बंद है।"
            )
            return@launch
        }
        if (amount <= 0.0) {
            emitLoc(
                "Enter a valid amount greater than ₹0.",
                "कृपया ₹0 से अधिक सही राशि दर्ज करें।"
            )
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
            val sideEn = if (flowType == "JAMA") "Jama" else "Naam"
            val sideHi = if (flowType == "JAMA") "जमा" else "नाम"
            val actionEn = if (editingEntryId != null) "updated" else "saved"
            val actionHi = if (editingEntryId != null) "अद्यतन हुआ" else "सहेजा गया"
            emitMessage(
                t(
                    lang,
                    "$sideEn ${Formatters.formatInr(amount)} $actionEn.",
                    "$sideHi ${Formatters.formatInr(amount)} $actionHi।"
                )
            )
        }.onFailure { err ->
            emitMessage(err.message ?: loc("Unable to save entry.", "प्रविष्टि सहेजी नहीं जा सकी।"))
        }
    }

    fun deleteRokadEntry(entryId: String) = viewModelScope.launch {
        val access = settings.value.effectiveAccess
        if (!access.canDeletePostedBills) {
            emitLoc(
                "Deleting posted entries is locked for ${localizedRole(access.role, AppLanguage.EN)} role.",
                "${localizedRole(access.role, AppLanguage.HI)} भूमिका के लिए दर्ज प्रविष्टि हटाना बंद है।"
            )
            return@launch
        }
        runCatching { repository.deleteRokadEntry(entryId) }
            .onSuccess {
                emitLoc(
                    "Entry deleted and ledger balances adjusted.",
                    "प्रविष्टि हटाई गई और खाता शेष समायोजित हुआ।"
                )
            }
            .onFailure { emitMessage(it.message ?: loc("Delete blocked.", "हटाना अवरुद्ध है।")) }
    }

    fun swapRokadEntryFlow(entry: RokadEntryEntity) = viewModelScope.launch {
        val access = settings.value.effectiveAccess
        if (!access.canEditPostedBills) {
            emitLoc(
                "Swapping entries is locked for ${localizedRole(access.role, AppLanguage.EN)} role.",
                "${localizedRole(access.role, AppLanguage.HI)} भूमिका के लिए पक्ष बदलना बंद है।"
            )
            return@launch
        }
        runCatching { repository.swapRokadEntryFlow(entry.id) }
            .onSuccess { updated ->
                val sideEn = if (updated.flowType == "JAMA") "Jama (In)" else "Naam (Out)"
                val sideHi = if (updated.flowType == "JAMA") "जमा (आवक)" else "नाम (जावक)"
                emitLoc(
                    "Swapped ${updated.partyName} to $sideEn.",
                    "${updated.partyName} को $sideHi में बदला गया।"
                )
            }
            .onFailure { emitMessage(it.message ?: loc("Unable to swap entry side.", "प्रविष्टि का पक्ष नहीं बदला जा सका।")) }
    }

    fun bulkTransferRokadDate(targetDateIso: String) = viewModelScope.launch {
        val access = settings.value.effectiveAccess
        if (!access.canEditPostedBills) {
            emitLoc(
                "Transferring Rokad dates is locked for ${localizedRole(access.role, AppLanguage.EN)} role.",
                "${localizedRole(access.role, AppLanguage.HI)} भूमिका के लिए तिथि स्थानांतरण बंद है।"
            )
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
                val dateLabel = Formatters.formatDisplayDate(targetDateIso.trim())
                emitLoc(
                    "Transferred $count entry(s) to $dateLabel.",
                    "$count प्रविष्टियाँ $dateLabel को स्थानांतरित हुईं।"
                )
            } else {
                emitLoc("No entries to transfer on this date.", "इस तिथि पर स्थानांतरित करने के लिए कोई प्रविष्टि नहीं है।")
            }
        }.onFailure { err ->
            emitMessage(err.message ?: loc("Unable to transfer date entries.", "तिथि प्रविष्टियाँ स्थानांतरित नहीं हो सकीं।"))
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
            emitLoc("Uchanti settled for ${advance.partyName}.", "${advance.partyName} की उचंती निपट गई।")
        }.onFailure { err ->
            emitMessage(err.message ?: loc("Unable to settle Uchanti.", "उचंती निपटाई नहीं जा सकी।"))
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
            emitLoc("Party name is required.", "पार्टी का नाम आवश्यक है।")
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
        emitLoc("New party created: ${created.name}", "नया खाता बनाया गया: ${created.name}")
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
        gstRateAboveThreshold: Double = 0.0,
        brand: String = "",
        articleNo: String = "",
        color: String = "",
        footwearGroup: String = "",
        sizeStockJson: String = "",
        pairsPerCarton: Int = 12
    ) = viewModelScope.launch {
        if (name.isBlank()) {
            emitLoc("Item name is required.", "वस्तु का नाम आवश्यक है।")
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
            gstSlabThreshold = gstSlabThreshold, gstRateAboveThreshold = gstRateAboveThreshold,
            brand = brand, articleNo = articleNo, color = color,
            footwearGroup = footwearGroup, sizeStockJson = sizeStockJson, pairsPerCarton = pairsPerCarton
        )
        addItemToBill(created)
        emitLoc("New item added to bill: ${created.name}", "बिल में नया माल जोड़ा गया: ${created.name}")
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
            emitLoc("Maximum 5 hold bill tabs active.", "अधिकतम 5 होल्ड बिल टैब ही सक्रिय रह सकते हैं।")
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
            emitLoc(
                "Purchase mode is restricted for ${localizedRole(settings.value.shopRole, AppLanguage.EN)} role.",
                "${localizedRole(settings.value.shopRole, AppLanguage.HI)} भूमिका के लिए खरीद मोड प्रतिबंधित है।"
            )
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
        emitLoc("Physical bill scanned & attached to voucher.", "कागज़ी बिल स्कैन होकर वाउचर से जुड़ गया।")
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

    fun addItemToBill(item: ItemEntity, usePrimaryUnit: Boolean = false, preselectedSize: String = "") {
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
        val sizeStockMap = FootwearUtils.parseSizeStock(item.sizeStockJson)
        val resolvedSize = when {
            preselectedSize.isNotBlank() -> preselectedSize.trim()
            sizeStockMap.isNotEmpty() -> sizeStockMap.entries.firstOrNull { it.value > 0 }?.key
                ?: sizeStockMap.keys.firstOrNull().orEmpty()
            else -> ""
        }

        // In 1-Enter Fast Billing mode, repeated scans/adds of the same item & size bump Qty by +1 cleanly
        if (stateNow.isFastBillingMode) {
            val existing = stateNow.lines.lastOrNull {
                it.itemId == item.id &&
                    !it.isReturnLine &&
                    it.isPrimaryUnit == initialPrimary &&
                    it.selectedSize == resolvedSize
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
            godownName = stateNow.selectedGodown,
            brand = item.brand,
            articleNo = item.articleNo,
            color = item.color,
            selectedSize = resolvedSize,
            sizeStockJson = item.sizeStockJson,
            pairsPerCarton = item.pairsPerCarton
        )
        _quickBillState.update { state -> state.copy(lines = state.lines + draft) }
        persistActiveHoldCart()
    }

    fun addLooseItemToBill(
        name: String,
        unitName: String,
        talpatiExpr: String,
        rate: Double,
        gstPercent: Double
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            emitLoc("Enter loose item description.", "खुले सामान का नाम दर्ज करें।")
            return
        }
        val cleanUnit = unitName.trim().ifBlank { "Pcs" }
        val cleanExpr = talpatiExpr.trim().ifBlank { "1" }
        val parsed = TalpatiParser.parse(cleanExpr)
        val qty = if (parsed.isValid && parsed.totalQty > 0.0) parsed.totalQty else 1.0
        val pcs = if (parsed.isValid) parsed.pieceCount else 1
        val stateNow = _quickBillState.value
        val draft = BillLineDraft(
            id = UUID.randomUUID().toString(),
            itemId = "loose-${UUID.randomUUID()}",
            itemName = cleanName,
            hsnCode = "",
            talpatiExpression = cleanExpr,
            pieceCount = pcs,
            computedQty = qty,
            primaryUnit = cleanUnit,
            secondaryUnit = cleanUnit,
            conversionFactor = 1.0,
            isPrimaryUnit = false,
            rate = round2(rate.coerceAtLeast(0.0)),
            gstRatePercent = gstPercent.coerceAtLeast(0.0),
            isTaxInclusive = stateNow.isTaxInclusive,
            isServiceItem = true, // Ad-hoc loose items bypass catalog stock deduction
            markaRemarks = if (cleanExpr.contains("+") || cleanExpr.contains("*")) cleanExpr else "",
            godownName = stateNow.selectedGodown
        )
        _quickBillState.update { state -> state.copy(lines = state.lines + draft) }
        persistActiveHoldCart()
    }

    fun submitQuickBarcodeOrSku(query: String) = viewModelScope.launch {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@launch
        val (baseCode, scannedSize) = FootwearUtils.parseBarcodeWithSize(trimmed)
        val byBarcode = repository.findItemByBarcode(settings.value.activeCompanyId, trimmed)
            ?: if (scannedSize != null) repository.findItemByBarcode(settings.value.activeCompanyId, baseCode) else null
        val activeCatalog = items.value.filter { !it.isDeadStock }
        val matched = byBarcode
            ?: activeCatalog.firstOrNull { it.barcode.equals(trimmed, ignoreCase = true) }
            ?: activeCatalog.firstOrNull { it.articleNo.isNotBlank() && it.articleNo.equals(baseCode, ignoreCase = true) }
            ?: activeCatalog.firstOrNull { it.articleNo.isNotBlank() && it.articleNo.equals(trimmed, ignoreCase = true) }
            ?: activeCatalog.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
            ?: activeCatalog.firstOrNull {
                it.name.contains(trimmed, ignoreCase = true) ||
                    it.articleNo.contains(trimmed, ignoreCase = true) ||
                    it.brand.contains(trimmed, ignoreCase = true) ||
                    it.hsnCode.equals(trimmed, ignoreCase = true)
            }
        if (matched != null) {
            addItemToBill(matched, preselectedSize = scannedSize.orEmpty())
            val sizeTag = if (!scannedSize.isNullOrBlank()) " (UK $scannedSize)" else ""
            emitLoc("Fast added: ${matched.name}$sizeTag", "त्वरित जोड़ा गया: ${matched.name}$sizeTag")
        } else {
            emitLoc(
                "No item matched \"$trimmed\". Add it via + Item.",
                "\"$trimmed\" से कोई वस्तु नहीं मिली। + वस्तु से जोड़ें।"
            )
        }
    }

    fun onBarcodeScanned(barcode: String) = viewModelScope.launch {
        val (baseCode, scannedSize) = FootwearUtils.parseBarcodeWithSize(barcode)
        val item = repository.findItemByBarcode(settings.value.activeCompanyId, barcode)
            ?: items.value.firstOrNull {
                !it.isDeadStock && (
                    (it.articleNo.isNotBlank() && it.articleNo.equals(baseCode, ignoreCase = true)) ||
                        it.barcode.equals(baseCode, ignoreCase = true)
                    )
            }
        if (item != null) {
            addItemToBill(item, preselectedSize = scannedSize.orEmpty())
            val sizeTag = if (!scannedSize.isNullOrBlank()) " · UK $scannedSize" else ""
            emitLoc("Added ${item.name}$sizeTag via barcode $barcode", "बारकोड $barcode से ${item.name}$sizeTag जोड़ा गया")
        } else {
            emitLoc(
                "No item found for barcode $barcode. Add it in More > Stock.",
                "बारकोड $barcode के लिए कोई वस्तु नहीं मिली। अधिक > स्टॉक में जोड़ें।"
            )
        }
    }

    fun updateBillLineSize(lineId: String, size: String) {
        _quickBillState.update { state ->
            state.copy(lines = state.lines.map { if (it.id == lineId) it.copy(selectedSize = size.trim()) else it })
        }
        persistActiveHoldCart()
    }

    fun applyPurchaseSizeDistribution(lineId: String, sizeMap: Map<String, Int>) {
        val cleaned = sizeMap.filterValues { it > 0 }
        val totalPairs = FootwearUtils.totalPairs(cleaned)
        if (totalPairs <= 0) return
        val encoded = FootwearUtils.encodeSizeStock(cleaned)
        val summary = FootwearUtils.formatSizeSummary(cleaned)
        val catalog = items.value.associateBy { it.id }
        _quickBillState.update { state ->
            state.copy(
                lines = state.lines.map { line ->
                    if (line.id != lineId) return@map line
                    val cat = catalog[line.itemId]
                    val pairRate = when {
                        !line.isPrimaryUnit -> line.rate
                        cat != null && cat.purchaseRateSecondary > 0.0 -> cat.purchaseRateSecondary
                        line.conversionFactor > 1.0 -> round2(line.rate / line.conversionFactor)
                        else -> line.rate
                    }
                    line.copy(
                        isPrimaryUnit = false,
                        rate = pairRate,
                        talpatiExpression = totalPairs.toString(),
                        pieceCount = totalPairs,
                        computedQty = totalPairs.toDouble(),
                        selectedSize = "",
                        sizeBreakdownJson = encoded,
                        markaRemarks = "Set: $summary"
                    )
                }
            )
        }
        persistActiveHoldCart()
    }

    fun applyFootwearSizeExchange(lineId: String, returnSize: String, replacementSize: String) {
        val cleanRet = returnSize.trim()
        val cleanRep = replacementSize.trim()
        if (cleanRet.isBlank() || cleanRep.isBlank()) return
        val stateNow = _quickBillState.value
        val sourceLine = stateNow.lines.firstOrNull { it.id == lineId } ?: return
        val returnLine = sourceLine.copy(
            isPrimaryUnit = false,
            talpatiExpression = "1",
            pieceCount = 1,
            computedQty = 1.0,
            isReturnLine = true,
            selectedSize = cleanRet,
            sizeBreakdownJson = "",
            markaRemarks = "Exchange Return UK $cleanRet"
        )
        val replacementLine = sourceLine.copy(
            id = UUID.randomUUID().toString(),
            isPrimaryUnit = false,
            talpatiExpression = "1",
            pieceCount = 1,
            computedQty = 1.0,
            isReturnLine = false,
            selectedSize = cleanRep,
            sizeBreakdownJson = "",
            markaRemarks = "Exchange Issue UK $cleanRep"
        )
        val updatedLines = buildList {
            stateNow.lines.forEach { line ->
                if (line.id == lineId) {
                    add(returnLine)
                    add(replacementLine)
                } else {
                    add(line)
                }
            }
        }
        _quickBillState.update { it.copy(lines = updatedLines) }
        persistActiveHoldCart()
        emitLoc(
            "Size Exchange ready: Return UK $cleanRet (-1) → Issue UK $cleanRep (+1)",
            "साइज अदला-बदली तैयार: वापसी UK $cleanRet (-1) → नया UK $cleanRep (+1)"
        )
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

    fun updateBillLineGodown(lineId: String, godownName: String) {
        val clean = godownName.trim().ifBlank { "Main Shop" }
        _quickBillState.update { state ->
            state.copy(lines = state.lines.map { if (it.id == lineId) it.copy(godownName = clean) else it })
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
            emitLoc("Add at least one item with a valid quantity.", "कृपया मान्य मात्रा के साथ कम से कम एक वस्तु जोड़ें।")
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
            emitLoc(
                "${created.first.invoiceNumber} saved (${Formatters.formatInr(created.first.grandTotal)})",
                "${created.first.invoiceNumber} सहेजा गया (${Formatters.formatInr(created.first.grandTotal)})"
            )
            if (shareViaWhatsAppImmediately) {
                shareInvoiceWhatsApp(created.first, created.second)
            }
        }.onFailure { err ->
            emitMessage(err.message ?: loc("Unable to save voucher.", "वाउचर सहेजा नहीं जा सका।"))
        }
    }

    fun convertVoucherToGstBill(invoice: InvoiceEntity) = viewModelScope.launch {
        runCatching {
            repository.convertVoucherToGstSaleBill(invoice.id)
        }.onSuccess { converted ->
            _quickBillState.update { it.copy(lastGeneratedBill = converted) }
            emitLoc(
                "Converted ${invoice.invoiceNumber} → GST Bill ${converted.first.invoiceNumber}",
                "${invoice.invoiceNumber} → जीएसटी बिल ${converted.first.invoiceNumber} में बदला गया"
            )
        }.onFailure { err ->
            emitMessage(err.message ?: loc("Unable to convert voucher.", "वाउचर परिवर्तित नहीं हो सका।"))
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
                mrp = cat?.mrp ?: 0.0,
                brand = cat?.brand.orEmpty(),
                articleNo = cat?.articleNo.orEmpty(),
                color = cat?.color.orEmpty(),
                selectedSize = line.selectedSize,
                sizeStockJson = cat?.sizeStockJson.orEmpty(),
                sizeBreakdownJson = line.sizeBreakdownJson,
                pairsPerCarton = cat?.pairsPerCarton ?: 12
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
            if (convertPurchaseToSale) {
                loc(
                    "Copied ${invoice.invoiceNumber} items into new Sale Bill.",
                    "${invoice.invoiceNumber} की वस्तुएँ नए बिक्री बिल में कॉपी हुईं।"
                )
            } else {
                loc(
                    "Cloned ${invoice.invoiceNumber} into active bill editor.",
                    "${invoice.invoiceNumber} सक्रिय बिल में कॉपी हुआ।"
                )
            }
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
            emitLoc("Party name is required.", "पार्टी का नाम आवश्यक है।")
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
        emitMessage(
            if (existingId != null) loc("Updated $name.", "$name अद्यतन हुआ।")
            else loc("Party $name saved.", "पार्टी $name सहेजी गई।")
        )
    }

    fun clearPartyAccount(party: PartyEntity, mode: String = "CASH") = viewModelScope.launch {
        runCatching { repository.clearPartyAccount(settings.value.activeCompanyId, party, mode) }
            .onSuccess {
                emitLoc("${party.name} account settled to ₹0.00.", "${party.name} का खाता ₹0.00 पर चुकता हुआ।")
            }
            .onFailure { emitMessage(it.message ?: loc("Could not settle account.", "खाता चुकता नहीं हो सका।")) }
    }

    fun sendTakadaWhatsAppReminder(party: PartyEntity) {
        val shop = settings.value
        val lang = shop.language
        val amount = party.currentBalance.coerceAtLeast(0.0)
        val upiLink = Formatters.buildUpiPaymentUri(shop.shopUpiId, shop.shopName, amount, "Khata ${party.name.take(18)}")
        val partyTitle = party.nickname.ifBlank { party.name }
        val msg = buildString {
            if (lang == AppLanguage.HI) {
                appendLine("नमस्ते $partyTitle जी,")
                appendLine("${shop.shopName} की ओर से तकादा स्मरण:")
                appendLine("बकाया राशि: ${Formatters.formatInr(amount)}")
                if (upiLink.isNotBlank()) {
                    appendLine("यूपीआई द्वारा भुगतान करें: ${shop.shopUpiId}")
                    appendLine(upiLink)
                }
                append("धन्यवाद!")
            } else {
                appendLine("Hello $partyTitle,")
                appendLine("Payment reminder from ${shop.shopName}:")
                appendLine("Pending Balance: ${Formatters.formatInr(amount)}")
                if (upiLink.isNotBlank()) {
                    appendLine("Pay via UPI: ${shop.shopUpiId}")
                    appendLine(upiLink)
                }
                append("Thank you!")
            }
        }
        val chooser = loc("Send WhatsApp", "व्हाट्सएप भेजें")
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildWhatsAppTextIntent(party.phone, msg, chooser)))
    }

    fun sendFardiWhatsAppReminder(summary: PartyFardiSummary, includeByaj: Boolean) {
        val msg = pdfExportService.buildTakadaWhatsAppReminderWithByaj(summary, settings.value, includeByaj)
        val chooser = loc("Send WhatsApp", "व्हाट्सएप भेजें")
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildWhatsAppTextIntent(summary.party.phone, msg, chooser)))
    }

    fun shareTakadaFardiWhatsApp(
        routeLabel: String,
        summaries: List<PartyFardiSummary>,
        kpis: TakadaFardiKpis,
        includeByaj: Boolean
    ) {
        if (summaries.isEmpty()) {
            emitLoc("No receivable parties to share in Takada Fardi.", "तकादा फर्दी में साझा करने के लिए कोई लेना पार्टी नहीं है।")
            return
        }
        val text = pdfExportService.buildTakadaFardiSummaryText(summaries, kpis, settings.value, routeLabel, includeByaj)
        val chooser = loc("Send WhatsApp", "व्हाट्सएप भेजें")
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildWhatsAppTextIntent("", text, chooser)))
    }

    fun printTakadaFardiPdf(
        routeLabel: String,
        summaries: List<PartyFardiSummary>,
        kpis: TakadaFardiKpis,
        includeByaj: Boolean
    ) = viewModelScope.launch {
        if (summaries.isEmpty()) {
            emitLoc("No receivable parties to print.", "प्रिंट करने के लिए कोई लेना पार्टी नहीं है।")
            return@launch
        }
        runCatching {
            val uri = pdfExportService.generateTakadaFardiPrintPdf(summaries, kpis, settings.value, routeLabel, includeByaj)
            pdfExportService.buildShareFileIntent(
                uri,
                "application/pdf",
                loc("Print / Share Takada Fardi", "तकादा फर्दी प्रिंट / साझा करें")
            )
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("Print Fardi failed: ${it.message}", "फर्दी प्रिंट विफल: ${it.message}") }
    }

    fun postByajDebit(summary: PartyFardiSummary, narration: String) = viewModelScope.launch {
        val access = settings.value.effectiveAccess
        if (!access.canPostByaj) {
            emitLoc(
                "Posting interest is restricted to Owner and Accountant roles.",
                "ब्याज दर्ज करना केवल मालिक और मुनीम भूमिका के लिए उपलब्ध है।"
            )
            return@launch
        }
        if (summary.calculatedByaj <= 0.01) {
            emitLoc(
                "No overdue interest to post for ${summary.party.name}.",
                "${summary.party.name} के लिए दर्ज करने हेतु कोई बकाया ब्याज नहीं है।"
            )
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
            emitLoc(
                "Posted interest ${Formatters.formatInr(summary.calculatedByaj)} to ${summary.party.name} & queued for sync.",
                "${summary.party.name} के खाते में ${Formatters.formatInr(summary.calculatedByaj)} ब्याज दर्ज हुआ व सिंक कतार में लगा।"
            )
        }.onFailure { err ->
            emitMessage(err.message ?: loc("Unable to post interest voucher.", "ब्याज वाउचर दर्ज नहीं हो सका।"))
        }
    }

    fun sharePartyLedgerPdf(party: PartyEntity) = viewModelScope.launch {
        runCatching {
            val uri = pdfExportService.generatePartyLedgerPdf(party, selectedPartyLedger.value, settings.value)
            pdfExportService.buildShareFileIntent(
                uri,
                "application/pdf",
                loc("Share Party Ledger PDF", "पार्टी खाता पीडीएफ साझा करें")
            )
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("PDF error: ${it.message}", "पीडीएफ त्रुटि: ${it.message}") }
    }

    fun addReminderTodo(title: String, partyName: String, amount: Double, dueDateIso: String, kind: String) =
        viewModelScope.launch {
            if (title.isBlank()) return@launch
            repository.addReminderTodo(settings.value.activeCompanyId, title, partyName, amount, dueDateIso, kind)
            emitLoc("Saved to reminders.", "स्मरण सूची में सहेजा गया।")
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
        gstSlabThreshold: Double = 0.0, gstRateAboveThreshold: Double = 0.0,
        existingId: String? = null,
        brand: String = "", articleNo: String = "", color: String = "",
        footwearGroup: String = "", sizeStockJson: String = "", pairsPerCarton: Int = 12
    ) = viewModelScope.launch {
        if (name.isBlank()) {
            emitLoc("Item name is required.", "वस्तु का नाम आवश्यक है।")
            return@launch
        }
        repository.upsertItem(
            companyId = settings.value.activeCompanyId,
            existingId = existingId,
            name = name, hindiName = hindiName, barcode = barcode, hsnCode = hsnCode,
            primaryUnit = primaryUnit, secondaryUnit = secondaryUnit, conversionFactor = conversionFactor,
            saleRatePrimary = saleRatePrimary, saleRateSecondary = saleRateSecondary,
            purchaseRateSecondary = purchaseRateSecondary, gstRatePercent = gstRatePercent,
            stockInSecondaryUnits = stockInSecondaryUnits, lowStockThreshold = lowStockThreshold,
            godownName = godownName, isTaxInclusive = isTaxInclusive,
            wholesaleRate = wholesaleRate, mrp = mrp,
            trackSerials = trackSerials, isServiceItem = isServiceItem, isFixedAsset = isFixedAsset,
            gstSlabThreshold = gstSlabThreshold, gstRateAboveThreshold = gstRateAboveThreshold,
            brand = brand, articleNo = articleNo, color = color,
            footwearGroup = footwearGroup, sizeStockJson = sizeStockJson, pairsPerCarton = pairsPerCarton
        )
        emitLoc(
            if (existingId != null) "Updated item $name." else "Item $name added to stock.",
            if (existingId != null) "वस्तु $name अपडेट हुई।" else "वस्तु $name स्टॉक में जोड़ी गई।"
        )
    }

    fun toggleItemDeadStock(item: ItemEntity) = viewModelScope.launch {
        repository.toggleDeadStock(item.id, !item.isDeadStock)
        emitMessage(
            if (!item.isDeadStock) {
                loc("${item.name} marked dead/unseasonable.", "${item.name} को मृत स्टॉक चिह्नित किया गया।")
            } else {
                loc("${item.name} restored to active stock.", "${item.name} सक्रिय स्टॉक में बहाल हुआ।")
            }
        )
    }

    fun transferGodown(item: ItemEntity, fromGodown: String, toGodown: String, qty: Double) = viewModelScope.launch {
        runCatching { repository.transferGodownStock(settings.value.activeCompanyId, item, fromGodown, toGodown, qty) }
            .onSuccess {
                emitLoc(
                    "Transferred ${Formatters.formatQty(qty)} ${item.secondaryUnit} to $toGodown.",
                    "${Formatters.formatQty(qty)} ${item.secondaryUnit} को $toGodown में स्थानांतरित किया गया।"
                )
            }
            .onFailure { emitMessage(it.message ?: loc("Transfer failed.", "स्थानांतरण विफल रहा।")) }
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
        emitLoc(
            "BOM Production posted: +${Formatters.formatQty(finishedQty)} ${finishedItem.name}",
            "उत्पादन दर्ज हुआ: +${Formatters.formatQty(finishedQty)} ${finishedItem.name}"
        )
    }

    fun bulkUpdateGstAndRates(newGstPercent: Double, rateChangePercent: Double) = viewModelScope.launch {
        repository.bulkUpdateGstAndRates(settings.value.activeCompanyId, newGstPercent, rateChangePercent)
        emitLoc(
            "Updated GST to ${Formatters.formatQty(newGstPercent)}% & rates by ${Formatters.formatQty(rateChangePercent)}%.",
            "जीएसटी ${Formatters.formatQty(newGstPercent)}% व भाव ${Formatters.formatQty(rateChangePercent)}% अद्यतन हुए।"
        )
    }

    // --- Invoice Sharing (PDF, WhatsApp, SMS, Email, Thermal Print) ---
    private fun buildPlainBillText(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>): String {
        val shop = settings.value
        val lang = shop.language
        val due = (invoice.grandTotal - invoice.paidAmount).coerceAtLeast(0.0)
        val upiLink = Formatters.buildUpiPaymentUri(
            shop.shopUpiId, shop.shopName, if (due > 0.0) due else invoice.grandTotal, "Bill ${invoice.invoiceNumber}"
        )
        val voucherLabel = localizedVoucherType(invoice.voucherType, lang)
        return buildString {
            appendLine("*${shop.shopName}*")
            appendLine("$voucherLabel ${invoice.invoiceNumber} | ${Formatters.formatDisplayDate(invoice.invoiceDate)}")
            appendLine("${t(lang, "Party", "पार्टी")}: ${invoice.partyName}")
            lines.forEach {
                appendLine("- ${it.itemName}: ${Formatters.formatQty(it.computedQty)} ${it.unitName} = ${Formatters.formatInr(it.lineTotal)}")
            }
            appendLine(
                "${t(lang, "Grand Total", "कुल राशि")}: ${Formatters.formatInr(invoice.grandTotal)} | ${t(lang, "Paid", "भुगतान")}: ${Formatters.formatInr(invoice.paidAmount)}"
            )
            if (due > 0.0) appendLine("${t(lang, "Balance Due", "शेष बकाया")}: ${Formatters.formatInr(due)}")
            if (upiLink.isNotBlank()) appendLine("${t(lang, "UPI", "यूपीआई")}: ${shop.shopUpiId}\n$upiLink")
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
        val formatLabelEn = localizedPrintFormatLabel(format.fileTag, AppLanguage.EN)
        val formatLabelHi = localizedPrintFormatLabel(format.fileTag, AppLanguage.HI)
        runCatching {
            repository.markInvoicePrinted(invoice.id)
            val uri = pdfExportService.generateInvoicePdf(invoice, lines, settings.value, format)
            pdfExportService.buildShareFileIntent(
                uri,
                "application/pdf",
                loc("Print / Share $formatLabelEn Bill", "$formatLabelHi बिल प्रिंट / साझा करें")
            )
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("$formatLabelEn print failed: ${it.message}", "$formatLabelHi प्रिंट विफल: ${it.message}") }
    }

    fun shareInvoiceWhatsApp(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>) {
        val chooser = loc("Send WhatsApp", "व्हाट्सएप भेजें")
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildWhatsAppTextIntent(invoice.partyPhone, buildPlainBillText(invoice, lines), chooser)))
    }

    fun shareInvoiceSms(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>) {
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildSmsIntent(invoice.partyPhone, buildPlainBillText(invoice, lines))))
    }

    fun shareInvoiceEmail(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>) {
        val chooser = loc("Email Invoice", "बिल ईमेल करें")
        _events.tryEmit(
            RokadUiEvent.LaunchIntent(
                pdfExportService.buildEmailIntent("${settings.value.shopName} - ${invoice.invoiceNumber}", buildPlainBillText(invoice, lines), chooser)
            )
        )
    }

    fun refreshPairedPrinters() { _pairedPrinters.value = thermalPrinterService.listPairedPrinters() }

    fun savePrinterSettings(widthMm: Int, name: String, address: String) = viewModelScope.launch {
        prefs.updatePrinterSettings(widthMm, name, address)
        emitLoc("Printer configured (${widthMm}mm).", "प्रिंटर सेट हुआ (${widthMm} मिमी)।")
    }

    fun printThermalReceipt(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>) = viewModelScope.launch {
        val shop = settings.value
        thermalPrinterService.printToBluetoothPrinter(shop.lastPrinterAddress, invoice, lines, shop)
            .onSuccess {
                repository.markInvoicePrinted(invoice.id)
                emitMessage(it)
            }
            .onFailure { emitMessage(it.message ?: loc("Bluetooth print failed.", "ब्लूटूथ प्रिंट विफल रहा।")) }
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
            pdfExportService.buildShareFileIntent(
                uri,
                "application/json",
                loc("Export E-Way Bill JSON (${invoice.invoiceNumber})", "ई-वे बिल JSON निर्यात (${invoice.invoiceNumber})")
            )
        }.onSuccess {
            emitLoc(
                "NIC E-Way Bill JSON ready for ${invoice.invoiceNumber}.",
                "${invoice.invoiceNumber} के लिए ई-वे बिल JSON तैयार है।"
            )
            _events.emit(RokadUiEvent.LaunchIntent(it))
        }.onFailure { err ->
            emitLoc("E-Way Bill JSON failed: ${err.message}", "ई-वे बिल JSON विफल: ${err.message}")
        }
    }

    fun formatReceiptPreview(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>): String =
        thermalPrinterService.formatReceiptPreviewText(invoice, lines, settings.value)

    // --- CA & Tally Exports ---
    fun exportGstr1Csv() = viewModelScope.launch {
        runCatching {
            val uri = pdfExportService.exportGstr1Csv(invoices.value)
            pdfExportService.buildShareFileIntent(uri, "text/csv", loc("Export GSTR-1 CSV", "जीएसटीआर-1 सीएसवी निर्यात"))
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("Export failed: ${it.message}", "निर्यात विफल: ${it.message}") }
    }

    fun exportGstr2aCsv() = viewModelScope.launch {
        runCatching {
            val uri = pdfExportService.exportGstr2aCsv(invoices.value)
            pdfExportService.buildShareFileIntent(uri, "text/csv", loc("Export GSTR-2A Purchases CSV", "जीएसटीआर-2ए खरीद सीएसवी निर्यात"))
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("Export failed: ${it.message}", "निर्यात विफल: ${it.message}") }
    }

    fun exportDayBookCsv() = viewModelScope.launch {
        runCatching {
            val all = db.rokadDao().getAllEntriesSnapshot(settings.value.activeCompanyId)
            val uri = pdfExportService.exportDayBookCsv(all)
            pdfExportService.buildShareFileIntent(uri, "text/csv", loc("Export Day Book CSV", "दैनिक रोकड़ सीएसवी निर्यात"))
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("Export failed: ${it.message}", "निर्यात विफल: ${it.message}") }
    }

    fun exportTallyJson() = viewModelScope.launch {
        runCatching {
            val uri = pdfExportService.exportTallyJson(invoices.value)
            pdfExportService.buildShareFileIntent(uri, "application/json", loc("Export Tally JSON", "टैली JSON निर्यात"))
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("Tally export failed: ${it.message}", "टैली निर्यात विफल: ${it.message}") }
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
            pdfExportService.buildShareFileIntent(uri, "application/pdf", loc("Share Rokad Panna PDF", "रोकड़ पन्ना पीडीएफ साझा करें"))
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("Rokad PDF failed: ${it.message}", "रोकड़ पीडीएफ विफल: ${it.message}") }
    }

    fun exportJamaBahiPdf() = viewModelScope.launch {
        runCatching {
            val all = db.rokadDao().getAllEntriesSnapshot(settings.value.activeCompanyId)
            val uri = pdfExportService.generateJamaBahiPdf(all, settings.value)
            pdfExportService.buildShareFileIntent(uri, "application/pdf", loc("Share Jama Bahi PDF", "जमा बही पीडीएफ साझा करें"))
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("Jama Bahi PDF failed: ${it.message}", "जमा बही पीडीएफ विफल: ${it.message}") }
    }

    fun exportNakalBahiPdf() = viewModelScope.launch {
        runCatching {
            val uri = pdfExportService.generateNakalBahiPdf(invoices.value, settings.value)
            pdfExportService.buildShareFileIntent(uri, "application/pdf", loc("Share Nakal Bahi PDF", "नकल बही पीडीएफ साझा करें"))
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("Nakal Bahi PDF failed: ${it.message}", "नकल बही पीडीएफ विफल: ${it.message}") }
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
                pdfExportService.buildShareFileIntent(uri, "application/pdf", loc("Share Purja Takada PDF", "पुर्जा तकादा पीडीएफ साझा करें"))
            }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
                .onFailure { emitLoc("Purja PDF failed: ${it.message}", "पुर्जा पीडीएफ विफल: ${it.message}") }
        }

    // --- Data Health, Recompile & Year-End Carry Forward ---
    fun runDataHealthAudit() = viewModelScope.launch {
        val report = repository.runDataHealthAudit(settings.value.activeCompanyId)
        _dataHealthReport.value = report
        emitMessage(
            if (report.isHealthy) loc("Data Health OK: 0 mismatches found.", "डेटा जाँच सही: 0 अंतर मिले।")
            else loc(
                "Audit complete: ${report.issues.size} check(s) require attention.",
                "जाँच पूर्ण: ${report.issues.size} बिंदु पर ध्यान आवश्यक है।"
            )
        )
    }

    fun recompileAndRepairLedger() = viewModelScope.launch {
        val (fixed, report) = repository.recompileAndRepairLedger(settings.value.activeCompanyId)
        _dataHealthReport.value = report
        emitLoc(
            "Recompile finished: $fixed record(s) synchronized & queued for sync.",
            "पुनर्गणना पूर्ण: $fixed अभिलेख सुधरे व सिंक कतार में लगे।"
        )
    }

    fun performYearEndCarryForward(nextFinancialYear: String) = viewModelScope.launch {
        runCatching {
            repository.performYearEndCarryForward(settings.value.activeCompanyId, nextFinancialYear)
        }.onSuccess { newCo ->
            _dataHealthReport.value = null
            emitLoc(
                "Year-End Carry Forward complete! Active book: ${newCo.name}",
                "वर्षांत अग्रसारण पूर्ण! सक्रिय बही: ${newCo.name}"
            )
        }.onFailure { err ->
            emitMessage(err.message ?: loc("Year-End Carry Forward failed.", "वर्षांत अग्रसारण विफल रहा।"))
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
        emitLoc("LAN Sync PIN updated.", "लैन सिंक पिन अद्यतन हुआ।")
    }
    fun syncWithLanPeer(host: String, port: Int, pin: String) = viewModelScope.launch {
        _isSyncing.value = true
        val res = lanSyncEngine.syncWithPeer(host, port, pin)
        _isSyncing.value = false
        res.onSuccess { emitMessage(it.message) }
            .onFailure { emitMessage(it.message ?: loc("LAN sync failed.", "लैन सिंक विफल रहा।")) }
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
                    emitLoc("Opening Google Sign-In in browser...", "ब्राउज़र में गूगल साइन-इन खुल रहा है...")
                    _events.emit(RokadUiEvent.LaunchIntent(browserIntent))
                    return@onFailure
                }
            }
            emitMessage(msg.ifBlank { loc("Google Sign-In failed.", "गूगल साइन-इन विफल रहा।") })
        }
    }

    fun handleOAuthCallbackUri(uri: Uri) = viewModelScope.launch {
        authManager.handleOAuthCallbackUri(uri)
            .onSuccess { session ->
                resolvePostSignInShopMembership(session)
            }
            .onFailure { err ->
                emitMessage(err.message ?: loc("Google Sign-In callback failed.", "गूगल साइन-इन सत्यापन विफल रहा।"))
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
            emitLoc(
                "Signed in as ${session.email}. Running in local offline mode.",
                "${session.email} के रूप में साइन-इन हुआ। स्थानीय ऑफ़लाइन मोड में चल रहा है।"
            )
            return
        }

        val token = authManager.getFreshSupabaseAccessToken().orEmpty()
        if (token.isBlank()) {
            emitLoc(
                "Signed in as ${session.email}. Finish shop setup when online.",
                "${session.email} से साइन-इन हुआ। ऑनलाइन होने पर दुकान सेटअप पूर्ण करें।"
            )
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
                        emitLoc(
                            "Connected to ${active.shopName} (${localizedRole(active.role, AppLanguage.EN)}).",
                            "${active.shopName} से जुड़े (${localizedRole(active.role, AppLanguage.HI)})।"
                        )
                    }
                    revoked != null -> {
                        applyResolvedMembership(revoked, session)
                        _manualOnboardingOverride.value = StartupOnboardingState.READY
                        _onboardingError.value = null
                        emitLoc(
                            "Access to ${revoked.shopName} has been revoked by the Owner.",
                            "${revoked.shopName} की अनुमति मालिक द्वारा निरस्त की गई है।"
                        )
                    }
                    else -> {
                        _onboardingError.value = null
                        _manualOnboardingOverride.value = StartupOnboardingState.NEEDS_SHOP_CHOICE
                        emitLoc(
                            "Signed in as ${session.email}. Create your shop or join with an Owner invite code.",
                            "${session.email} से साइन-इन हुआ। अपनी दुकान बनाएँ या मालिक के आमंत्रण कोड से जुड़ें।"
                        )
                    }
                }
            }
            .onFailure { err ->
                emitLoc(
                    "Signed in as ${session.email}. Could not check cloud shop: ${err.message ?: "offline"}",
                    "${session.email} से साइन-इन हुआ। क्लाउड दुकान की जाँच नहीं हो सकी: ${err.message ?: "ऑफ़लाइन"}"
                )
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
                    emitLoc(
                        "Shop '${membership.shopName}' created (FY $financialYear). Ready for live billing!",
                        "दुकान '${membership.shopName}' तैयार (वित्त वर्ष $financialYear)। लाइव बिलिंग शुरू करें!"
                    )
                }.onFailure { err ->
                    _onboardingError.value = err.message ?: loc("Unable to create cloud shop right now.", "अभी क्लाउड दुकान नहीं बन सकी।")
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
                        displayName = session.displayName.ifBlank { loc("Owner", "मालिक") },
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
                emitLoc(
                    "Ledger ready for $cleanName (FY $financialYear).",
                    "$cleanName के लिए बहीखाता तैयार (वित्त वर्ष $financialYear)।"
                )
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
            _onboardingError.value = loc(
                "Enter a valid 6-character invite code from your Shop Owner.",
                "अपने दुकान मालिक द्वारा दिया 6-अक्षर का मान्य आमंत्रण कोड दर्ज करें।"
            )
            return@launch
        }
        if (!supabaseClient.isConfigured) {
            _onboardingError.value = loc(
                "Cloud multi-user sync is not configured in this build.",
                "इस बिल्ड में क्लाउड बहु-उपयोगकर्ता सिंक कॉन्फ़िगर नहीं है।"
            )
            return@launch
        }
        _isOnboardingBusy.value = true
        _onboardingError.value = null
        try {
            val session = authManager.currentSession()
            val token = authManager.getFreshSupabaseAccessToken().orEmpty()
            if (!session.isSignedIn || token.isBlank()) {
                _onboardingError.value = loc(
                    "Sign in with your personal @gmail.com account first.",
                    "पहले अपने व्यक्तिगत @gmail.com खाते से साइन-इन करें।"
                )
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
                emitLoc(
                    "Joined ${membership.shopName} as ${localizedRole(membership.role, AppLanguage.EN)} (${membership.voucherPrefix}-).",
                    "${membership.shopName} में ${localizedRole(membership.role, AppLanguage.HI)} (${membership.voucherPrefix}-) के रूप में जुड़े।"
                )
            }.onFailure { err ->
                _onboardingError.value = err.message ?: loc("Invalid or expired invite code.", "अमान्य या समाप्त आमंत्रण कोड।")
            }
        } finally {
            _isOnboardingBusy.value = false
        }
    }

    fun generateInviteCode(role: ShopRole, isMultiUse: Boolean) = viewModelScope.launch {
        val current = settings.value
        if (!current.effectiveAccess.canManageStaff) {
            emitLoc(
                "Only Shop Owner can generate staff invite codes.",
                "केवल दुकान मालिक ही स्टाफ आमंत्रण कोड बना सकते हैं।"
            )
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
                .onSuccess {
                    emitLoc(
                        "Invite code $code published for ${localizedRole(safeRole, AppLanguage.EN)}.",
                        "${localizedRole(safeRole, AppLanguage.HI)} के लिए आमंत्रण कोड $code जारी हुआ।"
                    )
                }
                .onFailure { err ->
                    emitLoc(
                        "Code $code saved locally (cloud publish pending: ${err.message}).",
                        "कोड $code स्थानीय रूप से सहेजा गया (क्लाउड प्रकाशन लंबित: ${err.message})।"
                    )
                }
        } else {
            emitLoc(
                "Invite code $code generated (${localizedRole(safeRole, AppLanguage.EN)}).",
                "आमंत्रण कोड $code बनाया गया (${localizedRole(safeRole, AppLanguage.HI)})।"
            )
        }
    }

    fun shareInviteOnWhatsApp(invite: ShopInviteEntity) {
        val lang = settings.value.language
        val shopName = settings.value.shopName.ifBlank { t(lang, "Our Shop", "हमारी दुकान") }
        val roleLabel = localizedRole(ShopRole.fromWire(invite.role), lang)
        val modeLabel = if (invite.isMultiUse) t(lang, "Multi-Use", "बहु-उपयोग") else t(lang, "Single-Use", "एकल-उपयोग")
        val text = buildString {
            if (lang == AppLanguage.HI) {
                appendLine("*$shopName — स्टाफ आमंत्रण*")
                appendLine("भूमिका: $roleLabel ($modeLabel)")
                appendLine("6-अक्षर आमंत्रण कोड: *${invite.code}*")
                appendLine()
                appendLine("जुड़ने की विधि:")
                appendLine("1. अपने फ़ोन में ओपन रोकड़ / खातापन्ना खोलें")
                appendLine("2. अपने व्यक्तिगत @gmail.com खाते से साइन-इन करें")
                appendLine("3. 'मालिक के कोड से दुकान से जुड़ें' चुनें और *${invite.code}* दर्ज करें")
            } else {
                appendLine("*$shopName — Staff Access Invite*")
                appendLine("Role: $roleLabel ($modeLabel)")
                appendLine("6-Character Invite Code: *${invite.code}*")
                appendLine()
                appendLine("How to join:")
                appendLine("1. Open Open Rokad / KhataPanna on your phone")
                appendLine("2. Sign in with your personal @gmail.com account")
                appendLine("3. Tap 'Join Shop with Owner's Code' and enter *${invite.code}*")
            }
        }
        val chooser = loc("Send WhatsApp", "व्हाट्सएप भेजें")
        _events.tryEmit(RokadUiEvent.LaunchIntent(pdfExportService.buildWhatsAppTextIntent("", text, chooser)))
    }

    fun deactivateInvite(invite: ShopInviteEntity) = viewModelScope.launch {
        if (!settings.value.effectiveAccess.canManageStaff) {
            emitLoc("Only Shop Owner can deactivate invite codes.", "केवल दुकान मालिक ही आमंत्रण कोड निष्क्रिय कर सकते हैं।")
            return@launch
        }
        repository.deactivateShopInviteLocal(invite.id)
        val token = authManager.getFreshSupabaseAccessToken().orEmpty()
        if (supabaseClient.isConfigured && settings.value.cloudShopId.isNotBlank() && token.isNotBlank()) {
            supabaseClient.deactivateShopInvite(token, invite.id)
        }
        emitLoc("Invite code ${invite.code} deactivated.", "आमंत्रण कोड ${invite.code} निष्क्रिय किया गया।")
    }

    fun updateMemberPermissions(member: ShopMemberEntity) = viewModelScope.launch {
        if (!settings.value.effectiveAccess.canManageStaff) {
            emitLoc("Only Shop Owner can modify staff permissions.", "केवल दुकान मालिक ही स्टाफ अनुमतियाँ बदल सकते हैं।")
            return@launch
        }
        val updated = member.copy(updatedAt = System.currentTimeMillis())
        repository.upsertShopMemberLocal(updated)
        val token = authManager.getFreshSupabaseAccessToken().orEmpty()
        val label = member.displayName.ifBlank { member.email }
        if (supabaseClient.isConfigured && settings.value.cloudShopId.isNotBlank() && token.isNotBlank()) {
            supabaseClient.upsertMemberPermissions(token, updated)
                .onSuccess { emitLoc("Updated permissions for $label.", "$label की अनुमतियाँ अद्यतन हुईं।") }
                .onFailure { emitLoc("Saved locally; cloud sync error: ${it.message}", "स्थानीय सहेजा गया; क्लाउड सिंक त्रुटि: ${it.message}") }
        } else {
            emitLoc("Permissions updated for $label.", "$label की अनुमतियाँ अद्यतन हुईं।")
        }
    }

    fun toggleRevokeMember(member: ShopMemberEntity) = viewModelScope.launch {
        if (!settings.value.effectiveAccess.canManageStaff) {
            emitLoc("Only Shop Owner can revoke staff access.", "केवल दुकान मालिक ही स्टाफ अनुमति निरस्त कर सकते हैं।")
            return@launch
        }
        if (member.parsedRole == ShopRole.OWNER) {
            emitLoc("Owner account cannot be revoked.", "मालिक का खाता निरस्त नहीं किया जा सकता।")
            return@launch
        }
        val nextStatus = if (member.isActive) "REVOKED" else "ACTIVE"
        val updated = member.copy(status = nextStatus, updatedAt = System.currentTimeMillis())
        repository.upsertShopMemberLocal(updated)
        val token = authManager.getFreshSupabaseAccessToken().orEmpty()
        if (supabaseClient.isConfigured && settings.value.cloudShopId.isNotBlank() && token.isNotBlank()) {
            supabaseClient.upsertMemberPermissions(token, updated)
        }
        val label = member.displayName.ifBlank { member.email }
        if (nextStatus == "REVOKED") {
            emitLoc("Access revoked for $label.", "$label की अनुमति निरस्त की गई।")
        } else {
            emitLoc("Access restored for $label.", "$label की अनुमति बहाल की गई।")
        }
    }

    fun refreshStaffAndInvites() = viewModelScope.launch {
        remoteSyncManager.refreshLiveShopMembersAndPermissions()
        emitLoc("Staff & invite list refreshed.", "स्टाफ व आमंत्रण सूची ताज़ा हुई।")
    }

    fun updateDeviceVoucherPrefix(prefix: String) = viewModelScope.launch {
        val clean = prefix.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").take(5)
        if (clean.isBlank()) return@launch
        prefs.setDeviceVoucherPrefix(clean)
        emitLoc("Counter voucher prefix set to $clean-", "काउंटर वाउचर उपसर्ग $clean- सेट हुआ।")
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
        emitMessage(
            if (enabled) loc("Continuous background sync enabled.", "निरंतर पृष्ठभूमि सिंक चालू हुआ।")
            else loc("Background sync paused.", "पृष्ठभूमि सिंक रोका गया।")
        )
    }

    fun signOutGoogle(activityContext: Context) = viewModelScope.launch {
        authManager.signOut(activityContext)
        prefs.clearCloudShopMembership()
        remoteSyncManager.onAppBackgrounded()
        _manualOnboardingOverride.value = null
        _onboardingError.value = null
        emitLoc(
            "Signed out. Local offline books remain safe on this device.",
            "साइन-आउट हुआ। आपकी स्थानीय बही इस उपकरण पर सुरक्षित है।"
        )
    }

    fun showToastMessage(message: String) {
        emitMessage(message)
    }

    fun triggerRemoteSyncNow() = viewModelScope.launch {
        val res = remoteSyncManager.syncNow()
        res.onSuccess { emitMessage(it.message) }
            .onFailure { emitMessage(it.message ?: loc("Sync paused.", "सिंक रुका हुआ है।")) }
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
            pdfExportService.buildShareFileIntent(uri, "application/json", loc("Save / Send OTG Sync Pack", "पेनड्राइव सिंक पैक सहेजें / भेजें"))
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("OTG export failed: ${it.message}", "पेनड्राइव निर्यात विफल: ${it.message}") }
    }

    fun importOtgPack(uri: Uri, autoDeleteTransferred: Boolean) = viewModelScope.launch {
        runCatching { backupCryptoService.importOtgTransferPack(uri, autoDeleteTransferred) }
            .onSuccess { rep ->
                val purgeEn = if (rep.purgedTransferredCount > 0) " (${rep.purgedTransferredCount} transferred queue items pruned)" else ""
                val purgeHi = if (rep.purgedTransferredCount > 0) " (${rep.purgedTransferredCount} स्थानांतरित कतार प्रविष्टियाँ साफ)" else ""
                emitLoc(
                    "OTG Merge complete: ${rep.mergedCount} records applied$purgeEn.",
                    "पेनड्राइव विलय पूर्ण: ${rep.mergedCount} अभिलेख लागू$purgeHi।"
                )
            }
            .onFailure { emitLoc("OTG merge failed: ${it.message}", "पेनड्राइव विलय विफल: ${it.message}") }
    }

    fun performSilentAutoBackupIfEnabled() = viewModelScope.launch {
        if (settings.value.autoBackupOnClose) {
            runCatching { backupCryptoService.performAutoBackupOnClose() }
                .onSuccess { _autoBackupStatus.value = it }
        }
    }

    fun restoreLatestAutoBackup() = viewModelScope.launch {
        runCatching { backupCryptoService.restoreLatestAutoBackup() }
            .onSuccess { count ->
                emitLoc(
                    "Auto-backup restored: $count records merged.",
                    "स्वचालित बैकअप पुनर्स्थापित: $count अभिलेख जुड़े।"
                )
            }
            .onFailure {
                emitLoc(
                    "Auto-backup restore failed: ${it.message}",
                    "स्वचालित बैकअप पुनर्स्थापना विफल: ${it.message}"
                )
            }
    }

    fun savePartyItemRate(
        partyId: String,
        item: ItemEntity,
        customRate: Double,
        isPrimaryUnit: Boolean
    ) = viewModelScope.launch {
        if (customRate <= 0.0) {
            emitLoc("Enter a valid rate above ₹0.", "₹0 से अधिक मान्य दर दर्ज करें।")
            return@launch
        }
        val unitName = if (isPrimaryUnit) item.primaryUnit else item.secondaryUnit
        repository.upsertPartyItemRateAndSync(
            partyId = partyId,
            itemId = item.id,
            rate = customRate,
            unitName = unitName,
            isPrimaryUnit = isPrimaryUnit
        )
        viewModelScope.launch { runCatching { remoteSyncManager.syncNow() } }
        emitLoc(
            "Saved party rate: ${item.name} @ ${Formatters.formatInr(customRate)}/$unitName",
            "पार्टी दर सहेजी गई: ${item.name} @ ${Formatters.formatInr(customRate)}/$unitName"
        )
    }

    fun exportEncryptedJson(passphrase: String) = viewModelScope.launch {
        runCatching {
            val uri = backupCryptoService.exportEncryptedJsonBackup(passphrase)
            pdfExportService.buildShareFileIntent(uri, "application/json", loc("Export Encrypted Backup", "सुरक्षित बैकअप निर्यात करें"))
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage(it.message ?: loc("Encrypted export failed.", "सुरक्षित निर्यात विफल रहा।")) }
    }

    fun importEncryptedJson(uri: Uri, passphrase: String) = viewModelScope.launch {
        runCatching { backupCryptoService.importEncryptedJsonBackup(uri, passphrase) }
            .onSuccess { emitLoc("Backup restored: $it records merged.", "बैकअप पुनर्स्थापित: $it अभिलेख जुड़े।") }
            .onFailure { emitLoc("Restore failed: ${it.message}", "पुनर्स्थापना विफल: ${it.message}") }
    }

    fun exportSqliteDb() = viewModelScope.launch {
        runCatching {
            val uri = backupCryptoService.exportSqliteDatabaseFile()
            pdfExportService.buildShareFileIntent(uri, "application/octet-stream", loc("Export SQLite .db", "डेटाबेस फ़ाइल निर्यात करें"))
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("SQLite export failed: ${it.message}", "डेटाबेस निर्यात विफल: ${it.message}") }
    }

    // --- Admin: Multi-Company, Data Freezing, User Roles & Shop Profile ---
    fun createAndSwitchCompany(name: String, gstin: String, phone: String, address: String, upiId: String, openingCash: Double) =
        viewModelScope.launch {
            if (name.isBlank()) return@launch
            repository.createAndSwitchCompany(name, gstin, phone, address, upiId, openingCash)
            emitLoc("Switched to new company: $name", "नई फर्म सक्रिय हुई: $name")
        }

    fun switchCompany(company: CompanyEntity) = viewModelScope.launch {
        repository.switchCompany(company)
        emitLoc("Active company: ${company.name}", "सक्रिय फर्म: ${company.name}")
    }

    fun printBarcodeStickersPdf(
        item: ItemEntity,
        copies: Int,
        showShopName: Boolean,
        showMrp: Boolean,
        showRate: Boolean,
        isShoeBoxMode: Boolean = false,
        selectedSize: String? = null
    ) = viewModelScope.launch {
        runCatching {
            val uri = pdfExportService.generateBarcodeStickersPdf(
                item = item,
                shopName = settings.value.shopName,
                copies = copies,
                showShopName = showShopName,
                showMrp = showMrp,
                showRate = showRate,
                language = settings.value.language,
                isShoeBoxMode = isShoeBoxMode,
                selectedSize = selectedSize
            )
            pdfExportService.buildShareFileIntent(
                uri,
                "application/pdf",
                if (isShoeBoxMode) {
                    loc("Print Shoe-Box Labels (${item.name})", "जूता डिब्बा स्टिकर प्रिंट (${item.name})")
                } else {
                    loc("Print Barcode Stickers (${item.name})", "बारकोड स्टिकर प्रिंट (${item.name})")
                }
            )
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitLoc("Barcode sheet PDF failed: ${it.message}", "बारकोड शीट पीडीएफ विफल: ${it.message}") }
    }

    fun importBankStatementCsv(context: Context, uri: Uri) = viewModelScope.launch {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: error(loc("Unable to read selected CSV file.", "चयनित सीएसवी फ़ाइल पढ़ी नहीं जा सकी।"))
            val parsed = BankStatementReconciler.parseCsv(content)
            require(parsed.isNotEmpty()) {
                loc("No valid bank deposit/withdrawal rows found in CSV.", "सीएसवी में कोई मान्य बैंक जमा/निकासी पंक्ति नहीं मिली।")
            }
            val existingRokad = db.rokadDao().getAllEntriesSnapshot(settings.value.activeCompanyId)
            BankStatementReconciler.reconcile(parsed, existingRokad)
        }.onSuccess { reconciled ->
            _bankReconcileRows.value = reconciled
            val summary = BankStatementReconciler.summarize(reconciled)
            emitLoc(
                "Imported ${summary.totalRows} rows: ${summary.matchedCount} matched, ${summary.unmatchedCount} unmatched.",
                "${summary.totalRows} पंक्तियाँ आयात हुईं: ${summary.matchedCount} मिलान, ${summary.unmatchedCount} बिना मिलान।"
            )
        }.onFailure { err ->
            emitMessage(err.message ?: loc("Bank CSV import failed.", "बैंक सीएसवी आयात विफल रहा।"))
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
            val sideEn = if (row.flowType == "JAMA") "Jama" else "Naam"
            val sideHi = if (row.flowType == "JAMA") "जमा" else "नाम"
            emitLoc(
                "Posted $sideEn ${Formatters.formatInr(row.amount)} to Rokad.",
                "रोकड़ में $sideHi ${Formatters.formatInr(row.amount)} दर्ज हुआ।"
            )
        }.onFailure { err ->
            emitMessage(err.message ?: loc("Unable to post bank entry.", "बैंक प्रविष्टि दर्ज नहीं हो सकी।"))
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
        emitLoc(
            "Posted $postedCount unmatched bank entries into Rokad.",
            "$postedCount बिना मिलान बैंक प्रविष्टियाँ रोकड़ में दर्ज हुईं।"
        )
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
                ?: error(loc("Unable to read selected GSTR-2B file.", "चयनित जीएसटीआर-2बी फ़ाइल पढ़ी नहीं जा सकी।"))
            Gstr2bReconciler.parseAndReconcile(content, invoices.value)
        }.onSuccess { (rows, summary) ->
            _gstr2bRows.value = rows
            _gstr2bSummary.value = summary
            emitLoc(
                "GSTR-2B reconciled: ${summary.matchedCount} matched, ${summary.mismatchCount} mismatch, ${summary.missingInBooksCount} missing.",
                "जीएसटीआर-2बी मिलान पूर्ण: ${summary.matchedCount} मिलान, ${summary.mismatchCount} अंतर, ${summary.missingInBooksCount} अनुपस्थित।"
            )
        }.onFailure { err ->
            emitLoc("GSTR-2B import failed: ${err.message}", "जीएसटीआर-2बी आयात विफल: ${err.message}")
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
            emitLoc("Staff name is required.", "कर्मचारी का नाम आवश्यक है।")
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
            emitLoc(
                "Salary sheet saved for ${saved.staffName} (${Formatters.formatInr(saved.netPayable)}).",
                "${saved.staffName} की वेतन पर्ची सहेजी गई (${Formatters.formatInr(saved.netPayable)})।"
            )
        }.onFailure { err ->
            emitMessage(err.message ?: loc("Unable to save payroll entry.", "वेतन प्रविष्टि सहेजी नहीं जा सकी।"))
        }
    }

    fun postStaffPayrollToRokad(entry: StaffPayrollEntity, paymentMode: String) = viewModelScope.launch {
        runCatching {
            repository.postStaffPayrollToRokad(entry, paymentMode)
        }.onSuccess {
            val modeEn = localizedPaymentMode(paymentMode, AppLanguage.EN)
            val modeHi = localizedPaymentMode(paymentMode, AppLanguage.HI)
            emitLoc(
                "Posted ${entry.staffName} salary ${Formatters.formatInr(entry.netPayable)} ($modeEn) to Rokad Panna.",
                "${entry.staffName} का वेतन ${Formatters.formatInr(entry.netPayable)} ($modeHi) रोकड़ पन्ना में दर्ज हुआ।"
            )
        }.onFailure { err ->
            emitMessage(err.message ?: loc("Unable to post salary to Rokad.", "वेतन रोकड़ में दर्ज नहीं हो सका।"))
        }
    }

    fun deleteStaffPayroll(entry: StaffPayrollEntity) = viewModelScope.launch {
        repository.deleteStaffPayroll(entry.id)
        emitLoc("Removed salary entry for ${entry.staffName}.", "${entry.staffName} की वेतन प्रविष्टि हटाई गई।")
    }

    fun setShopRole(role: ShopRole) = viewModelScope.launch {
        prefs.setShopRoleLocal(role)
        if (role == ShopRole.COUNTER_OPERATOR && (_quickBillState.value.voucherType == "PURCHASE" || _quickBillState.value.voucherType == "PURCHASE_ORDER")) {
            _quickBillState.update { it.copy(voucherType = "SALE") }
        }
        emitLoc(
            "Active permission role: ${localizedRole(role, AppLanguage.EN)} (${role.defaultVoucherPrefix}-)",
            "सक्रिय भूमिका: ${localizedRole(role, AppLanguage.HI)} (${role.defaultVoucherPrefix}-)"
        )
    }

    fun setFrozenBeforeDate(dateIso: String) = viewModelScope.launch {
        if (!settings.value.effectiveAccess.canModifyAdminSettings) {
            emitLoc("Only Owner role can modify Data Freezing.", "केवल मालिक ही डेटा लॉक बदल सकते हैं।")
            return@launch
        }
        prefs.setFrozenBeforeDate(dateIso)
        emitMessage(
            if (dateIso.isBlank()) loc("Data Freeze unlocked.", "डेटा लॉक हटाया गया।")
            else loc("Books frozen on/before $dateIso.", "$dateIso तक की बही लॉक की गई।")
        )
    }

    fun setAutoBackupOnClose(enabled: Boolean) = viewModelScope.launch {
        prefs.setAutoBackupOnClose(enabled)
    }

    fun updateShopProfile(name: String, phone: String, gstin: String, address: String, upi: String, openingCash: Double) =
        viewModelScope.launch {
            prefs.updateShopProfile(name, phone, gstin, address, upi, openingCash)
            emitLoc("Shop & UPI profile updated.", "दुकान व यूपीआई प्रोफ़ाइल अद्यतन हुई।")
        }

    private fun loc(en: String, hi: String): String = t(settings.value.language, en, hi)
    private fun emitLoc(en: String, hi: String) { emitMessage(loc(en, hi)) }
    private fun emitMessage(message: String) { _events.tryEmit(RokadUiEvent.ShowMessage(message)) }

    override fun onCleared() {
        lanSyncEngine.stopPeerDiscovery()
        lanSyncEngine.stopHostServer()
        super.onCleared()
    }
}
