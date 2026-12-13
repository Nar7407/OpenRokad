package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.util.EzyCalculators
import com.example.domain.util.GstinValidator
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.TabularSmallStyle

/**
 * Clean, compact first-launch Company Setup modal:
 * Shop Name, GSTIN (Optional), Financial Year, and Opening Cash Balance (defaults to ₹0.00).
 */
@Composable
fun CompanySetupDialog(
    initialFinancialYear: String = "2026-27",
    isBusy: Boolean = false,
    errorMessage: String? = null,
    onBackToChoice: (() -> Unit)? = null,
    onCompleteSetup: (shopName: String, gstin: String, financialYear: String, openingCash: Double) -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current

    var shopName by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var financialYear by remember { mutableStateOf(initialFinancialYear) }
    var openingCashText by remember { mutableStateOf("") }
    var showNameError by remember { mutableStateOf(false) }

    val gstinCheck = remember(gstin) {
        GstinValidator.validate(gstin)
    }

    Dialog(
        onDismissRequest = {
            if (!isBusy) {
                onBackToChoice?.invoke()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !isBusy && onBackToChoice != null,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .testTag("company_setup_dialog")
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                // Deep Munim Navy Compact Header Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rokadColors.navyHeader)
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onBackToChoice != null) {
                        IconButton(
                            onClick = onBackToChoice,
                            enabled = !isBusy,
                            modifier = Modifier.size(32.dp).testTag("company_setup_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.t("Back", "वापस"),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AccountBalance,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = strings.setupTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White
                        )
                        Text(
                            text = strings.setupSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Shop / Firm Name
                    OutlinedTextField(
                        value = shopName,
                        onValueChange = {
                            shopName = it
                            if (showNameError && it.isNotBlank()) showNameError = false
                        },
                        label = { Text(strings.shopNameLabel) },
                        placeholder = { Text(strings.t("Enter shop or business name", "दुकान या व्यवसाय का नाम लिखें")) },
                        isError = showNameError,
                        supportingText = if (showNameError) {
                            { Text(strings.t("Please enter your shop or firm name", "कृपया अपनी दुकान या फर्म का नाम दर्ज करें")) }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(6.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_shop_name_input")
                    )

                    // 2. GSTIN (Optional)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        OutlinedTextField(
                            value = gstin,
                            onValueChange = { gstin = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(15) },
                            label = { Text(strings.gstinOptionalLabel) },
                            placeholder = { Text(strings.t("Leave blank if unregistered", "यदि पंजीकृत नहीं है तो खाली छोड़ें")) },
                            isError = gstin.isNotBlank() && !gstinCheck.isValid,
                            singleLine = true,
                            shape = RoundedCornerShape(6.dp),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_gstin_input")
                        )
                        if (gstin.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (gstinCheck.isValid) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = rokadColors.jama,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Text(
                                    text = if (gstinCheck.isValid) {
                                        strings.t(
                                            "Verified Mod-36 GSTIN · ${gstinCheck.stateCode}-${gstinCheck.stateName} · PAN ${gstinCheck.pan}",
                                            "सत्यापित जीएसटीआईएन · ${gstinCheck.stateCode}-${gstinCheck.stateName} · पैन ${gstinCheck.pan}"
                                        )
                                    } else if (gstin.length < 15) {
                                        strings.t(
                                            "Enter 15-character GSTIN (${gstin.length}/15)",
                                            "15-अक्षरीय जीएसटीआईएन दर्ज करें (${gstin.length}/15)"
                                        )
                                    } else {
                                        strings.t(
                                            "Invalid GSTIN checksum or structure (${gstinCheck.message})",
                                            "अमान्य जीएसटीआईएन प्रारूप या चेकसम त्रुटि"
                                        )
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (gstinCheck.isValid) rokadColors.jama else rokadColors.naam
                                )
                            }
                        }
                    }

                    // 3. Financial Year Selector
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.financialYearLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EzyCalculators.financialYearOptions.forEach { fy ->
                                val selected = financialYear == fy
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) rokadColors.navyHeader else rokadColors.rowAlt)
                                        .border(
                                            1.dp,
                                            if (selected) rokadColors.navyHeader else rokadColors.border,
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable { financialYear = fy }
                                        .testTag("setup_fy_$fy"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = strings.t("FY $fy", "वि.व. $fy"),
                                        style = TabularSmallStyle.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // 4. Opening Cash Balance (defaults to ₹0.00)
                    OutlinedTextField(
                        value = openingCashText,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) openingCashText = filtered
                        },
                        label = { Text(strings.openingCashLabel) },
                        placeholder = { Text("0.00", style = TabularSmallStyle) },
                        singleLine = true,
                        shape = RoundedCornerShape(6.dp),
                        textStyle = TabularSmallStyle.copy(fontSize = 15.sp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_opening_cash_input")
                    )

                    // Statutory system defaults notice
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = rokadColors.rowAlt,
                        border = BorderStroke(1.dp, rokadColors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.t(
                                "Pre-configured: GST slabs (0%, 5%, 12%, 18%, 28% + RCM) & system heads (Cash-in-Hand, Sales, Purchase, Round-Off).",
                                "पूर्व-विन्यस्त: जीएसटी दरें (0%, 5%, 12%, 18%, 28% + आरसीएम) व प्रणाली खाते (हाथ नकदी, बिक्री, खरीद, पूर्णांकन)।"
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 15.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = rokadColors.naamTint,
                            border = BorderStroke(1.dp, rokadColors.naamBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = rokadColors.naam,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = rokadColors.border)

                    // Actions
                    Button(
                        onClick = {
                            if (shopName.isBlank()) {
                                showNameError = true
                            } else {
                                onCompleteSetup(
                                    shopName.trim(),
                                    gstin.trim().uppercase(),
                                    financialYear,
                                    openingCashText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                )
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = rokadColors.navyHeader,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("complete_company_setup_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(strings.t("Creating Shop...", "दुकान बन रही है..."), color = Color.White)
                        } else {
                            Text(
                                text = strings.startLedgerBtn,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            onCompleteSetup(
                                shopName.trim().ifBlank { strings.t("My Business", "मेरा व्यवसाय") },
                                gstin.trim().uppercase(),
                                financialYear,
                                openingCashText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            )
                        },
                        enabled = !isBusy,
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("skip_company_setup_button")
                    ) {
                        Text(
                            text = strings.skipSetupBtn,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
