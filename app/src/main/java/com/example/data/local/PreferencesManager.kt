package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.EffectiveAccess
import com.example.domain.model.ShopRole
import com.example.domain.model.StaffPermissions
import com.example.ui.theme.AccountingMode
import com.example.ui.theme.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.rokadDataStore: DataStore<Preferences> by preferencesDataStore(name = "rokad_khata_prefs")

enum class RemoteBackendType {
    SUPABASE,
    POCKETBASE,
    NONE
}

data class ShopSettings(
    val deviceId: String = "",
    val activeCompanyId: String = "default-co",
    /** Cloud Supabase shop UUID when linked to a multi-user shop */
    val cloudShopId: String = "",
    val isCompanySetupComplete: Boolean = false,
    val hasChosenOfflineLocalMode: Boolean = false,
    val financialYear: String = "2026-27",
    val language: AppLanguage = AppLanguage.EN,
    val accountingMode: AccountingMode = AccountingMode.MAHAJANI,
    val shopRole: ShopRole = ShopRole.OWNER,
    val permissions: StaffPermissions = StaffPermissions.defaultFor(ShopRole.OWNER),
    val isAccessRevoked: Boolean = false,
    /** Per-device voucher prefix (OWN, MGR, ACC, C1, C2...) preventing offline bill collisions */
    val deviceVoucherPrefix: String = "OWN",
    /** yyyy-MM-dd: entries on or before this date are frozen against edits/deletes */
    val frozenBeforeDate: String = "",
    val autoBackupOnClose: Boolean = true,
    val shopName: String = "",
    val shopPhone: String = "",
    val shopGstin: String = "",
    val shopAddress: String = "",
    val shopUpiId: String = "",
    val baseOpeningCash: Double = 0.0,
    val remoteBackendType: RemoteBackendType = RemoteBackendType.SUPABASE,
    val remoteBaseUrl: String = "",
    val remoteAuthToken: String = "",
    val remoteCollection: String = "sync_events",
    val backgroundSyncEnabled: Boolean = true,
    val lastSyncedAt: Long = 0L,
    val printerWidthMm: Int = 58,
    val lastPrinterName: String = "",
    val lastPrinterAddress: String = "",
    val lanSyncPin: String = "4829"
) {
    val effectiveAccess: EffectiveAccess
        get() = EffectiveAccess(
            role = shopRole,
            permissions = permissions,
            isRevoked = isAccessRevoked
        )

    val effectiveShopId: String
        get() = cloudShopId.ifBlank { activeCompanyId }

    val resolvedVoucherPrefix: String
        get() = deviceVoucherPrefix.trim().uppercase()
            .replace(Regex("[^A-Z0-9]"), "")
            .take(5)
            .ifBlank { shopRole.defaultVoucherPrefix }
}

class PreferencesManager(private val context: Context) {

    private object Keys {
        val DEVICE_ID = stringPreferencesKey("device_id")
        val ACTIVE_COMPANY_ID = stringPreferencesKey("active_company_id")
        val CLOUD_SHOP_ID = stringPreferencesKey("cloud_shop_id")
        val COMPANY_SETUP_COMPLETE = booleanPreferencesKey("company_setup_complete")
        val OFFLINE_LOCAL_MODE_CHOSEN = booleanPreferencesKey("offline_local_mode_chosen")
        val FINANCIAL_YEAR = stringPreferencesKey("financial_year")
        val LANGUAGE = stringPreferencesKey("language")
        val ACCOUNTING_MODE = stringPreferencesKey("accounting_mode")
        val SHOP_ROLE = stringPreferencesKey("shop_role")
        val PERM_EDIT_BILLS = booleanPreferencesKey("perm_edit_bills")
        val PERM_DELETE_BILLS = booleanPreferencesKey("perm_delete_bills")
        val PERM_GIVE_DISCOUNT = booleanPreferencesKey("perm_give_discount")
        val PERM_VIEW_GST = booleanPreferencesKey("perm_view_gst")
        val PERM_VIEW_PROFIT = booleanPreferencesKey("perm_view_profit")
        val ACCESS_REVOKED = booleanPreferencesKey("access_revoked")
        val DEVICE_VOUCHER_PREFIX = stringPreferencesKey("device_voucher_prefix")
        val FROZEN_BEFORE_DATE = stringPreferencesKey("frozen_before_date")
        val AUTO_BACKUP_ON_CLOSE = booleanPreferencesKey("auto_backup_on_close")
        val SHOP_NAME = stringPreferencesKey("shop_name")
        val SHOP_PHONE = stringPreferencesKey("shop_phone")
        val SHOP_GSTIN = stringPreferencesKey("shop_gstin")
        val SHOP_ADDRESS = stringPreferencesKey("shop_address")
        val SHOP_UPI_ID = stringPreferencesKey("shop_upi_id")
        val BASE_OPENING_CASH = doublePreferencesKey("base_opening_cash")
        val REMOTE_BACKEND_TYPE = stringPreferencesKey("remote_backend_type")
        val REMOTE_BASE_URL = stringPreferencesKey("remote_base_url")
        val REMOTE_AUTH_TOKEN = stringPreferencesKey("remote_auth_token")
        val REMOTE_COLLECTION = stringPreferencesKey("remote_collection")
        val BG_SYNC_ENABLED = booleanPreferencesKey("bg_sync_enabled")
        val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
        val PRINTER_WIDTH_MM = intPreferencesKey("printer_width_mm")
        val LAST_PRINTER_NAME = stringPreferencesKey("last_printer_name")
        val LAST_PRINTER_ADDRESS = stringPreferencesKey("last_printer_address")
        val LAN_SYNC_PIN = stringPreferencesKey("lan_sync_pin")
    }

