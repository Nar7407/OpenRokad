package com.example.domain.repository

import androidx.room.withTransaction
import com.example.data.auth.GoogleAuthManager
import com.example.data.local.PreferencesManager
import com.example.data.local.RokadDatabase
import com.example.data.local.entity.BomRecipeEntity
import com.example.data.local.entity.CompanyEntity
import com.example.data.local.entity.GodownStockEntity
import com.example.data.local.entity.HoldBillCartEntity
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.InvoiceLineEntity
import com.example.data.local.entity.InvoiceWithLinesPayload
import com.example.data.local.entity.ItemEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.PartyEntity
import com.example.data.local.entity.PartyItemRateEntity
import com.example.data.local.entity.ReminderTodoEntity
import com.example.data.local.entity.RokadEntryEntity
import com.example.data.local.entity.ShopInviteEntity
import com.example.data.local.entity.ShopMemberEntity
import com.example.data.local.entity.StaffPayrollEntity
import com.example.data.local.entity.SyncEntityTypes
import com.example.data.local.entity.SyncEventDto
import com.example.data.local.entity.SyncEventEntity
import com.example.data.local.entity.toEntity
import com.example.domain.util.BillLineDraft
import com.example.domain.util.FootwearUtils
import com.example.domain.util.Formatters
import com.example.domain.util.GstCalculator
import com.example.domain.util.GstinValidator
import com.example.domain.util.round2
import com.example.data.local.dao.HistoricalDealRate
import com.example.domain.util.EzyCalculators
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class DataHealthIssue(
    val category: String, // CASH_MISMATCH, PARTY_DRIFT, NEGATIVE_STOCK, MISSING_HSN, INVALID_GSTIN
    val severity: String, // ERROR, WARNING
    val title: String,
    val detail: String,
    val titleHi: String = "",
    val detailHi: String = ""
)

data class DataHealthReport(
    val checkedAt: Long = System.currentTimeMillis(),
    val cashExpected: Double = 0.0,
    val cashFromJournals: Double = 0.0,
    val cashMismatchDelta: Double = 0.0,
    val partyDriftCount: Int = 0,
    val negativeStockCount: Int = 0,
    val missingHsnCount: Int = 0,
    val missingGstinCount: Int = 0,
    val negativeCashDayCount: Int = 0,
    val zeroBillCount: Int = 0,
    val duplicateVoucherCount: Int = 0,
    val totalSyncEvents: Int = 0,
    val issues: List<DataHealthIssue> = emptyList()
) {
    val isHealthy: Boolean get() = issues.isEmpty()
}

