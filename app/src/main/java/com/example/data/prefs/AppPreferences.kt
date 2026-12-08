package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.AppThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.abayaDataStore: DataStore<Preferences> by preferencesDataStore(name = "abaya_bill_prefs")

data class BusinessDetails(
    val name: String = "",
    val address: String = "",
    val phone: String = "",
)

data class DriveBackupConfig(
    val clientId: String = "",
    val email: String = "",
    val connected: Boolean = false,
)

data class UpiProfile(
    val upiId: String = "",
    val payeeName: String = "",
)

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val themePreset: AppThemePreset = AppThemePreset.VIOLET_ORANGE,
    val business: BusinessDetails = BusinessDetails(),
    val defaultDesignId: String = "d1",
    val defaultColorId: String = "t3",
    val nextInvoiceNo: Int = 1,
    val lastBackupMillis: Long = 0L,
    val drive: DriveBackupConfig = DriveBackupConfig(),
    val upi: UpiProfile = UpiProfile(),
    val customCategories: List<String> = emptyList(),
    val alertDaysThreshold: Int = 7,
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val BIZ_NAME = stringPreferencesKey("biz_name")
        val BIZ_ADDR = stringPreferencesKey("biz_addr")
        val BIZ_PHONE = stringPreferencesKey("biz_phone")
        val DEFAULT_DESIGN = stringPreferencesKey("default_design")
        val DEFAULT_COLOR = stringPreferencesKey("default_color")
        val NEXT_INV_NO = intPreferencesKey("next_inv_no")
        val LAST_BACKUP = longPreferencesKey("last_backup_millis")
        val DRIVE_CLIENT_ID = stringPreferencesKey("drive_client_id")
        val DRIVE_EMAIL = stringPreferencesKey("drive_email")
        val DRIVE_CONNECTED = booleanPreferencesKey("drive_connected")
        val UPI_ID = stringPreferencesKey("upi_id")
        val UPI_PAYEE = stringPreferencesKey("upi_payee")
        val CUSTOM_CATEGORIES = stringSetPreferencesKey("hisab_custom_categories")
        val ALERT_DAYS = intPreferencesKey("hisab_alert_days")
    }

    val settingsFlow: Flow<AppSettings> = context.abayaDataStore.data.map { p ->
        val mode = p[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
            ?: AppThemeMode.SYSTEM
        val preset = p[Keys.THEME_PRESET]?.let { runCatching { AppThemePreset.valueOf(it) }.getOrNull() }
            ?: AppThemePreset.VIOLET_ORANGE

        AppSettings(
            themeMode = mode,
            themePreset = preset,
            business = BusinessDetails(
                name = p[Keys.BIZ_NAME] ?: "",
                address = p[Keys.BIZ_ADDR] ?: "",
                phone = p[Keys.BIZ_PHONE] ?: "",
            ),
            defaultDesignId = p[Keys.DEFAULT_DESIGN] ?: "d1",
            defaultColorId = p[Keys.DEFAULT_COLOR] ?: "t3",
            nextInvoiceNo = (p[Keys.NEXT_INV_NO] ?: 1).coerceAtLeast(1),
            lastBackupMillis = p[Keys.LAST_BACKUP] ?: 0L,
            drive = DriveBackupConfig(
                clientId = p[Keys.DRIVE_CLIENT_ID] ?: "",
                email = p[Keys.DRIVE_EMAIL] ?: "",
                connected = p[Keys.DRIVE_CONNECTED] ?: false,
            ),
            upi = UpiProfile(
                upiId = p[Keys.UPI_ID] ?: "",
                payeeName = p[Keys.UPI_PAYEE] ?: "",
            ),
            customCategories = p[Keys.CUSTOM_CATEGORIES]?.toList()?.sorted() ?: emptyList(),
            alertDaysThreshold = (p[Keys.ALERT_DAYS] ?: 7).coerceIn(1, 365),
        )
    }

    suspend fun getSnapshot(): AppSettings = settingsFlow.first()

    suspend fun updateAppearance(mode: AppThemeMode, preset: AppThemePreset) {
        context.abayaDataStore.edit {
            it[Keys.THEME_MODE] = mode.name
            it[Keys.THEME_PRESET] = preset.name
        }
    }

    suspend fun updateBusiness(details: BusinessDetails) {
        context.abayaDataStore.edit {
            it[Keys.BIZ_NAME] = details.name.trim()
            it[Keys.BIZ_ADDR] = details.address.trim()
            it[Keys.BIZ_PHONE] = details.phone.trim()
        }
    }

    suspend fun updateDefaultTemplate(designId: String, colorId: String) {
        context.abayaDataStore.edit {
            it[Keys.DEFAULT_DESIGN] = designId
            it[Keys.DEFAULT_COLOR] = colorId
        }
    }

    suspend fun allocateNextInvoiceNumber(): Int {
        var assigned = 1
        context.abayaDataStore.edit { prefs ->
            assigned = (prefs[Keys.NEXT_INV_NO] ?: 1).coerceAtLeast(1)
            prefs[Keys.NEXT_INV_NO] = assigned + 1
        }
        return assigned
    }

    suspend fun ensureNextInvoiceAtLeast(minNext: Int) {
        context.abayaDataStore.edit { prefs ->
            val current = prefs[Keys.NEXT_INV_NO] ?: 1
            if (minNext > current) prefs[Keys.NEXT_INV_NO] = minNext
        }
    }

    suspend fun setNextInvoiceNumber(next: Int) {
        context.abayaDataStore.edit { it[Keys.NEXT_INV_NO] = next.coerceAtLeast(1) }
    }

    suspend fun recordBackupSuccess(timestampMillis: Long = System.currentTimeMillis()) {
        context.abayaDataStore.edit { it[Keys.LAST_BACKUP] = timestampMillis }
    }

    suspend fun updateDriveConfig(config: DriveBackupConfig) {
        context.abayaDataStore.edit {
            it[Keys.DRIVE_CLIENT_ID] = config.clientId.trim()
            it[Keys.DRIVE_EMAIL] = config.email.trim()
            it[Keys.DRIVE_CONNECTED] = config.connected
        }
    }

    suspend fun updateUpiProfile(profile: UpiProfile) {
        context.abayaDataStore.edit {
            it[Keys.UPI_ID] = profile.upiId.trim()
            it[Keys.UPI_PAYEE] = profile.payeeName.trim()
        }
    }

    suspend fun addCustomCategory(category: String) {
        val clean = category.trim()
        if (clean.isBlank()) return
        context.abayaDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_CATEGORIES] ?: emptySet()
            prefs[Keys.CUSTOM_CATEGORIES] = current + clean
        }
    }

    suspend fun setAlertDaysThreshold(days: Int) {
        context.abayaDataStore.edit { it[Keys.ALERT_DAYS] = days.coerceIn(1, 365) }
    }
}
