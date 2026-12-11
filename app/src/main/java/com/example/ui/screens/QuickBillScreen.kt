package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.dao.HistoricalDealRate
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.ItemEntity
import com.example.data.local.entity.PartyEntity
import com.example.domain.model.EffectiveAccess
import com.example.domain.model.ShopRole
import com.example.domain.util.BillLineDraft
import com.example.domain.util.Formatters
import com.example.domain.util.TalpatiParser
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.DocumentScannerDialog
import com.example.ui.components.InlineNayaKhataSheet
import com.example.ui.components.InlineNayaMaalSheet
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularAmountStyle
import com.example.ui.theme.TabularHeroStyle
import com.example.ui.theme.TabularMicroStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.ui.viewmodel.QuickBillUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickBillScreen(
    billState: QuickBillUiState,
    parties: List<PartyEntity>,
    items: List<ItemEntity>,
    recentInvoices: List<InvoiceEntity>,
    partyLast3DealsByItem: Map<String, List<HistoricalDealRate>>,
    effectiveAccess: EffectiveAccess = EffectiveAccess(),
    onSetVoucherType: (String) -> Unit,
    onSelectParty: (PartyEntity?) -> Unit,
    onUpdateWalkIn: (String, String) -> Unit,
    onUpdateFlags: (isInterstate: Boolean, isTaxInclusive: Boolean, isRcm: Boolean) -> Unit,
    onAttachDocument: (String) -> Unit,
    onAddItem: (ItemEntity) -> Unit,
    onBarcodeScanned: (String) -> Unit,
    onUpdateTalpati: (String, String) -> Unit,
    onUpdateRate: (String, String) -> Unit,
    onToggleUnit: (String) -> Unit,
    onRemoveLine: (String) -> Unit,
    onUpdateFinancials: (discount: String, freight: String, paid: String, mode: String, tendered: String) -> Unit,
    onFillFullPaid: () -> Unit,
    onSaveBill: (shareWhatsApp: Boolean) -> Unit,
    onOpenRecentInvoice: (InvoiceEntity) -> Unit,
    onCreatePartyInline: (String, String, String, String, String, String, String, String, String, Double, Int, (PartyEntity) -> Unit) -> Unit,
    onCreateItemInline: (String, String, String, String, String, String, Double, Double, Double, Double, Double, Double, Double, String, Boolean) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var showDocScanner by remember { mutableStateOf(false) }
    var showItemPicker by remember { mutableStateOf(false) }
    var showPartyPicker by remember { mutableStateOf(false) }
    var showInlineNayaKhata by remember { mutableStateOf(false) }
    var showInlineNayaMaal by remember { mutableStateOf(false) }
    var inlineDraftName by remember { mutableStateOf("") }
    var activeLineId by remember { mutableStateOf<String?>(null) }

    val activeLine = remember(billState.lines, activeLineId) {
        billState.lines.firstOrNull { it.id == activeLineId } ?: billState.lines.lastOrNull()
    }
    val activeLineDeals = remember(activeLine, partyLast3DealsByItem) {
        activeLine?.let { partyLast3DealsByItem[it.itemId].orEmpty() }.orEmpty()
    }

    val totals = billState.totals

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Compact Voucher Mode Strip (Sale | Purchase | Inv. Only) + Party Chip + Scan Actions
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val availableModes = buildList {
                        add("SALE" to strings.saleMode)
                        if (effectiveAccess.canAccessPurchaseMode) {
                            add("PURCHASE" to strings.purchaseMode)
                        }
                        add("INVENTORY_ONLY" to strings.inventoryOnlyMode)
                    }
                    availableModes.forEach { (code, label) ->
                        val active = billState.voucherType == code
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) rokadColors.navyHeader else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onSetVoucherType(code) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("bill_mode_$code")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    // Inline Barcode Scan & Camera Document Scan Icons
                    IconButton(
                        onClick = { showBarcodeScanner = true },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("bill_scan_barcode_button")
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = strings.scanBarcode, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { showDocScanner = true },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (billState.attachmentUri.isNotBlank()) rokadColors.jamaTint else MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("bill_scan_doc_button")
                    ) {
                        Icon(
                            if (billState.attachmentUri.isNotBlank()) Icons.Filled.AttachFile else Icons.Filled.DocumentScanner,
                            contentDescription = strings.scanDocument,
                            tint = if (billState.attachmentUri.isNotBlank()) rokadColors.jama else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = rokadColors.border)

                // Top Party Selector Chip showing live pending balance (Due: ₹18,500) + Add Item CTA
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = rokadColors.rowAlt,
                        border = BorderStroke(1.dp, rokadColors.border),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showPartyPicker = true }
                            .testTag("bill_party_selector_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = billState.selectedParty?.name ?: billState.walkInName.ifBlank { strings.walkInCash },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            billState.selectedParty?.let { p ->
                                val isDue = p.currentBalance > 0.5
                                Text(
                                    text = if (isDue) "Due: ${Formatters.formatInr(p.currentBalance, false)}" else "Bal: ${Formatters.formatInr(p.currentBalance, false)}",
                                    style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                    color = if (isDue) rokadColors.naam else rokadColors.jama
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { showItemPicker = true },
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("bill_add_item_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(strings.addItem, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }

                // Tax Flags Strip (CGST/IGST | Tax Incl. | RCM)
                if (billState.voucherType != "INVENTORY_ONLY") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 10.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TaxTogglePill(
                            label = if (billState.isInterstate) "IGST" else "CGST+SGST",
                            active = billState.isInterstate,
                            onClick = { onUpdateFlags(!billState.isInterstate, billState.isTaxInclusive, billState.isRcm) }
                        )
                        TaxTogglePill(
                            label = if (billState.isTaxInclusive) "Tax: Inclusive" else "Tax: Exclusive",
                            active = billState.isTaxInclusive,
                            onClick = { onUpdateFlags(billState.isInterstate, !billState.isTaxInclusive, billState.isRcm) }
                        )
                        TaxTogglePill(
                            label = "RCM",
                            active = billState.isRcm,
                            onClick = { onUpdateFlags(billState.isInterstate, billState.isTaxInclusive, !billState.isRcm) }
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = rokadColors.border)
            }
        }

        // 2. Compact Tabular Item Grid + Financials + Recent Bills
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact Tabular Item Grid (Item | Qty/Talpati | Rate | Amt)
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, rokadColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ITEM", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.45f))
                            Text("QTY / TALPATI", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.25f))
                            Text("RATE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(0.75f))
                            Text("AMT", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(0.85f))
                            Spacer(Modifier.width(24.dp))
                        }
                        HorizontalDivider(color = rokadColors.border)

                        if (billState.lines.isEmpty()) {
                            Text(
                                text = "Tap + Item or scan barcode to add bill rows. Supports Talpati math (10+12.5+8) & Box/Pcs units.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        } else {
                            billState.lines.forEachIndexed { idx, line ->
                                CompactBillGridRow(
                                    line = line,
                                    isAlt = idx % 2 == 1,
                                    isFocusedLine = activeLine?.id == line.id,
                                    onFocusLine = { activeLineId = line.id },
                                    onTalpatiChange = {
                                        activeLineId = line.id
                                        onUpdateTalpati(line.id, it)
                                    },
                                    onRateChange = {
                                        activeLineId = line.id
                                        onUpdateRate(line.id, it)
                                    },
                                    onToggleUnit = {
                                        activeLineId = line.id
                                        onToggleUnit(line.id)
                                    },
                                    onRemove = { onRemoveLine(line.id) }
                                )
                                if (idx < billState.lines.lastIndex) HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                            }
                        }
                    }
                }
            }

            // Compact Charges, Tax Summary & Payment Collection Card
            if (billState.lines.isNotEmpty() && billState.voucherType != "INVENTORY_ONLY") {
                item {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, rokadColors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = if (effectiveAccess.canGiveBillDiscount) billState.billDiscountText else "",
                                    onValueChange = {
                                        if (effectiveAccess.canGiveBillDiscount) {
                                            onUpdateFinancials(it, billState.freightLabourText, billState.paidAmountText, billState.paymentMode, billState.cashTenderedText)
                                        }
                                    },
                                    enabled = effectiveAccess.canGiveBillDiscount,
                                    label = { Text(if (effectiveAccess.canGiveBillDiscount) strings.discount else "${strings.discount} (Locked)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = billState.freightLabourText,
                                    onValueChange = { onUpdateFinancials(billState.billDiscountText, it, billState.paidAmountText, billState.paymentMode, billState.cashTenderedText) },
                                    label = { Text(strings.freightLabour) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rokadColors.rowAlt, RoundedCornerShape(6.dp))
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Taxable: ${Formatters.formatInr(totals.subtotal, false)}", style = TabularSmallStyle)
                                val taxSummary = if (billState.isInterstate) {
                                    "IGST: ${Formatters.formatInr(totals.igstTotal, false)}"
                                } else {
                                    "CGST+SGST: ${Formatters.formatInr(totals.cgstTotal + totals.sgstTotal, false)}"
                                }
                                Text(taxSummary, style = TabularSmallStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = billState.paidAmountText,
                                    onValueChange = { onUpdateFinancials(billState.billDiscountText, billState.freightLabourText, it, billState.paymentMode, billState.cashTenderedText) },
                                    label = { Text(strings.paidNow) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("bill_paid_amount_input")
                                )
                                OutlinedTextField(
                                    value = billState.cashTenderedText,
                                    onValueChange = { onUpdateFinancials(billState.billDiscountText, billState.freightLabourText, billState.paidAmountText, billState.paymentMode, it) },
                                    label = { Text(strings.cashTendered) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = onFillFullPaid,
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier.height(50.dp)
                                ) {
                                    Text("Full")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("CASH", "UPI", "BANK").forEach { mode ->
                                        TaxTogglePill(
                                            label = mode,
                                            active = billState.paymentMode == mode,
                                            onClick = { onUpdateFinancials(billState.billDiscountText, billState.freightLabourText, billState.paidAmountText, mode, billState.cashTenderedText) }
                                        )
                                    }
                                }
                                if (totals.cashReturnChange > 0.0) {
                                    Text(
                                        text = "${strings.returnChange}: ${Formatters.formatInr(totals.cashReturnChange)}",
                                        style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                        color = rokadColors.jama
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Vouchers Dense List
            if (recentInvoices.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, rokadColors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                text = "RECENT VOUCHERS (${recentInvoices.size})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                            HorizontalDivider(color = rokadColors.border)
                            recentInvoices.take(8).forEachIndexed { idx, inv ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .background(if (idx % 2 == 1) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
                                        .clickable { onOpenRecentInvoice(inv) }
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${inv.invoiceNumber} · ${inv.partyName}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val actorTag = if (inv.actorEmail.isNotBlank()) " · ${ShopRole.fromWire(inv.actorRole).shortBadge}" else ""
                                        Text("${inv.voucherType} · ${Formatters.formatDisplayDate(inv.invoiceDate)}$actorTag", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        text = Formatters.formatInr(inv.grandTotal),
                                        style = TabularAmountStyle,
                                        color = if (inv.voucherType == "PURCHASE") rokadColors.naam else rokadColors.jama
                                    )
                                }
                                if (idx < recentInvoices.take(8).lastIndex) HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                            }
                        }
                    }
                }
            }
        }

        // 2b. Compact 28.dp Inline "Last 3 Deals" Strip above bottom bar / keyboard
        if (billState.selectedParty != null && activeLine != null && activeLineDeals.isNotEmpty()) {
            Surface(
                color = rokadColors.amberTint,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("last_3_deals_strip")
            ) {
                Column {
                    HorizontalDivider(thickness = 1.dp, color = rokadColors.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Last 3 (${activeLine.itemName.take(12)}):",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = rokadColors.amber,
                            maxLines = 1
                        )
                        activeLineDeals.forEachIndexed { idx, deal ->
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, rokadColors.amber.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clickable {
                                        onUpdateRate(activeLine.id, Formatters.formatQty(deal.rate))
                                    }
                                    .testTag("last_deal_chip_$idx")
                            ) {
                                Text(
                                    text = "₹${Formatters.formatQty(deal.rate)}/${deal.unitName} · ${Formatters.formatDisplayDate(deal.invoiceDate).take(6)}",
                                    style = TabularMicroStyle.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Sticky Bottom Total Bar with Save & Print + WhatsApp buttons
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(thickness = 1.dp, color = rokadColors.border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.grandTotal, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = Formatters.formatInr(totals.grandTotal),
                            style = TabularHeroStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Button(
                        onClick = { onSaveBill(false) },
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("save_quick_bill_button")
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(strings.saveAndPrint, maxLines = 1)
                    }
                    Button(
                        onClick = { onSaveBill(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("bill_whatsapp_save_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "WhatsApp", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            onDismiss = { showBarcodeScanner = false },
            onBarcodeDetected = onBarcodeScanned
        )
    }

    if (showDocScanner) {
        DocumentScannerDialog(
            onDismiss = { showDocScanner = false },
            onDocumentSaved = onAttachDocument
        )
    }

    if (showPartyPicker) {
        var pQuery by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showPartyPicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Select Party for ${billState.voucherType}", style = MaterialTheme.typography.titleLarge)
                    Button(
                        onClick = {
                            inlineDraftName = pQuery.trim()
                            showPartyPicker = false
                            showInlineNayaKhata = true
                        },
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp).testTag("quick_bill_inline_naya_khata_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Naya Khata", style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedTextField(
                    value = pQuery,
                    onValueChange = { pQuery = it },
                    placeholder = { Text(strings.searchPartyHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        onSelectParty(null)
                        showPartyPicker = false
                    },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.walkInCash)
                }
                val filteredParties = parties.filter {
                    pQuery.isBlank() || it.name.contains(pQuery, true) || it.nickname.contains(pQuery, true)
                }
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(filteredParties, key = { it.id }) { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable {
                                    onSelectParty(p)
                                    showPartyPicker = false
                                }
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${p.cityArea} · ${p.gstin.ifBlank { "Unregistered" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                Formatters.formatInr(p.currentBalance, false),
                                style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                color = if (p.currentBalance > 0) rokadColors.naam else rokadColors.jama
                            )
                        }
                        HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    if (showItemPicker) {
        var search by remember { mutableStateOf("") }
        val activeItems = remember(items, search) {
            items.filter { !it.isDeadStock }.filter {
                search.isBlank() || it.name.contains(search, true) || it.hindiName.contains(search, true) || it.barcode.contains(search, true)
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showItemPicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Select Item", style = MaterialTheme.typography.titleLarge)
                    Button(
                        onClick = {
                            inlineDraftName = search.trim()
                            showItemPicker = false
                            showInlineNayaMaal = true
                        },
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp).testTag("quick_bill_inline_naya_maal_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Naya Maal", style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search item, Hindi name, or barcode...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(activeItems, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clickable {
                                    onAddItem(item)
                                    showItemPicker = false
                                }
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Stock: ${Formatters.formatDoubleUnitStock(item)} · GST ${Formatters.formatQty(item.gstRatePercent)}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                "${Formatters.formatInr(item.saleRateSecondary, false)}/${item.secondaryUnit}",
                                style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    if (showInlineNayaKhata) {
        InlineNayaKhataSheet(
            initialName = inlineDraftName,
            onDismiss = { showInlineNayaKhata = false },
            onSave = { name, nick, phone, gstin, addr, city, state, dealer, type, openBal, days ->
                onCreatePartyInline(name, nick, phone, gstin, addr, city, state, dealer, type, openBal, days) { created ->
                    onSelectParty(created)
                }
                showInlineNayaKhata = false
            }
        )
    }

    if (showInlineNayaMaal) {
        InlineNayaMaalSheet(
            initialName = inlineDraftName,
            onDismiss = { showInlineNayaMaal = false },
            onSave = { n, hi, bar, hsn, pU, sU, fac, sP, sS, pS, gst, stk, low, gd, incl ->
                onCreateItemInline(n, hi, bar, hsn, pU, sU, fac, sP, sS, pS, gst, stk, low, gd, incl)
                showInlineNayaMaal = false
            }
        )
    }
}

@Composable
private fun CompactBillGridRow(
    line: BillLineDraft,
    isAlt: Boolean,
    isFocusedLine: Boolean,
    onFocusLine: () -> Unit,
    onTalpatiChange: (String) -> Unit,
    onRateChange: (String) -> Unit,
    onToggleUnit: () -> Unit,
    onRemove: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    var rateText by remember(line.id, line.isPrimaryUnit, line.rate) { mutableStateOf(Formatters.formatQty(line.rate)) }
    val parsed = remember(line.talpatiExpression) { TalpatiParser.parse(line.talpatiExpression) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    isFocusedLine -> Color(0xFFF0F9FF)
                    isAlt -> rokadColors.rowAlt
                    else -> MaterialTheme.colorScheme.surface
                }
            )
            .clickable(onClick = onFocusLine)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Item + unit switch
        Column(modifier = Modifier.weight(1.45f).padding(end = 4.dp)) {
            Text(line.itemName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(0.5.dp, rokadColors.border),
                    modifier = Modifier.clickable(onClick = onToggleUnit)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(10.dp))
                        Spacer(Modifier.width(2.dp))
                        Text(line.activeUnitName, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp))
                    }
                }
                line.lastBilledRateForParty?.let { last ->
                    Text("Last ₹${Formatters.formatQty(last)}", style = TabularMicroStyle, color = rokadColors.amber)
                }
            }
        }

        // Inline Talpati Expression
        Column(modifier = Modifier.weight(1.25f).padding(end = 4.dp)) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, rokadColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                BasicTextField(
                    value = line.talpatiExpression,
                    onValueChange = onTalpatiChange,
                    singleLine = true,
                    textStyle = TabularSmallStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                        .testTag("talpati_input_${line.itemId}")
                )
            }
            if (parsed.isValid) {
                Text(
                    text = "${parsed.pieceCount}p = ${Formatters.formatQty(parsed.totalQty)}",
                    style = TabularMicroStyle,
                    color = rokadColors.jama
                )
            }
        }

        // Inline Rate
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.weight(0.75f).padding(end = 4.dp)
        ) {
            BasicTextField(
                value = rateText,
                onValueChange = {
                    rateText = it
                    onRateChange(it)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TabularSmallStyle.copy(textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 5.dp)
            )
        }

        // Line Amount
        Text(
            text = Formatters.formatInr(line.lineTotal, showDecimals = false),
            style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.85f)
        )

        IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Remove row", tint = rokadColors.naam, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun TaxTogglePill(label: String, active: Boolean, onClick: () -> Unit) {
    val rokadColors = LocalRokadColors.current
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = if (active) rokadColors.navyHeader else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (active) rokadColors.navyHeader else rokadColors.border),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
