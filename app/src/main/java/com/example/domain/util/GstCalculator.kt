package com.example.domain.util

import kotlin.math.round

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
    val lastBilledRateForParty: Double? = null
) {
    val activeUnitName: String get() = if (isPrimaryUnit) primaryUnit else secondaryUnit
    val grossAmount: Double get() = round2(computedQty * rate)
    val taxableAmount: Double
        get() = if (isTaxInclusive && gstRatePercent > 0.0) {
            round2(grossAmount / (1.0 + gstRatePercent / 100.0))
        } else {
            grossAmount
        }
    val gstAmount: Double
        get() = if (isTaxInclusive && gstRatePercent > 0.0) {
            round2(grossAmount - taxableAmount)
        } else {
            round2(taxableAmount * (gstRatePercent / 100.0))
        }
    val lineTotal: Double get() = round2(taxableAmount + gstAmount)
}

data class BillTotals(
    val subtotal: Double,
    val discountAmount: Double,
    val freightLabourCharge: Double,
    val cgstTotal: Double,
    val sgstTotal: Double,
    val igstTotal: Double,
    val rawTotalBeforeRoundOff: Double,
    val roundOff: Double,
    val grandTotal: Double,
    val cashReturnChange: Double
)

object GstCalculator {
    fun computeBillTotals(
        lines: List<BillLineDraft>,
        isInterstate: Boolean,
        isTaxInclusive: Boolean = false,
        isRcm: Boolean = false,
        billDiscount: Double,
        freightLabourCharge: Double,
        paidAmount: Double,
        cashTendered: Double
    ): BillTotals {
        val adjustedLines = lines.map { it.copy(isTaxInclusive = isTaxInclusive) }
        val subtotal = round2(adjustedLines.sumOf { it.taxableAmount })
        val safeDiscount = billDiscount.coerceIn(0.0, subtotal)
        val discountRatio = if (subtotal > 0.0) (subtotal - safeDiscount) / subtotal else 1.0

        var cgst = 0.0
        var sgst = 0.0
        var igst = 0.0

        for (line in adjustedLines) {
            val discountedTaxable = line.taxableAmount * discountRatio
            val tax = discountedTaxable * (line.gstRatePercent / 100.0)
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

        val safeFreight = freightLabourCharge.coerceAtLeast(0.0)
        // Under Reverse Charge Mechanism (RCM), tax is paid directly to Govt rather than collected on invoice total
        val payableTaxOnInvoice = if (isRcm) 0.0 else (cgst + sgst + igst)
        val rawTotal = round2((subtotal - safeDiscount) + payableTaxOnInvoice + safeFreight)
        val roundedGrandTotal = round(rawTotal)
        val roundOff = round2(roundedGrandTotal - rawTotal)
        val change = if (cashTendered > paidAmount && paidAmount > 0.0) {
            round2(cashTendered - paidAmount)
        } else {
            0.0
        }

        return BillTotals(
            subtotal = subtotal,
            discountAmount = round2(safeDiscount),
            freightLabourCharge = round2(safeFreight),
            cgstTotal = cgst,
            sgstTotal = sgst,
            igstTotal = igst,
            rawTotalBeforeRoundOff = rawTotal,
            roundOff = roundOff,
            grandTotal = roundedGrandTotal,
            cashReturnChange = change
        )
    }
}

fun round2(value: Double): Double = round(value * 100.0) / 100.0
