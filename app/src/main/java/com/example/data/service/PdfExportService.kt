package com.example.data.service

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.ShopSettings
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.InvoiceLineEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.PartyEntity
import com.example.data.local.entity.RokadEntryEntity
import com.example.domain.util.Formatters
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class TallyVoucherDto(
    val voucherNumber: String,
    val voucherType: String,
    val date: String,
    val partyLedgerName: String,
    val partyGstin: String,
    val taxableAmount: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val grandTotal: Double
)

@Singleton
class PdfExportService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    private val exportDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    suspend fun generateInvoicePdf(
        invoice: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        settings: ShopSettings
    ): Uri = withContext(Dispatchers.IO) {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val docTitle = when (invoice.voucherType) {
            "PURCHASE" -> "PURCHASE VOUCHER"
            "INVENTORY_ONLY" -> "STOCK CHALLAN"
            else -> "TAX INVOICE"
        }

        var y = 42f
        canvas.drawText(settings.shopName.ifBlank { "Rokad Khata" }, 36f, y, titlePaint)
        canvas.drawText(docTitle, 430f, y, boldPaint)
        y += 16f
        canvas.drawText(settings.shopAddress, 36f, y, mutedPaint)
        canvas.drawText("No: ${invoice.invoiceNumber}", 430f, y, bodyPaint)
        y += 14f
        canvas.drawText("Ph: ${settings.shopPhone}  |  GSTIN: ${settings.shopGstin}", 36f, y, mutedPaint)
        canvas.drawText("Date: ${Formatters.formatDisplayDate(invoice.invoiceDate)}", 430f, y, bodyPaint)
        y += 14f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 18f

        canvas.drawText("Party: ${invoice.partyName}", 36f, y, boldPaint)
        if (invoice.partyPhone.isNotBlank()) {
            canvas.drawText("Phone: ${invoice.partyPhone}", 360f, y, bodyPaint)
        }
        y += 14f
        if (invoice.partyGstin.isNotBlank()) {
            canvas.drawText("Party GSTIN: ${invoice.partyGstin}", 36f, y, mutedPaint)
            y += 14f
        }
        val taxFlags = buildList {
            add(if (invoice.isInterstate) "IGST" else "CGST+SGST")
            if (invoice.isTaxInclusive) add("Tax Inclusive")
            if (invoice.isRcm) add("RCM Applicable")
        }.joinToString(" • ")
        canvas.drawText("Tax Mode: $taxFlags", 36f, y, mutedPaint)
        y += 12f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 16f

        canvas.drawText("Item / Talpati", 36f, y, boldPaint)
        canvas.drawText("HSN", 235f, y, boldPaint)
        canvas.drawText("Qty", 290f, y, boldPaint)
        canvas.drawText("Rate", 360f, y, boldPaint)
        canvas.drawText("GST", 425f, y, boldPaint)
        canvas.drawText("Total", 485f, y, boldPaint)
        y += 8f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 15f

        for (item in lines) {
            if (y > 670f) break
            canvas.drawText(item.itemName.take(30), 36f, y, bodyPaint)
            canvas.drawText(item.hsnCode.ifBlank { "-" }, 235f, y, mutedPaint)
            canvas.drawText("${Formatters.formatQty(item.computedQty)} ${item.unitName}", 290f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(item.rate), 360f, y, bodyPaint)
            canvas.drawText("${Formatters.formatQty(item.gstRatePercent)}%", 425f, y, mutedPaint)
            canvas.drawText(Formatters.formatInr(item.lineTotal), 485f, y, boldPaint)
            y += 13f
            if (item.talpatiExpression.contains("+") || item.talpatiExpression.contains("*")) {
                canvas.drawText("  Talpati: ${item.talpatiExpression} (${item.pieceCount} pcs)", 36f, y, mutedPaint)
                y += 12f
            }
        }

        y += 8f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 18f

        val summaryX = 340f
        val valX = 475f
        fun drawRow(label: String, value: String, paint: Paint = bodyPaint) {
            canvas.drawText(label, summaryX, y, paint)
            canvas.drawText(value, valX, y, paint)
            y += 15f
        }

        val qrTopY = y - 10f
        drawRow("Taxable Subtotal:", Formatters.formatInr(invoice.subtotal))
        if (invoice.discountAmount > 0.0) drawRow("Bill Discount:", "-${Formatters.formatInr(invoice.discountAmount)}")
        if (invoice.isInterstate) {
            drawRow("IGST:", Formatters.formatInr(invoice.igstTotal))
        } else {
            drawRow("CGST:", Formatters.formatInr(invoice.cgstTotal))
            drawRow("SGST:", Formatters.formatInr(invoice.sgstTotal))
        }
        if (invoice.freightLabourCharge > 0.0) drawRow("Freight / Hamali:", Formatters.formatInr(invoice.freightLabourCharge))
        if (invoice.roundOff != 0.0) drawRow("Round Off:", Formatters.formatInr(invoice.roundOff))
        drawRow("Grand Total:", Formatters.formatInr(invoice.grandTotal), titlePaint.apply { textSize = 13f })
        drawRow("Paid (${invoice.paymentMode}):", Formatters.formatInr(invoice.paidAmount), boldPaint)
        val balanceDue = (invoice.grandTotal - invoice.paidAmount).coerceAtLeast(0.0)
        drawRow("Balance Due:", Formatters.formatInr(balanceDue), boldPaint)

        val qrAmount = if (balanceDue > 0.0) balanceDue else invoice.grandTotal
        val upiUri = Formatters.buildUpiPaymentUri(
            upiId = settings.shopUpiId,
            payeeName = settings.shopName,
            amount = qrAmount,
            note = "Bill ${invoice.invoiceNumber}"
        )
        UpiQrGenerator.generateQrBitmap(upiUri, 240)?.let { qr ->
            val dst = Rect(40, qrTopY.toInt(), 150, (qrTopY + 110).toInt())
            canvas.drawBitmap(qr, null, dst, null)
            canvas.drawText("Scan UPI to Pay", 46f, qrTopY + 124f, boldPaint)
            canvas.drawText(settings.shopUpiId, 40f, qrTopY + 137f, mutedPaint)
        }

        document.finishPage(page)
        val outFile = File(exportDir, "Invoice_${invoice.invoiceNumber.replace("/", "_")}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()

        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    suspend fun generatePartyLedgerPdf(
        party: PartyEntity,
        entries: List<JournalEntryEntity>,
        settings: ShopSettings
    ): Uri = withContext(Dispatchers.IO) {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        var y = 42f
        canvas.drawText("${settings.shopName} — Party Ledger", 36f, y, titlePaint)
        y += 18f
        canvas.drawText("Party: ${party.name} (${party.cityArea})", 36f, y, boldPaint)
        y += 14f
        canvas.drawText("Phone: ${party.phone.ifBlank { "-" }}  |  GSTIN: ${party.gstin.ifBlank { "-" }}", 36f, y, bodyPaint)
        y += 14f
        canvas.drawText(
            "Opening: ${Formatters.formatInr(party.openingBalance)}   |   Closing: ${Formatters.formatInr(party.currentBalance)}",
            36f, y, boldPaint
        )
        y += 12f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 16f

        canvas.drawText("Date", 36f, y, boldPaint)
        canvas.drawText("Particulars", 110f, y, boldPaint)
        canvas.drawText("Naam/Dr", 340f, y, boldPaint)
        canvas.drawText("Jama/Cr", 425f, y, boldPaint)
        canvas.drawText("Balance", 495f, y, boldPaint)
        y += 8f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 15f

        var running = party.openingBalance
        for (entry in entries) {
            if (y > 780f) break
            running += (entry.debit - entry.credit)
            canvas.drawText(Formatters.formatDisplayDate(entry.entryDate), 36f, y, bodyPaint)
            canvas.drawText(entry.narration.take(36), 110f, y, bodyPaint)
            canvas.drawText(if (entry.debit > 0) Formatters.formatInr(entry.debit) else "-", 340f, y, bodyPaint)
            canvas.drawText(if (entry.credit > 0) Formatters.formatInr(entry.credit) else "-", 425f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(running), 495f, y, boldPaint)
            y += 16f
        }

        document.finishPage(page)
        val safeName = party.name.replace(Regex("[^A-Za-z0-9]+"), "_").take(24)
        val outFile = File(exportDir, "Ledger_${safeName}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()

        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    /**
     * Traditional 2-Column Rokad Panna PDF (Left: JAMA / Receipts, Right: NAAM / Payments)
     */
    suspend fun generateRokadPannaPdf(
        dateIso: String,
        bookType: String,
        openingCash: Double,
        closingCash: Double,
        entries: List<RokadEntryEntity>,
        settings: ShopSettings
    ): Uri = withContext(Dispatchers.IO) {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#0F172A") }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 14f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); textSize = 9.5f }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val jamaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#047857"); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val naamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B91C1C"); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); textSize = 9.5f }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#475569"); textSize = 8.5f }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        // Top Navy Banner
        canvas.drawRect(0f, 0f, 595f, 64f, headerBg)
        val bookHeading = when (bookType) {
            "HOLAYTI" -> "HOLAYTI (PETTY CASH) PANNA"
            "UCHANTI" -> "UCHANTI (ADVANCES) PANNA"
            else -> "ROKAD PANNA (2-COLUMN BAHI)"
        }
        canvas.drawText(settings.shopName.ifBlank { "Rokad Khata" }, 28f, 28f, whiteBold)
        canvas.drawText("$bookHeading  •  ${Formatters.formatDisplayDate(dateIso)}  •  FY ${settings.financialYear}", 28f, 48f, whiteSub)

        var y = 84f
        canvas.drawText("Opening Cash: ${Formatters.formatInr(openingCash)}", 28f, y, boldPaint)
        canvas.drawText("Closing Cash in Hand: ${Formatters.formatInr(closingCash)}", 340f, y, boldPaint)
        y += 12f
        canvas.drawLine(28f, y, 567f, y, linePaint)

        // Two-Column Split Header (Left: JAMA, Right: NAAM)
        val midX = 297.5f
        val tableTop = y
        y += 16f
        canvas.drawText("JAMA (CASH IN / Cr)", 32f, y, jamaPaint)
        canvas.drawText("AMT (₹)", 236f, y, jamaPaint)
        canvas.drawText("NAAM (CASH OUT / Dr)", midX + 8f, y, naamPaint)
        canvas.drawText("AMT (₹)", 508f, y, naamPaint)
        y += 8f
        canvas.drawLine(28f, y, 567f, y, linePaint)
        y += 14f

        val jamaRows = entries.filter { it.flowType == "JAMA" }
        val naamRows = entries.filter { it.flowType == "NAAM" }
        val maxRows = maxOf(jamaRows.size, naamRows.size)

        if (maxRows == 0) {
            canvas.drawText("No entries recorded for this date.", 32f, y + 6f, mutedPaint)
            y += 24f
        } else {
            for (i in 0 until maxRows) {
                if (y > 760f) break
                jamaRows.getOrNull(i)?.let { e ->
                    canvas.drawText(e.partyName.take(26), 32f, y, bodyPaint)
                    canvas.drawText("${e.paymentMode} ${e.narration.take(20)}".trim(), 32f, y + 10f, mutedPaint)
                    canvas.drawText(Formatters.formatInr(e.amount, false), 228f, y, jamaPaint)
                }
                naamRows.getOrNull(i)?.let { e ->
                    canvas.drawText(e.partyName.take(26), midX + 8f, y, bodyPaint)
                    canvas.drawText("${e.paymentMode} ${e.narration.take(20)}".trim(), midX + 8f, y + 10f, mutedPaint)
                    canvas.drawText(Formatters.formatInr(e.amount, false), 500f, y, naamPaint)
                }
                y += 24f
                canvas.drawLine(28f, y - 6f, 567f, y - 6f, linePaint)
            }
        }

        // Vertical center Bahi divider
        canvas.drawLine(midX, tableTop, midX, y + 24f, linePaint)
        y += 14f
        val totalJama = jamaRows.sumOf { it.amount }
        val totalNaam = naamRows.sumOf { it.amount }
        canvas.drawText("TOTAL JAMA:", 32f, y, boldPaint)
        canvas.drawText(Formatters.formatInr(totalJama), 210f, y, jamaPaint)
        canvas.drawText("TOTAL NAAM:", midX + 8f, y, boldPaint)
        canvas.drawText(Formatters.formatInr(totalNaam), 482f, y, naamPaint)

        document.finishPage(page)
        val outFile = File(exportDir, "RokadPanna_${bookType}_${dateIso}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    /**
     * Traditional Jama Bahi PDF (Chronological Cash/UPI/Bank Receipts Register)
     */
    suspend fun generateJamaBahiPdf(
        entries: List<RokadEntryEntity>,
        settings: ShopSettings
    ): Uri = withContext(Dispatchers.IO) {
        val jamaOnly = entries.filter { it.flowType == "JAMA" }
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#0F172A") }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 14f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); textSize = 9.5f }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val jamaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#047857"); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); textSize = 9.5f }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        canvas.drawRect(0f, 0f, 595f, 62f, headerBg)
        canvas.drawText(settings.shopName.ifBlank { "Rokad Khata" }, 28f, 28f, whiteBold)
        canvas.drawText("JAMA BAHI (RECEIPTS REGISTER)  •  FY ${settings.financialYear}", 28f, 47f, whiteSub)

        var y = 84f
        canvas.drawText("Date", 28f, y, boldPaint)
        canvas.drawText("Party / Particulars", 105f, y, boldPaint)
        canvas.drawText("Book", 295f, y, boldPaint)
        canvas.drawText("Mode", 355f, y, boldPaint)
        canvas.drawText("Narration", 405f, y, boldPaint)
        canvas.drawText("Jama (₹)", 505f, y, jamaPaint)
        y += 8f
        canvas.drawLine(28f, y, 567f, y, linePaint)
        y += 15f

        var runningTotal = 0.0
        for (e in jamaOnly) {
            if (y > 775f) break
            runningTotal += e.amount
            canvas.drawText(Formatters.formatDisplayDate(e.entryDate), 28f, y, bodyPaint)
            canvas.drawText(e.partyName.take(28), 105f, y, bodyPaint)
            canvas.drawText(e.bookType.take(7), 295f, y, bodyPaint)
            canvas.drawText(e.paymentMode, 355f, y, bodyPaint)
            canvas.drawText(e.narration.take(16), 405f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(e.amount, false), 500f, y, jamaPaint)
            y += 16f
        }
        y += 6f
        canvas.drawLine(28f, y, 567f, y, linePaint)
        y += 18f
        canvas.drawText("TOTAL JAMA (${jamaOnly.size} receipts):", 28f, y, boldPaint)
        canvas.drawText(Formatters.formatInr(runningTotal), 480f, y, jamaPaint)

        document.finishPage(page)
        val outFile = File(exportDir, "JamaBahi_${Formatters.todayIso()}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    /**
     * Traditional Nakal Bahi PDF (Sales & Purchase Voucher Day Register)
     */
    suspend fun generateNakalBahiPdf(
        invoices: List<InvoiceEntity>,
        settings: ShopSettings
    ): Uri = withContext(Dispatchers.IO) {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#0F172A") }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 14f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); textSize = 9.5f }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 9.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); textSize = 9f }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        canvas.drawRect(0f, 0f, 595f, 62f, headerBg)
        canvas.drawText(settings.shopName.ifBlank { "Rokad Khata" }, 28f, 28f, whiteBold)
        canvas.drawText("NAKAL BAHI (SALE & PURCHASE REGISTER)  •  FY ${settings.financialYear}", 28f, 47f, whiteSub)

        var y = 84f
        canvas.drawText("Date", 28f, y, boldPaint)
        canvas.drawText("Voucher", 92f, y, boldPaint)
        canvas.drawText("Type", 170f, y, boldPaint)
        canvas.drawText("Party", 220f, y, boldPaint)
        canvas.drawText("Taxable", 375f, y, boldPaint)
        canvas.drawText("GST", 440f, y, boldPaint)
        canvas.drawText("Total", 500f, y, boldPaint)
        y += 8f
        canvas.drawLine(28f, y, 567f, y, linePaint)
        y += 15f

        var grandSum = 0.0
        for (inv in invoices) {
            if (y > 775f) break
            val taxable = (inv.subtotal - inv.discountAmount).coerceAtLeast(0.0)
            val gst = inv.cgstTotal + inv.sgstTotal + inv.igstTotal
            grandSum += inv.grandTotal
            canvas.drawText(Formatters.formatDisplayDate(inv.invoiceDate), 28f, y, bodyPaint)
            canvas.drawText(inv.invoiceNumber.take(12), 92f, y, bodyPaint)
            canvas.drawText(inv.voucherType.take(8), 170f, y, bodyPaint)
            canvas.drawText(inv.partyName.take(24), 220f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(taxable, false), 370f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(gst, false), 438f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(inv.grandTotal, false), 495f, y, boldPaint)
            y += 16f
        }
        y += 6f
        canvas.drawLine(28f, y, 567f, y, linePaint)
        y += 18f
        canvas.drawText("TOTAL VOUCHERS (${invoices.size}):", 28f, y, boldPaint)
        canvas.drawText(Formatters.formatInr(grandSum), 480f, y, boldPaint)

        document.finishPage(page)
        val outFile = File(exportDir, "NakalBahi_${Formatters.todayIso()}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    /**
     * Purja-by-Purja (Area / Route-Wise) Takada Collection Slip List PDF
     */
    suspend fun generatePurjaTakadaPdf(
        routeLabel: String,
        parties: List<PartyEntity>,
        recentPaymentsByParty: Map<String, List<RokadEntryEntity>>,
        settings: ShopSettings
    ): Uri = withContext(Dispatchers.IO) {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#0F172A") }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 14f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); textSize = 9.5f }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val naamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B91C1C"); textSize = 10.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); textSize = 9f }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#475569"); textSize = 8.5f }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        canvas.drawRect(0f, 0f, 595f, 62f, headerBg)
        canvas.drawText(settings.shopName.ifBlank { "Rokad Khata" }, 28f, 28f, whiteBold)
        canvas.drawText("PURJA-BY-PURJA TAKADA LIST  •  Route: $routeLabel  •  ${Formatters.formatDisplayDate(Formatters.todayIso())}", 28f, 47f, whiteSub)

        var y = 84f
        val grouped = parties.groupBy { it.cityArea.ifBlank { "Unassigned Area" } }
        var totalDue = 0.0

        for ((area, list) in grouped) {
            if (y > 760f) break
            canvas.drawText("AREA / ROUTE: $area (${list.size})", 28f, y, boldPaint)
            y += 6f
            canvas.drawLine(28f, y, 567f, y, linePaint)
            y += 14f

            for (p in list) {
                if (y > 775f) break
                if (p.currentBalance > 0) totalDue += p.currentBalance
                val days = Formatters.overdueDays(p.lastTransactionAt, p.currentBalance)
                canvas.drawText("${p.name}${if (p.phone.isNotBlank()) "  (${p.phone})" else ""}", 32f, y, boldPaint)
                canvas.drawText("${days}d  |  ${Formatters.formatInr(p.currentBalance)}", 435f, y, naamPaint)
                y += 12f
                val pays = recentPaymentsByParty[p.id].orEmpty().take(3)
                val payLine = if (pays.isEmpty()) {
                    "Last 3 Payments: None recorded"
                } else {
                    "Last 3 Payments: " + pays.joinToString("  |  ") {
                        "${Formatters.formatDisplayDate(it.entryDate).take(6)}: ${Formatters.formatInr(it.amount, false)} (${it.paymentMode})"
                    }
                }
                canvas.drawText(payLine.take(92), 36f, y, mutedPaint)
                y += 14f
                canvas.drawLine(32f, y - 5f, 567f, y - 5f, linePaint)
            }
            y += 8f
        }

        y += 6f
        canvas.drawText("TOTAL RECEIVABLE TAKADA:", 28f, y, boldPaint)
        canvas.drawText(Formatters.formatInr(totalDue), 475f, y, naamPaint)

        document.finishPage(page)
        val safeRoute = routeLabel.replace(Regex("[^A-Za-z0-9]+"), "_").take(20)
        val outFile = File(exportDir, "PurjaTakada_${safeRoute}_${Formatters.todayIso()}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    suspend fun exportGstr1Csv(invoices: List<InvoiceEntity>): Uri = withContext(Dispatchers.IO) {
        val sales = invoices.filter { it.voucherType == "SALE" }
        val sb = StringBuilder()
        sb.appendLine("Invoice No,Date,Party Name,Party GSTIN,Type,RCM,Taxable Value,CGST,SGST,IGST,Grand Total")
        for (inv in sales) {
            val supplyType = if (inv.partyGstin.isNotBlank()) "B2B" else "B2C"
            sb.appendLine(
                listOf(
                    inv.invoiceNumber, inv.invoiceDate, csvEscape(inv.partyName), inv.partyGstin,
                    supplyType, if (inv.isRcm) "Y" else "N",
                    "%.2f".format(inv.subtotal - inv.discountAmount),
                    "%.2f".format(inv.cgstTotal), "%.2f".format(inv.sgstTotal),
                    "%.2f".format(inv.igstTotal), "%.2f".format(inv.grandTotal)
                ).joinToString(",")
            )
        }
        writeFile("GSTR1_Sales_${Formatters.todayIso()}.csv", sb.toString())
    }

    suspend fun exportGstr2aCsv(invoices: List<InvoiceEntity>): Uri = withContext(Dispatchers.IO) {
        val purchases = invoices.filter { it.voucherType == "PURCHASE" }
        val sb = StringBuilder()
        sb.appendLine("Voucher No,Date,Supplier Name,Supplier GSTIN,RCM,Taxable Value,CGST ITC,SGST ITC,IGST ITC,Grand Total")
        for (inv in purchases) {
            sb.appendLine(
                listOf(
                    inv.invoiceNumber, inv.invoiceDate, csvEscape(inv.partyName), inv.partyGstin,
                    if (inv.isRcm) "Y" else "N",
                    "%.2f".format(inv.subtotal - inv.discountAmount),
                    "%.2f".format(inv.cgstTotal), "%.2f".format(inv.sgstTotal),
                    "%.2f".format(inv.igstTotal), "%.2f".format(inv.grandTotal)
                ).joinToString(",")
            )
        }
        writeFile("GSTR2A_Purchases_${Formatters.todayIso()}.csv", sb.toString())
    }

    suspend fun exportDayBookCsv(entries: List<RokadEntryEntity>): Uri = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        sb.appendLine("Date,Book,Flow,Party,Mode,Amount,KasarOrExpense,Narration")
        for (e in entries) {
            sb.appendLine(
                listOf(
                    e.entryDate, e.bookType, e.flowType, csvEscape(e.partyName),
                    e.paymentMode, "%.2f".format(e.amount), "%.2f".format(e.discountOrExpense),
                    csvEscape(e.narration)
                ).joinToString(",")
            )
        }
        writeFile("DayBook_${Formatters.todayIso()}.csv", sb.toString())
    }

    suspend fun exportTallyJson(invoices: List<InvoiceEntity>): Uri = withContext(Dispatchers.IO) {
        val vouchers = invoices.filter { it.voucherType != "INVENTORY_ONLY" }.map { inv ->
            TallyVoucherDto(
                voucherNumber = inv.invoiceNumber,
                voucherType = if (inv.voucherType == "PURCHASE") "Purchase" else "Sales",
                date = inv.invoiceDate.replace("-", ""),
                partyLedgerName = inv.partyName,
                partyGstin = inv.partyGstin,
                taxableAmount = inv.subtotal - inv.discountAmount,
                cgst = inv.cgstTotal,
                sgst = inv.sgstTotal,
                igst = inv.igstTotal,
                grandTotal = inv.grandTotal
            )
        }
        writeFile("Tally_Vouchers_${Formatters.todayIso()}.json", json.encodeToString(vouchers))
    }

    private fun writeFile(fileName: String, content: String): Uri {
        val file = File(exportDir, fileName)
        file.writeText(content, Charsets.UTF_8)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun csvEscape(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""

    fun buildShareFileIntent(uri: Uri, mimeType: String, title: String): Intent {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(shareIntent, title)
    }

    fun buildWhatsAppTextIntent(phone: String, message: String): Intent {
        val digits = phone.filter { it.isDigit() }
        val normalized = if (digits.length == 10) "91$digits" else digits
        return if (normalized.isNotBlank()) {
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$normalized?text=${Uri.encode(message)}"))
        } else {
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                },
                "Share via WhatsApp"
            )
        }
    }

    fun buildSmsIntent(phone: String, message: String): Intent {
        val digits = phone.filter { it.isDigit() }
        return Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
            putExtra("sms_body", message)
        }
    }

    fun buildEmailIntent(subject: String, message: String): Intent {
        return Intent.createChooser(
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, message)
            },
            "Send via Email"
        )
    }
}
