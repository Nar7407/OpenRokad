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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.data.local.entity.ItemEntity
import com.example.domain.util.Code128Encoder
import com.example.domain.util.FootwearUtils
import com.example.domain.util.Formatters
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.MonoNumeralFontFamily
import com.example.ui.theme.localizedFootwearColor
import com.example.ui.theme.localizedSystemText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BarcodeStickerPrintDialog(
    item: ItemEntity,
    shopName: String,
    onDismiss: () -> Unit,
    onPrintPdf: (
        item: ItemEntity,
        copies: Int,
        showShopName: Boolean,
        showMrp: Boolean,
        showRate: Boolean,
        isShoeBoxMode: Boolean,
        selectedSize: String?
    ) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    val sizeStockMap = remember(item.sizeStockJson) { FootwearUtils.parseSizeStock(item.sizeStockJson) }
    val stockedTotal = remember(sizeStockMap) { FootwearUtils.totalPairs(sizeStockMap) }

    var isShoeBoxMode by remember(item.id) { mutableStateOf(item.isFootwearItem) }
    // null means "All Stocked Sizes" (when sizeStockMap is non-empty)
    var selectedSize by remember(item.id) {
        mutableStateOf<String?>(
            if (sizeStockMap.isNotEmpty()) null else FootwearUtils.defaultSizesForGroup(item.footwearGroup).firstOrNull() ?: "8"
        )
    }
    var copiesText by remember(item.id) {
        mutableStateOf(if (item.isFootwearItem && stockedTotal > 0) stockedTotal.coerceAtMost(96).toString() else "12")
    }
    var showShopName by remember { mutableStateOf(true) }
    var showMrp by remember { mutableStateOf(item.mrp > 0.0) }
    var showRate by remember { mutableStateOf(true) }

    val previewSize = selectedSize ?: sizeStockMap.entries.firstOrNull { it.value > 0 }?.key ?: "8"
    val barcodeValue = remember(item, isShoeBoxMode, previewSize) {
        if (isShoeBoxMode) {
            FootwearUtils.shoeBoxBarcode(item.articleNo, item.barcode, item.id, previewSize)
        } else {
            item.barcode.trim().ifBlank {
                "RK${item.id.filter { it.isLetterOrDigit() }.take(8).uppercase()}"
            }
        }
    }
    val modules = remember(barcodeValue) { Code128Encoder.encodeCode128B(barcodeValue) }

    val selectableSizes = remember(sizeStockMap, item.footwearGroup) {
        val base = if (sizeStockMap.isNotEmpty()) sizeStockMap.keys.toList() else FootwearUtils.defaultSizesForGroup(item.footwearGroup)
        base.distinct().sortedBy { it.toIntOrNull() ?: 99 }
    }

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
                    text = if (isShoeBoxMode) {
                        strings.t("Shoe-Box Barcode Labels", "जूता डिब्बा बारकोड स्टिकर")
                    } else {
                        strings.t("Barcode Sticker Print", "बारकोड स्टिकर प्रिंट")
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Mode Toggle: Standard vs Shoe-Box Label
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StickerOptionPill(
                        label = strings.t("Standard Sticker", "सामान्य स्टिकर"),
                        active = !isShoeBoxMode,
                        modifier = Modifier.weight(1f)
                    ) { isShoeBoxMode = false }
                    StickerOptionPill(
                        label = strings.t("Shoe-Box Label", "जूता डिब्बा स्टिकर"),
                        active = isShoeBoxMode,
                        modifier = Modifier.weight(1f).testTag("shoe_box_label_mode_toggle")
                    ) { isShoeBoxMode = true }
                }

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
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (showShopName) {
                            Text(
                                text = shopName.ifBlank { strings.t("OPEN ROKAD", "ओपन रोकड़") }.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isShoeBoxMode) {
                            val titleLine = listOfNotNull(
                                item.brand.takeIf { it.isNotBlank() },
                                item.articleNo.takeIf { it.isNotBlank() }?.let { strings.t("Art: $it", "आर्टिकल: $it") }
                            ).joinToString(" · ").ifBlank { item.name }
                            Text(
                                text = titleLine,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = rokadColors.navyHeader,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            val colorSizeLine = listOfNotNull(
                                item.color.takeIf { it.isNotBlank() }?.let { localizedFootwearColor(it, strings.language) },
                                previewSize.takeIf { it.isNotBlank() }?.let { strings.t("Size: $it", "साइज: $it") }
                            ).joinToString("  |  ")
                            if (colorSizeLine.isNotBlank()) {
                                Text(
                                    text = colorSizeLine,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = rokadColors.jama,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = rokadColors.navyHeader,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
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
                        val unitLabel = localizedSystemText(item.secondaryUnit, strings.language)
                        val priceText = buildString {
                            if (showMrp && item.mrp > 0.0) append(strings.t("MRP ₹${Formatters.formatQty(item.mrp)}", "एमआरपी ₹${Formatters.formatQty(item.mrp)}"))
                            if (showRate) {
                                if (isNotEmpty()) append("  |  ")
                                append(strings.t("Rate ₹${Formatters.formatQty(item.saleRateSecondary)}/$unitLabel", "भाव ₹${Formatters.formatQty(item.saleRateSecondary)}/$unitLabel"))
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

                // Size Picker for Shoe-Box Mode
                if (isShoeBoxMode) {
                    Text(
                        text = strings.t("Select Size(s) to Print", "प्रिंट के लिए साइज चुनें"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (stockedTotal > 0) {
                            val allActive = selectedSize == null
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (allActive) rokadColors.navyHeader else rokadColors.rowAlt,
                                border = BorderStroke(1.dp, if (allActive) rokadColors.navyHeader else rokadColors.border),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        selectedSize = null
                                        copiesText = stockedTotal.coerceAtMost(96).toString()
                                    }
                            ) {
                                Text(
                                    text = strings.t("All Stocked ($stockedTotal)", "सभी स्टॉक ($stockedTotal)"),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (allActive) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                        selectableSizes.forEach { sz ->
                            val qty = sizeStockMap[sz] ?: 0
                            val active = selectedSize == sz
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (active) rokadColors.navyHeader else rokadColors.rowAlt,
                                border = BorderStroke(1.dp, if (active) rokadColors.navyHeader else rokadColors.border),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        selectedSize = sz
                                        if (qty > 0) copiesText = qty.coerceAtMost(96).toString()
                                    }
                            ) {
                                Text(
                                    text = if (sizeStockMap.isNotEmpty()) "$sz [$qty]" else strings.t("Size $sz", "नंबर $sz"),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Quick Copies Presets (hidden when printing exact All Stocked Sizes run)
                if (!(isShoeBoxMode && selectedSize == null && stockedTotal > 0)) {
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
                                    .minimumInteractiveComponentSize()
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
                        label = { Text(strings.t("Sticker Copies (A4 24/sheet)", "स्टिकर प्रतियाँ (ए4 24/शीट)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("barcode_copies_input")
                    )
                }

                HorizontalDivider(color = rokadColors.border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StickerOptionPill(strings.t("Shop Name", "दुकान का नाम"), showShopName, Modifier.weight(1f)) { showShopName = !showShopName }
                    StickerOptionPill(strings.t("MRP", "एमआरपी"), showMrp, Modifier.weight(1f)) { showMrp = !showMrp }
                    StickerOptionPill(strings.t("Sale Rate", "बिक्री भाव"), showRate, Modifier.weight(1f)) { showRate = !showRate }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val count = (copiesText.toIntOrNull() ?: 12).coerceIn(1, 96)
                    onPrintPdf(item, count, showShopName, showMrp, showRate, isShoeBoxMode, if (isShoeBoxMode) selectedSize else null)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.testTag("confirm_print_barcode_pdf_button")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.t("Print Sheet (PDF)", "शीट प्रिंट करें (पीडीएफ)"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.t("Close", "बंद करें")) }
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
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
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
