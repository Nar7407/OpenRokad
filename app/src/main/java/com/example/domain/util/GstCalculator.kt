package com.example.domain.util

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.round

@Serializable
data class BillLineDraft(
    val id: String,
    val itemId: String,
    val itemName: String,
    val hsnCode: String,
    val talpatiExpression: String,
    val pieceCount: Int,
    val computedQty: Double,
    val primaryUnit: String,
    val secondaryUnit: String,
    val conversionFactor: Double,
    val isPrimaryUnit: Boolean,
    val rate: Double,
    val gstRatePercent: Double,
    val isTaxInclusive: Boolean = false,
    val lastBilledRateForParty: Double? = null,
    val isReturnLine: Boolean = false,
    val markaRemarks: String = "",
    val mrp: Double = 0.0,
    val wholesaleRate: Double = 0.0,
    val cascadeDiscountExpr: String = "",
    val serialNumbers: String = "",
    val trackSerials: Boolean = false,
    val isServiceItem: Boolean = false,
    val isFixedAsset: Boolean = false,
    val gstSlabThreshold: Double = 0.0,
    val gstRateAboveThreshold: Double = 0.0,
    val godownName: String = "Main Shop",
    val brand: String = "",
    val articleNo: String = "",
    val color: String = "",
    val selectedSize: String = "",
    val sizeStockJson: String = "",
    val sizeBreakdownJson: String = "",
    val pairsPerCarton: Int = 12
) {
    val isFootwearLine: Boolean
        get() = sizeStockJson.isNotBlank() || articleNo.isNotBlank() || selectedSize.isNotBlank() || sizeBreakdownJson.isNotBlank()

    val activeUnitName: String
        get() = if (isServiceItem) "Svc" else if (isPrimaryUnit) primaryUnit else secondaryUnit

    val signedQty: Double
        get() = if (isServiceItem) {
            val q = abs(computedQty).takeIf { it > 0.0 } ?: 1.0
            if (isReturnLine) -q else q
        } else {
            if (isReturnLine) -abs(computedQty) else abs(computedQty)
        }

    /**
     * Net rate per single pair/piece (accounting for carton factor and cascade discount)
     * used for GST rate-slab rules (e.g., Footwear <= ₹1,000 at 5%, > ₹1,000 at 18%).
     */
    val netUnitRateForSlab: Double
        get() {
            val singleUnitRate = if (isPrimaryUnit && conversionFactor > 1.0) {
                rate / conversionFactor
            } else {
                rate
            }
            val discOnUnit = GstCalculator.computeCascadeDiscount(cascadeDiscountExpr, singleUnitRate)
            return round2((singleUnitRate - discOnUnit).coerceAtLeast(0.0))
        }

    /**
     * Rate-Slab GST rule (e.g., Footwear: <= ₹1000 at 5%, > ₹1000 at 18%; Apparel: 5% / 12%).
     */
    val effectiveGstRatePercent: Double
        get() = if (gstSlabThreshold > 0.0 && gstRateAboveThreshold > 0.0 && netUnitRateForSlab > gstSlabThreshold) {
            gstRateAboveThreshold
        } else {
            gstRatePercent
        }

    val grossBeforeDiscount: Double get() = round2(signedQty * rate)

    /**
     * Cascade discount parser: "5+3+1" applies 5%, then 3% on remaining, then 1% on remaining.
     */
    val cascadeDiscountAmount: Double
        get() = GstCalculator.computeCascadeDiscount(cascadeDiscountExpr, grossBeforeDiscount)

    val grossAmount: Double get() = round2(grossBeforeDiscount - cascadeDiscountAmount)

    val taxableAmount: Double
        get() = if (isTaxInclusive && effectiveGstRatePercent > 0.0) {
            round2(grossAmount / (1.0 + effectiveGstRatePercent / 100.0))
        } else {
            grossAmount
        }

    val gstAmount: Double
        get() = if (isTaxInclusive && effectiveGstRatePercent > 0.0) {
            round2(grossAmount - taxableAmount)
        } else {
            round2(taxableAmount * (effectiveGstRatePercent / 100.0))
        }

    val lineTotal: Double get() = round2(taxableAmount + gstAmount)

    /**
     * Weight/base-unit contribution for Total Transport Weight at bill footer.
     */
    val transportWeightUnits: Double
        get() = if (isServiceItem) 0.0 else if (isPrimaryUnit) abs(computedQty) * conversionFactor else abs(computedQty)
}

data class BillTotals(
    val subtotal: Double,
    val discountAmount: Double,
    val lineCascadeDiscountTotal: Double = 0.0,
    val freightAmount: Double,
    val hamaliAmount: Double,
    val mandiTaxAmount: Double = 0.0,
    val brokerageAmount: Double = 0.0,
    val freightLabourCharge: Double,
    val cgstTotal: Double,
    val sgstTotal: Double,
    val igstTotal: Double,
    val rawTotalBeforeRoundOff: Double,
    val roundOff: Double,
    val grandTotal: Double,
    val cashReturnChange: Double,
    val totalTransportWeight: Double = 0.0
)

