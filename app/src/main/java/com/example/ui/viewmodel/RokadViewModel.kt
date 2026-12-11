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
import com.example.data.service.BackupCryptoService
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
import com.example.domain.repository.AccountingRepository
import com.example.domain.repository.DataHealthReport
import com.example.domain.util.BillLineDraft
import com.example.domain.util.BillTotals
import com.example.domain.util.Formatters
import com.example.domain.util.GstCalculator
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
    val voucherType: String = "SALE", // SALE, PURCHASE, INVENTORY_ONLY
    val selectedParty: PartyEntity? = null,
    val walkInName: String = "",
    val walkInPhone: String = "",
    val lines: List<BillLineDraft> = emptyList(),
    val isInterstate: Boolean = false,
    val isTaxInclusive: Boolean = false,
    val isRcm: Boolean = false,
    val billDiscountText: String = "",
    val freightLabourText: String = "",
    val paidAmountText: String = "",
    val paymentMode: String = "CASH",
    val cashTenderedText: String = "",
    val attachmentUri: String = "",
    val lastGeneratedBill: Pair<InvoiceEntity, List<InvoiceLineEntity>>? = null
) {
    val billDiscount: Double get() = billDiscountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val freightLabour: Double get() = freightLabourText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val paidAmount: Double get() = paidAmountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val cashTendered: Double get() = cashTenderedText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val totals: BillTotals
        get() = GstCalculator.computeBillTotals(
            lines = lines,
            isInterstate = isInterstate,
            isTaxInclusive = isTaxInclusive,
            isRcm = isRcm,
            billDiscount = billDiscount,
            freightLabourCharge = freightLabour,
            paidAmount = paidAmount,
            cashTendered = cashTendered
        )
}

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

    private val _showShopOnboardingModal = MutableStateFlow(false)
    val showShopOnboardingModal: StateFlow<Boolean> = _showShopOnboardingModal.asStateFlow()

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

    val bomRecipes: StateFlow<List<BomRecipeEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeBomRecipes(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderTodoEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeReminders(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoices: StateFlow<List<InvoiceEntity>> = activeCompanyIdFlow
        .flatMapLatest { repository.observeInvoices(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingSyncCount: StateFlow<Int> = repository.observePendingSyncCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val googleSession: StateFlow<GoogleUserSession> = authManager.sessionFlow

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

    fun completeCompanySetup(
        shopName: String,
        gstin: String,
        financialYear: String,
        openingCash: Double
    ) = viewModelScope.launch {
        repository.completeInitialCompanySetup(
            shopName = shopName,
            gstin = gstin,
            financialYear = financialYear,
            openingCash = openingCash
        )
        emitMessage("Ledger ready for ${shopName.trim().ifBlank { "My Business" }} (FY $financialYear).")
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
            openingBalance = openingBalance, creditDaysLimit = creditDaysLimit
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
        isTaxInclusive: Boolean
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
            godownName = godownName, isTaxInclusive = isTaxInclusive
        )
        addItemToBill(created)
        emitMessage("Naya Maal added to bill: ${created.name}")
    }

    // --- Quick Bill (Sale / Purchase / Inventory-Only) ---
    fun setBillVoucherType(type: String) {
        if (type == "PURCHASE" && !settings.value.effectiveAccess.canAccessPurchaseMode) {
            emitMessage("Purchase mode is restricted for ${settings.value.shopRole.displayLabel} role.")
            return
        }
        _quickBillState.update { it.copy(voucherType = type) }
    }

    fun selectBillParty(party: PartyEntity?) {
        _quickBillState.update { current ->
            val shopGstin = settings.value.shopGstin
            val autoInterstate = party != null &&
                party.gstin.length >= 2 &&
                shopGstin.length >= 2 &&
                party.gstin.take(2) != shopGstin.take(2)
            current.copy(
                selectedParty = party,
                walkInName = party?.name ?: current.walkInName,
                walkInPhone = party?.phone ?: current.walkInPhone,
                isInterstate = autoInterstate
            )
        }
    }

    fun updateBillWalkIn(name: String, phone: String) {
        _quickBillState.update { it.copy(walkInName = name, walkInPhone = phone) }
    }

    fun updateBillFlags(
        isInterstate: Boolean = _quickBillState.value.isInterstate,
        isTaxInclusive: Boolean = _quickBillState.value.isTaxInclusive,
        isRcm: Boolean = _quickBillState.value.isRcm
    ) {
        _quickBillState.update {
            it.copy(isInterstate = isInterstate, isTaxInclusive = isTaxInclusive, isRcm = isRcm)
        }
    }

    fun attachDocumentToBill(uriPath: String) {
        _quickBillState.update { it.copy(attachmentUri = uriPath) }
        emitMessage("Physical bill scanned & attached to voucher.")
    }

    fun updateBillFinancials(
        discount: String = _quickBillState.value.billDiscountText,
        freight: String = _quickBillState.value.freightLabourText,
        paidAmount: String = _quickBillState.value.paidAmountText,
        paymentMode: String = _quickBillState.value.paymentMode,
        cashTendered: String = _quickBillState.value.cashTenderedText
    ) {
        _quickBillState.update {
            it.copy(
                billDiscountText = discount,
                freightLabourText = freight,
                paidAmountText = paidAmount,
                paymentMode = paymentMode,
                cashTenderedText = cashTendered
            )
        }
    }

    fun addItemToBill(item: ItemEntity, usePrimaryUnit: Boolean = false) {
        val isPurchase = _quickBillState.value.voucherType == "PURCHASE"
        val lastRateInfo = partyItemRates.value[item.id]
        val initialPrimary = lastRateInfo?.isPrimaryUnit ?: usePrimaryUnit
        val baseSecondaryRate = if (isPurchase && item.purchaseRateSecondary > 0.0) item.purchaseRateSecondary else item.saleRateSecondary
        val initialRate = lastRateInfo?.lastRate ?: if (initialPrimary) {
            if (!isPurchase && item.saleRatePrimary > 0.0) item.saleRatePrimary else baseSecondaryRate * item.conversionFactor
        } else {
            baseSecondaryRate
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
            isTaxInclusive = _quickBillState.value.isTaxInclusive || item.isTaxInclusive,
            lastBilledRateForParty = lastRateInfo?.lastRate
        )
        _quickBillState.update { state -> state.copy(lines = state.lines + draft) }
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
        _quickBillState.update { state ->
            state.copy(
                lines = state.lines.map { line ->
                    if (line.id != lineId) line
                    else line.copy(
                        talpatiExpression = expression,
                        pieceCount = if (parsed.isValid) parsed.pieceCount else line.pieceCount,
                        computedQty = if (parsed.isValid) parsed.totalQty else 0.0
                    )
                }
            )
        }
    }

    fun updateBillLineRate(lineId: String, newRateText: String) {
        val rate = newRateText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        _quickBillState.update { state ->
            state.copy(lines = state.lines.map { if (it.id == lineId) it.copy(rate = rate) else it })
        }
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
    }

    fun removeBillLine(lineId: String) {
        _quickBillState.update { state -> state.copy(lines = state.lines.filterNot { it.id == lineId }) }
    }

    fun fillFullPaidAmount() {
        val grand = _quickBillState.value.totals.grandTotal
        _quickBillState.update {
            it.copy(paidAmountText = Formatters.formatQty(grand), cashTenderedText = Formatters.formatQty(grand))
        }
    }

    fun saveQuickBill(shareViaWhatsAppImmediately: Boolean = false) = viewModelScope.launch {
        val state = _quickBillState.value
        val validLines = state.lines.filter { it.computedQty > 0.0 }
        if (validLines.isEmpty()) {
            emitMessage("Add at least one item with a valid Talpati quantity.")
            return@launch
        }
        runCatching {
            repository.postQuickBill(
                companyId = settings.value.activeCompanyId,
                voucherType = state.voucherType,
                party = state.selectedParty,
                walkInName = state.walkInName,
                walkInPhone = state.walkInPhone,
                lines = validLines,
                isInterstate = state.isInterstate,
                isTaxInclusive = state.isTaxInclusive,
                isRcm = state.isRcm,
                billDiscount = state.billDiscount,
                freightLabourCharge = state.freightLabour,
                paidAmount = state.paidAmount,
                paymentMode = state.paymentMode,
                cashTendered = state.cashTendered,
                attachmentUri = state.attachmentUri
            )
        }.onSuccess { created ->
            _quickBillState.value = QuickBillUiState(lastGeneratedBill = created)
            emitMessage("${created.first.invoiceNumber} saved (${Formatters.formatInr(created.first.grandTotal)})")
            if (shareViaWhatsAppImmediately) {
                shareInvoiceWhatsApp(created.first, created.second)
            }
        }.onFailure { err ->
            emitMessage(err.message ?: "Unable to save voucher.")
        }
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
        creditDaysLimit: Int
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
            openingBalance = openingBalance, creditDaysLimit = creditDaysLimit
        )
        emitMessage("Party $name saved.")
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
        godownName: String = "Main Shop", isTaxInclusive: Boolean = false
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
            godownName = godownName, isTaxInclusive = isTaxInclusive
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
        runCatching {
            val uri = pdfExportService.generateInvoicePdf(invoice, lines, settings.value)
            pdfExportService.buildShareFileIntent(uri, "application/pdf", "Share GST Invoice PDF")
        }.onSuccess { _events.emit(RokadUiEvent.LaunchIntent(it)) }
            .onFailure { emitMessage("PDF failed: ${it.message}") }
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
            .onSuccess { emitMessage(it) }
            .onFailure { emitMessage(it.message ?: "Bluetooth print failed.") }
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
            emitMessage("Signed in as ${session.email}. Running in local offline Room mode.")
            return
        }

        val token = authManager.getFreshSupabaseAccessToken().orEmpty()
        if (token.isBlank()) {
            emitMessage("Signed in as ${session.email}. Finish shop setup when online.")
            if (settings.value.cloudShopId.isBlank()) {
                _onboardingError.value = null
                _showShopOnboardingModal.value = true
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
                        _showShopOnboardingModal.value = false
                        _onboardingError.value = null
                        remoteSyncManager.scheduleBackgroundSync(true)
                        remoteSyncManager.onAppForegrounded()
                        remoteSyncManager.refreshLiveShopMembersAndPermissions()
                        emitMessage("Connected to ${active.shopName} (${active.role.displayLabel}).")
                    }
                    revoked != null -> {
                        applyResolvedMembership(revoked, session)
                        _showShopOnboardingModal.value = false
                        emitMessage("Access to ${revoked.shopName} has been revoked by the Owner.")
                    }
                    else -> {
                        _onboardingError.value = null
                        _showShopOnboardingModal.value = true
                        emitMessage("Signed in as ${session.email}. Create your shop or join with an Owner invite code.")
                    }
                }
            }
            .onFailure { err ->
                emitMessage("Signed in as ${session.email}. Could not check cloud shop: ${err.message ?: "offline"}")
                if (settings.value.cloudShopId.isBlank()) {
                    _onboardingError.value = null
                    _showShopOnboardingModal.value = true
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

    fun openShopOnboarding() {
        _onboardingError.value = null
        _showShopOnboardingModal.value = true
    }

    fun dismissShopOnboarding() {
        if (!_isOnboardingBusy.value) {
            _showShopOnboardingModal.value = false
            _onboardingError.value = null
        }
    }

    fun createShopAsOwner(shopName: String) = viewModelScope.launch {
        val cleanName = shopName.trim()
        if (cleanName.isBlank()) {
            _onboardingError.value = "Please enter your shop name."
            return@launch
        }
        _isOnboardingBusy.value = true
        _onboardingError.value = null
        try {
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
                    _showShopOnboardingModal.value = false
                    remoteSyncManager.scheduleBackgroundSync(true)
                    remoteSyncManager.onAppForegrounded()
                    remoteSyncManager.refreshLiveShopMembersAndPermissions()
                    emitMessage("Shop '${membership.shopName}' created. Ready for live billing!")
                }.onFailure { err ->
                    _onboardingError.value = err.message ?: "Unable to create shop right now."
                }
            } else {
                // Local-only offline fallback when Supabase env vars are unconfigured or offline
                repository.completeInitialCompanySetup(
                    shopName = cleanName,
                    gstin = settings.value.shopGstin,
                    financialYear = settings.value.financialYear,
                    openingCash = settings.value.baseOpeningCash
                )
                prefs.setShopRoleLocal(ShopRole.OWNER)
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
                _showShopOnboardingModal.value = false
                emitMessage("Shop '$cleanName' ready in offline Room mode.")
            }
        } finally {
            _isOnboardingBusy.value = false
        }
    }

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
                _showShopOnboardingModal.value = false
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
        _showShopOnboardingModal.value = false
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

    fun setShopRole(role: ShopRole) = viewModelScope.launch {
        prefs.setShopRoleLocal(role)
        if (role == ShopRole.COUNTER_OPERATOR && _quickBillState.value.voucherType == "PURCHASE") {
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
