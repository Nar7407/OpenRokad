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
        partyType: String, openingBalance: Double, creditDays: Int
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
    var creditDays by remember { mutableStateOf("30") }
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

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = gstin,
                    onValueChange = { gstin = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(15) },
                    label = { Text(strings.gstin) },
                    placeholder = { Text("Optional 15-char GSTIN") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f).testTag("inline_party_gstin_input")
                )
                Button(
                    onClick = {
                        val decoded = EzyCalculators.parseGstin(gstin)
                        if (decoded.isValidFormat) {
                            stateName = decoded.stateName
                            dealerType = decoded.dealerType
                            if (name.isBlank()) name = decoded.suggestedFirmTitle
                            if (address.isBlank()) address = decoded.stateName
                            gstinStatus = "Verified: ${decoded.stateName} · ${decoded.dealerType} (PAN: ${decoded.panNumber})"
                        } else {
                            gstinStatus = "Invalid 15-char GSTIN format"
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(50.dp).testTag("inline_gstin_fetch_button")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Fetch")
                }
            }
            if (gstinStatus.isNotBlank()) {
                Text(
                    text = gstinStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (gstinStatus.startsWith("Verified")) rokadColors.jama else rokadColors.naam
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
                    label = { Text("Opening Bal (+Due/-Pay)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1.3f)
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
            }

            Button(
                onClick = {
                    val resolvedDealer = if (gstin.length == 15) "REGULAR" else dealerType
                    onSave(
                        name, nickname, phone, gstin, address, cityArea, stateName,
                        resolvedDealer, partyType,
                        openingBal.toDoubleOrNull() ?: 0.0,
                        creditDays.toIntOrNull() ?: 30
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
        godownName: String, isTaxInclusive: Boolean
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
    var purchSec by remember { mutableStateOf("") }
    var gstSlab by remember { mutableStateOf(5.0) }
    var stock by remember { mutableStateOf("0") }
    var godown by remember { mutableStateOf("Main Shop") }
    var taxInc by remember { mutableStateOf(false) }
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
                    modifier = Modifier.weight(0.8f)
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

            Button(
                onClick = {
                    val facVal = factor.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 1.0
                    val sSecVal = saleSec.toDoubleOrNull() ?: 0.0
                    val pSecVal = purchSec.toDoubleOrNull() ?: 0.0
                    onSave(
                        name, hindi, barcode, hsn,
                        primaryUnit.ifBlank { "Box" },
                        secondaryUnit.ifBlank { "Pcs" },
                        facVal,
                        sSecVal * facVal,
                        sSecVal,
                        pSecVal,
                        gstSlab,
                        stock.toDoubleOrNull() ?: 0.0,
                        0.0,
                        godown.ifBlank { "Main Shop" },
                        taxInc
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
