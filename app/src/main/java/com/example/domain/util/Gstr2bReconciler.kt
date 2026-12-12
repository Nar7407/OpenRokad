package com.example.domain.util

import com.example.data.local.entity.InvoiceEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale
import kotlin.math.abs

enum class Gstr2bMatchStatus(val label: String) {
    MATCHED("Matched"),
    MISMATCH("Mismatch"),
    MISSING_IN_BOOKS("Missing in Books"),
    EXTRA_IN_BOOKS("Extra in Books")
}

data class Gstr2bPortalInvoice(
    val supplierGstin: String,
    val supplierName: String,
    val invoiceNumber: String,
    val invoiceDate: String,
    val taxableValue: Double,
    val totalTax: Double,
    val invoiceTotal: Double
)

data class Gstr2bReconcileRow(
    val id: String,
    val status: Gstr2bMatchStatus,
    val supplierGstin: String,
    val supplierName: String,
    val invoiceNumber: String,
    val invoiceDate: String,
    val portalTaxable: Double,
    val portalTax: Double,
    val bookTaxable: Double,
    val bookTax: Double,
    val varianceNote: String = ""
)

data class Gstr2bReconcileSummary(
    val matchedCount: Int,
    val mismatchCount: Int,
    val missingInBooksCount: Int,
    val extraInBooksCount: Int,
    val portalTotalItc: Double,
    val booksTotalItc: Double
)

/**
 * Parses GSTN/NIC GSTR-2B JSON or CSV files and reconciles them against local
 * Purchase invoices (`voucherType == "PURCHASE"`) by Supplier GSTIN + normalized Invoice Number.
 */
object Gstr2bReconciler {

