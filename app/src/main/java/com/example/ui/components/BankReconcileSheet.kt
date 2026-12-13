package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.util.BankStatementReconciler
import com.example.domain.util.BankStatementRow
import com.example.domain.util.Formatters
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularAmountStyle
import com.example.ui.theme.TabularMicroStyle
import com.example.ui.theme.TabularSmallStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankReconcileSheet(
    rows: List<BankStatementRow>,
    onDismiss: () -> Unit,
    onPickCsvUri: (Uri) -> Unit,
    onPostRow: (BankStatementRow) -> Unit,
    onPostAllUnmatched: () -> Unit,
    onClearRows: () -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var filterTab by remember { mutableStateOf("UNMATCHED") } // ALL, UNMATCHED, MATCHED

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickCsvUri(uri)
    }

    val summary = remember(rows) { BankStatementReconciler.summarize(rows) }
    val filteredRows = remember(rows, filterTab) {
        when (filterTab) {
            "UNMATCHED" -> rows.filter { !it.isMatched }
            "MATCHED" -> rows.filter { it.isMatched }
            else -> rows
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = rokadColors.navyHeader,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = strings.t("Bank Statement CSV Reconciler", "बैंक विवरण मिलान"),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = strings.t(
                                "SBI · HDFC · ICICI · Axis · Kotak CSV auto-matching",
                                "एसबीआई · एचडीएफसी · आईसीआईसीआई · एक्सिस · कोटक स्वचालित मिलान"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = {
                        csvLauncher.launch(arrayOf("text/*", "text/csv", "application/vnd.ms-excel"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("pick_bank_csv_button")
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.t("Import CSV", "फ़ाइल चुनें"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            }

            if (rows.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = rokadColors.rowAlt,
                    border = BorderStroke(1.dp, rokadColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = strings.t("Auto-Match Bank / UPI Entries Against Rokad", "रोकड़ से बैंक / यूपीआई प्रविष्टियों का स्वचालित मिलान"),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = strings.t(
                                "Upload your downloaded bank statement CSV. Open Rokad automatically matches deposits (Jama) and withdrawals (Naam) within ₹1 and ±3 days, and lets you post missing bank/UPI vouchers in one tap.",
                                "अपना डाउनलोड किया गया बैंक विवरण अपलोड करें। यह ₹1 और ±3 दिनों के भीतर जमा और नामे प्रविष्टियों का स्वतः मिलान करता है तथा छूटे हुए बैंक/यूपीआई वाउचर एक टैप में दर्ज करने की सुविधा देता है।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // Summary KPI Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReconcileKpiTile(strings.t("Matched", "मिलान"), "${summary.matchedCount}", rokadColors.jama, rokadColors.jamaTint, Modifier.weight(1f))
                    ReconcileKpiTile(strings.t("Unmatched", "अमिलान"), "${summary.unmatchedCount}", rokadColors.naam, rokadColors.naamTint, Modifier.weight(1f))
                    ReconcileKpiTile(strings.t("Deposits", "जमा राशि"), Formatters.formatInr(summary.totalDeposits, false), rokadColors.jama, rokadColors.rowAlt, Modifier.weight(1.2f))
                    ReconcileKpiTile(strings.t("Withdrawals", "निकासी"), Formatters.formatInr(summary.totalWithdrawals, false), rokadColors.naam, rokadColors.rowAlt, Modifier.weight(1.2f))
                }

                // Filter Tabs + Bulk Post CTA
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(
                            "UNMATCHED" to strings.t("Unmatched (${summary.unmatchedCount})", "अमिलान (${summary.unmatchedCount})"),
                            "MATCHED" to strings.t("Matched (${summary.matchedCount})", "मिलान (${summary.matchedCount})"),
                            "ALL" to strings.t("All (${summary.totalRows})", "सभी (${summary.totalRows})")
                        ).forEach { (key, label) ->
                            val active = filterTab == key
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (active) rokadColors.navyHeader else rokadColors.rowAlt,
                                border = BorderStroke(1.dp, if (active) rokadColors.navyHeader else rokadColors.border),
                                modifier = Modifier.clickable { filterTab = key }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.5.sp
                                    ),
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if (summary.unmatchedCount > 0) {
                        Button(
                            onClick = onPostAllUnmatched,
                            colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp).testTag("post_all_unmatched_bank_button")
                        ) {
                            Text(
                                text = strings.t("Post All (${summary.unmatchedCount})", "सभी दर्ज करें (${summary.unmatchedCount})"),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                // Rows Table
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, rokadColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 320.dp)
                    ) {
                        itemsIndexed(filteredRows, key = { _, row -> row.id }) { idx, row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (idx % 2 == 1) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.narration,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subLine = buildString {
                                        append(Formatters.formatDisplayDate(row.dateIso))
                                        if (row.reference.isNotBlank()) append(strings.t(" · Ref ${row.reference.take(14)}", " · संदर्भ ${row.reference.take(14)}"))
                                    }
                                    Text(
                                        text = subLine,
                                        style = TabularMicroStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    if (row.isMatched) {
                                        Text(
                                            text = if (row.isPosted) {
                                                strings.t("Posted to Rokad ✓", "रोकड़ में दर्ज ✓")
                                            } else {
                                                strings.t("Matched: ${row.matchedSummary}", "मिलान: ${row.matchedSummary}")
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = rokadColors.jama,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${if (row.isDeposit) "+" else "-"}${Formatters.formatInr(row.amount, false)}",
                                        style = TabularAmountStyle.copy(fontSize = 12.5.sp),
                                        color = if (row.isDeposit) rokadColors.jama else rokadColors.naam
                                    )
                                    if (row.isMatched) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = strings.t("Matched", "मिलान"),
                                            tint = rokadColors.jama,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (row.isDeposit) rokadColors.jamaTint else rokadColors.naamTint,
                                            border = BorderStroke(
                                                1.dp,
                                                (if (row.isDeposit) rokadColors.jama else rokadColors.naam).copy(alpha = 0.45f)
                                            ),
                                            modifier = Modifier
                                                .clickable { onPostRow(row) }
                                                .testTag("post_bank_row_${row.id}")
                                        ) {
                                            Text(
                                                text = if (row.isDeposit) strings.t("+ Post Jama", "+ जमा दर्ज") else strings.t("+ Post Naam", "+ नामे दर्ज"),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                ),
                                                color = if (row.isDeposit) rokadColors.jama else rokadColors.naam,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (idx < filteredRows.lastIndex) {
                                HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(onClick = onClearRows, shape = RoundedCornerShape(6.dp)) {
                        Text(strings.t("Clear List", "सूची साफ़ करें"))
                    }
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(6.dp)) {
                        Text(strings.t("Done", "पूर्ण"))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun ReconcileKpiTile(
    label: String,
    value: String,
    accent: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    val rokadColors = LocalRokadColors.current
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(1.dp, rokadColors.border),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                color = accent,
                maxLines = 1
            )
        }
    }
}
