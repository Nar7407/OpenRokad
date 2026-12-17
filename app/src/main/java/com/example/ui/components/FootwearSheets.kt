package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.util.BillLineDraft
import com.example.domain.util.FootwearUtils
import com.example.domain.util.Formatters
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularSmallStyle
import com.example.ui.theme.localizedFootwearColor
import com.example.ui.theme.localizedFootwearGroup

/**
 * Unified payload for saving or creating stock items (standard kirana/general OR footwear size-matrix).
 * Avoids hitting Kotlin's 22-parameter lambda limit while preserving 100% compatibility with general items.
 */
data class StockItemFormPayload(
    val existingId: String? = null,
    val name: String,
    val hindiName: String,
    val barcode: String,
    val hsnCode: String,
    val primaryUnit: String,
    val secondaryUnit: String,
    val conversionFactor: Double,
    val saleRatePrimary: Double,
    val saleRateSecondary: Double,
    val purchaseRateSecondary: Double,
    val gstRatePercent: Double,
    val stockInSecondaryUnits: Double,
    val lowStockThreshold: Double,
    val godownName: String,
    val isTaxInclusive: Boolean = false,
    val wholesaleRate: Double = 0.0,
    val mrp: Double = 0.0,
    val trackSerials: Boolean = false,
    val isServiceItem: Boolean = false,
    val isFixedAsset: Boolean = false,
    val gstSlabThreshold: Double = 0.0,
    val gstRateAboveThreshold: Double = 0.0,
    val brand: String = "",
    val articleNo: String = "",
    val color: String = "",
    val footwearGroup: String = "",
    val sizeStockJson: String = "",
    val pairsPerCarton: Int = 12
)

