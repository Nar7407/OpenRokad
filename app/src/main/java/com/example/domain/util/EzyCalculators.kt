package com.example.domain.util

import kotlin.math.pow
import kotlin.math.round

data class GstinLookupResult(
    val isValidFormat: Boolean,
    val stateCode: String,
    val stateName: String,
    val panNumber: String,
    val dealerType: String,
    val suggestedFirmTitle: String
)

data class SandboxLedgerLine(
    val id: String,
    val label: String,
    val daysAgo: Int,
    val amount: Double,
    val isDebit: Boolean // true = Receivable/Sale, false = Jama Payment
)

data class InterestSimulationResult(
    val principalNet: Double,
    val chargeableDaysAverage: Int,
    val totalInterest: Double,
    val totalPayableWithInterest: Double,
    val effectiveAnnualRate: Double
)

data class LoanEmiResult(
    val monthlyEmi: Double,
    val totalInterest: Double,
    val totalPayable: Double
)

object EzyCalculators {

    /** Statutory GST tax slabs (RCM supported on every voucher) */
    val standardGstSlabs: List<Double> = listOf(0.0, 5.0, 12.0, 18.0, 28.0)

    /** Standard system accounting heads */
    val standardAccountHeads: List<String> = listOf(
        "CASH_IN_HAND",
        "UPI_BANK",
        "SALES_ACCOUNT",
        "PURCHASE_ACCOUNT",
        "ROUND_OFF",
        "DISCOUNT_ALLOWED",
        "SHOP_EXPENSE",
        "FREIGHT_INCOME"
    )

    val financialYearOptions: List<String> = listOf("2025-26", "2026-27", "2027-28")

    private val gstStateCodes = mapOf(
        "01" to "Jammu & Kashmir", "02" to "Himachal Pradesh", "03" to "Punjab",
        "04" to "Chandigarh", "05" to "Uttarakhand", "06" to "Haryana",
        "07" to "Delhi", "08" to "Rajasthan", "09" to "Uttar Pradesh",
        "10" to "Bihar", "11" to "Sikkim", "12" to "Arunachal Pradesh",
        "13" to "Nagaland", "14" to "Manipur", "15" to "Mizoram",
        "16" to "Tripura", "17" to "Meghalaya", "18" to "Assam",
        "19" to "West Bengal", "20" to "Jharkhand", "21" to "Odisha",
        "22" to "Chhattisgarh", "23" to "Madhya Pradesh", "24" to "Gujarat",
        "27" to "Maharashtra", "29" to "Karnataka", "30" to "Goa",
        "32" to "Kerala", "33" to "Tamil Nadu", "36" to "Telangana",
        "37" to "Andhra Pradesh"
    )

    private val gstinRegex = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$")

    /**
     * Offline-first deterministic GSTIN decoder: parses Indian state code, PAN, entity type,
     * and dealer classification directly from the 15-character GSTIN without needing cloud APIs.
     */
    fun parseGstin(raw: String): GstinLookupResult {
        val clean = raw.trim().uppercase()
        val valid = gstinRegex.matches(clean)
        val stateCode = clean.take(2)
        val stateName = gstStateCodes[stateCode] ?: "Unknown State"
        val pan = if (clean.length >= 12) clean.substring(2, 12) else ""
        val entityChar = pan.getOrNull(3)
        val entityHint = when (entityChar) {
            'P' -> "Proprietorship"
            'F' -> "Partnership Firm"
            'C' -> "Pvt/Public Ltd Co."
            'H' -> "HUF Traders"
            'T' -> "Trust / Society"
            else -> "Commercial Enterprise"
        }
        val dealerType = if (valid) "REGULAR" else "UNREGISTERED"
        return GstinLookupResult(
            isValidFormat = valid,
            stateCode = stateCode,
            stateName = stateName,
            panNumber = pan,
            dealerType = dealerType,
            suggestedFirmTitle = if (valid) "$entityHint ($stateName)" else ""
        )
    }

    /**
     * Calculates Mahajani (₹ per ₹100 per month, 30-day lunar/bahi cycle) OR Simple Annual % interest
     * on sandbox ledger entries with grace days without touching real Room books.
     */
    fun simulateInterest(
        entries: List<SandboxLedgerLine>,
        isMahajaniMonthly: Boolean,
        rateInput: Double, // e.g., 1.5 for ₹1.50/100/month OR 18.0 for 18% p.a.
        graceDays: Int
    ): InterestSimulationResult {
        val safeGrace = graceDays.coerceAtLeast(0)
        val annualRate = if (isMahajaniMonthly) rateInput * 12.0 else rateInput
        var principalNet = 0.0
        var totalInterest = 0.0
        var weightedDaysSum = 0.0
        var debitWeight = 0.0

        for (line in entries) {
            val effectiveDays = (line.daysAgo - safeGrace).coerceAtLeast(0)
            val dailyInterest = if (isMahajaniMonthly) {
                line.amount * (rateInput / 100.0) * (effectiveDays / 30.0)
            } else {
                line.amount * (annualRate / 100.0) * (effectiveDays / 365.0)
            }
            if (line.isDebit) {
                principalNet += line.amount
                totalInterest += dailyInterest
                weightedDaysSum += effectiveDays * line.amount
                debitWeight += line.amount
            } else {
                principalNet -= line.amount
                totalInterest -= dailyInterest
            }
        }

        val clampedInterest = round2(totalInterest.coerceAtLeast(0.0))
        val clampedPrincipal = round2(principalNet)
        val avgDays = if (debitWeight > 0.0) (weightedDaysSum / debitWeight).toInt() else 0

        return InterestSimulationResult(
            principalNet = clampedPrincipal,
            chargeableDaysAverage = avgDays,
            totalInterest = clampedInterest,
            totalPayableWithInterest = round2(clampedPrincipal + clampedInterest),
            effectiveAnnualRate = round2(annualRate)
        )
    }

    fun calculateLoanEmi(principal: Double, annualRatePercent: Double, months: Int): LoanEmiResult {
        if (principal <= 0.0 || months <= 0) return LoanEmiResult(0.0, 0.0, 0.0)
        val r = (annualRatePercent / 12.0) / 100.0
        val emi = if (r <= 0.0) {
            principal / months
        } else {
            val factor = (1.0 + r).pow(months)
            principal * r * factor / (factor - 1.0)
        }
        val totalPay = emi * months
        return LoanEmiResult(
            monthlyEmi = round2(emi),
            totalInterest = round2((totalPay - principal).coerceAtLeast(0.0)),
            totalPayable = round2(totalPay)
        )
    }
}
