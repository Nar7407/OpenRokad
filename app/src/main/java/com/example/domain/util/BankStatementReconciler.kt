package com.example.domain.util

import com.example.data.local.entity.RokadEntryEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

data class BankStatementRow(
    val id: String,
    val dateIso: String,
    val narration: String,
    val reference: String,
    val debitAmount: Double,
    val creditAmount: Double,
    val matchedRokadId: String? = null,
    val matchedSummary: String = "",
    val isPosted: Boolean = false
) {
    val isDeposit: Boolean get() = creditAmount > 0.005
    val amount: Double get() = if (isDeposit) creditAmount else debitAmount
    val flowType: String get() = if (isDeposit) "JAMA" else "NAAM"
    val isMatched: Boolean get() = matchedRokadId != null || isPosted
}

data class BankReconcileSummary(
    val totalRows: Int,
    val matchedCount: Int,
    val unmatchedCount: Int,
    val totalDeposits: Double,
    val totalWithdrawals: Double
)

/**
 * Parses real Indian bank CSV statements (SBI, HDFC, ICICI, Axis, Kotak, and generic CSVs)
 * and auto-reconciles each deposit/withdrawal row against existing Rokad Panna entries.
 */
object BankStatementReconciler {

    private val dateFormatters = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d/M/yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d-M-yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd/MM/yy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd-MM-yy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d-MMM-yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd-MMM-yy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd MMM yy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.ENGLISH)
    )

    fun parseCsv(csvContent: String): List<BankStatementRow> {
        val rawLines = csvContent
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (rawLines.isEmpty()) return emptyList()

        val tokenizedLines = rawLines.map { splitCsvLine(it) }

        // Detect header row (Indian bank CSVs often have 1-10 metadata lines above the table header)
        var headerIndex = -1
        var dateCol = -1
        var narrationCol = -1
        var refCol = -1
        var debitCol = -1
        var creditCol = -1
        var amountCol = -1
        var typeCol = -1

        for (i in tokenizedLines.indices) {
            val cols = tokenizedLines[i].map { it.lowercase(Locale.ENGLISH).trim() }
            if (cols.size < 3) continue
            val dIdx = cols.indexOfFirst { it.contains("date") || it == "dt" || it.contains("txn date") || it.contains("value date") }
            val drIdx = cols.indexOfFirst { it.contains("withdraw") || it.contains("debit") || it == "dr" || it.contains("dr amt") }
            val crIdx = cols.indexOfFirst { it.contains("deposit") || it.contains("credit") || it == "cr" || it.contains("cr amt") }
            val amtIdx = cols.indexOfFirst { it == "amount" || it.contains("txn amount") || it.contains("transaction amount") }
            if (dIdx >= 0 && (drIdx >= 0 || crIdx >= 0 || amtIdx >= 0)) {
                headerIndex = i
                dateCol = dIdx
                debitCol = drIdx
                creditCol = crIdx
                amountCol = amtIdx
                narrationCol = cols.indexOfFirst {
                    it.contains("narration") || it.contains("description") || it.contains("particular") ||
                        it.contains("remark") || it.contains("detail")
                }
                refCol = cols.indexOfFirst {
                    it.contains("ref") || it.contains("chq") || it.contains("cheque") || it.contains("utr")
                }
                typeCol = cols.indexOfFirst {
                    it == "type" || it == "dr/cr" || it.contains("cr/dr") || it.contains("d/c")
                }
                break
            }
        }

        // Fallback positional guess if no header found (Date, Narration, Debit, Credit)
        val startRow = if (headerIndex >= 0) headerIndex + 1 else 0
        if (headerIndex < 0) {
            dateCol = 0
            narrationCol = 1
            debitCol = 2
            creditCol = 3
        }

        val parsed = mutableListOf<BankStatementRow>()
        for (rowIdx in startRow until tokenizedLines.size) {
            val cols = tokenizedLines[rowIdx]
            if (cols.size <= dateCol) continue

            val parsedDate = parseDateToIso(cols[dateCol]) ?: continue
            val narration = cols.getOrNull(narrationCol)?.trim().orEmpty().ifBlank { "Bank / UPI Entry" }
            val ref = cols.getOrNull(refCol)?.trim().orEmpty()

            var debit = parseAmount(cols.getOrNull(debitCol))
            var credit = parseAmount(cols.getOrNull(creditCol))

            if (debit == 0.0 && credit == 0.0 && amountCol >= 0) {
                val amtRaw = cols.getOrNull(amountCol).orEmpty().trim()
                val amt = parseAmount(amtRaw)
                val typeStr = cols.getOrNull(typeCol).orEmpty().lowercase(Locale.ENGLISH).trim()
                val isCreditHint = typeStr.startsWith("c") || typeStr.contains("credit") ||
                    amtRaw.lowercase(Locale.ENGLISH).endsWith("cr") ||
                    (!amtRaw.startsWith("-") && !typeStr.startsWith("d") && !amtRaw.lowercase(Locale.ENGLISH).endsWith("dr") && amtRaw.startsWith("+"))
                if (amt > 0.0) {
                    if (isCreditHint) credit = amt else debit = amt
                }
            }

            if (debit <= 0.005 && credit <= 0.005) continue

            parsed.add(
                BankStatementRow(
                    id = "bank_${rowIdx}_${parsedDate}_${(credit + debit).toLong()}",
                    dateIso = parsedDate,
                    narration = narration,
                    reference = ref,
                    debitAmount = debit,
                    creditAmount = credit
                )
            )
        }
        return parsed
    }

    /**
     * Performs 1-to-1 matching of bank statement rows against existing Rokad entries:
     * - Direction matches: Bank Deposit -> Rokad JAMA, Bank Withdrawal -> Rokad NAAM
     * - Amount within ₹1.00 tolerance
     * - Entry date within ±3 days
     */
    fun reconcile(
        rows: List<BankStatementRow>,
        rokadEntries: List<RokadEntryEntity>
    ): List<BankStatementRow> {
        val usedEntryIds = mutableSetOf<String>()
        val candidates = rokadEntries.filter { !it.isDeleted }

        return rows.map { row ->
            if (row.isPosted) return@map row

            val bestMatch = candidates
                .asSequence()
                .filter { entry ->
                    entry.id !in usedEntryIds &&
                        entry.flowType == row.flowType &&
                        abs(entry.amount - row.amount) <= 1.0 &&
                        abs(daysBetween(entry.entryDate, row.dateIso)) <= 3L
                }
                .minByOrNull { entry ->
                    val modePenalty = if (entry.paymentMode == "CASH") 100 else 0
                    val dayDiff = abs(daysBetween(entry.entryDate, row.dateIso)).toInt()
                    modePenalty + dayDiff
                }

            if (bestMatch != null) {
                usedEntryIds.add(bestMatch.id)
                val label = buildString {
                    append(bestMatch.partyName.ifBlank { bestMatch.narration.ifBlank { bestMatch.paymentMode } })
                    append(" • ")
                    append(Formatters.formatDisplayDate(bestMatch.entryDate))
                }
                row.copy(
                    matchedRokadId = bestMatch.id,
                    matchedSummary = label
                )
            } else {
                row.copy(matchedRokadId = null, matchedSummary = "")
            }
        }
    }

    fun summarize(rows: List<BankStatementRow>): BankReconcileSummary {
        val matched = rows.count { it.isMatched }
        return BankReconcileSummary(
            totalRows = rows.size,
            matchedCount = matched,
            unmatchedCount = rows.size - matched,
            totalDeposits = rows.sumOf { it.creditAmount },
            totalWithdrawals = rows.sumOf { it.debitAmount }
        )
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == ',' && !inQuotes -> {
                    result.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(c)
            }
            i++
        }
        result.add(sb.toString().trim())
        return result
    }

    private fun parseAmount(raw: String?): Double {
        if (raw.isNullOrBlank()) return 0.0
        val cleaned = raw
            .replace("₹", "")
            .replace("Rs.", "", ignoreCase = true)
            .replace("Rs", "", ignoreCase = true)
            .replace("INR", "", ignoreCase = true)
            .replace("CR", "", ignoreCase = true)
            .replace("DR", "", ignoreCase = true)
            .replace(",", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isBlank() || cleaned == "-" || cleaned == "--") return 0.0
        return abs(cleaned.toDoubleOrNull() ?: 0.0)
    }

    private fun parseDateToIso(raw: String): String? {
        val token = raw.trim().substringBefore(" ").ifBlank { raw.trim() }
        val candidates = listOf(raw.trim(), token)
        for (candidate in candidates) {
            for (formatter in dateFormatters) {
                try {
                    val d = LocalDate.parse(candidate, formatter)
                    val fixed = if (d.year < 100) d.plusYears(2000) else d
                    return fixed.format(DateTimeFormatter.ISO_LOCAL_DATE)
                } catch (_: Exception) {
                }
            }
        }
        return null
    }

    private fun daysBetween(isoA: String, isoB: String): Long {
        return try {
            ChronoUnit.DAYS.between(LocalDate.parse(isoA), LocalDate.parse(isoB))
        } catch (_: Exception) {
            999L
        }
    }
}