/**
 * Reusable additive "Footwear Size Matrix" section for both Stock & Godown item modal
 * and Inline Naya Maal sheet inside Sales/Purchase Billing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FootwearItemMatrixSection(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    brand: String,
    onBrandChange: (String) -> Unit,
    articleNo: String,
    onArticleNoChange: (String) -> Unit,
    color: String,
    onColorChange: (String) -> Unit,
    footwearGroup: String,
    onFootwearGroupChange: (String) -> Unit,
    pairsPerCarton: Int,
    onPairsPerCartonChange: (Int) -> Unit,
    sizeStock: Map<String, Int>,
    onSizeStockChange: (Map<String, Int>) -> Unit,
    footwearGstSlabActive: Boolean,
    onToggleFootwearGstSlab: (Boolean) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var activePreset by remember { mutableStateOf("6x10") }
    var showAllSizes by remember { mutableStateOf(false) }

    val visibleSizes = remember(activePreset, showAllSizes, footwearGroup, sizeStock) {
        val base = when {
            showAllSizes -> FootwearUtils.ALL_UK_SIZES
            activePreset.isNotBlank() -> FootwearUtils.sizesForPreset(activePreset) ?: FootwearUtils.defaultSizesForGroup(footwearGroup)
            else -> FootwearUtils.defaultSizesForGroup(footwearGroup)
        }
        val extra = sizeStock.filterValues { it > 0 }.keys
        (base + extra).distinct().sortedBy { it.toIntOrNull() ?: 99 }
    }

    val totalPairs = remember(sizeStock) { FootwearUtils.totalPairs(sizeStock) }
    val cartonEq = if (pairsPerCarton > 0) totalPairs.toDouble() / pairsPerCarton.toDouble() else 0.0

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (enabled) rokadColors.navyHeader.copy(alpha = 0.06f) else rokadColors.rowAlt,
        border = BorderStroke(1.dp, if (enabled) rokadColors.navyHeader.copy(alpha = 0.45f) else rokadColors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.t("Footwear Size Matrix", "फुटवियर साइज मैट्रिक्स"),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = rokadColors.navyHeader
                    )
                    Text(
                        text = strings.t(
                            "Optional · Brand, Article No., Color & UK Size stock grid",
                            "वैकल्पिक · ब्रांड, आर्टिकल नं., रंग व साइज स्टॉक ग्रिड"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onEnabledChange,
                    modifier = Modifier.testTag("footwear_matrix_toggle")
                )
            }

            if (enabled) {
                HorizontalDivider(color = rokadColors.border)

                // Brand + quick chips
                OutlinedTextField(
                    value = brand,
                    onValueChange = onBrandChange,
                    label = { Text(strings.t("Brand", "ब्रांड")) },
                    placeholder = { Text(strings.t("e.g. VKC Pride, Paragon, Relaxo", "उदा. वीकेसी प्राइड, पैरागॉन, रिलैक्सो")) },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth().testTag("footwear_brand_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FootwearUtils.COMMON_BRANDS.forEach { presetBrand ->
                        val active = brand.equals(presetBrand, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = if (active) rokadColors.navyHeader else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (active) rokadColors.navyHeader else rokadColors.border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onBrandChange(presetBrand) }
                        ) {
                            Text(
                                text = presetBrand,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Article No. + Color
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = articleNo,
                        onValueChange = onArticleNoChange,
                        label = { Text(strings.t("Article No.", "आर्टिकल नं.")) },
                        placeholder = { Text(strings.t("e.g. GP-402", "उदा. GP-402")) },
                        singleLine = true,
                        shape = RoundedCornerShape(6.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.weight(1f).testTag("footwear_article_input")
                    )
                    OutlinedTextField(
                        value = color,
                        onValueChange = onColorChange,
                        label = { Text(strings.t("Color", "रंग")) },
                        placeholder = { Text(strings.t("Black / Tan", "काला / टैन")) },
                        singleLine = true,
                        shape = RoundedCornerShape(6.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.weight(1f).testTag("footwear_color_input")
                    )
                }

                // Quick Color chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FootwearUtils.COMMON_COLORS.forEach { presetColor ->
                        val active = color.equals(presetColor, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = if (active) rokadColors.navyHeader else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (active) rokadColors.navyHeader else rokadColors.border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onColorChange(presetColor) }
                        ) {
                            Text(
                                text = localizedFootwearColor(presetColor, strings.language),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Footwear Group selector
                Text(
                    text = strings.t("Category Group", "वर्ग"),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    FootwearUtils.FOOTWEAR_GROUPS.forEach { grp ->
                        val selected = (footwearGroup.ifBlank { "General" }).equals(grp, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onFootwearGroupChange(grp)
                                when (grp) {
                                    "Gents" -> { activePreset = "6x10"; showAllSizes = false }
                                    "Ladies" -> { activePreset = "4x8"; showAllSizes = false }
                                    "Kids" -> { activePreset = "1x5"; showAllSizes = false }
                                }
                            },
                            label = {
                                Text(
                                    localizedFootwearGroup(grp, strings.language),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Pairs per Carton + Footwear GST Slab quick toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.t("Pairs / Carton", "जोड़ी / पेटी"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(12, 24, 36).forEach { pack ->
                            val selected = pairsPerCarton == pack
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = if (selected) rokadColors.navyHeader else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, if (selected) rokadColors.navyHeader else rokadColors.border),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onPairsPerCartonChange(pack) }
                            ) {
                                Text(
                                    text = "$pack " + strings.t("Pairs", "जोड़ी"),
                                    style = TabularSmallStyle.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // One-click Footwear GST Slab Rule
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (footwearGstSlabActive) rokadColors.jamaTint else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (footwearGstSlabActive) rokadColors.jamaBorder else rokadColors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { onToggleFootwearGstSlab(!footwearGstSlabActive) }
                        .testTag("footwear_gst_slab_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.t("Footwear GST Slab", "फुटवियर जीएसटी स्लैब"),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (footwearGstSlabActive) rokadColors.jama else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.t("≤ ₹1,000 → 5% GST · > ₹1,000 → 18% GST", "≤ ₹1,000 → 5% जीएसटी · > ₹1,000 → 18% जीएसटी"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (footwearGstSlabActive) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = strings.t("Enabled", "सक्रिय"),
                                tint = rokadColors.jama,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Size-Run Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.t("Size-Wise Opening Pairs", "साइज-वार प्रारंभिक जोड़ी"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = rokadColors.navyHeader
                    )
                    Text(
                        text = strings.t(
                            "Total: $totalPairs Pairs (${Formatters.formatQty(cartonEq)} Ctn)",
                            "कुल: $totalPairs जोड़ी (${Formatters.formatQty(cartonEq)} पेटी)"
                        ),
                        style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                        color = rokadColors.jama
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("6x10", "4x8", "1x5", "6x11").forEach { presetKey ->
                        val active = !showAllSizes && activePreset == presetKey
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = if (active) rokadColors.navyHeader else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (active) rokadColors.navyHeader else rokadColors.border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { activePreset = presetKey; showAllSizes = false }
                                .testTag("size_preset_$presetKey")
                        ) {
                            Text(
                                text = presetKey.replace("x", "×"),
                                style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = if (showAllSizes) rokadColors.navyHeader else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (showAllSizes) rokadColors.navyHeader else rokadColors.border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { showAllSizes = !showAllSizes }
                    ) {
                        Text(
                            text = strings.t("All 1–13", "सभी 1–13"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (showAllSizes) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Compact Size Grid (4 cells per row)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    visibleSizes.chunked(4).forEach { rowSizes ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowSizes.forEach { sz ->
                                val qty = sizeStock[sz] ?: 0
                                SizeQtyCell(
                                    sizeLabel = sz,
                                    qty = qty,
                                    onQtyChange = { newQty ->
                                        val updated = sizeStock.toMutableMap()
                                        if (newQty <= 0) updated.remove(sz) else updated[sz] = newQty
                                        onSizeStockChange(updated)
                                    },
                                    modifier = Modifier.weight(1f).testTag("size_matrix_input_$sz")
                                )
                            }
                            repeat(4 - rowSizes.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SizeQtyCell(
    sizeLabel: String,
    qty: Int,
    onQtyChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var text by remember(qty) { mutableStateOf(if (qty == 0) "" else qty.toString()) }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (qty > 0) rokadColors.jamaTint else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (qty > 0) rokadColors.jamaBorder else rokadColors.border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = strings.t("Size $sizeLabel", "नंबर $sizeLabel"),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (qty > 0) rokadColors.jama else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() }.take(4)
                        text = cleaned
                        onQtyChange(cleaned.toIntOrNull() ?: 0)
                    },
                    singleLine = true,
                    textStyle = TabularSmallStyle.copy(
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(rokadColors.navyHeader),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    decorationBox = { inner ->
                        if (text.isEmpty()) {
                            Text(
                                text = "0",
                                style = TabularSmallStyle.copy(textAlign = TextAlign.Center),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Purchase Bill Carton / Set-Run Distribution Sheet.
 * Lets wholesale/retail footwear buyers enter Cartons/Sets + Size-Ratio presets
 * (e.g., 6:2, 7:3, 8:4, 9:2, 10:1) or edit pairs per size directly.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FootwearPurchaseSetSheet(
    line: BillLineDraft,
    onDismiss: () -> Unit,
    onApply: (Map<String, Int>) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    val initialMap = remember(line.id, line.sizeBreakdownJson) {
        FootwearUtils.parseSizeStock(line.sizeBreakdownJson)
    }
    var cartonsCount by remember { mutableIntStateOf(1) }
    var ratioText by remember { mutableStateOf("6:2, 7:3, 8:4, 9:2, 10:1") }
    val sizeCounts = remember(line.id) {
        mutableStateMapOf<String, Int>().apply {
            if (initialMap.isNotEmpty()) {
                putAll(initialMap)
            } else {
                putAll(FootwearUtils.parseRatioDistribution("6:2, 7:3, 8:4, 9:2, 10:1", 1))
            }
        }
    }
    var showAllSizes by remember { mutableStateOf(false) }

    val totalPairs = sizeCounts.values.filter { it > 0 }.sum()
    val perCarton = line.pairsPerCarton.coerceAtLeast(1)
    val cartonEq = totalPairs.toDouble() / perCarton.toDouble()

    val displayedSizes = remember(showAllSizes, sizeCounts.keys.toSet()) {
        val base = if (showAllSizes) FootwearUtils.ALL_UK_SIZES else FootwearUtils.GENTS_COMMON_SIZES + listOf("4", "5", "11")
        (base + sizeCounts.filterValues { it > 0 }.keys).distinct().sortedBy { it.toIntOrNull() ?: 99 }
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
            Text(
                text = strings.t("Carton / Set-Run Size Entry", "पेटी / सेट साइज प्रविष्टि"),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = buildString {
                    append(line.itemName)
                    if (line.brand.isNotBlank()) append(" · ${line.brand}")
                    if (line.articleNo.isNotBlank()) append(" · ${line.articleNo}")
                    if (line.color.isNotBlank()) append(" · ${localizedFootwearColor(line.color, strings.language)}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Cartons / Sets multiplier row
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = rokadColors.rowAlt,
                border = BorderStroke(1.dp, rokadColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.t("Cartons / Sets", "पेटी / कार्टन संख्या"),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = strings.t("1 Carton = $perCarton Pairs", "1 पेटी = $perCarton जोड़ी"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                if (cartonsCount > 1) {
                                    cartonsCount -= 1
                                    val parsed = FootwearUtils.parseRatioDistribution(ratioText, cartonsCount)
                                    if (parsed.isNotEmpty()) {
                                        sizeCounts.clear()
                                        sizeCounts.putAll(parsed)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Filled.Remove,
                                contentDescription = strings.t("Decrease cartons", "पेटी कम करें"),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "$cartonsCount",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.width(28.dp),
                            textAlign = TextAlign.Center
                        )
                        IconButton(
                            onClick = {
                                cartonsCount += 1
                                val parsed = FootwearUtils.parseRatioDistribution(ratioText, cartonsCount)
                                if (parsed.isNotEmpty()) {
                                    sizeCounts.clear()
                                    sizeCounts.putAll(parsed)
                                }
                            }
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = strings.t("Increase cartons", "पेटी बढ़ाएँ"),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Quick Ratio Presets
            Text(
                text = strings.t("Quick Ratio Presets (per Carton)", "त्वरित साइज अनुपात (प्रति पेटी)"),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val presets = listOf(
                    strings.t("Gents 6×10 (12)", "जेंट्स 6×10 (12)") to "6:2, 7:3, 8:4, 9:2, 10:1",
                    strings.t("Gents 6×10 (24)", "जेंट्स 6×10 (24)") to "6:4, 7:6, 8:8, 9:4, 10:2",
                    strings.t("Ladies 4×8 (12)", "लेडीज 4×8 (12)") to "4:1, 5:2, 6:4, 7:3, 8:2",
                    strings.t("Kids 1×5 (12)", "किड्स 1×5 (12)") to "1:2, 2:3, 3:3, 4:2, 5:2"
                )
                presets.forEach { (label, ratio) ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (ratioText == ratio) rokadColors.navyHeader else rokadColors.rowAlt,
                        border = BorderStroke(1.dp, if (ratioText == ratio) rokadColors.navyHeader else rokadColors.border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                ratioText = ratio
                                val parsed = FootwearUtils.parseRatioDistribution(ratio, cartonsCount)
                                sizeCounts.clear()
                                sizeCounts.putAll(parsed)
                            }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (ratioText == ratio) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Custom Ratio Expression
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = ratioText,
                    onValueChange = { ratioText = it },
                    label = { Text(strings.t("Ratio (e.g. 6:2, 7:3, 8:4)", "अनुपात (जैसे 6:2, 7:3, 8:4)")) },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f).testTag("purchase_ratio_input")
                )
                OutlinedButton(
                    onClick = {
                        val parsed = FootwearUtils.parseRatioDistribution(ratioText, cartonsCount)
                        if (parsed.isNotEmpty()) {
                            sizeCounts.clear()
                            sizeCounts.putAll(parsed)
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Text(strings.t("Apply", "लागू करें"))
                }
            }

            // Direct per-size pairs grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.t("Pairs per Size", "प्रति साइज जोड़ी"),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = rokadColors.navyHeader
                )
                TextButton(
                    onClick = { showAllSizes = !showAllSizes },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text(
                        if (showAllSizes) strings.t("Compact Sizes", "मुख्य साइज") else strings.t("All Sizes 1–13", "सभी साइज 1–13"),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                displayedSizes.chunked(4).forEach { rowSizes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        rowSizes.forEach { sz ->
                            SizeQtyCell(
                                sizeLabel = sz,
                                qty = sizeCounts[sz] ?: 0,
                                onQtyChange = { newQty ->
                                    if (newQty <= 0) sizeCounts.remove(sz) else sizeCounts[sz] = newQty
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(4 - rowSizes.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            // Summary strip
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = rokadColors.jamaTint,
                border = BorderStroke(1.dp, rokadColors.jamaBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.t("Total Purchase Pairs", "कुल खरीद जोड़ी"),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = rokadColors.jama
                    )
                    Text(
                        text = strings.t(
                            "$totalPairs Pairs (${Formatters.formatQty(cartonEq)} Cartons)",
                            "$totalPairs जोड़ी (${Formatters.formatQty(cartonEq)} पेटी)"
                        ),
                        style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                        color = rokadColors.jama
                    )
                }
            }

            Button(
                onClick = {
                    val cleaned = sizeCounts.filterValues { it > 0 }.toMap()
                    if (cleaned.isNotEmpty()) {
                        onApply(cleaned)
                        onDismiss()
                    }
                },
                enabled = totalPairs > 0,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("confirm_purchase_set_sizes_button")
            ) {
                Text(strings.t("Set $totalPairs Pairs on Purchase Line", "खरीद पंक्ति में $totalPairs जोड़ी दर्ज करें"))
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

/**
 * Same-Bill Size / Pair Exchange Dialog for Footwear Sales Billing.
 * Records -1 Pair of the returned size and +1 Pair of the replacement size in the same bill.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FootwearSizeExchangeDialog(
    line: BillLineDraft,
    onDismiss: () -> Unit,
    onConfirmExchange: (returnSize: String, replacementSize: String) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    val stockMap = remember(line.sizeStockJson) { FootwearUtils.parseSizeStock(line.sizeStockJson) }
    val availableSizes = remember(stockMap, line.selectedSize) {
        val base = if (stockMap.isNotEmpty()) stockMap.keys.toList() else FootwearUtils.GENTS_COMMON_SIZES
        (base + listOfNotNull(line.selectedSize.takeIf { it.isNotBlank() }))
            .distinct()
            .sortedBy { it.toIntOrNull() ?: 99 }
    }

    var returnSize by remember {
        mutableStateOf(line.selectedSize.ifBlank { availableSizes.firstOrNull() ?: "8" })
    }
    var replacementSize by remember {
        mutableStateOf(
            availableSizes.firstOrNull { it != returnSize && (stockMap[it] ?: 0) > 0 }
                ?: availableSizes.firstOrNull { it != returnSize }
                ?: "9"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = rokadColors.navyHeader)
                Text(
                    text = strings.t("Size / Pair Exchange", "साइज अदला-बदली"),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = buildString {
                        append(line.itemName)
                        if (line.articleNo.isNotBlank()) append(" (${line.articleNo})")
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = strings.t("1. Returned Size (-1 Pair back to stock)", "1. वापस आया साइज (-1 जोड़ी स्टॉक में जुड़ेगा)"),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = rokadColors.naam
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableSizes.forEach { sz ->
                        val active = returnSize == sz
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (active) rokadColors.naam else rokadColors.rowAlt,
                            border = BorderStroke(1.dp, if (active) rokadColors.naam else rokadColors.border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { returnSize = sz }
                                .testTag("exchange_return_size_$sz")
                        ) {
                            Text(
                                text = strings.t("Size $sz", "नंबर $sz"),
                                style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = rokadColors.border)

                Text(
                    text = strings.t("2. Replacement Size (+1 Pair given to customer)", "2. नया बदला साइज (+1 जोड़ी ग्राहक को)"),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = rokadColors.jama
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableSizes.forEach { sz ->
                        val avail = stockMap[sz] ?: 0
                        val active = replacementSize == sz
                        val isOut = stockMap.isNotEmpty() && avail <= 0
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = when {
                                active -> rokadColors.jama
                                isOut -> rokadColors.naamTint.copy(alpha = 0.5f)
                                else -> rokadColors.rowAlt
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    active -> rokadColors.jama
                                    isOut -> rokadColors.naamBorder
                                    else -> rokadColors.border
                                }
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { replacementSize = sz }
                                .testTag("exchange_replace_size_$sz")
                        ) {
                            Text(
                                text = if (stockMap.isNotEmpty()) "$sz [$avail]" else strings.t("Size $sz", "नंबर $sz"),
                                style = TabularSmallStyle.copy(fontWeight = FontWeight.Bold),
                                color = when {
                                    active -> Color.White
                                    isOut -> rokadColors.naam
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = rokadColors.navyHeader.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, rokadColors.navyHeader.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.t(
                            "Adds -1 Pair (Size $returnSize) and +1 Pair (Size $replacementSize) in this bill · Net Payable ₹0.00",
                            "इस बिल में -1 जोड़ी (नंबर $returnSize) व +1 जोड़ी (नंबर $replacementSize) जुड़ेगा · शुद्ध देय ₹0.00"
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = rokadColors.navyHeader,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (returnSize.isNotBlank() && replacementSize.isNotBlank() && returnSize != replacementSize) {
                        onConfirmExchange(returnSize, replacementSize)
                        onDismiss()
                    }
                },
                enabled = returnSize.isNotBlank() && replacementSize.isNotBlank() && returnSize != replacementSize,
                colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                modifier = Modifier.testTag("confirm_size_exchange_button")
            ) {
                Text(strings.t("Apply Exchange", "अदला-बदली लागू करें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
