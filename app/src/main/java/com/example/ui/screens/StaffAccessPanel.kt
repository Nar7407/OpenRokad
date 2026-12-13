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
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.MonoNumeralFontFamily
import com.example.ui.theme.localizedRole
import com.example.ui.theme.localizedRoleShort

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
    val strings = LocalStrings.current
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
                        Text(strings.t("Role & Counter Bill Prefix", "भूमिका व काउंटर बिल उपसर्ग"), style = MaterialTheme.typography.titleMedium)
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
                            text = if (settings.isAccessRevoked) strings.t("REVOKED", "निरस्त") else localizedRole(settings.shopRole, strings.language),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                            color = if (settings.isAccessRevoked) rokadColors.naam else rokadColors.jama,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = strings.t(
                        "Every voucher created on this device gets prefix \"${settings.resolvedVoucherPrefix}-\" (${settings.resolvedVoucherPrefix}-101) so multiple offline counters never collide.",
                        "इस उपकरण पर बने हर वाउचर में \"${settings.resolvedVoucherPrefix}-\" (${settings.resolvedVoucherPrefix}-101) उपसर्ग जुड़ेगा ताकि ऑफ़लाइन काउंटरों में नंबर न टकराएँ।"
                    ),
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
                        label = { Text(strings.t("Custom Device Prefix (e.g. C3)", "कस्टम काउंटर उपसर्ग (जैसे C3)")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onUpdateVoucherPrefix(customPrefix) },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(50.dp)
                    ) { Text(strings.t("Set", "सेट करें")) }
                }

                if (googleSession.isSignedIn && settings.cloudShopId.isBlank()) {
                    Button(
                        onClick = onOpenShopOnboarding,
                        colors = ButtonDefaults.buttonColors(containerColor = rokadColors.navyHeader),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp).testTag("staff_panel_connect_shop_button")
                    ) {
                        Text(strings.t("Create My Shop or Join with Owner Code", "मेरी दुकान बनाएँ या मालिक कोड से जुड़ें"), color = Color.White)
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
                            Text(strings.t("Unlimited Staff Invite Codes", "असीमित स्टाफ आमंत्रण कोड"), style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(onClick = onRefreshStaffList, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Refresh, contentDescription = strings.t("Refresh staff & codes", "स्टाफ व कोड ताज़ा करें"), modifier = Modifier.size(18.dp))
                        }
                    }

                    Text(
                        text = strings.t(
                            "Generate unlimited 6-character invite codes for employees signing in with their personal @gmail.com.",
                            "अपने व्यक्तिगत जीमेल से साइन-इन करने वाले कर्मचारियों के लिए असीमित 6-अक्षर आमंत्रण कोड बनाएँ।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(
                            ShopRole.COUNTER_OPERATOR,
                            ShopRole.ACCOUNTANT,
                            ShopRole.MANAGER
                        ).forEach { role ->
                            FilterChip(
                                selected = selectedInviteRole == role,
                                onClick = { selectedInviteRole = role },
                                label = { Text(localizedRoleShort(role, strings.language), maxLines = 1, style = MaterialTheme.typography.labelSmall) },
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
                                text = if (isMultiUse) strings.t("Multi-Use Code", "बहु-उपयोग कोड") else strings.t("Single-Use Code", "एकल-उपयोग कोड"),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = if (isMultiUse) {
                                    strings.t("Multiple staff members can join with this code", "इस कोड से कई कर्मचारी जुड़ सकते हैं")
                                } else {
                                    strings.t("Expires automatically after 1 staff joins", "1 कर्मचारी के जुड़ने के बाद स्वतः समाप्त")
                                },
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
                            text = strings.t(
                                "Generate ${localizedRoleShort(selectedInviteRole, strings.language)} Invite Code",
                                "${localizedRoleShort(selectedInviteRole, strings.language)} आमंत्रण कोड बनाएँ"
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    val activeInvites = shopInvites.filter { it.isActive }
                    if (activeInvites.isNotEmpty()) {
                        HorizontalDivider(color = rokadColors.border)
                        Text(
                            text = strings.t("ACTIVE INVITE CODES (${activeInvites.size})", "सक्रिय आमंत्रण कोड (${activeInvites.size})"),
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
                                                    text = localizedRoleShort(invite.parsedRole, strings.language),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                    color = rokadColors.jama,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = (if (invite.isMultiUse) strings.t("Multi-use", "बहु-उपयोग") else strings.t("Single-use", "एकल-उपयोग")) +
                                                strings.t(" · Used ${invite.usesCount}x", " · उपयोग ${invite.usesCount} बार"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(invite.code))
                                            onShowCopiedToast(strings.t("Invite code ${invite.code} copied.", "आमंत्रण कोड ${invite.code} कॉपी हो गया।"))
                                        },
                                        modifier = Modifier.size(36.dp).testTag("copy_invite_${invite.code}")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = strings.t("Copy invite code", "आमंत्रण कोड कॉपी करें"), modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = { onShareInviteWhatsApp(invite) },
                                        modifier = Modifier.size(36.dp).testTag("share_invite_wa_${invite.code}")
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = strings.t("Share invite on WhatsApp", "व्हाट्सऐप पर आमंत्रण भेजें"), tint = rokadColors.jama, modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeactivateInvite(invite) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = strings.t("Deactivate invite code", "आमंत्रण कोड बंद करें"), tint = rokadColors.naam, modifier = Modifier.size(17.dp))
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
                            Text(strings.t("Shop Staff & Live Permissions (${shopMembers.size})", "दुकान स्टाफ व लाइव अनुमतियाँ (${shopMembers.size})"), style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(
                            onClick = onRefreshStaffList,
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(strings.t("Refresh", "ताज़ा करें"), style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (shopMembers.isEmpty()) {
                        Text(
                            text = strings.t(
                                "No staff members linked yet. Generate an invite code above and share it with your counter operator or accountant.",
                                "अभी कोई कर्मचारी जुड़ा नहीं है। ऊपर आमंत्रण कोड बनाएँ और अपने काउंटर ऑपरेटर या मुनीम को भेजें।"
                            ),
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
                                                text = "${member.email} · ${localizedRole(member.parsedRole, strings.language)}",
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
                                                    text = if (member.isActive) strings.t("Revoke", "हटाएँ") else strings.t("Restore", "बहाल करें"),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (member.isActive) rokadColors.naam else rokadColors.jama
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = if (member.isActive) localizedRoleShort(member.parsedRole, strings.language) else strings.t("REVOKED", "निरस्त"),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (member.isActive) rokadColors.jama else rokadColors.naam
                                            )
                                        }
                                    }

                                    if (canToggle && member.isActive) {
                                        HorizontalDivider(thickness = 0.75.dp, color = rokadColors.border)
                                        PermissionToggleRow(
                                            label = strings.t("Edit Posted Bills", "दर्ज बिल संपादित करें"),
                                            checked = member.canEditBills,
                                            onCheckedChange = { onUpdateMemberPermissions(member.copy(canEditBills = it)) }
                                        )
                                        PermissionToggleRow(
                                            label = strings.t("Delete Posted Bills", "दर्ज बिल हटाएँ"),
                                            checked = member.canDeleteBills,
                                            onCheckedChange = { onUpdateMemberPermissions(member.copy(canDeleteBills = it)) }
                                        )
                                        PermissionToggleRow(
                                            label = strings.t("Give Bill Discounts", "बिल पर छूट दें"),
                                            checked = member.canGiveDiscount,
                                            onCheckedChange = { onUpdateMemberPermissions(member.copy(canGiveDiscount = it)) }
                                        )
                                        PermissionToggleRow(
                                            label = strings.t("View GST & Final A/c", "जीएसटी व फाइनल खाते देखें"),
                                            checked = member.canViewGst,
                                            onCheckedChange = { onUpdateMemberPermissions(member.copy(canViewGst = it)) }
                                        )
                                        PermissionToggleRow(
                                            label = strings.t("View Profit Reports", "लाभ-हानि रिपोर्ट देखें"),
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
