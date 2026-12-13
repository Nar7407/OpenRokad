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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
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
import com.example.domain.util.Formatters
import com.example.domain.util.Gstr2bMatchStatus
import com.example.domain.util.Gstr2bReconcileRow
import com.example.domain.util.Gstr2bReconcileSummary
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularAmountStyle
import com.example.ui.theme.TabularMicroStyle
import com.example.ui.theme.TabularSmallStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Gstr2bReconcileSheet(
    rows: List<Gstr2bReconcileRow>,
    summary: Gstr2bReconcileSummary?,
    onImportFile: (Uri) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    fun statusLabel(status: Gstr2bMatchStatus): String = when (status) {
        Gstr2bMatchStatus.MATCHED -> strings.t("Matched", "मिलान")
        Gstr2bMatchStatus.MISMATCH -> strings.t("Mismatch", "अंतर")
        Gstr2bMatchStatus.MISSING_IN_BOOKS -> strings.t("Missing in Books", "बही में नहीं")
        Gstr2bMatchStatus.EXTRA_IN_BOOKS -> strings.t("Extra in Books", "बही में अतिरिक्त")
    }
    var activeFilter by remember { mutableStateOf<Gstr2bMatchStatus?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportFile(uri)
    }

    val filteredRows = remember(rows, activeFilter) {
        if (activeFilter == null) rows else rows.filter { it.status == activeFilter }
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.t("GSTR-2B ITC Reconciliation", "जीएसटीआर-2बी आईटीसी मिलान"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = strings.t(
                            "Upload GSTN GSTR-2B JSON or CSV to match Purchase Books",
                            "खरीद बही से मिलान हेतु जीएसटीआर-2बी फ़ाइल अपलोड करें"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { filePicker.launch(arrayOf("application/json", "text/*", "text/csv", "*/*")) },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("gstr2b_upload_button")
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.t("Upload", "अपलोड करें"), style = MaterialTheme.typography.labelMedium)
                }
            }

            if (summary != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Gstr2bKpiTile(strings.t("Matched", "मिलान"), summary.matchedCount.toString(), rokadColors.jama, Modifier.weight(1f))
                    Gstr2bKpiTile(strings.t("Mismatch", "अंतर"), summary.mismatchCount.toString(), rokadColors.amber, Modifier.weight(1f))
                    Gstr2bKpiTile(strings.t("Missing", "अनुपलब्ध"), summary.missingInBooksCount.toString(), rokadColors.naam, Modifier.weight(1f))
                    Gstr2bKpiTile(strings.t("Extra", "अतिरिक्त"), summary.extraInBooksCount.toString(), rokadColors.navyHeader, Modifier.weight(1f))
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = rokadColors.rowAlt,
                    border = BorderStroke(1.dp, rokadColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(strings.t("PORTAL 2B ITC", "पोर्टल 2बी आईटीसी"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatInr(summary.portalTotalItc), style = TabularAmountStyle, color = rokadColors.jama)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(strings.t("BOOKS ITC", "बही आईटीसी"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatInr(summary.booksTotalItc), style = TabularAmountStyle, color = rokadColors.navyHeader)
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item(key = "all") {
                        Gstr2bFilterChip(strings.t("All (${rows.size})", "सभी (${rows.size})"), activeFilter == null) { activeFilter = null }
                    }
                    items(Gstr2bMatchStatus.entries, key = { it.name }) { status ->
                        val count = rows.count { it.status == status }
                        Gstr2bFilterChip("${statusLabel(status)} ($count)", activeFilter == status) {
                            activeFilter = if (activeFilter == status) null else status
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, rokadColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyColumn(modifier = Modifier.heightIn(max = 310.dp)) {
                        items(filteredRows, key = { it.id }) { row ->
                            val badgeColor = when (row.status) {
                                Gstr2bMatchStatus.MATCHED -> rokadColors.jama
                                Gstr2bMatchStatus.MISMATCH -> rokadColors.amber
                                Gstr2bMatchStatus.MISSING_IN_BOOKS -> rokadColors.naam
                                Gstr2bMatchStatus.EXTRA_IN_BOOKS -> rokadColors.navyHeader
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${row.invoiceNumber} · ${row.supplierName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = badgeColor.copy(alpha = 0.14f),
                                        border = BorderStroke(0.75.dp, badgeColor.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = statusLabel(row.status),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${row.supplierGstin.ifBlank { strings.t("No GSTIN", "जीएसटीआईएन नहीं") }} · ${row.invoiceDate}",
                                        style = TabularMicroStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = strings.t(
                                            "2B Tax: ${Formatters.formatInr(row.portalTax, false)} | Books: ${Formatters.formatInr(row.bookTax, false)}",
                                            "2बी कर: ${Formatters.formatInr(row.portalTax, false)} | बही: ${Formatters.formatInr(row.bookTax, false)}"
                                        ),
                                        style = TabularMicroStyle.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (row.varianceNote.isNotBlank()) {
                                    Text(
                                        text = row.varianceNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onClear,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text(strings.t("Clear", "साफ़ करें")) }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text(strings.t("Done", "पूर्ण")) }
                }
            } else {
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
                        Text(strings.t("How GSTR-2B Reconciliation works", "जीएसटीआर-2बी मिलान कैसे काम करता है"), style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = strings.t(
                                "Download your monthly GSTR-2B JSON or CSV from the GST Portal and tap Upload above. Open Rokad matches Supplier GSTIN + Invoice Number against your Purchase Book and highlights Matched, Mismatch, Missing in Books, and Extra in Books bills.",
                                "जीएसटी पोर्टल से अपनी मासिक जीएसटीआर-2बी फ़ाइल डाउनलोड करें और ऊपर अपलोड पर टैप करें। यह सप्लायर जीएसटीआईएन व बिल नंबर का आपकी खरीद बही से मिलान करके मिलान, अंतर, बही में नहीं और अतिरिक्त बिल दर्शाता है।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun Gstr2bKpiTile(label: String, value: String, accent: Color, modifier: Modifier) {
    val rokadColors = LocalRokadColors.current
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color.White,
        border = BorderStroke(1.dp, rokadColors.border),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp), color = accent)
        }
    }
}

@Composable
private fun Gstr2bFilterChip(label: String, active: Boolean, onClick: () -> Unit) {
    val rokadColors = LocalRokadColors.current
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (active) rokadColors.navyHeader else rokadColors.rowAlt,
        border = BorderStroke(1.dp, if (active) rokadColors.navyHeader else rokadColors.border),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}
