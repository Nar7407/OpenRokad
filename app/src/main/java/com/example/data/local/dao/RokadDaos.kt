package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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
import com.example.data.local.entity.SyncEventEntity
import kotlinx.coroutines.flow.Flow

data class HistoricalDealRate(
    val itemId: String,
    val rate: Double,
    val unitName: String,
    val invoiceDate: String,
    val voucherType: String
)

@Dao
interface SyncEventDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: SyncEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvents(events: List<SyncEventEntity>)

    @Query("SELECT * FROM sync_outbox WHERE synced_remote = 0 ORDER BY updated_at ASC")
    suspend fun getUnsyncedEvents(): List<SyncEventEntity>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE synced_remote = 0")
    fun observePendingSyncCount(): Flow<Int>

    @Query("SELECT * FROM sync_outbox WHERE updated_at > :sinceTimestamp ORDER BY updated_at ASC")
    suspend fun getEventsSince(sinceTimestamp: Long): List<SyncEventEntity>

    @Query("SELECT * FROM sync_outbox ORDER BY updated_at ASC")
    suspend fun getAllEvents(): List<SyncEventEntity>

    @Query("SELECT * FROM sync_outbox ORDER BY updated_at DESC LIMIT 50")
    fun observeRecentEvents(): Flow<List<SyncEventEntity>>

    @Query("SELECT * FROM sync_outbox WHERE id = :id LIMIT 1")
    suspend fun getEventById(id: String): SyncEventEntity?

    @Query("SELECT * FROM sync_outbox WHERE entity_type = :entityType AND entity_id = :entityId ORDER BY updated_at DESC LIMIT 1")
    suspend fun getLatestByEntity(entityType: String, entityId: String): SyncEventEntity?

    @Query("UPDATE sync_outbox SET user_id = :userId, synced_remote = 0 WHERE user_id = '' OR user_id = 'local'")
    suspend fun claimLocalEventsForUser(userId: String)

    @Query("UPDATE sync_outbox SET shop_id = :shopId, user_id = :userId, actor_email = CASE WHEN actor_email = '' THEN :actorEmail ELSE actor_email END, synced_remote = 0 WHERE shop_id = '' OR shop_id = 'default-co' OR user_id = '' OR user_id = 'local'")
    suspend fun claimLocalEventsForShop(shopId: String, userId: String, actorEmail: String)

    @Query("UPDATE sync_outbox SET synced_remote = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("DELETE FROM sync_outbox WHERE id IN (:ids)")
    suspend fun deleteEventsByIds(ids: List<String>)
}

@Dao
interface CompanyDao {
    @Query("SELECT * FROM companies WHERE is_deleted = 0 ORDER BY name ASC")
    fun observeCompanies(): Flow<List<CompanyEntity>>

    @Query("SELECT * FROM companies WHERE id = :id LIMIT 1")
    suspend fun getCompanyById(id: String): CompanyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(company: CompanyEntity)
}

@Dao
interface PartyDao {
    @Query("SELECT * FROM parties WHERE company_id = :companyId AND is_deleted = 0 ORDER BY currentBalance DESC, name ASC")
    fun observeAllParties(companyId: String): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties WHERE id = :id AND is_deleted = 0 LIMIT 1")
    fun observePartyById(id: String): Flow<PartyEntity?>

    @Query("SELECT * FROM parties WHERE id = :id LIMIT 1")
    suspend fun getPartyById(id: String): PartyEntity?

    @Query("SELECT * FROM parties WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getAllPartiesSnapshot(companyId: String): List<PartyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(party: PartyEntity)

    @Query("UPDATE parties SET currentBalance = currentBalance + :delta, lastTransactionAt = :txTime, updated_at = :txTime WHERE id = :partyId")
    suspend fun adjustBalance(partyId: String, delta: Double, txTime: Long)
}

@Dao
interface ItemDao {
    @Query("SELECT * FROM items WHERE company_id = :companyId AND is_deleted = 0 ORDER BY name ASC")
    fun observeAllItems(companyId: String): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE id = :id LIMIT 1")
    suspend fun getItemById(id: String): ItemEntity?

