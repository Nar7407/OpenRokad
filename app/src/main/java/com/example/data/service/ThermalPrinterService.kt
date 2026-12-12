package com.example.data.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import com.example.data.local.ShopSettings
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.InvoiceLineEntity
import com.example.domain.util.Formatters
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

        val docTitle = when (invoice.voucherType) {
            "PURCHASE" -> "PURCHASE VOUCHER"
            "ESTIMATE" -> "ESTIMATE / QUOTATION"
            "CHALLAN" -> "DELIVERY CHALLAN"
            "INVENTORY_ONLY" -> "STOCK CHALLAN"
            else -> "TAX INVOICE"
        }

        sb.appendLine(center(settings.shopName.ifBlank { "ROKAD KHATA" }.uppercase()))
        if (settings.shopAddress.isNotBlank()) sb.appendLine(center(settings.shopAddress))
        if (settings.shopGstin.isNotBlank()) sb.appendLine(center("GSTIN: ${settings.shopGstin}"))
        sb.appendLine(center(docTitle))
        sb.appendLine(divider)
        sb.appendLine(pairLine("Bill: ${invoice.invoiceNumber}", Formatters.formatDisplayDate(invoice.invoiceDate)))
        sb.appendLine("Party: ${invoice.partyName.take(width - 7)}")
        sb.appendLine(divider)
        sb.appendLine(pairLine("ITEM / QTY", "AMT"))
        sb.appendLine(divider)

        for (line in lines) {
            val prefix = if (line.isReturnLine) "[RET] " else ""
            sb.appendLine((prefix + line.itemName).take(width))
            val sign = if (line.isReturnLine) "-" else ""
            val qtyStr = "$sign${Formatters.formatQty(kotlin.math.abs(line.computedQty))} ${line.unitName} x ${Formatters.formatQty(line.rate)}"
            sb.appendLine(pairLine("  $qtyStr", Formatters.formatInr(line.lineTotal, showDecimals = false)))
            val detail = line.markaRemarks.ifBlank {
                if (line.talpatiExpression.contains("+") || line.talpatiExpression.contains("*")) {
                    "[${line.talpatiExpression}] (${line.pieceCount} pcs)"
                } else ""
            }
            if (detail.isNotBlank()) {
                sb.appendLine("  ${detail.take(width - 2)}")
            }
        }

        sb.appendLine(divider)
        sb.appendLine(pairLine("Subtotal", Formatters.formatInr(invoice.subtotal)))
        if (invoice.discountAmount > 0.0) {
            sb.appendLine(pairLine("Discount", "-${Formatters.formatInr(invoice.discountAmount)}"))
        }
        if (invoice.cgstTotal > 0.0 || invoice.sgstTotal > 0.0 || invoice.igstTotal > 0.0) {
            if (invoice.isInterstate) {
                sb.appendLine(pairLine("IGST", Formatters.formatInr(invoice.igstTotal)))
            } else {
                sb.appendLine(pairLine("CGST", Formatters.formatInr(invoice.cgstTotal)))
                sb.appendLine(pairLine("SGST", Formatters.formatInr(invoice.sgstTotal)))
            }
        }
        val freightVal = if (invoice.freightAmount > 0.0) invoice.freightAmount else invoice.freightLabourCharge
        if (freightVal > 0.0) {
            sb.appendLine(pairLine("Freight/Bhada", Formatters.formatInr(freightVal)))
        }
        if (invoice.hamaliAmount > 0.0) {
            sb.appendLine(pairLine("Hamali/Labour", Formatters.formatInr(invoice.hamaliAmount)))
        }
        if (invoice.roundOff != 0.0) {
            sb.appendLine(pairLine("Round Off", Formatters.formatInr(invoice.roundOff)))
        }
        sb.appendLine(divider)
        sb.appendLine(pairLine("GRAND TOTAL", Formatters.formatInr(invoice.grandTotal)))
        sb.appendLine(pairLine("Paid (${invoice.paymentMode})", Formatters.formatInr(invoice.paidAmount)))
        val due = (invoice.grandTotal - invoice.paidAmount).coerceAtLeast(0.0)
        if (due > 0.0) {
            sb.appendLine(pairLine("Balance Due", Formatters.formatInr(due)))
        }
        if (invoice.cashReturnChange > 0.0) {
            sb.appendLine(pairLine("Change Returned", Formatters.formatInr(invoice.cashReturnChange)))
        }
        sb.appendLine(divider)
        if (settings.shopUpiId.isNotBlank()) {
            sb.appendLine(center("UPI: ${settings.shopUpiId}"))
        }
        sb.appendLine(center("Dhanyavaad! Visit Again"))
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
            require(macAddress.isNotBlank()) { "Please select a paired Bluetooth thermal printer first." }
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = btManager?.adapter ?: error("Bluetooth adapter not available on this device.")
            val device = adapter.getRemoteDevice(macAddress)
            val bytes = buildEscPosBytes(formatReceiptPreviewText(invoice, lines, settings, widthMmOverride))

            device.createRfcommSocketToServiceRecord(sppUuid).use { socket ->
                socket.connect()
                socket.outputStream.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                }
            }
            "Receipt sent to ${device.name ?: macAddress}"
        }
    }
}
