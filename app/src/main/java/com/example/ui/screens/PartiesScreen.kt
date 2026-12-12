package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ViewList
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.PartyEntity
import com.example.data.local.entity.ReminderTodoEntity
import com.example.data.local.entity.RokadEntryEntity
import com.example.domain.model.EffectiveAccess
import com.example.domain.util.EzyCalculators
import com.example.domain.util.Formatters
import com.example.domain.util.GstinValidator
import com.example.domain.util.OverdueAgingFilter
import com.example.domain.util.PartyFardiSummary
import com.example.domain.util.TakadaByajEngine
import com.example.domain.util.TakadaFardiKpis
import com.example.ui.components.OverdueDaysPill
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularAmountStyle
import com.example.ui.theme.TabularHeroStyle
import com.example.ui.theme.TabularSmallStyle

@Composable
fun PartiesScreen(
    parties: List<PartyEntity>,
    invoices: List<InvoiceEntity>,
    journals: List<JournalEntryEntity>,
    reminders: List<ReminderTodoEntity>,
    recentPaymentsByParty: Map<String, List<RokadEntryEntity>>,
    selectedParty: PartyEntity?,
    selectedPartyLedger: List<JournalEntryEntity>,
    effectiveAccess: EffectiveAccess = EffectiveAccess(),
    onSelectParty: (String?) -> Unit,
    onSaveParty: (
        existingId: String?,
        name: String, nickname: String, phone: String, gstin: String,
        address: String, cityArea: String, stateName: String, dealerType: String,
        partyType: String, openingBalance: Double, creditDays: Int, monthlyInterestRate: Double
    ) -> Unit,
    onClearPartyAccount: (PartyEntity) -> Unit,
    onSendReminder: (PartyEntity) -> Unit,
    onSendFardiWhatsAppReminder: (PartyFardiSummary, Boolean) -> Unit,
    onShareTakadaFardi: (routeLabel: String, summaries: List<PartyFardiSummary>, kpis: TakadaFardiKpis, includeByaj: Boolean) -> Unit,
    onPrintTakadaFardi: (routeLabel: String, summaries: List<PartyFardiSummary>, kpis: TakadaFardiKpis, includeByaj: Boolean) -> Unit,
    onPostByajDebit: (PartyFardiSummary, String) -> Unit,
    onExportLedgerPdf: (PartyEntity) -> Unit,
    onExportPurjaPdf: (routeLabel: String, filteredParties: List<PartyEntity>) -> Unit,
    onQuickCollectJama: (PartyEntity, Double, String) -> Unit,
    onAddReminder: (title: String, partyName: String, amount: Double, dueDateIso: String, kind: String) -> Unit,
    onToggleReminderDone: (String, Boolean) -> Unit,
    onDeleteReminder: (String) -> Unit
) {
    if (selectedParty != null) {
        PartyLedgerDetailView(
            party = selectedParty,
            entries = selectedPartyLedger,
            onBack = { onSelectParty(null) },
            onClearAccount = { onClearPartyAccount(selectedParty) },
            onSendReminder = { onSendReminder(selectedParty) },
            onExportPdf = { onExportLedgerPdf(selectedParty) },
            onQuickCollectJama = { amt, mode -> onQuickCollectJama(selectedParty, amt, mode) }
        )
        return
    }

    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var activeSubTab by remember { mutableIntStateOf(0) } // 0 = Takada, 1 = Fardi & Byaj, 2 = Interest Sim, 3 = Reminders
    var isPurjaMode by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selectedCity by remember { mutableStateOf("ALL") }
    var showAddPartySheet by remember { mutableStateOf(false) }
    var editingPartyTarget by remember { mutableStateOf<PartyEntity?>(null) }
    var quickCollectTarget by remember { mutableStateOf<PartyEntity?>(null) }

    // Takada Fardi & Byaj interactive filter & engine state
    var fardiAgingFilter by remember { mutableStateOf(OverdueAgingFilter.ALL) }
    var useGlobalRateOverride by remember { mutableStateOf(false) }
    var globalRateText by remember { mutableStateOf("1.5") }
    var applyCreditGracePeriod by remember { mutableStateOf(true) }
    var includeByajInActions by remember { mutableStateOf(true) }
    var expandedFardiPartyIds by remember { mutableStateOf(setOf<String>()) }
    var postByajTarget by remember { mutableStateOf<PartyFardiSummary?>(null) }

    val totalReceivable = remember(parties) { parties.filter { it.currentBalance > 0 }.sumOf { it.currentBalance } }
    val totalPayable = remember(parties) { parties.filter { it.currentBalance < 0 }.sumOf { -it.currentBalance } }
    val cityAreas = remember(parties) {
        listOf("ALL") + parties.map { it.cityArea.ifBlank { "Unassigned" } }.distinct().sorted()
    }

    val globalRateOverrideValue = remember(useGlobalRateOverride, globalRateText) {
        if (useGlobalRateOverride) globalRateText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 1.5 else null
    }
    val allFardiSummaries = remember(parties, invoices, journals, globalRateOverrideValue, applyCreditGracePeriod) {
        TakadaByajEngine.computeFardiReport(
            parties = parties,
            invoices = invoices,
            journals = journals,
            asOfDateIso = Formatters.todayIso(),
            globalMonthlyRateOverride = globalRateOverrideValue,
            applyCreditGracePeriod = applyCreditGracePeriod
        )
    }
    val filteredFardiSummaries = remember(allFardiSummaries, selectedCity, fardiAgingFilter, query) {
        TakadaByajEngine.filterSummaries(
            summaries = allFardiSummaries,
            selectedRoute = selectedCity,
            agingFilter = fardiAgingFilter,
            query = query
        )
    }
    val fardiKpis = remember(filteredFardiSummaries) {
        TakadaByajEngine.computeKpis(filteredFardiSummaries)
    }

    val filteredParties = remember(parties, query, selectedCity) {
        parties.filter { party ->
            val matchesQuery = query.isBlank() ||
                party.name.contains(query, ignoreCase = true) ||
                party.nickname.contains(query, ignoreCase = true) ||
                party.cityArea.contains(query, ignoreCase = true) ||
                party.phone.contains(query, ignoreCase = true)
            val areaLabel = party.cityArea.ifBlank { "Unassigned" }
            val matchesCity = selectedCity == "ALL" || areaLabel.equals(selectedCity, ignoreCase = true)
            matchesQuery && matchesCity
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Compact Sub-Tab Header Strip
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf(
                        0 to strings.takadaTab,
                        1 to "Fardi & Byaj",
                        2 to strings.interestTab,
                        3 to "${strings.remindersTab} (${reminders.count { !it.isCompleted }})"
                    ).forEach { (idx, label) ->
                        val active = activeSubTab == idx
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { activeSubTab = idx }
                                .padding(vertical = 6.dp)
                                .testTag("parties_subtab_$idx"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            if (active) {
                                Spacer(Modifier.height(2.dp))
                                Box(Modifier.width(24.dp).height(2.dp).background(MaterialTheme.colorScheme.primary))
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = rokadColors.border)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (activeSubTab) {
                0 -> {
                    // Compact Split Receivable / Payable Header Card
                    item {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, rokadColors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .background(rokadColors.jamaTint)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text("YOU WILL GET (${strings.toReceive})", style = MaterialTheme.typography.labelSmall, color = rokadColors.jama)
                                    Text(Formatters.formatInr(totalReceivable, false), style = TabularAmountStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = rokadColors.jama)
                                }
                                VerticalDivider(color = rokadColors.border)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .background(rokadColors.naamTint)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text("YOU WILL GIVE (${strings.toPay})", style = MaterialTheme.typography.labelSmall, color = rokadColors.naam)
                                    Text(Formatters.formatInr(totalPayable, false), style = TabularAmountStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = rokadColors.naam)
                                }
                            }
                        }
                    }

                    // Search + New Party Button
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                placeholder = { Text(strings.searchPartyHint, style = MaterialTheme.typography.bodySmall) },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("parties_search_input")
                            )
                            Button(
                                onClick = { showAddPartySheet = true },
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("add_party_button")
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = strings.addParty, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    // Purja-by-Purja Mode Toggle + Market Route / Area Filter + Export Purja PDF
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (!isPurjaMode) rokadColors.navyHeader else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, if (!isPurjaMode) rokadColors.navyHeader else rokadColors.border),
                                    modifier = Modifier
                                        .clickable { isPurjaMode = false }
                                        .testTag("takada_list_mode_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.ViewList, contentDescription = null, tint = if (!isPurjaMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                        Text("List", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (!isPurjaMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isPurjaMode) rokadColors.navyHeader else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, if (isPurjaMode) rokadColors.navyHeader else rokadColors.border),
                                    modifier = Modifier
                                        .clickable { isPurjaMode = true }
                                        .testTag("takada_purja_mode_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = if (isPurjaMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                        Text("Purja Slips", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (isPurjaMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    val routeLabel = if (selectedCity == "ALL") "All Routes" else selectedCity
                                    onExportPurjaPdf(routeLabel, filteredParties)
                                },
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp).testTag("export_purja_takada_pdf_button")
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Purja PDF", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    // Market Route / Area Filter Chips
                    if (cityAreas.size > 1) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(cityAreas) { city ->
                                    val active = selectedCity == city
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (active) rokadColors.navyHeader else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, if (active) rokadColors.navyHeader else rokadColors.border),
                                        modifier = Modifier.clickable { selectedCity = city }
                                    ) {
                                        Text(
                                            text = if (city == "ALL") "All Routes (${parties.size})" else city,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isPurjaMode) {
                        // Purja-by-Purja (पुर्जा) Area-Wise Collection Slip View
                        if (filteredParties.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, rokadColors.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No parties on this route yet. Tap + above to add a party.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        } else {
                            items(filteredParties, key = { "purja_${it.id}" }) { party ->
                                PurjaCollectionSlipCard(
                                    party = party,
                                    last3Payments = recentPaymentsByParty[party.id].orEmpty(),
                                    onOpenKhata = { onSelectParty(party.id) },
                                    onCollectJama = { quickCollectTarget = party },
                                    onWhatsAppUpiReminder = { onSendReminder(party) }
                                )
                            }
                        }
                    } else {
                        // Dense Contact-Book Style Takada List
                        item {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, rokadColors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    if (filteredParties.isEmpty()) {
                                        Text(
                                            text = "No parties found. Tap + to add a customer or supplier.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    } else {
                                        filteredParties.forEachIndexed { idx, party ->
                                            DensePartyTakadaRow(
                                                party = party,
                                                isAlt = idx % 2 == 1,
                                                onClick = { onSelectParty(party.id) },
                                                onWhatsAppClick = { onSendReminder(party) }
                                            )
                                            if (idx < filteredParties.lastIndex) {
                                                HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Takada Fardi & Byaj Overdue Collection Report with Bill-by-Bill FIFO Engine
                    val routeLabel = if (selectedCity == "ALL") "All Routes" else selectedCity

                    item(key = "fardi_kpis") {
                        TakadaFardiKpiGrid(kpis = fardiKpis)
                    }

                    item(key = "fardi_filters_actions") {
                        TakadaFardiFiltersAndActionsCard(
                            routes = cityAreas,
                            selectedRoute = selectedCity,
                            agingFilter = fardiAgingFilter,
                            useGlobalRateOverride = useGlobalRateOverride,
                            globalRateText = globalRateText,
                            applyCreditGracePeriod = applyCreditGracePeriod,
                            includeByajInActions = includeByajInActions,
                            hasActiveParties = filteredFardiSummaries.isNotEmpty(),
                            onSelectRoute = { selectedCity = it },
                            onSelectAging = { fardiAgingFilter = it },
                            onToggleGlobalRate = { useGlobalRateOverride = it },
                            onGlobalRateTextChange = { globalRateText = it },
                            onToggleGracePeriod = { applyCreditGracePeriod = it },
                            onToggleIncludeByaj = { includeByajInActions = it },
                            onPrintFardi = {
                                onPrintTakadaFardi(routeLabel, filteredFardiSummaries, fardiKpis, includeByajInActions)
                            },
                            onShareFardiWhatsApp = {
                                onShareTakadaFardi(routeLabel, filteredFardiSummaries, fardiKpis, includeByajInActions)
                            }
                        )
                    }

                    if (filteredFardiSummaries.isEmpty()) {
                        item(key = "fardi_empty") {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, rokadColors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No receivable parties match $routeLabel (${fardiAgingFilter.label}).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredFardiSummaries, key = { "fardi_${it.party.id}" }) { summary ->
                            val isExpanded = summary.party.id in expandedFardiPartyIds
                            ExpandablePartyFardiCard(
                                summary = summary,
                                includeByajInActions = includeByajInActions,
                                effectiveAccess = effectiveAccess,
                                isExpanded = isExpanded,
                                onToggleExpand = {
                                    expandedFardiPartyIds = if (isExpanded) {
                                        expandedFardiPartyIds - summary.party.id
                                    } else {
                                        expandedFardiPartyIds + summary.party.id
                                    }
                                },
                                onOpenKhata = { onSelectParty(summary.party.id) },
                                onEditParty = { editingPartyTarget = it },
                                onWhatsAppReminder = { onSendFardiWhatsAppReminder(summary, includeByajInActions) },
                                onRequestPostByaj = { postByajTarget = summary },
                                onQuickCollect = { quickCollectTarget = summary.party }
                            )
                        }
                    }
                }

                2 -> {
                    item { InterestSimulatorPanel(parties = parties) }
                }

                else -> {
                    item {
                        RemindersTodoPanel(
                            reminders = reminders,
                            onAddReminder = onAddReminder,
                            onToggleDone = onToggleReminderDone,
                            onDelete = onDeleteReminder
                        )
                    }
                }
            }
        }
    }

    if (showAddPartySheet || editingPartyTarget != null) {
        val editing = editingPartyTarget
        AddPartyWithGstinSheet(
            existingParty = editing,
            onDismiss = {
                showAddPartySheet = false
                editingPartyTarget = null
            },
            onSave = { name, nick, phone, gstin, addr, city, state, dealer, type, openBal, days, monthlyRate ->
                onSaveParty(editing?.id, name, nick, phone, gstin, addr, city, state, dealer, type, openBal, days, monthlyRate)
                showAddPartySheet = false
                editingPartyTarget = null
            }
        )
    }

    postByajTarget?.let { target ->
        PostByajConfirmDialog(
            summary = target,
            onDismiss = { postByajTarget = null },
            onConfirm = { narration ->
                onPostByajDebit(target, narration)
                postByajTarget = null
            }
        )
    }

    quickCollectTarget?.let { target ->
        QuickCollectSheet(
            partyName = target.name,
            suggestedAmount = target.currentBalance.coerceAtLeast(0.0),
            onDismiss = { quickCollectTarget = null },
            onConfirm = { amt, mode ->
                onQuickCollectJama(target, amt, mode)
                quickCollectTarget = null
            }
        )
    }
}

@Composable
private fun PurjaCollectionSlipCard(
    party: PartyEntity,
    last3Payments: List<RokadEntryEntity>,
    onOpenKhata: () -> Unit,
    onCollectJama: () -> Unit,
    onWhatsAppUpiReminder: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    val overdue = Formatters.overdueDays(party.lastTransactionAt, party.currentBalance)
    val isReceivable = party.currentBalance > 0.5
    val isPayable = party.currentBalance < -0.5

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, rokadColors.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("purja_slip_card_${party.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Purja Header Strip: Party Name, Market Route, Overdue Pill, Pending Balance
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenKhata)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = party.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        OverdueDaysPill(days = overdue)
                    }
                    Text(
                        text = listOfNotNull(
                            party.cityArea.takeIf { it.isNotBlank() } ?: "Unassigned Route",
                            party.phone.takeIf { it.isNotBlank() }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.formatInr(kotlin.math.abs(party.currentBalance), false),
                        style = TabularAmountStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = when {
                            isReceivable -> rokadColors.jama
                            isPayable -> rokadColors.naam
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        text = when {
                            isReceivable -> "Baki Due"
                            isPayable -> "Payable"
                            else -> "Settled"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)

            // Last 3 Payments History Mini-Table
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(rokadColors.rowAlt)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "LAST 3 PAYMENTS",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (last3Payments.isEmpty()) {
                    Text(
                        text = "No payments recorded yet.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    last3Payments.take(3).forEach { pay ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${Formatters.formatDisplayDate(pay.entryDate).take(6)} · ${pay.paymentMode}",
                                style = TabularSmallStyle.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "+${Formatters.formatInr(pay.amount, false)}",
                                style = TabularSmallStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                color = rokadColors.jama
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)

            // Purja Action Bar: One-Tap WhatsApp + UPI Link | Collect Jama | Open Khata
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onWhatsAppUpiReminder,
                    colors = ButtonDefaults.buttonColors(containerColor = rokadColors.whatsApp),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .height(36.dp)
                        .testTag("purja_whatsapp_upi_${party.id}")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "WhatsApp + UPI",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = onCollectJama,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, rokadColors.jamaBorder),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .testTag("purja_collect_${party.id}")
                ) {
                    Text(
                        text = "+ Collect",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = rokadColors.jama,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = onOpenKhata,
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("purja_open_khata_${party.id}")
                ) {
                    Text(
                        text = "Khata",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun DensePartyTakadaRow(
    party: PartyEntity,
    isAlt: Boolean,
    onClick: () -> Unit,
    onWhatsAppClick: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    val overdue = Formatters.overdueDays(party.lastTransactionAt, party.currentBalance)
    val isReceivable = party.currentBalance > 0.5
    val isPayable = party.currentBalance < -0.5
    val initials = party.name.trim().split(" ").take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifEmpty { "P" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(if (isAlt) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag("party_card_${party.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Avatar Initials
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (isReceivable) rokadColors.jamaTint else if (isPayable) rokadColors.naamTint else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isReceivable) rokadColors.jama else if (isPayable) rokadColors.naam else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Party Name + City/Alias + Overdue Pill
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = party.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                OverdueDaysPill(days = overdue)
            }
            Text(
                text = listOfNotNull(
                    party.cityArea.takeIf { it.isNotBlank() },
                    party.nickname.takeIf { it.isNotBlank() },
                    party.phone.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Right-aligned Balance
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = Formatters.formatInr(kotlin.math.abs(party.currentBalance), false),
                style = TabularAmountStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = when {
                    isReceivable -> rokadColors.jama
                    isPayable -> rokadColors.naam
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = when {
                    isReceivable -> "Due"
                    isPayable -> "Payable"
                    else -> "Settled"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Direct WhatsApp Reminder Icon on Every Row
        IconButton(
            onClick = onWhatsAppClick,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(rokadColors.jamaTint)
        ) {
            Icon(
                Icons.Filled.Share,
                contentDescription = "Send WhatsApp reminder to ${party.name}",
                tint = rokadColors.whatsApp,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun PartyLedgerDetailView(
    party: PartyEntity,
    entries: List<JournalEntryEntity>,
    onBack: () -> Unit,
    onClearAccount: () -> Unit,
    onSendReminder: () -> Unit,
    onExportPdf: () -> Unit,
    onQuickCollectJama: (Double, String) -> Unit
) {
    BackHandler(onBack = onBack)
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var showCollectSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("party_ledger_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(party.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${party.cityArea} · ${party.gstin.ifBlank { party.dealerType }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = Formatters.formatInr(party.currentBalance),
                        style = TabularHeroStyle.copy(fontSize = 16.sp),
                        color = if (party.currentBalance >= 0) rokadColors.jama else rokadColors.naam,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
                HorizontalDivider(color = rokadColors.border)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { showCollectSheet = true },
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).height(40.dp).testTag("party_ledger_collect_jama_button")
                    ) {
                        Text(strings.addJamaBtn, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    if (kotlin.math.abs(party.currentBalance) >= 1.0) {
                        OutlinedButton(
                            onClick = onClearAccount,
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).height(40.dp).testTag("clear_party_account_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear A/c", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onExportPdf,
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.height(40.dp).testTag("party_ledger_pdf_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = "Ledger PDF", modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = onSendReminder,
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "WhatsApp", modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Tabular Running Party Ledger Sheet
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
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text("PARTICULARS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.5f))
                            Text("MOVEMENT", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                            Text("BALANCE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        }
                        HorizontalDivider(color = rokadColors.border)

                        var running = party.openingBalance
                        val rows = entries.map { e ->
                            running += (e.debit - e.credit)
                            e to running
                        }.reversed()

                        if (rows.isEmpty()) {
                            Text(
                                text = "Opening Balance: ${Formatters.formatInr(party.openingBalance)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        } else {
                            rows.forEachIndexed { idx, (entry, bal) ->
                                val isRec = entry.credit > 0.0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .background(if (idx % 2 == 1) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1.5f)) {
                                        Text(entry.narration.ifBlank { entry.voucherType }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(Formatters.formatDisplayDate(entry.entryDate), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        text = "${if (isRec) "-" else "+"}${Formatters.formatInr(if (isRec) entry.credit else entry.debit, false)}",
                                        style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                        color = if (isRec) rokadColors.jama else rokadColors.naam,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = Formatters.formatInr(bal, false),
                                        style = TabularSmallStyle,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (idx < rows.lastIndex) HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCollectSheet) {
        QuickCollectSheet(
            partyName = party.name,
            suggestedAmount = party.currentBalance.coerceAtLeast(0.0),
            onDismiss = { showCollectSheet = false },
            onConfirm = { amt, mode ->
                onQuickCollectJama(amt, mode)
                showCollectSheet = false
            }
        )
    }
}

@Composable
private fun RemindersTodoPanel(
    reminders: List<ReminderTodoEntity>,
    onAddReminder: (String, String, Double, String, String) -> Unit,
    onToggleDone: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit
) {
    val rokadColors = LocalRokadColors.current
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Payment Reminders & Shop To-Do", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = { Text("Enter reminder or shop to-do") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        placeholder = { Text("₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.6f)
                    )
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                val amt = amount.toDoubleOrNull() ?: 0.0
                                onAddReminder(title, "", amt, Formatters.todayIso(), if (amt > 0) "PAYMENT_REMINDER" else "TODO")
                                title = ""
                                amount = ""
                            }
                        },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add reminder")
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                if (reminders.isEmpty()) {
                    Text("No reminders or to-dos yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(14.dp))
                } else {
                    reminders.forEachIndexed { idx, rem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (idx % 2 == 1) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = rem.isCompleted, onCheckedChange = { onToggleDone(rem.id, it) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rem.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        textDecoration = if (rem.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                )
                                if (rem.amount > 0.0) {
                                    Text(Formatters.formatInr(rem.amount, false), style = TabularSmallStyle, color = rokadColors.amber)
                                }
                            }
                            IconButton(onClick = { onDelete(rem.id) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = rokadColors.naam, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (idx < reminders.lastIndex) HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickCollectSheet(
    partyName: String,
    suggestedAmount: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double, String) -> Unit
) {
    var amountText by remember { mutableStateOf(if (suggestedAmount > 0) Formatters.formatQty(suggestedAmount) else "") }
    var mode by remember { mutableStateOf("CASH") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Collect Jama from $partyName", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("CASH", "UPI", "BANK").forEach { m ->
                    FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) }, modifier = Modifier.weight(1f))
                }
            }
            Button(
                onClick = { onConfirm(amountText.toDoubleOrNull() ?: 0.0, mode) },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text("Save Receipt")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddPartyWithGstinSheet(
    existingParty: PartyEntity? = null,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, String, Double, Int, Double) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var name by remember(existingParty?.id) { mutableStateOf(existingParty?.name.orEmpty()) }
    var nickname by remember(existingParty?.id) { mutableStateOf(existingParty?.nickname.orEmpty()) }
    var phone by remember(existingParty?.id) { mutableStateOf(existingParty?.phone.orEmpty()) }
    var gstin by remember(existingParty?.id) { mutableStateOf(existingParty?.gstin.orEmpty()) }
    var address by remember(existingParty?.id) { mutableStateOf(existingParty?.address.orEmpty()) }
    var cityArea by remember(existingParty?.id) { mutableStateOf(existingParty?.cityArea.orEmpty()) }
    var stateName by remember(existingParty?.id) { mutableStateOf(existingParty?.stateName.orEmpty()) }
    var dealerType by remember(existingParty?.id) { mutableStateOf(existingParty?.dealerType ?: "REGULAR") }
    var partyType by remember(existingParty?.id) { mutableStateOf(existingParty?.partyType ?: "CUSTOMER") }
    var openingBal by remember(existingParty?.id) { mutableStateOf(Formatters.formatQty(existingParty?.openingBalance ?: 0.0)) }
    var creditDays by remember(existingParty?.id) { mutableStateOf((existingParty?.creditDaysLimit ?: 15).toString()) }
    var monthlyInterestRate by remember(existingParty?.id) { mutableStateOf(Formatters.formatQty(existingParty?.monthlyInterestRate ?: 1.5)) }
    var gstinStatus by remember { mutableStateOf("") }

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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (existingParty != null) "Edit Party & Takada Terms" else strings.addParty,
                style = MaterialTheme.typography.titleLarge
            )

            // GSTIN Live Mod-36 Checksum + POS State Auto-Fill Row
            val liveGstinCheck = remember(gstin) { GstinValidator.validate(gstin) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = gstin,
                    onValueChange = { raw ->
                        val cleaned = raw.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(15)
                        gstin = cleaned
                        if (cleaned.length == 15) {
                            val check = GstinValidator.validate(cleaned)
                            if (check.stateName.isNotBlank()) stateName = check.stateName
                            if (check.isValid) {
                                dealerType = "REGULAR"
                                gstinStatus = "Valid GSTIN · POS ${check.stateCode} ${check.stateName} (PAN: ${check.pan})"
                            } else {
                                gstinStatus = check.message
                            }
                        } else if (cleaned.isEmpty()) {
                            gstinStatus = ""
                        }
                    },
                    label = { Text(strings.gstin) },
                    singleLine = true,
                    isError = gstin.length == 15 && !liveGstinCheck.isValid,
                    modifier = Modifier.weight(1f).testTag("party_gstin_input")
                )
                Button(
                    onClick = {
                        val check = GstinValidator.validate(gstin)
                        if (check.isValid) {
                            stateName = check.stateName
                            dealerType = "REGULAR"
                            if (address.isBlank()) address = check.stateName
                            gstinStatus = "Verified Checksum · ${check.stateCode}-${check.stateName} (PAN: ${check.pan})"
                        } else {
                            gstinStatus = check.message
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(50.dp).testTag("gstin_autofetch_button")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Verify")
                }
            }
            if (gstinStatus.isNotBlank()) {
                Text(
                    text = gstinStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (liveGstinCheck.isValid) rokadColors.jama else rokadColors.naam
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("CUSTOMER", "SUPPLIER", "BOTH").forEach { type ->
                    FilterChip(selected = partyType == type, onClick = { partyType = type }, label = { Text(type) }, modifier = Modifier.weight(1f))
                }
            }

            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.partyName) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("new_party_name_input"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nickname, onValueChange = { nickname = it }, label = { Text(strings.nicknameAlias) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phone) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cityArea,
                    onValueChange = { cityArea = it },
                    label = { Text("Area / Route") },
                    placeholder = { Text("Market Yard / Station Rd") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("party_area_route_input")
                )
                OutlinedTextField(value = stateName, onValueChange = { stateName = it }, label = { Text("State") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = openingBal,
                    onValueChange = { openingBal = it },
                    label = { Text("Opening (+Due)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1.1f)
                )
                OutlinedTextField(
                    value = creditDays,
                    onValueChange = { creditDays = it },
                    label = { Text("Credit Days") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.75f).testTag("party_credit_days_input")
                )
                OutlinedTextField(
                    value = monthlyInterestRate,
                    onValueChange = { monthlyInterestRate = it },
                    label = { Text("Byaj %/mo") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.75f).testTag("party_byaj_rate_input")
                )
            }
            Button(
                onClick = {
                    onSave(
                        name, nickname, phone, gstin, address, cityArea, stateName, dealerType, partyType,
                        openingBal.toDoubleOrNull() ?: 0.0,
                        creditDays.toIntOrNull() ?: 15,
                        monthlyInterestRate.toDoubleOrNull() ?: 1.5
                    )
                },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_party_button")
            ) {
                Text(strings.saveEntry)
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
