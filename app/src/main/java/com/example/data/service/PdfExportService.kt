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
