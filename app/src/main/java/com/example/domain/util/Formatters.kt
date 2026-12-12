package com.example.domain.util

import android.net.Uri
import com.example.data.local.entity.ItemEntity
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.floor

object Formatters {
    private val isoDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val displayDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    private val timeFormat = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
    private val fullDateTimeFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)

    fun todayIso(): String = synchronized(isoDateFormat) { isoDateFormat.format(Date()) }

    fun shiftIsoDate(isoDate: String, daysDelta: Int): String = synchronized(isoDateFormat) {
        val parsed = runCatching { isoDateFormat.parse(isoDate) }.getOrNull() ?: Date()
        val cal = Calendar.getInstance().apply {
            time = parsed
            add(Calendar.DAY_OF_YEAR, daysDelta)
        }
        isoDateFormat.format(cal.time)
    }

    fun formatDisplayDate(isoDate: String): String = synchronized(isoDateFormat) {
        val parsed = runCatching { isoDateFormat.parse(isoDate) }.getOrNull() ?: return isoDate
        synchronized(displayDateFormat) { displayDateFormat.format(parsed) }
    }

    fun epochToIso(timestamp: Long): String = synchronized(isoDateFormat) {
        isoDateFormat.format(Date(timestamp))
    }

    fun daysBetweenIso(fromIso: String, toIso: String): Int = synchronized(isoDateFormat) {
        val start = runCatching { isoDateFormat.parse(fromIso) }.getOrNull() ?: return 0
        val end = runCatching { isoDateFormat.parse(toIso) }.getOrNull() ?: return 0
        val diffMs = end.time - start.time
        TimeUnit.MILLISECONDS.toDays(diffMs).toInt()
    }

    fun formatTime(timestamp: Long): String = synchronized(timeFormat) {
        timeFormat.format(Date(timestamp))
    }

    fun formatDateTime(timestamp: Long): String = synchronized(fullDateTimeFormat) {
        fullDateTimeFormat.format(Date(timestamp))
    }

    /** Formats Rupee values using Indian grouping (1,24,500.00) */
    fun formatInr(amount: Double, showDecimals: Boolean = true): String {
        val isNegative = amount < -0.004
        val absVal = abs(amount)
        val whole = floor(absVal).toLong()
        val frac = ((absVal - whole) * 100.0 + 0.5).toInt()
        val adjustedWhole = if (frac >= 100) whole + 1 else whole
        val adjustedFrac = if (frac >= 100) 0 else frac

        val wholeStr = adjustedWhole.toString()
        val grouped = if (wholeStr.length <= 3) {
            wholeStr
        } else {
            val last3 = wholeStr.takeLast(3)
            val rest = wholeStr.dropLast(3)
            val restGrouped = rest.reversed().chunked(2).joinToString(",").reversed()
            "$restGrouped,$last3"
        }

        val prefix = if (isNegative) "-₹" else "₹"
        return if (showDecimals && adjustedFrac > 0) {
            "$prefix$grouped.${adjustedFrac.toString().padStart(2, '0')}"
        } else if (showDecimals) {
            "$prefix$grouped.00"
        } else {
            "$prefix$grouped"
        }
    }

    fun formatQty(qty: Double): String {
        val df = DecimalFormat("0.##")
        return df.format(qty)
    }

    fun formatDoubleUnitStock(item: ItemEntity): String {
        val factor = item.conversionFactor.coerceAtLeast(1.0)
        if (factor <= 1.0 || item.primaryUnit.equals(item.secondaryUnit, ignoreCase = true)) {
            return "${formatQty(item.stockInSecondaryUnits)} ${item.secondaryUnit}"
        }
        val boxes = floor(item.stockInSecondaryUnits / factor).toLong()
        val loose = round2(item.stockInSecondaryUnits - (boxes * factor))
        return if (loose > 0.001) {
            "$boxes ${item.primaryUnit} + ${formatQty(loose)} ${item.secondaryUnit}"
        } else {
            "$boxes ${item.primaryUnit}"
        }
    }

    fun overdueDays(lastTransactionAt: Long, balance: Double): Int {
        if (balance <= 1.0) return 0
        val diff = System.currentTimeMillis() - lastTransactionAt
        return TimeUnit.MILLISECONDS.toDays(diff).toInt().coerceAtLeast(0)
    }

    /** Generates standard NPCI UPI intent link for QR codes and WhatsApp sharing */
    fun buildUpiPaymentUri(
        upiId: String,
        payeeName: String,
        amount: Double,
        note: String
    ): String {
        val cleanUpi = upiId.trim()
        if (cleanUpi.isEmpty()) return ""
        val builder = Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", cleanUpi)
            .appendQueryParameter("pn", payeeName.ifBlank { "Rokad Shop" })
            .appendQueryParameter("cu", "INR")
            .appendQueryParameter("tn", note.take(40))
        if (amount > 0.0) {
            builder.appendQueryParameter("am", "%.2f".format(Locale.US, amount))
        }
        return builder.build().toString()
    }
}
