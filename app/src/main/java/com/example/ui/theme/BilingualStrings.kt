package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.sync.SyncBadgeStatus
import com.example.domain.model.ShopRole

enum class AppLanguage(val code: String, val toggleLabel: String) {
    EN("en", "EN"),
    HI("hi", "हिं")
}

enum class AccountingMode(val labelEn: String, val labelHi: String) {
    MAHAJANI("Mahajani (Jama/Naam)", "महाजनी (जमा/नाम)"),
    WESTERN("Western (Cr/Dr)", "आधुनिक (क्रेडिट/डेबिट)")
}

@Immutable
data class BilingualStrings(
    val language: AppLanguage,
    val appTitle: String,
    // Short 1-word bottom nav tabs (Zero truncation on 360dp)
    val tabRokad: String,
    val tabBill: String,
    val tabParties: String,
    val tabMore: String,
    // Ledger & Terminology (adapts to Mahajani vs Western)
    val openingCash: String,
    val closingCashInHand: String,
    val jamaHeader: String,
    val naamHeader: String,
    val jamaColHeader: String,
    val naamColHeader: String,
    val partyColHeader: String,
    val addJamaBtn: String,
    val addNaamBtn: String,
    val addBillBtn: String,
    val holaytiLabel: String,
    val uchantiLabel: String,
    val monthBookLabel: String,
    val rokadPannaLabel: String,
    val quickEntryTitle: String,
    val selectParty: String,
    val searchPartyHint: String,
    val walkInCash: String,
    val amount: String,
    val discountOrExpense: String,
    val narration: String,
    val paymentMode: String,
    val cash: String,
    val upi: String,
    val bank: String,
    val saveEntry: String,
    val cancel: String,
    val setupTitle: String,
    val setupSubtitle: String,
    val shopNameLabel: String,
    val gstinOptionalLabel: String,
    val financialYearLabel: String,
    val openingCashLabel: String,
    val startLedgerBtn: String,
    val skipSetupBtn: String,
    // Quick Bill
    val quickBillTitle: String,
    val saleMode: String,
    val purchaseMode: String,
    val inventoryOnlyMode: String,
    val scanBarcode: String,
    val scanDocument: String,
    val addItem: String,
    val talpatiHint: String,
    val rate: String,
    val lastBilledRate: String,
    val subtotal: String,
    val discount: String,
    val freightLabour: String,
    val roundOff: String,
    val grandTotal: String,
    val paidNow: String,
    val cashTendered: String,
    val returnChange: String,
    val saveAndPrint: String,
    val printReceipt: String,
    val shareWhatsapp: String,
    val sharePdf: String,
    // Parties / Takada
    val partiesTitle: String,
    val takadaTab: String,
    val interestTab: String,
    val remindersTab: String,
    val addParty: String,
    val partyName: String,
    val nicknameAlias: String,
    val phone: String,
    val gstin: String,
    val toReceive: String,
    val toPay: String,
    val settled: String,
    val clearAccount: String,
    val sendReminder: String,
    val exportLedgerPdf: String,
    val partyLedger: String,
    // More Hub
    val stockToolsTab: String,
    val caReportsTab: String,
    val syncOtgTab: String,
    val adminTab: String,
    val addStockItem: String,
    val lowStock: String,
    val syncNow: String,
    val syncedLabel: String,
    val printerSettings: String,
    val shopProfile: String
) {
    val isHindi: Boolean get() = language == AppLanguage.HI

    fun t(en: String, hi: String): String = if (language == AppLanguage.HI) hi else en
}

fun t(language: AppLanguage, en: String, hi: String): String =
    if (language == AppLanguage.HI) hi else en

fun localizedPaymentMode(mode: String, language: AppLanguage): String = when (mode.uppercase()) {
    "CASH" -> t(language, "Cash", "नकद")
    "UPI" -> t(language, "UPI", "यूपीआई")
    "BANK" -> t(language, "Bank", "बैंक")
    "CREDIT" -> t(language, "Credit", "उधार")
    else -> mode
}

fun localizedVoucherType(type: String, language: AppLanguage): String = when (type.uppercase()) {
    "SALE" -> t(language, "Sale", "बिक्री")
    "VIKRAY_PARCHI" -> t(language, "Vikray Parchi", "विक्रय पर्ची")
    "ESTIMATE" -> t(language, "Estimate", "अनुमान")
    "CHALLAN" -> t(language, "Challan", "चालान")
    "SALE_ORDER" -> t(language, "Sale Order", "बिक्री ऑर्डर")
    "PURCHASE" -> t(language, "Purchase", "खरीद")
    "PURCHASE_ORDER" -> t(language, "Pur Order", "खरीद ऑर्डर")
    "INVENTORY_ONLY" -> t(language, "Stock", "स्टॉक")
    else -> type.replace("_", " ")
}

