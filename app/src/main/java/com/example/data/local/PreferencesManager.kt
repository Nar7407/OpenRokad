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
import com.example.ui.theme.AccountingMode
import com.example.ui.theme.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.rokadDataStore: DataStore<Preferences> by preferencesDataStore(name = "rokad_khata_prefs")

enum class RemoteBackendType {
    GOOGLE_DRIVE,
    SUPABASE,
    POCKETBASE,
    NONE
}

enum class UserRole(val displayName: String, val canDeleteEntries: Boolean, val canModifyAdmin: Boolean) {
    OWNER("Owner (Full Access)", true, true),
    MUNIM("Munim (Edit, No Freeze Override)", true, false),
    STAFF("Billing Staff (Add Only)", false, false)
}

data class ShopSettings(
    val deviceId: String = "",
    val activeCompanyId: String = "default-co",
    val isCompanySetupComplete: Boolean = false,
    val financialYear: String = "2026-27",
    val language: AppLanguage = AppLanguage.EN,
    val accountingMode: AccountingMode = AccountingMode.MAHAJANI,
    val userRole: UserRole = UserRole.OWNER,
    /** yyyy-MM-dd: entries on or before this date are frozen against edits/deletes */
    val frozenBeforeDate: String = "",
    val autoBackupOnClose: Boolean = true,
    val shopName: String = "",
    val shopPhone: String = "",
    val shopGstin: String = "",
    val shopAddress: String = "",
    val shopUpiId: String = "",
    val baseOpeningCash: Double = 0.0,
    val remoteBackendType: RemoteBackendType = RemoteBackendType.GOOGLE_DRIVE,
    val remoteBaseUrl: String = "",
    val remoteAuthToken: String = "",
    val remoteCollection: String = "rokad_sync_events",
    val customWebClientId: String = "",
    val backgroundSyncEnabled: Boolean = true,
    val lastSyncedAt: Long = 0L,
    val printerWidthMm: Int = 58,
    val lastPrinterName: String = "",
    val lastPrinterAddress: String = "",
    val lanSyncPin: String = "4829"
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val DEVICE_ID = stringPreferencesKey("device_id")
        val ACTIVE_COMPANY_ID = stringPreferencesKey("active_company_id")
        val COMPANY_SETUP_COMPLETE = booleanPreferencesKey("company_setup_complete")
        val FINANCIAL_YEAR = stringPreferencesKey("financial_year")
        val LANGUAGE = stringPreferencesKey("language")
        val ACCOUNTING_MODE = stringPreferencesKey("accounting_mode")
        val USER_ROLE = stringPreferencesKey("user_role")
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
        val CUSTOM_WEB_CLIENT_ID = stringPreferencesKey("custom_web_client_id")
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
        val roleName = prefs[Keys.USER_ROLE] ?: UserRole.OWNER.name
        val backendName = prefs[Keys.REMOTE_BACKEND_TYPE] ?: RemoteBackendType.GOOGLE_DRIVE.name
        ShopSettings(
            deviceId = prefs[Keys.DEVICE_ID] ?: "",
            activeCompanyId = prefs[Keys.ACTIVE_COMPANY_ID] ?: "default-co",
            isCompanySetupComplete = prefs[Keys.COMPANY_SETUP_COMPLETE] ?: false,
            financialYear = prefs[Keys.FINANCIAL_YEAR] ?: "2026-27",
            language = if (langCode == AppLanguage.HI.code) AppLanguage.HI else AppLanguage.EN,
            accountingMode = runCatching { AccountingMode.valueOf(modeName) }.getOrDefault(AccountingMode.MAHAJANI),
            userRole = runCatching { UserRole.valueOf(roleName) }.getOrDefault(UserRole.OWNER),
            frozenBeforeDate = prefs[Keys.FROZEN_BEFORE_DATE] ?: "",
            autoBackupOnClose = prefs[Keys.AUTO_BACKUP_ON_CLOSE] ?: true,
            shopName = prefs[Keys.SHOP_NAME] ?: "",
            shopPhone = prefs[Keys.SHOP_PHONE] ?: "",
            shopGstin = prefs[Keys.SHOP_GSTIN] ?: "",
            shopAddress = prefs[Keys.SHOP_ADDRESS] ?: "",
            shopUpiId = prefs[Keys.SHOP_UPI_ID] ?: "",
            baseOpeningCash = prefs[Keys.BASE_OPENING_CASH] ?: 0.0,
            remoteBackendType = runCatching { RemoteBackendType.valueOf(backendName) }
                .getOrDefault(RemoteBackendType.GOOGLE_DRIVE),
            remoteBaseUrl = prefs[Keys.REMOTE_BASE_URL] ?: "",
            remoteAuthToken = prefs[Keys.REMOTE_AUTH_TOKEN] ?: "",
            remoteCollection = prefs[Keys.REMOTE_COLLECTION] ?: "rokad_sync_events",
            customWebClientId = prefs[Keys.CUSTOM_WEB_CLIENT_ID] ?: "",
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

    suspend fun setUserRole(role: UserRole) {
        context.rokadDataStore.edit { it[Keys.USER_ROLE] = role.name }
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
            prefs[Keys.REMOTE_COLLECTION] = collection.trim().ifEmpty { "rokad_sync_events" }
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

    suspend fun updateCustomWebClientId(webClientId: String) {
        context.rokadDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_WEB_CLIENT_ID] = webClientId.trim()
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
