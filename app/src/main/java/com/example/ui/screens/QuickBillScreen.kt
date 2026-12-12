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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.dao.HistoricalDealRate
import com.example.data.local.entity.HoldBillCartEntity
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
    holdCarts: List<HoldBillCartEntity>,
    activeHoldSlot: Int,
    parties: List<PartyEntity>,
    items: List<ItemEntity>,
    recentInvoices: List<InvoiceEntity>,
    partyLast3DealsByItem: Map<String, List<HistoricalDealRate>>,
    itemLast5PurchaseRates: Map<String, List<HistoricalDealRate>> = emptyMap(),
    godowns: List<String> = listOf("Main Shop"),
    effectiveAccess: EffectiveAccess = EffectiveAccess(),
    onSelectHoldSlot: (Int) -> Unit,
    onAddHoldSlot: () -> Unit,
    onCloseHoldSlot: (Int) -> Unit,
    onSetVoucherType: (String) -> Unit,
    onSelectGodown: (String) -> Unit = {},
    onToggleFastBillingMode: (Boolean) -> Unit = {},
    onQuickBarcodeSubmit: (String) -> Unit = {},
    onSelectParty: (PartyEntity?) -> Unit,
    onUpdateWalkIn: (String, String) -> Unit,
    onUpdateFlags: (isInterstate: Boolean, isTaxInclusive: Boolean, isRcm: Boolean) -> Unit,
    onAttachDocument: (String) -> Unit,
    onAddItem: (ItemEntity) -> Unit,
    onBarcodeScanned: (String) -> Unit,
    onUpdateTalpati: (String, String) -> Unit,
    onUpdateRate: (String, String) -> Unit,
    onToggleUnit: (String) -> Unit,
    onToggleLineReturn: (String) -> Unit,
    onToggleLineTaxInclusive: (String) -> Unit = {},
    onUpdateLineCascadeDiscount: (String, String) -> Unit = { _, _ -> },
    onUpdateLineSerials: (String, String) -> Unit = { _, _ -> },
    onUpdateLineMarka: (String, String) -> Unit,
    onRemoveLine: (String) -> Unit,
    onUpdateFinancials: (discount: String, freight: String, hamali: String, paid: String, mode: String, tendered: String) -> Unit,
    onUpdateMandiCharges: (mandiTax: String, brokerage: String) -> Unit = { _, _ -> },
    onFillFullPaid: () -> Unit,
    onSaveBill: (shareWhatsApp: Boolean) -> Unit,
    onOpenRecentInvoice: (InvoiceEntity) -> Unit,
    onConvertRecentToGstBill: (InvoiceEntity) -> Unit,
    onCreatePartyInline: (String, String, String, String, String, String, String, String, String, Double, Int, Double, (PartyEntity) -> Unit) -> Unit,
    onCreateItemInline: (String, String, String, String, String, String, Double, Double, Double, Double, Double, Double, Double, String, Boolean, Double, Double, Boolean, Boolean, Boolean, Double, Double) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var showDocScanner by remember { mutableStateOf(false) }
    var showItemPicker by remember { mutableStateOf(false) }
    var showPartyPicker by remember { mutableStateOf(false) }
    var showInlineNayaKhata by remember { mutableStateOf(false) }
    var showInlineNayaMaal by remember { mutableStateOf(false) }
    var showGodownMenu by remember { mutableStateOf(false) }
    var quickScanQuery by remember { mutableStateOf("") }
    var inlineDraftName by remember { mutableStateOf("") }
    var activeLineId by remember { mutableStateOf<String?>(null) }
    var recentCursorIdx by remember(recentInvoices.size) { mutableStateOf(0) }

    val activeLine = remember(billState.lines, activeLineId) {
        billState.lines.firstOrNull { it.id == activeLineId } ?: billState.lines.lastOrNull()
    }
    val activeCatalogItem = remember(activeLine, items) {
        activeLine?.let { line -> items.firstOrNull { it.id == line.itemId } }
    }
    val activeLineDeals = remember(activeLine, partyLast3DealsByItem) {
        activeLine?.let { partyLast3DealsByItem[it.itemId].orEmpty() }.orEmpty()
    }
    val activeLinePurchaseDeals = remember(activeLine, itemLast5PurchaseRates) {
        activeLine?.let { itemLast5PurchaseRates[it.itemId].orEmpty() }.orEmpty()
    }

    val totals = billState.totals

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown && keyEvent.isAltPressed && recentInvoices.isNotEmpty()) {
                    when (keyEvent.key) {
                        Key.DirectionLeft -> {
                            val nextIdx = (recentCursorIdx + 1).coerceAtMost(recentInvoices.lastIndex)
                            recentCursorIdx = nextIdx
                            onOpenRecentInvoice(recentInvoices[nextIdx])
                            true
                        }
                        Key.DirectionRight -> {
                            val prevIdx = (recentCursorIdx - 1).coerceAtLeast(0)
                            recentCursorIdx = prevIdx
                            onOpenRecentInvoice(recentInvoices[prevIdx])
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 0. Up to 5 Persistent Hold-Bill Draft Cart Tabs (Fast Counter POS)
        Surface(
            color = rokadColors.rowAlt,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                val slotsToShow = remember(holdCarts, activeHoldSlot) {
                    val existingSlots = holdCarts.map { it.slotIndex }.toMutableSet()
                    existingSlots.add(activeHoldSlot)
                    existingSlots.sorted().take(5)
                }
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("hold_bill_tabs_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(slotsToShow, key = { it }) { slot ->
                        val cart = holdCarts.firstOrNull { it.slotIndex == slot }
                        val isActive = slot == activeHoldSlot
                        val label = when {
                            isActive -> billState.selectedParty?.name?.take(10)
                                ?: "Bill $slot"
                            cart != null && cart.label.isNotBlank() -> cart.label.take(12)
                            else -> "Bill $slot"
                        }
                        val countBadge = if (isActive) billState.lines.size else (cart?.itemCount ?: 0)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isActive) rokadColors.navyHeader else Color.White,
                            border = BorderStroke(1.dp, if (isActive) rokadColors.navyHeader else rokadColors.border),
                            modifier = Modifier
                                .clickable { onSelectHoldSlot(slot) }
                                .testTag("hold_bill_tab_$slot")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (countBadge > 0) "$label ($countBadge)" else label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isActive) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                if (slotsToShow.size > 1) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Close draft $slot",
                                        tint = if (isActive) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(13.dp)
                                            .clickable { onCloseHoldSlot(slot) }
                                    )
                                }
                            }
                        }
                    }
                    if (slotsToShow.size < 5) {
                        item(key = "add_hold_slot") {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, rokadColors.jama.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .clickable(onClick = onAddHoldSlot)
                                    .testTag("add_hold_bill_slot_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Hold new bill", tint = rokadColors.jama, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = "Hold",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = rokadColors.jama
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = rokadColors.border)
            }
        }

        // 1. Compact Voucher Mode Strip (Sale | Estimate | Challan | Purchase | Stock) + Scan Actions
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
                        add("VIKRAY_PARCHI" to "Vikray Parchi")
                        add("ESTIMATE" to "Estimate")
                        add("CHALLAN" to "Challan")
                        add("SALE_ORDER" to "Sale Order")
                        if (effectiveAccess.canAccessPurchaseMode) {
                            add("PURCHASE" to strings.purchaseMode)
                            add("PURCHASE_ORDER" to "Pur Order")
                        }
                        add("INVENTORY_ONLY" to "Stock")
                    }
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(availableModes, key = { it.first }) { (code, label) ->
                            val active = billState.voucherType == code
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (active) rokadColors.navyHeader else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { onSetVoucherType(code) }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                    .testTag("bill_mode_$code")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp
                                    ),
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Inline Barcode Scan & Camera Document Scan Icons
                    IconButton(
                        onClick = { showBarcodeScanner = true },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("bill_scan_barcode_button")
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = strings.scanBarcode, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { showDocScanner = true },
                        modifier = Modifier
                            .size(34.dp)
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

                // Top Party Selector Chip showing live pending balance + Add Item CTA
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

                // Rapid Counter POS Strip: 1-Enter Fast Mode + Godown Picker + Barcode/SKU Instant Entry
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (billState.isFastBillingMode) rokadColors.jamaTint else rokadColors.rowAlt,
                        border = BorderStroke(
                            1.dp,
                            if (billState.isFastBillingMode) rokadColors.jama else rokadColors.border
                        ),
                        modifier = Modifier
                            .clickable { onToggleFastBillingMode(!billState.isFastBillingMode) }
                            .testTag("fast_billing_toggle_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Filled.Bolt,
                                contentDescription = "1-Enter Fast Billing",
                                tint = if (billState.isFastBillingMode) rokadColors.jama else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "1-Enter",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.5.sp),
                                color = if (billState.isFastBillingMode) rokadColors.jama else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Box {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = rokadColors.rowAlt,
                            border = BorderStroke(1.dp, rokadColors.border),
                            modifier = Modifier
                                .clickable { showGodownMenu = true }
                                .testTag("bill_godown_selector")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Warehouse,
                                    contentDescription = "Select Godown",
                                    tint = rokadColors.navyHeader,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = billState.selectedGodown.take(12),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Icon(
                                    Icons.Filled.ArrowDropDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showGodownMenu,
                            onDismissRequest = { showGodownMenu = false },
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            godowns.forEach { g ->
                                DropdownMenuItem(
                                    text = { Text(g, style = MaterialTheme.typography.bodySmall) },
                                    onClick = {
                                        onSelectGodown(g)
                                        showGodownMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, rokadColors.border),
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                value = quickScanQuery,
                                onValueChange = { quickScanQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.labelMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.5.sp
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (quickScanQuery.isNotBlank()) {
                                            onQuickBarcodeSubmit(quickScanQuery.trim())
                                            quickScanQuery = ""
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_barcode_sku_input"),
                                decorationBox = { inner ->
                                    if (quickScanQuery.isEmpty()) {
                                        Text(
                                            text = "Barcode / Item + Enter...",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    inner()
                                }
                            )
                            if (quickScanQuery.isNotBlank()) {
                                Text(
                                    text = "Add",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = rokadColors.jama,
                                    modifier = Modifier
                                        .clickable {
                                            onQuickBarcodeSubmit(quickScanQuery.trim())
                                            quickScanQuery = ""
                                        }
                                        .padding(start = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Inline Party Credit Limit Warning Strip
                billState.selectedParty?.let { p ->
                    val overdueDays = Formatters.overdueDays(p.lastTransactionAt, p.currentBalance)
                    val newCreditDelta = (totals.grandTotal - billState.paidAmount).coerceAtLeast(0.0)
                    val projectedDue = p.currentBalance + (if (billState.voucherType == "SALE") newCreditDelta else 0.0)
                    val isCreditAlert = p.currentBalance > 0.5 && overdueDays > p.creditDaysLimit
                    if (isCreditAlert || (p.currentBalance > 0.5 && billState.voucherType == "SALE")) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, bottom = 5.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isCreditAlert) rokadColors.naamTint else rokadColors.amberTint)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("party_credit_warning_strip"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isCreditAlert) {
                                    "Credit Alert: Overdue ${overdueDays}d (Limit ${p.creditDaysLimit}d)"
                                } else {
                                    "Credit Term: ${p.creditDaysLimit}d • Current Due ${Formatters.formatInr(p.currentBalance, false)}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isCreditAlert) rokadColors.naam else rokadColors.amber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (newCreditDelta > 0.5 && billState.voucherType == "SALE") {
                                Text(
                                    text = "After Bill: ${Formatters.formatInr(projectedDue, false)}",
                                    style = TabularMicroStyle.copy(fontWeight = FontWeight.Bold),
                                    color = if (isCreditAlert) rokadColors.naam else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Tax Flags Strip (CGST/IGST | Tax Incl. | RCM)
                if (billState.voucherType == "SALE" || billState.voucherType == "PURCHASE") {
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
                                text = "Tap + Item or scan barcode. Supports Talpati math (49.5+48.5+50.0 or 5*48.5), Return toggle, and Bag/Kg units.",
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
                                    onToggleReturn = {
                                        activeLineId = line.id
                                        onToggleLineReturn(line.id)
                                    },
                                    onToggleTaxInclusive = {
                                        activeLineId = line.id
                                        onToggleLineTaxInclusive(line.id)
                                    },
                                    onCascadeDiscountChange = {
                                        activeLineId = line.id
                                        onUpdateLineCascadeDiscount(line.id, it)
                                    },
                                    onSerialsChange = {
                                        activeLineId = line.id
                                        onUpdateLineSerials(line.id, it)
                                    },
                                    onMarkaChange = {
                                        activeLineId = line.id
                                        onUpdateLineMarka(line.id, it)
                                    },
                                    onRemove = { onRemoveLine(line.id) }
                                )
                                if (idx < billState.lines.lastIndex) HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                            }
                        }
                    }
                }
            }

            // Compact Bill-Level Add/Less Charges, Tax Summary & Cash Return Calculator Card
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
                            // Add / Less Charges Row: Discount (-) | Freight/Bhada (+) | Hamali/Labour (+)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = if (effectiveAccess.canGiveBillDiscount) billState.billDiscountText else "",
                                    onValueChange = {
                                        if (effectiveAccess.canGiveBillDiscount) {
                                            onUpdateFinancials(it, billState.freightText, billState.hamaliText, billState.paidAmountText, billState.paymentMode, billState.cashTenderedText)
                                        }
                                    },
                                    enabled = effectiveAccess.canGiveBillDiscount,
                                    label = { Text(if (effectiveAccess.canGiveBillDiscount) "Discount (-)" else "Disc (Lock)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = billState.freightText,
                                    onValueChange = { onUpdateFinancials(billState.billDiscountText, it, billState.hamaliText, billState.paidAmountText, billState.paymentMode, billState.cashTenderedText) },
                                    label = { Text("Freight (+)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("bill_freight_input")
                                )
                                OutlinedTextField(
                                    value = billState.hamaliText,
                                    onValueChange = { onUpdateFinancials(billState.billDiscountText, billState.freightText, it, billState.paidAmountText, billState.paymentMode, billState.cashTenderedText) },
                                    label = { Text("Hamali (+)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("bill_hamali_input")
                                )
                            }

                            // Mandi & Brokerage Row: Mandi Tax (+) | Brokerage/Dalali (+) | Transport Wt
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = billState.mandiTaxText,
                                    onValueChange = { onUpdateMandiCharges(it, billState.brokerageText) },
                                    label = { Text("Mandi Tax (+)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("bill_mandi_tax_input")
                                )
                                OutlinedTextField(
                                    value = billState.brokerageText,
                                    onValueChange = { onUpdateMandiCharges(billState.mandiTaxText, it) },
                                    label = { Text("Brokerage (+)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("bill_brokerage_input")
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rokadColors.rowAlt, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Taxable: ${Formatters.formatInr(totals.subtotal, false)}", style = TabularSmallStyle)
                                val taxSummary = when {
                                    billState.voucherType in setOf("ESTIMATE", "CHALLAN", "SALE_ORDER", "PURCHASE_ORDER", "VIKRAY_PARCHI") ->
                                        "${billState.voucherType.replace("_", " ")} (No GST)"
                                    billState.isInterstate -> "IGST: ${Formatters.formatInr(totals.igstTotal, false)}"
                                    else -> "GST: ${Formatters.formatInr(totals.cgstTotal + totals.sgstTotal, false)}"
                                }
                                Text(taxSummary, style = TabularSmallStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (totals.totalTransportWeight > 0.0) {
                                    Text(
                                        text = "Wt: ${Formatters.formatQty(totals.totalTransportWeight)}",
                                        style = TabularMicroStyle.copy(fontWeight = FontWeight.SemiBold),
                                        color = rokadColors.navyHeader
                                    )
                                } else if (totals.roundOff != 0.0) {
                                    Text(
                                        text = "R/O: ${if (totals.roundOff > 0) "+" else ""}${"%.2f".format(totals.roundOff)}",
                                        style = TabularMicroStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (billState.voucherType == "SALE" || billState.voucherType == "PURCHASE") {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = billState.paidAmountText,
                                        onValueChange = { onUpdateFinancials(billState.billDiscountText, billState.freightText, billState.hamaliText, it, billState.paymentMode, billState.cashTenderedText) },
                                        label = { Text(strings.paidNow) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("bill_paid_amount_input")
                                    )
                                    if (billState.paymentMode == "CASH") {
                                        OutlinedTextField(
                                            value = billState.cashTenderedText,
                                            onValueChange = { onUpdateFinancials(billState.billDiscountText, billState.freightText, billState.hamaliText, billState.paidAmountText, billState.paymentMode, it) },
                                            label = { Text("Cash Recvd") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("bill_cash_tendered_input")
                                        )
                                    }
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
                                                onClick = { onUpdateFinancials(billState.billDiscountText, billState.freightText, billState.hamaliText, billState.paidAmountText, mode, billState.cashTenderedText) }
                                            )
                                        }
                                    }
                                    if (billState.paymentMode == "CASH" && totals.cashReturnChange > 0.0) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = rokadColors.jamaTint,
                                            border = BorderStroke(1.dp, rokadColors.jama.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = "Return: ${Formatters.formatInr(totals.cashReturnChange)}",
                                                style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                                color = rokadColors.jama,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Vouchers Dense List (with one-click Convert to GST Bill on Estimate/Challan)
            if (recentInvoices.isNotEmpty()) {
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
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "RECENT VOUCHERS (${recentInvoices.size})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color.White,
                                        border = BorderStroke(0.75.dp, rokadColors.border),
                                        modifier = Modifier
                                            .clickable {
                                                val nextIdx = (recentCursorIdx + 1).coerceAtMost(recentInvoices.lastIndex)
                                                recentCursorIdx = nextIdx
                                                onOpenRecentInvoice(recentInvoices[nextIdx])
                                            }
                                            .testTag("bill_prev_voucher_button")
                                    ) {
                                        Text("< Older", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color.White,
                                        border = BorderStroke(0.75.dp, rokadColors.border),
                                        modifier = Modifier
                                            .clickable {
                                                val prevIdx = (recentCursorIdx - 1).coerceAtLeast(0)
                                                recentCursorIdx = prevIdx
                                                onOpenRecentInvoice(recentInvoices[prevIdx])
                                            }
                                            .testTag("bill_next_voucher_button")
                                    ) {
                                        Text("Newer >", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                            }
                            HorizontalDivider(color = rokadColors.border)
                            recentInvoices.take(8).forEachIndexed { idx, inv ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (idx % 2 == 1) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
                                        .clickable {
                                            recentCursorIdx = idx
                                            onOpenRecentInvoice(inv)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${inv.invoiceNumber} · ${inv.partyName}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val actorTag = if (inv.actorEmail.isNotBlank()) " · ${ShopRole.fromWire(inv.actorRole).shortBadge}" else ""
                                        Text("${inv.voucherType.replace("_", " ")} · ${Formatters.formatDisplayDate(inv.invoiceDate)}$actorTag", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    val isConvertible = inv.voucherType in setOf("ESTIMATE", "CHALLAN", "SALE_ORDER", "PURCHASE_ORDER", "VIKRAY_PARCHI")
                                    if (isConvertible) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = rokadColors.jamaTint,
                                            border = BorderStroke(1.dp, rokadColors.jama.copy(alpha = 0.5f)),
                                            modifier = Modifier
                                                .clickable { onConvertRecentToGstBill(inv) }
                                                .testTag("convert_recent_${inv.id}")
                                        ) {
                                            Text(
                                                text = if (inv.voucherType == "PURCHASE_ORDER") "→ Pur Bill" else "→ GST Bill",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                                color = rokadColors.jama,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = Formatters.formatInr(inv.grandTotal),
                                        style = TabularAmountStyle,
                                        color = if (inv.voucherType == "PURCHASE" || inv.voucherType == "PURCHASE_ORDER") rokadColors.naam else rokadColors.jama
                                    )
                                }
                                if (idx < recentInvoices.take(8).lastIndex) HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                            }
                        }
                    }
                }
            }
        }

        // 2b. Compact 30.dp Inline "Last 3 Sold Rates + Last 5 Purchase Rates" Strip
        val showPurchaseHint = effectiveAccess.canEditPurchaseRates &&
            ((activeCatalogItem?.purchaseRateSecondary ?: 0.0) > 0.0 || activeLinePurchaseDeals.isNotEmpty())
        if (activeLine != null && (activeLineDeals.isNotEmpty() || showPurchaseHint)) {
            Surface(
                color = rokadColors.amberTint,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("last_3_deals_strip")
            ) {
                Column {
                    HorizontalDivider(thickness = 1.dp, color = rokadColors.border)
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item(key = "rate_hist_label") {
                            Text(
                                text = "${activeLine.itemName.take(12)}:",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = rokadColors.amber,
                                maxLines = 1
                            )
                        }
                        if (showPurchaseHint) {
                            if (activeLinePurchaseDeals.isNotEmpty()) {
                                items(activeLinePurchaseDeals.take(5).size, key = { "pur_$it" }) { idx ->
                                    val pDeal = activeLinePurchaseDeals[idx]
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = rokadColors.navyHeader,
                                        modifier = Modifier
                                            .clickable {
                                                if (billState.voucherType == "PURCHASE" || billState.voucherType == "PURCHASE_ORDER") {
                                                    onUpdateRate(activeLine.id, Formatters.formatQty(pDeal.rate))
                                                }
                                            }
                                            .testTag("last_purchase_rate_badge_$idx")
                                    ) {
                                        Text(
                                            text = "P${idx + 1}: ₹${Formatters.formatQty(pDeal.rate)}/${pDeal.unitName}",
                                            style = TabularMicroStyle.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color.White,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            } else if (activeCatalogItem != null && activeCatalogItem.purchaseRateSecondary > 0.0) {
                                item(key = "last_purchase_rate_chip") {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = rokadColors.navyHeader,
                                        modifier = Modifier.testTag("last_purchase_rate_badge")
                                    ) {
                                        Text(
                                            text = "Pur: ₹${Formatters.formatQty(activeCatalogItem.purchaseRateSecondary)}/${activeCatalogItem.secondaryUnit}",
                                            style = TabularMicroStyle.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color.White,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                        items(activeLineDeals.size, key = { "sold_$it" }) { idx ->
                            val deal = activeLineDeals[idx]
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
                                    text = "Sold ₹${Formatters.formatQty(deal.rate)}/${deal.unitName} · ${Formatters.formatDisplayDate(deal.invoiceDate).take(6)}",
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
            onSave = { name, nick, phone, gstin, addr, city, state, dealer, type, openBal, days, monthlyRate ->
                onCreatePartyInline(name, nick, phone, gstin, addr, city, state, dealer, type, openBal, days, monthlyRate) { created ->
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
            onSave = { n, hi, bar, hsn, pU, sU, fac, sP, sS, pS, gst, stk, low, gd, incl, ws, mrp, trackSn, isSvc, isAsset, slabThresh, slabAlt ->
                onCreateItemInline(n, hi, bar, hsn, pU, sU, fac, sP, sS, pS, gst, stk, low, gd, incl, ws, mrp, trackSn, isSvc, isAsset, slabThresh, slabAlt)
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
    onToggleReturn: () -> Unit,
    onToggleTaxInclusive: () -> Unit,
    onCascadeDiscountChange: (String) -> Unit,
    onSerialsChange: (String) -> Unit,
    onMarkaChange: (String) -> Unit,
    onRemove: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    var rateText by remember(line.id, line.isPrimaryUnit, line.rate) { mutableStateOf(Formatters.formatQty(line.rate)) }
    val parsed = remember(line.talpatiExpression) { TalpatiParser.parse(line.talpatiExpression) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    line.isReturnLine -> rokadColors.naamTint
                    isFocusedLine -> Color(0xFFF0F9FF)
                    isAlt -> rokadColors.rowAlt
                    else -> MaterialTheme.colorScheme.surface
                }
            )
            .clickable(onClick = onFocusLine)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Item + Unit Switch + Exchange/Return Toggle + Tax Incl/Excl + SVC/ASSET badges
            Column(modifier = Modifier.weight(1.45f).padding(end = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = buildString {
                        if (line.isReturnLine) append("[RET] ")
                        if (line.isServiceItem) append("[SVC] ")
                        if (line.isFixedAsset) append("[ASSET] ")
                        append(line.itemName)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (line.isReturnLine) rokadColors.naam else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (line.isReturnLine) rokadColors.naam else Color.White,
                        border = BorderStroke(0.75.dp, if (line.isReturnLine) rokadColors.naam else rokadColors.border),
                        modifier = Modifier
                            .clickable(onClick = onToggleReturn)
                            .testTag("toggle_return_${line.itemId}")
                    ) {
                        Text(
                            text = if (line.isReturnLine) "RET -" else "Ret",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = if (line.isReturnLine) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (line.isTaxInclusive) rokadColors.navyHeader else Color.White,
                        border = BorderStroke(0.75.dp, if (line.isTaxInclusive) rokadColors.navyHeader else rokadColors.border),
                        modifier = Modifier
                            .clickable(onClick = onToggleTaxInclusive)
                            .testTag("toggle_line_tax_incl_${line.itemId}")
                    ) {
                        Text(
                            text = if (line.isTaxInclusive) "Incl" else "Excl",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = if (line.isTaxInclusive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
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
                    val signPrefix = if (line.isReturnLine) "-" else ""
                    Text(
                        text = "${parsed.pieceCount}p = $signPrefix${Formatters.formatQty(parsed.totalQty)}",
                        style = TabularMicroStyle,
                        color = if (line.isReturnLine) rokadColors.naam else rokadColors.jama
                    )
                }
            }

            // Inline Rate
            Column(modifier = Modifier.weight(0.75f).padding(end = 4.dp), horizontalAlignment = Alignment.End) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, rokadColors.border),
                    modifier = Modifier.fillMaxWidth()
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
                if (line.effectiveGstRatePercent != line.gstRatePercent) {
                    Text(
                        text = "Slab ${Formatters.formatQty(line.effectiveGstRatePercent)}%",
                        style = TabularMicroStyle.copy(fontSize = 8.5.sp),
                        color = rokadColors.amber
                    )
                }
            }

            // Line Amount
            Column(modifier = Modifier.weight(0.85f), horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.formatInr(line.lineTotal, showDecimals = false),
                    style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                    color = if (line.isReturnLine) rokadColors.naam else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End
                )
                if (line.cascadeDiscountAmount > 0.0) {
                    Text(
                        text = "-${Formatters.formatInr(line.cascadeDiscountAmount, false)}",
                        style = TabularMicroStyle.copy(fontSize = 8.5.sp),
                        color = rokadColors.jama
                    )
                }
            }

            IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Remove row", tint = rokadColors.naam, modifier = Modifier.size(14.dp))
            }
        }

        // Focused line extras: Cascade Discount (5+3+1), Wholesale/MRP quick rate pills, Marka note
        if (isFocusedLine || line.markaRemarks.isNotBlank() || line.cascadeDiscountExpr.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cascade Discount expression input (e.g., 5+3+1)
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.White,
                    border = BorderStroke(0.75.dp, if (line.cascadeDiscountExpr.isNotBlank()) rokadColors.jama else rokadColors.border),
                    modifier = Modifier.width(84.dp)
                ) {
                    BasicTextField(
                        value = line.cascadeDiscountExpr,
                        onValueChange = onCascadeDiscountChange,
                        singleLine = true,
                        textStyle = TabularMicroStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                        decorationBox = { inner ->
                            if (line.cascadeDiscountExpr.isBlank()) {
                                Text("Disc 5+3", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            inner()
                        },
                        modifier = Modifier
                            .padding(horizontal = 5.dp, vertical = 3.dp)
                            .testTag("cascade_discount_${line.itemId}")
                    )
                }
                if (line.wholesaleRate > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color.White,
                        border = BorderStroke(0.75.dp, rokadColors.navyHeader.copy(alpha = 0.35f)),
                        modifier = Modifier.clickable {
                            val r = Formatters.formatQty(line.wholesaleRate)
                            rateText = r
                            onRateChange(r)
                        }
                    ) {
                        Text(
                            text = "WS ₹${Formatters.formatQty(line.wholesaleRate)}",
                            style = TabularMicroStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = rokadColors.navyHeader,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                if (line.mrp > 0.0) {
                    Text(
                        text = "MRP ₹${Formatters.formatQty(line.mrp)}",
                        style = TabularMicroStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.White,
                    border = BorderStroke(0.75.dp, rokadColors.border),
                    modifier = Modifier.weight(1f)
                ) {
                    BasicTextField(
                        value = line.markaRemarks,
                        onValueChange = onMarkaChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurface),
                        decorationBox = { inner ->
                            if (line.markaRemarks.isBlank()) {
                                Text("Marka / note...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            inner()
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Serial / IMEI number input row (always shown for serial-tracked items or when populated)
        if (line.trackSerials || line.serialNumbers.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color.White,
                border = BorderStroke(0.75.dp, rokadColors.navyHeader.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                BasicTextField(
                    value = line.serialNumbers,
                    onValueChange = onSerialsChange,
                    singleLine = true,
                    textStyle = TabularMicroStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                    decorationBox = { inner ->
                        if (line.serialNumbers.isBlank()) {
                            Text(
                                text = "IMEI / Serial Nos (comma-separated)...",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        inner()
                    },
                    modifier = Modifier
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("serial_numbers_${line.itemId}")
                )
            }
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
