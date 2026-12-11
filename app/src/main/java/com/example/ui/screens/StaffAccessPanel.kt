package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.auth.GoogleUserSession
import com.example.data.local.ShopSettings
import com.example.data.local.entity.ShopInviteEntity
import com.example.data.local.entity.ShopMemberEntity
import com.example.domain.model.ShopRole
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.MonoNumeralFontFamily

/**
 * Staff & Counter Access Management Panel:
 * - Per-device voucher prefix selector (`OWN`, `MGR`, `ACC`, `C1`, `C2`...) for zero bill collisions
 * - Unlimited 6-character Owner Invite Code Generator (Counter Operator / Accountant / Manager, Single or Multi-use)
 *   with one-tap Copy and Share on WhatsApp
 * - Live Staff Members list (`shop_members`) with real-time permission switches & Revoke Access
 */
@Composable
fun StaffAccessPanel(
    settings: ShopSettings,
    googleSession: GoogleUserSession,
    shopMembers: List<ShopMemberEntity>,
    shopInvites: List<ShopInviteEntity>,
    onUpdateVoucherPrefix: (String) -> Unit,
    onGenerateInviteCode: (role: ShopRole, isMultiUse: Boolean) -> Unit,
    onShareInviteWhatsApp: (ShopInviteEntity) -> Unit,
    onDeactivateInvite: (ShopInviteEntity) -> Unit,
    onUpdateMemberPermissions: (ShopMemberEntity) -> Unit,
    onToggleRevokeMember: (ShopMemberEntity) -> Unit,
    onRefreshStaffList: () -> Unit,
    onOpenShopOnboarding: () -> Unit,
    onShowCopiedToast: (String) -> Unit
) {
    val rokadColors = LocalRokadColors.current
    val clipboard = LocalClipboardManager.current
    val access = settings.effectiveAccess

    var selectedInviteRole by remember { mutableStateOf(ShopRole.COUNTER_OPERATOR) }
    var isMultiUse by remember { mutableStateOf(false) }
    var customPrefix by remember(settings.deviceVoucherPrefix) { mutableStateOf(settings.resolvedVoucherPrefix) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Current Role & Per-Device Counter Prefix Card
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, rokadColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = rokadColors.navyHeader,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Role & Counter Bill Prefix", style = MaterialTheme.typography.titleMedium)
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (settings.isAccessRevoked) rokadColors.naamTint else rokadColors.jamaTint,
                        border = BorderStroke(
                            1.dp,
                            if (settings.isAccessRevoked) rokadColors.naamBorder else rokadColors.jamaBorder
                        )
                    ) {
                        Text(
                            text = if (settings.isAccessRevoked) "REVOKED" else settings.shopRole.displayLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                            color = if (settings.isAccessRevoked) rokadColors.naam else rokadColors.jama,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = "Every voucher created on this device gets prefix \"${settings.resolvedVoucherPrefix}-\" (${settings.resolvedVoucherPrefix}-101) so multiple offline counters never collide.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("OWN", "C1", "C2", "ACC", "MGR").forEach { preset ->
                        val active = settings.resolvedVoucherPrefix == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) rokadColors.navyHeader else rokadColors.rowAlt)
                                .clickable {
                                    customPrefix = preset
                                    onUpdateVoucherPrefix(preset)
                                }
                                .padding(vertical = 6.dp)
                                .testTag("voucher_prefix_$preset"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$preset-",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoNumeralFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customPrefix,
                        onValueChange = { customPrefix = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(5) },
                        label = { Text("Custom Device Prefix (e.g. C3)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onUpdateVoucherPrefix(customPrefix) },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(50.dp)
                    ) { Text("Set") }
                }

                if (googleSession.isSignedIn && settings.cloudShopId.isBlank()) {
                    Button(
                        onClick = onOpenShopOnboarding,
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp).testTag("staff_panel_connect_shop_button")
                    ) {
                        Text("Create My Shop or Join with Owner Code", color = Color.White)
                    }
                }
            }
        }

        // 2. Unlimited Owner Invite-Code Generator (OWNER ONLY)
        if (access.isOwner) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, rokadColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Filled.GroupAdd,
                                contentDescription = null,
                                tint = rokadColors.jama,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Unlimited Staff Invite Codes", style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(onClick = onRefreshStaffList, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh staff & codes", modifier = Modifier.size(18.dp))
                        }
                    }

                    Text(
                        text = "Generate unlimited 6-character invite codes for employees signing in with their personal @gmail.com.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(
                            ShopRole.COUNTER_OPERATOR to "Counter",
                            ShopRole.ACCOUNTANT to "Accountant",
                            ShopRole.MANAGER to "Manager"
                        ).forEach { (role, label) ->
                            FilterChip(
                                selected = selectedInviteRole == role,
                                onClick = { selectedInviteRole = role },
                                label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.weight(1f).testTag("invite_role_${role.wireValue}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isMultiUse) "Multi-Use Code" else "Single-Use Code",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = if (isMultiUse) "Multiple staff members can join with this code" else "Expires automatically after 1 staff joins",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isMultiUse,
                            onCheckedChange = { isMultiUse = it },
                            modifier = Modifier.testTag("invite_multi_use_switch")
                        )
                    }

                    Button(
                        onClick = { onGenerateInviteCode(selectedInviteRole, isMultiUse) },
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("generate_invite_code_button")
                    ) {
                        Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Generate ${selectedInviteRole.shortBadge} Invite Code",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    val activeInvites = shopInvites.filter { it.isActive }
                    if (activeInvites.isNotEmpty()) {
                        HorizontalDivider(color = rokadColors.border)
                        Text(
                            text = "ACTIVE INVITE CODES (${activeInvites.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        activeInvites.forEach { invite ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = rokadColors.rowAlt,
                                border = BorderStroke(1.dp, rokadColors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = invite.code,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = MonoNumeralFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 2.sp
                                                ),
                                                color = rokadColors.navyHeader
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = rokadColors.jamaTint,
                                                border = BorderStroke(1.dp, rokadColors.jamaBorder)
                                            ) {
                                                Text(
                                                    text = invite.parsedRole.shortBadge,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                    color = rokadColors.jama,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = (if (invite.isMultiUse) "Multi-use" else "Single-use") + " · Used ${invite.usesCount}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(invite.code))
                                            onShowCopiedToast("Invite code ${invite.code} copied.")
                                        },
                                        modifier = Modifier.size(36.dp).testTag("copy_invite_${invite.code}")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy invite code", modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = { onShareInviteWhatsApp(invite) },
                                        modifier = Modifier.size(36.dp).testTag("share_invite_wa_${invite.code}")
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = "Share invite on WhatsApp", tint = rokadColors.jama, modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeactivateInvite(invite) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Deactivate invite code", tint = rokadColors.naam, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Live Staff Members & Permission Matrix (Visible to OWNER & MANAGER; Editable by OWNER)
        if (access.canViewStaffList) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, rokadColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Filled.ManageAccounts,
                                contentDescription = null,
                                tint = rokadColors.navyHeader,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Shop Staff & Live Permissions (${shopMembers.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(
                            onClick = onRefreshStaffList,
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Refresh", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (shopMembers.isEmpty()) {
                        Text(
                            text = "No staff members linked yet. Generate an invite code above and share it with your counter operator or accountant.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        shopMembers.forEach { member ->
                            val isOwnerRow = member.parsedRole == ShopRole.OWNER
                            val canToggle = access.isOwner && !isOwnerRow
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (!member.isActive) rokadColors.naamTint else rokadColors.rowAlt,
                                border = BorderStroke(1.dp, if (!member.isActive) rokadColors.naamBorder else rokadColors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${member.displayName.ifBlank { member.email.substringBefore("@") }} · ${member.voucherPrefix}-",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${member.email} · ${member.parsedRole.displayLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (canToggle) {
                                            OutlinedButton(
                                                onClick = { onToggleRevokeMember(member) },
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(1.dp, if (member.isActive) rokadColors.naamBorder else rokadColors.jamaBorder),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.height(32.dp).testTag("revoke_member_${member.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Block,
                                                    contentDescription = null,
                                                    tint = if (member.isActive) rokadColors.naam else rokadColors.jama,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(Modifier.width(3.dp))
                                                Text(
                                                    text = if (member.isActive) "Revoke" else "Restore",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (member.isActive) rokadColors.naam else rokadColors.jama
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = if (member.isActive) member.parsedRole.shortBadge else "REVOKED",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (member.isActive) rokadColors.jama else rokadColors.naam
                                            )
                                        }
                                    }

                                    if (canToggle && member.isActive) {
                                        HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                                        PermissionToggleRow(
                                            label = "Edit Posted Bills",
                                            checked = member.canEditBills,
                                            onCheckedChange = { onUpdateMemberPermissions(member.copy(canEditBills = it)) }
                                        )
                                        PermissionToggleRow(
                                            label = "Delete Posted Bills",
                                            checked = member.canDeleteBills,
                                            onCheckedChange = { onUpdateMemberPermissions(member.copy(canDeleteBills = it)) }
                                        )
                                        PermissionToggleRow(
                                            label = "Give Bill Discounts",
                                            checked = member.canGiveDiscount,
                                            onCheckedChange = { onUpdateMemberPermissions(member.copy(canGiveDiscount = it)) }
                                        )
                                        PermissionToggleRow(
                                            label = "View GST & Final A/c",
                                            checked = member.canViewGst,
                                            onCheckedChange = { onUpdateMemberPermissions(member.copy(canViewGst = it)) }
                                        )
                                        PermissionToggleRow(
                                            label = "View Profit Reports",
                                            checked = member.canViewProfit,
                                            onCheckedChange = { onUpdateMemberPermissions(member.copy(canViewProfit = it)) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
