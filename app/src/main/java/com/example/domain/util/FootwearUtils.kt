package com.example.domain.util

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class FootwearSizePreset(
    val code: String,
    val labelEn: String,
    val labelHi: String,
    val distribution: Map<String, Int>
) {
    val totalPairs: Int get() = distribution.values.sum()
}

/**
 * Pure Kotlin helpers for Footwear Retail & Wholesale Mode:
 * UK/IND size matrix parsing/encoding, carton/set ratio distribution,
 * size-wise stock delta computation, and Shoe-Box Code128 barcode formatting (`articleNo-size`).
 */
object FootwearUtils {
    private val mapJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val ALL_UK_SIZES: List<String> = (1..13).map { it.toString() }
    val GENTS_COMMON_SIZES: List<String> = listOf("5", "6", "7", "8", "9", "10", "11")
    val LADIES_COMMON_SIZES: List<String> = listOf("3", "4", "5", "6", "7", "8", "9")
    val KIDS_COMMON_SIZES: List<String> = listOf("1", "2", "3", "4", "5")

    val COMMON_BRANDS: List<String> = listOf("VKC Pride", "Paragon", "Relaxo", "Campus", "Local")
    val COMMON_COLORS: List<String> = listOf("Black", "Brown", "Tan", "White", "Navy", "Grey")
    val FOOTWEAR_GROUPS: List<String> = listOf("General", "Gents", "Ladies", "Kids")

    val SIZE_PRESETS: List<FootwearSizePreset> = listOf(
        FootwearSizePreset(
            code = "6x10",
            labelEn = "6×10 (12 Prs)",
            labelHi = "6×10 (12 जोड़ी)",
            distribution = linkedMapOf("6" to 2, "7" to 3, "8" to 4, "9" to 2, "10" to 1)
        ),
        FootwearSizePreset(
            code = "4x8",
            labelEn = "4×8 (12 Prs)",
            labelHi = "4×8 (12 जोड़ी)",
            distribution = linkedMapOf("4" to 2, "5" to 3, "6" to 3, "7" to 2, "8" to 2)
        ),
        FootwearSizePreset(
            code = "1x5",
            labelEn = "1×5 (12 Prs)",
            labelHi = "1×5 (12 जोड़ी)",
            distribution = linkedMapOf("1" to 2, "2" to 3, "3" to 3, "4" to 2, "5" to 2)
        ),
        FootwearSizePreset(
            code = "6x11",
            labelEn = "6×11 (24 Prs)",
            labelHi = "6×11 (24 जोड़ी)",
            distribution = linkedMapOf("6" to 4, "7" to 5, "8" to 6, "9" to 5, "10" to 3, "11" to 1)
        )
    )

    fun parseSizeStock(jsonStr: String): LinkedHashMap<String, Int> {
        val result = linkedMapOf<String, Int>()
        val trimmed = jsonStr.trim()
        if (trimmed.isBlank() || trimmed == "{}") return result
        val decoded = runCatching { mapJson.decodeFromString<Map<String, Int>>(trimmed) }.getOrNull()
        if (decoded != null) {
            decoded.entries
                .sortedBy { it.key.toIntOrNull() ?: 999 }
                .forEach { (k, v) ->
                    val cleanKey = k.trim()
                    if (cleanKey.isNotBlank()) result[cleanKey] = v
                }
        }
        return result
    }

    fun encodeSizeStock(map: Map<String, Int>): String {
        if (map.isEmpty()) return ""
        val sorted = linkedMapOf<String, Int>()
        map.entries
            .filter { it.key.isNotBlank() }
            .sortedBy { it.key.toIntOrNull() ?: 999 }
            .forEach { (k, v) -> sorted[k.trim()] = v }
        if (sorted.isEmpty()) return ""
        return mapJson.encodeToString(sorted)
    }

    fun totalPairs(map: Map<String, Int>): Int = map.values.sum()

