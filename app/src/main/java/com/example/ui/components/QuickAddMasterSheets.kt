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
import com.example.domain.util.GstinValidator
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings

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
            Text("Naya Khata (New Party)", style = MaterialTheme.typography.titleLarge)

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
                                gstinStatus = "Valid GSTIN · POS ${check.stateCode} ${check.stateName} (PAN: ${check.pan})"
                            } else {
                                gstinStatus = check.message
                            }
                        } else if (cleaned.isEmpty()) {
                            gstinStatus = ""
                        }
                    },
                    label = { Text(strings.gstin) },
                    placeholder = { Text("Optional 15-char GSTIN") },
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
                            gstinStatus = "Verified Checksum · ${check.stateCode}-${check.stateName} (PAN: ${check.pan})"
                        } else {
                            gstinStatus = check.message
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(50.dp).testTag("inline_gstin_fetch_button")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Verify")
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
                        label = { Text(type) },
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
                    label = { Text("Market Route / Area") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stateName,
                    onValueChange = { stateName = it },
                    label = { Text("State") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = openingBal,
                    onValueChange = { openingBal = it },
                    label = { Text("Opening (+Due)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1.05f)
                )
                OutlinedTextField(
                    value = creditDays,
                    onValueChange = { creditDays = it },
                    label = { Text("Credit Days") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(0.7f)
                )
                OutlinedTextField(
                    value = monthlyInterestRate,
                    onValueChange = { monthlyInterestRate = it },
                    label = { Text("Byaj %/mo") },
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
                Text("Save & Select Party")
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
    onSave: (
        name: String, hindiName: String, barcode: String, hsnCode: String,
        primaryUnit: String, secondaryUnit: String, conversionFactor: Double,
        saleRatePrimary: Double, saleRateSecondary: Double, purchaseRateSecondary: Double,
        gstRatePercent: Double, stockInSecondaryUnits: Double, lowStockThreshold: Double,
        godownName: String, isTaxInclusive: Boolean,
        wholesaleRate: Double, mrp: Double,
        trackSerials: Boolean, isServiceItem: Boolean, isFixedAsset: Boolean,
        gstSlabThreshold: Double, gstRateAboveThreshold: Double
    ) -> Unit
) {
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
            Text("Naya Maal (New Item)", style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Item Name") },
                singleLine = true,
                shape = RoundedCornerShape(6.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth().testTag("inline_item_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = hsn,
                    onValueChange = { hsn = it },
                    label = { Text("HSN Code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(0.9f)
                )
                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text("Barcode") },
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
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan barcode", modifier = Modifier.size(18.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = secondaryUnit,
                    onValueChange = { secondaryUnit = it },
                    label = { Text("Loose Unit (Kg/Pcs)") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = primaryUnit,
                    onValueChange = { primaryUnit = it },
                    label = { Text("Pack Unit (Box/Bag)") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = factor,
                    onValueChange = { factor = it },
                    label = { Text("1 Pack =") },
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
                    label = { Text("Sale Rate (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f).testTag("inline_item_rate_input")
                )
                OutlinedTextField(
                    value = wholesaleSec,
                    onValueChange = { wholesaleSec = it },
                    label = { Text("Wholesale (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = mrpText,
                    onValueChange = { mrpText = it },
                    label = { Text("MRP (₹)") },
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
                    label = { Text("Purchase Rate (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stock,
                    onValueChange = { stock = it },
                    label = { Text("Op. Stock") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(0.9f)
                )
            }

            // Statutory GST Slab Picker
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Statutory GST Slab", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Text("Rates are GST Inclusive", style = MaterialTheme.typography.bodySmall)
            }

            // Item Special Flags: IMEI/Serials | Service Item | Fixed Asset
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = trackSerials,
                    onClick = { trackSerials = !trackSerials },
                    label = { Text("IMEI / SN") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isServiceItem,
                    onClick = { isServiceItem = !isServiceItem; if (isServiceItem) isFixedAsset = false },
                    label = { Text("Service") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isFixedAsset,
                    onClick = { isFixedAsset = !isFixedAsset; if (isFixedAsset) isServiceItem = false },
                    label = { Text("Fixed Asset") },
                    modifier = Modifier.weight(1f)
                )
            }

            // Optional Rate-Slab GST Rule (e.g. > ₹1000 -> 12%)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = gstSlabThresholdText,
                    onValueChange = { gstSlabThresholdText = it },
                    label = { Text("Slab GST > ₹ (opt)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = gstRateAboveText,
                    onValueChange = { gstRateAboveText = it },
                    label = { Text("Alt GST % (opt)") },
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
                    onSave(
                        name, hindi, barcode, hsn,
                        primaryUnit.ifBlank { "Box" },
                        secondaryUnit.ifBlank { "Pcs" },
                        facVal,
                        sSecVal * facVal,
                        sSecVal,
                        pSecVal,
                        gstSlab,
                        if (isServiceItem || isFixedAsset) 0.0 else (stock.toDoubleOrNull() ?: 0.0),
                        0.0,
                        godown.ifBlank { "Main Shop" },
                        taxInc,
                        wsVal,
                        mrpVal,
                        trackSerials,
                        isServiceItem,
                        isFixedAsset,
                        gstSlabThresholdText.toDoubleOrNull() ?: 0.0,
                        gstRateAboveText.toDoubleOrNull() ?: 0.0
                    )
                },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inline_save_item_button")
            ) {
                Text("Save & Add to Bill")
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
