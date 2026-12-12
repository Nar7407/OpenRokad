package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.ItemEntity
import com.example.domain.util.Code128Encoder
import com.example.domain.util.Formatters
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.MonoNumeralFontFamily

@Composable
fun BarcodeStickerPrintDialog(
    item: ItemEntity,
    shopName: String,
    onDismiss: () -> Unit,
    onPrintPdf: (item: ItemEntity, copies: Int, showShopName: Boolean, showMrp: Boolean, showRate: Boolean) -> Unit
) {
    val rokadColors = LocalRokadColors.current
    var copiesText by remember { mutableStateOf("12") }
    var showShopName by remember { mutableStateOf(true) }
    var showMrp by remember { mutableStateOf(item.mrp > 0.0) }
    var showRate by remember { mutableStateOf(true) }

    val barcodeValue = remember(item) {
        item.barcode.trim().ifBlank {
            "RK${item.id.filter { it.isLetterOrDigit() }.take(8).uppercase()}"
        }
    }
    val modules = remember(barcodeValue) { Code128Encoder.encodeCode128B(barcodeValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Filled.QrCode2,
                    contentDescription = null,
                    tint = rokadColors.navyHeader,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Barcode Sticker Print",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Live Crisp Code 128B Sticker Preview Card
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, rokadColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (showShopName) {
                            Text(
                                text = shopName.ifBlank { "OPEN ROKAD" }.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = rokadColors.navyHeader,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(2.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .background(Color.White)
                        ) {
                            val modW = size.width / modules.size.coerceAtLeast(1)
                            for (i in modules.indices) {
                                if (modules[i]) {
                                    drawRect(
                                        color = Color(0xFF0F172A),
                                        topLeft = Offset(i * modW, 0f),
                                        size = Size(modW + 0.4f, size.height)
                                    )
                                }
                            }
                        }
                        Text(
                            text = barcodeValue,
                            fontFamily = MonoNumeralFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = rokadColors.navyHeader
                        )
                        val priceText = buildString {
                            if (showMrp && item.mrp > 0.0) append("MRP ₹${Formatters.formatQty(item.mrp)}")
                            if (showRate) {
                                if (isNotEmpty()) append("  |  ")
                                append("Rate ₹${Formatters.formatQty(item.saleRateSecondary)}/${item.secondaryUnit}")
                            }
                        }
                        if (priceText.isNotBlank()) {
                            Text(
                                text = priceText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = rokadColors.navyHeader
                            )
                        }
                    }
                }

                // Quick Copies Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(6, 12, 24, 48).forEach { preset ->
                        val active = copiesText == preset.toString()
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (active) rokadColors.navyHeader else rokadColors.rowAlt,
                            border = BorderStroke(1.dp, if (active) rokadColors.navyHeader else rokadColors.border),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { copiesText = preset.toString() }
                        ) {
                            Text(
                                text = "$preset",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 7.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = copiesText,
                    onValueChange = { copiesText = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Sticker Copies (A4 24/sheet)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("barcode_copies_input")
                )

                HorizontalDivider(color = rokadColors.border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StickerOptionPill("Shop Name", showShopName, Modifier.weight(1f)) { showShopName = !showShopName }
                    StickerOptionPill("MRP", showMrp, Modifier.weight(1f)) { showMrp = !showMrp }
                    StickerOptionPill("Sale Rate", showRate, Modifier.weight(1f)) { showRate = !showRate }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val count = (copiesText.toIntOrNull() ?: 12).coerceIn(1, 96)
                    onPrintPdf(item, count, showShopName, showMrp, showRate)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.testTag("confirm_print_barcode_pdf_button")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Print Sheet (PDF)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun StickerOptionPill(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val rokadColors = LocalRokadColors.current
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (active) rokadColors.jamaTint else rokadColors.rowAlt,
        border = BorderStroke(1.dp, if (active) rokadColors.jama else rokadColors.border),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (active) rokadColors.jama else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            maxLines = 1
        )
    }
}
