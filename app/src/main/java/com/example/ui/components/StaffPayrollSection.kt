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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.StaffPayrollEntity
import com.example.domain.util.Formatters
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.TabularAmountStyle
import com.example.ui.theme.TabularMicroStyle
import com.example.ui.theme.TabularSmallStyle
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffPayrollSection(
    payrollEntries: List<StaffPayrollEntity>,
    onSavePayroll: (
        existingId: String?,
        staffName: String,
        designation: String,
        wageType: String,
        baseRate: Double,
        daysOrHoursWorked: Double,
        overtimeAmount: Double,
        advanceDeducted: Double,
        monthIso: String,
        remarks: String
    ) -> Unit,
    onPostToRokad: (payroll: StaffPayrollEntity, paymentMode: String) -> Unit,
    onDeletePayroll: (StaffPayrollEntity) -> Unit
) {
    val rokadColors = LocalRokadColors.current
    var showAddSheet by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<StaffPayrollEntity?>(null) }

    val totalPayable = remember(payrollEntries) { payrollEntries.sumOf { it.netPayable } }
    val pendingPayable = remember(payrollEntries) { payrollEntries.filter { !it.isPostedToRokad }.sumOf { it.netPayable } }
    val postedCount = remember(payrollEntries) { payrollEntries.count { it.isPostedToRokad } }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        // KPI Summary Bar
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, rokadColors.border),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("TOTAL PAYROLL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Formatters.formatInr(totalPayable, false), style = TabularAmountStyle, color = rokadColors.navyHeader)
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, rokadColors.border),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("PENDING TO PAY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Formatters.formatInr(pendingPayable, false), style = TabularAmountStyle, color = rokadColors.naam)
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, rokadColors.border),
                modifier = Modifier.weight(0.8f)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("POSTED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$postedCount / ${payrollEntries.size}", style = TabularAmountStyle, color = rokadColors.jama)
                }
            }
        }

        // Header + Add Staff CTA
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Staff Hajri & Salary Sheet", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Track Daily/Monthly/Hourly attendance, Overtime & Advances",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = {
                    editingEntry = null
                    showAddSheet = true
                },
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.height(38.dp).testTag("payroll_add_staff_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Staff")
            }
        }

        // Dense Payroll Table Card
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (payrollEntries.isEmpty()) {
                Text(
                    text = "No staff Hajri or salary sheets yet. Tap + Add Staff to record attendance, overtime, advances, and post Net Salary directly to Rokad Panna.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            } else {
                Column {
                    payrollEntries.forEachIndexed { idx, entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (idx % 2 == 1) rokadColors.rowAlt else MaterialTheme.colorScheme.surface)
                                .clickable {
                                    editingEntry = entry
                                    showAddSheet = true
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${entry.staffName} · ${entry.designation}",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val unitSuffix = when (entry.wageType) {
                                        "HOURLY" -> "hrs"
                                        "MONTHLY" -> "days/30"
                                        else -> "days"
                                    }
                                    Text(
                                        text = "${entry.monthIso} · ${entry.wageType} ₹${Formatters.formatQty(entry.baseRate)} × ${Formatters.formatQty(entry.daysOrHoursWorked)} $unitSuffix" +
                                            (if (entry.overtimeAmount > 0.0) " + OT ₹${Formatters.formatQty(entry.overtimeAmount)}" else "") +
                                            (if (entry.advanceDeducted > 0.0) " - Adv ₹${Formatters.formatQty(entry.advanceDeducted)}" else ""),
                                        style = TabularMicroStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = Formatters.formatInr(entry.netPayable, false),
                                        style = TabularAmountStyle,
                                        color = if (entry.isPostedToRokad) rokadColors.jama else rokadColors.naam
                                    )
                                    if (entry.isPostedToRokad) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = rokadColors.jama, modifier = Modifier.size(12.dp))
                                            Text("Posted", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = rokadColors.jama)
                                        }
                                    }
                                }
                            }

                            if (!entry.isPostedToRokad) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { onPostToRokad(entry, "CASH") },
                                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.jama),
                                        shape = RoundedCornerShape(5.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier.height(30.dp).testTag("payroll_post_cash_${entry.id}")
                                    ) {
                                        Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Pay Cash → Rokad", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp))
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, rokadColors.navyHeader.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .height(30.dp)
                                            .clickable { onPostToRokad(entry, "UPI") }
                                            .testTag("payroll_post_upi_${entry.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Pay UPI",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                                                color = rokadColors.navyHeader
                                            )
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    IconButton(
                                        onClick = { onDeletePayroll(entry) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete salary entry", tint = rokadColors.naam, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                        if (idx < payrollEntries.lastIndex) HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        val current = editingEntry
        var staffName by remember(current) { mutableStateOf(current?.staffName ?: "") }
        var designation by remember(current) { mutableStateOf(current?.designation ?: "Shop Staff") }
        var wageType by remember(current) { mutableStateOf(current?.wageType ?: "DAILY") }
        var baseRateText by remember(current) { mutableStateOf(current?.baseRate?.let { Formatters.formatQty(it) } ?: "") }
        var daysOrHoursText by remember(current) { mutableStateOf(current?.daysOrHoursWorked?.let { Formatters.formatQty(it) } ?: "26") }
        var overtimeText by remember(current) { mutableStateOf(current?.overtimeAmount?.let { if (it > 0) Formatters.formatQty(it) else "" } ?: "") }
        var advanceText by remember(current) { mutableStateOf(current?.advanceDeducted?.let { if (it > 0) Formatters.formatQty(it) else "" } ?: "") }
        var monthIso by remember(current) { mutableStateOf(current?.monthIso?.ifBlank { Formatters.todayIso().take(7) } ?: Formatters.todayIso().take(7)) }
        var remarks by remember(current) { mutableStateOf(current?.remarks ?: "") }

        val rateVal = baseRateText.toDoubleOrNull() ?: 0.0
        val workedVal = daysOrHoursText.toDoubleOrNull() ?: 0.0
        val otVal = overtimeText.toDoubleOrNull() ?: 0.0
        val advVal = advanceText.toDoubleOrNull() ?: 0.0
        val gross = when (wageType) {
            "MONTHLY" -> (rateVal / 30.0) * workedVal
            else -> rateVal * workedVal
        }
        val previewNet = ((gross + otVal - advVal).coerceAtLeast(0.0) * 100.0).roundToInt() / 100.0

        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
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
                Text(if (current == null) "Add Staff Hajri & Salary" else "Edit Staff Salary", style = MaterialTheme.typography.titleLarge)

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("DAILY", "MONTHLY", "HOURLY").forEach { wt ->
                        FilterChip(
                            selected = wageType == wt,
                            onClick = { wageType = wt },
                            label = { Text(wt) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = staffName,
                        onValueChange = { staffName = it },
                        label = { Text("Staff Name") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.weight(1.3f).testTag("payroll_staff_name_input")
                    )
                    OutlinedTextField(
                        value = monthIso,
                        onValueChange = { monthIso = it.take(7) },
                        label = { Text("Month (YYYY-MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }

                OutlinedTextField(
                    value = designation,
                    onValueChange = { designation = it },
                    label = { Text("Role / Designation (e.g., Munim, Helper, Driver)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = baseRateText,
                        onValueChange = { baseRateText = it },
                        label = {
                            Text(
                                when (wageType) {
                                    "MONTHLY" -> "Monthly Salary (₹)"
                                    "HOURLY" -> "Hourly Rate (₹)"
                                    else -> "Daily Wage (₹)"
                                }
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("payroll_rate_input")
                    )
                    OutlinedTextField(
                        value = daysOrHoursText,
                        onValueChange = { daysOrHoursText = it },
                        label = { Text(if (wageType == "HOURLY") "Hours Worked" else "Hajri Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f).testTag("payroll_days_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = overtimeText,
                        onValueChange = { overtimeText = it },
                        label = { Text("Overtime (+₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = advanceText,
                        onValueChange = { advanceText = it },
                        label = { Text("Advance Cut (-₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = rokadColors.rowAlt,
                    border = BorderStroke(1.dp, rokadColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Net Payable Salary", style = MaterialTheme.typography.titleSmall)
                        Text(Formatters.formatInr(previewNet), style = TabularAmountStyle, color = rokadColors.jama)
                    }
                }

                Button(
                    onClick = {
                        if (staffName.isNotBlank()) {
                            onSavePayroll(
                                current?.id,
                                staffName.trim(),
                                designation.trim().ifBlank { "Shop Staff" },
                                wageType,
                                rateVal,
                                workedVal,
                                otVal,
                                advVal,
                                monthIso.ifBlank { Formatters.todayIso().take(7) },
                                remarks.trim()
                            )
                            showAddSheet = false
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("payroll_save_button")
                ) {
                    Text(if (current == null) "Save Staff Salary" else "Update Staff Salary")
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