    private val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseAndReconcile(
        rawContent: String,
        localInvoices: List<InvoiceEntity>
    ): Pair<List<Gstr2bReconcileRow>, Gstr2bReconcileSummary> {
        val trimmed = rawContent.trim()
        val portalRows = if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            parseGstr2bJson(trimmed)
        } else {
            parseGstr2bCsv(trimmed)
        }
        return reconcile(portalRows, localInvoices)
    }

    private fun parseGstr2bJson(content: String): List<Gstr2bPortalInvoice> {
        val result = mutableListOf<Gstr2bPortalInvoice>()
        val root = runCatching { lenientJson.parseToJsonElement(content) }.getOrNull() ?: return emptyList()

        // Official GSTN GSTR-2B JSON path: { data: { docdata: { b2b: [ { ctin, trdnm, inv: [...] } ] } } }
        val b2bArray: JsonArray? = when (root) {
            is JsonArray -> root
            is JsonObject -> {
                root["data"]?.jsonObject?.get("docdata")?.jsonObject?.get("b2b")?.jsonArray
                    ?: root["docdata"]?.jsonObject?.get("b2b")?.jsonArray
                    ?: root["b2b"]?.jsonArray
                    ?: root["invoices"]?.jsonArray
            }
            else -> null
        }

        b2bArray?.forEach { elem ->
            val obj = elem as? JsonObject ?: return@forEach
            val nestedInvoices = obj["inv"] as? JsonArray
            if (nestedInvoices != null) {
                val ctin = obj["ctin"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().uppercase(Locale.ENGLISH)
                val trdnm = obj["trdnm"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { ctin }
                nestedInvoices.forEach { invElem ->
                    val invObj = invElem as? JsonObject ?: return@forEach
                    val inum = invObj["inum"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val dt = invObj["dt"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val valAmt = invObj["val"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                    var txval = invObj["txval"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                    var taxSum = (invObj["igst"]?.jsonPrimitive?.doubleOrNull ?: 0.0) +
                        (invObj["cgst"]?.jsonPrimitive?.doubleOrNull ?: 0.0) +
                        (invObj["sgst"]?.jsonPrimitive?.doubleOrNull ?: 0.0)

                    // Some GSTR-2B payloads nest tax inside items[]
                    val itemsArr = invObj["items"] as? JsonArray
                    if (itemsArr != null && txval == 0.0 && taxSum == 0.0) {
                        itemsArr.forEach { itemEl ->
                            val itemObj = itemEl as? JsonObject ?: return@forEach
                            txval += itemObj["txval"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                            taxSum += (itemObj["igst"]?.jsonPrimitive?.doubleOrNull ?: 0.0) +
                                (itemObj["cgst"]?.jsonPrimitive?.doubleOrNull ?: 0.0) +
                                (itemObj["sgst"]?.jsonPrimitive?.doubleOrNull ?: 0.0)
                        }
                    }
                    if (inum.isNotBlank()) {
                        result.add(
                            Gstr2bPortalInvoice(
                                supplierGstin = ctin,
                                supplierName = trdnm,
                                invoiceNumber = inum,
                                invoiceDate = dt,
                                taxableValue = round2(txval),
                                totalTax = round2(taxSum),
                                invoiceTotal = round2(if (valAmt > 0.0) valAmt else txval + taxSum)
                            )
                        )
                    }
                }
            } else {
                // Flat JSON row format
                val gstin = (obj["gstin"] ?: obj["ctin"] ?: obj["supplierGstin"])?.jsonPrimitive?.contentOrNull?.trim().orEmpty().uppercase(Locale.ENGLISH)
                val name = (obj["supplierName"] ?: obj["trdnm"] ?: obj["partyName"])?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { gstin }
                val invNo = (obj["invoiceNumber"] ?: obj["inum"] ?: obj["invNo"])?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val date = (obj["invoiceDate"] ?: obj["dt"] ?: obj["date"])?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val taxable = (obj["taxableValue"] ?: obj["txval"] ?: obj["taxable"])?.jsonPrimitive?.doubleOrNull ?: 0.0
                val tax = (obj["totalTax"] ?: obj["gst"])?.jsonPrimitive?.doubleOrNull
                    ?: ((obj["igst"]?.jsonPrimitive?.doubleOrNull ?: 0.0) +
                        (obj["cgst"]?.jsonPrimitive?.doubleOrNull ?: 0.0) +
                        (obj["sgst"]?.jsonPrimitive?.doubleOrNull ?: 0.0))
                val total = (obj["invoiceTotal"] ?: obj["val"] ?: obj["total"])?.jsonPrimitive?.doubleOrNull ?: (taxable + tax)
                if (invNo.isNotBlank()) {
                    result.add(Gstr2bPortalInvoice(gstin, name, invNo, date, round2(taxable), round2(tax), round2(total)))
                }
            }
        }
        return result
    }

    private fun parseGstr2bCsv(content: String): List<Gstr2bPortalInvoice> {
        val lines = content.replace("\r\n", "\n").replace("\r", "\n").split("\n").filter { it.isNotBlank() }
        if (lines.size < 2) return emptyList()
        val rows = lines.map { splitCsv(it) }
        val headerIdx = rows.indexOfFirst { cols ->
            val joined = cols.joinToString(" ").lowercase(Locale.ENGLISH)
            joined.contains("gstin") && (joined.contains("invoice") || joined.contains("inum"))
        }.takeIf { it >= 0 } ?: 0

        val hdr = rows[headerIdx].map { it.lowercase(Locale.ENGLISH).trim() }
        val gstinCol = hdr.indexOfFirst { it.contains("gstin") || it == "ctin" }.coerceAtLeast(0)
        val nameCol = hdr.indexOfFirst { it.contains("name") || it.contains("supplier") || it.contains("trade") }
        val invCol = hdr.indexOfFirst { it.contains("invoice no") || it.contains("inv no") || it.contains("invoice number") || it == "inum" }
            .takeIf { it >= 0 } ?: 1
        val dateCol = hdr.indexOfFirst { it.contains("date") || it == "dt" }
        val taxableCol = hdr.indexOfFirst { it.contains("taxable") || it == "txval" }
        val igstCol = hdr.indexOfFirst { it.contains("igst") }
        val cgstCol = hdr.indexOfFirst { it.contains("cgst") }
        val sgstCol = hdr.indexOfFirst { it.contains("sgst") }
        val totalTaxCol = hdr.indexOfFirst { it.contains("total tax") || it == "gst" || it == "tax" }
        val totalCol = hdr.indexOfFirst { it.contains("invoice value") || it.contains("total") || it == "val" }

        val out = mutableListOf<Gstr2bPortalInvoice>()
        for (i in (headerIdx + 1) until rows.size) {
            val cols = rows[i]
            val invNo = cols.getOrNull(invCol)?.trim().orEmpty()
            if (invNo.isBlank()) continue
            val gstin = cols.getOrNull(gstinCol)?.trim().orEmpty().uppercase(Locale.ENGLISH)
            val name = cols.getOrNull(nameCol)?.trim().orEmpty().ifBlank { gstin.ifBlank { "Supplier" } }
            val date = cols.getOrNull(dateCol)?.trim().orEmpty()
            val taxable = parseNum(cols.getOrNull(taxableCol))
            val splitTax = parseNum(cols.getOrNull(igstCol)) + parseNum(cols.getOrNull(cgstCol)) + parseNum(cols.getOrNull(sgstCol))
            val tax = if (splitTax > 0.0) splitTax else parseNum(cols.getOrNull(totalTaxCol))
            val total = parseNum(cols.getOrNull(totalCol)).takeIf { it > 0.0 } ?: (taxable + tax)
            out.add(Gstr2bPortalInvoice(gstin, name, invNo, date, round2(taxable), round2(tax), round2(total)))
        }
        return out
    }

    fun reconcile(
        portalInvoices: List<Gstr2bPortalInvoice>,
        localInvoices: List<InvoiceEntity>
    ): Pair<List<Gstr2bReconcileRow>, Gstr2bReconcileSummary> {
        val localPurchases = localInvoices.filter { it.voucherType == "PURCHASE" && !it.isDeleted }
        val matchedLocalIds = mutableSetOf<String>()
        val rows = mutableListOf<Gstr2bReconcileRow>()

        portalInvoices.forEachIndexed { idx, portal ->
            val pInvKey = normalizeInvKey(portal.invoiceNumber)
            val match = localPurchases.firstOrNull { local ->
                local.id !in matchedLocalIds &&
                    normalizeInvKey(local.invoiceNumber) == pInvKey &&
                    (portal.supplierGstin.isBlank() || local.partyGstin.isBlank() ||
                        local.partyGstin.equals(portal.supplierGstin, ignoreCase = true))
            } ?: localPurchases.firstOrNull { local ->
                local.id !in matchedLocalIds &&
                    portal.supplierGstin.isNotBlank() &&
                    local.partyGstin.equals(portal.supplierGstin, ignoreCase = true) &&
                    abs((local.cgstTotal + local.sgstTotal + local.igstTotal) - portal.totalTax) <= 2.0 &&
                    abs((local.subtotal - local.discountAmount) - portal.taxableValue) <= 5.0
            }

            if (match == null) {
                rows.add(
                    Gstr2bReconcileRow(
                        id = "p_$idx",
                        status = Gstr2bMatchStatus.MISSING_IN_BOOKS,
                        supplierGstin = portal.supplierGstin,
                        supplierName = portal.supplierName,
                        invoiceNumber = portal.invoiceNumber,
                        invoiceDate = portal.invoiceDate,
                        portalTaxable = portal.taxableValue,
                        portalTax = portal.totalTax,
                        bookTaxable = 0.0,
                        bookTax = 0.0,
                        varianceNote = "In GSTR-2B portal, not entered in Purchase Book"
                    )
                )
            } else {
                matchedLocalIds.add(match.id)
                val bookTaxable = round2((match.subtotal - match.discountAmount).coerceAtLeast(0.0))
                val bookTax = round2(match.cgstTotal + match.sgstTotal + match.igstTotal)
                val taxableDiff = round2(portal.taxableValue - bookTaxable)
                val taxDiff = round2(portal.totalTax - bookTax)
                val isExact = abs(taxableDiff) <= 2.0 && abs(taxDiff) <= 2.0
                rows.add(
                    Gstr2bReconcileRow(
                        id = "m_${match.id}",
                        status = if (isExact) Gstr2bMatchStatus.MATCHED else Gstr2bMatchStatus.MISMATCH,
                        supplierGstin = portal.supplierGstin.ifBlank { match.partyGstin },
                        supplierName = portal.supplierName.ifBlank { match.partyName },
                        invoiceNumber = portal.invoiceNumber,
                        invoiceDate = portal.invoiceDate.ifBlank { match.invoiceDate },
                        portalTaxable = portal.taxableValue,
                        portalTax = portal.totalTax,
                        bookTaxable = bookTaxable,
                        bookTax = bookTax,
                        varianceNote = if (isExact) {
                            "Exact match with ${match.invoiceNumber}"
                        } else {
                            "Tax diff ${Formatters.formatInr(taxDiff)} · Taxable diff ${Formatters.formatInr(taxableDiff)}"
                        }
                    )
                )
            }
        }

        // Local Purchase bills not present in GSTR-2B
        localPurchases.filter { it.id !in matchedLocalIds }.forEach { extra ->
            val bookTaxable = round2((extra.subtotal - extra.discountAmount).coerceAtLeast(0.0))
            val bookTax = round2(extra.cgstTotal + extra.sgstTotal + extra.igstTotal)
            rows.add(
                Gstr2bReconcileRow(
                    id = "b_${extra.id}",
                    status = Gstr2bMatchStatus.EXTRA_IN_BOOKS,
                    supplierGstin = extra.partyGstin,
                    supplierName = extra.partyName,
                    invoiceNumber = extra.invoiceNumber,
                    invoiceDate = extra.invoiceDate,
                    portalTaxable = 0.0,
                    portalTax = 0.0,
                    bookTaxable = bookTaxable,
                    bookTax = bookTax,
                    varianceNote = "In Books only — supplier hasn't filed GSTR-1 yet"
                )
            )
        }

        val summary = Gstr2bReconcileSummary(
            matchedCount = rows.count { it.status == Gstr2bMatchStatus.MATCHED },
            mismatchCount = rows.count { it.status == Gstr2bMatchStatus.MISMATCH },
            missingInBooksCount = rows.count { it.status == Gstr2bMatchStatus.MISSING_IN_BOOKS },
            extraInBooksCount = rows.count { it.status == Gstr2bMatchStatus.EXTRA_IN_BOOKS },
            portalTotalItc = round2(portalInvoices.sumOf { it.totalTax }),
            booksTotalItc = round2(localPurchases.sumOf { it.cgstTotal + it.sgstTotal + it.igstTotal })
        )
        return rows to summary
    }

    private fun normalizeInvKey(raw: String): String =
        raw.uppercase(Locale.ENGLISH).replace(Regex("[^A-Z0-9]"), "")

    private fun parseNum(raw: String?): Double {
        if (raw.isNullOrBlank()) return 0.0
        val clean = raw.replace("₹", "").replace(",", "").trim()
        return clean.toDoubleOrNull() ?: 0.0
    }

    private fun splitCsv(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQ = false
        for (c in line) {
            when {
                c == '"' -> inQ = !inQ
                c == ',' && !inQ -> { out.add(sb.toString().trim()); sb.clear() }
                else -> sb.append(c)
            }
        }
        out.add(sb.toString().trim())
        return out
    }
}