    val settingsFlow: Flow<ShopSettings> = context.rokadDataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.EN.code
        val modeName = prefs[Keys.ACCOUNTING_MODE] ?: AccountingMode.MAHAJANI.name
        val role = ShopRole.fromWire(prefs[Keys.SHOP_ROLE])
        val defaults = StaffPermissions.defaultFor(role)
        val backendName = prefs[Keys.REMOTE_BACKEND_TYPE] ?: RemoteBackendType.SUPABASE.name
        ShopSettings(
            deviceId = prefs[Keys.DEVICE_ID] ?: "",
            activeCompanyId = prefs[Keys.ACTIVE_COMPANY_ID] ?: "default-co",
            cloudShopId = prefs[Keys.CLOUD_SHOP_ID] ?: "",
            isCompanySetupComplete = prefs[Keys.COMPANY_SETUP_COMPLETE] ?: false,
            hasChosenOfflineLocalMode = prefs[Keys.OFFLINE_LOCAL_MODE_CHOSEN] ?: false,
            financialYear = prefs[Keys.FINANCIAL_YEAR] ?: "2026-27",
            language = if (langCode == AppLanguage.HI.code) AppLanguage.HI else AppLanguage.EN,
            accountingMode = runCatching { AccountingMode.valueOf(modeName) }.getOrDefault(AccountingMode.MAHAJANI),
            shopRole = role,
            permissions = StaffPermissions(
                canEditBills = prefs[Keys.PERM_EDIT_BILLS] ?: defaults.canEditBills,
                canDeleteBills = prefs[Keys.PERM_DELETE_BILLS] ?: defaults.canDeleteBills,
                canGiveDiscount = prefs[Keys.PERM_GIVE_DISCOUNT] ?: defaults.canGiveDiscount,
                canViewGST = prefs[Keys.PERM_VIEW_GST] ?: defaults.canViewGST,
                canViewProfit = prefs[Keys.PERM_VIEW_PROFIT] ?: defaults.canViewProfit
            ),
            isAccessRevoked = prefs[Keys.ACCESS_REVOKED] ?: false,
            deviceVoucherPrefix = prefs[Keys.DEVICE_VOUCHER_PREFIX] ?: role.defaultVoucherPrefix,
            frozenBeforeDate = prefs[Keys.FROZEN_BEFORE_DATE] ?: "",
            autoBackupOnClose = prefs[Keys.AUTO_BACKUP_ON_CLOSE] ?: true,
            shopName = prefs[Keys.SHOP_NAME] ?: "",
            shopPhone = prefs[Keys.SHOP_PHONE] ?: "",
            shopGstin = prefs[Keys.SHOP_GSTIN] ?: "",
            shopAddress = prefs[Keys.SHOP_ADDRESS] ?: "",
            shopUpiId = prefs[Keys.SHOP_UPI_ID] ?: "",
            baseOpeningCash = prefs[Keys.BASE_OPENING_CASH] ?: 0.0,
            remoteBackendType = runCatching { RemoteBackendType.valueOf(backendName) }
                .getOrDefault(RemoteBackendType.SUPABASE),
            remoteBaseUrl = prefs[Keys.REMOTE_BASE_URL] ?: "",
            remoteAuthToken = prefs[Keys.REMOTE_AUTH_TOKEN] ?: "",
            remoteCollection = prefs[Keys.REMOTE_COLLECTION] ?: "sync_events",
            backgroundSyncEnabled = prefs[Keys.BG_SYNC_ENABLED] ?: true,
            lastSyncedAt = prefs[Keys.LAST_SYNCED_AT] ?: 0L,
            printerWidthMm = prefs[Keys.PRINTER_WIDTH_MM] ?: 58,
            lastPrinterName = prefs[Keys.LAST_PRINTER_NAME] ?: "",
            lastPrinterAddress = prefs[Keys.LAST_PRINTER_ADDRESS] ?: "",
            lanSyncPin = prefs[Keys.LAN_SYNC_PIN] ?: "4829"
        )
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.rokadDataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val generated = "android-${UUID.randomUUID().toString().take(8)}"
        context.rokadDataStore.edit { it[Keys.DEVICE_ID] = generated }
        return generated
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.rokadDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun toggleLanguage() {
        context.rokadDataStore.edit { prefs ->
            val current = prefs[Keys.LANGUAGE] ?: AppLanguage.EN.code
            prefs[Keys.LANGUAGE] = if (current == AppLanguage.EN.code) AppLanguage.HI.code else AppLanguage.EN.code
        }
    }

