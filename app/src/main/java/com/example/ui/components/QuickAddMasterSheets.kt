package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.util.EzyCalculators
import com.example.domain.util.FootwearUtils
import com.example.domain.util.GstinValidator
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.localizedPartyType

/**
 * Reusable Inline "Naya Khata" (New Party) Quick-Add Bottom Sheet with instant GSTIN Lookup.
 * Used directly inside Quick Bill, Rokad Panna, and Parties screens without leaving the active workflow.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InlineNayaKhataSheet(
    initialName: String = "",
    onDismiss: () -> Unit,
    onSave: (
        name: String, nickname: String, phone: String, gstin: String,
        address: String, cityArea: String, stateName: String, dealerType: String,
        partyType: String, openingBalance: Double, creditDays: Int, monthlyInterestRate: Double
    ) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var name by remember { mutableStateOf(initialName) }
    var nickname by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var cityArea by remember { mutableStateOf("") }
    var stateName by remember { mutableStateOf("") }
    var dealerType by remember { mutableStateOf("UNREGISTERED") }
    var partyType by remember { mutableStateOf("CUSTOMER") }
    var openingBal by remember { mutableStateOf("0") }
    var creditDays by remember { mutableStateOf("15") }
    var monthlyInterestRate by remember { mutableStateOf("1.5") }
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
            Text(strings.t("New Party Account", "नया खाता जोड़ें"), style = MaterialTheme.typography.titleLarge)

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
                                gstinStatus = strings.t(
                                    "Valid GSTIN · POS ${check.stateCode} ${check.stateName} (PAN: ${check.pan})",
                                    "मान्य जीएसटीआईएन · राज्य ${check.stateCode} ${check.stateName} (पैन: ${check.pan})"
                                )
                            } else {
                                gstinStatus = strings.t(check.message, "अमान्य जीएसटीआईएन प्रारूप या चेकसम")
                            }
                        } else if (cleaned.isEmpty()) {
                            gstinStatus = ""
                        }
                    },
                    label = { Text(strings.gstin) },
                    placeholder = { Text(strings.t("Optional 15-char GSTIN", "वैकल्पिक 15-अक्षरीय जीएसटीआईएन")) },
                    singleLine = true,
                    isError = gstin.length == 15 && !liveGstinCheck.isValid,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f).testTag("inline_party_gstin_input")
                )
                Button(
                    onClick = {
                        val check = GstinValidator.validate(gstin)
                        if (check.isValid) {
                            stateName = check.stateName
                            dealerType = "REGULAR"
                            if (address.isBlank()) address = check.stateName
                            gstinStatus = strings.t(
                                "Verified Checksum · ${check.stateCode}-${check.stateName} (PAN: ${check.pan})",
                                "सत्यापित चेकसम · ${check.stateCode}-${check.stateName} (पैन: ${check.pan})"
                            )
                        } else {
                            gstinStatus = strings.t(check.message, "अमान्य जीएसटीआईएन प्रारूप या चेकसम")
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(50.dp).testTag("inline_gstin_fetch_button")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.t("Verify", "सत्यापित करें"))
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
                    FilterChip(
                        selected = partyType == type,
                        onClick = { partyType = type },
                        label = { Text(localizedPartyType(type, strings.language)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(strings.partyName) },
                singleLine = true,
                shape = RoundedCornerShape(6.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth().testTag("inline_party_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text(strings.nicknameAlias) },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(strings.phone) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cityArea,
                    onValueChange = { cityArea = it },
                    label = { Text(strings.t("Market Route / Area", "बाज़ार मार्ग / क्षेत्र")) },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stateName,
                    onValueChange = { stateName = it },
                    label = { Text(strings.t("State", "राज्य")) },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = openingBal,
                    onValueChange = { openingBal = it },
                    label = { Text(strings.t("Opening (+Due)", "प्रारंभिक (+बकाया)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1.05f)
                )
                OutlinedTextField(
                    value = creditDays,
                    onValueChange = { creditDays = it },
                    label = { Text(strings.t("Credit Days", "उधार दिन")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(0.7f)
                )
                OutlinedTextField(
                    value = monthlyInterestRate,
                    onValueChange = { monthlyInterestRate = it },
                    label = { Text(strings.t("Interest %/mo", "ब्याज %/माह")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(0.75f)
                )
            }

            Button(
                onClick = {
                    val resolvedDealer = if (gstin.length == 15) "REGULAR" else dealerType
                    onSave(
                        name, nickname, phone, gstin, address, cityArea, stateName,
                        resolvedDealer, partyType,
                        openingBal.toDoubleOrNull() ?: 0.0,
                        creditDays.toIntOrNull() ?: 15,
                        monthlyInterestRate.toDoubleOrNull() ?: 1.5
                    )
                },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inline_save_party_button")
            ) {
                Text(strings.t("Save & Select Party", "पार्टी सहेजें और चुनें"))
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

/**
 * Reusable Inline "Naya Maal" (New Stock Item) Quick-Add Bottom Sheet.
 * Used directly inside Quick Bill's item picker without navigating away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InlineNayaMaalSheet(
    initialName: String = "",
    onDismiss: () -> Unit,
    onSave: (StockItemFormPayload) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var name by remember { mutableStateOf(initialName) }
    var hindi by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var hsn by remember { mutableStateOf("") }
    var primaryUnit by remember { mutableStateOf("Box") }
    var secondaryUnit by remember { mutableStateOf("Pcs") }
    var factor by remember { mutableStateOf("1") }
    var saleSec by remember { mutableStateOf("") }
    var wholesaleSec by remember { mutableStateOf("") }
    var mrpText by remember { mutableStateOf("") }
    var purchSec by remember { mutableStateOf("") }
    var gstSlab by remember { mutableStateOf(5.0) }
    var stock by remember { mutableStateOf("0") }
    var godown by remember { mutableStateOf("Main Shop") }
    var taxInc by remember { mutableStateOf(false) }
    var trackSerials by remember { mutableStateOf(false) }
    var isServiceItem by remember { mutableStateOf(false) }
    var isFixedAsset by remember { mutableStateOf(false) }
    var gstSlabThresholdText by remember { mutableStateOf("") }
    var gstRateAboveText by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }

    // Optional Additive Footwear Mode
    var footwearMode by remember { mutableStateOf(false) }
    var brand by remember { mutableStateOf("") }
    var articleNo by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("") }
    var footwearGroup by remember { mutableStateOf("Gents") }
    var pairsPerCarton by remember { mutableIntStateOf(12) }
    var sizeStock by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    val isFootwearSlabActive = (gstSlab == 5.0 && gstSlabThresholdText.toDoubleOrNull() == 1000.0 && gstRateAboveText.toDoubleOrNull() == 18.0)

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
            Text(strings.t("New Stock Item", "नया माल जोड़ें"), style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(strings.t("Item Name", "माल का नाम")) },
                singleLine = true,
                shape = RoundedCornerShape(6.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth().testTag("inline_item_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = hsn,
                    onValueChange = { hsn = it },
                    label = { Text(strings.t("HSN Code", "एचएसएन कोड")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(0.9f)
                )
                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text(strings.t("Barcode", "बारकोड")) },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1.1f)
                )
                OutlinedButton(
                    onClick = { showScanner = true },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = strings.t("Scan barcode", "बारकोड स्कैन करें"), modifier = Modifier.size(18.dp))
                }
            }

            FootwearItemMatrixSection(
                enabled = footwearMode,
                onEnabledChange = { turnedOn ->
                    footwearMode = turnedOn
                    if (turnedOn) {
                        primaryUnit = "Carton"
                        secondaryUnit = "Pair"
                        factor = pairsPerCarton.toString()
                    }
                },
                brand = brand,
                onBrandChange = { brand = it },
                articleNo = articleNo,
                onArticleNoChange = { articleNo = it },
                color = color,
                onColorChange = { color = it },
                footwearGroup = footwearGroup,
                onFootwearGroupChange = { footwearGroup = it },
                pairsPerCarton = pairsPerCarton,
                onPairsPerCartonChange = { pack ->
                    pairsPerCarton = pack
                    if (footwearMode) factor = pack.toString()
                },
                sizeStock = sizeStock,
                onSizeStockChange = { updated ->
                    sizeStock = updated
                    stock = FootwearUtils.totalPairs(updated).toString()
                },
                footwearGstSlabActive = isFootwearSlabActive,
                onToggleFootwearGstSlab = { enable ->
                    if (enable) {
                        gstSlab = 5.0
                        gstSlabThresholdText = "1000"
                        gstRateAboveText = "18"
                    } else {
                        gstSlabThresholdText = ""
                        gstRateAboveText = ""
                    }
                }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = secondaryUnit,
                    onValueChange = { secondaryUnit = it },
                    label = { Text(strings.t("Loose Unit (Kg/Pcs)", "खुदरा इकाई (किग्रा/नग)")) },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = primaryUnit,
                    onValueChange = { primaryUnit = it },
                    label = { Text(strings.t("Pack Unit (Box/Bag)", "पैक इकाई (पेटी/बोरी)")) },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = factor,
                    onValueChange = { factor = it },
                    label = { Text(strings.t("1 Pack =", "1 पैक =")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(0.7f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = saleSec,
                    onValueChange = { saleSec = it },
                    label = { Text(strings.t("Sale Rate (₹)", "बिक्री भाव (₹)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f).testTag("inline_item_rate_input")
                )
                OutlinedTextField(
                    value = wholesaleSec,
                    onValueChange = { wholesaleSec = it },
                    label = { Text(strings.t("Wholesale (₹)", "थोक भाव (₹)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = mrpText,
                    onValueChange = { mrpText = it },
                    label = { Text(strings.t("MRP (₹)", "एमआरपी (₹)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(0.9f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = purchSec,
                    onValueChange = { purchSec = it },
                    label = { Text(strings.t("Purchase Rate (₹)", "खरीद भाव (₹)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stock,
                    onValueChange = { stock = it },
                    label = { Text(strings.t("Opening Stock", "प्रारंभिक स्टॉक")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(0.9f)
                )
            }

            // Statutory GST Slab Picker
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(strings.t("Statutory GST Slab", "वैधानिक जीएसटी दर"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    EzyCalculators.standardGstSlabs.forEach { slab ->
                        val active = gstSlab == slab
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (active) rokadColors.navyHeader else rokadColors.rowAlt,
                            border = BorderStroke(1.dp, if (active) rokadColors.navyHeader else rokadColors.border),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clickable { gstSlab = slab }
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${slab.toInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = taxInc, onCheckedChange = { taxInc = it })
                Text(strings.t("Rates are GST Inclusive", "भाव जीएसटी सहित हैं"), style = MaterialTheme.typography.bodySmall)
            }

            // Item Special Flags: IMEI/Serials | Service Item | Fixed Asset
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = trackSerials,
                    onClick = { trackSerials = !trackSerials },
                    label = { Text(strings.t("IMEI / Serial", "सीरियल नं.")) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isServiceItem,
                    onClick = { isServiceItem = !isServiceItem; if (isServiceItem) isFixedAsset = false },
                    label = { Text(strings.t("Service", "सेवा")) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isFixedAsset,
                    onClick = { isFixedAsset = !isFixedAsset; if (isFixedAsset) isServiceItem = false },
                    label = { Text(strings.t("Fixed Asset", "स्थायी संपत्ति")) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Optional Rate-Slab GST Rule (e.g. > ₹1000 -> 12%)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = gstSlabThresholdText,
                    onValueChange = { gstSlabThresholdText = it },
                    label = { Text(strings.t("Slab GST > ₹ (opt)", "स्लैब जीएसटी > ₹ (वैक.)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = gstRateAboveText,
                    onValueChange = { gstRateAboveText = it },
                    label = { Text(strings.t("Alt GST % (opt)", "अन्य जीएसटी % (वैक.)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    val facVal = factor.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 1.0
                    val sSecVal = saleSec.toDoubleOrNull() ?: 0.0
                    val pSecVal = purchSec.toDoubleOrNull() ?: 0.0
                    val wsVal = wholesaleSec.toDoubleOrNull() ?: 0.0
                    val mrpVal = mrpText.toDoubleOrNull() ?: 0.0
                    val encodedSizes = if (footwearMode) FootwearUtils.encodeSizeStock(sizeStock) else ""
                    val computedStock = if (isServiceItem || isFixedAsset) 0.0
                    else if (footwearMode && encodedSizes.isNotBlank()) FootwearUtils.totalPairs(sizeStock).toDouble()
                    else (stock.toDoubleOrNull() ?: 0.0)
                    onSave(
                        StockItemFormPayload(
                            name = name,
                            hindiName = hindi,
                            barcode = barcode,
                            hsnCode = hsn,
                            primaryUnit = primaryUnit.ifBlank { "Box" },
                            secondaryUnit = secondaryUnit.ifBlank { "Pcs" },
                            conversionFactor = facVal,
                            saleRatePrimary = sSecVal * facVal,
                            saleRateSecondary = sSecVal,
                            purchaseRateSecondary = pSecVal,
                            gstRatePercent = gstSlab,
                            stockInSecondaryUnits = computedStock,
                            lowStockThreshold = 0.0,
                            godownName = godown.ifBlank { "Main Shop" },
                            isTaxInclusive = taxInc,
                            wholesaleRate = wsVal,
                            mrp = mrpVal,
                            trackSerials = trackSerials,
                            isServiceItem = isServiceItem,
                            isFixedAsset = isFixedAsset,
                            gstSlabThreshold = gstSlabThresholdText.toDoubleOrNull() ?: 0.0,
                            gstRateAboveThreshold = gstRateAboveText.toDoubleOrNull() ?: 0.0,
                            brand = if (footwearMode) brand.trim() else "",
                            articleNo = if (footwearMode) articleNo.trim() else "",
                            color = if (footwearMode) color.trim() else "",
                            footwearGroup = if (footwearMode) footwearGroup.trim() else "",
                            sizeStockJson = encodedSizes,
                            pairsPerCarton = pairsPerCarton.coerceAtLeast(1)
                        )
                    )
                },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inline_save_item_button")
            ) {
                Text(strings.t("Save & Add to Bill", "सहेजें और बिल में जोड़ें"))
            }
            Spacer(Modifier.height(14.dp))
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            onBarcodeDetected = { barcode = it; showScanner = false },
            onDismiss = { showScanner = false }
        )
    }
}
