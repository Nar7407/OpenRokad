package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ShopSettings
import com.example.data.local.entity.CompanyEntity
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.InvoiceLineEntity
import androidx.compose.material.icons.filled.ReceiptLong
import com.example.data.service.BillPrintFormat
import com.example.data.service.UpiQrGenerator
import com.example.domain.util.Formatters
import androidx.compose.material3.CircularProgressIndicator
import com.example.data.sync.SyncBadgeStatus
import com.example.data.sync.SyncStatusSnapshot
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalLanguage
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.MonoNumeralFontFamily
import com.example.ui.theme.TabularAmountStyle
import com.example.ui.theme.localizedPrintFormatLabel
import com.example.ui.theme.localizedSyncBadge
import com.example.ui.theme.localizedSystemText
import com.example.ui.theme.localizedVoucherType

/**
 * Compact 56.dp Deep Munim Navy (#0F172A) Top App Bar:
 * Shop name in crisp 15.5.sp SemiBold white, live interactive Sync status chip
 * (`Synced`, `Syncing`, `Offline • N pending`, or `Sign In`), and EN | हिं segmented pill.
 */
@Composable
fun RokadTopAppBar(
    shopName: String,
    syncStatus: SyncStatusSnapshot,
    companies: List<CompanyEntity> = emptyList(),
    activeCompanyId: String = "",
    onSwitchCompany: (CompanyEntity) -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit,
    onSyncBadgeClick: () -> Unit
) {
    val strings = LocalStrings.current
    val language = LocalLanguage.current
    val rokadColors = LocalRokadColors.current
    var showFirmMenu by remember { mutableStateOf(false) }

    val dotColor = when (syncStatus.status) {
        SyncBadgeStatus.LIVE_SYNCED -> rokadColors.syncGreen
        SyncBadgeStatus.SYNCING -> Color(0xFF38BDF8)
        SyncBadgeStatus.OFFLINE_QUEUED, SyncBadgeStatus.NEEDS_SHOP_SETUP -> Color(0xFFF59E0B)
        SyncBadgeStatus.LOCAL_OFFLINE, SyncBadgeStatus.NEEDS_SIGN_IN -> Color(0xFF94A3B8)
        SyncBadgeStatus.ERROR, SyncBadgeStatus.ACCESS_REVOKED -> Color(0xFFF87171)
    }

    val chipLabel = localizedSyncBadge(syncStatus.status, syncStatus.pendingCount, language)

    Surface(
        color = rokadColors.navyHeader,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(52.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { showFirmMenu = true }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .testTag("top_firm_switcher_button")
                ) {
                    Text(
                        text = shopName.ifBlank { strings.appTitle },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = strings.t("Switch Firm", "फर्म बदलें"),
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                DropdownMenu(
                    expanded = showFirmMenu,
                    onDismissRequest = { showFirmMenu = false },
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = strings.t("SWITCH FIRM / SHOP", "फर्म / दुकान बदलें"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                    HorizontalDivider(color = rokadColors.border)
                    companies.forEach { company ->
                        val isActive = company.id == activeCompanyId
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = company.name.ifBlank { strings.t("Unnamed Firm", "अनाम फर्म") },
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isActive) rokadColors.navyHeader else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${strings.t("FY", "वित्तीय वर्ष")} ${company.financialYear}${if (company.gstin.isNotBlank()) " · ${company.gstin}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isActive) Icons.Filled.Check else Icons.Filled.Store,
                                    contentDescription = null,
                                    tint = if (isActive) rokadColors.jama else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            onClick = {
                                showFirmMenu = false
                                if (!isActive) onSwitchCompany(company)
                            }
                        )
                    }
                    HorizontalDivider(color = rokadColors.border)
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = strings.t("Cloud Shops & Team Sync...", "क्लाउड दुकानें व टीम सिंक..."),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            showFirmMenu = false
                            onSyncBadgeClick()
                        }
                    )
                }
            }

            // Interactive Compact Sync Status Chip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(6.dp))
                    .clickable(onClick = onSyncBadgeClick)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("top_sync_status_button")
            ) {
                if (syncStatus.isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(10.dp),
                        strokeWidth = 1.6.dp,
                        color = Color(0xFF38BDF8)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                Text(
                    text = chipLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White,
                    maxLines = 1
                )
            }

            // Compact EN | हिं Segmented Pill Toggle
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
                    .padding(2.dp)
                    .testTag("toggle_language_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(AppLanguage.EN to "EN", AppLanguage.HI to "हिं").forEach { (lang, label) ->
                    val active = language == lang
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (active) Color.White else Color.Transparent)
                            .clickable { onSelectLanguage(lang) }
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp
                            ),
                            color = if (active) rokadColors.navyHeader else Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneratedBillReceiptSheet(
    invoice: InvoiceEntity,
    lines: List<InvoiceLineEntity>,
    settings: ShopSettings,
    receiptPreviewText: String,
    onDismiss: () -> Unit,
    onPrintThermal: () -> Unit,
    onPrintFormat: (BillPrintFormat) -> Unit,
    onConvertToGstBill: (() -> Unit)? = null,
    onCloneBill: (() -> Unit)? = null,
    onCopyPurchaseToSale: (() -> Unit)? = null,
    onGenerateEwayBill: (() -> Unit)? = null,
    canViewAuditInfo: Boolean = false,
    onShareWhatsApp: () -> Unit,
    onShareSms: () -> Unit,
    onShareEmail: () -> Unit,
    onSharePdf: () -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    val due = (invoice.grandTotal - invoice.paidAmount).coerceAtLeast(0.0)
    val qrAmount = if (due > 0.0) due else invoice.grandTotal
    val upiUri = remember(settings.shopUpiId, invoice.id, qrAmount) {
        Formatters.buildUpiPaymentUri(
            upiId = settings.shopUpiId,
            payeeName = settings.shopName,
            amount = qrAmount,
            note = "Bill ${invoice.invoiceNumber}"
        )
    }
    val qrBitmap = remember(upiUri) { UpiQrGenerator.generateQrBitmap(upiUri, 360) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onPrintThermal()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${localizedVoucherType(invoice.voucherType, strings.language)} ${invoice.invoiceNumber}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${localizedSystemText(invoice.partyName, strings.language)} • ${Formatters.formatDisplayDate(invoice.invoiceDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = Formatters.formatInr(invoice.grandTotal),
                    style = TabularAmountStyle.copy(fontSize = 18.sp),
                    color = rokadColors.jama
                )
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = rokadColors.rowAlt,
                border = BorderStroke(1.dp, rokadColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = receiptPreviewText,
                    fontFamily = MonoNumeralFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 14.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }

            if (qrBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, rokadColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = strings.t("UPI QR Code", "यूपीआई क्यूआर कोड"),
                            modifier = Modifier
                                .size(82.dp)
                                .border(1.dp, rokadColors.border, RoundedCornerShape(6.dp))
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(strings.t("UPI Payment QR", "यूपीआई भुगतान क्यूआर"), style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = settings.shopUpiId,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatInr(qrAmount),
                                style = TabularAmountStyle,
                                color = rokadColors.jama
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = rokadColors.border)

            if (canViewAuditInfo) {
                val auditParts = buildList {
                    if (invoice.createdAt > 0L) add("${strings.t("Created", "बनाया गया")} ${Formatters.formatTime(invoice.createdAt)}")
                    if (invoice.printedAt > 0L) add("${strings.t("Printed", "प्रिंट")} ${Formatters.formatTime(invoice.printedAt)}")
                    if (invoice.lastEditedAt > 0L && invoice.lastEditedAt != invoice.createdAt) {
                        add("${strings.t("Edited", "संशोधित")} ${Formatters.formatTime(invoice.lastEditedAt)}")
                    }
                    if (invoice.actorEmail.isNotBlank()) add("${strings.t("By", "द्वारा")} ${invoice.actorEmail.substringBefore("@")}")
                }
                if (auditParts.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = rokadColors.rowAlt,
                        border = BorderStroke(1.dp, rokadColors.border),
                        modifier = Modifier.fillMaxWidth().testTag("receipt_audit_info_badge")
                    ) {
                        Text(
                            text = "${strings.t("Audit", "ऑडिट")}: ${auditParts.joinToString(" · ")}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            val isConvertibleVoucher = invoice.voucherType in setOf("ESTIMATE", "CHALLAN", "SALE_ORDER", "PURCHASE_ORDER", "VIKRAY_PARCHI")
            if (isConvertibleVoucher && onConvertToGstBill != null) {
                val targetLabel = if (invoice.voucherType == "PURCHASE_ORDER") {
                    strings.t("GST Purchase Bill", "जीएसटी खरीद बिल")
                } else {
                    strings.t("GST Sale Bill", "जीएसटी बिक्री बिल")
                }
                Button(
                    onClick = onConvertToGstBill,
                    colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("convert_to_gst_bill_button")
                ) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${strings.t("Convert", "बदलें")} ${localizedVoucherType(invoice.voucherType, strings.language)} → $targetLabel",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Clone / Copy Purchase→Sale / E-Way Bill JSON (>= ₹50,000) Row
            val showEway = invoice.voucherType == "SALE" && invoice.grandTotal >= 50000.0 && onGenerateEwayBill != null
            if (onCloneBill != null || (invoice.voucherType == "PURCHASE" && onCopyPurchaseToSale != null) || showEway) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onCloneBill != null) {
                        OutlinedButton(
                            onClick = onCloneBill,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, rokadColors.border),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).height(38.dp).testTag("receipt_clone_bill_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.t("Clone Bill", "बिल कॉपी"), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                    if (invoice.voucherType == "PURCHASE" && onCopyPurchaseToSale != null) {
                        OutlinedButton(
                            onClick = onCopyPurchaseToSale,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, rokadColors.jama.copy(alpha = 0.5f)),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).height(38.dp).testTag("receipt_copy_purchase_to_sale_button")
                        ) {
                            Text(
                                strings.t("Copy → Sale", "बिक्री में कॉपी"),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = rokadColors.jama,
                                maxLines = 1
                            )
                        }
                    }
                    if (showEway) {
                        Button(
                            onClick = onGenerateEwayBill!!,
                            colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1.2f).height(38.dp).testTag("receipt_eway_bill_button")
                        ) {
                            Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.t("E-Way JSON", "ई-वे बिल"), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }

            // 4 Dedicated Print Sizes: A4, A5, 80mm Thermal, 58mm Mini Slip
            Text(
                text = strings.t("Print / Export Size", "प्रिंट / पीडीएफ आकार"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BillPrintFormat.entries.forEach { fmt ->
                    OutlinedButton(
                        onClick = { onPrintFormat(fmt) },
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, rokadColors.navyHeader.copy(alpha = 0.35f)),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("receipt_print_format_${fmt.fileTag}")
                    ) {
                        Text(
                            text = localizedPrintFormatLabel(fmt.fileTag, strings.language),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp
                            ),
                            color = rokadColors.navyHeader,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        } else {
                            onPrintThermal()
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("receipt_print_button")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(strings.printReceipt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Button(
                    onClick = onShareWhatsApp,
                    colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("receipt_whatsapp_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(strings.shareWhatsapp, maxLines = 1)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onSharePdf,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, rokadColors.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("receipt_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.t("A4 PDF", "ए4 पीडीएफ"))
                }
                OutlinedButton(
                    onClick = onShareSms,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, rokadColors.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                ) {
                    Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.t("SMS", "एसएमएस"))
                }
                OutlinedButton(
                    onClick = onShareEmail,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, rokadColors.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                ) {
                    Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.t("Email", "ईमेल"))
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
fun OverdueDaysPill(days: Int) {
    val rokadColors = LocalRokadColors.current
    val strings = LocalStrings.current
    if (days < 15) return
    val severe = days >= 60
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = if (severe) rokadColors.naamTint else rokadColors.amberTint,
        border = BorderStroke(1.dp, if (severe) rokadColors.naamBorder else rokadColors.amberBorder)
    ) {
        Text(
            text = strings.t("${days}d due", "$days दिन बकाया"),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = if (severe) rokadColors.naam else rokadColors.amber,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}
