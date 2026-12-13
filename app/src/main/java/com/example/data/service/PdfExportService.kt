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
import com.example.data.local.entity.ItemEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.PartyEntity
import com.example.data.local.entity.RokadEntryEntity
import com.example.domain.util.Code128Encoder
import com.example.domain.util.FootwearUtils
import com.example.domain.util.Formatters
import com.example.domain.util.PartyFardiSummary
import com.example.domain.util.TakadaFardiKpis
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

import com.example.ui.theme.AppLanguage
import com.example.ui.theme.localizedFootwearColor
import com.example.ui.theme.localizedPaymentMode
import com.example.ui.theme.localizedSystemText
import com.example.ui.theme.localizedVoucherType
import com.example.ui.theme.t

enum class BillPrintFormat(
    val label: String,
    val widthPt: Int,
    val heightPt: Int,
    val fileTag: String
) {
    A4("A4", 595, 842, "A4"),
    A5("A5", 420, 595, "A5"),
    THERMAL_80MM("80mm", 226, 640, "80mm"),
    MINI_58MM("58mm", 164, 560, "58mm")
}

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
        settings: ShopSettings,
        format: BillPrintFormat = BillPrintFormat.A4
    ): Uri = withContext(Dispatchers.IO) {
        val isHi = settings.language == AppLanguage.HI
        val docTitle = when (invoice.voucherType) {
            "PURCHASE" -> if (isHi) "खरीद वाउचर" else "PURCHASE VOUCHER"
            "ESTIMATE" -> if (isHi) "अनुमान पर्ची" else "ESTIMATE / QUOTATION"
            "CHALLAN" -> if (isHi) "डिलीवरी चालान" else "DELIVERY CHALLAN"
            "INVENTORY_ONLY" -> if (isHi) "स्टॉक चालान" else "STOCK CHALLAN"
            "VIKRAY_PARCHI" -> if (isHi) "मंडी विक्रय पर्ची" else "MANDI SALE SLIP"
            else -> if (isHi) "टैक्स बिल" else "TAX INVOICE"
        }

        val document = PdfDocument()
        val isThermal = format == BillPrintFormat.THERMAL_80MM || format == BillPrintFormat.MINI_58MM
        if (isThermal) {
            val estHeight = (360 + lines.size * 38).coerceAtLeast(format.heightPt)
            val pageInfo = PdfDocument.PageInfo.Builder(format.widthPt, estHeight, 1).create()
            val page = document.startPage(pageInfo)
            drawThermalPdfPage(
                canvas = page.canvas,
                width = format.widthPt.toFloat(),
                is58mm = format == BillPrintFormat.MINI_58MM,
                isHi = isHi,
                docTitle = docTitle,
                invoice = invoice,
                lines = lines,
                settings = settings
            )
            document.finishPage(page)
        } else {
            val pageInfo = PdfDocument.PageInfo.Builder(format.widthPt, format.heightPt, 1).create()
            val page = document.startPage(pageInfo)
            drawSheetPdfPage(
                canvas = page.canvas,
                width = format.widthPt.toFloat(),
                height = format.heightPt.toFloat(),
                isA5 = format == BillPrintFormat.A5,
                isHi = isHi,
                docTitle = docTitle,
                invoice = invoice,
                lines = lines,
                settings = settings
            )
            document.finishPage(page)
        }

        val safeNo = invoice.invoiceNumber.replace("/", "_").replace(" ", "_")
        val outFile = File(exportDir, "Bill_${safeNo}_${format.fileTag}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()

        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    private fun drawSheetPdfPage(
        canvas: Canvas,
        width: Float,
        height: Float,
        isA5: Boolean,
        isHi: Boolean,
        docTitle: String,
        invoice: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        settings: ShopSettings
    ) {
        val margin = if (isA5) 22f else 36f
        val rightEdge = width - margin
        val scale = if (isA5) 0.78f else 1.0f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 18f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f * scale
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9f * scale
        }
        val returnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B91C1C")
            textSize = 9.5f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val lang = settings.language
        val rightColX = if (isA5) width * 0.64f else 415f
        var y = if (isA5) 28f else 42f
        canvas.drawText(settings.shopName.ifBlank { t(lang, "Open Rokad", "ओपन रोकड़") }, margin, y, titlePaint)
        canvas.drawText(docTitle, rightColX, y, boldPaint)
        y += 14f * scale
        if (settings.shopAddress.isNotBlank()) {
            canvas.drawText(settings.shopAddress.take(if (isA5) 36 else 52), margin, y, mutedPaint)
        }
        canvas.drawText("${if (isHi) "बिल नं." else "No"}: ${invoice.invoiceNumber}", rightColX, y, bodyPaint)
        y += 13f * scale
        canvas.drawText(
            "${if (isHi) "फ़ोन" else "Ph"}: ${settings.shopPhone}  |  ${if (isHi) "जीएसटीआईएन" else "GSTIN"}: ${settings.shopGstin}",
            margin,
            y,
            mutedPaint
        )
        canvas.drawText("${if (isHi) "दिनांक" else "Date"}: ${Formatters.formatDisplayDate(invoice.invoiceDate)}", rightColX, y, bodyPaint)
        y += 11f * scale
        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += 15f * scale

        canvas.drawText("${if (isHi) "पार्टी" else "Party"}: ${invoice.partyName}", margin, y, boldPaint)
        if (invoice.partyPhone.isNotBlank()) {
            canvas.drawText("${if (isHi) "फ़ोन" else "Ph"}: ${invoice.partyPhone}", rightColX, y, bodyPaint)
        }
        y += 13f * scale
        if (invoice.partyGstin.isNotBlank()) {
            canvas.drawText("${if (isHi) "पार्टी जीएसटीआईएन" else "Party GSTIN"}: ${invoice.partyGstin}", margin, y, mutedPaint)
            y += 12f * scale
        }
        val taxFlags = buildList {
            if (invoice.voucherType == "ESTIMATE" || invoice.voucherType == "CHALLAN" || invoice.voucherType == "VIKRAY_PARCHI") {
                add(localizedVoucherType(invoice.voucherType, lang))
            } else {
                add(if (invoice.isInterstate) t(lang, "IGST", "आईजीएसटी") else t(lang, "CGST+SGST", "सीजीएसटी+एसजीएसटी"))
            }
            if (invoice.isTaxInclusive) add(if (isHi) "कर सहित" else "Tax Inclusive")
            if (invoice.isRcm) add(if (isHi) "आरसीएम" else "RCM")
        }.joinToString(" • ")
        canvas.drawText(taxFlags, margin, y, mutedPaint)
        y += 10f * scale
        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += 14f * scale

        val colHsn = if (isA5) width * 0.42f else 235f
        val colQty = if (isA5) width * 0.52f else 290f
        val colRate = if (isA5) width * 0.67f else 362f
        val colGst = if (isA5) width * 0.79f else 428f
        val colTot = if (isA5) width * 0.87f else 486f

        canvas.drawText(if (isHi) "माल / तलपट्टी" else "Item / Tally", margin, y, boldPaint)
        canvas.drawText(if (isHi) "एचएसएन" else "HSN", colHsn, y, boldPaint)
        canvas.drawText(if (isHi) "मात्रा" else "Qty", colQty, y, boldPaint)
        canvas.drawText(if (isHi) "भाव" else "Rate", colRate, y, boldPaint)
        canvas.drawText(if (isHi) "जीएसटी" else "GST", colGst, y, boldPaint)
        canvas.drawText(if (isHi) "रकम" else "Total", colTot, y, boldPaint)
        y += 7f * scale
        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += 14f * scale

        val maxRowY = height - (if (isA5) 145f else 185f)
        for (item in lines) {
            if (y > maxRowY) break
            val retPrefix = if (item.isReturnLine) (if (isHi) "[वापसी] " else "[RET] ") else ""
            val namePaint = if (item.isReturnLine) returnPaint else bodyPaint
            canvas.drawText((retPrefix + item.itemName).take(if (isA5) 24 else 30), margin, y, namePaint)
            canvas.drawText(item.hsnCode.ifBlank { "-" }, colHsn, y, mutedPaint)
            val qtyPrefix = if (item.isReturnLine) "-" else ""
            canvas.drawText("$qtyPrefix${Formatters.formatQty(kotlin.math.abs(item.computedQty))} ${item.unitName}", colQty, y, namePaint)
            canvas.drawText(Formatters.formatInr(item.rate, showDecimals = false), colRate, y, bodyPaint)
            canvas.drawText("${Formatters.formatQty(item.gstRatePercent)}%", colGst, y, mutedPaint)
            canvas.drawText(Formatters.formatInr(item.lineTotal, showDecimals = false), colTot, y, if (item.isReturnLine) returnPaint else boldPaint)
            y += 12f * scale
            val talpatiDetail = item.markaRemarks.ifBlank {
                if (item.talpatiExpression.contains("+") || item.talpatiExpression.contains("*")) {
                    if (isHi) "तलपट्टी: ${item.talpatiExpression} (${item.pieceCount} नग)" else "Tally: ${item.talpatiExpression} (${item.pieceCount} pcs)"
                } else ""
            }
            if (talpatiDetail.isNotBlank()) {
                canvas.drawText("  ${talpatiDetail.take(if (isA5) 48 else 68)}", margin, y, mutedPaint)
                y += 11f * scale
            }
            if (item.cascadeDiscountExpr.isNotBlank() && item.cascadeDiscountAmount != 0.0) {
                canvas.drawText(
                    "  ${if (isHi) "छूट" else "Disc"} (${item.cascadeDiscountExpr}%): -${Formatters.formatInr(kotlin.math.abs(item.cascadeDiscountAmount), false)}",
                    margin,
                    y,
                    mutedPaint
                )
                y += 10.5f * scale
            }
            if (item.serialNumbers.isNotBlank()) {
                canvas.drawText(
                    "  ${if (isHi) "सीरियल" else "Serial"}: ${item.serialNumbers.take(if (isA5) 44 else 66)}",
                    margin,
                    y,
                    mutedPaint
                )
                y += 10.5f * scale
            }
        }

        y += 6f * scale
        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += 15f * scale

        val summaryX = if (isA5) width * 0.50f else 338f
        val valX = if (isA5) width * 0.79f else 474f
        fun drawRow(label: String, value: String, paint: Paint = bodyPaint) {
            canvas.drawText(label, summaryX, y, paint)
            canvas.drawText(value, valX, y, paint)
            y += 14f * scale
        }

        val qrTopY = y - 8f
        drawRow(if (isHi) "कर योग्य योग:" else "Taxable Subtotal:", Formatters.formatInr(invoice.subtotal))
        if (invoice.discountAmount > 0.0) {
            drawRow(if (isHi) "छूट:" else "Discount:", "-${Formatters.formatInr(invoice.discountAmount)}")
        }
        if (invoice.cgstTotal > 0.0 || invoice.sgstTotal > 0.0 || invoice.igstTotal > 0.0) {
            if (invoice.isInterstate) {
                drawRow(if (isHi) "आईजीएसटी:" else "IGST:", Formatters.formatInr(invoice.igstTotal))
            } else {
                drawRow(if (isHi) "सीजीएसटी:" else "CGST:", Formatters.formatInr(invoice.cgstTotal))
                drawRow(if (isHi) "एसजीएसटी:" else "SGST:", Formatters.formatInr(invoice.sgstTotal))
            }
        }
        val freightVal = if (invoice.freightAmount > 0.0) invoice.freightAmount else invoice.freightLabourCharge
        if (freightVal > 0.0) {
            drawRow(if (isHi) "भाड़ा:" else "Freight:", Formatters.formatInr(freightVal))
        }
        if (invoice.hamaliAmount > 0.0) {
            drawRow(if (isHi) "हमाली:" else "Labour:", Formatters.formatInr(invoice.hamaliAmount))
        }
        if (invoice.mandiTaxAmount > 0.0) {
            drawRow(if (isHi) "मंडी कर:" else "Mandi Tax:", Formatters.formatInr(invoice.mandiTaxAmount))
        }
        if (invoice.brokerageAmount > 0.0) {
            drawRow(if (isHi) "दलाली:" else "Brokerage:", Formatters.formatInr(invoice.brokerageAmount))
        }
        if (invoice.roundOff != 0.0) {
            drawRow(if (isHi) "पूर्णांकन:" else "Round Off:", Formatters.formatInr(invoice.roundOff))
        }
        val grandPaint = Paint(titlePaint).apply { textSize = 12.5f * scale }
        drawRow(if (isHi) "कुल योग:" else "Grand Total:", Formatters.formatInr(invoice.grandTotal), grandPaint)
        val modeLabel = localizedPaymentMode(invoice.paymentMode, lang)
        drawRow("${if (isHi) "प्राप्त" else "Paid"} ($modeLabel):", Formatters.formatInr(invoice.paidAmount), boldPaint)
        val balanceDue = (invoice.grandTotal - invoice.paidAmount).coerceAtLeast(0.0)
        drawRow(if (isHi) "शेष बकाया:" else "Balance Due:", Formatters.formatInr(balanceDue), boldPaint)
        if (invoice.cashReturnChange > 0.0) {
            drawRow(if (isHi) "वापस नकद:" else "Change Returned:", Formatters.formatInr(invoice.cashReturnChange), boldPaint)
        }
        if (invoice.totalTransportWeight > 0.0) {
            drawRow(
                if (isHi) "कुल ट्रांसपोर्ट वजन:" else "Transport Weight:",
                "${Formatters.formatQty(invoice.totalTransportWeight)} ${if (isHi) "इकाई" else "units"}",
                mutedPaint
            )
        }

        val qrSize = if (isA5) 78 else 108
        val qrAmount = if (balanceDue > 0.0) balanceDue else invoice.grandTotal
        val upiUri = Formatters.buildUpiPaymentUri(
            upiId = settings.shopUpiId,
            payeeName = settings.shopName,
            amount = qrAmount,
            note = "Bill ${invoice.invoiceNumber}"
        )
        UpiQrGenerator.generateQrBitmap(upiUri, 240)?.let { qr ->
            val dst = Rect(margin.toInt(), qrTopY.toInt(), margin.toInt() + qrSize, qrTopY.toInt() + qrSize)
            canvas.drawBitmap(qr, null, dst, null)
            canvas.drawText(if (isHi) "यूपीआई स्कैन करें" else "Scan UPI to Pay", margin, qrTopY + qrSize + 12f, boldPaint)
            canvas.drawText(settings.shopUpiId, margin, qrTopY + qrSize + 23f, mutedPaint)
        }
    }

    private fun drawThermalPdfPage(
        canvas: Canvas,
        width: Float,
        is58mm: Boolean,
        isHi: Boolean,
        docTitle: String,
        invoice: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        settings: ShopSettings
    ) {
        val margin = if (is58mm) 6f else 10f
        val rightEdge = width - margin
        val baseSize = if (is58mm) 7.5f else 9f

        val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = baseSize + 2f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val centerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = baseSize - 0.5f
            textAlign = Paint.Align.CENTER
        }
        val boldLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = baseSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = baseSize
        }
        val bodyRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = baseSize
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = baseSize - 1f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#64748B")
            strokeWidth = 0.8f
        }

        val lang = settings.language
        val cx = width / 2f
        var y = 16f
        canvas.drawText(settings.shopName.ifBlank { t(lang, "OPEN ROKAD", "ओपन रोकड़") }.uppercase(), cx, y, centerBold)
        y += baseSize + 3f
        if (settings.shopAddress.isNotBlank()) {
            canvas.drawText(settings.shopAddress.take(if (is58mm) 26 else 36), cx, y, centerSub)
            y += baseSize + 2f
        }
        if (settings.shopGstin.isNotBlank()) {
            canvas.drawText("${if (isHi) "जीएसटीआईएन" else "GSTIN"}: ${settings.shopGstin}", cx, y, centerSub)
            y += baseSize + 2f
        }
        canvas.drawText(docTitle, cx, y, centerBold.apply { textSize = baseSize })
        y += 6f
        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += baseSize + 3f

        canvas.drawText("${if (isHi) "बिल" else "Bill"}: ${invoice.invoiceNumber}", margin, y, boldLeft)
        canvas.drawText(Formatters.formatDisplayDate(invoice.invoiceDate), rightEdge, y, bodyRight)
        y += baseSize + 3f
        canvas.drawText("${if (isHi) "पार्टी" else "Party"}: ${invoice.partyName.take(if (is58mm) 20 else 28)}", margin, y, bodyLeft)
        y += 5f
        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += baseSize + 3f

        canvas.drawText(if (isHi) "माल / मात्रा" else "ITEM / QTY", margin, y, boldLeft)
        canvas.drawText(if (isHi) "रकम" else "AMT", rightEdge, y, bodyRight)
        y += 5f
        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += baseSize + 3f

        for (item in lines) {
            val retTag = if (item.isReturnLine) (if (isHi) "[वापसी] " else "[RET] ") else ""
            canvas.drawText((retTag + item.itemName).take(if (is58mm) 26 else 36), margin, y, boldLeft)
            y += baseSize + 2f
            val sign = if (item.isReturnLine) "-" else ""
            val qtyRate = "$sign${Formatters.formatQty(kotlin.math.abs(item.computedQty))} ${item.unitName} x ${Formatters.formatQty(item.rate)}"
            canvas.drawText(qtyRate, margin + 4f, y, bodyLeft)
            canvas.drawText(Formatters.formatInr(item.lineTotal, showDecimals = false), rightEdge, y, bodyRight)
            y += baseSize + 2.5f
            val marka = item.markaRemarks.ifBlank {
                if (item.talpatiExpression.contains("+") || item.talpatiExpression.contains("*")) {
                    "[${item.talpatiExpression}] (${item.pieceCount}${if (isHi) " नग" else "p"})"
                } else ""
            }
            if (marka.isNotBlank()) {
                canvas.drawText(marka.take(if (is58mm) 28 else 38), margin + 4f, y, mutedLeft)
                y += baseSize + 1.5f
            }
        }

        y += 2f
        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += baseSize + 3f

        fun thermalRow(label: String, value: String, strong: Boolean = false) {
            canvas.drawText(label, margin, y, if (strong) boldLeft else bodyLeft)
            canvas.drawText(value, rightEdge, y, bodyRight)
            y += baseSize + 3f
        }

        thermalRow(if (isHi) "उपयोग" else "Subtotal", Formatters.formatInr(invoice.subtotal))
        if (invoice.discountAmount > 0.0) {
            thermalRow(if (isHi) "छूट" else "Discount", "-${Formatters.formatInr(invoice.discountAmount)}")
        }
        if (invoice.cgstTotal > 0.0 || invoice.sgstTotal > 0.0 || invoice.igstTotal > 0.0) {
            if (invoice.isInterstate) {
                thermalRow(if (isHi) "आईजीएसटी" else "IGST", Formatters.formatInr(invoice.igstTotal))
            } else {
                thermalRow(if (isHi) "सीजीएसटी" else "CGST", Formatters.formatInr(invoice.cgstTotal))
                thermalRow(if (isHi) "एसजीएसटी" else "SGST", Formatters.formatInr(invoice.sgstTotal))
            }
        }
        val freightVal = if (invoice.freightAmount > 0.0) invoice.freightAmount else invoice.freightLabourCharge
        if (freightVal > 0.0) thermalRow(if (isHi) "भाड़ा" else "Freight", Formatters.formatInr(freightVal))
        if (invoice.hamaliAmount > 0.0) thermalRow(if (isHi) "हमाली" else "Labour", Formatters.formatInr(invoice.hamaliAmount))
        if (invoice.roundOff != 0.0) thermalRow(if (isHi) "पूर्णांकन" else "Round Off", Formatters.formatInr(invoice.roundOff))

        canvas.drawLine(margin, y - 3f, rightEdge, y - 3f, linePaint)
        y += 4f
        thermalRow(if (isHi) "कुल योग" else "GRAND TOTAL", Formatters.formatInr(invoice.grandTotal), strong = true)
        val modeLabel = localizedPaymentMode(invoice.paymentMode, lang)
        thermalRow("${if (isHi) "प्राप्त" else "Paid"} ($modeLabel)", Formatters.formatInr(invoice.paidAmount))
        val due = (invoice.grandTotal - invoice.paidAmount).coerceAtLeast(0.0)
        if (due > 0.0) thermalRow(if (isHi) "शेष बकाया" else "Balance Due", Formatters.formatInr(due), strong = true)
        if (invoice.cashReturnChange > 0.0) thermalRow(if (isHi) "वापस नकद" else "Change", Formatters.formatInr(invoice.cashReturnChange))

        y += 4f
        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += baseSize + 4f
        if (settings.shopUpiId.isNotBlank()) {
            canvas.drawText("${if (isHi) "यूपीआई" else "UPI"}: ${settings.shopUpiId}", cx, y, centerSub)
            y += baseSize + 3f
        }
        canvas.drawText(if (isHi) "धन्यवाद! पुनः पधारें" else "Thank You! Visit Again", cx, y, centerSub)
    }

    fun buildTakadaFardiText(
        parties: List<PartyEntity>,
        settings: ShopSettings,
        routeLabel: String = "All Routes"
    ): String {
        val isHi = settings.language == AppLanguage.HI
        val receivables = parties.filter { it.currentBalance > 0.01 }
            .sortedByDescending { it.currentBalance }
        val totalDue = receivables.sumOf { it.currentBalance }
        val sb = StringBuilder()
        sb.appendLine(
            if (isHi) "📒 *तकादा फर्दी — ${settings.shopName.ifBlank { "ओपन रोकड़" }}*"
            else "📒 *TAKADA FARDI — ${settings.shopName.ifBlank { "Open Rokad" }}*"
        )
        val displayRoute = if (routeLabel == "All Routes" || routeLabel == "ALL") t(settings.language, "All Routes", "सभी मार्ग") else routeLabel
        sb.appendLine(
            "${if (isHi) "दिनांक" else "Date"}: ${Formatters.formatDisplayDate(Formatters.todayIso())} • ${if (isHi) "क्षेत्र" else "Route"}: $displayRoute"
        )
        sb.appendLine("--------------------------------")
        if (receivables.isEmpty()) {
            sb.appendLine(if (isHi) "कोई बकाया तकादा नहीं।" else "No pending receivables.")
        } else {
            receivables.forEachIndexed { idx, p ->
                val days = Formatters.overdueDays(p.lastTransactionAt, p.currentBalance)
                val area = p.cityArea.ifBlank { "-" }
                val phone = if (p.phone.isNotBlank()) " (${p.phone})" else ""
                sb.appendLine("${idx + 1}. *${p.name}*$phone")
                sb.appendLine("   $area • ${if (isHi) "$days दिन" else "${days}d"} • *${Formatters.formatInr(p.currentBalance)}*")
            }
        }
        sb.appendLine("--------------------------------")
        sb.appendLine(
            if (isHi) "*कुल बकाया (${receivables.size} पार्टी): ${Formatters.formatInr(totalDue)}*"
            else "*TOTAL DUE (${receivables.size} parties): ${Formatters.formatInr(totalDue)}*"
        )
        return sb.toString()
    }

    suspend fun generatePartyLedgerPdf(
        party: PartyEntity,
        entries: List<JournalEntryEntity>,
        settings: ShopSettings
    ): Uri = withContext(Dispatchers.IO) {
        val lang = settings.language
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
        canvas.drawText(
            "${settings.shopName.ifBlank { t(lang, "Open Rokad", "ओपन रोकड़") }} — ${t(lang, "Party Ledger", "पार्टी खाता बही")}",
            36f,
            y,
            titlePaint
        )
        y += 18f
        canvas.drawText("${t(lang, "Party", "पार्टी")}: ${party.name} (${party.cityArea})", 36f, y, boldPaint)
        y += 14f
        canvas.drawText(
            "${t(lang, "Phone", "फ़ोन")}: ${party.phone.ifBlank { "-" }}  |  ${t(lang, "GSTIN", "जीएसटीआईएन")}: ${party.gstin.ifBlank { "-" }}",
            36f,
            y,
            bodyPaint
        )
        y += 14f
        canvas.drawText(
            "${t(lang, "Opening", "प्रारंभिक")}: ${Formatters.formatInr(party.openingBalance)}   |   ${t(lang, "Closing", "अंतिम शेष")}: ${Formatters.formatInr(party.currentBalance)}",
            36f, y, boldPaint
        )
        y += 12f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 16f

        canvas.drawText(t(lang, "Date", "दिनांक"), 36f, y, boldPaint)
        canvas.drawText(t(lang, "Particulars", "विवरण"), 110f, y, boldPaint)
        canvas.drawText(t(lang, "Debit", "नामे"), 340f, y, boldPaint)
        canvas.drawText(t(lang, "Credit", "जमा"), 425f, y, boldPaint)
        canvas.drawText(t(lang, "Balance", "शेष"), 495f, y, boldPaint)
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
        val lang = settings.language
        canvas.drawRect(0f, 0f, 595f, 64f, headerBg)
        val bookHeading = when (bookType) {
            "HOLAYTI" -> t(lang, "PETTY CASH BOOK", "होलायती (खुदरा खर्च) पन्ना")
            "UCHANTI" -> t(lang, "ADVANCES BOOK", "उचन्ती (अग्रिम) पन्ना")
            else -> t(lang, "DAILY CASH BOOK (2-COLUMN)", "रोकड़ पन्ना (दो-स्तंभ बही)")
        }
        canvas.drawText(settings.shopName.ifBlank { t(lang, "Open Rokad", "ओपन रोकड़") }, 28f, 28f, whiteBold)
        canvas.drawText(
            "$bookHeading  •  ${Formatters.formatDisplayDate(dateIso)}  •  ${t(lang, "FY", "वि.व.")} ${settings.financialYear}",
            28f,
            48f,
            whiteSub
        )

        var y = 84f
        canvas.drawText("${t(lang, "Opening Cash", "प्रारंभिक रोकड़")}: ${Formatters.formatInr(openingCash)}", 28f, y, boldPaint)
        canvas.drawText("${t(lang, "Closing Cash in Hand", "अंतिम हाथ रोकड़")}: ${Formatters.formatInr(closingCash)}", 340f, y, boldPaint)
        y += 12f
        canvas.drawLine(28f, y, 567f, y, linePaint)

        // Two-Column Split Header (Left: JAMA, Right: NAAM)
        val midX = 297.5f
        val tableTop = y
        y += 16f
        canvas.drawText(t(lang, "RECEIPTS (CASH IN)", "जमा (रोकड़ आवक)"), 32f, y, jamaPaint)
        canvas.drawText(t(lang, "AMT (₹)", "रकम (₹)"), 236f, y, jamaPaint)
        canvas.drawText(t(lang, "PAYMENTS (CASH OUT)", "नामे (रोकड़ जावक)"), midX + 8f, y, naamPaint)
        canvas.drawText(t(lang, "AMT (₹)", "रकम (₹)"), 508f, y, naamPaint)
        y += 8f
        canvas.drawLine(28f, y, 567f, y, linePaint)
        y += 14f

        val jamaRows = entries.filter { it.flowType == "JAMA" }
        val naamRows = entries.filter { it.flowType == "NAAM" }
        val maxRows = maxOf(jamaRows.size, naamRows.size)

        if (maxRows == 0) {
            canvas.drawText(t(lang, "No entries recorded for this date.", "इस दिनांक की कोई प्रविष्टि दर्ज नहीं है।"), 32f, y + 6f, mutedPaint)
            y += 24f
        } else {
            for (i in 0 until maxRows) {
                if (y > 760f) break
                jamaRows.getOrNull(i)?.let { e ->
                    canvas.drawText(e.partyName.take(26), 32f, y, bodyPaint)
                    canvas.drawText("${localizedPaymentMode(e.paymentMode, lang)} ${e.narration.take(20)}".trim(), 32f, y + 10f, mutedPaint)
                    canvas.drawText(Formatters.formatInr(e.amount, false), 228f, y, jamaPaint)
                }
                naamRows.getOrNull(i)?.let { e ->
                    canvas.drawText(e.partyName.take(26), midX + 8f, y, bodyPaint)
                    canvas.drawText("${localizedPaymentMode(e.paymentMode, lang)} ${e.narration.take(20)}".trim(), midX + 8f, y + 10f, mutedPaint)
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
        canvas.drawText(t(lang, "TOTAL RECEIPTS:", "कुल जमा:"), 32f, y, boldPaint)
        canvas.drawText(Formatters.formatInr(totalJama), 210f, y, jamaPaint)
        canvas.drawText(t(lang, "TOTAL PAYMENTS:", "कुल नामे:"), midX + 8f, y, boldPaint)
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
        val lang = settings.language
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
        canvas.drawText(settings.shopName.ifBlank { t(lang, "Open Rokad", "ओपन रोकड़") }, 28f, 28f, whiteBold)
        canvas.drawText(
            "${t(lang, "RECEIPTS REGISTER", "जमा बही (रोकड़ आवक रजिस्टर)")}  •  ${t(lang, "FY", "वि.व.")} ${settings.financialYear}",
            28f,
            47f,
            whiteSub
        )

        var y = 84f
        canvas.drawText(t(lang, "Date", "दिनांक"), 28f, y, boldPaint)
        canvas.drawText(t(lang, "Party / Particulars", "पार्टी / विवरण"), 105f, y, boldPaint)
        canvas.drawText(t(lang, "Book", "बही"), 295f, y, boldPaint)
        canvas.drawText(t(lang, "Mode", "माध्यम"), 355f, y, boldPaint)
        canvas.drawText(t(lang, "Narration", "टिप्पणी"), 405f, y, boldPaint)
        canvas.drawText(t(lang, "Receipt (₹)", "जमा (₹)"), 505f, y, jamaPaint)
        y += 8f
        canvas.drawLine(28f, y, 567f, y, linePaint)
        y += 15f

        var runningTotal = 0.0
        for (e in jamaOnly) {
            if (y > 775f) break
            runningTotal += e.amount
            val bookLabel = when (e.bookType) {
                "HOLAYTI" -> t(lang, "Petty", "होलायती")
                "UCHANTI" -> t(lang, "Advance", "उचन्ती")
                else -> t(lang, "Rokad", "रोकड़")
            }
            canvas.drawText(Formatters.formatDisplayDate(e.entryDate), 28f, y, bodyPaint)
            canvas.drawText(e.partyName.take(28), 105f, y, bodyPaint)
            canvas.drawText(bookLabel.take(7), 295f, y, bodyPaint)
            canvas.drawText(localizedPaymentMode(e.paymentMode, lang), 355f, y, bodyPaint)
            canvas.drawText(e.narration.take(16), 405f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(e.amount, false), 500f, y, jamaPaint)
            y += 16f
        }
        y += 6f
        canvas.drawLine(28f, y, 567f, y, linePaint)
        y += 18f
        canvas.drawText(
            t(lang, "TOTAL RECEIPTS (${jamaOnly.size} entries):", "कुल जमा (${jamaOnly.size} प्रविष्टियाँ):"),
            28f,
            y,
            boldPaint
        )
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
        val lang = settings.language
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
        canvas.drawText(settings.shopName.ifBlank { t(lang, "Open Rokad", "ओपन रोकड़") }, 28f, 28f, whiteBold)
        canvas.drawText(
            "${t(lang, "SALE & PURCHASE REGISTER", "नकल बही (बिक्री व खरीद रजिस्टर)")}  •  ${t(lang, "FY", "वि.व.")} ${settings.financialYear}",
            28f,
            47f,
            whiteSub
        )

        var y = 84f
        canvas.drawText(t(lang, "Date", "दिनांक"), 28f, y, boldPaint)
        canvas.drawText(t(lang, "Voucher", "वाउचर"), 92f, y, boldPaint)
        canvas.drawText(t(lang, "Type", "प्रकार"), 170f, y, boldPaint)
        canvas.drawText(t(lang, "Party", "पार्टी"), 220f, y, boldPaint)
        canvas.drawText(t(lang, "Taxable", "कर योग्य"), 375f, y, boldPaint)
        canvas.drawText(t(lang, "GST", "जीएसटी"), 440f, y, boldPaint)
        canvas.drawText(t(lang, "Total", "कुल योग"), 500f, y, boldPaint)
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
            canvas.drawText(localizedVoucherType(inv.voucherType, lang).take(8), 170f, y, bodyPaint)
            canvas.drawText(inv.partyName.take(24), 220f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(taxable, false), 370f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(gst, false), 438f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(inv.grandTotal, false), 495f, y, boldPaint)
            y += 16f
        }
        y += 6f
        canvas.drawLine(28f, y, 567f, y, linePaint)
        y += 18f
        canvas.drawText(t(lang, "TOTAL VOUCHERS (${invoices.size}):", "कुल वाउचर (${invoices.size}):"), 28f, y, boldPaint)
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

        val lang = settings.language
        val displayRoute = if (routeLabel == "All Routes" || routeLabel == "ALL") t(lang, "All Routes", "सभी मार्ग") else routeLabel
        canvas.drawRect(0f, 0f, 595f, 62f, headerBg)
        canvas.drawText(settings.shopName.ifBlank { t(lang, "Open Rokad", "ओपन रोकड़") }, 28f, 28f, whiteBold)
        canvas.drawText(
            "${t(lang, "ROUTE-WISE COLLECTION LIST", "पुर्जा-दर-पुर्जा तकादा सूची")}  •  ${t(lang, "Route", "मार्ग")}: $displayRoute  •  ${Formatters.formatDisplayDate(Formatters.todayIso())}",
            28f,
            47f,
            whiteSub
        )

        var y = 84f
        val unassignedLabel = t(lang, "Unassigned Area", "अनिर्धारित क्षेत्र")
        val grouped = parties.groupBy { it.cityArea.ifBlank { unassignedLabel } }
        var totalDue = 0.0

        for ((area, list) in grouped) {
            if (y > 760f) break
            canvas.drawText("${t(lang, "AREA / ROUTE", "क्षेत्र / मार्ग")}: $area (${list.size})", 28f, y, boldPaint)
            y += 6f
            canvas.drawLine(28f, y, 567f, y, linePaint)
            y += 14f

            for (p in list) {
                if (y > 775f) break
                if (p.currentBalance > 0) totalDue += p.currentBalance
                val days = Formatters.overdueDays(p.lastTransactionAt, p.currentBalance)
                canvas.drawText("${p.name}${if (p.phone.isNotBlank()) "  (${p.phone})" else ""}", 32f, y, boldPaint)
                val daysText = if (lang == AppLanguage.HI) "$days दिन" else "${days}d"
                canvas.drawText("$daysText  |  ${Formatters.formatInr(p.currentBalance)}", 435f, y, naamPaint)
                y += 12f
                val pays = recentPaymentsByParty[p.id].orEmpty().take(3)
                val payLine = if (pays.isEmpty()) {
                    t(lang, "Last 3 Payments: None recorded", "पिछले 3 भुगतान: कोई दर्ज नहीं")
                } else {
                    t(lang, "Last 3 Payments: ", "पिछले 3 भुगतान: ") + pays.joinToString("  |  ") {
                        "${Formatters.formatDisplayDate(it.entryDate).take(6)}: ${Formatters.formatInr(it.amount, false)} (${localizedPaymentMode(it.paymentMode, lang)})"
                    }
                }
                canvas.drawText(payLine.take(92), 36f, y, mutedPaint)
                y += 14f
                canvas.drawLine(32f, y - 5f, 567f, y - 5f, linePaint)
            }
            y += 8f
        }

        y += 6f
        canvas.drawText(t(lang, "TOTAL RECEIVABLE:", "कुल बकाया तकादा:"), 28f, y, boldPaint)
        canvas.drawText(Formatters.formatInr(totalDue), 475f, y, naamPaint)

        document.finishPage(page)
        val safeRoute = routeLabel.replace(Regex("[^A-Za-z0-9]+"), "_").take(20)
        val outFile = File(exportDir, "PurjaTakada_${safeRoute}_${Formatters.todayIso()}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    /**
     * Generates a crisp A4 printable Takada Fardi & Byaj collection sheet with a boxed
     * "Collected ₹" column and collector sign-off footer for field recovery staff.
     */
    suspend fun generateTakadaFardiPrintPdf(
        summaries: List<PartyFardiSummary>,
        kpis: TakadaFardiKpis,
        settings: ShopSettings,
        routeLabel: String,
        includeByaj: Boolean
    ): Uri = withContext(Dispatchers.IO) {
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 24f

        val headerBgPaint = Paint().apply { color = Color.rgb(15, 23, 42) }
        val subHeaderBgPaint = Paint().apply { color = Color.rgb(241, 245, 249) }
        val altRowPaint = Paint().apply { color = Color.rgb(248, 250, 252) }
        val borderPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
        }
        val boxPaint = Paint().apply {
            color = Color.rgb(100, 116, 139)
            strokeWidth = 0.9f
            style = Paint.Style.STROKE
        }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSmall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 8.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val regularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.2f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 7.4f
        }
        val redBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(185, 28, 28)
            textSize = 8.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val greenBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(4, 120, 87)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val colNo = margin + 4f
        val colParty = margin + 24f
        val colDueRight = 300f
        val colOverdue = 310f
        val colByajRight = 408f
        val colTotalRight = 482f
        val colCollectedLeft = 492f
        val colCollectedRight = pageWidth - margin - 2f

        var pageNum = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val lang = settings.language
        val displayRoute = if (routeLabel == "All Routes" || routeLabel == "ALL") t(lang, "All Routes", "सभी मार्ग") else routeLabel

        fun drawHeader(c: Canvas, isFirstPage: Boolean): Float {
            c.drawRect(0f, 0f, pageWidth.toFloat(), 58f, headerBgPaint)
            c.drawText(
                "${settings.shopName.ifBlank { t(lang, "Open Rokad", "ओपन रोकड़") }} — ${t(lang, "OVERDUE COLLECTION & INTEREST SHEET", "तकादा फर्दी एवं ब्याज पत्रक")}",
                margin,
                24f,
                whiteBold
            )
            c.drawText(
                "${t(lang, "Route", "मार्ग")}: $displayRoute  |  ${t(lang, "As of", "दिनांक")}: ${Formatters.formatDisplayDate(Formatters.todayIso())}  |  ${t(lang, "Parties", "पार्टियाँ")}: ${summaries.size}  |  ${t(lang, "Page", "पृष्ठ")} $pageNum",
                margin,
                42f,
                whiteSmall
            )
            var y = 70f
            if (isFirstPage) {
                c.drawRect(margin, y, pageWidth - margin, y + 34f, subHeaderBgPaint)
                c.drawRect(margin, y, pageWidth - margin, y + 34f, borderPaint)
                c.drawText(t(lang, "TOTAL RECEIVABLE", "कुल बकाया"), margin + 8f, y + 12f, mutedPaint)
                c.drawText(Formatters.formatInr(kpis.totalReceivable, false), margin + 8f, y + 26f, greenBold)

                c.drawText(t(lang, "OVERDUE AMOUNT", "अतिदेय राशि"), margin + 145f, y + 12f, mutedPaint)
                c.drawText(Formatters.formatInr(kpis.overdueAmount, false), margin + 145f, y + 26f, redBold)

                c.drawText(t(lang, "CALCULATED INTEREST", "गणित ब्याज"), margin + 285f, y + 12f, mutedPaint)
                c.drawText(Formatters.formatInr(kpis.calculatedByaj, false), margin + 285f, y + 26f, boldPaint)

                val grandWithByaj = if (includeByaj) kpis.totalReceivable + kpis.calculatedByaj else kpis.totalReceivable
                c.drawText(
                    if (includeByaj) t(lang, "GRAND (WITH INTEREST)", "कुल योग (ब्याज सहित)") else t(lang, "GRAND RECEIVABLE", "कुल प्राप्य राशि"),
                    margin + 415f,
                    y + 12f,
                    mutedPaint
                )
                c.drawText(Formatters.formatInr(grandWithByaj, false), margin + 415f, y + 26f, boldPaint)
                y += 44f
            }

            c.drawRect(margin, y, pageWidth - margin, y + 20f, subHeaderBgPaint)
            c.drawRect(margin, y, pageWidth - margin, y + 20f, borderPaint)
            c.drawText("#", colNo, y + 13f, boldPaint)
            c.drawText(t(lang, "PARTY / ROUTE / PHONE", "पार्टी / मार्ग / फ़ोन"), colParty, y + 13f, boldPaint)
            boldPaint.textAlign = Paint.Align.RIGHT
            c.drawText(t(lang, "DUE (₹)", "बकाया (₹)"), colDueRight, y + 13f, boldPaint)
            boldPaint.textAlign = Paint.Align.LEFT
            c.drawText(t(lang, "OVERDUE", "अतिदेय"), colOverdue, y + 13f, boldPaint)
            boldPaint.textAlign = Paint.Align.RIGHT
            c.drawText(
                if (includeByaj) t(lang, "INTEREST (₹)", "ब्याज (₹)") else t(lang, "RATE", "दर"),
                colByajRight,
                y + 13f,
                boldPaint
            )
            c.drawText(t(lang, "TOTAL (₹)", "कुल (₹)"), colTotalRight, y + 13f, boldPaint)
            boldPaint.textAlign = Paint.Align.LEFT
            c.drawText(t(lang, "COLLECTED ₹", "वसूली ₹"), colCollectedLeft + 4f, y + 13f, boldPaint)
            return y + 20f
        }

        var y = drawHeader(canvas, isFirstPage = true)

        summaries.forEachIndexed { idx, summary ->
            val rowHeight = 32f
            if (y + rowHeight > pageHeight - 70f) {
                document.finishPage(page)
                pageNum += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas, isFirstPage = false)
            }

            if (idx % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, altRowPaint)
            }
            canvas.drawLine(margin, y + rowHeight, pageWidth - margin, y + rowHeight, borderPaint)

            canvas.drawText("${idx + 1}", colNo, y + 14f, regularPaint)
            canvas.drawText(summary.party.name.take(30), colParty, y + 13f, boldPaint)
            val subLine = listOfNotNull(
                summary.areaOrRoute.takeIf { it.isNotBlank() },
                summary.party.phone.takeIf { it.isNotBlank() },
                t(lang, "${summary.unpaidBills.size} bill(s)", "${summary.unpaidBills.size} बिल")
            ).joinToString(" · ").take(42)
            canvas.drawText(subLine, colParty, y + 25f, mutedPaint)

            regularPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(Formatters.formatInr(summary.totalReceivable, false), colDueRight, y + 15f, regularPaint)
            regularPaint.textAlign = Paint.Align.LEFT

            val overdueLabel = if (summary.maxOverdueDays > 0) {
                t(lang, "${summary.maxOverdueDays}d", "${summary.maxOverdueDays} दिन")
            } else {
                t(lang, "On time", "समय पर")
            }
            canvas.drawText(overdueLabel, colOverdue, y + 15f, if (summary.maxOverdueDays > 0) redBold else mutedPaint)
            canvas.drawText(t(lang, "Cr:${summary.creditDays}d", "उधार:${summary.creditDays} दि."), colOverdue, y + 25f, mutedPaint)

            val byajText = if (includeByaj) {
                Formatters.formatInr(summary.calculatedByaj, false)
            } else {
                "${Formatters.formatQty(summary.effectiveMonthlyRate)}${t(lang, "%/m", "%/माह")}"
            }
            regularPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(byajText, colByajRight, y + 15f, regularPaint)
            if (includeByaj) {
                mutedPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("@${Formatters.formatQty(summary.effectiveMonthlyRate)}%", colByajRight, y + 25f, mutedPaint)
                mutedPaint.textAlign = Paint.Align.LEFT
            }

            val totalVal = if (includeByaj) summary.totalWithByaj else summary.totalReceivable
            boldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(Formatters.formatInr(totalVal, false), colTotalRight, y + 15f, boldPaint)
            boldPaint.textAlign = Paint.Align.LEFT
            regularPaint.textAlign = Paint.Align.LEFT

            // Crisp write-in box for field collector to note "Collected ₹"
            canvas.drawRect(colCollectedLeft, y + 5f, colCollectedRight, y + rowHeight - 5f, boxPaint)

            y += rowHeight
        }

        // Totals & Collection Staff Sign-Off Footer
        if (y + 52f > pageHeight - 20f) {
            document.finishPage(page)
            pageNum += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = drawHeader(canvas, isFirstPage = false)
        }
        canvas.drawRect(margin, y, pageWidth - margin, y + 24f, subHeaderBgPaint)
        canvas.drawRect(margin, y, pageWidth - margin, y + 24f, borderPaint)
        canvas.drawText(t(lang, "TOTAL (${summaries.size} PARTIES)", "कुल (${summaries.size} पार्टियाँ)"), colParty, y + 15f, boldPaint)
        boldPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(Formatters.formatInr(kpis.totalReceivable, false), colDueRight, y + 15f, boldPaint)
        if (includeByaj) {
            canvas.drawText(Formatters.formatInr(kpis.calculatedByaj, false), colByajRight, y + 15f, boldPaint)
        }
        val grandTotal = if (includeByaj) kpis.totalReceivable + kpis.calculatedByaj else kpis.totalReceivable
        canvas.drawText(Formatters.formatInr(grandTotal, false), colTotalRight, y + 15f, boldPaint)
        boldPaint.textAlign = Paint.Align.LEFT
        canvas.drawRect(colCollectedLeft, y + 4f, colCollectedRight, y + 20f, boxPaint)

        y += 42f
        canvas.drawText(t(lang, "Collector Name: ________________________", "वसूलीकर्ता का नाम: ________________________"), margin, y, regularPaint)
        canvas.drawText(t(lang, "Cash/UPI Verified By: ________________________", "नकद/यूपीआई सत्यापितकर्ता: ________________________"), 320f, y, regularPaint)

        document.finishPage(page)
        val safeRoute = routeLabel.replace(Regex("[^A-Za-z0-9]+"), "_").take(20)
        val outFile = File(exportDir, "TakadaFardi_Byaj_${safeRoute}_${Formatters.todayIso()}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    fun buildTakadaWhatsAppReminderWithByaj(
        summary: PartyFardiSummary,
        settings: ShopSettings,
        includeByaj: Boolean
    ): String {
        val lang = settings.language
        val shopName = settings.shopName.ifBlank { t(lang, "Open Rokad", "ओपन रोकड़") }
        val partyLabel = summary.party.nickname.ifBlank { summary.party.name }
        val payable = if (includeByaj) summary.totalWithByaj else summary.totalReceivable
        val upiLink = Formatters.buildUpiPaymentUri(
            upiId = settings.shopUpiId,
            payeeName = shopName,
            amount = payable,
            note = "Takada ${summary.party.name.take(18)}"
        )
        return if (lang == AppLanguage.HI) {
            buildString {
                appendLine("नमस्ते $partyLabel जी,")
                appendLine("*$shopName* की ओर से भुगतान स्मरण पत्र (तकादा):")
                appendLine("मूल बकाया: ${Formatters.formatInr(summary.totalReceivable)}")
                if (summary.maxOverdueDays > 0) {
                    appendLine("अधिकतम अतिदेय: ${summary.maxOverdueDays} दिन (उधार अवधि: ${summary.creditDays} दिन)")
                }
                if (includeByaj && summary.calculatedByaj > 0.01) {
                    appendLine("ब्याज (${Formatters.formatQty(summary.effectiveMonthlyRate)}%/माह): ${Formatters.formatInr(summary.calculatedByaj)}")
                    appendLine("*कुल देय (ब्याज सहित): ${Formatters.formatInr(summary.totalWithByaj)}*")
                } else {
                    appendLine("*कुल देय राशि: ${Formatters.formatInr(summary.totalReceivable)}*")
                }
                if (upiLink.isNotBlank()) {
                    appendLine("यूपीआई से भुगतान करें (${settings.shopUpiId}):")
                    appendLine(upiLink)
                }
                append("धन्यवाद!")
            }
        } else {
            buildString {
                appendLine("Hello $partyLabel,")
                appendLine("Payment Reminder from *$shopName*:")
                appendLine("Principal Due: ${Formatters.formatInr(summary.totalReceivable)}")
                if (summary.maxOverdueDays > 0) {
                    appendLine("Max Overdue: ${summary.maxOverdueDays} days (Credit period: ${summary.creditDays}d)")
                }
                if (includeByaj && summary.calculatedByaj > 0.01) {
                    appendLine("Interest (@ ${Formatters.formatQty(summary.effectiveMonthlyRate)}%/mo): ${Formatters.formatInr(summary.calculatedByaj)}")
                    appendLine("*Total Payable (with Interest): ${Formatters.formatInr(summary.totalWithByaj)}*")
                } else {
                    appendLine("*Total Payable: ${Formatters.formatInr(summary.totalReceivable)}*")
                }
                if (upiLink.isNotBlank()) {
                    appendLine("Pay via UPI (${settings.shopUpiId}):")
                    appendLine(upiLink)
                }
                append("Thank you!")
            }
        }
    }

    fun buildTakadaFardiSummaryText(
        summaries: List<PartyFardiSummary>,
        kpis: TakadaFardiKpis,
        settings: ShopSettings,
        routeLabel: String,
        includeByaj: Boolean
    ): String {
        val lang = settings.language
        val shopName = settings.shopName.ifBlank { t(lang, "Open Rokad", "ओपन रोकड़") }
        val displayRoute = if (routeLabel == "All Routes" || routeLabel == "ALL") t(lang, "All Routes", "सभी मार्ग") else routeLabel
        return if (lang == AppLanguage.HI) {
            buildString {
                appendLine("*$shopName — तकादा फर्दी ($displayRoute)*")
                appendLine("दिनांक: ${Formatters.formatDisplayDate(Formatters.todayIso())} | सक्रिय पार्टियाँ: ${kpis.activeFardiParties}")
                appendLine("कुल बकाया: ${Formatters.formatInr(kpis.totalReceivable, false)} | अतिदेय: ${Formatters.formatInr(kpis.overdueAmount, false)}")
                if (includeByaj) {
                    appendLine("गणित ब्याज: ${Formatters.formatInr(kpis.calculatedByaj, false)} | कुल योग: ${Formatters.formatInr(kpis.totalReceivable + kpis.calculatedByaj, false)}")
                }
                appendLine("--------------------------------")
                summaries.forEachIndexed { idx, s ->
                    val overdueTag = if (s.maxOverdueDays > 0) "${s.maxOverdueDays} दिन अतिदेय" else "${s.creditDays} दिन के भीतर"
                    val byajPart = if (includeByaj && s.calculatedByaj > 0.01) " + ब्याज ${Formatters.formatInr(s.calculatedByaj, false)}" else ""
                    appendLine("${idx + 1}. ${s.party.name} (${s.areaOrRoute}) — ${Formatters.formatInr(s.totalReceivable, false)}$byajPart [$overdueTag]")
                }
            }
        } else {
            buildString {
                appendLine("*$shopName — Overdue Collection List ($displayRoute)*")
                appendLine("Date: ${Formatters.formatDisplayDate(Formatters.todayIso())} | Active Parties: ${kpis.activeFardiParties}")
                appendLine("Total Receivable: ${Formatters.formatInr(kpis.totalReceivable, false)} | Overdue: ${Formatters.formatInr(kpis.overdueAmount, false)}")
                if (includeByaj) {
                    appendLine("Calculated Interest: ${Formatters.formatInr(kpis.calculatedByaj, false)} | Grand: ${Formatters.formatInr(kpis.totalReceivable + kpis.calculatedByaj, false)}")
                }
                appendLine("--------------------------------")
                summaries.forEachIndexed { idx, s ->
                    val overdueTag = if (s.maxOverdueDays > 0) "${s.maxOverdueDays}d overdue" else "within ${s.creditDays}d"
                    val byajPart = if (includeByaj && s.calculatedByaj > 0.01) " + Interest ${Formatters.formatInr(s.calculatedByaj, false)}" else ""
                    appendLine("${idx + 1}. ${s.party.name} (${s.areaOrRoute}) — ${Formatters.formatInr(s.totalReceivable, false)}$byajPart [$overdueTag]")
                }
            }
        }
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

    /**
     * Generates a crisp A4 grid (3 columns x 8 rows = 24 labels per page) of real Code 128B
     * barcode stickers ready for standard Indian retail barcode sticker sheets.
     */
    suspend fun generateBarcodeStickersPdf(
        item: ItemEntity,
        shopName: String,
        copies: Int,
        showShopName: Boolean = true,
        showMrp: Boolean = true,
        showRate: Boolean = true,
        language: AppLanguage = AppLanguage.EN,
        isShoeBoxMode: Boolean = false,
        selectedSize: String? = null
    ): Uri = withContext(Dispatchers.IO) {
        val safeCopies = copies.coerceIn(1, 96)
        data class StickerSlot(val size: String, val barcode: String, val modules: BooleanArray)

        val defaultBarcode = item.barcode.trim().ifBlank {
            "RK${item.id.filter { it.isLetterOrDigit() }.take(8).uppercase()}"
        }
        val stickerSlots: List<StickerSlot> = if (isShoeBoxMode) {
            if (!selectedSize.isNullOrBlank()) {
                val code = FootwearUtils.shoeBoxBarcode(item.articleNo, item.barcode, item.id, selectedSize)
                val mods = Code128Encoder.encodeCode128B(code)
                List(safeCopies) { StickerSlot(selectedSize, code, mods) }
            } else {
                val stockMap = FootwearUtils.parseSizeStock(item.sizeStockJson)
                if (stockMap.isNotEmpty()) {
                    val expanded = mutableListOf<StickerSlot>()
                    stockMap.entries.sortedBy { it.key.toIntOrNull() ?: 99 }.forEach { (sz, qty) ->
                        if (qty > 0 && expanded.size < 96) {
                            val code = FootwearUtils.shoeBoxBarcode(item.articleNo, item.barcode, item.id, sz)
                            val mods = Code128Encoder.encodeCode128B(code)
                            val takeCount = qty.coerceAtMost(96 - expanded.size)
                            repeat(takeCount) { expanded += StickerSlot(sz, code, mods) }
                        }
                    }
                    if (expanded.isNotEmpty()) expanded
                    else {
                        val mods = Code128Encoder.encodeCode128B(defaultBarcode)
                        List(safeCopies) { StickerSlot("", defaultBarcode, mods) }
                    }
                } else {
                    val code = FootwearUtils.shoeBoxBarcode(item.articleNo, item.barcode, item.id, "")
                    val mods = Code128Encoder.encodeCode128B(code)
                    List(safeCopies) { StickerSlot("", code, mods) }
                }
            }
        } else {
            val mods = Code128Encoder.encodeCode128B(defaultBarcode)
            List(safeCopies) { StickerSlot("", defaultBarcode, mods) }
        }

        val totalLabels = stickerSlots.size
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val marginX = 24f
        val marginY = 26f
        val cols = 3
        val rows = 8
        val perPage = cols * rows
        val gapX = 10f
        val gapY = 10f
        val cellW = (pageWidth - marginX * 2 - gapX * (cols - 1)) / cols
        val cellH = (pageHeight - marginY * 2 - gapY * (rows - 1)) / rows

        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val barPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.FILL
        }
        val shopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 7.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B5E20")
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 7.2f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val unitLabel = localizedSystemText(item.secondaryUnit, language)
        val totalPages = (totalLabels + perPage - 1) / perPage
        var printed = 0
        for (p in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, p + 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            for (slot in 0 until perPage) {
                if (printed >= totalLabels) break
                val spec = stickerSlots[printed]
                val r = slot / cols
                val c = slot % cols
                val left = marginX + c * (cellW + gapX)
                val top = marginY + r * (cellH + gapY)
                val right = left + cellW
                val bottom = top + cellH
                val centerX = left + cellW / 2f

                canvas.drawRect(left, top, right, bottom, borderPaint)

                var cursorY = top + 10.5f
                if (showShopName) {
                    canvas.drawText(shopName.ifBlank { t(language, "OPEN ROKAD", "ओपन रोकड़") }.take(26), centerX, cursorY, shopPaint)
                    cursorY += 9f
                }

                if (isShoeBoxMode) {
                    val titleLine = listOfNotNull(
                        item.brand.takeIf { it.isNotBlank() },
                        item.articleNo.takeIf { it.isNotBlank() }?.let { t(language, "Art: $it", "आर्टिकल: $it") }
                    ).joinToString(" · ").ifBlank { item.name }
                    canvas.drawText(titleLine.take(28), centerX, cursorY, namePaint)
                    cursorY += 9f
                    val colorSize = listOfNotNull(
                        item.color.takeIf { it.isNotBlank() }?.let { localizedFootwearColor(it, language) },
                        spec.size.takeIf { it.isNotBlank() }?.let { t(language, "Size: $it", "साइज: $it") }
                    ).joinToString(" | ")
                    if (colorSize.isNotBlank()) {
                        canvas.drawText(colorSize.take(28), centerX, cursorY, metaPaint)
                        cursorY += 4f
                    }
                } else {
                    canvas.drawText(item.name.take(26), centerX, cursorY, namePaint)
                    cursorY += 5f
                }

                // Draw crisp Code128B bars
                val barcodeLeft = left + 10f
                val barcodeWidth = cellW - 20f
                val barcodeHeight = if (isShoeBoxMode) 26f else 32f
                val moduleW = barcodeWidth / spec.modules.size.coerceAtLeast(1)
                for (m in spec.modules.indices) {
                    if (spec.modules[m]) {
                        val bx = barcodeLeft + m * moduleW
                        canvas.drawRect(bx, cursorY, bx + moduleW + 0.15f, cursorY + barcodeHeight, barPaint)
                    }
                }
                cursorY += barcodeHeight + 8.5f
                canvas.drawText(spec.barcode, centerX, cursorY, codePaint)

                val priceLine = buildString {
                    if (showMrp && item.mrp > 0.0) {
                        append(t(language, "MRP ₹${Formatters.formatQty(item.mrp)}", "एमआरपी ₹${Formatters.formatQty(item.mrp)}"))
                    }
                    if (showRate) {
                        if (isNotEmpty()) append("  |  ")
                        append(t(language, "Rate ₹${Formatters.formatQty(item.saleRateSecondary)}/$unitLabel", "भाव ₹${Formatters.formatQty(item.saleRateSecondary)}/$unitLabel"))
                    }
                }
                if (priceLine.isNotBlank()) {
                    canvas.drawText(priceLine.take(30), centerX, bottom - 5.5f, pricePaint)
                }
                printed++
            }
            document.finishPage(page)
        }

        val safeName = item.name.filter { it.isLetterOrDigit() }.take(16).ifBlank { "Item" }
        val prefix = if (isShoeBoxMode) "ShoeBoxBarcodes" else "Barcodes"
        val outFile = File(exportDir, "${prefix}_${safeName}_${Formatters.todayIso()}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    suspend fun exportEwayBillJsonFile(invoiceNumber: String, jsonContent: String): Uri = withContext(Dispatchers.IO) {
        val safeInv = invoiceNumber.filter { it.isLetterOrDigit() || it == '-' }.ifBlank { "EWB" }
        writeFile("EWayBill_${safeInv}_${Formatters.todayIso()}.json", jsonContent)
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

    fun buildWhatsAppTextIntent(phone: String, message: String, chooserTitle: String = "Share via WhatsApp"): Intent {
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
                chooserTitle
            )
        }
    }

    fun buildSmsIntent(phone: String, message: String): Intent {
        val digits = phone.filter { it.isDigit() }
        return Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
            putExtra("sms_body", message)
        }
    }

    fun buildEmailIntent(subject: String, message: String, chooserTitle: String = "Send via Email"): Intent {
        return Intent.createChooser(
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, message)
            },
            chooserTitle
        )
    }
}
