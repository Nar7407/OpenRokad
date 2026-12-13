package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ShopSettings
import com.example.domain.repository.DataHealthReport
import com.example.domain.util.EzyCalculators
import com.example.domain.util.Formatters
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularAmountStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.ui.theme.localizedSystemText

/**
 * Data Health, Ledger Recompile, Audit & Year-End Carry Forward panel under More.
 */
@Composable
fun DataHealthPanel(
    settings: ShopSettings,
    report: DataHealthReport?,
    pendingSyncCount: Int,
    onRunAudit: () -> Unit,
    onRecompileLedger: () -> Unit,
    onYearEndCarryForward: (nextFinancialYear: String) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var showCarryForwardConfirm by remember { mutableStateOf(false) }

    val nextFy = remember(settings.financialYear) {
        val startYear = settings.financialYear.take(4).toIntOrNull() ?: 2026
        val nextStart = startYear + 1
        val nextEndShort = (nextStart + 1) % 100
        "%04d-%02d".format(nextStart, nextEndShort)
    }

    LaunchedEffect(settings.activeCompanyId) {
        if (report == null) onRunAudit()
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Live Audit Summary Header Card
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (report?.isHealthy == true) Icons.Filled.CheckCircle else Icons.Filled.HealthAndSafety,
                            contentDescription = null,
                            tint = if (report?.isHealthy == true) rokadColors.jama else rokadColors.navyHeader,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(strings.t("Data Health & Audit", "डेटा स्वास्थ्य व ऑडिट"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = strings.t(
                                    "Active FY ${settings.financialYear} · Sync Queue: $pendingSyncCount pending",
                                    "सक्रिय वित्तीय वर्ष ${settings.financialYear} · सिंक कतार: $pendingSyncCount लंबित"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (report?.isHealthy == true) rokadColors.jamaTint else rokadColors.naamTint
                    ) {
                        Text(
                            text = when {
                                report == null -> strings.t("SCANNING", "जाँच जारी")
                                report.isHealthy -> strings.t("ALL HEALTHY", "सभी सही")
                                else -> strings.t("${report.issues.size} ISSUES", "${report.issues.size} समस्याएँ")
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (report?.isHealthy == true) rokadColors.jama else rokadColors.naam,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (report != null) {
                    HorizontalDivider(color = rokadColors.border)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HealthMetricTile(
                            label = strings.t("Cash Delta", "नकद अंतर"),
                            value = Formatters.formatInr(report.cashMismatchDelta, false),
                            isOk = report.cashMismatchDelta <= 0.05,
                            modifier = Modifier.weight(1f)
                        )
                        HealthMetricTile(
                            label = strings.t("Party Drift", "पार्टी अंतर"),
                            value = "${report.partyDriftCount}",
                            isOk = report.partyDriftCount == 0,
                            modifier = Modifier.weight(1f)
                        )
                        HealthMetricTile(
                            label = strings.t("Neg. Stock", "ऋण स्टॉक"),
                            value = "${report.negativeStockCount}",
                            isOk = report.negativeStockCount == 0,
                            modifier = Modifier.weight(1f)
                        )
                        HealthMetricTile(
                            label = strings.t("HSN/GSTIN", "एचएसएन/जीएसटी"),
                            value = "${report.missingHsnCount + report.missingGstinCount}",
                            isOk = (report.missingHsnCount + report.missingGstinCount) == 0,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = strings.t("MISTAKE FINDER SCAN", "त्रुटि खोज जाँच"),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().testTag("mistake_finder_metrics_row"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HealthMetricTile(
                            label = strings.t("Neg. Cash Days", "ऋण नकद दिन"),
                            value = "${report.negativeCashDayCount}",
                            isOk = report.negativeCashDayCount == 0,
                            modifier = Modifier.weight(1f)
                        )
                        HealthMetricTile(
                            label = strings.t("Zero-Rate Bills", "शून्य-दर बिल"),
                            value = "${report.zeroBillCount}",
                            isOk = report.zeroBillCount == 0,
                            modifier = Modifier.weight(1f)
                        )
                        HealthMetricTile(
                            label = strings.t("Duplicate Bills", "डुप्लिकेट बिल"),
                            value = "${report.duplicateVoucherCount}",
                            isOk = report.duplicateVoucherCount == 0,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onRunAudit,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("run_data_health_audit_button")
                    ) {
                        Icon(Icons.Filled.HealthAndSafety, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.t("Run Audit", "ऑडिट चलाएँ"), style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = onRecompileLedger,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(42.dp).testTag("recompile_ledger_button")
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.t("Recompile", "बही सुधारें"), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // 2. Detailed Issue List (or Clean Ledger confirmation)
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
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.t("AUDIT FINDINGS", "ऑडिट निष्कर्ष"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    Text(
                        text = strings.t("Events: ${report?.totalSyncEvents ?: 0}", "इवेंट्स: ${report?.totalSyncEvents ?: 0}"),
                        style = TabularSmallStyle.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider(color = rokadColors.border)

                val issues = report?.issues.orEmpty()
                if (issues.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = rokadColors.jama, modifier = Modifier.size(18.dp))
                        Text(
                            text = strings.t(
                                "Cash-in-Hand, Party Ledgers, Stock, and GST/HSN checks passed with zero discrepancies.",
                                "नकद रोकड़, पार्टी खाते, स्टॉक और जीएसटी/एचएसएन की जाँच बिना किसी अंतर के पूर्ण हुई।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    issues.forEachIndexed { idx, issue ->
                        val isError = issue.severity == "ERROR"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (idx % 2 == 1) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = if (isError) rokadColors.naam else rokadColors.amber,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.t(
                                        issue.title,
                                        issue.titleHi.ifBlank { localizedSystemText(issue.title, strings.language) }
                                    ),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = strings.t(
                                        issue.detail,
                                        issue.detailHi.ifBlank { localizedSystemText(issue.detail, strings.language) }
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (idx < issues.lastIndex) HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                    }
                }
            }
        }

        // 3. Year-End Carry Forward (FY Rollover)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.t("Year-End Carry Forward (FY Rollover)", "वार्षिक बही आगे ले जाना (वित्तीय वर्ष बदलाव)"), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = strings.t(
                        "Freeze FY ${settings.financialYear} books and open FY $nextFy carrying forward Closing Cash-in-Hand (${Formatters.formatInr(report?.cashExpected ?: settings.baseOpeningCash)}), all Party Closing Balances, and Active Stock quantities with full sync log parity.",
                        "वित्तीय वर्ष ${settings.financialYear} की बही लॉक करें और अंतिम रोकड़ शेष (${Formatters.formatInr(report?.cashExpected ?: settings.baseOpeningCash)}), सभी पार्टियों का अंतिम शेष व सक्रिय स्टॉक मात्रा के साथ नया वित्तीय वर्ष $nextFy शुरू करें।"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { showCarryForwardConfirm = true },
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(44.dp).testTag("year_end_carry_forward_button")
                ) {
                    Icon(Icons.Filled.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.t("Carry Forward to FY $nextFy", "वित्तीय वर्ष $nextFy में आगे ले जाएँ"))
                }
            }
        }

        // 4. Statutory System Account Heads & GST Slabs Reference
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(strings.t("System Statutory Defaults", "प्रणाली के मानक खाते व कर"), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = strings.t(
                        "GST Slabs: ${EzyCalculators.standardGstSlabs.joinToString(" · ") { "${it.toInt()}%" }} + RCM",
                        "जीएसटी स्लैब: ${EzyCalculators.standardGstSlabs.joinToString(" · ") { "${it.toInt()}%" }} + आरसीएम"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${strings.t("Account Heads", "खाता शीर्षक")}: ${EzyCalculators.standardAccountHeads.joinToString(", ") { localizedSystemText(it, strings.language) }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showCarryForwardConfirm) {
        AlertDialog(
            onDismissRequest = { showCarryForwardConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(8.dp),
            title = { Text(strings.t("Carry Forward to FY $nextFy?", "वित्तीय वर्ष $nextFy में आगे ले जाएँ?")) },
            text = {
                Text(
                    strings.t(
                        "This will freeze FY ${settings.financialYear} up to today and create a fresh company ledger for FY $nextFy with carried-forward Closing Cash, Party Balances, and Stock.",
                        "इससे वित्तीय वर्ष ${settings.financialYear} आज तक लॉक हो जाएगा और अंतिम रोकड़, पार्टी शेष व स्टॉक के साथ वित्तीय वर्ष $nextFy की नई बही बन जाएगी।"
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCarryForwardConfirm = false
                        onYearEndCarryForward(nextFy)
                    },
                    shape = RoundedCornerShape(6.dp)
                ) { Text(strings.t("Confirm Carry Forward", "पुष्टि करें व आगे ले जाएँ")) }
            },
            dismissButton = {
                TextButton(onClick = { showCarryForwardConfirm = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun HealthMetricTile(
    label: String,
    value: String,
    isOk: Boolean,
    modifier: Modifier = Modifier
) {
    val rokadColors = LocalRokadColors.current
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isOk) rokadColors.jamaTint else rokadColors.naamTint,
        border = BorderStroke(1.dp, rokadColors.border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(
                text = value,
                style = TabularAmountStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = if (isOk) rokadColors.jama else rokadColors.naam,
                maxLines = 1
            )
        }
    }
}
