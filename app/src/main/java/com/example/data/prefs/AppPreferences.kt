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
import com.example.ui.theme.AppAccent
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.abayaDataStore: DataStore<Preferences> by preferencesDataStore(name = "abaya_bill_prefs")

data class BusinessDetails(
    val name: String = "",
    val address: String = "",
    val phone: String = "",
)

data class DriveBackupState(
    val email: String = "",
    val connected: Boolean = false,
    val autoBackupWeekly: Boolean = true,
    val folderUri: String = "",
    val folderDisplayName: String = "",
    val autoNightlyEnabled: Boolean = false,
    val backupHour: Int = 23,
    val backupMinute: Int = 30,
    val lastBackupFileName: String = "",
    val needsAttention: Boolean = false,
    val lastFailureMessage: String = "",
)

data class UpiProfile(
    val upiId: String = "",
    val payeeName: String = "",
)

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accent: AppAccent = AppAccent.ORANGE,
    val business: BusinessDetails = BusinessDetails(),
    val defaultDesignId: String = "d1",
    val defaultColorId: String = "c2", // Orange & White
    val invoicePrefix: String = "",
    val nextInvoiceNo: Int = 1,
    val lastBackupMillis: Long = 0L,
    val drive: DriveBackupState = DriveBackupState(),
    val upi: UpiProfile = UpiProfile(),
    val customCategories: List<String> = emptyList(),
    val customWorkerRoles: List<String> = emptyList(),
    val alertDaysThreshold: Int = 7,
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("app_accent")
        val BIZ_NAME = stringPreferencesKey("biz_name")
        val BIZ_ADDR = stringPreferencesKey("biz_addr")
        val BIZ_PHONE = stringPreferencesKey("biz_phone")
        val DEFAULT_DESIGN = stringPreferencesKey("default_design")
        val DEFAULT_COLOR = stringPreferencesKey("default_color")
        val INVOICE_PREFIX = stringPreferencesKey("invoice_prefix")
        val NEXT_INV_NO = intPreferencesKey("next_inv_no")
        val LAST_BACKUP = longPreferencesKey("last_backup_millis")
        val DRIVE_EMAIL = stringPreferencesKey("drive_email")
        val DRIVE_CONNECTED = booleanPreferencesKey("drive_connected")
        val AUTO_BACKUP_WEEKLY = booleanPreferencesKey("auto_backup_weekly")
        val FOLDER_URI = stringPreferencesKey("saf_folder_uri")
        val FOLDER_NAME = stringPreferencesKey("saf_folder_name")
        val AUTO_NIGHTLY_ENABLED = booleanPreferencesKey("auto_nightly_enabled")
        val BACKUP_HOUR = intPreferencesKey("nightly_backup_hour")
        val BACKUP_MINUTE = intPreferencesKey("nightly_backup_minute")
        val LAST_BACKUP_FILE_NAME = stringPreferencesKey("last_backup_file_name")
        val BACKUP_NEEDS_ATTENTION = booleanPreferencesKey("backup_needs_attention")
        val BACKUP_FAILURE_MSG = stringPreferencesKey("backup_failure_msg")
        val UPI_ID = stringPreferencesKey("upi_id")
        val UPI_PAYEE = stringPreferencesKey("upi_payee")
        val CUSTOM_CATEGORIES = stringSetPreferencesKey("hisab_custom_categories")
        val CUSTOM_WORKER_ROLES = stringSetPreferencesKey("worker_custom_roles")
        val ALERT_DAYS = intPreferencesKey("hisab_alert_days")
        val CUSTOMER_DRAFT_JSON = stringPreferencesKey("customer_draft_json")
        val INVOICE_DRAFT_JSON = stringPreferencesKey("invoice_draft_json")
    }

    val settingsFlow: Flow<AppSettings> = context.abayaDataStore.data.map { p ->
        val mode = p[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
            ?: AppThemeMode.SYSTEM
        val accent = p[Keys.ACCENT]?.let { runCatching { AppAccent.valueOf(it) }.getOrNull() }
            ?: AppAccent.ORANGE

        AppSettings(
            themeMode = mode,
            accent = accent,
            business = BusinessDetails(
                name = p[Keys.BIZ_NAME] ?: "",
                address = p[Keys.BIZ_ADDR] ?: "",
                phone = p[Keys.BIZ_PHONE] ?: "",
            ),
            defaultDesignId = p[Keys.DEFAULT_DESIGN] ?: "d1",
            defaultColorId = p[Keys.DEFAULT_COLOR] ?: "c2",
            invoicePrefix = p[Keys.INVOICE_PREFIX] ?: "",
            nextInvoiceNo = (p[Keys.NEXT_INV_NO] ?: 1).coerceAtLeast(1),
            lastBackupMillis = p[Keys.LAST_BACKUP] ?: 0L,
            drive = DriveBackupState(
                email = p[Keys.DRIVE_EMAIL] ?: "",
                connected = p[Keys.DRIVE_CONNECTED] ?: false,
                autoBackupWeekly = p[Keys.AUTO_BACKUP_WEEKLY] ?: true,
                folderUri = p[Keys.FOLDER_URI] ?: "",
                folderDisplayName = p[Keys.FOLDER_NAME] ?: "",
                autoNightlyEnabled = p[Keys.AUTO_NIGHTLY_ENABLED] ?: false,
                backupHour = (p[Keys.BACKUP_HOUR] ?: 23).coerceIn(0, 23),
                backupMinute = (p[Keys.BACKUP_MINUTE] ?: 30).coerceIn(0, 59),
                lastBackupFileName = p[Keys.LAST_BACKUP_FILE_NAME] ?: "",
                needsAttention = p[Keys.BACKUP_NEEDS_ATTENTION] ?: false,
                lastFailureMessage = p[Keys.BACKUP_FAILURE_MSG] ?: "",
            ),
            upi = UpiProfile(
                upiId = p[Keys.UPI_ID] ?: "",
                payeeName = p[Keys.UPI_PAYEE] ?: "",
            ),
            customCategories = p[Keys.CUSTOM_CATEGORIES]?.toList()?.sorted() ?: emptyList(),
            customWorkerRoles = p[Keys.CUSTOM_WORKER_ROLES]?.toList()?.sorted() ?: emptyList(),
            alertDaysThreshold = (p[Keys.ALERT_DAYS] ?: 7).coerceIn(1, 365),
        )
    }

    suspend fun getSnapshot(): AppSettings = settingsFlow.first()

    suspend fun updateAppearance(mode: AppThemeMode, accent: AppAccent) {
        context.abayaDataStore.edit {
            it[Keys.THEME_MODE] = mode.name
            it[Keys.ACCENT] = accent.name
        }
    }

    suspend fun updateBusiness(details: BusinessDetails) {
        context.abayaDataStore.edit {
            it[Keys.BIZ_NAME] = details.name.trim()
            it[Keys.BIZ_ADDR] = details.address.trim()
            it[Keys.BIZ_PHONE] = details.phone.trim()
        }
    }

    suspend fun updateInvoiceDefaults(designId: String, colorId: String, prefix: String) {
        context.abayaDataStore.edit {
            it[Keys.DEFAULT_DESIGN] = designId
            it[Keys.DEFAULT_COLOR] = colorId
            it[Keys.INVOICE_PREFIX] = prefix.trim()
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

    suspend fun recordBackupSuccess(
        timestampMillis: Long = System.currentTimeMillis(),
        fileName: String = "",
    ) {
        context.abayaDataStore.edit {
            it[Keys.LAST_BACKUP] = timestampMillis
            if (fileName.isNotBlank()) it[Keys.LAST_BACKUP_FILE_NAME] = fileName.trim()
            it[Keys.BACKUP_NEEDS_ATTENTION] = false
            it[Keys.BACKUP_FAILURE_MSG] = ""
        }
    }

    suspend fun recordBackupFailure(message: String) {
        context.abayaDataStore.edit {
            it[Keys.BACKUP_NEEDS_ATTENTION] = true
            it[Keys.BACKUP_FAILURE_MSG] = message.trim()
        }
    }

    suspend fun updateBackupFolder(uri: String, displayName: String, enableAutoNightly: Boolean = true) {
        context.abayaDataStore.edit {
            it[Keys.FOLDER_URI] = uri.trim()
            it[Keys.FOLDER_NAME] = displayName.trim()
            it[Keys.AUTO_NIGHTLY_ENABLED] = enableAutoNightly
            it[Keys.BACKUP_NEEDS_ATTENTION] = false
            it[Keys.BACKUP_FAILURE_MSG] = ""
        }
    }

    suspend fun disconnectBackupFolder() {
        context.abayaDataStore.edit {
            it[Keys.FOLDER_URI] = ""
            it[Keys.FOLDER_NAME] = ""
            it[Keys.AUTO_NIGHTLY_ENABLED] = false
        }
    }

    suspend fun setAutoNightlyEnabled(enabled: Boolean) {
        context.abayaDataStore.edit { it[Keys.AUTO_NIGHTLY_ENABLED] = enabled }
    }

    suspend fun setBackupTime(hour: Int, minute: Int) {
        context.abayaDataStore.edit {
            it[Keys.BACKUP_HOUR] = hour.coerceIn(0, 23)
            it[Keys.BACKUP_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun updateDriveAccount(email: String, connected: Boolean) {
        context.abayaDataStore.edit {
            it[Keys.DRIVE_EMAIL] = email.trim()
            it[Keys.DRIVE_CONNECTED] = connected
        }
    }

    suspend fun setAutoBackupWeekly(enabled: Boolean) {
        context.abayaDataStore.edit { it[Keys.AUTO_BACKUP_WEEKLY] = enabled }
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

    suspend fun addCustomWorkerRole(role: String) {
        val clean = role.trim()
        if (clean.isBlank()) return
        context.abayaDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_WORKER_ROLES] ?: emptySet()
            prefs[Keys.CUSTOM_WORKER_ROLES] = current + clean
        }
    }

    suspend fun setAlertDaysThreshold(days: Int) {
        context.abayaDataStore.edit { it[Keys.ALERT_DAYS] = days.coerceIn(1, 365) }
    }

    val customerDraftFlow: Flow<CustomerDraft?> = context.abayaDataStore.data.map { p ->
        CustomerDraft.fromJson(p[Keys.CUSTOMER_DRAFT_JSON])
    }

    val invoiceDraftFlow: Flow<InvoiceDraft?> = context.abayaDataStore.data.map { p ->
        InvoiceDraft.fromJson(p[Keys.INVOICE_DRAFT_JSON])
    }

    suspend fun saveCustomerDraft(draft: CustomerDraft) {
        context.abayaDataStore.edit {
            if (draft.hasContent()) {
                it[Keys.CUSTOMER_DRAFT_JSON] = draft.toJson()
            } else {
                it.remove(Keys.CUSTOMER_DRAFT_JSON)
            }
        }
    }

    suspend fun clearCustomerDraft() {
        context.abayaDataStore.edit { it.remove(Keys.CUSTOMER_DRAFT_JSON) }
    }

    suspend fun saveInvoiceDraft(draft: InvoiceDraft, defaultSellerName: String = "", defaultInvoiceNo: String = "") {
        context.abayaDataStore.edit {
            if (draft.hasContent(defaultSellerName, defaultInvoiceNo)) {
                it[Keys.INVOICE_DRAFT_JSON] = draft.toJson()
            } else {
                it.remove(Keys.INVOICE_DRAFT_JSON)
            }
        }
    }

    suspend fun clearInvoiceDraft() {
        context.abayaDataStore.edit { it.remove(Keys.INVOICE_DRAFT_JSON) }
    }
}