fun localizedVoucherTitle(type: String, language: AppLanguage): String = when (type.uppercase()) {
    "PURCHASE" -> t(language, "PURCHASE VOUCHER", "खरीद वाउचर")
    "VIKRAY_PARCHI" -> t(language, "VIKRAY PARCHI", "विक्रय पर्ची")
    "ESTIMATE" -> t(language, "ESTIMATE / QUOTATION", "अनुमान पर्ची")
    "CHALLAN" -> t(language, "DELIVERY CHALLAN", "डिलीवरी चालान")
    "SALE_ORDER" -> t(language, "SALE ORDER", "बिक्री ऑर्डर")
    "PURCHASE_ORDER" -> t(language, "PURCHASE ORDER", "खरीद ऑर्डर")
    "INVENTORY_ONLY" -> t(language, "STOCK CHALLAN", "स्टॉक चालान")
    else -> t(language, "TAX INVOICE", "टैक्स बिल")
}

fun localizedRole(role: ShopRole, language: AppLanguage): String = when (role) {
    ShopRole.OWNER -> t(language, "Owner", "मालिक")
    ShopRole.MANAGER -> t(language, "Manager", "प्रबंधक")
    ShopRole.ACCOUNTANT -> t(language, "Accountant", "मुनीम")
    ShopRole.COUNTER_OPERATOR -> t(language, "Counter Operator", "काउंटर ऑपरेटर")
}

fun localizedRoleShort(role: ShopRole, language: AppLanguage): String = when (role) {
    ShopRole.OWNER -> t(language, "Owner", "मालिक")
    ShopRole.MANAGER -> t(language, "Manager", "प्रबंधक")
    ShopRole.ACCOUNTANT -> t(language, "Accountant", "मुनीम")
    ShopRole.COUNTER_OPERATOR -> t(language, "Counter", "काउंटर")
}

fun localizedRoleSubtitle(role: ShopRole, language: AppLanguage): String = when (role) {
    ShopRole.OWNER -> t(language, "Full shop control, staff & reports", "पूर्ण दुकान नियंत्रण, स्टाफ व रिपोर्ट")
    ShopRole.MANAGER -> t(language, "Billing, parties, stock & takada", "बिलिंग, पार्टी, स्टॉक व तकादा")
    ShopRole.ACCOUNTANT -> t(language, "GST, books, bank & CA reports", "जीएसटी, बही, बैंक व सीए रिपोर्ट")
    ShopRole.COUNTER_OPERATOR -> t(language, "POS billing & daily cash entry", "काउंटर बिलिंग व दैनिक रोकड़")
}

fun localizedPartyType(type: String, language: AppLanguage): String = when (type.uppercase()) {
    "CUSTOMER" -> t(language, "Customer", "ग्राहक")
    "SUPPLIER" -> t(language, "Supplier", "आपूर्तिकर्ता")
    "BOTH" -> t(language, "Both", "दोनों")
    else -> type
}

fun localizedDealerType(type: String, language: AppLanguage): String = when (type.uppercase()) {
    "REGULAR" -> t(language, "Regular", "नियमित")
    "COMPOSITION" -> t(language, "Composition", "कम्पोजिशन")
    "UNREGISTERED" -> t(language, "Unregistered", "अपंजीकृत")
    else -> type
}

fun localizedWageType(type: String, language: AppLanguage): String = when (type.uppercase()) {
    "DAILY" -> t(language, "Daily", "दैनिक")
    "MONTHLY" -> t(language, "Monthly", "मासिक")
    "HOURLY" -> t(language, "Hourly", "घंटेवार")
    else -> type
}

fun localizedSyncBadge(
    status: SyncBadgeStatus,
    pendingCount: Int,
    language: AppLanguage
): String = when (status) {
    SyncBadgeStatus.SYNCING -> t(language, "Syncing", "सिंक हो रहा")
    SyncBadgeStatus.LIVE_SYNCED -> t(language, "Live Synced", "लाइव सिंक")
    SyncBadgeStatus.OFFLINE_QUEUED -> if (pendingCount > 0) {
        t(language, "Offline ($pendingCount queued)", "ऑफ़लाइन ($pendingCount कतार)")
    } else {
        t(language, "Offline", "ऑफ़लाइन")
    }
    SyncBadgeStatus.LOCAL_OFFLINE -> if (pendingCount > 0) {
        t(language, "Local ($pendingCount)", "स्थानीय ($pendingCount)")
    } else {
        t(language, "Local Mode", "स्थानीय मोड")
    }
    SyncBadgeStatus.NEEDS_SIGN_IN -> if (pendingCount > 0) {
        t(language, "Sign In ($pendingCount)", "साइन-इन ($pendingCount)")
    } else {
        t(language, "Sign In", "साइन-इन")
    }
    SyncBadgeStatus.NEEDS_SHOP_SETUP -> t(language, "Setup Shop", "दुकान सेटअप")
    SyncBadgeStatus.ACCESS_REVOKED -> t(language, "Revoked", "निरस्त")
    SyncBadgeStatus.ERROR -> if (pendingCount > 0) {
        t(language, "Offline ($pendingCount queued)", "ऑफ़लाइन ($pendingCount कतार)")
    } else {
        t(language, "Retry Sync", "पुनः सिंक")
    }
}