object GstCalculator {

    /**
     * Parses a cascade discount expression such as "5+3+1" or "10+2" or "5".
     * Returns the signed discount amount to subtract from [grossAmount].
     */
    fun computeCascadeDiscount(expr: String, grossAmount: Double): Double {
        if (expr.isBlank() || grossAmount == 0.0) return 0.0
        val steps = expr.split("+", ",", " ")
            .mapNotNull { token -> token.trim().removeSuffix("%").toDoubleOrNull() }
            .filter { it > 0.0 && it < 100.0 }
        if (steps.isEmpty()) return 0.0
        var remaining = abs(grossAmount)
        for (pct in steps) {
            remaining *= (1.0 - pct / 100.0)
        }
        val discount = round2(abs(grossAmount) - remaining)
        return if (grossAmount < 0.0) -discount else discount
    }

    fun computeBillTotals(
        lines: List<BillLineDraft>,
        isInterstate: Boolean,
        isTaxInclusive: Boolean = false,
        isRcm: Boolean = false,
        billDiscount: Double,
        freightLabourCharge: Double = 0.0,
        freightAmount: Double = freightLabourCharge,
        hamaliAmount: Double = 0.0,
        mandiTaxAmount: Double = 0.0,
        brokerageAmount: Double = 0.0,
        paidAmount: Double,
        cashTendered: Double
    ): BillTotals {
        val adjustedLines = lines.map { line ->
            // Respect per-line inclusive flag when enabled, or global bill-level inclusive toggle
            line.copy(isTaxInclusive = line.isTaxInclusive || isTaxInclusive)
        }
        val subtotal = round2(adjustedLines.sumOf { it.taxableAmount })
        val lineCascadeTotal = round2(adjustedLines.sumOf { abs(it.cascadeDiscountAmount) })
        val safeDiscount = if (subtotal > 0.0) billDiscount.coerceIn(0.0, subtotal) else 0.0
        val discountRatio = if (subtotal > 0.0) (subtotal - safeDiscount) / subtotal else 1.0

        var cgst = 0.0
        var sgst = 0.0
        var igst = 0.0

        for (line in adjustedLines) {
            val discountedTaxable = if (line.taxableAmount > 0.0) line.taxableAmount * discountRatio else line.taxableAmount
            val tax = discountedTaxable * (line.effectiveGstRatePercent / 100.0)
            if (isInterstate) {
                igst += tax
            } else {
                cgst += tax / 2.0
                sgst += tax / 2.0
            }
        }

        cgst = round2(cgst)
        sgst = round2(sgst)
        igst = round2(igst)

        val safeFreight = freightAmount.coerceAtLeast(0.0)
        val safeHamali = hamaliAmount.coerceAtLeast(0.0)
        val safeMandiTax = mandiTaxAmount.coerceAtLeast(0.0)
        val safeBrokerage = brokerageAmount.coerceAtLeast(0.0)
        val combinedAddCharges = round2(safeFreight + safeHamali + safeMandiTax + safeBrokerage)
        // Under Reverse Charge Mechanism (RCM), tax is paid directly to Govt rather than collected on invoice total
        val payableTaxOnInvoice = if (isRcm) 0.0 else (cgst + sgst + igst)
        val rawTotal = round2((subtotal - safeDiscount) + payableTaxOnInvoice + combinedAddCharges)
        val roundedGrandTotal = round(rawTotal)
        val roundOff = round2(roundedGrandTotal - rawTotal)

        val effectiveCashTarget = when {
            paidAmount > 0.0 -> paidAmount
            roundedGrandTotal > 0.0 -> roundedGrandTotal
            else -> 0.0
        }
        val change = if (cashTendered > effectiveCashTarget && effectiveCashTarget > 0.0) {
            round2(cashTendered - effectiveCashTarget)
        } else {
            0.0
        }
        val transportWeight = round2(adjustedLines.sumOf { it.transportWeightUnits })

        return BillTotals(
            subtotal = subtotal,
            discountAmount = round2(safeDiscount),
            lineCascadeDiscountTotal = lineCascadeTotal,
            freightAmount = round2(safeFreight),
            hamaliAmount = round2(safeHamali),
            mandiTaxAmount = round2(safeMandiTax),
            brokerageAmount = round2(safeBrokerage),
            freightLabourCharge = combinedAddCharges,
            cgstTotal = cgst,
            sgstTotal = sgst,
            igstTotal = igst,
            rawTotalBeforeRoundOff = rawTotal,
            roundOff = roundOff,
            grandTotal = roundedGrandTotal,
            cashReturnChange = change,
            totalTransportWeight = transportWeight
        )
    }
}

fun round2(value: Double): Double = round(value * 100.0) / 100.0