    fun totalPairsFromJson(jsonStr: String): Int = totalPairs(parseSizeStock(jsonStr))

    /**
     * Parses a ratio/set string such as "6:2, 7:3, 8:4, 9:2, 10:1" multiplied by [cartonCount].
     */
    fun parseRatioDistribution(expr: String, cartonCount: Int = 1): LinkedHashMap<String, Int> {
        val out = linkedMapOf<String, Int>()
        val mult = cartonCount.coerceAtLeast(1)
        val tokens = expr.split(",", ";", "\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        for (token in tokens) {
            val parts = token.split(":", "=", "x", "X", "*").map { it.trim() }
            if (parts.size == 2) {
                val sz = parts[0].removePrefix("UK").removePrefix("uk").trim()
                val qty = parts[1].toIntOrNull() ?: continue
                if (sz.isNotBlank() && qty > 0) {
                    out[sz] = (out[sz] ?: 0) + (qty * mult)
                }
            }
        }
        val sorted = linkedMapOf<String, Int>()
        out.entries.sortedBy { it.key.toIntOrNull() ?: 999 }.forEach { (k, v) -> sorted[k] = v }
        return sorted
    }

    fun formatSizeSummary(map: Map<String, Int>, includeZero: Boolean = false): String {
        return map.entries
            .filter { includeZero || it.value != 0 }
            .sortedBy { it.key.toIntOrNull() ?: 999 }
            .joinToString(", ") { "${it.key}:${it.value}" }
    }

    fun formatSizeSummary(jsonStr: String, includeZero: Boolean = false): String {
        return formatSizeSummary(parseSizeStock(jsonStr), includeZero)
    }

    fun sizesForPreset(code: String): List<String>? {
        return SIZE_PRESETS.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?.distribution?.keys?.toList()
    }

    /**
     * Applies signed pair deltas per size to [existingJson] and returns (updatedJson, newTotalPairs).
     */
    fun adjustSizeStock(existingJson: String, deltas: Map<String, Int>): Pair<String, Double> {
        val current = parseSizeStock(existingJson)
        for ((size, delta) in deltas) {
            val clean = size.trim()
            if (clean.isNotBlank() && delta != 0) {
                current[clean] = (current[clean] ?: 0) + delta
            }
        }
        val encoded = encodeSizeStock(current)
        val total = current.values.sum().toDouble()
        return encoded to total
    }

    /**
     * Generates a clean Code128B shoe-box barcode string: `articleNo-size` (e.g., `GP-402-8`).
     */
    fun shoeBoxBarcode(
        articleNo: String,
        fallbackBarcode: String,
        itemId: String,
        size: String?
    ): String {
        val base = articleNo.trim().ifBlank {
            fallbackBarcode.trim().ifBlank {
                "RK${itemId.filter { it.isLetterOrDigit() }.take(6).uppercase()}"
            }
        }.uppercase().replace(" ", "")
        val cleanSize = size?.trim().orEmpty()
        return if (cleanSize.isNotBlank()) "$base-$cleanSize" else base
    }

    /**
     * Splits a scanned shoe-box barcode like `GP-402-8` into ("GP-402", "8") when the trailing
     * segment matches a valid UK footwear size ("1".."13").
     */
    fun parseBarcodeWithSize(rawCode: String): Pair<String, String?> {
        val clean = rawCode.trim()
        val lastDash = clean.lastIndexOf('-')
        if (lastDash > 0 && lastDash < clean.lastIndex) {
            val candidateSize = clean.substring(lastDash + 1).trim()
            if (candidateSize in ALL_UK_SIZES) {
                return clean.substring(0, lastDash).trim() to candidateSize
            }
        }
        return clean to null
    }

    fun defaultSizesForGroup(group: String): List<String> = when (group.trim().lowercase()) {
        "ladies" -> LADIES_COMMON_SIZES
        "kids" -> KIDS_COMMON_SIZES
        else -> GENTS_COMMON_SIZES
    }
}
