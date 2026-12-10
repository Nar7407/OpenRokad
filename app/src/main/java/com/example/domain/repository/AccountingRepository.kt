package com.example.domain.repository

import androidx.room.withTransaction
import com.example.data.local.PreferencesManager
import com.example.data.local.RokadDatabase
import com.example.data.local.entity.BomRecipeEntity
import com.example.data.local.entity.CompanyEntity
import com.example.data.local.entity.GodownStockEntity
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.InvoiceLineEntity
import com.example.data.local.entity.InvoiceWithLinesPayload
import com.example.data.local.entity.ItemEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.PartyEntity
import com.example.data.local.entity.PartyItemRateEntity
import com.example.data.local.entity.ReminderTodoEntity
import com.example.data.local.entity.RokadEntryEntity
import com.example.data.local.entity.SyncEntityTypes
import com.example.data.local.entity.SyncEventDto
import com.example.data.local.entity.SyncEventEntity
import com.example.data.local.entity.toEntity
import com.example.domain.util.BillLineDraft
import com.example.domain.util.EzyCalculators
import com.example.domain.util.Formatters
import com.example.domain.util.GstCalculator
import com.example.domain.util.round2
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountingRepository @Inject constructor(
    private val db: RokadDatabase,
    private val prefs: PreferencesManager,
    private val json: Json
) {
    private val syncEventDao = db.syncEventDao()
    private val companyDao = db.companyDao()
    private val partyDao = db.partyDao()
    private val itemDao = db.itemDao()
    private val bomDao = db.bomDao()
    private val reminderDao = db.reminderDao()
    private val rokadDao = db.rokadDao()
    private val invoiceDao = db.invoiceDao()
    private val journalDao = db.journalDao()

    fun observeCompanies(): Flow<List<CompanyEntity>> = companyDao.observeCompanies()
    fun observeParties(companyId: String): Flow<List<PartyEntity>> = partyDao.observeAllParties(companyId)
    fun observeParty(partyId: String): Flow<PartyEntity?> = partyDao.observePartyById(partyId)
    fun observeItems(companyId: String): Flow<List<ItemEntity>> = itemDao.observeAllItems(companyId)
    fun observeGodownStocks(companyId: String): Flow<List<GodownStockEntity>> = itemDao.observeGodownStocks(companyId)
    fun observeBomRecipes(companyId: String): Flow<List<BomRecipeEntity>> = bomDao.observeRecipes(companyId)
    fun observeReminders(companyId: String): Flow<List<ReminderTodoEntity>> = reminderDao.observeReminders(companyId)
    fun observeRokadForDate(companyId: String, dateIso: String, bookType: String): Flow<List<RokadEntryEntity>> =
        rokadDao.observeEntriesForDate(companyId, dateIso, bookType)
    fun observeRokadForMonth(companyId: String, yearMonth: String): Flow<List<RokadEntryEntity>> =
        rokadDao.observeEntriesForMonth(companyId, "$yearMonth%")
    fun observePriorCashDelta(companyId: String, dateIso: String, bookType: String): Flow<Double> =
        rokadDao.observePriorCashDelta(companyId, dateIso, bookType)
    fun observeInvoices(companyId: String): Flow<List<InvoiceEntity>> = invoiceDao.observeAllInvoices(companyId)
    fun observeJournals(companyId: String): Flow<List<JournalEntryEntity>> = journalDao.observeAllJournals(companyId)
    fun observePendingSyncCount(): Flow<Int> = syncEventDao.observePendingSyncCount()
    fun observePartyJournalEntries(partyId: String): Flow<List<JournalEntryEntity>> =
        journalDao.observePartyAccountEntries(partyId)
    fun observePartyRates(partyId: String): Flow<List<PartyItemRateEntity>> =
        itemDao.observePartyRates(partyId)

    suspend fun findItemByBarcode(companyId: String, barcode: String): ItemEntity? =
        itemDao.getItemByBarcode(companyId, barcode.trim())
    suspend fun getInvoiceLines(invoiceId: String): List<InvoiceLineEntity> = invoiceDao.getLinesForInvoice(invoiceId)

    suspend fun ensureDefaultCompanyExists() {
        val settings = prefs.settingsFlow.first()
        if (companyDao.getCompanyById(settings.activeCompanyId) == null) {
            val company = CompanyEntity(
                id = settings.activeCompanyId,
                name = settings.shopName,
                gstin = settings.shopGstin,
                phone = settings.shopPhone,
                address = settings.shopAddress,
                upiId = settings.shopUpiId,
                openingCash = settings.baseOpeningCash,
                deviceId = prefs.getOrCreateDeviceId()
            )
            companyDao.upsert(company)
        }
    }

    suspend fun createAndSwitchCompany(
        name: String,
        gstin: String,
        phone: String,
        address: String,
        upiId: String,
        openingCash: Double
    ): CompanyEntity {
        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val company = CompanyEntity(
            id = "co-${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            gstin = gstin.trim().uppercase(),
            phone = phone.trim(),
            address = address.trim(),
            upiId = upiId.trim(),
            openingCash = round2(openingCash),
            updatedAt = now,
            deviceId = deviceId
        )
        db.withTransaction {
            companyDao.upsert(company)
            appendSyncEvent(company.id, SyncEntityTypes.COMPANY, now, deviceId, false, json.encodeToString(company))
        }
        prefs.setActiveCompany(company.id, company.name, company.gstin, company.phone, company.address, company.upiId, company.openingCash)
        return company
    }

    suspend fun switchCompany(company: CompanyEntity) {
        prefs.setActiveCompany(
            companyId = company.id,
            name = company.name,
            gstin = company.gstin,
            phone = company.phone,
            address = company.address,
            upiId = company.upiId,
            openingCash = company.openingCash
        )
    }

    private suspend fun assertNotFrozen(entryDate: String) {
        val settings = prefs.settingsFlow.first()
        val freezeDate = settings.frozenBeforeDate
        if (freezeDate.isNotBlank() && entryDate <= freezeDate) {
            error("Books are frozen up to $freezeDate. Unlock Data Freezing in Admin to edit.")
        }
    }

    suspend fun upsertParty(
        companyId: String,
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
        creditDaysLimit: Int = 30
    ): PartyEntity {
        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val existing = existingId?.let { partyDao.getPartyById(it) }
        val deltaOpening = openingBalance - (existing?.openingBalance ?: 0.0)
        val party = PartyEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            companyId = companyId,
            name = name.trim(),
            nickname = nickname.trim(),
            phone = phone.trim(),
            gstin = gstin.trim().uppercase(),
            address = address.trim(),
            cityArea = cityArea.trim().ifBlank { "Main Bazaar" },
            stateName = stateName.trim().ifBlank { "Rajasthan" },
            dealerType = dealerType,
            partyType = partyType,
            openingBalance = round2(openingBalance),
            currentBalance = round2((existing?.currentBalance ?: 0.0) + deltaOpening),
            lastTransactionAt = existing?.lastTransactionAt ?: now,
            creditDaysLimit = creditDaysLimit,
            updatedAt = now,
            deviceId = deviceId,
            isDeleted = false
        )
        db.withTransaction {
            partyDao.upsert(party)
            appendSyncEvent(party.id, SyncEntityTypes.PARTY, now, deviceId, false, json.encodeToString(party))
        }
        return party
    }

    suspend fun upsertItem(
        companyId: String,
        existingId: String? = null,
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
        godownName: String = "Main Shop",
        isTaxInclusive: Boolean = false
    ): ItemEntity {
        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val item = ItemEntity(
            id = existingId ?: UUID.randomUUID().toString(),
            companyId = companyId,
            name = name.trim(),
            hindiName = hindiName.trim(),
            barcode = barcode.trim(),
            hsnCode = hsnCode.trim(),
            primaryUnit = primaryUnit.trim().ifEmpty { "Box" },
            secondaryUnit = secondaryUnit.trim().ifEmpty { "Pcs" },
            conversionFactor = conversionFactor.coerceAtLeast(1.0),
            saleRatePrimary = round2(saleRatePrimary),
            saleRateSecondary = round2(saleRateSecondary),
            purchaseRateSecondary = round2(purchaseRateSecondary),
            gstRatePercent = gstRatePercent.coerceIn(0.0, 28.0),
            isTaxInclusive = isTaxInclusive,
            stockInSecondaryUnits = round2(stockInSecondaryUnits),
            lowStockThreshold = lowStockThreshold.coerceAtLeast(0.0),
            godownName = godownName.ifBlank { "Main Shop" },
            updatedAt = now,
            deviceId = deviceId,
            isDeleted = false
        )
        db.withTransaction {
            itemDao.upsert(item)
            itemDao.upsertGodownStock(
                GodownStockEntity(companyId, item.id, item.godownName, item.stockInSecondaryUnits, now)
            )
            appendSyncEvent(item.id, SyncEntityTypes.ITEM, now, deviceId, false, json.encodeToString(item))
        }
        return item
    }

    suspend fun toggleDeadStock(itemId: String, isDead: Boolean) {
        val now = System.currentTimeMillis()
        val deviceId = prefs.getOrCreateDeviceId()
        db.withTransaction {
            itemDao.setDeadStock(itemId, isDead, now)
            itemDao.getItemById(itemId)?.let { updated ->
                appendSyncEvent(updated.id, SyncEntityTypes.ITEM, now, deviceId, false, json.encodeToString(updated))
            }
        }
    }

    suspend fun transferGodownStock(
        companyId: String,
        item: ItemEntity,
        fromGodown: String,
        toGodown: String,
        qtySecondary: Double
    ) {
        require(qtySecondary > 0.0) { "Transfer quantity must be positive." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val fromExisting = itemDao.getGodownStock(companyId, item.id, fromGodown)?.qtySecondary ?: item.stockInSecondaryUnits
            val toExisting = itemDao.getGodownStock(companyId, item.id, toGodown)?.qtySecondary ?: 0.0
            itemDao.upsertGodownStock(GodownStockEntity(companyId, item.id, fromGodown, round2((fromExisting - qtySecondary).coerceAtLeast(0.0)), now))
            itemDao.upsertGodownStock(GodownStockEntity(companyId, item.id, toGodown, round2(toExisting + qtySecondary), now))
        }
    }

    suspend fun runBomProduction(
        companyId: String,
        recipeName: String,
        rawItem: ItemEntity,
        rawQtyUsed: Double,
        finishedItem: ItemEntity,
        finishedQtyProduced: Double,
        byProductItem: ItemEntity?,
        byProductQtyProduced: Double
    ) {
        val now = System.currentTimeMillis()
        val deviceId = prefs.getOrCreateDeviceId()
        db.withTransaction {
            bomDao.upsert(
                BomRecipeEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    name = recipeName.ifBlank { "${rawItem.name} -> ${finishedItem.name}" },
                    rawItemId = rawItem.id,
                    rawItemName = rawItem.name,
                    rawQtyPerBatch = rawQtyUsed,
                    finishedItemId = finishedItem.id,
                    finishedItemName = finishedItem.name,
                    finishedQtyPerBatch = finishedQtyProduced,
                    byProductItemId = byProductItem?.id,
                    byProductItemName = byProductItem?.name ?: "",
                    byProductQtyPerBatch = byProductQtyProduced,
                    updatedAt = now
                )
            )
            itemDao.adjustStock(rawItem.id, -rawQtyUsed, now)
            itemDao.adjustStock(finishedItem.id, finishedQtyProduced, now)
            if (byProductItem != null && byProductQtyProduced > 0.0) {
                itemDao.adjustStock(byProductItem.id, byProductQtyProduced, now)
            }
            listOfNotNull(rawItem.id, finishedItem.id, byProductItem?.id).forEach { id ->
                itemDao.getItemById(id)?.let { updated ->
                    appendSyncEvent(updated.id, SyncEntityTypes.ITEM, now, deviceId, false, json.encodeToString(updated))
                }
            }
        }
    }

    suspend fun bulkUpdateGstAndRates(companyId: String, newGstPercent: Double, percentChange: Double) {
        val now = System.currentTimeMillis()
        val multiplier = 1.0 + (percentChange / 100.0)
        itemDao.bulkUpdateGstAndRates(companyId, newGstPercent.coerceIn(0.0, 28.0), multiplier.coerceAtLeast(0.1), now)
    }

    suspend fun loadIndustryTemplate(companyId: String, industryName: String): Int {
        val templates = EzyCalculators.industryTemplates[industryName].orEmpty()
        for (tpl in templates) {
            upsertItem(
                companyId = companyId,
                name = tpl.name,
                hindiName = tpl.hindiName,
                barcode = "",
                hsnCode = tpl.hsnCode,
                primaryUnit = tpl.primaryUnit,
                secondaryUnit = tpl.secondaryUnit,
                conversionFactor = tpl.factor,
                saleRatePrimary = round2(tpl.saleRateSecondary * tpl.factor),
                saleRateSecondary = tpl.saleRateSecondary,
                purchaseRateSecondary = tpl.purchaseRateSecondary,
                gstRatePercent = tpl.gstPercent,
                stockInSecondaryUnits = tpl.factor * 3.0,
                lowStockThreshold = tpl.factor
            )
        }
        return templates.size
    }

    suspend fun postRokadEntry(
        companyId: String,
        entryDate: String,
        bookType: String = "ROKAD",
        flowType: String,
        party: PartyEntity?,
        walkInName: String,
        amount: Double,
        discountOrExpense: Double,
        paymentMode: String,
        narration: String,
        attachmentUri: String = "",
        referenceInvoiceId: String? = null,
        editingEntryId: String? = null
    ): RokadEntryEntity {
        assertNotFrozen(entryDate)
        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val entryId = editingEntryId ?: UUID.randomUUID().toString()
        val safeAmount = round2(amount.coerceAtLeast(0.0))
        val safeExtra = round2(discountOrExpense.coerceAtLeast(0.0))
        val resolvedPartyName = party?.name ?: walkInName.ifBlank { if (bookType == "HOLAYTI") "Petty Cash" else "Cash Counter" }

        // If editing an existing entry, reverse prior impact first atomically inside transaction
        val oldEntry = editingEntryId?.let { rokadDao.getEntryById(it) }

        val rokadEntry = RokadEntryEntity(
            id = entryId,
            companyId = companyId,
            entryDate = entryDate,
            timestamp = oldEntry?.timestamp ?: now,
            bookType = bookType,
            flowType = flowType,
            partyId = party?.id,
            partyName = resolvedPartyName,
            amount = safeAmount,
            discountOrExpense = safeExtra,
            paymentMode = paymentMode,
            narration = narration.trim(),
            attachmentUri = attachmentUri,
            referenceInvoiceId = referenceInvoiceId ?: oldEntry?.referenceInvoiceId,
            updatedAt = now,
            deviceId = deviceId,
            isDeleted = false
        )

        val liquidityAccount = if (bookType == "HOLAYTI") {
            "HOLAYTI_PETTY_CASH"
        } else if (paymentMode == "CASH") {
            "CASH_IN_HAND"
        } else {
            "UPI_BANK"
        }
        val voucherType = "${bookType}_$flowType"
        val journals = buildRokadJournals(
            companyId = companyId,
            entryId = entryId,
            voucherType = voucherType,
            entryDate = entryDate,
            now = now,
            flowType = flowType,
            party = party,
            resolvedPartyName = resolvedPartyName,
            safeAmount = safeAmount,
            safeExtra = safeExtra,
            paymentMode = paymentMode,
            liquidityAccount = liquidityAccount,
            narration = narration,
            deviceId = deviceId
        )

        db.withTransaction {
            if (oldEntry != null) {
                reverseRokadPartyImpact(oldEntry, now)
                journalDao.softDeleteByVoucher(oldEntry.id, now)
            }
            rokadDao.upsert(rokadEntry)
            journalDao.insertAll(journals)

            if (party != null) {
                val balanceDelta = if (flowType == "JAMA") {
                    -round2(safeAmount + safeExtra)
                } else {
                    round2(safeAmount)
                }
                partyDao.adjustBalance(party.id, balanceDelta, now)
                partyDao.getPartyById(party.id)?.let { updatedParty ->
                    appendSyncEvent(updatedParty.id, SyncEntityTypes.PARTY, now, deviceId, false, json.encodeToString(updatedParty))
                }
            }

            appendSyncEvent(rokadEntry.id, SyncEntityTypes.ROKAD_ENTRY, now, deviceId, false, json.encodeToString(rokadEntry))
        }
        return rokadEntry
    }

    suspend fun deleteRokadEntry(entryId: String) {
        val existing = rokadDao.getEntryById(entryId) ?: return
        assertNotFrozen(existing.entryDate)
        val settings = prefs.settingsFlow.first()
        if (!settings.userRole.canDeleteEntries) {
            error("Role '${settings.userRole.displayName}' does not have permission to delete entries.")
        }
        val now = System.currentTimeMillis()
        val deviceId = prefs.getOrCreateDeviceId()
        db.withTransaction {
            reverseRokadPartyImpact(existing, now)
            rokadDao.softDelete(existing.id, now)
            journalDao.softDeleteByVoucher(existing.id, now)
            val deletedCopy = existing.copy(isDeleted = true, updatedAt = now, deviceId = deviceId)
            appendSyncEvent(deletedCopy.id, SyncEntityTypes.ROKAD_ENTRY, now, deviceId, true, json.encodeToString(deletedCopy))
            existing.partyId?.let { pid ->
                partyDao.getPartyById(pid)?.let { updatedParty ->
                    appendSyncEvent(updatedParty.id, SyncEntityTypes.PARTY, now, deviceId, false, json.encodeToString(updatedParty))
                }
            }
        }
    }

    /** One-tap "Clear Party Account" settlement */
    suspend fun clearPartyAccount(companyId: String, party: PartyEntity, paymentMode: String) {
        val bal = round2(party.currentBalance)
        if (kotlin.math.abs(bal) < 0.01) return
        val flowType = if (bal > 0.0) "JAMA" else "NAAM"
        postRokadEntry(
            companyId = companyId,
            entryDate = Formatters.todayIso(),
            bookType = "ROKAD",
            flowType = flowType,
            party = party,
            walkInName = party.name,
            amount = kotlin.math.abs(bal),
            discountOrExpense = 0.0,
            paymentMode = paymentMode,
            narration = "Full & Final Account Settlement (Clear Khata)"
        )
    }

    private suspend fun reverseRokadPartyImpact(oldEntry: RokadEntryEntity, now: Long) {
        val pid = oldEntry.partyId ?: return
        val reverseDelta = if (oldEntry.flowType == "JAMA") {
            round2(oldEntry.amount + oldEntry.discountOrExpense)
        } else {
            -round2(oldEntry.amount)
        }
        partyDao.adjustBalance(pid, reverseDelta, now)
    }

    private fun buildRokadJournals(
        companyId: String,
        entryId: String,
        voucherType: String,
        entryDate: String,
        now: Long,
        flowType: String,
        party: PartyEntity?,
        resolvedPartyName: String,
        safeAmount: Double,
        safeExtra: Double,
        paymentMode: String,
        liquidityAccount: String,
        narration: String,
        deviceId: String
    ): List<JournalEntryEntity> {
        val journals = mutableListOf<JournalEntryEntity>()
        if (flowType == "JAMA") {
            journals += JournalEntryEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                voucherId = entryId,
                voucherType = voucherType,
                entryDate = entryDate,
                timestamp = now,
                accountHead = liquidityAccount,
                partyId = party?.id,
                debit = safeAmount,
                credit = 0.0,
                narration = "Jama from $resolvedPartyName ($paymentMode)",
                updatedAt = now,
                deviceId = deviceId
            )
            if (safeExtra > 0.0) {
                journals += JournalEntryEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    voucherId = entryId,
                    voucherType = voucherType,
                    entryDate = entryDate,
                    timestamp = now,
                    accountHead = "DISCOUNT_ALLOWED",
                    partyId = party?.id,
                    debit = safeExtra,
                    credit = 0.0,
                    narration = "Kasar / Discount to $resolvedPartyName",
                    updatedAt = now,
                    deviceId = deviceId
                )
            }
            journals += JournalEntryEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                voucherId = entryId,
                voucherType = voucherType,
                entryDate = entryDate,
                timestamp = now,
                accountHead = if (party != null) "PARTY_ACCOUNT" else "MISC_INCOME",
                partyId = party?.id,
                debit = 0.0,
                credit = round2(safeAmount + safeExtra),
                narration = narration.ifBlank { "Jama Received ($paymentMode)" },
                updatedAt = now,
                deviceId = deviceId
            )
        } else {
            journals += JournalEntryEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                voucherId = entryId,
                voucherType = voucherType,
                entryDate = entryDate,
                timestamp = now,
                accountHead = if (party != null) "PARTY_ACCOUNT" else "SHOP_EXPENSE",
                partyId = party?.id,
                debit = safeAmount,
                credit = 0.0,
                narration = narration.ifBlank { "Naam Paid ($paymentMode)" },
                updatedAt = now,
                deviceId = deviceId
            )
            if (safeExtra > 0.0) {
                journals += JournalEntryEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    voucherId = entryId,
                    voucherType = voucherType,
                    entryDate = entryDate,
                    timestamp = now,
                    accountHead = "SHOP_EXPENSE",
                    partyId = party?.id,
                    debit = safeExtra,
                    credit = 0.0,
                    narration = "Extra Expense ($resolvedPartyName)",
                    updatedAt = now,
                    deviceId = deviceId
                )
            }
            journals += JournalEntryEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                voucherId = entryId,
                voucherType = voucherType,
                entryDate = entryDate,
                timestamp = now,
                accountHead = liquidityAccount,
                partyId = party?.id,
                debit = 0.0,
                credit = round2(safeAmount + safeExtra),
                narration = "Naam to $resolvedPartyName ($paymentMode)",
                updatedAt = now,
                deviceId = deviceId
            )
        }
        return journals
    }

    suspend fun postQuickBill(
        companyId: String,
        voucherType: String, // SALE, PURCHASE, INVENTORY_ONLY
        party: PartyEntity?,
        walkInName: String,
        walkInPhone: String,
        lines: List<BillLineDraft>,
        isInterstate: Boolean,
        isTaxInclusive: Boolean,
        isRcm: Boolean,
        billDiscount: Double,
        freightLabourCharge: Double,
        paidAmount: Double,
        paymentMode: String,
        cashTendered: Double,
        attachmentUri: String = ""
    ): Pair<InvoiceEntity, List<InvoiceLineEntity>> {
        val today = Formatters.todayIso()
        assertNotFrozen(today)
        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val invoiceId = UUID.randomUUID().toString()
        val nextNum = invoiceDao.countInvoices(companyId) + 101
        val prefix = when (voucherType) {
            "PURCHASE" -> "PUR"
            "INVENTORY_ONLY" -> "STK"
            else -> "RK"
        }
        val invoiceNumber = "$prefix-$nextNum"

        val totals = GstCalculator.computeBillTotals(
            lines = lines,
            isInterstate = isInterstate,
            isTaxInclusive = isTaxInclusive,
            isRcm = isRcm,
            billDiscount = billDiscount,
            freightLabourCharge = freightLabourCharge,
            paidAmount = paidAmount,
            cashTendered = cashTendered
        )

        val safePaid = if (voucherType == "INVENTORY_ONLY") 0.0 else round2(paidAmount.coerceIn(0.0, totals.grandTotal))
        val partyName = party?.name ?: walkInName.ifBlank { if (voucherType == "PURCHASE") "Cash Supplier" else "Cash Customer" }
        val partyPhone = party?.phone?.ifBlank { walkInPhone } ?: walkInPhone
        val prevBalance = party?.currentBalance ?: 0.0

        val invoice = InvoiceEntity(
            id = invoiceId,
            companyId = companyId,
            voucherType = voucherType,
            invoiceNumber = invoiceNumber,
            invoiceDate = today,
            timestamp = now,
            partyId = party?.id,
            partyName = partyName,
            partyPhone = partyPhone,
            partyGstin = party?.gstin ?: "",
            isInterstate = isInterstate,
            isTaxInclusive = isTaxInclusive,
            isRcm = isRcm,
            subtotal = totals.subtotal,
            discountAmount = totals.discountAmount,
            freightLabourCharge = totals.freightLabourCharge,
            cgstTotal = totals.cgstTotal,
            sgstTotal = totals.sgstTotal,
            igstTotal = totals.igstTotal,
            roundOff = totals.roundOff,
            grandTotal = totals.grandTotal,
            paidAmount = safePaid,
            paymentMode = paymentMode,
            cashTendered = round2(cashTendered),
            cashReturnChange = totals.cashReturnChange,
            previousBalanceSnapshot = prevBalance,
            attachmentUri = attachmentUri,
            updatedAt = now,
            deviceId = deviceId,
            isDeleted = false
        )

        val adjustedLines = lines.map { it.copy(isTaxInclusive = isTaxInclusive) }
        val lineEntities = adjustedLines.map { draft ->
            InvoiceLineEntity(
                id = UUID.randomUUID().toString(),
                invoiceId = invoiceId,
                itemId = draft.itemId,
                itemName = draft.itemName,
                hsnCode = draft.hsnCode,
                talpatiExpression = draft.talpatiExpression,
                pieceCount = draft.pieceCount,
                computedQty = draft.computedQty,
                unitName = draft.activeUnitName,
                isPrimaryUnit = draft.isPrimaryUnit,
                conversionFactor = draft.conversionFactor,
                rate = draft.rate,
                gstRatePercent = draft.gstRatePercent,
                taxableAmount = draft.taxableAmount,
                gstAmount = draft.gstAmount,
                lineTotal = draft.lineTotal
            )
        }

        val journals = mutableListOf<JournalEntryEntity>()
        if (voucherType != "INVENTORY_ONLY") {
            val isPurchase = voucherType == "PURCHASE"
            val partyHead = if (party != null) "PARTY_ACCOUNT" else if (paymentMode == "CASH") "CASH_IN_HAND" else "UPI_BANK"
            journals += JournalEntryEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                voucherId = invoiceId,
                voucherType = if (isPurchase) "PURCHASE_INVOICE" else "SALE_INVOICE",
                entryDate = today,
                timestamp = now,
                accountHead = partyHead,
                partyId = party?.id,
                debit = if (isPurchase) 0.0 else totals.grandTotal,
                credit = if (isPurchase) totals.grandTotal else 0.0,
                narration = "${if (isPurchase) "Purchase" else "Bill"} $invoiceNumber (${lines.size} items)",
                updatedAt = now,
                deviceId = deviceId
            )
            journals += JournalEntryEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                voucherId = invoiceId,
                voucherType = if (isPurchase) "PURCHASE_INVOICE" else "SALE_INVOICE",
                entryDate = today,
                timestamp = now,
                accountHead = if (isPurchase) "PURCHASE_ACCOUNT" else "SALES_REVENUE",
                partyId = party?.id,
                debit = if (isPurchase) totals.subtotal else 0.0,
                credit = if (isPurchase) 0.0 else totals.subtotal,
                narration = "$invoiceNumber taxable",
                updatedAt = now,
                deviceId = deviceId
            )
            if (totals.freightLabourCharge > 0.0) {
                journals += JournalEntryEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    voucherId = invoiceId,
                    voucherType = if (isPurchase) "PURCHASE_INVOICE" else "SALE_INVOICE",
                    entryDate = today,
                    timestamp = now,
                    accountHead = "FREIGHT_INCOME",
                    partyId = party?.id,
                    debit = if (isPurchase) totals.freightLabourCharge else 0.0,
                    credit = if (isPurchase) 0.0 else totals.freightLabourCharge,
                    narration = "Freight/Hamali $invoiceNumber",
                    updatedAt = now,
                    deviceId = deviceId
                )
            }
        }

        db.withTransaction {
            invoiceDao.upsertInvoice(invoice)
            invoiceDao.upsertLines(lineEntities)
            if (journals.isNotEmpty()) journalDao.insertAll(journals)

            for (line in lineEntities) {
                val baseQty = if (line.isPrimaryUnit) line.computedQty * line.conversionFactor else line.computedQty
                val stockDelta = if (voucherType == "PURCHASE") baseQty else -baseQty
                itemDao.adjustStock(line.itemId, stockDelta, now)
                itemDao.getItemById(line.itemId)?.let { updatedItem ->
                    appendSyncEvent(updatedItem.id, SyncEntityTypes.ITEM, now, deviceId, false, json.encodeToString(updatedItem))
                }
                if (party != null) {
                    itemDao.upsertPartyItemRate(
                        PartyItemRateEntity(party.id, line.itemId, line.rate, line.unitName, line.isPrimaryUnit, now)
                    )
                }
            }

            if (party != null && voucherType != "INVENTORY_ONLY") {
                val balDelta = if (voucherType == "PURCHASE") -totals.grandTotal else totals.grandTotal
                partyDao.adjustBalance(party.id, balDelta, now)
                partyDao.getPartyById(party.id)?.let { updatedParty ->
                    appendSyncEvent(updatedParty.id, SyncEntityTypes.PARTY, now, deviceId, false, json.encodeToString(updatedParty))
                }
            }

            appendSyncEvent(
                id = invoice.id,
                entityType = SyncEntityTypes.INVOICE,
                updatedAt = now,
                deviceId = deviceId,
                isDeleted = false,
                payload = json.encodeToString(InvoiceWithLinesPayload(invoice, lineEntities))
            )
        }

        if (safePaid > 0.0 && voucherType != "INVENTORY_ONLY") {
            postRokadEntry(
                companyId = companyId,
                entryDate = today,
                bookType = "ROKAD",
                flowType = if (voucherType == "PURCHASE") "NAAM" else "JAMA",
                party = party,
                walkInName = partyName,
                amount = safePaid,
                discountOrExpense = 0.0,
                paymentMode = paymentMode,
                narration = "Against $invoiceNumber",
                referenceInvoiceId = invoice.id
            )
        }

        return invoice to lineEntities
    }

    // --- Reminders & To-Do ---
    suspend fun addReminderTodo(
        companyId: String,
        title: String,
        partyName: String,
        amount: Double,
        dueDateIso: String,
        kind: String
    ) {
        val now = System.currentTimeMillis()
        val deviceId = prefs.getOrCreateDeviceId()
        val item = ReminderTodoEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            title = title.trim(),
            partyName = partyName.trim(),
            amount = round2(amount),
            dueDateIso = dueDateIso.ifBlank { Formatters.todayIso() },
            kind = kind,
            updatedAt = now,
            deviceId = deviceId
        )
        db.withTransaction {
            reminderDao.upsert(item)
            appendSyncEvent(item.id, SyncEntityTypes.REMINDER_TODO, now, deviceId, false, json.encodeToString(item))
        }
    }

    suspend fun toggleReminderComplete(id: String, done: Boolean) {
        reminderDao.setCompleted(id, done, System.currentTimeMillis())
    }

    suspend fun deleteReminder(id: String) {
        reminderDao.softDelete(id, System.currentTimeMillis())
    }

    // --- Deterministic Last-Write-Wins Event Replay ---
    suspend fun applyIncomingSyncEvents(events: List<SyncEventDto>): Int {
        var appliedCount = 0
        db.withTransaction {
            for (dto in events.sortedBy { it.updatedAt }) {
                val existing = syncEventDao.getEventById(dto.id)
                val shouldApply = existing == null ||
                    dto.updatedAt > existing.updatedAt ||
                    (dto.updatedAt == existing.updatedAt && dto.deviceId > existing.deviceId)

                if (!shouldApply) continue

                val projected = runCatching {
                    when (dto.entityType) {
                        SyncEntityTypes.COMPANY -> {
                            val company = json.decodeFromString<CompanyEntity>(dto.payload)
                                .copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                            companyDao.upsert(company)
                            true
                        }
                        SyncEntityTypes.PARTY -> {
                            val party = json.decodeFromString<PartyEntity>(dto.payload)
                                .copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                            partyDao.upsert(party)
                            true
                        }
                        SyncEntityTypes.ITEM -> {
                            val item = json.decodeFromString<ItemEntity>(dto.payload)
                                .copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                            itemDao.upsert(item)
                            true
                        }
                        SyncEntityTypes.ROKAD_ENTRY -> {
                            val entry = json.decodeFromString<RokadEntryEntity>(dto.payload)
                                .copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                            rokadDao.upsert(entry)
                            true
                        }
                        SyncEntityTypes.INVOICE -> {
                            val bundle = json.decodeFromString<InvoiceWithLinesPayload>(dto.payload)
                            invoiceDao.upsertInvoice(
                                bundle.invoice.copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                            )
                            invoiceDao.upsertLines(bundle.lines)
                            true
                        }
                        SyncEntityTypes.JOURNAL_ENTRY -> {
                            val journal = json.decodeFromString<JournalEntryEntity>(dto.payload)
                                .copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                            journalDao.insertAll(listOf(journal))
                            true
                        }
                        SyncEntityTypes.REMINDER_TODO -> {
                            val rem = json.decodeFromString<ReminderTodoEntity>(dto.payload)
                                .copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                            reminderDao.upsert(rem)
                            true
                        }
                        else -> false
                    }
                }.getOrDefault(false)

                if (projected) {
                    syncEventDao.upsertEvent(dto.toEntity(syncedRemote = true))
                    appliedCount++
                }
            }
        }
        return appliedCount
    }

    private suspend fun appendSyncEvent(
        id: String,
        entityType: String,
        updatedAt: Long,
        deviceId: String,
        isDeleted: Boolean,
        payload: String
    ) {
        syncEventDao.upsertEvent(
            SyncEventEntity(
                id = id,
                entityType = entityType,
                updatedAt = updatedAt,
                deviceId = deviceId,
                isDeleted = isDeleted,
                payload = payload,
                syncedRemote = false
            )
        )
    }

    suspend fun loadSampleKiranaData(companyId: String) {
        ensureDefaultCompanyExists()
        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val today = Formatters.todayIso()
        val daysAgo38 = now - TimeUnit.DAYS.toMillis(38)
        val daysAgo67 = now - TimeUnit.DAYS.toMillis(67)
        val daysAgo5 = now - TimeUnit.DAYS.toMillis(5)

        val p1 = PartyEntity(
            id = "party-sharma-$companyId", companyId = companyId,
            name = "Sharma Kirana Stores", nickname = "Sharma Ji", phone = "9829011223",
            gstin = "08AAACS4521K1Z8", address = "Johari Bazaar, Jaipur", cityArea = "Johari Bazaar",
            stateName = "Rajasthan", partyType = "CUSTOMER",
            openingBalance = 18500.0, currentBalance = 18500.0, lastTransactionAt = daysAgo38,
            updatedAt = now, deviceId = deviceId
        )
        val p2 = PartyEntity(
            id = "party-bharat-$companyId", companyId = companyId,
            name = "Bharat Provision & Sweets", nickname = "Bittu Bhai", phone = "9414055667",
            gstin = "08BBBPB8901D1Z2", address = "MI Road, Jaipur", cityArea = "MI Road",
            stateName = "Rajasthan", partyType = "CUSTOMER",
            openingBalance = 42750.0, currentBalance = 42750.0, lastTransactionAt = daysAgo67,
            updatedAt = now, deviceId = deviceId
        )
        val p3 = PartyEntity(
            id = "party-mahavir-$companyId", companyId = companyId,
            name = "Mahavir Wholesale Mill", nickname = "Seth Ji", phone = "9829199887",
            gstin = "08AAACM7721Q1Z5", address = "Chandpole Mandi", cityArea = "Chandpole Mandi",
            stateName = "Rajasthan", partyType = "SUPPLIER",
            openingBalance = -26000.0, currentBalance = -26000.0, lastTransactionAt = daysAgo5,
            updatedAt = now, deviceId = deviceId
        )
        val p4 = PartyEntity(
            id = "party-gupta-$companyId", companyId = companyId,
            name = "Gupta General Mart", nickname = "Raju Gupta", phone = "9784522331",
            gstin = "", address = "Vaishali Nagar", cityArea = "Vaishali Nagar",
            stateName = "Rajasthan", dealerType = "UNREGISTERED", partyType = "CUSTOMER",
            openingBalance = 6400.0, currentBalance = 6400.0, lastTransactionAt = daysAgo5,
            updatedAt = now, deviceId = deviceId
        )

        val items = listOf(
            ItemEntity(
                id = "item-oil-$companyId", companyId = companyId,
                name = "Kachi Ghani Mustard Oil 1L", hindiName = "सरसों तेल 1L",
                barcode = "8901058001234", hsnCode = "1514",
                primaryUnit = "Tin", secondaryUnit = "Pouch", conversionFactor = 15.0,
                saleRatePrimary = 2250.0, saleRateSecondary = 158.0, purchaseRateSecondary = 142.0,
                gstRatePercent = 5.0, stockInSecondaryUnits = 112.0, lowStockThreshold = 20.0,
                godownName = "Main Shop", updatedAt = now, deviceId = deviceId
            ),
            ItemEntity(
                id = "item-rice-$companyId", companyId = companyId,
                name = "Royal Basmati Rice (Kg)", hindiName = "रॉयल बासमती चावल",
                barcode = "8901491102018", hsnCode = "1006",
                primaryUnit = "Bag", secondaryUnit = "Kg", conversionFactor = 25.0,
                saleRatePrimary = 2750.0, saleRateSecondary = 115.0, purchaseRateSecondary = 98.0,
                gstRatePercent = 5.0, stockInSecondaryUnits = 185.0, lowStockThreshold = 30.0,
                godownName = "Godown A", updatedAt = now, deviceId = deviceId
            ),
            ItemEntity(
                id = "item-parle-$companyId", companyId = companyId,
                name = "Parle-G Gold Pack", hindiName = "पार्ले-जी गोल्ड",
                barcode = "8901719125409", hsnCode = "1905",
                primaryUnit = "Box", secondaryUnit = "Pcs", conversionFactor = 24.0,
                saleRatePrimary = 216.0, saleRateSecondary = 10.0, purchaseRateSecondary = 8.2,
                gstRatePercent = 18.0, stockInSecondaryUnits = 18.0, lowStockThreshold = 24.0,
                godownName = "Main Shop", updatedAt = now, deviceId = deviceId
            ),
            ItemEntity(
                id = "item-dal-$companyId", companyId = companyId,
                name = "Desi Toor Dal Premium", hindiName = "देसी तूर दाल",
                barcode = "8904063210012", hsnCode = "0713",
                primaryUnit = "Katta", secondaryUnit = "Kg", conversionFactor = 30.0,
                saleRatePrimary = 4350.0, saleRateSecondary = 148.0, purchaseRateSecondary = 132.0,
                gstRatePercent = 0.0, stockInSecondaryUnits = 95.0, lowStockThreshold = 25.0,
                godownName = "Godown A", updatedAt = now, deviceId = deviceId
            )
        )

        db.withTransaction {
            listOf(p1, p2, p3, p4).forEach { party ->
                partyDao.upsert(party)
                appendSyncEvent(party.id, SyncEntityTypes.PARTY, now, deviceId, false, json.encodeToString(party))
            }
            items.forEach { item ->
                itemDao.upsert(item)
                itemDao.upsertGodownStock(GodownStockEntity(companyId, item.id, item.godownName, item.stockInSecondaryUnits, now))
                appendSyncEvent(item.id, SyncEntityTypes.ITEM, now, deviceId, false, json.encodeToString(item))
            }
            itemDao.upsertPartyItemRate(PartyItemRateEntity(p1.id, items[1].id, 112.0, "Kg", false, daysAgo5))
        }

        // Rokad Panna entries
        postRokadEntry(companyId, today, "ROKAD", "JAMA", p4, p4.name, 3200.0, 50.0, "CASH", "Takada cash + kasar")
        postRokadEntry(companyId, today, "ROKAD", "JAMA", null, "Morning Cash Counter", 4850.0, 0.0, "UPI", "Counter QR sales")
        postRokadEntry(companyId, today, "ROKAD", "NAAM", p3, p3.name, 5000.0, 0.0, "CASH", "Part payment Dal lot")
        postRokadEntry(companyId, today, "ROKAD", "NAAM", null, "Tempo Hammali", 350.0, 0.0, "CASH", "Unloading labour")

        // Holayti (Petty Cash) entries
        postRokadEntry(companyId, today, "HOLAYTI", "JAMA", null, "Galla Opening Petty", 1500.0, 0.0, "CASH", "Daily Holayti float")
        postRokadEntry(companyId, today, "HOLAYTI", "NAAM", null, "Chai / Nashta Staff", 140.0, 0.0, "CASH", "Morning tea")
        postRokadEntry(companyId, today, "HOLAYTI", "NAAM", null, "Packing Tape & Twine", 210.0, 0.0, "CASH", "Shop supplies")

        // Sample GST Sale + Purchase Bills
        val saleLine = BillLineDraft(
            id = UUID.randomUUID().toString(),
            itemId = items[1].id, itemName = items[1].name, hsnCode = items[1].hsnCode,
            talpatiExpression = "10+12.5+8", pieceCount = 3, computedQty = 30.5,
            primaryUnit = items[1].primaryUnit, secondaryUnit = items[1].secondaryUnit,
            conversionFactor = items[1].conversionFactor, isPrimaryUnit = false,
            rate = 112.0, gstRatePercent = 5.0
        )
        postQuickBill(companyId, "SALE", p1, p1.name, p1.phone, listOf(saleLine), false, false, false, 50.0, 80.0, 2000.0, "CASH", 2000.0)

        val purchaseLine = BillLineDraft(
            id = UUID.randomUUID().toString(),
            itemId = items[0].id, itemName = items[0].name, hsnCode = items[0].hsnCode,
            talpatiExpression = "2", pieceCount = 1, computedQty = 2.0,
            primaryUnit = items[0].primaryUnit, secondaryUnit = items[0].secondaryUnit,
            conversionFactor = items[0].conversionFactor, isPrimaryUnit = true,
            rate = 2130.0, gstRatePercent = 5.0
        )
        postQuickBill(companyId, "PURCHASE", p3, p3.name, p3.phone, listOf(purchaseLine), false, false, false, 0.0, 120.0, 1500.0, "BANK", 0.0)

        // Reminders
        addReminderTodo(companyId, "Collect overdue Takada from Bittu Bhai", p2.name, 42750.0, today, "PAYMENT_REMINDER")
        addReminderTodo(companyId, "Reorder Parle-G Gold Box (Low Stock)", "", 0.0, today, "TODO")
    }
}