@Singleton
class AccountingRepository @Inject constructor(
    private val db: RokadDatabase,
    private val prefs: PreferencesManager,
    private val authManager: GoogleAuthManager,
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
    private val shopMemberDao = db.shopMemberDao()
    private val shopInviteDao = db.shopInviteDao()
    private val holdBillCartDao = db.holdBillCartDao()
    private val staffPayrollDao = db.staffPayrollDao()

    fun observeCompanies(): Flow<List<CompanyEntity>> = companyDao.observeCompanies()
    fun observeShopMembers(shopId: String): Flow<List<ShopMemberEntity>> = shopMemberDao.observeMembersForShop(shopId)
    fun observeShopInvites(shopId: String): Flow<List<ShopInviteEntity>> = shopInviteDao.observeInvitesForShop(shopId)
    fun observeHoldCarts(companyId: String): Flow<List<HoldBillCartEntity>> = holdBillCartDao.observeCarts(companyId)
    fun observeStaffPayroll(companyId: String): Flow<List<StaffPayrollEntity>> = staffPayrollDao.observePayroll(companyId)
    suspend fun saveHoldCart(cart: HoldBillCartEntity) = holdBillCartDao.upsert(cart)
    suspend fun deleteHoldCart(cartId: String) = holdBillCartDao.deleteById(cartId)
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
    fun observeAllCompanyRokad(companyId: String): Flow<List<RokadEntryEntity>> =
        rokadDao.observeAllCompanyEntries(companyId)
    fun observeUnsettledUchanti(companyId: String): Flow<List<RokadEntryEntity>> =
        rokadDao.observeUnsettledUchanti(companyId)
    fun observePriorCashDelta(companyId: String, dateIso: String, bookType: String): Flow<Double> =
        rokadDao.observePriorCashDelta(companyId, dateIso, bookType)
    fun observeInvoices(companyId: String): Flow<List<InvoiceEntity>> = invoiceDao.observeAllInvoices(companyId)
    fun observePartyDealHistory(companyId: String, partyId: String): Flow<List<HistoricalDealRate>> =
        invoiceDao.observePartyDealHistory(companyId, partyId)
    fun observeRecentPurchaseDeals(companyId: String): Flow<List<HistoricalDealRate>> =
        invoiceDao.observeRecentPurchaseDeals(companyId)
    suspend fun markInvoicePrinted(invoiceId: String) =
        invoiceDao.markInvoicePrinted(invoiceId, System.currentTimeMillis())
    fun observeJournals(companyId: String): Flow<List<JournalEntryEntity>> = journalDao.observeAllJournals(companyId)
    fun observePendingSyncCount(): Flow<Int> = syncEventDao.observePendingSyncCount()
    fun observePartyJournalEntries(partyId: String): Flow<List<JournalEntryEntity>> =
        journalDao.observePartyAccountEntries(partyId)
    fun observePartyRates(partyId: String): Flow<List<PartyItemRateEntity>> =
        itemDao.observePartyRates(partyId)

    suspend fun upsertPartyItemRateAndSync(
        partyId: String,
        itemId: String,
        rate: Double,
        unitName: String,
        isPrimaryUnit: Boolean
    ): PartyItemRateEntity {
        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val entry = PartyItemRateEntity(
            partyId = partyId,
            itemId = itemId,
            lastRate = round2(rate.coerceAtLeast(0.0)),
            lastUnitName = unitName,
            isPrimaryUnit = isPrimaryUnit,
            updatedAt = now
        )
        db.withTransaction {
            itemDao.upsertPartyItemRate(entry)
            appendSyncEvent(
                id = partyRateSyncId(partyId, itemId),
                entityType = SyncEntityTypes.PARTY_ITEM_RATE,
                updatedAt = now,
                deviceId = deviceId,
                isDeleted = false,
                payload = json.encodeToString(entry)
            )
        }
        return entry
    }

    suspend fun upsertShopMemberLocal(member: ShopMemberEntity) = shopMemberDao.upsert(member)
    suspend fun upsertShopMembersLocal(members: List<ShopMemberEntity>) = shopMemberDao.upsertAll(members)
    suspend fun upsertShopInviteLocal(invite: ShopInviteEntity) = shopInviteDao.upsert(invite)
    suspend fun upsertShopInvitesLocal(invites: List<ShopInviteEntity>) = shopInviteDao.upsertAll(invites)
    suspend fun deactivateShopInviteLocal(inviteId: String) = shopInviteDao.deactivateInvite(inviteId)

    suspend fun findItemByBarcode(companyId: String, barcode: String): ItemEntity? =
        itemDao.getItemByBarcode(companyId, barcode.trim())
    suspend fun getInvoiceLines(invoiceId: String): List<InvoiceLineEntity> = invoiceDao.getLinesForInvoice(invoiceId)

    suspend fun ensureDefaultCompanyExists() {
        val settings = prefs.settingsFlow.first()
        if (companyDao.getCompanyById(settings.activeCompanyId) == null) {
            val company = CompanyEntity(
                id = settings.activeCompanyId,
                name = settings.shopName.ifBlank { "My Business" },
                gstin = settings.shopGstin,
                phone = settings.shopPhone,
                address = settings.shopAddress,
                upiId = settings.shopUpiId,
                financialYear = settings.financialYear,
                openingCash = settings.baseOpeningCash,
                deviceId = prefs.getOrCreateDeviceId()
            )
            companyDao.upsert(company)
        }
    }

    suspend fun completeInitialCompanySetup(
        shopName: String,
        gstin: String,
        financialYear: String,
        openingCash: Double
    ) {
        val settings = prefs.settingsFlow.first()
        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val cleanName = shopName.trim().ifBlank { "My Business" }
        val cleanGstin = gstin.trim().uppercase()
        val cleanFy = financialYear.trim().ifBlank { "2026-27" }
        val cleanOpening = round2(openingCash.coerceAtLeast(0.0))
        val existing = companyDao.getCompanyById(settings.activeCompanyId)
        val company = (existing ?: CompanyEntity(id = settings.activeCompanyId, name = cleanName)).copy(
            name = cleanName,
            gstin = cleanGstin,
            financialYear = cleanFy,
            openingCash = cleanOpening,
            updatedAt = now,
            deviceId = deviceId
        )
        db.withTransaction {
            companyDao.upsert(company)
            appendSyncEvent(company.id, SyncEntityTypes.COMPANY, now, deviceId, false, json.encodeToString(company))
        }
        prefs.completeCompanySetup(
            companyId = company.id,
            shopName = cleanName,
            gstin = cleanGstin,
            financialYear = cleanFy,
            openingCash = cleanOpening
        )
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
        val currentFy = prefs.settingsFlow.first().financialYear
        val company = CompanyEntity(
            id = "co-${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            gstin = gstin.trim().uppercase(),
            phone = phone.trim(),
            address = address.trim(),
            upiId = upiId.trim(),
            financialYear = currentFy,
            openingCash = round2(openingCash),
            updatedAt = now,
            deviceId = deviceId
        )
        db.withTransaction {
            companyDao.upsert(company)
            appendSyncEvent(company.id, SyncEntityTypes.COMPANY, now, deviceId, false, json.encodeToString(company))
        }
        prefs.setActiveCompany(
            companyId = company.id,
            name = company.name,
            gstin = company.gstin,
            phone = company.phone,
            address = company.address,
            upiId = company.upiId,
            openingCash = company.openingCash,
            financialYear = company.financialYear
        )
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
            openingCash = company.openingCash,
            financialYear = company.financialYear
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
        creditDaysLimit: Int = 15,
        monthlyInterestRate: Double = 1.5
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
            cityArea = cityArea.trim(),
            stateName = stateName.trim(),
            dealerType = dealerType,
            partyType = partyType,
            openingBalance = round2(openingBalance),
            currentBalance = round2((existing?.currentBalance ?: 0.0) + deltaOpening),
            lastTransactionAt = existing?.lastTransactionAt ?: now,
            creditDaysLimit = creditDaysLimit.coerceAtLeast(0),
            monthlyInterestRate = round2(monthlyInterestRate.coerceAtLeast(0.0)),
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

    /**
     * Posts a BYAJ_DEBIT (Interest Debit) voucher for a party.
     * Restricted to OWNER and ACCOUNTANT roles; writes double-entry journal rows, updates party receivable
     * balance, and queues both JOURNAL_ENTRY and PARTY events to sync_outbox for Supabase live sync.
     */
    suspend fun postByajDebitVoucher(
        companyId: String,
        party: PartyEntity,
        byajAmount: Double,
        monthlyRate: Double,
        asOfDateIso: String = Formatters.todayIso(),
        narration: String = ""
    ): JournalEntryEntity {
        val safeByaj = round2(byajAmount)
        require(safeByaj > 0.0) { "Byaj amount must be greater than ₹0." }
        assertNotFrozen(asOfDateIso)

        val settings = prefs.settingsFlow.first()
        if (!settings.effectiveAccess.canPostByaj) {
            error("Posting Byaj is restricted to Owner and Accountant roles.")
        }

        val now = System.currentTimeMillis()
        val deviceId = prefs.getOrCreateDeviceId()
        val voucherId = UUID.randomUUID().toString()
        val cleanNarration = narration.trim().ifBlank {
            "Byaj Interest @ ${Formatters.formatQty(monthlyRate)}%/mo up to ${Formatters.formatDisplayDate(asOfDateIso)}"
        }

        val partyDebitLeg = JournalEntryEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            voucherId = voucherId,
            voucherType = "BYAJ_DEBIT",
            entryDate = asOfDateIso,
            timestamp = now,
            accountHead = "PARTY_LEDGER",
            partyId = party.id,
            debit = safeByaj,
            credit = 0.0,
            narration = cleanNarration,
            updatedAt = now,
            deviceId = deviceId,
            isDeleted = false
        )
        val incomeCreditLeg = JournalEntryEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            voucherId = voucherId,
            voucherType = "BYAJ_DEBIT",
            entryDate = asOfDateIso,
            timestamp = now,
            accountHead = "BYAJ_INTEREST_INCOME",
            partyId = null,
            debit = 0.0,
            credit = safeByaj,
            narration = "$cleanNarration (${party.name})",
            updatedAt = now,
            deviceId = deviceId,
            isDeleted = false
        )

        db.withTransaction {
            journalDao.insertAll(listOf(partyDebitLeg, incomeCreditLeg))
            partyDao.adjustBalance(party.id, safeByaj, now)
            appendSyncEvent(
                id = partyDebitLeg.id,
                entityType = SyncEntityTypes.JOURNAL_ENTRY,
                updatedAt = now,
                deviceId = deviceId,
                isDeleted = false,
                payload = json.encodeToString(partyDebitLeg)
            )
            appendSyncEvent(
                id = incomeCreditLeg.id,
                entityType = SyncEntityTypes.JOURNAL_ENTRY,
                updatedAt = now,
                deviceId = deviceId,
                isDeleted = false,
                payload = json.encodeToString(incomeCreditLeg)
            )
            partyDao.getPartyById(party.id)?.let { updatedParty ->
                appendSyncEvent(
                    id = updatedParty.id,
                    entityType = SyncEntityTypes.PARTY,
                    updatedAt = now,
                    deviceId = deviceId,
                    isDeleted = false,
                    payload = json.encodeToString(updatedParty)
                )
            }
        }
        return partyDebitLeg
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
        isTaxInclusive: Boolean = false,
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
    ): ItemEntity {
        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val cleanSizeJson = FootwearUtils.encodeSizeStock(FootwearUtils.parseSizeStock(sizeStockJson))
        val effectiveStock = when {
            isServiceItem -> 0.0
            cleanSizeJson.isNotBlank() -> FootwearUtils.totalPairsFromJson(cleanSizeJson).toDouble()
            else -> round2(stockInSecondaryUnits)
        }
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
            wholesaleRate = round2(wholesaleRate),
            mrp = round2(mrp),
            purchaseRateSecondary = round2(purchaseRateSecondary),
            gstRatePercent = gstRatePercent.coerceIn(0.0, 28.0),
            isTaxInclusive = isTaxInclusive,
            stockInSecondaryUnits = effectiveStock,
            lowStockThreshold = lowStockThreshold.coerceAtLeast(0.0),
            godownName = godownName.ifBlank { "Main Shop" },
            trackSerials = trackSerials,
            isServiceItem = isServiceItem,
            isFixedAsset = isFixedAsset,
            gstSlabThreshold = gstSlabThreshold.coerceAtLeast(0.0),
            gstRateAboveThreshold = gstRateAboveThreshold.coerceIn(0.0, 28.0),
            brand = brand.trim(),
            articleNo = articleNo.trim().uppercase(),
            color = color.trim(),
            footwearGroup = footwearGroup.trim(),
            sizeStockJson = cleanSizeJson,
            pairsPerCarton = pairsPerCarton.coerceIn(1, 200),
            updatedAt = now,
            deviceId = deviceId,
            isDeleted = false
        )
        db.withTransaction {
            itemDao.upsert(item)
            if (!isServiceItem) {
                val godownRow = GodownStockEntity(companyId, item.id, item.godownName, item.stockInSecondaryUnits, now)
                itemDao.upsertGodownStock(godownRow)
                appendSyncEvent(
                    id = godownSyncId(companyId, item.id, item.godownName),
                    entityType = SyncEntityTypes.GODOWN_STOCK,
                    updatedAt = now,
                    deviceId = deviceId,
                    isDeleted = false,
                    payload = json.encodeToString(godownRow)
                )
            }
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
        val cleanFrom = fromGodown.trim().ifBlank { "Main Shop" }
        val cleanTo = toGodown.trim().ifBlank { "Main Shop" }
        require(!cleanFrom.equals(cleanTo, ignoreCase = true)) { "Source and destination godowns must be different." }
        val now = System.currentTimeMillis()
        val deviceId = prefs.getOrCreateDeviceId()
        db.withTransaction {
            val fromExisting = itemDao.getGodownStock(companyId, item.id, cleanFrom)?.qtySecondary ?: item.stockInSecondaryUnits
            val toExisting = itemDao.getGodownStock(companyId, item.id, cleanTo)?.qtySecondary ?: 0.0
            val updatedFrom = GodownStockEntity(companyId, item.id, cleanFrom, round2((fromExisting - qtySecondary).coerceAtLeast(0.0)), now)
            val updatedTo = GodownStockEntity(companyId, item.id, cleanTo, round2(toExisting + qtySecondary), now)
            itemDao.upsertGodownStock(updatedFrom)
            itemDao.upsertGodownStock(updatedTo)
            appendSyncEvent(
                id = godownSyncId(companyId, item.id, cleanFrom),
                entityType = SyncEntityTypes.GODOWN_STOCK,
                updatedAt = now,
                deviceId = deviceId,
                isDeleted = false,
                payload = json.encodeToString(updatedFrom)
            )
            appendSyncEvent(
                id = godownSyncId(companyId, item.id, cleanTo),
                entityType = SyncEntityTypes.GODOWN_STOCK,
                updatedAt = now,
                deviceId = deviceId,
                isDeleted = false,
                payload = json.encodeToString(updatedTo)
            )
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
        val recipe = BomRecipeEntity(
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
        db.withTransaction {
            bomDao.upsert(recipe)
            appendSyncEvent(recipe.id, SyncEntityTypes.BOM_RECIPE, now, deviceId, false, json.encodeToString(recipe))

            val stockChanges = buildList {
                add(rawItem to -rawQtyUsed)
                add(finishedItem to finishedQtyProduced)
                if (byProductItem != null && byProductQtyProduced > 0.0) {
                    add(byProductItem to byProductQtyProduced)
                }
            }
            for ((targetItem, delta) in stockChanges) {
                itemDao.adjustStock(targetItem.id, delta, now)
                val targetGodown = targetItem.godownName.ifBlank { "Main Shop" }
                val prevG = itemDao.getGodownStock(companyId, targetItem.id, targetGodown)?.qtySecondary
                    ?: targetItem.stockInSecondaryUnits
                val updatedGodown = GodownStockEntity(companyId, targetItem.id, targetGodown, round2(prevG + delta), now)
                itemDao.upsertGodownStock(updatedGodown)
                appendSyncEvent(
                    id = godownSyncId(companyId, targetItem.id, targetGodown),
                    entityType = SyncEntityTypes.GODOWN_STOCK,
                    updatedAt = now,
                    deviceId = deviceId,
                    isDeleted = false,
                    payload = json.encodeToString(updatedGodown)
                )
                itemDao.getItemById(targetItem.id)?.let { updated ->
                    appendSyncEvent(updated.id, SyncEntityTypes.ITEM, now, deviceId, false, json.encodeToString(updated))
                }
            }
        }
    }

    suspend fun bulkUpdateGstAndRates(companyId: String, newGstPercent: Double, percentChange: Double) {
        val now = System.currentTimeMillis()
        val deviceId = prefs.getOrCreateDeviceId()
        val multiplier = 1.0 + (percentChange / 100.0)
        db.withTransaction {
            itemDao.bulkUpdateGstAndRates(companyId, newGstPercent.coerceIn(0.0, 28.0), multiplier.coerceAtLeast(0.1), now)
            itemDao.getAllItemsSnapshot(companyId).forEach { updated ->
                appendSyncEvent(updated.id, SyncEntityTypes.ITEM, now, deviceId, false, json.encodeToString(updated))
            }
        }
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
        val settings = prefs.settingsFlow.first()
        if (settings.isAccessRevoked) {
            error("Your access to this shop has been revoked by the Owner.")
        }
        if (editingEntryId != null && !settings.effectiveAccess.canEditPostedBills) {
            error("Role '${settings.shopRole.displayLabel}' cannot edit posted entries.")
        }
        val deviceId = prefs.getOrCreateDeviceId()
        val actorEmail = authManager.currentActorEmail()
        val actorRole = settings.shopRole.wireValue
        val now = System.currentTimeMillis()
        val entryId = editingEntryId ?: UUID.randomUUID().toString()
        val safeAmount = round2(amount.coerceAtLeast(0.0))
        val safeExtra = round2(discountOrExpense.coerceAtLeast(0.0))
        val resolvedPartyName = party?.name ?: walkInName.ifBlank {
            when (bookType) {
                "HOLAYTI" -> "Petty Cash"
                "UCHANTI" -> "Staff / Counter Advance"
                else -> "Cash Counter"
            }
        }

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
            actorEmail = oldEntry?.actorEmail?.ifBlank { actorEmail } ?: actorEmail,
            actorRole = oldEntry?.actorRole?.ifBlank { actorRole } ?: actorRole,
            updatedAt = now,
            deviceId = deviceId,
            isDeleted = false
        )

        val liquidityAccount = when {
            bookType == "HOLAYTI" -> "HOLAYTI_PETTY_CASH"
            bookType == "UCHANTI" -> "UCHANTI_ADVANCE"
            paymentMode == "CASH" -> "CASH_IN_HAND"
            else -> "UPI_BANK"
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
        if (!settings.effectiveAccess.canDeletePostedBills) {
            error("Role '${settings.shopRole.displayLabel}' does not have permission to delete posted entries.")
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

    /**
     * One-tap `⇄ Swap Jama/Naam` on a Rokad row: flips Cash In <-> Cash Out, adjusts party balance
     * & double-entry journals atomically, and emits a `sync_events` delta.
     */
    suspend fun swapRokadEntryFlow(entryId: String): RokadEntryEntity {
        val existing = rokadDao.getEntryById(entryId) ?: error("Rokad entry not found.")
        val settings = prefs.settingsFlow.first()
        if (!settings.effectiveAccess.canEditPostedBills) {
            error("Swapping entries is locked for ${settings.shopRole.displayLabel} role.")
        }
        val flippedFlow = if (existing.flowType == "JAMA") "NAAM" else "JAMA"
        val party = existing.partyId?.let { partyDao.getPartyById(it) }
        return postRokadEntry(
            companyId = existing.companyId,
            entryDate = existing.entryDate,
            bookType = existing.bookType,
            flowType = flippedFlow,
            party = party,
            walkInName = existing.partyName,
            amount = existing.amount,
            discountOrExpense = existing.discountOrExpense,
            paymentMode = existing.paymentMode,
            narration = existing.narration,
            attachmentUri = existing.attachmentUri,
            referenceInvoiceId = existing.referenceInvoiceId,
            editingEntryId = existing.id
        )
    }

    /**
     * Header `Transfer Date` power tool: bulk-moves all Rokad/Holayti/Uchanti entries from
     * `fromDateIso` to `toDateIso`, updating journal dates and pushing `sync_events` for every row.
     */
    suspend fun bulkTransferRokadDate(
        companyId: String,
        bookType: String,
        fromDateIso: String,
        toDateIso: String
    ): Int {
        val cleanTo = toDateIso.trim()
        require(cleanTo.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Enter target date as YYYY-MM-DD." }
        require(fromDateIso != cleanTo) { "Target date must be different from current date." }
        assertNotFrozen(fromDateIso)
        assertNotFrozen(cleanTo)
        val settings = prefs.settingsFlow.first()
        if (!settings.effectiveAccess.canEditPostedBills) {
            error("Transferring dates is locked for ${settings.shopRole.displayLabel} role.")
        }

        val rows = rokadDao.getEntriesForDateSnapshot(companyId, fromDateIso, bookType)
        if (rows.isEmpty()) return 0

        val now = System.currentTimeMillis()
        val deviceId = prefs.getOrCreateDeviceId()

        db.withTransaction {
            for (row in rows) {
                val moved = row.copy(
                    entryDate = cleanTo,
                    updatedAt = now,
                    deviceId = deviceId
                )
                val party = row.partyId?.let { partyDao.getPartyById(it) }
                val liquidityAccount = when {
                    moved.bookType == "HOLAYTI" -> "HOLAYTI_PETTY_CASH"
                    moved.bookType == "UCHANTI" -> "UCHANTI_ADVANCE"
                    moved.paymentMode == "CASH" -> "CASH_IN_HAND"
                    else -> "UPI_BANK"
                }
                val rebuiltJournals = buildRokadJournals(
                    companyId = companyId,
                    entryId = moved.id,
                    voucherType = "${moved.bookType}_${moved.flowType}",
                    entryDate = cleanTo,
                    now = now,
                    flowType = moved.flowType,
                    party = party,
                    resolvedPartyName = moved.partyName,
                    safeAmount = moved.amount,
                    safeExtra = moved.discountOrExpense,
                    paymentMode = moved.paymentMode,
                    liquidityAccount = liquidityAccount,
                    narration = moved.narration,
                    deviceId = deviceId
                )
                rokadDao.upsert(moved)
                journalDao.softDeleteByVoucher(moved.id, now)
                journalDao.insertAll(rebuiltJournals)
                appendSyncEvent(
                    id = moved.id,
                    entityType = SyncEntityTypes.ROKAD_ENTRY,
                    updatedAt = now,
                    deviceId = deviceId,
                    isDeleted = false,
                    payload = json.encodeToString(moved)
                )
            }
        }
        return rows.size
    }

    suspend fun postQuickBill(
        companyId: String,
        voucherType: String, // SALE, PURCHASE, ESTIMATE, CHALLAN, INVENTORY_ONLY
        party: PartyEntity?,
        walkInName: String,
        walkInPhone: String,
        lines: List<BillLineDraft>,
        isInterstate: Boolean,
        isTaxInclusive: Boolean,
        isRcm: Boolean,
        billDiscount: Double,
        freightLabourCharge: Double = 0.0,
        freightAmount: Double = freightLabourCharge,
        hamaliAmount: Double = 0.0,
        mandiTaxAmount: Double = 0.0,
        brokerageAmount: Double = 0.0,
        paidAmount: Double,
        paymentMode: String,
        cashTendered: Double,
        attachmentUri: String = "",
        sourceVoucherId: String = "",
        skipStockAdjustment: Boolean = false,
        godownName: String = "Main Shop"
    ): Pair<InvoiceEntity, List<InvoiceLineEntity>> {
        val today = Formatters.todayIso()
        assertNotFrozen(today)
        val settings = prefs.settingsFlow.first()
        if (settings.isAccessRevoked) {
            error("Your access to this shop has been revoked by the Owner.")
        }
        if ((voucherType == "PURCHASE" || voucherType == "PURCHASE_ORDER") && !settings.effectiveAccess.canAccessPurchaseMode) {
            error("Counter Operator cannot create Purchase bills or Purchase Orders.")
        }
        val enforcedDiscount = if (settings.effectiveAccess.canGiveBillDiscount) billDiscount else 0.0

        val deviceId = prefs.getOrCreateDeviceId()
        val actorEmail = authManager.currentActorEmail()
        val actorRole = settings.shopRole.wireValue
        val devicePrefix = settings.resolvedVoucherPrefix
        val now = System.currentTimeMillis()
        val invoiceId = UUID.randomUUID().toString()
        val nextNum = invoiceDao.countInvoices(companyId) + 101
        val invoiceNumber = when (voucherType) {
            "PURCHASE" -> "$devicePrefix-PUR-$nextNum"
            "ESTIMATE" -> "$devicePrefix-EST-$nextNum"
            "CHALLAN" -> "$devicePrefix-CHL-$nextNum"
            "VIKRAY_PARCHI" -> "$devicePrefix-VP-$nextNum"
            "SALE_ORDER" -> "$devicePrefix-SO-$nextNum"
            "PURCHASE_ORDER" -> "$devicePrefix-PO-$nextNum"
            "INVENTORY_ONLY" -> "$devicePrefix-STK-$nextNum"
            else -> "$devicePrefix-$nextNum"
        }

        val isFinancialVoucher = voucherType == "SALE" || voucherType == "PURCHASE"
        val shouldAdjustStock = !skipStockAdjustment &&
            voucherType != "ESTIMATE" &&
            voucherType != "SALE_ORDER" &&
            voucherType != "PURCHASE_ORDER"

        val totals = GstCalculator.computeBillTotals(
            lines = lines,
            isInterstate = isInterstate,
            isTaxInclusive = isTaxInclusive,
            isRcm = isRcm,
            billDiscount = enforcedDiscount,
            freightAmount = freightAmount,
            hamaliAmount = hamaliAmount,
            mandiTaxAmount = mandiTaxAmount,
            brokerageAmount = brokerageAmount,
            paidAmount = paidAmount,
            cashTendered = cashTendered
        )

        val safePaid = if (!isFinancialVoucher || totals.grandTotal <= 0.0) {
            0.0
        } else {
            round2(paidAmount.coerceIn(0.0, totals.grandTotal))
        }
        val partyName = party?.name ?: walkInName.ifBlank { if (voucherType == "PURCHASE" || voucherType == "PURCHASE_ORDER") "Cash Supplier" else "Cash Customer" }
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
            freightAmount = totals.freightAmount,
            hamaliAmount = totals.hamaliAmount,
            mandiTaxAmount = totals.mandiTaxAmount,
            brokerageAmount = totals.brokerageAmount,
            totalTransportWeight = totals.totalTransportWeight,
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
            sourceVoucherId = sourceVoucherId,
            attachmentUri = attachmentUri,
            actorEmail = actorEmail,
            actorRole = actorRole,
            createdAt = now,
            printedAt = 0L,
            lastEditedAt = now,
            updatedAt = now,
            deviceId = deviceId,
            isDeleted = false
        )

        val defaultGodown = godownName.trim().ifBlank { "Main Shop" }
        val adjustedLines = lines.map { it.copy(isTaxInclusive = it.isTaxInclusive || isTaxInclusive) }
        val lineEntities = adjustedLines.map { draft ->
            val sizeNote = when {
                draft.sizeBreakdownJson.isNotBlank() -> {
                    val summary = FootwearUtils.formatSizeSummary(FootwearUtils.parseSizeStock(draft.sizeBreakdownJson))
                    if (summary.isNotBlank()) "Sizes: $summary" else ""
                }
                draft.selectedSize.isNotBlank() -> {
                    val artPrefix = if (draft.articleNo.isNotBlank()) "${draft.articleNo} · " else ""
                    "${artPrefix}UK ${draft.selectedSize}"
                }
                else -> ""
            }
            val baseMarka = draft.markaRemarks.trim().ifBlank {
                if (draft.talpatiExpression.contains("+") || draft.talpatiExpression.contains("*")) {
                    "Talpati: ${draft.talpatiExpression}"
                } else ""
            }
            val autoMarka = listOf(baseMarka, sizeNote)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(" | ")
            InvoiceLineEntity(
                id = UUID.randomUUID().toString(),
                invoiceId = invoiceId,
                itemId = draft.itemId,
                itemName = draft.itemName,
                hsnCode = draft.hsnCode,
                talpatiExpression = draft.talpatiExpression,
                pieceCount = draft.pieceCount,
                computedQty = draft.signedQty,
                unitName = draft.activeUnitName,
                isPrimaryUnit = draft.isPrimaryUnit,
                conversionFactor = draft.conversionFactor,
                rate = draft.rate,
                gstRatePercent = draft.effectiveGstRatePercent,
                taxableAmount = draft.taxableAmount,
                gstAmount = draft.gstAmount,
                lineTotal = draft.lineTotal,
                isReturnLine = draft.isReturnLine,
                markaRemarks = autoMarka,
                cascadeDiscountExpr = draft.cascadeDiscountExpr.trim(),
                cascadeDiscountAmount = draft.cascadeDiscountAmount,
                serialNumbers = draft.serialNumbers.trim(),
                isServiceLine = draft.isServiceItem,
                isFixedAssetLine = draft.isFixedAsset,
                godownName = draft.godownName.trim().ifBlank { defaultGodown },
                selectedSize = draft.selectedSize.trim(),
                sizeBreakdownJson = draft.sizeBreakdownJson.trim()
            )
        }

        val journals = mutableListOf<JournalEntryEntity>()
        if (isFinancialVoucher) {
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

            // Split Fixed Asset lines vs Trading Revenue/Purchase lines cleanly
            val fixedAssetTaxable = round2(lineEntities.filter { it.isFixedAssetLine }.sumOf { it.taxableAmount })
            val tradingTaxable = round2(totals.subtotal - fixedAssetTaxable)
            if (tradingTaxable != 0.0) {
                journals += JournalEntryEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    voucherId = invoiceId,
                    voucherType = if (isPurchase) "PURCHASE_INVOICE" else "SALE_INVOICE",
                    entryDate = today,
                    timestamp = now,
                    accountHead = if (isPurchase) "PURCHASE_ACCOUNT" else "SALES_REVENUE",
                    partyId = party?.id,
                    debit = if (isPurchase) tradingTaxable else 0.0,
                    credit = if (isPurchase) 0.0 else tradingTaxable,
                    narration = "$invoiceNumber taxable",
                    updatedAt = now,
                    deviceId = deviceId
                )
            }
            if (fixedAssetTaxable != 0.0) {
                journals += JournalEntryEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    voucherId = invoiceId,
                    voucherType = if (isPurchase) "PURCHASE_INVOICE" else "SALE_INVOICE",
                    entryDate = today,
                    timestamp = now,
                    accountHead = "FIXED_ASSETS",
                    partyId = party?.id,
                    debit = if (isPurchase) fixedAssetTaxable else 0.0,
                    credit = if (isPurchase) 0.0 else fixedAssetTaxable,
                    narration = "Fixed Asset $invoiceNumber",
                    updatedAt = now,
                    deviceId = deviceId
                )
            }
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
                    narration = "Freight/Hamali/Mandi $invoiceNumber",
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
                if (shouldAdjustStock && !line.isServiceLine && !line.isFixedAssetLine) {
                    val baseQty = if (line.isPrimaryUnit) line.computedQty * line.conversionFactor else line.computedQty
                    val stockDelta = if (voucherType == "PURCHASE") baseQty else -baseQty
                    val lineGodown = line.godownName.trim().ifBlank { defaultGodown }
                    itemDao.adjustStock(line.itemId, stockDelta, now)
                    val currentGodown = itemDao.getGodownStock(companyId, line.itemId, lineGodown)
                    val updatedGodown = GodownStockEntity(
                        companyId = companyId,
                        itemId = line.itemId,
                        godownName = lineGodown,
                        qtySecondary = round2((currentGodown?.qtySecondary ?: 0.0) + stockDelta),
                        updatedAt = now
                    )
                    itemDao.upsertGodownStock(updatedGodown)
                    appendSyncEvent(
                        id = godownSyncId(companyId, line.itemId, lineGodown),
                        entityType = SyncEntityTypes.GODOWN_STOCK,
                        updatedAt = now,
                        deviceId = deviceId,
                        isDeleted = false,
                        payload = json.encodeToString(updatedGodown)
                    )
                    itemDao.getItemById(line.itemId)?.let { loadedItem ->
                        val sizeDeltas: Map<String, Int> = when {
                            line.sizeBreakdownJson.isNotBlank() -> {
                                val sign = if (voucherType == "PURCHASE") 1 else -1
                                val returnFlip = if (line.isReturnLine) -1 else 1
                                FootwearUtils.parseSizeStock(line.sizeBreakdownJson)
                                    .mapValues { (_, qty) -> qty * sign * returnFlip }
                            }
                            line.selectedSize.isNotBlank() -> {
                                val intDelta = kotlin.math.round(stockDelta).toInt()
                                if (intDelta != 0) mapOf(line.selectedSize to intDelta) else emptyMap()
                            }
                            else -> emptyMap()
                        }
                        val finalItem = if (sizeDeltas.isNotEmpty()) {
                            val (newSizeJson, newTotalPairs) = FootwearUtils.adjustSizeStock(loadedItem.sizeStockJson, sizeDeltas)
                            val updatedWithSizes = loadedItem.copy(
                                sizeStockJson = newSizeJson,
                                stockInSecondaryUnits = newTotalPairs,
                                updatedAt = now,
                                deviceId = deviceId
                            )
                            itemDao.upsert(updatedWithSizes)
                            updatedWithSizes
                        } else {
                            loadedItem
                        }
                        appendSyncEvent(finalItem.id, SyncEntityTypes.ITEM, now, deviceId, false, json.encodeToString(finalItem))
                    }
                }
                if (party != null && isFinancialVoucher && !line.isReturnLine) {
                    val partyRate = PartyItemRateEntity(party.id, line.itemId, line.rate, line.unitName, line.isPrimaryUnit, now)
                    itemDao.upsertPartyItemRate(partyRate)
                    appendSyncEvent(
                        id = partyRateSyncId(party.id, line.itemId),
                        entityType = SyncEntityTypes.PARTY_ITEM_RATE,
                        updatedAt = now,
                        deviceId = deviceId,
                        isDeleted = false,
                        payload = json.encodeToString(partyRate)
                    )
                }
            }

            if (party != null && isFinancialVoucher) {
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

        if (safePaid > 0.0 && isFinancialVoucher) {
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

    /**
     * One-click "Convert to GST Bill" for Estimate, Delivery Challan, Vikray Parchi, Sale Order, or Purchase Order.
     * Avoids double-deducting stock if the source voucher was a Delivery Challan or Vikray Parchi.
     */
    suspend fun convertVoucherToGstSaleBill(sourceInvoiceId: String): Pair<InvoiceEntity, List<InvoiceLineEntity>> {
        val source = invoiceDao.getInvoiceById(sourceInvoiceId) ?: error("Voucher not found.")
        require(source.voucherType in setOf("ESTIMATE", "CHALLAN", "VIKRAY_PARCHI", "SALE_ORDER", "PURCHASE_ORDER")) {
            "Only Estimate, Delivery Challan, Vikray Parchi, Sale Order, or Purchase Order can be converted to a GST Bill."
        }
        val targetVoucherType = if (source.voucherType == "PURCHASE_ORDER") "PURCHASE" else "SALE"
        val sourceLines = invoiceDao.getLinesForInvoice(source.id)
        require(sourceLines.isNotEmpty()) { "Source voucher has no item lines." }
        val party = source.partyId?.let { partyDao.getPartyById(it) }

        val drafts = sourceLines.map { line ->
            val catalogItem = itemDao.getItemById(line.itemId)
            BillLineDraft(
                id = UUID.randomUUID().toString(),
                itemId = line.itemId,
                itemName = line.itemName,
                hsnCode = line.hsnCode,
                talpatiExpression = line.talpatiExpression.ifBlank { Formatters.formatQty(kotlin.math.abs(line.computedQty)) },
                pieceCount = line.pieceCount,
                computedQty = kotlin.math.abs(line.computedQty),
                primaryUnit = catalogItem?.primaryUnit ?: line.unitName,
                secondaryUnit = catalogItem?.secondaryUnit ?: line.unitName,
                conversionFactor = line.conversionFactor,
                isPrimaryUnit = line.isPrimaryUnit,
                rate = line.rate,
                gstRatePercent = line.gstRatePercent,
                isTaxInclusive = source.isTaxInclusive,
                isReturnLine = line.isReturnLine || line.computedQty < 0.0,
                markaRemarks = line.markaRemarks,
                cascadeDiscountExpr = line.cascadeDiscountExpr,
                serialNumbers = line.serialNumbers,
                trackSerials = catalogItem?.trackSerials ?: line.serialNumbers.isNotBlank(),
                isServiceItem = line.isServiceLine,
                isFixedAsset = line.isFixedAssetLine,
                godownName = line.godownName
            )
        }

        return postQuickBill(
            companyId = source.companyId,
            voucherType = targetVoucherType,
            party = party,
            walkInName = source.partyName,
            walkInPhone = source.partyPhone,
            lines = drafts,
            isInterstate = source.isInterstate,
            isTaxInclusive = source.isTaxInclusive,
            isRcm = source.isRcm,
            billDiscount = source.discountAmount,
            freightAmount = if (source.freightAmount > 0.0) source.freightAmount else source.freightLabourCharge,
            hamaliAmount = source.hamaliAmount,
            mandiTaxAmount = source.mandiTaxAmount,
            brokerageAmount = source.brokerageAmount,
            paidAmount = 0.0,
            paymentMode = source.paymentMode,
            cashTendered = 0.0,
            attachmentUri = source.attachmentUri,
            sourceVoucherId = source.invoiceNumber,
            skipStockAdjustment = source.voucherType == "CHALLAN" || source.voucherType == "VIKRAY_PARCHI"
        )
    }

    // --- Staff Hajri (Attendance) & Salary Sheet ---
    suspend fun upsertStaffPayroll(
        companyId: String,
        existingId: String? = null,
        staffName: String,
        designation: String,
        wageType: String,
        baseRate: Double,
        daysOrHoursWorked: Double,
        overtimeAmount: Double,
        advanceDeducted: Double,
        monthIso: String,
        remarks: String
    ): StaffPayrollEntity {
        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val gross = when (wageType) {
            "MONTHLY" -> if (daysOrHoursWorked > 0.0) round2((baseRate / 30.0) * daysOrHoursWorked) else round2(baseRate)
            else -> round2(baseRate * daysOrHoursWorked)
        }
        val net = round2((gross + overtimeAmount - advanceDeducted).coerceAtLeast(0.0))
        val entry = StaffPayrollEntity(
            id = existingId ?: UUID.randomUUID().toString(),
            companyId = companyId,
            staffName = staffName.trim(),
            designation = designation.trim().ifBlank { "Shop Staff" },
            wageType = wageType,
            baseRate = round2(baseRate),
            daysOrHoursWorked = round2(daysOrHoursWorked),
            overtimeAmount = round2(overtimeAmount),
            advanceDeducted = round2(advanceDeducted),
            netPayable = net,
            monthIso = monthIso.ifBlank { Formatters.todayIso().take(7) },
            remarks = remarks.trim(),
            updatedAt = now,
            deviceId = deviceId,
            isDeleted = false
        )
        db.withTransaction {
            staffPayrollDao.upsert(entry)
            appendSyncEvent(entry.id, SyncEntityTypes.STAFF_PAYROLL, now, deviceId, false, json.encodeToString(entry))
        }
        return entry
    }

    suspend fun postStaffPayrollToRokad(entry: StaffPayrollEntity, paymentMode: String = "CASH"): RokadEntryEntity {
        require(!entry.isPostedToRokad) { "Salary for ${entry.staffName} is already posted to Rokad." }
        require(entry.netPayable > 0.0) { "Net payable salary must be greater than ₹0." }
        val rokad = postRokadEntry(
            companyId = entry.companyId,
            entryDate = Formatters.todayIso(),
            bookType = "ROKAD",
            flowType = "NAAM",
            party = null,
            walkInName = "Salary: ${entry.staffName}",
            amount = entry.netPayable,
            discountOrExpense = 0.0,
            paymentMode = paymentMode,
            narration = "Staff Hajri (${entry.monthIso}) · ${entry.wageType} ${Formatters.formatQty(entry.daysOrHoursWorked)}"
        )
        val now = System.currentTimeMillis()
        val deviceId = prefs.getOrCreateDeviceId()
        val marked = entry.copy(
            isPostedToRokad = true,
            postedRokadId = rokad.id,
            updatedAt = now,
            deviceId = deviceId
        )
        db.withTransaction {
            staffPayrollDao.upsert(marked)
            appendSyncEvent(marked.id, SyncEntityTypes.STAFF_PAYROLL, now, deviceId, false, json.encodeToString(marked))
        }
        return rokad
    }

    suspend fun deleteStaffPayroll(id: String) {
        val now = System.currentTimeMillis()
        val deviceId = prefs.getOrCreateDeviceId()
        db.withTransaction {
            staffPayrollDao.softDelete(id, now)
            appendSyncEvent(id, SyncEntityTypes.STAFF_PAYROLL, now, deviceId, true, "{}")
        }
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

    suspend fun claimLocalOutboxForUser(userId: String) {
        if (userId.isBlank() || userId == "local") return
        syncEventDao.claimLocalEventsForUser(userId)
    }

    suspend fun claimLocalOutboxForShop(shopId: String, userId: String, actorEmail: String) {
        if (shopId.isBlank()) return
        syncEventDao.claimLocalEventsForShop(shopId, userId.ifBlank { "local" }, actorEmail)
    }

    /**
     * Deterministic UTC `updated_at` Last-Write-Wins merge inside a single Room `@Transaction`.
     * Silently recomputes affected party closing balances, godown stock snapshots, and active
     * company opening cash so Compose UI reflects synced state smoothly without disruption.
     */
    suspend fun applyIncomingSyncEvents(events: List<SyncEventDto>): Int {
        if (events.isEmpty()) return 0
        var appliedCount = 0
        val affectedCompanies = mutableSetOf<String>()
        var updatedActiveCompany: CompanyEntity? = null
        val activeCompanyId = prefs.settingsFlow.first().activeCompanyId

        db.withTransaction {
            for (dto in events.sortedBy { it.updatedAt }) {
                val targetEntityId = dto.resolvedEntityId
                val existing = syncEventDao.getLatestByEntity(dto.entityType, targetEntityId)
                    ?: syncEventDao.getEventById(dto.id)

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
                            affectedCompanies += company.id
                            if (company.id == activeCompanyId && !company.isDeleted) {
                                updatedActiveCompany = company
                            }
                            true
                        }
                        SyncEntityTypes.PARTY -> {
                            val party = json.decodeFromString<PartyEntity>(dto.payload)
                                .copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                            partyDao.upsert(party)
                            affectedCompanies += party.companyId
                            true
                        }
                        SyncEntityTypes.ITEM -> {
                            val item = json.decodeFromString<ItemEntity>(dto.payload)
                                .copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                            itemDao.upsert(item)
                            affectedCompanies += item.companyId
                            true
                        }
                        SyncEntityTypes.GODOWN_STOCK -> {
                            val gs = json.decodeFromString<GodownStockEntity>(dto.payload)
                                .copy(updatedAt = dto.updatedAt)
                            itemDao.upsertGodownStock(gs)
                            affectedCompanies += gs.companyId
                            true
                        }
                        SyncEntityTypes.BOM_RECIPE -> {
                            val recipe = json.decodeFromString<BomRecipeEntity>(dto.payload)
                                .copy(updatedAt = dto.updatedAt)
                            bomDao.upsert(recipe)
                            affectedCompanies += recipe.companyId
                            true
                        }
                        SyncEntityTypes.ROKAD_ENTRY -> {
                            val entry = json.decodeFromString<RokadEntryEntity>(dto.payload)
                                .copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                            rokadDao.upsert(entry)
                            affectedCompanies += entry.companyId
                            true
                        }
                        SyncEntityTypes.INVOICE -> {
                            val bundle = json.decodeFromString<InvoiceWithLinesPayload>(dto.payload)
                            val inv = bundle.invoice.copy(
                                isDeleted = dto.isDeleted,
                                updatedAt = dto.updatedAt,
                                deviceId = dto.deviceId
                            )
                            invoiceDao.upsertInvoice(inv)
                            invoiceDao.upsertLines(bundle.lines)
                            affectedCompanies += inv.companyId
                            true
                        }
                        SyncEntityTypes.JOURNAL_ENTRY -> {
                            val journal = json.decodeFromString<JournalEntryEntity>(dto.payload)
                                .copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                            journalDao.insertAll(listOf(journal))
                            affectedCompanies += journal.companyId
                            true
                        }
                        SyncEntityTypes.REMINDER_TODO -> {
                            val rem = json.decodeFromString<ReminderTodoEntity>(dto.payload)
                                .copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                            reminderDao.upsert(rem)
                            affectedCompanies += rem.companyId
                            true
                        }
                        SyncEntityTypes.STAFF_PAYROLL -> {
                            if (dto.isDeleted && dto.payload.trim() == "{}") {
                                staffPayrollDao.softDelete(dto.entityId, dto.updatedAt)
                            } else {
                                val payroll = json.decodeFromString<StaffPayrollEntity>(dto.payload)
                                    .copy(isDeleted = dto.isDeleted, updatedAt = dto.updatedAt, deviceId = dto.deviceId)
                                staffPayrollDao.upsert(payroll)
                                affectedCompanies += payroll.companyId
                            }
                            true
                        }
                        SyncEntityTypes.PARTY_ITEM_RATE -> {
                            val partyRate = json.decodeFromString<PartyItemRateEntity>(dto.payload)
                                .copy(updatedAt = dto.updatedAt)
                            itemDao.upsertPartyItemRate(partyRate)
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

            // Silent balance & stock recomputation inside the same transaction
            if (appliedCount > 0) {
                if (affectedCompanies.isEmpty()) affectedCompanies += activeCompanyId
                for (coId in affectedCompanies) {
                    recomputeCompanyBalancesInTx(coId)
                }
            }
        }

        updatedActiveCompany?.let { co ->
            prefs.setActiveCompany(
                companyId = co.id,
                name = co.name,
                gstin = co.gstin,
                phone = co.phone,
                address = co.address,
                upiId = co.upiId,
                openingCash = co.openingCash,
                financialYear = co.financialYear
            )
        }

        return appliedCount
    }

    /**
     * Recomputes party closing balances and godown stock parity inside an active Room transaction.
     * Uses double-entry journals when present, or falls back to invoices + Rokad entries when
     * web/remote events arrive without separate journal rows.
     */
    private suspend fun recomputeCompanyBalancesInTx(companyId: String) {
        val allParties = partyDao.getAllPartiesSnapshot(companyId)
        val allJournals = journalDao.getAllJournalsSnapshot(companyId)
        val allRokad = rokadDao.getAllEntriesSnapshot(companyId)
        val allInvoices = invoiceDao.getAllInvoicesSnapshot(companyId)
        val allItems = itemDao.getAllItemsSnapshot(companyId)
        val allGodowns = itemDao.getAllGodownStocksSnapshot(companyId).groupBy { it.itemId }

        val journalsByParty = allJournals
            .filter { it.accountHead == "PARTY_ACCOUNT" && it.partyId != null }
            .groupBy { it.partyId!! }

        val invoicesByParty = allInvoices
            .filter { it.partyId != null && it.voucherType != "INVENTORY_ONLY" }
            .groupBy { it.partyId!! }

        val rokadByParty = allRokad
            .filter { it.partyId != null && it.bookType == "ROKAD" }
            .groupBy { it.partyId!! }

        for (party in allParties) {
            val partyJournals = journalsByParty[party.id].orEmpty()
            val expectedBalance = if (partyJournals.isNotEmpty()) {
                round2(party.openingBalance + partyJournals.sumOf { it.debit - it.credit })
            } else {
                val invoiceDelta = invoicesByParty[party.id].orEmpty().sumOf { inv ->
                    if (inv.voucherType == "PURCHASE") -inv.grandTotal else inv.grandTotal
                }
                val rokadDelta = rokadByParty[party.id].orEmpty().sumOf { r ->
                    val effect = r.amount + r.discountOrExpense
                    if (r.flowType == "JAMA") -effect else effect
                }
                round2(party.openingBalance + invoiceDelta + rokadDelta)
            }
            if (abs(expectedBalance - party.currentBalance) > 0.01) {
                partyDao.upsert(party.copy(currentBalance = expectedBalance))
            }
        }

        // Keep godown stock snapshots aligned with synced item quantities
        val now = System.currentTimeMillis()
        for (item in allItems) {
            val godowns = allGodowns[item.id].orEmpty()
            val totalGodown = round2(godowns.sumOf { it.qtySecondary })
            if (godowns.isEmpty() || abs(totalGodown - item.stockInSecondaryUnits) > 0.01) {
                val primaryGodown = item.godownName.ifBlank { "Main Shop" }
                val otherGodownsSum = godowns
                    .filter { it.godownName != primaryGodown }
                    .sumOf { it.qtySecondary }
                val adjustedPrimary = round2(item.stockInSecondaryUnits - otherGodownsSum)
                itemDao.upsertGodownStock(
                    GodownStockEntity(companyId, item.id, primaryGodown, adjustedPrimary, now)
                )
            }
        }
    }

    /**
     * One-tap Uchanti (Temporary Staff / Counter Advance) settlement:
     * Splits an open Uchanti advance into Cash Return back into Rokad Panna and/or Shop Expense,
     * marks the original advance as settled, and appends unified sync events.
     */
    suspend fun settleUchantiAdvance(
        advance: RokadEntryEntity,
        cashReturned: Double,
        expenseBooked: Double,
        expenseRemark: String,
        settleDateIso: String = Formatters.todayIso()
    ) {
        assertNotFrozen(settleDateIso)
        val totalSettled = round2(cashReturned.coerceAtLeast(0.0) + expenseBooked.coerceAtLeast(0.0))
        if (totalSettled <= 0.0) error("Enter cash return or expense amount to settle Uchanti.")

        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val settleVoucherId = "uch-settle-${UUID.randomUUID().toString().take(8)}"

        val uchantiClosing = RokadEntryEntity(
            id = UUID.randomUUID().toString(),
            companyId = advance.companyId,
            entryDate = settleDateIso,
            timestamp = now,
            bookType = "UCHANTI",
            flowType = "JAMA",
            partyId = advance.partyId,
            partyName = advance.partyName,
            amount = totalSettled,
            discountOrExpense = round2(expenseBooked.coerceAtLeast(0.0)),
            paymentMode = "CASH",
            narration = buildString {
                append("Uchanti Settled")
                if (cashReturned > 0.0) append(" · Return ${Formatters.formatInr(cashReturned, false)}")
                if (expenseBooked > 0.0) append(" · Exp ${Formatters.formatInr(expenseBooked, false)}")
                if (expenseRemark.isNotBlank()) append(" (${expenseRemark.trim()})")
            },
            referenceInvoiceId = "SETTLED:$settleVoucherId",
            updatedAt = now,
            deviceId = deviceId
        )

        val markedOriginal = advance.copy(
            referenceInvoiceId = "SETTLED:$settleVoucherId",
            updatedAt = now,
            deviceId = deviceId
        )

        val rokadReturnEntry = if (cashReturned > 0.0) {
            RokadEntryEntity(
                id = UUID.randomUUID().toString(),
                companyId = advance.companyId,
                entryDate = settleDateIso,
                timestamp = now + 1,
                bookType = "ROKAD",
                flowType = "JAMA",
                partyId = advance.partyId,
                partyName = advance.partyName,
                amount = round2(cashReturned),
                discountOrExpense = 0.0,
                paymentMode = "CASH",
                narration = "Uchanti Cash Return${if (expenseRemark.isNotBlank()) " · ${expenseRemark.trim()}" else ""}",
                referenceInvoiceId = settleVoucherId,
                updatedAt = now,
                deviceId = deviceId
            )
        } else null

        val journals = buildList {
            if (cashReturned > 0.0) {
                add(
                    JournalEntryEntity(
                        id = UUID.randomUUID().toString(),
                        companyId = advance.companyId,
                        voucherId = settleVoucherId,
                        voucherType = "UCHANTI_SETTLE",
                        entryDate = settleDateIso,
                        timestamp = now,
                        accountHead = "CASH_IN_HAND",
                        partyId = advance.partyId,
                        debit = round2(cashReturned),
                        credit = 0.0,
                        narration = "Uchanti cash return: ${advance.partyName}",
                        updatedAt = now,
                        deviceId = deviceId
                    )
                )
            }
            if (expenseBooked > 0.0) {
                add(
                    JournalEntryEntity(
                        id = UUID.randomUUID().toString(),
                        companyId = advance.companyId,
                        voucherId = settleVoucherId,
                        voucherType = "UCHANTI_SETTLE",
                        entryDate = settleDateIso,
                        timestamp = now,
                        accountHead = "SHOP_EXPENSE",
                        partyId = advance.partyId,
                        debit = round2(expenseBooked),
                        credit = 0.0,
                        narration = "Uchanti expense (${advance.partyName}): ${expenseRemark.ifBlank { "Petty/Staff Expense" }}",
                        updatedAt = now,
                        deviceId = deviceId
                    )
                )
            }
            add(
                JournalEntryEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = advance.companyId,
                    voucherId = settleVoucherId,
                    voucherType = "UCHANTI_SETTLE",
                    entryDate = settleDateIso,
                    timestamp = now,
                    accountHead = "UCHANTI_ADVANCE",
                    partyId = advance.partyId,
                    debit = 0.0,
                    credit = totalSettled,
                    narration = "Settled Uchanti: ${advance.partyName}",
                    updatedAt = now,
                    deviceId = deviceId
                )
            )
        }

        db.withTransaction {
            rokadDao.upsert(markedOriginal)
            rokadDao.upsert(uchantiClosing)
            if (rokadReturnEntry != null) rokadDao.upsert(rokadReturnEntry)
            journalDao.insertAll(journals)

            appendSyncEvent(markedOriginal.id, SyncEntityTypes.ROKAD_ENTRY, now, deviceId, false, json.encodeToString(markedOriginal))
            appendSyncEvent(uchantiClosing.id, SyncEntityTypes.ROKAD_ENTRY, now, deviceId, false, json.encodeToString(uchantiClosing))
            if (rokadReturnEntry != null) {
                appendSyncEvent(rokadReturnEntry.id, SyncEntityTypes.ROKAD_ENTRY, now, deviceId, false, json.encodeToString(rokadReturnEntry))
            }
        }
    }

    /**
     * Data Health & Audit scan: checks cash ledger parity, party ledger balance drift,
     * negative stock quantities, and missing HSN / GSTIN codes.
     */
    suspend fun runDataHealthAudit(companyId: String): DataHealthReport {
        val settings = prefs.settingsFlow.first()
        val company = companyDao.getCompanyById(companyId)
        val openingCash = company?.openingCash ?: settings.baseOpeningCash
        val allRokad = rokadDao.getAllEntriesSnapshot(companyId)
        val allJournals = journalDao.getAllJournalsSnapshot(companyId)
        val allParties = partyDao.getAllPartiesSnapshot(companyId)
        val allItems = itemDao.getAllItemsSnapshot(companyId)
        val allSyncEvents = syncEventDao.getAllEvents()

        val issues = mutableListOf<DataHealthIssue>()

        // 1. Cash-in-Hand reconciliation (Rokad Panna cash rows vs CASH_IN_HAND journals)
        val rokadCashEntries = allRokad.filter { it.bookType == "ROKAD" && it.paymentMode == "CASH" }
        val cashFromRokad = round2(
            openingCash +
                rokadCashEntries.filter { it.flowType == "JAMA" }.sumOf { it.amount } -
                rokadCashEntries.filter { it.flowType == "NAAM" }.sumOf { it.amount }
        )
        val cashJournals = allJournals.filter { it.accountHead == "CASH_IN_HAND" }
        val cashFromJournals = round2(openingCash + cashJournals.sumOf { it.debit - it.credit })
        val cashDelta = round2(abs(cashFromRokad - cashFromJournals))
        if (cashDelta > 0.05) {
            issues += DataHealthIssue(
                category = "CASH_MISMATCH",
                severity = "ERROR",
                title = "Cash-in-Hand mismatch (${Formatters.formatInr(cashDelta)})",
                detail = "Rokad Cash ${Formatters.formatInr(cashFromRokad)} vs Journal Cash ${Formatters.formatInr(cashFromJournals)}",
                titleHi = "हाथ नकदी में अंतर (${Formatters.formatInr(cashDelta)})",
                detailHi = "रोकड़ नकदी ${Formatters.formatInr(cashFromRokad)} बनाम खाता बही नकदी ${Formatters.formatInr(cashFromJournals)}"
            )
        }

        // 2. Party Balance Drift check
        val journalsByParty = allJournals
            .filter { it.accountHead == "PARTY_ACCOUNT" && it.partyId != null }
            .groupBy { it.partyId!! }
        var driftCount = 0
        for (party in allParties) {
            val expected = round2(party.openingBalance + journalsByParty[party.id].orEmpty().sumOf { it.debit - it.credit })
            val diff = round2(abs(expected - party.currentBalance))
            if (diff > 0.05) {
                driftCount++
                issues += DataHealthIssue(
                    category = "PARTY_DRIFT",
                    severity = "ERROR",
                    title = "Party drift: ${party.name}",
                    detail = "Stored ${Formatters.formatInr(party.currentBalance)} vs Recompiled ${Formatters.formatInr(expected)}",
                    titleHi = "पार्टी शेष अंतर: ${party.name}",
                    detailHi = "दर्ज शेष ${Formatters.formatInr(party.currentBalance)} बनाम पुनर्गणित ${Formatters.formatInr(expected)}"
                )
            }
        }

        // 3. Negative Stock check (skip Service items which have no physical inventory)
        val negativeItems = allItems.filter { !it.isDeadStock && !it.isServiceItem && it.stockInSecondaryUnits < 0.0 }
        for (item in negativeItems) {
            issues += DataHealthIssue(
                category = "NEGATIVE_STOCK",
                severity = "WARNING",
                title = "Negative stock: ${item.name}",
                detail = "${Formatters.formatQty(item.stockInSecondaryUnits)} ${item.secondaryUnit} in ${item.godownName}",
                titleHi = "ऋणात्मक स्टॉक: ${item.name}",
                detailHi = "${item.godownName} में ${Formatters.formatQty(item.stockInSecondaryUnits)} ${item.secondaryUnit}"
            )
        }

        // 4. Missing HSN / Invalid GSTIN check
        val missingHsn = allItems.filter { !it.isDeadStock && it.hsnCode.isBlank() }
        for (item in missingHsn) {
            issues += DataHealthIssue(
                category = "MISSING_HSN",
                severity = "WARNING",
                title = "Missing HSN code: ${item.name}",
                detail = "GST ${Formatters.formatQty(item.gstRatePercent)}% · Add 4–8 digit HSN for GSTR-1 filing",
                titleHi = "एचएसएन कोड अधूरा: ${item.name}",
                detailHi = "जीएसटी ${Formatters.formatQty(item.gstRatePercent)}% · जीएसटीआर-1 हेतु 4–8 अंकों का एचएसएन जोड़ें"
            )
        }

        val badGstinParties = allParties.filter { p ->
            (p.dealerType == "REGULAR" && p.gstin.isBlank()) ||
                (p.gstin.isNotBlank() && !GstinValidator.validate(p.gstin).isValid)
        }
        for (p in badGstinParties) {
            val check = GstinValidator.validate(p.gstin)
            issues += DataHealthIssue(
                category = "INVALID_GSTIN",
                severity = "WARNING",
                title = "GSTIN check: ${p.name}",
                detail = if (p.gstin.isBlank()) "Marked Regular dealer without GSTIN" else check.message,
                titleHi = "जीएसटीआईएन जाँच: ${p.name}",
                detailHi = if (p.gstin.isBlank()) "नियमित व्यापारी पर जीएसटीआईएन दर्ज नहीं है" else "अमान्य 15-अक्षरीय जीएसटीआईएन या चेकसम त्रुटि (${p.gstin})"
            )
        }

        // 5. Mistake Searching Tool: Negative Cash-in-Hand Days, Zero-Value Bills, Duplicate Voucher Numbers
        val cashByDate = rokadCashEntries.groupBy { it.entryDate }.toSortedMap()
        var runningCash = openingCash
        var negativeCashDays = 0
        for ((date, dayRows) in cashByDate) {
            val delta = dayRows.sumOf { if (it.flowType == "JAMA") it.amount else -it.amount }
            runningCash = round2(runningCash + delta)
            if (runningCash < -0.01) {
                negativeCashDays++
                issues += DataHealthIssue(
                    category = "NEGATIVE_CASH_DAY",
                    severity = "ERROR",
                    title = "Negative Cash Day: ${Formatters.formatDisplayDate(date)}",
                    detail = "Closing Cash-in-Hand dropped to ${Formatters.formatInr(runningCash)} — verify missing Jama entry",
                    titleHi = "ऋणात्मक रोकड़ दिन: ${Formatters.formatDisplayDate(date)}",
                    detailHi = "अंतिम रोकड़ ${Formatters.formatInr(runningCash)} हो गई — छूटी हुई जमा प्रविष्टि जाँचें"
                )
            }
        }

        val allInvoices = invoiceDao.getAllInvoicesSnapshot(companyId)
        val zeroBills = allInvoices.filter { (it.voucherType == "SALE" || it.voucherType == "PURCHASE") && it.grandTotal <= 0.0 }
        for (z in zeroBills) {
            val voucherLabelHi = if (z.voucherType == "PURCHASE") "खरीद बिल" else "बिक्री बिल"
            issues += DataHealthIssue(
                category = "ZERO_BILL",
                severity = "WARNING",
                title = "Zero-rate / Zero-total bill: ${z.invoiceNumber}",
                detail = "${z.voucherType} to ${z.partyName} on ${Formatters.formatDisplayDate(z.invoiceDate)} has ₹0 total",
                titleHi = "शून्य-दर / शून्य-कुल बिल: ${z.invoiceNumber}",
                detailHi = "${Formatters.formatDisplayDate(z.invoiceDate)} को ${z.partyName} का $voucherLabelHi ₹0 कुल पर दर्ज है"
            )
        }

        val dupVoucherGroups = allInvoices.groupBy { it.invoiceNumber.trim().uppercase() }.filter { it.key.isNotBlank() && it.value.size > 1 }
        for ((invNum, list) in dupVoucherGroups) {
            issues += DataHealthIssue(
                category = "DUPLICATE_VOUCHER",
                severity = "ERROR",
                title = "Duplicate voucher #: $invNum",
                detail = "Found ${list.size} active invoices sharing voucher number $invNum",
                titleHi = "डुप्लिकेट वाउचर क्रमांक: $invNum",
                detailHi = "वाउचर संख्या $invNum पर ${list.size} सक्रिय बिल दर्ज हैं"
            )
        }

        return DataHealthReport(
            checkedAt = System.currentTimeMillis(),
            cashExpected = cashFromRokad,
            cashFromJournals = cashFromJournals,
            cashMismatchDelta = cashDelta,
            partyDriftCount = driftCount,
            negativeStockCount = negativeItems.size,
            missingHsnCount = missingHsn.size,
            missingGstinCount = badGstinParties.size,
            negativeCashDayCount = negativeCashDays,
            zeroBillCount = zeroBills.size,
            duplicateVoucherCount = dupVoucherGroups.size,
            totalSyncEvents = allSyncEvents.size,
            issues = issues
        )
    }

    /**
     * Recompiles all party running balances from double-entry journals and synchronizes godown
     * stock snapshots, writing unified sync events for every repaired record.
     */
    suspend fun recompileAndRepairLedger(companyId: String): Pair<Int, DataHealthReport> {
        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val allJournals = journalDao.getAllJournalsSnapshot(companyId)
        val allParties = partyDao.getAllPartiesSnapshot(companyId)
        val allItems = itemDao.getAllItemsSnapshot(companyId)
        val allGodowns = itemDao.getAllGodownStocksSnapshot(companyId).groupBy { it.itemId }

        val journalsByParty = allJournals
            .filter { it.accountHead == "PARTY_ACCOUNT" && it.partyId != null }
            .groupBy { it.partyId!! }

        var repairedCount = 0
        db.withTransaction {
            for (party in allParties) {
                val expected = round2(party.openingBalance + journalsByParty[party.id].orEmpty().sumOf { it.debit - it.credit })
                if (abs(expected - party.currentBalance) > 0.01) {
                    val fixed = party.copy(currentBalance = expected, updatedAt = now, deviceId = deviceId)
                    partyDao.upsert(fixed)
                    appendSyncEvent(fixed.id, SyncEntityTypes.PARTY, now, deviceId, false, json.encodeToString(fixed))
                    repairedCount++
                }
            }
            for (item in allItems) {
                val godownRows = allGodowns[item.id].orEmpty()
                if (godownRows.isEmpty()) {
                    itemDao.upsertGodownStock(
                        GodownStockEntity(companyId, item.id, item.godownName.ifBlank { "Main Shop" }, item.stockInSecondaryUnits, now)
                    )
                    repairedCount++
                }
            }
        }
        return repairedCount to runDataHealthAudit(companyId)
    }

    /**
     * Year-End Carry Forward: freezes the closing FY book up to today and opens a fresh next-FY
     * company book carrying forward Closing Cash-in-Hand, every party's Closing Balance as new
     * Opening Balance, and every active item's Closing Stock.
     */
    suspend fun performYearEndCarryForward(companyId: String, nextFinancialYear: String): CompanyEntity {
        val settings = prefs.settingsFlow.first()
        if (!settings.effectiveAccess.canModifyAdminSettings) {
            error("Only Owner role can perform Year-End Carry Forward.")
        }
        val deviceId = prefs.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val today = Formatters.todayIso()

        val oldCompany = companyDao.getCompanyById(companyId)
        val baseCash = oldCompany?.openingCash ?: settings.baseOpeningCash
        val allRokad = rokadDao.getAllEntriesSnapshot(companyId)
        val rokadCash = allRokad.filter { it.bookType == "ROKAD" && it.paymentMode == "CASH" }
        val closingCash = round2(
            baseCash +
                rokadCash.filter { it.flowType == "JAMA" }.sumOf { it.amount } -
                rokadCash.filter { it.flowType == "NAAM" }.sumOf { it.amount }
        ).coerceAtLeast(0.0)

        val oldParties = partyDao.getAllPartiesSnapshot(companyId)
        val oldItems = itemDao.getAllItemsSnapshot(companyId).filter { !it.isDeadStock }

        val baseName = (oldCompany?.name ?: settings.shopName).ifBlank { "My Business" }
            .replace(Regex("\\s*\\(FY\\s*\\d{4}-\\d{2}\\)$"), "")
        val newCoId = "co-fy-${nextFinancialYear}-${UUID.randomUUID().toString().take(5)}"
        val newCompany = CompanyEntity(
            id = newCoId,
            name = "$baseName (FY $nextFinancialYear)",
            gstin = oldCompany?.gstin ?: settings.shopGstin,
            phone = oldCompany?.phone ?: settings.shopPhone,
            address = oldCompany?.address ?: settings.shopAddress,
            upiId = oldCompany?.upiId ?: settings.shopUpiId,
            financialYear = nextFinancialYear,
            openingCash = closingCash,
            updatedAt = now,
            deviceId = deviceId
        )

        db.withTransaction {
            companyDao.upsert(newCompany)
            appendSyncEvent(newCompany.id, SyncEntityTypes.COMPANY, now, deviceId, false, json.encodeToString(newCompany))

            for (party in oldParties) {
                val carriedParty = party.copy(
                    id = UUID.randomUUID().toString(),
                    companyId = newCoId,
                    openingBalance = round2(party.currentBalance),
                    currentBalance = round2(party.currentBalance),
                    updatedAt = now,
                    deviceId = deviceId
                )
                partyDao.upsert(carriedParty)
                appendSyncEvent(carriedParty.id, SyncEntityTypes.PARTY, now, deviceId, false, json.encodeToString(carriedParty))
            }

            for (item in oldItems) {
                val carriedItem = item.copy(
                    id = UUID.randomUUID().toString(),
                    companyId = newCoId,
                    stockInSecondaryUnits = round2(item.stockInSecondaryUnits),
                    updatedAt = now,
                    deviceId = deviceId
                )
                itemDao.upsert(carriedItem)
                itemDao.upsertGodownStock(
                    GodownStockEntity(newCoId, carriedItem.id, carriedItem.godownName.ifBlank { "Main Shop" }, carriedItem.stockInSecondaryUnits, now)
                )
                appendSyncEvent(carriedItem.id, SyncEntityTypes.ITEM, now, deviceId, false, json.encodeToString(carriedItem))
            }
        }

        prefs.setFrozenBeforeDate(today)
        prefs.setActiveCompany(
            companyId = newCompany.id,
            name = newCompany.name,
            gstin = newCompany.gstin,
            phone = newCompany.phone,
            address = newCompany.address,
            upiId = newCompany.upiId,
            openingCash = newCompany.openingCash,
            financialYear = newCompany.financialYear
        )
        return newCompany
    }

    private fun godownSyncId(companyId: String, itemId: String, godownName: String): String =
        "gs:${companyId}:${itemId}:${godownName.trim().lowercase()}"

    private fun partyRateSyncId(partyId: String, itemId: String): String =
        "pr:${partyId}:${itemId}"

    private suspend fun appendSyncEvent(
        id: String,
        entityType: String,
        updatedAt: Long,
        deviceId: String,
        isDeleted: Boolean,
        payload: String
    ) {
        val settings = prefs.settingsFlow.first()
        val session = authManager.currentSession()
        syncEventDao.upsertEvent(
            SyncEventEntity(
                id = id,
                shopId = settings.effectiveShopId,
                entityType = entityType,
                entityId = id,
                updatedAt = updatedAt,
                deviceId = deviceId,
                userId = session.userId.ifBlank { "local" },
                actorEmail = session.email,
                actorRole = settings.shopRole.wireValue,
                isDeleted = isDeleted,
                payload = payload,
                syncedRemote = false
            )
        )
    }
}
