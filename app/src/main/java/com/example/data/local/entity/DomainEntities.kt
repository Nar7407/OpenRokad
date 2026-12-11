package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "companies")
data class CompanyEntity(
    @PrimaryKey val id: String,
    val name: String,
    val gstin: String = "",
    val phone: String = "",
    val address: String = "",
    val upiId: String = "",
    val financialYear: String = "2026-27",
    val openingCash: Double = 0.0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "device_id") val deviceId: String = "",
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "parties",
    indices = [
        Index(value = ["company_id"]),
        Index(value = ["name"]),
        Index(value = ["nickname"]),
        Index(value = ["city_area"]),
        Index(value = ["is_deleted"])
    ]
)
data class PartyEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "company_id") val companyId: String = "default-co",
    val name: String,
    val nickname: String = "",
    val phone: String = "",
    val gstin: String = "",
    val address: String = "",
    @ColumnInfo(name = "city_area") val cityArea: String = "",
    val stateName: String = "",
    /** REGULAR, COMPOSITION, UNREGISTERED */
    val dealerType: String = "REGULAR",
    /** CUSTOMER, SUPPLIER, or BOTH */
    val partyType: String = "CUSTOMER",
    /** Positive = Receivable (customer owes shop), Negative = Payable (shop owes supplier) */
    val openingBalance: Double = 0.0,
    val currentBalance: Double = 0.0,
    val lastTransactionAt: Long = System.currentTimeMillis(),
    val creditDaysLimit: Int = 30,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "device_id") val deviceId: String = "",
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "items",
    indices = [
        Index(value = ["company_id"]),
        Index(value = ["barcode"]),
        Index(value = ["name"]),
        Index(value = ["is_deleted"])
    ]
)
data class ItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "company_id") val companyId: String = "default-co",
    val name: String,
    val hindiName: String = "",
    val barcode: String = "",
    val hsnCode: String = "",
    val primaryUnit: String = "Box",
    val secondaryUnit: String = "Pcs",
    val conversionFactor: Double = 1.0,
    val saleRatePrimary: Double = 0.0,
    val saleRateSecondary: Double = 0.0,
    val purchaseRateSecondary: Double = 0.0,
    val gstRatePercent: Double = 0.0,
    val isTaxInclusive: Boolean = false,
    val stockInSecondaryUnits: Double = 0.0,
    val lowStockThreshold: Double = 10.0,
    val godownName: String = "Main Shop",
    val isDeadStock: Boolean = false,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "device_id") val deviceId: String = "",
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "godown_stocks",
    primaryKeys = ["company_id", "item_id", "godown_name"]
)
data class GodownStockEntity(
    @ColumnInfo(name = "company_id") val companyId: String = "default-co",
    @ColumnInfo(name = "item_id") val itemId: String,
    @ColumnInfo(name = "godown_name") val godownName: String,
    val qtySecondary: Double = 0.0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "bom_recipes",
    indices = [Index(value = ["company_id"])]
)
data class BomRecipeEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "company_id") val companyId: String = "default-co",
    val name: String,
    val rawItemId: String,
    val rawItemName: String,
    val rawQtyPerBatch: Double,
    val finishedItemId: String,
    val finishedItemName: String,
    val finishedQtyPerBatch: Double,
    val byProductItemId: String? = null,
    val byProductItemName: String = "",
    val byProductQtyPerBatch: Double = 0.0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "reminders_todos",
    indices = [Index(value = ["company_id"]), Index(value = ["is_completed"])]
)
data class ReminderTodoEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "company_id") val companyId: String = "default-co",
    val title: String,
    val partyId: String? = null,
    val partyName: String = "",
    val amount: Double = 0.0,
    val dueDateIso: String = "",
    /** PAYMENT_REMINDER or TODO */
    val kind: String = "PAYMENT_REMINDER",
    @ColumnInfo(name = "is_completed") val isCompleted: Boolean = false,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "device_id") val deviceId: String = "",
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "rokad_entries",
    indices = [
        Index(value = ["company_id"]),
        Index(value = ["entry_date"]),
        Index(value = ["book_type"]),
        Index(value = ["party_id"]),
        Index(value = ["flow_type"]),
        Index(value = ["is_deleted"])
    ]
)
data class RokadEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "company_id") val companyId: String = "default-co",
    /** yyyy-MM-dd */
    @ColumnInfo(name = "entry_date") val entryDate: String,
    val timestamp: Long = System.currentTimeMillis(),
    /** ROKAD (Main Cashbook) or HOLAYTI (Petty Cash) */
    @ColumnInfo(name = "book_type") val bookType: String = "ROKAD",
    /** JAMA (Cash In / Cr) or NAAM (Cash Out / Dr) */
    @ColumnInfo(name = "flow_type") val flowType: String,
    @ColumnInfo(name = "party_id") val partyId: String? = null,
    @ColumnInfo(name = "party_name") val partyName: String,
    val amount: Double,
    val discountOrExpense: Double = 0.0,
    /** CASH, UPI, BANK */
    @ColumnInfo(name = "payment_mode") val paymentMode: String = "CASH",
    val narration: String = "",
    @ColumnInfo(name = "attachment_uri") val attachmentUri: String = "",
    @ColumnInfo(name = "reference_invoice_id") val referenceInvoiceId: String? = null,
    @ColumnInfo(name = "actor_email") val actorEmail: String = "",
    @ColumnInfo(name = "actor_role") val actorRole: String = "OWNER",
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "device_id") val deviceId: String = "",
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "journal_entries",
    indices = [
        Index(value = ["company_id"]),
        Index(value = ["voucher_id"]),
        Index(value = ["party_id"]),
        Index(value = ["entry_date"]),
        Index(value = ["account_head"])
    ]
)
data class JournalEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "company_id") val companyId: String = "default-co",
    @ColumnInfo(name = "voucher_id") val voucherId: String,
    /** ROKAD_JAMA, ROKAD_NAAM, HOLAYTI_JAMA, HOLAYTI_NAAM, SALE_INVOICE, PURCHASE_INVOICE */
    @ColumnInfo(name = "voucher_type") val voucherType: String,
    @ColumnInfo(name = "entry_date") val entryDate: String,
    val timestamp: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "account_head") val accountHead: String,
    @ColumnInfo(name = "party_id") val partyId: String? = null,
    val debit: Double = 0.0,
    val credit: Double = 0.0,
    val narration: String = "",
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "device_id") val deviceId: String = "",
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "invoices",
    indices = [
        Index(value = ["company_id"]),
        Index(value = ["invoice_date"]),
        Index(value = ["voucher_type"]),
        Index(value = ["party_id"]),
        Index(value = ["is_deleted"])
    ]
)
data class InvoiceEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "company_id") val companyId: String = "default-co",
    /** SALE, PURCHASE, or INVENTORY_ONLY */
    @ColumnInfo(name = "voucher_type") val voucherType: String = "SALE",
    @ColumnInfo(name = "invoice_number") val invoiceNumber: String,
    @ColumnInfo(name = "invoice_date") val invoiceDate: String,
    val timestamp: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "party_id") val partyId: String? = null,
    @ColumnInfo(name = "party_name") val partyName: String,
    @ColumnInfo(name = "party_phone") val partyPhone: String = "",
    @ColumnInfo(name = "party_gstin") val partyGstin: String = "",
    val isInterstate: Boolean = false,
    val isTaxInclusive: Boolean = false,
    val isRcm: Boolean = false,
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val freightLabourCharge: Double = 0.0,
    val cgstTotal: Double = 0.0,
    val sgstTotal: Double = 0.0,
    val igstTotal: Double = 0.0,
    val roundOff: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paidAmount: Double = 0.0,
    val paymentMode: String = "CASH",
    val cashTendered: Double = 0.0,
    val cashReturnChange: Double = 0.0,
    val previousBalanceSnapshot: Double = 0.0,
    @ColumnInfo(name = "attachment_uri") val attachmentUri: String = "",
    @ColumnInfo(name = "actor_email") val actorEmail: String = "",
    @ColumnInfo(name = "actor_role") val actorRole: String = "OWNER",
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "device_id") val deviceId: String = "",
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "invoice_lines",
    indices = [
        Index(value = ["invoice_id"]),
        Index(value = ["item_id"])
    ]
)
data class InvoiceLineEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "invoice_id") val invoiceId: String,
    @ColumnInfo(name = "item_id") val itemId: String,
    val itemName: String,
    val hsnCode: String = "",
    val talpatiExpression: String = "",
    val pieceCount: Int = 1,
    val computedQty: Double = 1.0,
    val unitName: String = "Pcs",
    val isPrimaryUnit: Boolean = false,
    val conversionFactor: Double = 1.0,
    val rate: Double = 0.0,
    val gstRatePercent: Double = 0.0,
    val taxableAmount: Double = 0.0,
    val gstAmount: Double = 0.0,
    val lineTotal: Double = 0.0
)

@Serializable
@Entity(
    tableName = "party_item_rates",
    primaryKeys = ["party_id", "item_id"]
)
data class PartyItemRateEntity(
    @ColumnInfo(name = "party_id") val partyId: String,
    @ColumnInfo(name = "item_id") val itemId: String,
    val lastRate: Double,
    val lastUnitName: String,
    val isPrimaryUnit: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class InvoiceWithLinesPayload(
    val invoice: InvoiceEntity,
    val lines: List<InvoiceLineEntity>
)
