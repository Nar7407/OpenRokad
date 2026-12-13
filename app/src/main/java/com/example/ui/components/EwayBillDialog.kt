package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.entity.InvoiceEntity
import com.example.domain.util.Formatters
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularAmountStyle

@Composable
fun EwayBillDialog(
    invoice: InvoiceEntity,
    onDismiss: () -> Unit,
    onExportJson: (transporterName: String, transporterId: String, vehicleNo: String, distanceKm: Int) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var transporterName by remember { mutableStateOf("") }
    var transporterId by remember { mutableStateOf("") }
    var vehicleNo by remember { mutableStateOf("") }
    var distanceText by remember { mutableStateOf("50") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.LocalShipping, contentDescription = null, tint = rokadColors.navyHeader, modifier = Modifier.size(20.dp))
                    Column {
                        Text(strings.t("Generate E-Way Bill JSON", "ई-वे बिल फ़ाइल बनाएँ"), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = "${invoice.invoiceNumber} · ${invoice.partyName} · ${Formatters.formatInr(invoice.grandTotal)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.t("NIC Portal Format v1.0.0420", "एनआईसी पोर्टल प्रारूप"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatInr(invoice.grandTotal), style = TabularAmountStyle, color = rokadColors.jama)
                    }
                }

                OutlinedTextField(
                    value = transporterName,
                    onValueChange = { transporterName = it },
                    label = { Text(strings.t("Transporter / Transport Name", "ट्रांसपोर्टर / ट्रांसपोर्ट का नाम")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("eway_transporter_name_input")
                )
                OutlinedTextField(
                    value = transporterId,
                    onValueChange = { transporterId = it.uppercase().take(15) },
                    label = { Text(strings.t("Transporter GSTIN / ID (optional)", "ट्रांसपोर्टर जीएसटीआईएन / आईडी (वैकल्पिक)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth().testTag("eway_transporter_id_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = vehicleNo,
                        onValueChange = { vehicleNo = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12) },
                        label = { Text(strings.t("Vehicle No (MH12AB1234)", "वाहन संख्या")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.weight(1.4f).testTag("eway_vehicle_no_input")
                    )
                    OutlinedTextField(
                        value = distanceText,
                        onValueChange = { distanceText = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text(strings.t("Dist (km)", "दूरी (किमी)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.9f).testTag("eway_distance_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) { Text(strings.cancel) }
                    Button(
                        onClick = {
                            onExportJson(
                                transporterName.trim(),
                                transporterId.trim(),
                                vehicleNo.trim(),
                                distanceText.toIntOrNull()?.coerceAtLeast(1) ?: 10
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1.3f).height(42.dp).testTag("eway_export_json_button")
                    ) {
                        Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(strings.t("Export JSON", "फ़ाइल निर्यात करें"))
                    }
                }
            }
        }
    }
}
