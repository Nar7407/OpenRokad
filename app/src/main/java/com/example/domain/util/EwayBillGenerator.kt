package com.example.domain.util

import com.example.data.local.ShopSettings
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.InvoiceLineEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
data class EwayBillItemJson(
    val itemNo: Int,
    val productName: String,
    val productDesc: String,
    val hsnCode: Int,
    val quantity: Double,
    val qtyUnit: String,
    val taxableAmount: Double,
    val sgstRate: Double,
    val cgstRate: Double,
    val igstRate: Double,
    val cessRate: Double = 0.0
)

@Serializable
data class EwayBillEntryJson(
    val userGstin: String,
    val supplyType: String = "O",
    val subSupplyType: Int = 1,
    val docType: String = "INV",
    val docNo: String,
    val docDate: String,
    val fromGstin: String,
    val fromTrdName: String,
    val fromAddr1: String,
    val fromStateCode: Int,
    val actFromStateCode: Int,
    val toGstin: String,
    val toTrdName: String,
    val toStateCode: Int,
    val actToStateCode: Int,
    val totalValue: Double,
    val cgstValue: Double,
    val sgstValue: Double,
    val igstValue: Double,
    val cessValue: Double = 0.0,
    val totInvValue: Double,
    val transMode: Int = 1,
    val transDistance: Int,
    val transporterName: String,
    val transporterId: String,
    val vehicleNo: String,
    val vehicleType: String = "R",
    val itemList: List<EwayBillItemJson>
)

@Serializable
data class EwayBillRootJson(
    val version: String = "1.0.0420",
    val billLists: List<EwayBillEntryJson>
)

/**
 * Generates NIC E-Way Bill portal-ready JSON (`version: 1.0.0420`) for GST Sales Invoices >= ₹50,000.
 */
object EwayBillGenerator {

    private val prettyJson = Json { prettyPrint = true; encodeDefaults = true }

    fun generateNicJson(
        invoice: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        settings: ShopSettings,
        transporterName: String,
        transporterId: String,
        vehicleNo: String,
        distanceKm: Int
    ): String {
        val fromGstin = settings.shopGstin.trim().uppercase(Locale.ENGLISH).ifBlank { "URP" }
        val toGstin = invoice.partyGstin.trim().uppercase(Locale.ENGLISH).ifBlank { "URP" }
        val fromState = fromGstin.take(2).toIntOrNull() ?: 27
        val toState = toGstin.take(2).toIntOrNull() ?: fromState

        val nicDate = try {
            LocalDate.parse(invoice.invoiceDate).format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH))
        } catch (_: Exception) {
            invoice.invoiceDate
        }

        val itemList = lines.mapIndexed { idx, line ->
            val hsnInt = line.hsnCode.filter { it.isDigit() }.take(8).toIntOrNull() ?: 9999
            val cgstR = if (invoice.isInterstate) 0.0 else round2(line.gstRatePercent / 2.0)
            val sgstR = if (invoice.isInterstate) 0.0 else round2(line.gstRatePercent / 2.0)
            val igstR = if (invoice.isInterstate) round2(line.gstRatePercent) else 0.0
            EwayBillItemJson(
                itemNo = idx + 1,
                productName = line.itemName.take(50),
                productDesc = buildString {
                    append(line.itemName)
                    if (line.serialNumbers.isNotBlank()) append(" [SN: ${line.serialNumbers}]")
                }.take(100),
                hsnCode = hsnInt,
                quantity = round2(kotlin.math.abs(line.computedQty)),
                qtyUnit = normalizeUqc(line.unitName),
                taxableAmount = round2(kotlin.math.abs(line.taxableAmount)),
                sgstRate = sgstR,
                cgstRate = cgstR,
                igstRate = igstR
            )
        }

        val entry = EwayBillEntryJson(
            userGstin = fromGstin,
            supplyType = if (invoice.voucherType == "PURCHASE") "I" else "O",
            docNo = invoice.invoiceNumber,
            docDate = nicDate,
            fromGstin = fromGstin,
            fromTrdName = settings.shopName.ifBlank { "Open Rokad Firm" }.take(60),
            fromAddr1 = settings.shopAddress.ifBlank { "Shop Counter" }.take(80),
            fromStateCode = fromState,
            actFromStateCode = fromState,
            toGstin = toGstin,
            toTrdName = invoice.partyName.take(60),
            toStateCode = toState,
            actToStateCode = toState,
            totalValue = round2((invoice.subtotal - invoice.discountAmount).coerceAtLeast(0.0)),
            cgstValue = round2(invoice.cgstTotal),
            sgstValue = round2(invoice.sgstTotal),
            igstValue = round2(invoice.igstTotal),
            totInvValue = round2(invoice.grandTotal),
            transDistance = distanceKm.coerceAtLeast(1),
            transporterName = transporterName.trim().take(60),
            transporterId = transporterId.trim().uppercase(Locale.ENGLISH).take(15),
            vehicleNo = vehicleNo.trim().uppercase(Locale.ENGLISH).replace(" ", "").take(15),
            itemList = itemList
        )

        return prettyJson.encodeToString(EwayBillRootJson(billLists = listOf(entry)))
    }

    private fun normalizeUqc(unit: String): String = when (unit.trim().uppercase(Locale.ENGLISH)) {
        "KG", "KGS", "KILO" -> "KGS"
        "QTL", "QUINTAL" -> "QTL"
        "TON", "MT", "MTS" -> "MTS"
        "M", "MTR", "METER", "METERS" -> "MTR"
        "BOX", "BOXES" -> "BOX"
        "BAG", "BAGS", "BORI" -> "BAG"
        "CTN", "CARTON" -> "CTN"
        "LTR", "L", "LITRE" -> "LTR"
        "DOZ", "DOZEN" -> "DOZ"
        else -> "PCS"
    }
}
