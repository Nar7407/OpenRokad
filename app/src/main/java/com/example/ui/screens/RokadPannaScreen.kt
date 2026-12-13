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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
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
import com.example.data.local.entity.PartyEntity
import com.example.data.local.entity.RokadEntryEntity
import com.example.domain.model.EffectiveAccess
import com.example.domain.model.ShopRole
import com.example.domain.util.Formatters
import com.example.ui.components.DocumentScannerDialog
import com.example.ui.theme.LocalRokadColors
import androidx.compose.material.icons.filled.PictureAsPdf
import com.example.ui.components.InlineNayaKhataSheet
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularAmountStyle
import com.example.ui.theme.TabularHeroStyle
import com.example.ui.theme.TabularMicroStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.ui.theme.localizedPaymentMode
import com.example.ui.theme.localizedRoleShort
import com.example.ui.theme.localizedSystemText
import com.example.ui.viewmodel.MonthDaySummary
import com.example.ui.viewmodel.RokadDayState

@Composable
fun RokadPannaScreen(
    dayState: RokadDayState,
    activeBookType: String,
    unsettledUchanti: List<RokadEntryEntity>,
    monthSummaries: List<MonthDaySummary>,
    parties: List<PartyEntity>,
    effectiveAccess: EffectiveAccess = EffectiveAccess(),
    onSelectBookType: (String) -> Unit,
    onShiftDate: (Int) -> Unit,
    onSelectDate: (String) -> Unit,
    onJumpToday: () -> Unit,
    onSaveEntry: (flowType: String, party: PartyEntity?, walkInName: String, amount: Double, extra: Double, mode: String, narration: String, attachmentUri: String, editingId: String?) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onSwapEntryFlow: (RokadEntryEntity) -> Unit,
    onBulkTransferDate: (targetDateIso: String) -> Unit,
    onSettleUchanti: (advance: RokadEntryEntity, cashReturned: Double, expenseBooked: Double, remark: String) -> Unit,
    onExportRokadPdf: () -> Unit,
    onOpenBankReconcile: () -> Unit = {},
    onCreatePartyInline: (String, String, String, String, String, String, String, String, String, Double, Int, Double, (PartyEntity) -> Unit) -> Unit,
    onQuickBillNavigate: () -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var showMonthBook by remember { mutableStateOf(false) }
    var entrySheetFlow by remember { mutableStateOf<String?>(null) }
    var editingEntry by remember { mutableStateOf<RokadEntryEntity?>(null) }
    var settlingAdvance by remember { mutableStateOf<RokadEntryEntity?>(null) }
    var showTransferDateDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Clean White 40.dp Date Selector Strip + 1.dp Bottom Divider
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { onShiftDate(-1) },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("rokad_prev_date_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = strings.t("Previous date", "पिछली तारीख"),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val isToday = dayState.dateIso == Formatters.todayIso()
                    val dateLabel = buildString {
                        append(Formatters.formatDisplayDate(dayState.dateIso))
                        if (isToday) append(strings.t(" (Today)", " (आज)"))
                    }
                    Text(
                        text = dateLabel,
                        style = TabularSmallStyle.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onJumpToday)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (effectiveAccess.canEditPostedBills) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = rokadColors.rowAlt,
                                border = BorderStroke(1.dp, rokadColors.border),
                                modifier = Modifier
                                    .clickable { showTransferDateDialog = true }
                                    .testTag("rokad_transfer_date_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.DateRange,
                                        contentDescription = strings.t("Transfer Date", "तिथि बदलें"),
                                        tint = rokadColors.navyHeader,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = strings.t("Transfer", "तिथि बदलें"),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                        color = rokadColors.navyHeader
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = onOpenBankReconcile,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("rokad_bank_csv_button")
                        ) {
                            Icon(
                                Icons.Filled.AccountBalance,
                                contentDescription = strings.t("Bank CSV Reconcile", "बैंक मिलान"),
                                tint = rokadColors.navyHeader,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = onExportRokadPdf,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("export_rokad_panna_pdf_button")
                        ) {
                            Icon(
                                Icons.Filled.PictureAsPdf,
                                contentDescription = strings.t("Export Rokad Panna PDF", "रोकड़ पन्ना पीडीएफ"),
                                tint = rokadColors.navyHeader,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = { onShiftDate(1) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("rokad_next_date_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = strings.t("Next date", "अगली तारीख"),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = rokadColors.border)

                // Compact Segmented Book Switcher: Rokad | Holayti | Uchanti | Month
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BookTabPill(
                        label = strings.rokadPannaLabel,
                        selected = !showMonthBook && activeBookType == "ROKAD",
                        onClick = {
                            showMonthBook = false
                            onSelectBookType("ROKAD")
                        },
                        tag = "tab_rokad_panna"
                    )
                    BookTabPill(
                        label = strings.holaytiLabel,
                        selected = !showMonthBook && activeBookType == "HOLAYTI",
                        onClick = {
                            showMonthBook = false
                            onSelectBookType("HOLAYTI")
                        },
                        tag = "tab_holayti"
                    )
                    BookTabPill(
                        label = if (unsettledUchanti.isNotEmpty()) "${strings.uchantiLabel} (${unsettledUchanti.size})" else strings.uchantiLabel,
                        selected = !showMonthBook && activeBookType == "UCHANTI",
                        onClick = {
                            showMonthBook = false
                            onSelectBookType("UCHANTI")
                        },
                        tag = "tab_uchanti"
                    )
                    BookTabPill(
                        label = strings.monthBookLabel,
                        selected = showMonthBook,
                        onClick = { showMonthBook = true },
                        tag = "tab_month_book"
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = rokadColors.border)
            }
        }

        // 2. Main Scrollable Ledger Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (showMonthBook) {
                MonthWiseDayBookTable(
                    monthSummaries = monthSummaries,
                    onJumpToDate = { iso ->
                        onSelectDate(iso)
                        showMonthBook = false
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact 3-Metric Summary Header Card (8.dp radius, 1.dp #E2E8F0 border)
                    item {
                        RokadCompactSummaryCard(dayState = dayState)
                    }

                    // Open Uchanti Advances Banner (One-Tap Settle to Cash Return or Expense)
                    if (activeBookType == "UCHANTI" && unsettledUchanti.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, rokadColors.amber.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(rokadColors.amberTint)
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = strings.t(
                                                "OPEN UCHANTI ADVANCES (${unsettledUchanti.size})",
                                                "बकाया उचंती अग्रिम (${unsettledUchanti.size})"
                                            ),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = rokadColors.amber
                                        )
                                        Text(
                                            text = Formatters.formatInr(unsettledUchanti.sumOf { it.amount }, false),
                                            style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                            color = rokadColors.amber
                                        )
                                    }
                                    HorizontalDivider(color = rokadColors.border)
                                    unsettledUchanti.forEachIndexed { idx, adv ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    localizedSystemText(adv.partyName, strings.language),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${Formatters.formatDisplayDate(adv.entryDate).take(6)} · ${
                                                        localizedSystemText(adv.narration, strings.language).ifBlank {
                                                            strings.t("Staff / Temporary Advance", "स्टाफ / अस्थायी अग्रिम")
                                                        }
                                                    }",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = Formatters.formatInr(adv.amount, false),
                                                style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                                color = rokadColors.naam,
                                                modifier = Modifier.padding(horizontal = 8.dp)
                                            )
                                            Button(
                                                onClick = { settlingAdvance = adv },
                                                shape = RoundedCornerShape(6.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama, contentColor = Color.White),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                modifier = Modifier
                                                    .height(30.dp)
                                                    .testTag("settle_uchanti_button_${adv.id}")
                                            ) {
                                                Text(
                                                    strings.t("Settle", "निपटान"),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                                )
                                            }
                                        }
                                        if (idx < unsettledUchanti.lastIndex) HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                                    }
                                }
                            }
                        }
                    }

                    // Traditional Two-Column Bahi-Khata Ledger Table
                    item {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, rokadColors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Sticky-style Table Column Header
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.partyColHeader,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.4.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1.6f)
                                    )
                                    Text(
                                        text = strings.jamaColHeader,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.3.sp
                                        ),
                                        color = rokadColors.jama,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = strings.naamColHeader,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.3.sp
                                        ),
                                        color = rokadColors.naam,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (effectiveAccess.canEditPostedBills) {
                                        Spacer(Modifier.width(30.dp))
                                    }
                                }
                                HorizontalDivider(thickness = 1.dp, color = rokadColors.border)

                                if (dayState.entries.isEmpty()) {
                                    // Single-line subtle prompt inside the table
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = strings.t(
                                                "No entries for ${Formatters.formatDisplayDate(dayState.dateIso).take(6)}. Tap ${strings.addJamaBtn} or ${strings.addNaamBtn} below.",
                                                "${Formatters.formatDisplayDate(dayState.dateIso).take(6)} के लिए कोई प्रविष्टि नहीं है। नीचे ${strings.addJamaBtn} या ${strings.addNaamBtn} दबाएं।"
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    dayState.entries.forEachIndexed { idx, entry ->
                                        DenseBahiLedgerRow(
                                            entry = entry,
                                            isAltRow = idx % 2 == 1,
                                            canEdit = effectiveAccess.canEditPostedBills,
                                            onClick = {
                                                if (effectiveAccess.canEditPostedBills) {
                                                    editingEntry = entry
                                                }
                                            },
                                            onSwapFlow = { onSwapEntryFlow(entry) }
                                        )
                                        if (idx < dayState.entries.lastIndex) {
                                            HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Sticky Bottom Action Dock (+ JAMA 50% | + NAAM 50% | compact + BILL)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(thickness = 1.dp, color = rokadColors.border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { entrySheetFlow = "JAMA" },
                        enabled = !effectiveAccess.isRevoked,
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("add_jama_button")
                    ) {
                        Text(
                            text = strings.addJamaBtn,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = { entrySheetFlow = "NAAM" },
                        enabled = !effectiveAccess.isRevoked,
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.naam),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("add_naam_button")
                    ) {
                        Text(
                            text = strings.addNaamBtn,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = onQuickBillNavigate,
                        enabled = !effectiveAccess.isRevoked,
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("rokad_add_sale_button")
                    ) {
                        Icon(
                            Icons.Filled.ReceiptLong,
                            contentDescription = strings.addBillBtn,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = strings.addBillBtn,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    // Add New Entry Sheet
    entrySheetFlow?.let { flow ->
        RokadEntryEditorSheet(
            initialFlowType = flow,
            existingEntry = null,
            parties = parties,
            onDismiss = { entrySheetFlow = null },
            onSave = { selectedFlow, party, walkIn, amt, extra, mode, narr, attUri ->
                onSaveEntry(selectedFlow, party, walkIn, amt, extra, mode, narr, attUri, null)
                entrySheetFlow = null
            },
            onCreatePartyInline = onCreatePartyInline,
            onDelete = null
        )
    }

    // Edit/Delete Directly From Ledger Row
    editingEntry?.let { entry ->
        RokadEntryEditorSheet(
            initialFlowType = entry.flowType,
            existingEntry = entry,
            parties = parties,
            onDismiss = { editingEntry = null },
            onSave = { selectedFlow, party, walkIn, amt, extra, mode, narr, attUri ->
                onSaveEntry(selectedFlow, party, walkIn, amt, extra, mode, narr, attUri, entry.id)
                editingEntry = null
            },
            onCreatePartyInline = onCreatePartyInline,
            onDelete = if (effectiveAccess.canDeletePostedBills) {
                {
                    onDeleteEntry(entry.id)
                    editingEntry = null
                }
            } else null
        )
    }

    // One-Tap Uchanti Settlement Sheet (Cash Return to Rokad or Book as Expense)
    settlingAdvance?.let { adv ->
        UchantiSettlementSheet(
            advance = adv,
            onDismiss = { settlingAdvance = null },
            onConfirmSettle = { cashRet, expBook, remark ->
                onSettleUchanti(adv, cashRet, expBook, remark)
                settlingAdvance = null
            }
        )
    }

    // Bulk Transfer Date Dialog (moves all entries of current date to another date)
    if (showTransferDateDialog) {
        TransferRokadDateDialog(
            fromDateIso = dayState.dateIso,
            entryCount = dayState.entries.size,
            onDismiss = { showTransferDateDialog = false },
            onConfirmTransfer = { targetIso ->
                onBulkTransferDate(targetIso)
                showTransferDateDialog = false
            }
        )
    }
}

@Composable
private fun TransferRokadDateDialog(
    fromDateIso: String,
    entryCount: Int,
    onDismiss: () -> Unit,
    onConfirmTransfer: (String) -> Unit
) {
    val rokadColors = LocalRokadColors.current
    val strings = LocalStrings.current
    var targetDateIso by remember(fromDateIso) { mutableStateOf(Formatters.shiftIsoDate(fromDateIso, 1)) }
    val validPattern = remember(targetDateIso) { Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(targetDateIso.trim()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        title = { Text(strings.t("Transfer Rokad Date", "रोकड़ तिथि स्थानांतरण"), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.t(
                        "Bulk-move all $entryCount entries from ${Formatters.formatDisplayDate(fromDateIso)} to a new date (synced to cloud).",
                        "${Formatters.formatDisplayDate(fromDateIso)} की सभी $entryCount प्रविष्टियों को नई तिथि पर स्थानांतरित करें।"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        strings.t("Prev Day", "पिछला दिन") to Formatters.shiftIsoDate(fromDateIso, -1),
                        strings.t("Next Day", "अगला दिन") to Formatters.shiftIsoDate(fromDateIso, 1),
                        strings.t("Today", "आज") to Formatters.todayIso()
                    ).forEach { (label, iso) ->
                        OutlinedButton(
                            onClick = { targetDateIso = iso },
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f).height(34.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
                OutlinedTextField(
                    value = targetDateIso,
                    onValueChange = { targetDateIso = it },
                    label = { Text(strings.t("Target Date (YYYY-MM-DD)", "लक्ष्य तिथि (वर्ष-माह-दिन)")) },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().testTag("transfer_target_date_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmTransfer(targetDateIso.trim()) },
                enabled = validPattern && entryCount > 0 && targetDateIso.trim() != fromDateIso,
                colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.testTag("confirm_transfer_date_button")
            ) {
                Text(strings.t("Move $entryCount Entries", "$entryCount प्रविष्टियाँ बदलें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun BookTabPill(label: String, selected: Boolean, onClick: () -> Unit, tag: String) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (selected) {
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(2.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun RokadCompactSummaryCard(dayState: RokadDayState) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, rokadColors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Row: Opening Cash (left) | Closing Cash in Hand (right, bold 18.sp Ink Slate)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = strings.openingCash,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.formatInr(dayState.openingCash),
                        style = TabularSmallStyle.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = strings.closingCashInHand,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.formatInr(dayState.closingCash),
                        style = TabularHeroStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = rokadColors.border)

            // Bottom Split Row: JAMA (+) Emerald | NAAM (-) Crimson
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .background(rokadColors.jamaTint)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = strings.jamaHeader,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = rokadColors.jama
                    )
                    Text(
                        text = Formatters.formatInr(dayState.todaysJama),
                        style = TabularAmountStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = rokadColors.jama
                    )
                }

                VerticalDivider(thickness = 1.dp, color = rokadColors.border)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .background(rokadColors.naamTint)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = strings.naamHeader,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = rokadColors.naam
                    )
                    Text(
                        text = Formatters.formatInr(dayState.todaysNaam),
                        style = TabularAmountStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = rokadColors.naam
                    )
                }
            }
        }
    }
}

@Composable
private fun DenseBahiLedgerRow(
    entry: RokadEntryEntity,
    isAltRow: Boolean,
    canEdit: Boolean,
    onClick: () -> Unit,
    onSwapFlow: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    val strings = LocalStrings.current
    val isJama = entry.flowType == "JAMA"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(if (isAltRow) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
            .clickable(enabled = canEdit, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Party / Particulars + Mode tag + time
        Column(
            modifier = Modifier
                .weight(1.6f)
                .padding(end = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = localizedSystemText(entry.partyName, strings.language),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (entry.attachmentUri.isNotBlank()) {
                    Icon(
                        Icons.Filled.AttachFile,
                        contentDescription = strings.t("Receipt attached", "रसीद संलग्न"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(0.5.dp, rokadColors.border)
                ) {
                    Text(
                        text = localizedPaymentMode(entry.paymentMode, strings.language),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                Text(
                    text = Formatters.formatTime(entry.timestamp),
                    style = TabularMicroStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (entry.actorEmail.isNotBlank()) {
                    Text(
                        text = "· ${localizedRoleShort(ShopRole.fromWire(entry.actorRole), strings.language)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                        color = rokadColors.navyHeader.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }
                if (entry.narration.isNotBlank()) {
                    Text(
                        text = "· ${localizedSystemText(entry.narration, strings.language)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Middle: JAMA (IN) tabular right-aligned
        Text(
            text = if (isJama) Formatters.formatInr(entry.amount, showDecimals = false) else "—",
            style = TabularAmountStyle.copy(fontSize = 13.5.sp),
            color = if (isJama) rokadColors.jama else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )

        // Right: NAAM (OUT) tabular right-aligned
        Text(
            text = if (!isJama) Formatters.formatInr(entry.amount, showDecimals = false) else "—",
            style = TabularAmountStyle.copy(fontSize = 13.5.sp),
            color = if (!isJama) rokadColors.naam else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )

        // One-tap ⇄ Swap Jama/Naam side button
        if (canEdit) {
            IconButton(
                onClick = onSwapFlow,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(26.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .testTag("swap_rokad_flow_${entry.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapHoriz,
                    contentDescription = strings.t("Swap Jama and Naam", "जमा और नाम बदलें"),
                    tint = rokadColors.navyHeader,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun MonthWiseDayBookTable(
    monthSummaries: List<MonthDaySummary>,
    onJumpToDate: (String) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(10.dp)
    ) {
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
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(strings.t("DATE", "तारीख"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.1f))
                        Text(strings.jamaColHeader, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = rokadColors.jama, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        Text(strings.naamColHeader, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = rokadColors.naam, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        Text(strings.t("NET", "शुद्ध"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider(color = rokadColors.border)
                    if (monthSummaries.isEmpty()) {
                        Text(
                            text = strings.t("No monthly day book entries yet.", "अभी तक मासिक रोजनामचा की कोई प्रविष्टि नहीं है।"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    } else {
                        monthSummaries.forEachIndexed { idx, row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .background(if (idx % 2 == 1) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
                                    .clickable { onJumpToDate(row.dateIso) }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1.1f)) {
                                    Text(Formatters.formatDisplayDate(row.dateIso).take(6), style = TabularSmallStyle.copy(fontWeight = FontWeight.SemiBold))
                                    Text(
                                        strings.t("${row.entryCount} entries", "${row.entryCount} प्रविष्टियाँ"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(Formatters.formatInr(row.jamaTotal, false), style = TabularSmallStyle, color = rokadColors.jama, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                Text(Formatters.formatInr(row.naamTotal, false), style = TabularSmallStyle, color = rokadColors.naam, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                Text(
                                    Formatters.formatInr(row.netChange, false),
                                    style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                    color = if (row.netChange >= 0) rokadColors.jama else rokadColors.naam,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (idx < monthSummaries.lastIndex) HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RokadEntryEditorSheet(
    initialFlowType: String,
    existingEntry: RokadEntryEntity?,
    parties: List<PartyEntity>,
    onDismiss: () -> Unit,
    onSave: (String, PartyEntity?, String, Double, Double, String, String, String) -> Unit,
    onCreatePartyInline: (String, String, String, String, String, String, String, String, String, Double, Int, Double, (PartyEntity) -> Unit) -> Unit,
    onDelete: (() -> Unit)?
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var flowType by remember { mutableStateOf(existingEntry?.flowType ?: initialFlowType) }
    var selectedParty by remember {
        mutableStateOf(existingEntry?.partyId?.let { pid -> parties.firstOrNull { it.id == pid } })
    }
    var partySearch by remember { mutableStateOf("") }
    var walkInName by remember { mutableStateOf(if (selectedParty == null) existingEntry?.partyName.orEmpty() else "") }
    var amountText by remember { mutableStateOf(existingEntry?.let { Formatters.formatQty(it.amount) } ?: "") }
    var extraText by remember { mutableStateOf(existingEntry?.takeIf { it.discountOrExpense > 0 }?.let { Formatters.formatQty(it.discountOrExpense) } ?: "") }
    var paymentMode by remember { mutableStateOf(existingEntry?.paymentMode ?: "CASH") }
    var narration by remember { mutableStateOf(existingEntry?.narration ?: "") }
    var attachmentUri by remember { mutableStateOf(existingEntry?.attachmentUri ?: "") }
    var showDocScanner by remember { mutableStateOf(false) }
    var showInlineNayaKhata by remember { mutableStateOf(false) }

    val matchingParties = remember(parties, partySearch) {
        if (partySearch.isBlank()) parties.take(8)
        else parties.filter {
            it.name.contains(partySearch, ignoreCase = true) ||
                it.nickname.contains(partySearch, ignoreCase = true) ||
                it.cityArea.contains(partySearch, ignoreCase = true)
        }.take(8)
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
                Text(
                    text = if (existingEntry != null) {
                        strings.t("Edit ${strings.quickEntryTitle}", "${strings.quickEntryTitle} संपादित करें")
                    } else {
                        strings.quickEntryTitle
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                if (onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, rokadColors.naamBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("delete_rokad_entry_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = rokadColors.naam, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.t("Delete", "हटाएं"), color = rokadColors.naam, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = flowType == "JAMA",
                    onClick = { flowType = "JAMA" },
                    label = { Text(strings.jamaHeader) },
                    modifier = Modifier.weight(1f).testTag("entry_flow_jama")
                )
                FilterChip(
                    selected = flowType == "NAAM",
                    onClick = { flowType = "NAAM" },
                    label = { Text(strings.naamHeader) },
                    modifier = Modifier.weight(1f).testTag("entry_flow_naam")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = partySearch,
                    onValueChange = { partySearch = it },
                    label = { Text(strings.selectParty) },
                    placeholder = { Text(strings.searchPartyHint) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { showInlineNayaKhata = true },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("rokad_inline_naya_khata_button")
                ) {
                    Text(strings.t("+ Khata", "+ खाता"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedParty == null,
                        onClick = { selectedParty = null },
                        label = { Text(strings.walkInCash) }
                    )
                }
                items(matchingParties, key = { it.id }) { party ->
                    FilterChip(
                        selected = selectedParty?.id == party.id,
                        onClick = { selectedParty = party },
                        label = { Text(party.nickname.ifBlank { party.name }) }
                    )
                }
            }

            if (selectedParty == null) {
                OutlinedTextField(
                    value = walkInName,
                    onValueChange = { walkInName = it },
                    label = { Text(strings.walkInCash) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(strings.amount) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1.3f).testTag("rokad_amount_input")
                )
                OutlinedTextField(
                    value = extraText,
                    onValueChange = { extraText = it },
                    label = { Text(strings.t("Disc/Exp", "कसर/खर्च")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("CASH" to strings.cash, "UPI" to strings.upi, "BANK" to strings.bank).forEach { (code, label) ->
                    FilterChip(
                        selected = paymentMode == code,
                        onClick = { paymentMode = code },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = narration,
                    onValueChange = { narration = it },
                    label = { Text(strings.narration) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { showDocScanner = true },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(
                        Icons.Filled.DocumentScanner,
                        contentDescription = strings.t("Scan voucher", "वाउचर स्कैन"),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (attachmentUri.isNotBlank()) {
                Text(
                    text = strings.t("Physical receipt attached", "भौतिक रसीद संलग्न है"),
                    style = MaterialTheme.typography.labelSmall,
                    color = rokadColors.jama
                )
            }

            Button(
                onClick = {
                    onSave(
                        flowType, selectedParty, walkInName,
                        amountText.toDoubleOrNull() ?: 0.0,
                        extraText.toDoubleOrNull() ?: 0.0,
                        paymentMode, narration, attachmentUri
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (flowType == "JAMA") rokadColors.jama else rokadColors.naam
                ),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_rokad_entry_button")
            ) {
                Text(strings.saveEntry, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
            Spacer(Modifier.height(14.dp))
        }
    }

    if (showDocScanner) {
        DocumentScannerDialog(
            onDismiss = { showDocScanner = false },
            onDocumentSaved = { attachmentUri = it }
        )
    }

    if (showInlineNayaKhata) {
        InlineNayaKhataSheet(
            initialName = partySearch.trim(),
            onDismiss = { showInlineNayaKhata = false },
            onSave = { name, nick, phone, gstin, addr, city, state, dealer, type, openBal, days, monthlyRate ->
                onCreatePartyInline(name, nick, phone, gstin, addr, city, state, dealer, type, openBal, days, monthlyRate) { created ->
                    selectedParty = created
                    walkInName = ""
                    partySearch = ""
                }
                showInlineNayaKhata = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UchantiSettlementSheet(
    advance: RokadEntryEntity,
    onDismiss: () -> Unit,
    onConfirmSettle: (cashReturned: Double, expenseBooked: Double, remark: String) -> Unit
) {
    val rokadColors = LocalRokadColors.current
    val strings = LocalStrings.current
    var cashReturnedText by remember(advance.id) { mutableStateOf(Formatters.formatQty(advance.amount)) }
    var expenseBookedText by remember(advance.id) { mutableStateOf("0") }
    var remark by remember(advance.id) { mutableStateOf("") }

    val cashRet = cashReturnedText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val expBook = expenseBookedText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val totalSettled = cashRet + expBook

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
            Text(
                text = strings.t("Settle Uchanti Advance", "उचंती अग्रिम निपटान"),
                style = MaterialTheme.typography.titleLarge
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = rokadColors.amberTint,
                border = BorderStroke(1.dp, rokadColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(localizedSystemText(advance.partyName, strings.language), style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${Formatters.formatDisplayDate(advance.entryDate)} · ${
                                localizedSystemText(advance.narration, strings.language).ifBlank {
                                    strings.t("Advance given", "अग्रिम दिया गया")
                                }
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = Formatters.formatInr(advance.amount),
                        style = TabularAmountStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = rokadColors.amber
                    )
                }
            }

            // One-tap presets: Full Cash Return or Full Expense
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        cashReturnedText = Formatters.formatQty(advance.amount)
                        expenseBookedText = "0"
                    },
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, rokadColors.jamaBorder),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .testTag("uchanti_full_cash_return_preset")
                ) {
                    Text(
                        text = strings.t("Full Cash Return", "पूर्ण नकद वापसी"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = rokadColors.jama,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = {
                        cashReturnedText = "0"
                        expenseBookedText = Formatters.formatQty(advance.amount)
                    },
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, rokadColors.naamBorder),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .testTag("uchanti_full_expense_preset")
                ) {
                    Text(
                        text = strings.t("Full Shop Expense", "पूर्ण दुकान खर्च"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = rokadColors.naam,
                        maxLines = 1
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = cashReturnedText,
                    onValueChange = { cashReturnedText = it },
                    label = { Text(strings.t("Cash Back to Rokad (₹)", "रोकड़ में नकद वापसी (₹)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("uchanti_cash_return_input")
                )
                OutlinedTextField(
                    value = expenseBookedText,
                    onValueChange = { expenseBookedText = it },
                    label = { Text(strings.t("Expense Booked (₹)", "खर्च दर्ज (₹)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("uchanti_expense_input")
                )
            }

            OutlinedTextField(
                value = remark,
                onValueChange = { remark = it },
                label = { Text(strings.t("Settlement Remark (e.g. Fuel / Tea)", "निपटान विवरण (जैसे डीज़ल / चाय)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.t("Total Settled", "कुल निपटान"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = Formatters.formatInr(totalSettled),
                    style = TabularAmountStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = if (totalSettled > 0) rokadColors.jama else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = { onConfirmSettle(cashRet, expBook, remark) },
                enabled = totalSettled > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("confirm_settle_uchanti_button")
            ) {
                Text(
                    text = strings.t("Post Settlement to Rokad", "रोकड़ में निपटान दर्ज करें"),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

