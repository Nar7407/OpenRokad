package com.example.domain.util

import kotlin.math.roundToInt

/**
 * Evaluates Indian wholesale / kirana "Talpati" expression quantities.
 * Example: "10+12.5+8" -> pieceCount = 3, totalQty = 30.5
 * Also supports multiplication terms like "3*12+5" -> pieceCount = 4, totalQty = 41.0.
 */
data class TalpatiResult(
    val rawExpression: String,
    val pieceCount: Int,
    val totalQty: Double,
    val isValid: Boolean
) {
    fun summaryBadge(): String {
        val qtyStr = if (totalQty % 1.0 == 0.0) totalQty.toLong().toString() else "%.2f".format(totalQty).trimEnd('0').trimEnd('.')
        return "$pieceCount pcs / $qtyStr qty"
    }
}

object TalpatiParser {
    private val allowedCharsRegex = Regex("^[0-9.+*xX\\s-]+$")

    fun parse(input: String): TalpatiResult {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return TalpatiResult(trimmed, 0, 0.0, false)
        }
        if (!allowedCharsRegex.matches(trimmed)) {
            return TalpatiResult(trimmed, 0, 0.0, false)
        }

        val normalized = trimmed
            .replace(" ", "")
            .replace("x", "*")
            .replace("X", "*")

        // Split by '+' while supporting subtraction segments safely
        val addTokens = normalized.split("+").filter { it.isNotEmpty() }
        if (addTokens.isEmpty()) {
            return TalpatiResult(trimmed, 0, 0.0, false)
        }

        var totalQty = 0.0
        var pieceCount = 0

        for (token in addTokens) {
            // Handle optional subtraction within token, e.g., "12-2"
            val subTokens = token.split("-")
            var tokenSum = 0.0
            for ((idx, part) in subTokens.withIndex()) {
                if (part.isEmpty()) return TalpatiResult(trimmed, 0, 0.0, false)
                val mulResult = evaluateProduct(part) ?: return TalpatiResult(trimmed, 0, 0.0, false)
                if (idx == 0) {
                    tokenSum += mulResult.first
                    pieceCount += mulResult.second
                } else {
                    tokenSum -= mulResult.first
                }
            }
            totalQty += tokenSum
        }

        if (totalQty <= 0.0 || totalQty.isNaN() || totalQty.isInfinite()) {
            return TalpatiResult(trimmed, 0, 0.0, false)
        }

        val roundedQty = (totalQty * 1000.0).roundToInt() / 1000.0
        return TalpatiResult(
            rawExpression = trimmed,
            pieceCount = pieceCount.coerceAtLeast(1),
            totalQty = roundedQty,
            isValid = true
        )
    }

    /** Returns Pair(productValue, pieceCountContribution) or null if invalid */
    private fun evaluateProduct(segment: String): Pair<Double, Int>? {
        if (!segment.contains('*')) {
            val value = segment.toDoubleOrNull() ?: return null
            return value to 1
        }
        val factors = segment.split('*')
        if (factors.any { it.isEmpty() }) return null
        val nums = factors.map { it.toDoubleOrNull() ?: return null }
        val product = nums.fold(1.0) { acc, v -> acc * v }
        val firstAsCount = nums.first().toInt().coerceAtLeast(1)
        return product to firstAsCount
    }
}
