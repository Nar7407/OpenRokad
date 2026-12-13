package com.example.data.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import com.example.data.local.ShopSettings
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.InvoiceLineEntity
import com.example.domain.util.Formatters
import com.example.ui.theme.localizedPaymentMode
import com.example.ui.theme.t
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class PairedPrinterInfo(
    val name: String,
    val address: String
)

@Singleton
class ThermalPrinterService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission")
    fun listPairedPrinters(): List<PairedPrinterInfo> {
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter ?: return emptyList()
        return runCatching {
            adapter.bondedDevices.map { device ->
                PairedPrinterInfo(
                    name = device.name ?: "Bluetooth Printer",
                    address = device.address
                )
            }.sortedBy { it.name }
        }.getOrDefault(emptyList())
    }

    fun formatReceiptPreviewText(
        invoice: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        settings: ShopSettings,
        widthMmOverride: Int? = null
    ): String {
        val effWidthMm = widthMmOverride ?: settings.printerWidthMm
        val width = if (effWidthMm == 80) 48 else 32
        val divider = "-".repeat(width)
        val sb = StringBuilder()

        fun center(text: String): String {
            val trimmed = text.take(width)
            val pad = ((width - trimmed.length) / 2).coerceAtLeast(0)
            return " ".repeat(pad) + trimmed
        }

        fun pairLine(left: String, right: String): String {
            val maxLeft = (width - right.length - 1).coerceAtLeast(1)
            val l = left.take(maxLeft)
            val spaces = (width - l.length - right.length).coerceAtLeast(1)
            return l + " ".repeat(spaces) + right
        }

        val lang = settings.language
        val docTitle = when (invoice.voucherType) {
            "PURCHASE" -> t(lang, "PURCHASE VOUCHER", "खरीद वाउचर")
            "ESTIMATE" -> t(lang, "ESTIMATE / QUOTATION", "अनुमान पर्ची")
            "CHALLAN" -> t(lang, "DELIVERY CHALLAN", "डिलीवरी चालान")
            "INVENTORY_ONLY" -> t(lang, "STOCK CHALLAN", "स्टॉक चालान")
            "VIKRAY_PARCHI" -> t(lang, "MANDI SALE SLIP", "विक्रय पर्ची")
            else -> t(lang, "TAX INVOICE", "टैक्स बिल")
        }

        sb.appendLine(center(settings.shopName.ifBlank { t(lang, "OPEN ROKAD", "ओपन रोकड़") }.uppercase()))
        if (settings.shopAddress.isNotBlank()) sb.appendLine(center(settings.shopAddress))
        if (settings.shopGstin.isNotBlank()) sb.appendLine(center(t(lang, "GSTIN: ${settings.shopGstin}", "जीएसटीआईएन: ${settings.shopGstin}")))
        sb.appendLine(center(docTitle))
        sb.appendLine(divider)
        sb.appendLine(pairLine(t(lang, "Bill: ${invoice.invoiceNumber}", "बिल: ${invoice.invoiceNumber}"), Formatters.formatDisplayDate(invoice.invoiceDate)))
        sb.appendLine(t(lang, "Party: ${invoice.partyName.take(width - 7)}", "पार्टी: ${invoice.partyName.take(width - 8)}"))
        sb.appendLine(divider)
        sb.appendLine(pairLine(t(lang, "ITEM / QTY", "माल / मात्रा"), t(lang, "AMT", "रकम")))
        sb.appendLine(divider)

        for (line in lines) {
            val prefix = if (line.isReturnLine) t(lang, "[RET] ", "[वापसी] ") else ""
            sb.appendLine((prefix + line.itemName).take(width))
            val sign = if (line.isReturnLine) "-" else ""
            val qtyStr = "$sign${Formatters.formatQty(kotlin.math.abs(line.computedQty))} ${line.unitName} x ${Formatters.formatQty(line.rate)}"
            sb.appendLine(pairLine("  $qtyStr", Formatters.formatInr(line.lineTotal, showDecimals = false)))
            val detail = line.markaRemarks.ifBlank {
                if (line.talpatiExpression.contains("+") || line.talpatiExpression.contains("*")) {
                    "[${line.talpatiExpression}] (${line.pieceCount} ${t(lang, "pcs", "नग")})"
                } else ""
            }
            if (detail.isNotBlank()) {
                sb.appendLine("  ${detail.take(width - 2)}")
            }
        }

        sb.appendLine(divider)
        sb.appendLine(pairLine(t(lang, "Subtotal", "उपयोग"), Formatters.formatInr(invoice.subtotal)))
        if (invoice.discountAmount > 0.0) {
            sb.appendLine(pairLine(t(lang, "Discount", "छूट"), "-${Formatters.formatInr(invoice.discountAmount)}"))
        }
        if (invoice.cgstTotal > 0.0 || invoice.sgstTotal > 0.0 || invoice.igstTotal > 0.0) {
            if (invoice.isInterstate) {
                sb.appendLine(pairLine(t(lang, "IGST", "आईजीएसटी"), Formatters.formatInr(invoice.igstTotal)))
            } else {
                sb.appendLine(pairLine(t(lang, "CGST", "सीजीएसटी"), Formatters.formatInr(invoice.cgstTotal)))
                sb.appendLine(pairLine(t(lang, "SGST", "एसजीएसटी"), Formatters.formatInr(invoice.sgstTotal)))
            }
        }
        val freightVal = if (invoice.freightAmount > 0.0) invoice.freightAmount else invoice.freightLabourCharge
        if (freightVal > 0.0) {
            sb.appendLine(pairLine(t(lang, "Freight", "भाड़ा"), Formatters.formatInr(freightVal)))
        }
        if (invoice.hamaliAmount > 0.0) {
            sb.appendLine(pairLine(t(lang, "Labour", "हमाली"), Formatters.formatInr(invoice.hamaliAmount)))
        }
        if (invoice.roundOff != 0.0) {
            sb.appendLine(pairLine(t(lang, "Round Off", "पूर्णांकन"), Formatters.formatInr(invoice.roundOff)))
        }
        sb.appendLine(divider)
        sb.appendLine(pairLine(t(lang, "GRAND TOTAL", "कुल योग"), Formatters.formatInr(invoice.grandTotal)))
        val modeLabel = localizedPaymentMode(invoice.paymentMode, lang)
        sb.appendLine(pairLine(t(lang, "Paid ($modeLabel)", "प्राप्त ($modeLabel)"), Formatters.formatInr(invoice.paidAmount)))
        val due = (invoice.grandTotal - invoice.paidAmount).coerceAtLeast(0.0)
        if (due > 0.0) {
            sb.appendLine(pairLine(t(lang, "Balance Due", "शेष बकाया"), Formatters.formatInr(due)))
        }
        if (invoice.cashReturnChange > 0.0) {
            sb.appendLine(pairLine(t(lang, "Change Returned", "वापस नकद"), Formatters.formatInr(invoice.cashReturnChange)))
        }
        sb.appendLine(divider)
        if (settings.shopUpiId.isNotBlank()) {
            sb.appendLine(center(t(lang, "UPI: ${settings.shopUpiId}", "यूपीआई: ${settings.shopUpiId}")))
        }
        sb.appendLine(center(t(lang, "Thank You! Visit Again", "धन्यवाद! पुनः पधारें")))
        return sb.toString()
    }

    fun buildEscPosBytes(receiptText: String): ByteArray {
        val out = ByteArrayOutputStream()
        // ESC @ (Initialize printer)
        out.write(byteArrayOf(0x1B, 0x40))
        // Normal ASCII/UTF-8 safe replacement for ₹ symbol on basic ESC/POS printers
        val safeText = receiptText.replace("₹", "Rs.")
        out.write(safeText.toByteArray(Charsets.US_ASCII))
        // Feed 4 lines + partial cut (GS V 1)
        out.write("\n\n\n\n".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x1D, 0x56, 0x01))
        return out.toByteArray()
    }

    @SuppressLint("MissingPermission")
    suspend fun printToBluetoothPrinter(
        macAddress: String,
        invoice: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        settings: ShopSettings,
        widthMmOverride: Int? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val lang = settings.language
            require(macAddress.isNotBlank()) {
                t(lang, "Please select a paired Bluetooth thermal printer first.", "कृपया पहले एक जुड़ा हुआ ब्लूटूथ थर्मल प्रिंटर चुनें।")
            }
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = btManager?.adapter ?: error(
                t(lang, "Bluetooth adapter not available on this device.", "इस डिवाइस पर ब्लूटूथ उपलब्ध नहीं है।")
            )
            val device = adapter.getRemoteDevice(macAddress)
            val bytes = buildEscPosBytes(formatReceiptPreviewText(invoice, lines, settings, widthMmOverride))

            device.createRfcommSocketToServiceRecord(sppUuid).use { socket ->
                socket.connect()
                socket.outputStream.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                }
            }
            t(lang, "Receipt sent to ${device.name ?: macAddress}", "रसीद ${device.name ?: macAddress} पर भेजी गई")
        }
    }
}
