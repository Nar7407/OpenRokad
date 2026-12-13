package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalRokadColors
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.MonoNumeralFontFamily

/**
 * State 1 (`SIGNED_OUT`): Clean first-launch sign-in gate.
 * Never opens Company Setup automatically — offers Sign in with Google (@gmail.com)
 * or Continue in Offline Local Mode (straight to Rokad Panna).
 */
@Composable
fun SignedOutWelcomeModal(
    isBusy: Boolean,
    onSignInWithGoogle: () -> Unit,
    onContinueOfflineLocalMode: () -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current

    Dialog(
        onDismissRequest = { if (!isBusy) onContinueOfflineLocalMode() },
        properties = DialogProperties(
            dismissOnBackPress = !isBusy,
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
                .testTag("signed_out_welcome_modal")
        ) {
            Column {
                // Deep Munim Navy Brand Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rokadColors.navyHeader)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = strings.t("Open Rokad • KhataPanna", "ओपन रोकड़ • खाता पन्ना"),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            color = Color.White
                        )
                        Text(
                            text = strings.t(
                                "Bahi-Khata, GST Billing & Multi-Counter Live Sync",
                                "बही-खाता, जीएसटी बिलिंग और बहु-काउंटर लाइव सिंक"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = rokadColors.rowAlt,
                        border = BorderStroke(1.dp, rokadColors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDone,
                                contentDescription = null,
                                tint = rokadColors.jama,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.t(
                                    "Sign in with your personal Gmail account to create your shop as Owner or join an existing shop with a 6-character Staff Invite Code.",
                                    "मालिक के रूप में अपनी दुकान बनाने या 6-अक्षरीय स्टाफ निमंत्रण कोड से किसी मौजूदा दुकान में जुड़ने के लिए अपने व्यक्तिगत गूगल खाते से साइन इन करें।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onSignInWithGoogle,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = rokadColors.navyHeader,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("welcome_sign_in_google_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(strings.t("Signing in...", "साइन इन हो रहा है..."), color = Color.White)
                        } else {
                            Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = strings.t("Sign in with Google", "गूगल से साइन इन करें"),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onContinueOfflineLocalMode,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, rokadColors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("welcome_continue_offline_button")
                    ) {
                        Text(
                            text = strings.t("Continue in Offline Local Mode", "ऑफ़लाइन स्थानीय मोड में जारी रखें"),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

/**
 * State 2 (`NEEDS_SHOP_CHOICE`): Shown only when a signed-in user has no row in `shop_members`:
 *  Option 1: "Create My Shop (Owner)" -> transitions explicitly to `OWNER_COMPANY_SETUP` (`CompanySetupDialog`)
 *  Option 2: "Join Shop with Owner's Code (Staff)" -> redeems 6-char invite code via Supabase RPC and goes straight to `READY`
 */
@Composable
fun ShopOnboardingModal(
    userEmail: String,
    defaultDisplayName: String,
    isBusy: Boolean,
    errorMessage: String?,
    onChooseCreateOwnerShop: () -> Unit,
    onJoinShopWithCode: (inviteCode: String, displayName: String) -> Unit,
    onContinueOfflineLocal: () -> Unit
) {
    val strings = LocalStrings.current
    val rokadColors = LocalRokadColors.current
    var selectedMode by remember { mutableIntStateOf(0) } // 0 = Create Owner Shop, 1 = Join Staff
    var inviteCode by remember { mutableStateOf("") }
    var staffDisplayName by remember(defaultDisplayName) { mutableStateOf(defaultDisplayName) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (!isBusy) onContinueOfflineLocal() },
        properties = DialogProperties(
            dismissOnBackPress = !isBusy,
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
                .padding(horizontal = 16.dp)
                .testTag("shop_onboarding_modal")
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // Deep Munim Navy Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rokadColors.navyHeader)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = strings.t("Choose Your Shop Role", "अपनी दुकान की भूमिका चुनें"),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp
                        ),
                        color = Color.White
                    )
                    Text(
                        text = strings.t(
                            "Signed in as ${userEmail.ifBlank { "Google Account" }}",
                            "साइन इन खाता: ${userEmail.ifBlank { "गूगल खाता" }}"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Two Crisp Mode Selector Cards
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OnboardingModeTile(
                            title = strings.t("Create My Shop", "मेरी दुकान बनाएँ"),
                            subtitle = strings.t("Owner (Full Access)", "मालिक (पूर्ण अधिकार)"),
                            icon = Icons.Filled.Storefront,
                            selected = selectedMode == 0,
                            tag = "onboarding_mode_create_owner",
                            onClick = {
                                selectedMode = 0
                                validationError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        OnboardingModeTile(
                            title = strings.t("Join with Code", "कोड से जुड़ें"),
                            subtitle = strings.t("Staff / Counter", "स्टाफ / काउंटर"),
                            icon = Icons.Filled.Badge,
                            selected = selectedMode == 1,
                            tag = "onboarding_mode_join_staff",
                            onClick = {
                                selectedMode = 1
                                validationError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (selectedMode == 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = rokadColors.rowAlt,
                            border = BorderStroke(1.dp, rokadColors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.t(
                                    "Set up your firm name, optional GSTIN, financial year, and opening cash balance. You can invite Counter Operators, Accountants, and Managers with 6-character codes anytime.",
                                    "अपनी फर्म का नाम, वैकल्पिक जीएसटीआईएन, वित्तीय वर्ष और प्रारंभिक रोकड़ शेष सेट करें। आप कभी भी 6-अक्षरीय कोड से काउंटर ऑपरेटर, मुनीम और प्रबंधक को जोड़ सकते हैं।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = strings.t(
                                    "Enter the 6-character invite code shared by your Shop Owner. Your role, shop name, items, parties, and vouchers will sync automatically—no company setup needed.",
                                    "अपने दुकान मालिक द्वारा साझा किया गया 6-अक्षरीय निमंत्रण कोड दर्ज करें। आपकी भूमिका, दुकान का नाम, माल, पार्टियाँ और वाउचर स्वतः सिंक हो जाएँगे—कंपनी सेटअप की आवश्यकता नहीं है।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = inviteCode,
                                onValueChange = { raw ->
                                    inviteCode = raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
                                    validationError = null
                                },
                                label = { Text(strings.t("6-Character Owner Invite Code", "6-अक्षरीय मालिक निमंत्रण कोड")) },
                                placeholder = { Text(strings.t("e.g. RK7M4P", "उदा. RK7M4P")) },
                                singleLine = true,
                                shape = RoundedCornerShape(6.dp),
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MonoNumeralFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 3.sp
                                ),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_invite_code_input")
                            )
                            OutlinedTextField(
                                value = staffDisplayName,
                                onValueChange = { staffDisplayName = it },
                                label = { Text(strings.t("Your Name (shown on bills)", "आपका नाम (बिल पर दिखेगा)")) },
                                singleLine = true,
                                shape = RoundedCornerShape(6.dp),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_staff_name_input")
                            )
                        }
                    }

                    val displayErr = validationError ?: errorMessage
                    if (!displayErr.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = rokadColors.naamTint,
                            border = BorderStroke(1.dp, rokadColors.naamBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = displayErr,
                                style = MaterialTheme.typography.labelSmall,
                                color = rokadColors.naam,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = rokadColors.border)

                    Button(
                        onClick = {
                            if (selectedMode == 0) {
                                onChooseCreateOwnerShop()
                            } else {
                                if (inviteCode.length != 6) {
                                    validationError = strings.t(
                                        "Enter the 6-character code from your Shop Owner.",
                                        "अपने दुकान मालिक का 6-अक्षरीय कोड दर्ज करें।"
                                    )
                                } else {
                                    onJoinShopWithCode(inviteCode, staffDisplayName.trim())
                                }
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedMode == 0) rokadColors.navyHeader else rokadColors.jama
                        ),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("onboarding_submit_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(strings.t("Connecting...", "जुड़ रहा है..."), color = Color.White)
                        } else {
                            Text(
                                text = if (selectedMode == 0) {
                                    strings.t("Create My Shop (Owner)", "मेरी दुकान बनाएँ (मालिक)")
                                } else {
                                    strings.t("Join Shop & Sync Books", "दुकान से जुड़ें और बही सिंक करें")
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }

                    TextButton(
                        onClick = onContinueOfflineLocal,
                        enabled = !isBusy,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("onboarding_continue_offline_button")
                    ) {
                        Text(
                            text = strings.t("Continue in Offline Local Mode", "ऑफ़लाइन स्थानीय मोड में जारी रखें"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingModeTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rokadColors = LocalRokadColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) rokadColors.navyHeader else rokadColors.rowAlt)
            .border(
                1.dp,
                if (selected) rokadColors.navyHeader else rokadColors.border,
                RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag(tag)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else rokadColors.navyHeader,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (selected) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
