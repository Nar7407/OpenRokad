package com.example.domain.util

import java.util.Locale

data class GstinValidationResult(
    val normalized: String,
    val isBlank: Boolean,
    val isValid: Boolean,
    val stateCode: String = "",
    val stateName: String = "",
    val message: String = ""
) {
    val pan: String
        get() = if (normalized.length >= 12) normalized.substring(2, 12) else ""
}

/**
 * Official 15-character Indian GSTIN validator:
 * - State code (01..38)
 * - 10-character PAN format (5 letters, 4 digits, 1 letter)
 * - Entity number + 'Z' + Mod-36 checksum verification
 * Automatically extracts Place of Supply (State Name) for CGST+SGST vs IGST detection.
 */
object GstinValidator {

    private const val CHECKSUM_CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private val GSTIN_REGEX = Regex("^[0-3][0-9][A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$")

    val INDIAN_STATE_CODES: Map<String, String> = mapOf(
        "01" to "Jammu & Kashmir",
        "02" to "Himachal Pradesh",
        "03" to "Punjab",
        "04" to "Chandigarh",
        "05" to "Uttarakhand",
        "06" to "Haryana",
        "07" to "Delhi",
        "08" to "Rajasthan",
        "09" to "Uttar Pradesh",
        "10" to "Bihar",
        "11" to "Sikkim",
        "12" to "Arunachal Pradesh",
        "13" to "Nagaland",
        "14" to "Manipur",
        "15" to "Mizoram",
        "16" to "Tripura",
        "17" to "Meghalaya",
        "18" to "Assam",
        "19" to "West Bengal",
        "20" to "Jharkhand",
        "21" to "Odisha",
        "22" to "Chhattisgarh",
        "23" to "Madhya Pradesh",
        "24" to "Gujarat",
        "25" to "Daman & Diu",
        "26" to "Dadra & Nagar Haveli",
        "27" to "Maharashtra",
        "28" to "Andhra Pradesh (Old)",
        "29" to "Karnataka",
        "30" to "Goa",
        "31" to "Lakshadweep",
        "32" to "Kerala",
        "33" to "Tamil Nadu",
        "34" to "Puducherry",
        "35" to "Andaman & Nicobar",
        "36" to "Telangana",
        "37" to "Andhra Pradesh",
        "38" to "Ladakh"
    )

    fun validate(rawGstin: String): GstinValidationResult {
        val clean = rawGstin.trim().uppercase(Locale.ENGLISH).replace(" ", "")
        if (clean.isBlank()) {
            return GstinValidationResult(normalized = "", isBlank = true, isValid = true, message = "Unregistered")
        }
        val stateCode = clean.take(2)
        val stateName = INDIAN_STATE_CODES[stateCode].orEmpty()

        if (clean.length != 15) {
            return GstinValidationResult(
                normalized = clean,
                isBlank = false,
                isValid = false,
                stateCode = stateCode,
                stateName = stateName,
                message = "Must be 15 characters (${clean.length}/15)"
            )
        }
        if (stateName.isBlank()) {
            return GstinValidationResult(
                normalized = clean,
                isBlank = false,
                isValid = false,
                stateCode = stateCode,
                message = "Invalid state code ($stateCode)"
            )
        }
        if (!GSTIN_REGEX.matches(clean)) {
            return GstinValidationResult(
                normalized = clean,
                isBlank = false,
                isValid = false,
                stateCode = stateCode,
                stateName = stateName,
                message = "Invalid PAN/GSTIN structure"
            )
        }
        val expectedCheck = computeCheckDigit(clean.substring(0, 14))
        val actualCheck = clean[14]
        return if (expectedCheck == actualCheck) {
            GstinValidationResult(
                normalized = clean,
                isBlank = false,
                isValid = true,
                stateCode = stateCode,
                stateName = stateName,
                message = "Valid GSTIN · $stateCode-$stateName"
            )
        } else {
            GstinValidationResult(
                normalized = clean,
                isBlank = false,
                isValid = false,
                stateCode = stateCode,
                stateName = stateName,
                message = "Checksum mismatch (expected '$expectedCheck')"
            )
        }
    }

    fun stateNameForCode(stateCode: String): String = INDIAN_STATE_CODES[stateCode.trim()] ?: ""

    fun stateCodeForName(stateName: String): String {
        val clean = stateName.trim()
        if (clean.isBlank()) return ""
        return INDIAN_STATE_CODES.entries.firstOrNull {
            it.value.equals(clean, ignoreCase = true) || it.value.contains(clean, ignoreCase = true)
        }?.key ?: ""
    }

    fun isInterstate(shopGstin: String, partyGstin: String, partyStateName: String = ""): Boolean {
        val shopCode = shopGstin.trim().take(2)
        if (shopCode.length < 2 || !INDIAN_STATE_CODES.containsKey(shopCode)) return false
        val partyCode = partyGstin.trim().take(2).takeIf { INDIAN_STATE_CODES.containsKey(it) }
            ?: stateCodeForName(partyStateName)
        if (partyCode.length < 2) return false
        return shopCode != partyCode
    }

    private fun computeCheckDigit(first14: String): Char {
        var sum = 0
        for (i in 0 until 14) {
            val codePoint = CHECKSUM_CHARS.indexOf(first14[i]).coerceAtLeast(0)
            val factor = if (i % 2 == 0) 1 else 2
            val product = codePoint * factor
            sum += (product / 36) + (product % 36)
        }
        val remainder = sum % 36
        val checkCodePoint = (36 - remainder) % 36
        return CHECKSUM_CHARS[checkCodePoint]
    }
}
