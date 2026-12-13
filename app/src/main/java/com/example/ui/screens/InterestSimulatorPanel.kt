package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.PartyEntity
import com.example.domain.util.EzyCalculators
import com.example.domain.util.Formatters
import com.example.domain.util.SandboxLedgerLine
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularAmountStyle
import com.example.ui.theme.TabularSmallStyle
import java.util.UUID

/**
 * Mahajani & Simple Interest Sandbox Simulator (tests temporary ledger edits without touching real books)
 * plus built-in Shop Loan EMI Calculator.
 */
@Composable
fun InterestSimulatorPanel(parties: List<PartyEntity>) {
    val rokadColors = LocalRokadColors.current
    val strings = LocalStrings.current
    var isMahajani by remember { mutableStateOf(true) }
    var rateText by remember { mutableStateOf("1.5") } // ₹1.50/100/month or 18% p.a.
    var graceDaysText by remember { mutableStateOf("15") }

    var sandboxLines by remember { mutableStateOf<List<SandboxLedgerLine>>(emptyList()) }

    var newLabel by remember { mutableStateOf("") }
    var newDaysAgo by remember { mutableStateOf("30") }
    var newAmount by remember { mutableStateOf("") }
    var newIsDebit by remember { mutableStateOf(true) }

    // Loan EMI Calculator State
    var loanPrincipal by remember { mutableStateOf("") }
    var loanRate by remember { mutableStateOf("12") }
    var loanMonths by remember { mutableStateOf("12") }

    val simResult = remember(sandboxLines, isMahajani, rateText, graceDaysText) {
        EzyCalculators.simulateInterest(
            entries = sandboxLines,
            isMahajaniMonthly = isMahajani,
            rateInput = rateText.toDoubleOrNull() ?: 0.0,
            graceDays = graceDaysText.toIntOrNull() ?: 0
        )
    }

    val emiResult = remember(loanPrincipal, loanRate, loanMonths) {
        EzyCalculators.calculateLoanEmi(
            principal = loanPrincipal.toDoubleOrNull() ?: 0.0,
            annualRatePercent = loanRate.toDoubleOrNull() ?: 0.0,
            months = loanMonths.toIntOrNull() ?: 12
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Sandbox Interest Simulator Card
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(strings.t("Interest Sandbox Simulator", "ब्याज सिम्युलेटर"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            strings.t(
                                "Test Mahajani or Simple interest safely—real books stay untouched.",
                                "महाजनी या साधारण ब्याज की गणना करें—असली खाता सुरक्षित रहेगा।"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Quick Load From Any Party
                if (parties.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        parties.filter { it.currentBalance > 0 }.take(3).forEach { party ->
                            val overdue = Formatters.overdueDays(party.lastTransactionAt, party.currentBalance).coerceAtLeast(15)
                            OutlinedButton(
                                onClick = {
                                    sandboxLines = listOf(
                                        SandboxLedgerLine(
                                            id = UUID.randomUUID().toString(),
                                            label = "${party.nickname.ifBlank { party.name }} ${strings.t("Bal", "शेष")}",
                                            daysAgo = overdue,
                                            amount = party.currentBalance,
                                            isDebit = true
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(4.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(
                                    "${strings.t("Load", "लोड")} ${party.nickname.ifBlank { party.name }.take(10)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                // Mode Switch: Mahajani vs Simple
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isMahajani) rokadColors.navyHeader else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                isMahajani = true
                                rateText = "1.5"
                            }
                    ) {
                        Text(
                            text = strings.t("Mahajani (₹/100/mo)", "महाजनी (₹/सैकड़ा/माह)"),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isMahajani) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (!isMahajani) rokadColors.navyHeader else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                isMahajani = false
                                rateText = "18"
                            }
                    ) {
                        Text(
                            text = strings.t("Simple (% p.a.)", "साधारण (% वार्षिक)"),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (!isMahajani) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = {
                            Text(
                                if (isMahajani) strings.t("Rate (₹/100/mo)", "दर (₹/सैकड़ा/माह)")
                                else strings.t("Annual Rate (%)", "वार्षिक दर (%)")
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = graceDaysText,
                        onValueChange = { graceDaysText = it },
                        label = { Text(strings.t("Grace Days", "छूट के दिन")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Live Result Strip
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = rokadColors.amberTint,
                    border = BorderStroke(1.dp, rokadColors.amberBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(strings.t("Principal Net", "मूल राशि"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatInr(simResult.principalNet, false), style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                strings.t("Interest (${simResult.effectiveAnnualRate}% p.a.)", "ब्याज (${simResult.effectiveAnnualRate}% वार्षिक)"),
                                style = MaterialTheme.typography.labelSmall,
                                color = rokadColors.amber
                            )
                            Text(Formatters.formatInr(simResult.totalInterest), style = TabularAmountStyle, color = rokadColors.amber)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(strings.t("Total Payable", "कुल देय"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatInr(simResult.totalPayableWithInterest, false), style = TabularAmountStyle, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }

                // Sandbox Temporary Rows
                HorizontalDivider(color = rokadColors.border)
                sandboxLines.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                strings.t(
                                    "${row.daysAgo} days ago · ${if (row.isDebit) "Due (+)" else "Receipt (-)"}",
                                    "${row.daysAgo} दिन पहले · ${if (row.isDebit) "बकाया (+)" else "जमा (-)"}"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            Formatters.formatInr(row.amount, false),
                            style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                            color = if (row.isDebit) rokadColors.naam else rokadColors.jama
                        )
                        IconButton(
                            onClick = { sandboxLines = sandboxLines.filterNot { it.id == row.id } },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = strings.t("Remove line", "पंक्ति हटाएं"), modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // Add Hypothetical Sandbox Row
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newAmount,
                        onValueChange = { newAmount = it },
                        label = { Text(strings.t("Amt ₹", "राशि ₹")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newDaysAgo,
                        onValueChange = { newDaysAgo = it },
                        label = { Text(strings.t("Days", "दिन")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.width(72.dp)
                    )
                    OutlinedButton(
                        onClick = { newIsDebit = !newIsDebit },
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text(if (newIsDebit) strings.t("Due", "बकाया") else strings.t("Receipt", "जमा"))
                    }
                    Button(
                        onClick = {
                            val amt = newAmount.toDoubleOrNull() ?: return@Button
                            sandboxLines = sandboxLines + SandboxLedgerLine(
                                id = UUID.randomUUID().toString(),
                                label = newLabel.ifBlank {
                                    if (newIsDebit) strings.t("Test Sale", "नमूना बिक्री")
                                    else strings.t("Test Payment", "नमूना भुगतान")
                                },
                                daysAgo = newDaysAgo.toIntOrNull() ?: 30,
                                amount = amt,
                                isDebit = newIsDebit
                            )
                            newAmount = ""
                        },
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("add_sandbox_interest_row")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = strings.t("Add test line", "पंक्ति जोड़ें"), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // 2. Built-In Shop Loan EMI Calculator
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.t("Loan EMI Calculator", "ऋण किस्त कैलकुलेटर"), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = loanPrincipal,
                        onValueChange = { loanPrincipal = it },
                        label = { Text(strings.t("Loan ₹", "ऋण ₹")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = loanRate,
                        onValueChange = { loanRate = it },
                        label = { Text(strings.t("Rate %", "दर %")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                    OutlinedTextField(
                        value = loanMonths,
                        onValueChange = { loanMonths = it },
                        label = { Text(strings.t("Months", "माह")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rokadColors.rowAlt, RoundedCornerShape(6.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(strings.t("Monthly EMI", "मासिक किस्त"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatInr(emiResult.monthlyEmi), style = TabularAmountStyle, color = rokadColors.navyHeader)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(strings.t("Interest", "ब्याज"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatInr(emiResult.totalInterest, false), style = TabularSmallStyle, color = rokadColors.naam)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(strings.t("Total Payable", "कुल देय"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatInr(emiResult.totalPayable, false), style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}
