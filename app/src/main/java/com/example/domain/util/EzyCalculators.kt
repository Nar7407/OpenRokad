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

data class HsnItemTemplate(
    val industry: String,
    val name: String,
    val hindiName: String,
    val hsnCode: String,
    val primaryUnit: String,
    val secondaryUnit: String,
    val factor: Double,
    val saleRateSecondary: Double,
    val purchaseRateSecondary: Double,
    val gstPercent: Double
)

object EzyCalculators {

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

    val industryTemplates: Map<String, List<HsnItemTemplate>> = mapOf(
        "Kirana & FMCG" to listOf(
            HsnItemTemplate("Kirana & FMCG", "Aashirvaad Atta 10Kg", "आशीर्वाद आटा 10Kg", "1101", "Bag", "Pack", 5.0, 445.0, 405.0, 5.0),
            HsnItemTemplate("Kirana & FMCG", "Fortune Refined Oil 1L", "फॉर्च्यून रिफाइंड तेल 1L", "1512", "Carton", "Pouch", 16.0, 142.0, 128.0, 5.0),
            HsnItemTemplate("Kirana & FMCG", "Tata Tea Gold 500g", "टाटा टी गोल्ड 500g", "0902", "Case", "Pack", 20.0, 290.0, 258.0, 5.0)
        ),
        "Hardware & Plywood" to listOf(
            HsnItemTemplate("Hardware & Plywood", "19mm Commercial Plywood 8x4", "19mm प्लाइवुड शीट", "4412", "Bundle", "Sheet", 10.0, 1650.0, 1420.0, 18.0),
            HsnItemTemplate("Hardware & Plywood", "Fevicol SH 5Kg Bucket", "फेविकोल SH 5Kg", "3506", "Case", "Bucket", 4.0, 1280.0, 1090.0, 18.0),
            HsnItemTemplate("Hardware & Plywood", "SS Hinges 4-Inch Heavy", "एसएस कब्जा 4 इंच", "8302", "Box", "Pcs", 12.0, 65.0, 48.0, 18.0)
        ),
        "Textile & Saree" to listOf(
            HsnItemTemplate("Textile & Saree", "Cotton Suit Piece 4.5m", "कॉटन सूट पीस", "5208", "Bale", "Set", 20.0, 680.0, 540.0, 5.0),
            HsnItemTemplate("Textile & Saree", "Banarasi Silk Saree", "बनारसी सिल्क साड़ी", "5007", "Box", "Pcs", 6.0, 1850.0, 1450.0, 5.0)
        ),
        "Pharma & Medical" to listOf(
            HsnItemTemplate("Pharma & Medical", "Paracetamol 650mg Strip (15s)", "पैरासिटामोल 650mg", "3004", "Box", "Strip", 10.0, 32.0, 22.0, 12.0),
            HsnItemTemplate("Pharma & Medical", "Digital Thermometer", "डिजिटल थर्मामीटर", "9025", "Box", "Pcs", 10.0, 165.0, 118.0, 18.0)
        )
    )
}
