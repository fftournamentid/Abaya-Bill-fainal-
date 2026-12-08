package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.BillingCustomerEntity
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.BillingPaymentEntity
import com.example.data.local.HisabEntryEntity
import com.example.data.local.HisabPartyEntity
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.AppSettings
import com.example.data.prefs.BusinessDetails
import com.example.data.prefs.DriveBackupConfig
import com.example.data.prefs.UpiProfile
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.AppThemePreset
import kotlinx.coroutines.flow.Flow

class AppRepository(
    private val db: AppDatabase,
    private val prefs: AppPreferences,
) {
    // Settings
    val settings: Flow<AppSettings> = prefs.settingsFlow
    suspend fun getSettingsSnapshot(): AppSettings = prefs.getSnapshot()
    suspend fun updateAppearance(mode: AppThemeMode, preset: AppThemePreset) = prefs.updateAppearance(mode, preset)
    suspend fun updateBusiness(details: BusinessDetails) = prefs.updateBusiness(details)
    suspend fun updateDefaultTemplate(designId: String, colorId: String) = prefs.updateDefaultTemplate(designId, colorId)
    suspend fun allocateNextInvoiceNo(): Int = prefs.allocateNextInvoiceNumber()
    suspend fun ensureNextInvoiceAtLeast(minNext: Int) = prefs.ensureNextInvoiceAtLeast(minNext)
    suspend fun setNextInvoiceNo(next: Int) = prefs.setNextInvoiceNumber(next)
    suspend fun recordBackupSuccess(ts: Long = System.currentTimeMillis()) = prefs.recordBackupSuccess(ts)
    suspend fun updateDriveConfig(config: DriveBackupConfig) = prefs.updateDriveConfig(config)
    suspend fun updateUpiProfile(profile: UpiProfile) = prefs.updateUpiProfile(profile)
    suspend fun addCustomCategory(category: String) = prefs.addCustomCategory(category)
    suspend fun setAlertDaysThreshold(days: Int) = prefs.setAlertDaysThreshold(days)

    // Billing
    val billingCustomers: Flow<List<BillingCustomerEntity>> = db.billingDao().observeCustomers()
    val billingInvoices: Flow<List<BillingInvoiceEntity>> = db.billingDao().observeInvoices()
    val billingPayments: Flow<List<BillingPaymentEntity>> = db.billingDao().observePayments()

    suspend fun saveBillingCustomer(customer: BillingCustomerEntity): Long = db.billingDao().upsertCustomer(customer)
    suspend fun deleteBillingCustomer(customer: BillingCustomerEntity) = db.billingDao().deleteCustomer(customer)
    suspend fun saveBillingInvoice(invoice: BillingInvoiceEntity): Long = db.billingDao().upsertInvoice(invoice)
    suspend fun updateInvoiceStyle(invoiceId: Long, designId: String, colorId: String) =
        db.billingDao().updateInvoiceStyle(invoiceId, designId, colorId)
    suspend fun deleteBillingInvoice(invoiceId: Long) = db.billingDao().deleteInvoiceById(invoiceId)
    suspend fun saveBillingPayment(payment: BillingPaymentEntity): Long = db.billingDao().upsertPayment(payment)
    suspend fun deleteBillingPayment(paymentId: Long) = db.billingDao().deletePaymentById(paymentId)

    // My Hisab
    val hisabParties: Flow<List<HisabPartyEntity>> = db.hisabDao().observeParties()
    val hisabEntries: Flow<List<HisabEntryEntity>> = db.hisabDao().observeEntries()

    suspend fun saveHisabParty(party: HisabPartyEntity): Long = db.hisabDao().upsertParty(party)
    suspend fun deleteHisabParty(party: HisabPartyEntity) = db.hisabDao().deleteParty(party)
    suspend fun saveHisabEntry(entry: HisabEntryEntity): Long = db.hisabDao().upsertEntry(entry)
    suspend fun deleteHisabEntry(entryId: Long) = db.hisabDao().deleteEntryById(entryId)

    // Backup & Atomic Restore
    suspend fun getBillingCustomersOnce() = db.billingDao().getCustomersOnce()
    suspend fun getBillingInvoicesOnce() = db.billingDao().getInvoicesOnce()
    suspend fun getBillingPaymentsOnce() = db.billingDao().getPaymentsOnce()
    suspend fun getHisabPartiesOnce() = db.hisabDao().getPartiesOnce()
    suspend fun getHisabEntriesOnce() = db.hisabDao().getEntriesOnce()

    suspend fun atomicRestoreAll(
        billingCustomers: List<BillingCustomerEntity>,
        billingInvoices: List<BillingInvoiceEntity>,
        billingPayments: List<BillingPaymentEntity>,
        hisabParties: List<HisabPartyEntity>,
        hisabEntries: List<HisabEntryEntity>,
    ) {
        db.restoreDao().atomicReplaceAll(
            billingCustomers = billingCustomers,
            billingInvoices = billingInvoices,
            billingPayments = billingPayments,
            hisabParties = hisabParties,
            hisabEntries = hisabEntries,
        )
    }
}
