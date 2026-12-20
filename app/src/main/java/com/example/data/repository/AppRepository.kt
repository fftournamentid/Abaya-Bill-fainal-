package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerLedgerEntryEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.NotificationPolicy
import com.example.data.local.PerformanceEntryEntity
import com.example.data.local.PieceRateMemoryEntity
import com.example.data.local.WorkerEntity
import com.example.data.local.WorkerPaymentEntity
import com.example.data.local.WorkerWorkEntryEntity
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.AppSettings
import com.example.data.prefs.BusinessDetails
import com.example.data.prefs.CustomerDraft
import com.example.data.prefs.InvoiceDraft
import com.example.data.prefs.UpiProfile
import com.example.ui.theme.AppAccent
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow

class AppRepository(
    private val db: AppDatabase,
    private val prefs: AppPreferences,
) {
    private val customerDao = db.customerDao()
    private val workerDao = db.workerDao()
    private val performanceDao = db.performanceDao()
    private val notificationDao = db.notificationDao()
    private val restoreDao = db.restoreDao()

    val settings: Flow<AppSettings> = prefs.settingsFlow

    // Customers & Invoices
    val customers: Flow<List<CustomerEntity>> = customerDao.observeCustomers()
    val customerLedgerEntries: Flow<List<CustomerLedgerEntryEntity>> = customerDao.observeAllLedgerEntries()
    val invoices: Flow<List<BillingInvoiceEntity>> = customerDao.observeInvoices()

    // Workers & Piece-work
    val workers: Flow<List<WorkerEntity>> = workerDao.observeWorkers()
    val workerWorkEntries: Flow<List<WorkerWorkEntryEntity>> = workerDao.observeAllWorkEntries()
    val workerPayments: Flow<List<WorkerPaymentEntity>> = workerDao.observeAllWorkerPayments()
    val pieceRates: Flow<List<PieceRateMemoryEntity>> = workerDao.observePieceRates()

    // Factory Performance (Cutting / Ready / Sold locally)
    val performanceEntries: Flow<List<PerformanceEntryEntity>> = performanceDao.observeAll()

    // In-App Notifications (local only, excluded from backup files)
    val notifications: Flow<List<NotificationEntity>> = notificationDao.observeAll()
    val unreadNotificationCount: Flow<Int> = notificationDao.observeUnreadCount()

    // Unfinished form drafts (local only)
    val customerDraft: Flow<CustomerDraft?> = prefs.customerDraftFlow
    val invoiceDraft: Flow<InvoiceDraft?> = prefs.invoiceDraftFlow

    // Settings
    suspend fun getSettingsSnapshot(): AppSettings = prefs.getSnapshot()
    suspend fun updateAppearance(mode: AppThemeMode, accent: AppAccent) = prefs.updateAppearance(mode, accent)
    suspend fun updateBusiness(details: BusinessDetails) = prefs.updateBusiness(details)
    suspend fun updateInvoiceDefaults(designId: String, colorId: String, prefix: String) =
        prefs.updateInvoiceDefaults(designId, colorId, prefix)
    suspend fun updateDefaultTemplate(designId: String, colorId: String) = prefs.updateDefaultTemplate(designId, colorId)
    suspend fun allocateNextInvoiceNo(): Int = prefs.allocateNextInvoiceNumber()
    suspend fun ensureNextInvoiceAtLeast(minNext: Int) = prefs.ensureNextInvoiceAtLeast(minNext)
    suspend fun setNextInvoiceNo(next: Int) = prefs.setNextInvoiceNumber(next)
    suspend fun recordBackupSuccess(timestampMillis: Long = System.currentTimeMillis(), fileName: String = "") =
        prefs.recordBackupSuccess(timestampMillis, fileName)
    suspend fun recordBackupFailure(message: String) = prefs.recordBackupFailure(message)
    suspend fun updateBackupFolder(uri: String, displayName: String, enableAutoNightly: Boolean = true) =
        prefs.updateBackupFolder(uri, displayName, enableAutoNightly)
    suspend fun disconnectBackupFolder() = prefs.disconnectBackupFolder()
    suspend fun setAutoNightlyEnabled(enabled: Boolean) = prefs.setAutoNightlyEnabled(enabled)
    suspend fun setBackupTime(hour: Int, minute: Int) = prefs.setBackupTime(hour, minute)
    suspend fun updateDriveAccount(email: String, connected: Boolean) = prefs.updateDriveAccount(email, connected)
    suspend fun setAutoBackupWeekly(enabled: Boolean) = prefs.setAutoBackupWeekly(enabled)
    suspend fun updateUpiProfile(profile: UpiProfile) = prefs.updateUpiProfile(profile)
    suspend fun addCustomCategory(category: String) = prefs.addCustomCategory(category)
    suspend fun addCustomWorkerRole(role: String) = prefs.addCustomWorkerRole(role)
    suspend fun setAlertDaysThreshold(days: Int) = prefs.setAlertDaysThreshold(days)
    suspend fun saveCustomerDraft(draft: CustomerDraft) = prefs.saveCustomerDraft(draft)
    suspend fun clearCustomerDraft() = prefs.clearCustomerDraft()
    suspend fun saveInvoiceDraft(draft: InvoiceDraft, defaultSellerName: String = "", defaultInvoiceNo: String = "") =
        prefs.saveInvoiceDraft(draft, defaultSellerName, defaultInvoiceNo)
    suspend fun clearInvoiceDraft() = prefs.clearInvoiceDraft()

    // Customer & Invoice CRUD
    suspend fun saveCustomer(customer: CustomerEntity): Long = customerDao.upsertCustomer(customer)
    suspend fun deleteCustomer(customer: CustomerEntity) = customerDao.deleteCustomer(customer)
    suspend fun saveCustomerLedgerEntry(entry: CustomerLedgerEntryEntity): Long = customerDao.upsertLedgerEntry(entry)
    suspend fun deleteCustomerLedgerEntry(id: Long) = customerDao.deleteLedgerEntry(id)
    suspend fun saveInvoice(invoice: BillingInvoiceEntity): Long = customerDao.upsertInvoice(invoice)
    suspend fun updateInvoiceStyle(id: Long, designId: String, colorId: String) =
        customerDao.updateInvoiceStyle(id, designId, colorId)
    suspend fun deleteInvoice(id: Long) = customerDao.deleteInvoice(id)

    // Worker CRUD
    suspend fun saveWorker(worker: WorkerEntity): Long = workerDao.upsertWorker(worker)
    suspend fun deleteWorker(worker: WorkerEntity) = workerDao.deleteWorker(worker)
    suspend fun saveWorkerWorkEntry(entry: WorkerWorkEntryEntity): Long {
        val id = workerDao.upsertWorkEntry(entry)
        val cleanName = entry.pieceName.trim()
        if (cleanName.isNotEmpty() && entry.ratePerPiece > 0.0) {
            workerDao.upsertPieceRate(
                PieceRateMemoryEntity(
                    pieceNameKey = cleanName.lowercase(),
                    displayName = cleanName,
                    lastRate = entry.ratePerPiece,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
        return id
    }
    suspend fun deleteWorkerWorkEntry(id: Long) = workerDao.deleteWorkEntry(id)
    suspend fun saveWorkerPayment(payment: WorkerPaymentEntity): Long = workerDao.upsertWorkerPayment(payment)
    suspend fun deleteWorkerPayment(id: Long) = workerDao.deleteWorkerPayment(id)

    // Factory Performance CRUD
    suspend fun savePerformanceEntry(entry: PerformanceEntryEntity): Long = performanceDao.upsert(entry)
    suspend fun deletePerformanceEntry(id: Long) = performanceDao.deleteById(id)

    // Notifications CRUD & Pruning (keep latest 100, delete older than 30 days)
    suspend fun recordNotification(
        item: NotificationEntity,
        updateTextIfExists: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        notificationDao.insertIfAbsentAndPrune(
            item = item,
            cutoffMillis = NotificationPolicy.retentionCutoffMillis(nowMillis),
            maxCount = NotificationPolicy.MAX_NOTIFICATIONS,
            updateTextIfExists = updateTextIfExists,
        )
    }

    suspend fun markNotificationsRead(ids: List<Long>) {
        if (ids.isNotEmpty()) notificationDao.markReadByIds(ids)
    }

    suspend fun markAllNotificationsRead() = notificationDao.markAllRead()

    suspend fun deleteNotification(id: Long) = notificationDao.deleteById(id)

    suspend fun pruneNotifications(nowMillis: Long = System.currentTimeMillis()) {
        notificationDao.prune(
            cutoffMillis = NotificationPolicy.retentionCutoffMillis(nowMillis),
            maxCount = NotificationPolicy.MAX_NOTIFICATIONS,
        )
    }

    // Snapshot & Atomic Restore
    suspend fun getAllCustomersOnce(): List<CustomerEntity> = customerDao.getAllCustomersOnce()
    suspend fun getAllCustomerLedgerEntriesOnce(): List<CustomerLedgerEntryEntity> = customerDao.getAllLedgerEntriesOnce()
    suspend fun getAllInvoicesOnce(): List<BillingInvoiceEntity> = customerDao.getAllInvoicesOnce()
    suspend fun getAllWorkersOnce(): List<WorkerEntity> = workerDao.getAllWorkersOnce()
    suspend fun getAllWorkerWorkEntriesOnce(): List<WorkerWorkEntryEntity> = workerDao.getAllWorkEntriesOnce()
    suspend fun getAllWorkerPaymentsOnce(): List<WorkerPaymentEntity> = workerDao.getAllWorkerPaymentsOnce()
    suspend fun getAllPieceRatesOnce(): List<PieceRateMemoryEntity> = workerDao.getAllPieceRatesOnce()
    suspend fun getAllPerformanceEntriesOnce(): List<PerformanceEntryEntity> = performanceDao.getAllOnce()

    suspend fun atomicRestoreAll(
        customers: List<CustomerEntity>,
        customerEntries: List<CustomerLedgerEntryEntity>,
        invoices: List<BillingInvoiceEntity>,
        workers: List<WorkerEntity>,
        workEntries: List<WorkerWorkEntryEntity>,
        workerPayments: List<WorkerPaymentEntity>,
        pieceRates: List<PieceRateMemoryEntity>,
        performanceEntries: List<PerformanceEntryEntity> = emptyList(),
    ) {
        restoreDao.atomicReplaceAll(
            customers = customers,
            customerEntries = customerEntries,
            invoices = invoices,
            workers = workers,
            workEntries = workEntries,
            workerPayments = workerPayments,
            pieceRates = pieceRates,
            performanceEntries = performanceEntries,
        )
    }
}