    suspend fun setAccountingMode(mode: AccountingMode) {
        context.rokadDataStore.edit { it[Keys.ACCOUNTING_MODE] = mode.name }
    }

    suspend fun completeCompanySetup(
        companyId: String,
        shopName: String,
        gstin: String,
        financialYear: String,
        openingCash: Double
    ) {
        context.rokadDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_COMPANY_ID] = companyId
            prefs[Keys.SHOP_NAME] = shopName.trim()
            prefs[Keys.SHOP_GSTIN] = gstin.trim().uppercase()
            prefs[Keys.FINANCIAL_YEAR] = financialYear.trim().ifEmpty { "2026-27" }
            prefs[Keys.BASE_OPENING_CASH] = openingCash
            prefs[Keys.COMPANY_SETUP_COMPLETE] = true
        }
    }

    suspend fun bindCloudShopMembership(
        cloudShopId: String,
        shopName: String,
        role: ShopRole,
        permissions: StaffPermissions,
        voucherPrefix: String,
        isRevoked: Boolean = false
    ) {
        context.rokadDataStore.edit { prefs ->
            prefs[Keys.CLOUD_SHOP_ID] = cloudShopId.trim()
            if (shopName.isNotBlank()) prefs[Keys.SHOP_NAME] = shopName.trim()
            prefs[Keys.SHOP_ROLE] = role.wireValue
            prefs[Keys.PERM_EDIT_BILLS] = permissions.canEditBills
            prefs[Keys.PERM_DELETE_BILLS] = permissions.canDeleteBills
            prefs[Keys.PERM_GIVE_DISCOUNT] = permissions.canGiveDiscount
            prefs[Keys.PERM_VIEW_GST] = permissions.canViewGST
            prefs[Keys.PERM_VIEW_PROFIT] = permissions.canViewProfit
            prefs[Keys.ACCESS_REVOKED] = isRevoked
            prefs[Keys.DEVICE_VOUCHER_PREFIX] = voucherPrefix.trim().uppercase()
                .replace(Regex("[^A-Z0-9]"), "")
                .take(5)
                .ifBlank { role.defaultVoucherPrefix }
            prefs[Keys.COMPANY_SETUP_COMPLETE] = true
        }
    }

    suspend fun clearCloudShopMembership() {
        context.rokadDataStore.edit { prefs ->
            prefs[Keys.CLOUD_SHOP_ID] = ""
            prefs[Keys.SHOP_ROLE] = ShopRole.OWNER.wireValue
            val defaults = StaffPermissions.defaultFor(ShopRole.OWNER)
            prefs[Keys.PERM_EDIT_BILLS] = defaults.canEditBills
            prefs[Keys.PERM_DELETE_BILLS] = defaults.canDeleteBills
            prefs[Keys.PERM_GIVE_DISCOUNT] = defaults.canGiveDiscount
            prefs[Keys.PERM_VIEW_GST] = defaults.canViewGST
            prefs[Keys.PERM_VIEW_PROFIT] = defaults.canViewProfit
            prefs[Keys.ACCESS_REVOKED] = false
            prefs[Keys.DEVICE_VOUCHER_PREFIX] = ShopRole.OWNER.defaultVoucherPrefix
            prefs[Keys.OFFLINE_LOCAL_MODE_CHOSEN] = false
        }
    }

    suspend fun setOfflineLocalModeChosen(chosen: Boolean) {
        context.rokadDataStore.edit { prefs ->
            prefs[Keys.OFFLINE_LOCAL_MODE_CHOSEN] = chosen
        }
    }

    suspend fun setDeviceVoucherPrefix(prefix: String) {
        val clean = prefix.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").take(5)
        if (clean.isNotBlank()) {
            context.rokadDataStore.edit { it[Keys.DEVICE_VOUCHER_PREFIX] = clean }
        }
    }

    suspend fun setActiveCompany(
        companyId: String,
        name: String,
        gstin: String,
        phone: String,
        address: String,
        upiId: String,
        openingCash: Double,
        financialYear: String = "2026-27"
    ) {
        context.rokadDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_COMPANY_ID] = companyId
            prefs[Keys.SHOP_NAME] = name
            prefs[Keys.SHOP_GSTIN] = gstin
            prefs[Keys.SHOP_PHONE] = phone
            prefs[Keys.SHOP_ADDRESS] = address
            prefs[Keys.SHOP_UPI_ID] = upiId
            prefs[Keys.BASE_OPENING_CASH] = openingCash
            prefs[Keys.FINANCIAL_YEAR] = financialYear
            prefs[Keys.COMPANY_SETUP_COMPLETE] = true
        }
    }

    suspend fun setShopRoleLocal(role: ShopRole) {
        val defaults = StaffPermissions.defaultFor(role)
        context.rokadDataStore.edit { prefs ->
            prefs[Keys.SHOP_ROLE] = role.wireValue
            prefs[Keys.PERM_EDIT_BILLS] = defaults.canEditBills
            prefs[Keys.PERM_DELETE_BILLS] = defaults.canDeleteBills
            prefs[Keys.PERM_GIVE_DISCOUNT] = defaults.canGiveDiscount
            prefs[Keys.PERM_VIEW_GST] = defaults.canViewGST
            prefs[Keys.PERM_VIEW_PROFIT] = defaults.canViewProfit
            prefs[Keys.ACCESS_REVOKED] = false
            prefs[Keys.DEVICE_VOUCHER_PREFIX] = role.defaultVoucherPrefix
        }
    }

    suspend fun setFrozenBeforeDate(dateIso: String) {
        context.rokadDataStore.edit { it[Keys.FROZEN_BEFORE_DATE] = dateIso.trim() }
    }

    suspend fun setAutoBackupOnClose(enabled: Boolean) {
        context.rokadDataStore.edit { it[Keys.AUTO_BACKUP_ON_CLOSE] = enabled }
    }

    suspend fun updateShopProfile(
        shopName: String,
        shopPhone: String,
        shopGstin: String,
        shopAddress: String,
        shopUpiId: String,
        openingCash: Double
    ) {
        context.rokadDataStore.edit { prefs ->
            prefs[Keys.SHOP_NAME] = shopName.trim()
            prefs[Keys.SHOP_PHONE] = shopPhone.trim()
            prefs[Keys.SHOP_GSTIN] = shopGstin.trim().uppercase()
            prefs[Keys.SHOP_ADDRESS] = shopAddress.trim()
            prefs[Keys.SHOP_UPI_ID] = shopUpiId.trim()
            prefs[Keys.BASE_OPENING_CASH] = openingCash
            prefs[Keys.COMPANY_SETUP_COMPLETE] = true
        }
    }

    suspend fun updateRemoteSyncConfig(
        backendType: RemoteBackendType,
        baseUrl: String,
        authToken: String,
        collection: String,
        backgroundSyncEnabled: Boolean
    ) {
        context.rokadDataStore.edit { prefs ->
            prefs[Keys.REMOTE_BACKEND_TYPE] = backendType.name
            prefs[Keys.REMOTE_BASE_URL] = baseUrl.trim().trimEnd('/')
            prefs[Keys.REMOTE_AUTH_TOKEN] = authToken.trim()
            prefs[Keys.REMOTE_COLLECTION] = collection.trim().ifEmpty { "sync_events" }
            prefs[Keys.BG_SYNC_ENABLED] = backgroundSyncEnabled
        }
    }

    suspend fun setSyncBackendType(backendType: RemoteBackendType) {
        context.rokadDataStore.edit { prefs ->
            prefs[Keys.REMOTE_BACKEND_TYPE] = backendType.name
            if (backendType != RemoteBackendType.NONE) {
                prefs[Keys.BG_SYNC_ENABLED] = true
            }
        }
    }

    suspend fun updateLastSyncedAt(timestamp: Long) {
        context.rokadDataStore.edit { prefs -> prefs[Keys.LAST_SYNCED_AT] = timestamp }
    }

    suspend fun updatePrinterSettings(widthMm: Int, name: String, address: String) {
        context.rokadDataStore.edit { prefs ->
            prefs[Keys.PRINTER_WIDTH_MM] = if (widthMm == 80) 80 else 58
            prefs[Keys.LAST_PRINTER_NAME] = name
            prefs[Keys.LAST_PRINTER_ADDRESS] = address
        }
    }

    suspend fun updateLanPin(pin: String) {
        context.rokadDataStore.edit { prefs ->
            prefs[Keys.LAN_SYNC_PIN] = pin.filter { it.isDigit() }.take(6).ifEmpty { "4829" }
        }
    }
}