fun localizedPrintFormatLabel(fileTag: String, language: AppLanguage): String = when (fileTag.uppercase()) {
    "A4" -> t(language, "A4", "ए4")
    "A5" -> t(language, "A5", "ए5")
    "80MM" -> t(language, "80mm", "80 मिमी")
    "58MM" -> t(language, "58mm", "58 मिमी")
    else -> fileTag
}

/**
 * Translates built-in system account/godown/default names when Hindi is active,
 * while preserving user-entered custom names untouched.
 */
fun localizedSystemText(raw: String, language: AppLanguage): String {
    if (language != AppLanguage.HI) return raw
    val trimmed = raw.trim()
    return when (trimmed.lowercase()) {
        "walk-in cash", "cash counter", "walk-in customer", "walk-in" -> "नकद काउंटर"
        "shop expense", "shop expenses" -> "दुकान खर्च"
        "cash-in-hand", "cash in hand" -> "नकद रोकड़"
        "main shop", "main godown" -> "मुख्य दुकान"
        "opening cash", "opening balance", "opening b/f" -> "प्रारंभिक शेष"
        "takada vasuli" -> "तकादा वसूली"
        "advance given" -> "एडवांस दिया"
        "sales", "sale" -> "बिक्री"
        "purchase" -> "खरीद"
        "round-off", "round off" -> "राउंड ऑफ"
        "settled", "full settlement" -> "पूर्ण चुकता"
        "unassigned", "general" -> "सामान्य"
        else -> {
            when {
                trimmed.startsWith("Bill ", ignoreCase = true) -> "बिल ${trimmed.removePrefix("Bill ").removePrefix("bill ")}"
                trimmed.startsWith("Uchanti Settlement", ignoreCase = true) -> "उचंती निपटान${trimmed.removePrefix("Uchanti Settlement")}"
                trimmed.startsWith("Byaj ", ignoreCase = true) -> "ब्याज ${trimmed.removePrefix("Byaj ")}"
                trimmed.startsWith("Interest ", ignoreCase = true) -> "ब्याज ${trimmed.removePrefix("Interest ")}"
                trimmed.startsWith("Salary ", ignoreCase = true) -> "वेतन ${trimmed.removePrefix("Salary ")}"
                trimmed.equals("Pair", ignoreCase = true) || trimmed.equals("Pairs", ignoreCase = true) -> "जोड़ी"
                trimmed.equals("Carton", ignoreCase = true) || trimmed.equals("Petti", ignoreCase = true) -> "पेटी / कार्टन"
                else -> raw
            }
        }
    }
}

fun localizedFootwearGroup(group: String, language: AppLanguage): String =
    when (group.trim().lowercase()) {
        "gents" -> t(language, "Gents", "जेंट्स")
        "ladies" -> t(language, "Ladies", "लेडीज")
        "kids" -> t(language, "Kids", "किड्स")
        else -> t(language, "General", "सामान्य")
    }

fun localizedFootwearColor(color: String, language: AppLanguage): String =
    when (color.trim().lowercase()) {
        "black" -> t(language, "Black", "काला")
        "brown" -> t(language, "Brown", "भूरा")
        "tan" -> t(language, "Tan", "टैन")
        "white" -> t(language, "White", "सफेद")
        "navy" -> t(language, "Navy", "नेवी ब्लू")
        "grey", "gray" -> t(language, "Grey", "ग्रे")
        "blue" -> t(language, "Blue", "नीला")
        "red" -> t(language, "Red", "लाल")
        else -> color
    }

