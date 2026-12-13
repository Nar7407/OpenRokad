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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.PartyEntity
import com.example.domain.model.EffectiveAccess
import com.example.domain.util.Formatters
import com.example.domain.util.OverdueAgingFilter
import com.example.domain.util.PartyFardiSummary
import com.example.domain.util.TakadaFardiKpis
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularAmountStyle
import com.example.ui.theme.TabularMicroStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.ui.theme.localizedSystemText
import com.example.ui.theme.localizedVoucherType

@Composable
fun TakadaFardiKpiGrid(
    kpis: TakadaFardiKpis,
    modifier: Modifier = Modifier
) {
    val rokadColors = LocalRokadColors.current
    val strings = LocalStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("takada_fardi_kpi_grid"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FardiKpiTile(
                title = strings.t("TOTAL RECEIVABLE", "कुल बकाया (लेना)"),
                value = Formatters.formatInr(kpis.totalReceivable, false),
                valueColor = rokadColors.jama,
                tintColor = rokadColors.jamaTint,
                borderColor = rokadColors.jamaBorder,
                modifier = Modifier.weight(1f)
            )
            FardiKpiTile(
                title = strings.t("OVERDUE AMOUNT", "अतिदेय राशि"),
                value = Formatters.formatInr(kpis.overdueAmount, false),
                valueColor = rokadColors.naam,
                tintColor = rokadColors.naamTint,
                borderColor = rokadColors.naamBorder,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FardiKpiTile(
                title = strings.t("CALCULATED BYAJ", "गणना किया ब्याज"),
                value = Formatters.formatInr(kpis.calculatedByaj, false),
                valueColor = rokadColors.amber,
                tintColor = rokadColors.amberTint,
                borderColor = rokadColors.amberBorder,
                modifier = Modifier.weight(1f)
            )
            FardiKpiTile(
                title = strings.t("ACTIVE FARDI PARTIES", "सक्रिय फड़दी पार्टियाँ"),
                value = "${kpis.activeFardiParties}",
                valueColor = rokadColors.navyHeader,
                tintColor = MaterialTheme.colorScheme.surface,
                borderColor = rokadColors.border,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FardiKpiTile(
    title: String,
    value: String,
    valueColor: Color,
    tintColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tintColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = TabularAmountStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun TakadaFardiFiltersAndActionsCard(
    routes: List<String>,
    selectedRoute: String,
    agingFilter: OverdueAgingFilter,
    useGlobalRateOverride: Boolean,
    globalRateText: String,
    applyCreditGracePeriod: Boolean,
    includeByajInActions: Boolean,
    hasActiveParties: Boolean,
    onSelectRoute: (String) -> Unit,
    onSelectAging: (OverdueAgingFilter) -> Unit,
    onToggleGlobalRate: (Boolean) -> Unit,
    onGlobalRateTextChange: (String) -> Unit,
    onToggleGracePeriod: (Boolean) -> Unit,
    onToggleIncludeByaj: (Boolean) -> Unit,
    onPrintFardi: () -> Unit,
    onShareFardiWhatsApp: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    val strings = LocalStrings.current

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
            // Print Takada Fardi + Share Fardi action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPrintFardi,
                    enabled = hasActiveParties,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(38.dp)
                        .testTag("print_takada_fardi_button")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        strings.t("Print Takada Fardi", "तकादा फड़दी प्रिंट"),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
                Button(
                    onClick = onShareFardiWhatsApp,
                    enabled = hasActiveParties,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = rokadColors.whatsApp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(38.dp)
                        .testTag("share_takada_fardi_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        strings.t("Share Fardi", "फड़दी भेजें"),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }

            HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)

            // Route / Area Filter Chips
            if (routes.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.t("ROUTE / AREA", "मार्ग / क्षेत्र"),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(routes) { route ->
                            val active = selectedRoute == route
                            FardiCompactChip(
                                label = if (route == "ALL") strings.t("All Routes", "सभी क्षेत्र") else localizedSystemText(route, strings.language),
                                selected = active,
                                activeColor = rokadColors.navyHeader,
                                onClick = { onSelectRoute(route) }
                            )
                        }
                    }
                }
            }

            // Overdue Aging Filter Chips (All, >0d, 15+d, 30+d, 60+d)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.t("OVERDUE AGING", "बकाया अवधि"),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OverdueAgingFilter.entries) { filter ->
                        val filterLabel = when (filter) {
                            OverdueAgingFilter.ALL -> strings.t("All", "सभी")
                            OverdueAgingFilter.GT_0 -> strings.t(">0d", ">0 दिन")
                            OverdueAgingFilter.D_15 -> strings.t("15+d", "15+ दिन")
                            OverdueAgingFilter.D_30 -> strings.t("30+d", "30+ दिन")
                            OverdueAgingFilter.D_60 -> strings.t("60+d", "60+ दिन")
                        }
                        FardiCompactChip(
                            label = filterLabel,
                            selected = agingFilter == filter,
                            activeColor = if (filter == OverdueAgingFilter.ALL) rokadColors.navyHeader else rokadColors.naam,
                            onClick = { onSelectAging(filter) },
                            testTag = "fardi_aging_${filter.name.lowercase()}"
                        )
                    }
                }
            }

            // Byaj Rate Mode (Per-Party vs Global Override %/mo) + Grace Period & Reminder Toggles
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.t("INTEREST ENGINE", "ब्याज गणना"),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FardiCompactChip(
                        label = strings.t("Per-Party Rate", "पार्टी दर"),
                        selected = !useGlobalRateOverride,
                        activeColor = rokadColors.navyHeader,
                        onClick = { onToggleGlobalRate(false) },
                        testTag = "byaj_mode_per_party"
                    )
                    FardiCompactChip(
                        label = strings.t("Global Rate", "समान दर"),
                        selected = useGlobalRateOverride,
                        activeColor = rokadColors.amber,
                        onClick = { onToggleGlobalRate(true) },
                        testTag = "byaj_mode_global"
                    )
                    Spacer(Modifier.weight(1f))
                    FardiCompactChip(
                        label = if (applyCreditGracePeriod) {
                            strings.t("Grace: ON", "छूट: चालू")
                        } else {
                            strings.t("Grace: OFF", "छूट: बंद")
                        },
                        selected = applyCreditGracePeriod,
                        activeColor = rokadColors.jama,
                        onClick = { onToggleGracePeriod(!applyCreditGracePeriod) },
                        testTag = "byaj_grace_toggle"
                    )
                }

                if (useGlobalRateOverride) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = globalRateText,
                            onValueChange = onGlobalRateTextChange,
                            label = { Text(strings.t("Rate %/mo", "ब्याज %/माह"), fontSize = 11.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .width(108.dp)
                                .testTag("global_byaj_rate_input")
                        )
                        listOf("1.0", "1.5", "2.0", "2.5").forEach { preset ->
                            FardiCompactChip(
                                label = "$preset%",
                                selected = globalRateText == preset,
                                activeColor = rokadColors.amber,
                                onClick = { onGlobalRateTextChange(preset) }
                            )
                        }
                    }
                }

                // Include Byaj toggle for WhatsApp reminder & Print Fardi
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rokadColors.rowAlt, RoundedCornerShape(6.dp))
                        .clickable { onToggleIncludeByaj(!includeByajInActions) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("include_byaj_actions_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(
                            Icons.Filled.Percent,
                            contentDescription = null,
                            tint = if (includeByajInActions) rokadColors.amber else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = strings.t(
                                "Include Interest in WhatsApp Reminder & Print Fardi",
                                "व्हाट्सऐप रिमाइंडर व फड़दी प्रिंट में ब्याज जोड़ें"
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (includeByajInActions) rokadColors.jamaTint else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (includeByajInActions) rokadColors.jamaBorder else rokadColors.border)
                    ) {
                        Text(
                            text = if (includeByajInActions) strings.t("YES", "हाँ") else strings.t("NO", "नहीं"),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = if (includeByajInActions) rokadColors.jama else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FardiCompactChip(
    label: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val rokadColors = LocalRokadColors.current
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (selected) activeColor else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) activeColor else rokadColors.border),
        modifier = Modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun ExpandablePartyFardiCard(
    summary: PartyFardiSummary,
    includeByajInActions: Boolean,
    effectiveAccess: EffectiveAccess,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenKhata: () -> Unit,
    onEditParty: (PartyEntity) -> Unit,
    onWhatsAppReminder: () -> Unit,
    onRequestPostByaj: () -> Unit,
    onQuickCollect: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    val strings = LocalStrings.current
    val isOverdue = summary.maxOverdueDays > 0

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (isOverdue) rokadColors.naamBorder else rokadColors.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fardi_party_card_${summary.party.id}")
    ) {
        Column {
            // Summary Header Row (tap to expand FIFO aging breakdown)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1.35f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = summary.party.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = strings.t("Edit credit terms", "उधार शर्तें बदलें"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onEditParty(summary.party) }
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = rokadColors.rowAlt,
                            border = BorderStroke(0.75.dp, rokadColors.border)
                        ) {
                            Text(
                                text = localizedSystemText(summary.areaOrRoute, strings.language),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        Text(
                            text = strings.t(
                                "Cr ${summary.creditDays}d · ${Formatters.formatQty(summary.effectiveMonthlyRate)}%/m",
                                "उधार ${summary.creditDays} दिन · ${Formatters.formatQty(summary.effectiveMonthlyRate)}%/माह"
                            ),
                            style = TabularMicroStyle.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Text(
                        text = Formatters.formatInr(summary.totalReceivable, false),
                        style = TabularAmountStyle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                        color = rokadColors.jama
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (isOverdue) rokadColors.naamTint else rokadColors.jamaTint,
                            border = BorderStroke(0.75.dp, if (isOverdue) rokadColors.naamBorder else rokadColors.jamaBorder)
                        ) {
                            Text(
                                text = if (isOverdue) {
                                    strings.t("${summary.maxOverdueDays}d overdue", "${summary.maxOverdueDays} दिन अतिदेय")
                                } else {
                                    strings.t("On time", "समय पर")
                                },
                                style = TabularMicroStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                color = if (isOverdue) rokadColors.naam else rokadColors.jama,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        if (summary.calculatedByaj > 0.01) {
                            Text(
                                text = "+${Formatters.formatInr(summary.calculatedByaj, false)} ${strings.t("Interest", "ब्याज")}",
                                style = TabularMicroStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = rokadColors.amber
                            )
                        }
                    }
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) strings.t("Collapse aging", "विवरण बंद करें") else strings.t("Expand aging", "विवरण खोलें"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Expandable Bill-by-Bill FIFO Aging Breakdown
            if (isExpanded) {
                HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rokadColors.rowAlt)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.t("BILL / TYPE", "बिल / प्रकार"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.3f))
                        Text(strings.t("PENDING", "बकाया"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(0.85f))
                        Text(strings.t("OVERDUE", "अतिदेय"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.width(56.dp))
                        Text(strings.t("INTEREST ₹", "ब्याज ₹"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.weight(0.75f))
                    }
                    summary.unpaidBills.forEachIndexed { idx, bill ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (idx % 2 == 1) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.3f)) {
                                Text(
                                    text = localizedSystemText(bill.voucherNumber, strings.language),
                                    style = TabularSmallStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${Formatters.formatDisplayDate(bill.billDateIso)} · ${localizedVoucherType(bill.voucherType, strings.language)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = Formatters.formatInr(bill.pendingAmount, false),
                                style = TabularSmallStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.85f)
                            )
                            Text(
                                text = if (bill.overdueDays > 0) {
                                    strings.t("${bill.overdueDays}d", "${bill.overdueDays} दिन")
                                } else {
                                    strings.t("${bill.ageDays}d*", "${bill.ageDays} दिन*")
                                },
                                style = TabularSmallStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = if (bill.overdueDays > 0) rokadColors.naam else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(56.dp)
                            )
                            Text(
                                text = Formatters.formatInr(bill.byajAmount, false),
                                style = TabularSmallStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                color = if (bill.byajAmount > 0.01) rokadColors.amber else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                        if (idx < summary.unpaidBills.lastIndex) {
                            HorizontalDivider(thickness = 0.5.dp, color = rokadColors.border)
                        }
                    }

                    // FIFO Totals strip
                    HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.t(
                                "${summary.unpaidBills.size} unpaid bill(s) · Overdue ${Formatters.formatInr(summary.overdueAmount, false)}",
                                "${summary.unpaidBills.size} बकाया बिल · अतिदेय ${Formatters.formatInr(summary.overdueAmount, false)}"
                            ),
                            style = TabularMicroStyle.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${strings.t("With Interest", "ब्याज सहित")}: ${Formatters.formatInr(summary.totalWithByaj, false)}",
                            style = TabularSmallStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                            color = rokadColors.navyHeader
                        )
                    }
                }
            }

            // Action Bar: WhatsApp Reminder, + Post Byaj (OWNER/ACCOUNTANT), Collect, Khata
            HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onWhatsAppReminder,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = rokadColors.whatsApp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(34.dp)
                        .testTag("fardi_whatsapp_${summary.party.id}")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (includeByajInActions && summary.calculatedByaj > 0.01) {
                            strings.t("WhatsApp +Int", "व्हाट्सऐप +ब्याज")
                        } else {
                            strings.shareWhatsapp
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }

                if (effectiveAccess.canPostByaj) {
                    OutlinedButton(
                        onClick = onRequestPostByaj,
                        enabled = summary.calculatedByaj > 0.01,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (summary.calculatedByaj > 0.01) rokadColors.amber else rokadColors.border),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(34.dp)
                            .testTag("post_byaj_button_${summary.party.id}")
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = null,
                            tint = if (summary.calculatedByaj > 0.01) rokadColors.amber else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = strings.t("Post Interest", "ब्याज जोड़ें"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (summary.calculatedByaj > 0.01) rokadColors.amber else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = rokadColors.rowAlt,
                        border = BorderStroke(1.dp, rokadColors.border),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                            Text(strings.t("Interest Locked", "ब्याज लॉक"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                OutlinedButton(
                    onClick = onQuickCollect,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, rokadColors.jamaBorder),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = rokadColors.jama, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(strings.t("Collect", "जमा"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = rokadColors.jama)
                }

                IconButton(
                    onClick = onOpenKhata,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Filled.ReceiptLong,
                        contentDescription = strings.t("Open ledger", "खाता खोलें"),
                        tint = rokadColors.navyHeader,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PostByajConfirmDialog(
    summary: PartyFardiSummary,
    onDismiss: () -> Unit,
    onConfirm: (narration: String) -> Unit
) {
    val rokadColors = LocalRokadColors.current
    val strings = LocalStrings.current
    var narration by remember(summary.party.id, strings.language) {
        mutableStateOf(
            strings.t(
                "Interest @ ${Formatters.formatQty(summary.effectiveMonthlyRate)}%/mo on overdue bills (${summary.maxOverdueDays}d)",
                "अतिदेय बिलों (${summary.maxOverdueDays} दिन) पर ${Formatters.formatQty(summary.effectiveMonthlyRate)}%/माह की दर से ब्याज"
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(8.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = strings.t("Post Interest Debit Voucher", "ब्याज डेबिट वाउचर दर्ज करें"),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.t(
                        "Debit ${summary.party.name}'s account and credit Interest Income? This will sync to all shop devices.",
                        "क्या ${summary.party.name} के खाते में ब्याज नामे और ब्याज आय जमा करें? यह सभी उपकरणों पर सिंक हो जाएगा।"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = rokadColors.amberTint,
                    border = BorderStroke(1.dp, rokadColors.amberBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.t("Principal Due", "मूल बकाया"), style = MaterialTheme.typography.labelSmall)
                            Text(Formatters.formatInr(summary.totalReceivable), style = TabularSmallStyle)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                strings.t(
                                    "Interest to Post (@ ${Formatters.formatQty(summary.effectiveMonthlyRate)}%/mo)",
                                    "दर्ज होने वाला ब्याज (${Formatters.formatQty(summary.effectiveMonthlyRate)}%/माह)"
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = rokadColors.amber
                            )
                            Text(Formatters.formatInr(summary.calculatedByaj), style = TabularAmountStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = rokadColors.amber)
                        }
                        HorizontalDivider(thickness = 0.75.dp, color = rokadColors.amberBorder)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.t("New Party Balance", "नया पार्टी शेष"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                            Text(Formatters.formatInr(summary.totalWithByaj), style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold), color = rokadColors.navyHeader)
                        }
                    }
                }
                OutlinedTextField(
                    value = narration,
                    onValueChange = { narration = it },
                    label = { Text(strings.t("Voucher Narration", "वाउचर विवरण")) },
                    singleLine = false,
                    maxLines = 2,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().testTag("post_byaj_narration_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(narration) },
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                modifier = Modifier.testTag("confirm_post_byaj_button")
            ) {
                Text(strings.t("Post Interest (${Formatters.formatInr(summary.calculatedByaj, false)})", "ब्याज दर्ज करें (${Formatters.formatInr(summary.calculatedByaj, false)})"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