    @Query("SELECT * FROM items WHERE company_id = :companyId AND barcode = :barcode AND is_deleted = 0 LIMIT 1")
    suspend fun getItemByBarcode(companyId: String, barcode: String): ItemEntity?

    @Query("SELECT * FROM items WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getAllItemsSnapshot(companyId: String): List<ItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ItemEntity)

    @Query("UPDATE items SET stockInSecondaryUnits = stockInSecondaryUnits + :deltaSecondary, updated_at = :updatedAt WHERE id = :itemId")
    suspend fun adjustStock(itemId: String, deltaSecondary: Double, updatedAt: Long)

    @Query("UPDATE items SET isDeadStock = :isDead, updated_at = :updatedAt WHERE id = :itemId")
    suspend fun setDeadStock(itemId: String, isDead: Boolean, updatedAt: Long)

    @Query("UPDATE items SET gstRatePercent = :newGst, saleRateSecondary = ROUND(saleRateSecondary * :rateMultiplier, 2), saleRatePrimary = ROUND(saleRatePrimary * :rateMultiplier, 2), updated_at = :updatedAt WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun bulkUpdateGstAndRates(companyId: String, newGst: Double, rateMultiplier: Double, updatedAt: Long)

    @Query("SELECT * FROM party_item_rates WHERE party_id = :partyId AND item_id = :itemId LIMIT 1")
    suspend fun getLastRate(partyId: String, itemId: String): PartyItemRateEntity?

    @Query("SELECT * FROM party_item_rates WHERE party_id = :partyId")
    fun observePartyRates(partyId: String): Flow<List<PartyItemRateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPartyItemRate(rate: PartyItemRateEntity)

    @Query("SELECT * FROM godown_stocks WHERE company_id = :companyId ORDER BY godown_name ASC")
    fun observeGodownStocks(companyId: String): Flow<List<GodownStockEntity>>

    @Query("SELECT * FROM godown_stocks WHERE company_id = :companyId")
    suspend fun getAllGodownStocksSnapshot(companyId: String): List<GodownStockEntity>

    @Query("SELECT * FROM godown_stocks WHERE company_id = :companyId AND item_id = :itemId AND godown_name = :godown LIMIT 1")
    suspend fun getGodownStock(companyId: String, itemId: String, godown: String): GodownStockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGodownStock(stock: GodownStockEntity)
}

@Dao
interface BomDao {
    @Query("SELECT * FROM bom_recipes WHERE company_id = :companyId ORDER BY name ASC")
    fun observeRecipes(companyId: String): Flow<List<BomRecipeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(recipe: BomRecipeEntity)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders_todos WHERE company_id = :companyId AND is_deleted = 0 ORDER BY is_completed ASC, updated_at DESC")
    fun observeReminders(companyId: String): Flow<List<ReminderTodoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: ReminderTodoEntity)

    @Query("UPDATE reminders_todos SET is_completed = :done, updated_at = :updatedAt WHERE id = :id")
    suspend fun setCompleted(id: String, done: Boolean, updatedAt: Long)

    @Query("UPDATE reminders_todos SET is_deleted = 1, updated_at = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long)
}

@Dao
interface RokadDao {
    @Query("SELECT * FROM rokad_entries WHERE company_id = :companyId AND entry_date = :date AND book_type = :bookType AND is_deleted = 0 ORDER BY timestamp DESC")
    fun observeEntriesForDate(companyId: String, date: String, bookType: String): Flow<List<RokadEntryEntity>>

    @Query("SELECT * FROM rokad_entries WHERE company_id = :companyId AND entry_date LIKE :yearMonthPrefix AND is_deleted = 0 ORDER BY entry_date DESC, timestamp DESC")
    fun observeEntriesForMonth(companyId: String, yearMonthPrefix: String): Flow<List<RokadEntryEntity>>

    @Query("SELECT * FROM rokad_entries WHERE id = :id LIMIT 1")
    suspend fun getEntryById(id: String): RokadEntryEntity?

    @Query(
        """
        SELECT COALESCE(SUM(
            CASE
                WHEN flow_type = 'JAMA' AND payment_mode = 'CASH' THEN amount
                WHEN flow_type = 'NAAM' AND payment_mode = 'CASH' THEN -amount
                ELSE 0.0
            END
        ), 0.0)
        FROM rokad_entries
        WHERE company_id = :companyId AND book_type = :bookType AND entry_date < :date AND is_deleted = 0
        """
    )
    fun observePriorCashDelta(companyId: String, date: String, bookType: String): Flow<Double>

    @Query("SELECT * FROM rokad_entries WHERE company_id = :companyId AND is_deleted = 0 ORDER BY timestamp DESC")
    suspend fun getAllEntriesSnapshot(companyId: String): List<RokadEntryEntity>

    @Query("SELECT * FROM rokad_entries WHERE company_id = :companyId AND is_deleted = 0 ORDER BY entry_date DESC, timestamp DESC")
    fun observeAllCompanyEntries(companyId: String): Flow<List<RokadEntryEntity>>

    @Query("SELECT * FROM rokad_entries WHERE company_id = :companyId AND book_type = 'UCHANTI' AND flow_type = 'NAAM' AND (reference_invoice_id IS NULL OR reference_invoice_id NOT LIKE 'SETTLED:%') AND is_deleted = 0 ORDER BY timestamp DESC")
    fun observeUnsettledUchanti(companyId: String): Flow<List<RokadEntryEntity>>

    @Query("SELECT * FROM rokad_entries WHERE company_id = :companyId AND entry_date = :date AND book_type = :bookType AND is_deleted = 0 ORDER BY timestamp ASC")
    suspend fun getEntriesForDateSnapshot(companyId: String, date: String, bookType: String): List<RokadEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: RokadEntryEntity)

    @Query("UPDATE rokad_entries SET is_deleted = 1, updated_at = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long)
}

@Dao
interface InvoiceDao {
    @Query("SELECT * FROM invoices WHERE company_id = :companyId AND is_deleted = 0 ORDER BY timestamp DESC")
    fun observeAllInvoices(companyId: String): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoices WHERE company_id = :companyId AND is_deleted = 0 ORDER BY timestamp DESC")
    suspend fun getAllInvoicesSnapshot(companyId: String): List<InvoiceEntity>

    @Query("SELECT * FROM invoice_lines WHERE invoice_id = :invoiceId")
    suspend fun getLinesForInvoice(invoiceId: String): List<InvoiceLineEntity>

    @Query(
        """
        SELECT il.item_id AS itemId, il.rate AS rate, il.unitName AS unitName,
               inv.invoice_date AS invoiceDate, inv.voucher_type AS voucherType
        FROM invoice_lines il
        INNER JOIN invoices inv ON il.invoice_id = inv.id
        WHERE inv.company_id = :companyId
          AND inv.party_id = :partyId
          AND inv.is_deleted = 0
        ORDER BY inv.timestamp DESC
        """
    )
    fun observePartyDealHistory(companyId: String, partyId: String): Flow<List<HistoricalDealRate>>

    @Query("SELECT COUNT(*) FROM invoices WHERE company_id = :companyId")
    suspend fun countInvoices(companyId: String): Int

    @Query("SELECT * FROM invoices WHERE id = :invoiceId LIMIT 1")
    suspend fun getInvoiceById(invoiceId: String): InvoiceEntity?

    @Query(
        """
        SELECT il.item_id AS itemId, il.rate AS rate, il.unitName AS unitName,
               inv.invoice_date AS invoiceDate, inv.voucher_type AS voucherType
        FROM invoice_lines il
        INNER JOIN invoices inv ON il.invoice_id = inv.id
        WHERE inv.company_id = :companyId
          AND inv.voucher_type = 'PURCHASE'
          AND inv.is_deleted = 0
        ORDER BY inv.timestamp DESC
        """
    )
    fun observeRecentPurchaseDeals(companyId: String): Flow<List<HistoricalDealRate>>

    @Query("UPDATE invoices SET printed_at = :printedAt, updated_at = :printedAt WHERE id = :invoiceId")
    suspend fun markInvoicePrinted(invoiceId: String, printedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvoice(invoice: InvoiceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLines(lines: List<InvoiceLineEntity>)
}

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal_entries WHERE company_id = :companyId AND is_deleted = 0 ORDER BY timestamp DESC")
    fun observeAllJournals(companyId: String): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE company_id = :companyId AND is_deleted = 0 ORDER BY timestamp ASC")
    suspend fun getAllJournalsSnapshot(companyId: String): List<JournalEntryEntity>

    @Query("SELECT * FROM journal_entries WHERE party_id = :partyId AND account_head = 'PARTY_ACCOUNT' AND is_deleted = 0 ORDER BY timestamp ASC")
    fun observePartyAccountEntries(partyId: String): Flow<List<JournalEntryEntity>>

    @Query("UPDATE journal_entries SET is_deleted = 1, updated_at = :updatedAt WHERE voucher_id = :voucherId")
    suspend fun softDeleteByVoucher(voucherId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<JournalEntryEntity>)
}

@Dao
interface ShopMemberDao {
    @Query("SELECT * FROM shop_members WHERE shop_id = :shopId ORDER BY CASE role WHEN 'OWNER' THEN 0 WHEN 'MANAGER' THEN 1 WHEN 'ACCOUNTANT' THEN 2 ELSE 3 END, display_name ASC")
    fun observeMembersForShop(shopId: String): Flow<List<ShopMemberEntity>>

    @Query("SELECT * FROM shop_members WHERE shop_id = :shopId")
    suspend fun getMembersSnapshot(shopId: String): List<ShopMemberEntity>

    @Query("SELECT * FROM shop_members WHERE shop_id = :shopId AND LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getMemberByEmail(shopId: String, email: String): ShopMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(member: ShopMemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(members: List<ShopMemberEntity>)

    @Query("DELETE FROM shop_members WHERE shop_id = :shopId")
    suspend fun clearShopMembers(shopId: String)
}

@Dao
interface ShopInviteDao {
    @Query("SELECT * FROM shop_invites WHERE shop_id = :shopId ORDER BY created_at DESC")
    fun observeInvitesForShop(shopId: String): Flow<List<ShopInviteEntity>>

    @Query("SELECT * FROM shop_invites WHERE code = :code LIMIT 1")
    suspend fun getInviteByCode(code: String): ShopInviteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(invite: ShopInviteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(invites: List<ShopInviteEntity>)

    @Query("UPDATE shop_invites SET is_active = 0 WHERE id = :inviteId")
    suspend fun deactivateInvite(inviteId: String)
}

@Dao
interface HoldBillCartDao {
    @Query("SELECT * FROM hold_bill_carts WHERE company_id = :companyId ORDER BY slot_index ASC")
    fun observeCarts(companyId: String): Flow<List<HoldBillCartEntity>>

    @Query("SELECT * FROM hold_bill_carts WHERE company_id = :companyId ORDER BY slot_index ASC")
    suspend fun getCartsSnapshot(companyId: String): List<HoldBillCartEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cart: HoldBillCartEntity)

    @Query("DELETE FROM hold_bill_carts WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface StaffPayrollDao {
    @Query("SELECT * FROM staff_payroll WHERE company_id = :companyId AND is_deleted = 0 ORDER BY month_iso DESC, staffName ASC")
    fun observePayroll(companyId: String): Flow<List<StaffPayrollEntity>>

    @Query("SELECT * FROM staff_payroll WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getPayrollSnapshot(companyId: String): List<StaffPayrollEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: StaffPayrollEntity)

    @Query("UPDATE staff_payroll SET is_deleted = 1, updated_at = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long)
}