fun resolveBilingualStrings(
    language: AppLanguage,
    mode: AccountingMode
): BilingualStrings {
    val isMahajani = mode == AccountingMode.MAHAJANI
    return if (language == AppLanguage.HI) {
        BilingualStrings(
            language = AppLanguage.HI,
            appTitle = "रोकड़ खाता",
            tabRokad = "रोकड़",
            tabBill = "बिल",
            tabParties = "पार्टी",
            tabMore = "अधिक",
            openingCash = "प्रारंभिक रोकड़",
            closingCashInHand = "अंतिम रोकड़ शेष",
            jamaHeader = if (isMahajani) "जमा (+)" else "क्रेडिट (+)",
            naamHeader = if (isMahajani) "नाम (-)" else "डेबिट (-)",
            jamaColHeader = if (isMahajani) "जमा (आवक)" else "क्रेडिट (आवक)",
            naamColHeader = if (isMahajani) "नाम (जावक)" else "डेबिट (जावक)",
            partyColHeader = "पार्टी / विवरण",
            addJamaBtn = if (isMahajani) "+ जमा" else "+ क्रेडिट",
            addNaamBtn = if (isMahajani) "+ नाम" else "+ डेबिट",
            addBillBtn = "+ बिल",
            holaytiLabel = if (isMahajani) "होलायती" else "खुदरा नकद",
            uchantiLabel = if (isMahajani) "उचंती" else "अग्रिम खाता",
            monthBookLabel = "मासिक",
            rokadPannaLabel = "रोकड़",
            quickEntryTitle = if (isMahajani) "रोकड़ प्रविष्टि" else "नकद वाउचर",
            selectParty = "पार्टी चुनें",
            searchPartyHint = "नाम, उपनाम या शहर खोजें...",
            walkInCash = "नकद काउंटर",
            amount = "राशि (₹)",
            discountOrExpense = "कसर / खर्च (₹)",
            narration = "विवरण / टिप्पणी",
            paymentMode = "माध्यम",
            cash = "नकद",
            upi = "यूपीआई",
            bank = "बैंक",
            saveEntry = "सहेजें",
            cancel = "रद्द करें",
            setupTitle = "कंपनी सेटअप",
            setupSubtitle = "अपना नया रोकड़ खाता शुरू करें",
            shopNameLabel = "दुकान / फर्म का नाम",
            gstinOptionalLabel = "जीएसटीआईएन (वैकल्पिक)",
            financialYearLabel = "वित्तीय वर्ष",
            openingCashLabel = "प्रारंभिक रोकड़ शेष (₹)",
            startLedgerBtn = "रोकड़ खाता शुरू करें",
            skipSetupBtn = "अभी छोड़ें (₹0.00 से शुरू)",
            quickBillTitle = "तुरंत बिल",
            saleMode = "बिक्री",
            purchaseMode = "खरीद",
            inventoryOnlyMode = "केवल स्टॉक",
            scanBarcode = "बारकोड",
            scanDocument = "बिल स्कैन",
            addItem = "+ सामान",
            talpatiHint = "तलपटी (10+12.5+8)",
            rate = "भाव (₹)",
            lastBilledRate = "पिछला भाव",
            subtotal = "कर योग्य",
            discount = "छूट (₹)",
            freightLabour = "भाड़ा/हमाली",
            roundOff = "राउंड ऑफ",
            grandTotal = "कुल देय",
            paidNow = "प्राप्त राशि",
            cashTendered = "दिया नकद",
            returnChange = "वापसी",
            saveAndPrint = "सेव व प्रिंट",
            printReceipt = "थर्मल प्रिंट",
            shareWhatsapp = "व्हाट्सऐप",
            sharePdf = "पीडीएफ भेजें",
            partiesTitle = if (isMahajani) "तकादा / फड़दी" else "बकाया सूची",
            takadaTab = if (isMahajani) "तकादा" else "बकाया",
            interestTab = "ब्याज सिम्युलेटर",
            remindersTab = "रिमाइंडर",
            addParty = "नई पार्टी",
            partyName = "पार्टी / फर्म का नाम",
            nicknameAlias = "उपनाम / संक्षिप्त नाम",
            phone = "मोबाइल / व्हाट्सऐप",
            gstin = "जीएसटीआईएन (ऑटो-फ़ेच)",
            toReceive = "लेना है",
            toPay = "देना है",
            settled = "चुकता",
            clearAccount = "खाता चुकता करें",
            sendReminder = "तकादा भेजें",
            exportLedgerPdf = "खाता पीडीएफ",
            partyLedger = "पार्टी खाता",
            stockToolsTab = "स्टॉक",
            caReportsTab = "रिपोर्ट",
            syncOtgTab = "सिंक / ओटीजी",
            adminTab = "सेटिंग्स",
            addStockItem = "+ सामान",
            lowStock = "कम स्टॉक",
            syncNow = "सिंक करें",
            syncedLabel = "सिंक्ड",
            printerSettings = "थर्मल प्रिंटर",
            shopProfile = "दुकान प्रोफ़ाइल"
        )
    } else {
        BilingualStrings(
            language = AppLanguage.EN,
            appTitle = "Rokad Khata",
            tabRokad = "Rokad",
            tabBill = "Bill",
            tabParties = "Parties",
            tabMore = "More",
            openingCash = "Opening Cash",
            closingCashInHand = "Closing Cash in Hand",
            jamaHeader = if (isMahajani) "JAMA (+)" else "RECEIPT Cr (+)",
            naamHeader = if (isMahajani) "NAAM (-)" else "PAYMENT Dr (-)",
            jamaColHeader = if (isMahajani) "JAMA (IN)" else "Cr (IN)",
            naamColHeader = if (isMahajani) "NAAM (OUT)" else "Dr (OUT)",
            partyColHeader = "PARTY / PARTICULARS",
            addJamaBtn = if (isMahajani) "+ JAMA (IN)" else "+ Cr (IN)",
            addNaamBtn = if (isMahajani) "+ NAAM (OUT)" else "+ Dr (OUT)",
            addBillBtn = "+ BILL",
            holaytiLabel = if (isMahajani) "Holayti" else "Petty Cash",
            uchantiLabel = if (isMahajani) "Uchanti" else "Advances",
            monthBookLabel = "Month",
            rokadPannaLabel = "Rokad",
            quickEntryTitle = if (isMahajani) "Rokad Entry" else "Cash Voucher",
            selectParty = "Select Party",
            searchPartyHint = "Search party, alias or city...",
            walkInCash = "Cash Counter",
            amount = "Amount (₹)",
            discountOrExpense = "Discount / Expense (₹)",
            narration = "Narration / Remark",
            paymentMode = "Mode",
            cash = "CASH",
            upi = "UPI",
            bank = "BANK",
            saveEntry = "Save",
            cancel = "Cancel",
            setupTitle = "Company Setup",
            setupSubtitle = "Configure your fresh ledger",
            shopNameLabel = "Shop / Firm Name",
            gstinOptionalLabel = "GSTIN (Optional)",
            financialYearLabel = "Financial Year",
            openingCashLabel = "Opening Cash Balance (₹)",
            startLedgerBtn = "Start Clean Ledger",
            skipSetupBtn = "Skip (Start at ₹0.00)",
            quickBillTitle = "Quick Bill",
            saleMode = "Sale",
            purchaseMode = "Purchase",
            inventoryOnlyMode = "Inv. Only",
            scanBarcode = "Barcode",
            scanDocument = "Doc Scan",
            addItem = "+ Item",
            talpatiHint = "Talpati (10+12.5+8)",
            rate = "Rate",
            lastBilledRate = "Last",
            subtotal = "Taxable",
            discount = "Discount",
            freightLabour = "Freight/Labour",
            roundOff = "Round Off",
            grandTotal = "Grand Total",
            paidNow = "Paid Now",
            cashTendered = "Cash Given",
            returnChange = "Return",
            saveAndPrint = "Save & Print",
            printReceipt = "Thermal Print",
            shareWhatsapp = "WhatsApp",
            sharePdf = "PDF",
            partiesTitle = if (isMahajani) "Takada / Fardi" else "Outstanding",
            takadaTab = if (isMahajani) "Takada" else "Parties",
            interestTab = "Interest Sim",
            remindersTab = "Reminders",
            addParty = "New Party",
            partyName = "Party / Firm Name",
            nicknameAlias = "Nickname / Alias",
            phone = "Mobile / WhatsApp",
            gstin = "GSTIN (Auto-Fetch)",
            toReceive = "Due",
            toPay = "Payable",
            settled = "Settled",
            clearAccount = "Clear Party Account",
            sendReminder = "WhatsApp",
            exportLedgerPdf = "Ledger PDF",
            partyLedger = "Party Ledger",
            stockToolsTab = "Stock",
            caReportsTab = "Reports",
            syncOtgTab = "Sync/OTG",
            adminTab = "Admin",
            addStockItem = "+ Item",
            lowStock = "Low",
            syncNow = "Sync Now",
            syncedLabel = "Synced",
            printerSettings = "Thermal Printer",
            shopProfile = "Shop & UPI"
        )
    }
}

val LocalStrings = staticCompositionLocalOf {
    resolveBilingualStrings(AppLanguage.EN, AccountingMode.MAHAJANI)
}
val LocalLanguage = staticCompositionLocalOf { AppLanguage.EN }
val LocalAccountingMode = staticCompositionLocalOf { AccountingMode.MAHAJANI }
