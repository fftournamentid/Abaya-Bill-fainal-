package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerLedgerEntryEntity
import com.example.data.local.CustomerSummary
import com.example.data.local.CustomerTimelineRow
import com.example.data.local.CustomersTotals
import com.example.data.local.HisabCalculator
import com.example.data.local.InvoiceLineItem
import com.example.data.local.NotificationEntity
import com.example.data.local.NotificationPolicy
import com.example.data.local.PerformanceCalculator
import com.example.data.local.PerformanceDateFilter
import com.example.data.local.PerformanceEntryEntity
import com.example.data.local.PerformanceEntryType
import com.example.data.local.PieceRateMemoryEntity
import com.example.data.local.WorkerEntity
import com.example.data.local.WorkerPaymentEntity
import com.example.data.local.WorkerSummary
import com.example.data.local.WorkerTimelineRow
import com.example.data.local.WorkerWorkEntryEntity
import com.example.data.local.WorkersTotals
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.AppSettings
import com.example.data.prefs.BusinessDetails
import com.example.data.prefs.CustomerDraft
import com.example.data.prefs.InvoiceDraft
import com.example.data.prefs.UpiProfile
import com.example.data.repository.AppRepository
import com.example.pdf.InvoiceCanvasRenderer
import com.example.pdf.InvoiceRenderModel
import com.example.ui.theme.AppAccent
import com.example.ui.theme.AppThemeMode
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.util.BackupManager
import com.example.util.BackupPolicy
import com.example.util.DailyBackupScheduler
import com.example.util.DailyBackupWorker
import com.example.util.DriveAuthResult
import com.example.util.DriveBackupFile
import com.example.util.FullBackupSnapshot
import com.example.util.GoogleDriveBackupManager
import com.example.util.SafBackupFile
import com.example.util.SafDriveFolderManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PdfExportUiState { IDLE, GENERATING, READY }

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val repository = AppRepository(
        db = AppDatabase.getInstance(appContext),
        prefs = AppPreferences(appContext),
    )

    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings(),
    )

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    private val _showDailyPopup = MutableStateFlow(false)
    val showDailyPopup: StateFlow<Boolean> = _showDailyPopup.asStateFlow()

    private val dismissedNotificationKeys = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            val loaded = repository.settings.first()
            _settingsLoaded.value = true
            if (BackupPolicy.needsDailyPopupToday(loaded.lastBackupMillis)) {
                _showDailyPopup.value = true
            }
            repository.pruneNotifications()
        }
    }

    private data class QuadNotificationInput(
        val settings: AppSettings,
        val customerSummaries: List<CustomerSummary>,
        val performanceEntries: List<PerformanceEntryEntity>,
        val invoices: List<BillingInvoiceEntity>,
    )

    private suspend fun syncDerivedNotifications(
        cfg: AppSettings,
        summaries: List<CustomerSummary>,
        perfEntries: List<PerformanceEntryEntity>,
        allInvoices: List<BillingInvoiceEntity>,
    ) {
        val now = System.currentTimeMillis()
        suspend fun emitIfNotDismissed(item: NotificationEntity, updateTextIfExists: Boolean = false) {
            if (item.dedupeKey in dismissedNotificationKeys) return
            repository.recordNotification(item, updateTextIfExists = updateTextIfExists, nowMillis = now)
        }

        // 1. Backup completed today (covers upgrades/already-backed-up state) or needs attention or >=2 days overdue
        if (cfg.lastBackupMillis > 0L) {
            val days = BackupPolicy.calendarDaysSince(cfg.lastBackupMillis, now)
            if (days == 0) {
                emitIfNotDismissed(
                    NotificationPolicy.buildBackupCompleted(
                        timestampMillis = cfg.lastBackupMillis,
                        fileName = cfg.drive.lastBackupFileName,
                    ),
                    updateTextIfExists = false,
                )
            } else if (days >= 2) {
                NotificationPolicy.buildNoRecentBackup(days, now)?.let { emitIfNotDismissed(it) }
            }
        }
        if (cfg.drive.needsAttention) {
            emitIfNotDismissed(NotificationPolicy.buildBackupFailed(now))
        }

        // 2. Customer payment reminders (reuses existing customer Alerts logic)
        for (s in summaries) {
            if (HisabCalculator.isCustomerAlertOverdue(s, cfg.alertDaysThreshold, now)) {
                emitIfNotDismissed(NotificationPolicy.buildCustomerReminder(s, now))
            }
        }

        // 3. Stock warnings for designs where sold > made
        if (perfEntries.isNotEmpty() || allInvoices.isNotEmpty()) {
            val report = PerformanceCalculator.calculateReport(
                entries = perfEntries,
                invoices = allInvoices,
                filter = PerformanceDateFilter.ALL,
            )
            for (row in report.byDesign) {
                if (row.isNegativeStock) {
                    emitIfNotDismissed(NotificationPolicy.buildStockWarning(row, now))
                }
            }
        }
    }

    fun dismissDailyPopup() {
        _showDailyPopup.value = false
    }

    // ---- Unified Customers & Invoices ----
    val customers: StateFlow<List<CustomerEntity>> = repository.customers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val customerLedgerEntries: StateFlow<List<CustomerLedgerEntryEntity>> = repository.customerLedgerEntries.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val invoices: StateFlow<List<BillingInvoiceEntity>> = repository.invoices.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val customerSummaries: StateFlow<List<CustomerSummary>> = combine(
        repository.customers,
        repository.invoices,
        repository.customerLedgerEntries,
    ) { custList, invList, entryList ->
        val today = HisabCalculator.todayIso()
        custList.map { c ->
            HisabCalculator.calculateCustomerSummary(c, invList, entryList, today)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val customersTotals: StateFlow<CustomersTotals> = combine(
        customerSummaries,
        settings,
    ) { list, _ ->
        HisabCalculator.calculateCustomersTotals(list)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CustomersTotals(),
    )

    // ---- Workers & Piece-work ----
    val workers: StateFlow<List<WorkerEntity>> = repository.workers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val workerWorkEntries: StateFlow<List<WorkerWorkEntryEntity>> = repository.workerWorkEntries.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val workerPayments: StateFlow<List<WorkerPaymentEntity>> = repository.workerPayments.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val pieceRates: StateFlow<List<PieceRateMemoryEntity>> = repository.pieceRates.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val workerSummaries: StateFlow<List<WorkerSummary>> = combine(
        repository.workers,
        repository.workerWorkEntries,
        repository.workerPayments,
    ) { workerList, workList, payList ->
        val today = HisabCalculator.todayIso()
        workerList.map { w ->
            HisabCalculator.calculateWorkerSummary(w, workList, payList, today)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val workersTotals: StateFlow<WorkersTotals> = combine(
        workerSummaries,
        settings,
    ) { list, _ ->
        HisabCalculator.calculateWorkersTotals(list)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WorkersTotals(),
    )

    /**
     * Suggestions for "Piece name" in Add Work: combines earlier piece names + product names from invoices.
     */
    val pieceNameSuggestions: StateFlow<List<String>> = combine(
        repository.pieceRates,
        repository.workerWorkEntries,
        repository.invoices,
    ) { rates, workEntries, invList ->
        val seen = LinkedHashMap<String, String>()
        rates.forEach { seen.putIfAbsent(it.pieceNameKey, it.displayName) }
        workEntries.forEach {
            val clean = it.pieceName.trim()
            if (clean.isNotEmpty()) seen.putIfAbsent(clean.lowercase(), clean)
        }
        invList.forEach { inv ->
            HisabCalculator.parseItems(inv.itemsJson).forEach { item ->
                val clean = item.name.trim()
                if (clean.isNotEmpty()) seen.putIfAbsent(clean.lowercase(), clean)
            }
        }
        seen.values.toList()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    // ---- Factory Performance (Cutting / Ready / Sold locally) ----
    val performanceEntries: StateFlow<List<PerformanceEntryEntity>> = repository.performanceEntries.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val performanceDesignSuggestions: StateFlow<List<String>> = combine(
        repository.performanceEntries,
        repository.invoices,
    ) { perfList, invList ->
        PerformanceCalculator.collectDesignSuggestions(perfList, invList)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    // ---- In-App Notifications ----
    val notifications: StateFlow<List<NotificationEntity>> = repository.notifications.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val unreadNotificationCount: StateFlow<Int> = repository.unreadNotificationCount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0,
    )

    init {
        viewModelScope.launch {
            combine(
                repository.settings,
                customerSummaries,
                repository.performanceEntries,
                repository.invoices,
            ) { cfg, custList, perfList, invList ->
                QuadNotificationInput(cfg, custList, perfList, invList)
            }.collect { input ->
                syncDerivedNotifications(
                    cfg = input.settings,
                    summaries = input.customerSummaries,
                    perfEntries = input.performanceEntries,
                    allInvoices = input.invoices,
                )
            }
        }
    }

    fun markNotificationsRead(ids: List<Long>) = viewModelScope.launch {
        repository.markNotificationsRead(ids)
    }

    fun markAllNotificationsRead() = viewModelScope.launch {
        repository.markAllNotificationsRead()
    }

    fun deleteNotification(item: NotificationEntity) = viewModelScope.launch {
        dismissedNotificationKeys.add(item.dedupeKey)
        repository.deleteNotification(item.id)
    }

    // ---- Unfinished Form Drafts (Create Customer & Create Invoice) ----
    val customerDraft: StateFlow<CustomerDraft?> = repository.customerDraft.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null,
    )

    val invoiceDraft: StateFlow<InvoiceDraft?> = repository.invoiceDraft.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null,
    )

    fun saveCustomerDraft(draft: CustomerDraft) = viewModelScope.launch {
        repository.saveCustomerDraft(draft)
    }

    fun clearCustomerDraft(showToast: Boolean = false) = viewModelScope.launch {
        repository.clearCustomerDraft()
        if (showToast) toast("Draft cleared")
    }

    fun saveInvoiceDraft(draft: InvoiceDraft, defaultSellerName: String = "", defaultInvoiceNo: String = "") =
        viewModelScope.launch {
            repository.saveInvoiceDraft(draft, defaultSellerName, defaultInvoiceNo)
        }

    fun clearInvoiceDraft(showToast: Boolean = false) = viewModelScope.launch {
        repository.clearInvoiceDraft()
        if (showToast) toast("Draft cleared")
    }

    // ---- UI Transient States ----
    private val _pdfExportState = MutableStateFlow(PdfExportUiState.IDLE)
    val pdfExportState: StateFlow<PdfExportUiState> = _pdfExportState.asStateFlow()

    private val _driveBusy = MutableStateFlow(false)
    val driveBusy: StateFlow<Boolean> = _driveBusy.asStateFlow()

    private val _backupDoneTick = MutableStateFlow(false)
    val backupDoneTick: StateFlow<Boolean> = _backupDoneTick.asStateFlow()

    private val _safBackups = MutableStateFlow<List<SafBackupFile>?>(null)
    val safBackups: StateFlow<List<SafBackupFile>?> = _safBackups.asStateFlow()

    private val _testBackupResult = MutableStateFlow<String?>(null)
    val testBackupResult: StateFlow<String?> = _testBackupResult.asStateFlow()

    private val _driveBackups = MutableStateFlow<List<DriveBackupFile>?>(null)
    val driveBackups: StateFlow<List<DriveBackupFile>?> = _driveBackups.asStateFlow()

    private var pendingDriveConsentEmail: String = ""

    private val _pendingRestoreSnapshot = MutableStateFlow<FullBackupSnapshot?>(null)
    val pendingRestoreSnapshot: StateFlow<FullBackupSnapshot?> = _pendingRestoreSnapshot.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private fun toast(text: String) {
        _messages.tryEmit(text)
    }

    // ---- Settings & Appearance ----
    fun updateAppearance(mode: AppThemeMode, accent: AppAccent) = viewModelScope.launch {
        repository.updateAppearance(mode, accent)
        toast("Appearance updated")
    }

    fun updateBusiness(details: BusinessDetails) = viewModelScope.launch {
        repository.updateBusiness(details)
        toast("Business details saved")
    }

    fun updateInvoiceDefaults(designId: String, colorId: String, prefix: String) = viewModelScope.launch {
        repository.updateInvoiceDefaults(designId, colorId, prefix)
        toast("Invoice defaults saved")
    }

    fun updateUpiProfile(profile: UpiProfile) = viewModelScope.launch {
        repository.updateUpiProfile(profile)
        toast("UPI QR details saved")
    }

    fun addCustomCategory(category: String) = viewModelScope.launch {
        if (category.trim().isNotBlank()) {
            repository.addCustomCategory(category.trim())
            toast("Category added")
        }
    }

    fun addCustomWorkerRole(role: String) = viewModelScope.launch {
        if (role.trim().isNotBlank()) {
            repository.addCustomWorkerRole(role.trim())
            toast("Role added")
        }
    }

    fun setAlertDaysThreshold(days: Int) = viewModelScope.launch {
        repository.setAlertDaysThreshold(days)
    }

    fun setAutoBackupWeekly(enabled: Boolean) = viewModelScope.launch {
        repository.setAutoBackupWeekly(enabled)
    }

    // ---- Unified Customers ----
    fun saveCustomer(
        id: Long = 0L,
        name: String,
        mobile: String,
        category: String,
        openingBalance: Double,
        address: String,
        notes: String,
        createdAt: Long = System.currentTimeMillis(),
        onSaved: (Long) -> Unit = {},
    ) = viewModelScope.launch {
        val cleanName = name.trim()
        val cleanMobile = mobile.trim()
        if (cleanName.isBlank()) {
            toast("Customer name is required")
            return@launch
        }
        if (cleanMobile.isBlank()) {
            toast("Mobile number is required")
            return@launch
        }
        val savedId = repository.saveCustomer(
            CustomerEntity(
                id = id,
                name = cleanName,
                mobile = cleanMobile,
                category = category.trim().ifBlank { "General" },
                openingBalance = HisabCalculator.round2(openingBalance.coerceAtLeast(0.0)),
                address = address.trim(),
                notes = notes.trim(),
                createdAt = createdAt,
            )
        )
        if (id == 0L) repository.clearCustomerDraft()
        toast(if (id == 0L) "$cleanName added" else "$cleanName updated")
        onSaved(savedId)
    }

    fun deleteCustomer(customer: CustomerEntity) = viewModelScope.launch {
        repository.deleteCustomer(customer)
        toast("${customer.name} deleted")
    }

    fun saveCustomerLedgerEntry(
        entryId: Long = 0L,
        customerId: Long,
        entryType: String,
        amount: Double,
        note: String,
        dateIso: String,
    ) = viewModelScope.launch {
        val rounded = HisabCalculator.round2(amount)
        if (rounded <= 0.0) {
            toast("Enter a valid amount greater than 0")
            return@launch
        }
        val cleanDate = dateIso.ifBlank { HisabCalculator.todayIso() }
        repository.saveCustomerLedgerEntry(
            CustomerLedgerEntryEntity(
                id = entryId,
                customerId = customerId,
                entryType = entryType,
                amount = rounded,
                note = note.trim(),
                dateIso = cleanDate,
                dateMillis = HisabCalculator.isoToMillis(cleanDate),
            )
        )
        toast(if (entryId == 0L) "Entry saved" else "Entry updated")
    }

    fun deleteCustomerLedgerEntry(entryId: Long) = viewModelScope.launch {
        repository.deleteCustomerLedgerEntry(entryId)
        toast("Entry deleted")
    }

    fun customerTimelineFor(customer: CustomerEntity): List<CustomerTimelineRow> {
        return HisabCalculator.calculateCustomerTimeline(customer, invoices.value, customerLedgerEntries.value)
    }

    fun shareCustomerStatementPdf(context: Context, summary: CustomerSummary) = viewModelScope.launch {
        _pdfExportState.value = PdfExportUiState.GENERATING
        val rows = customerTimelineFor(summary.customer)
        val accentArgb = settings.value.accent.lightPrimary.toArgb()
        val result = withContext(Dispatchers.IO) {
            runCatching {
                InvoiceCanvasRenderer.exportCustomerStatementPdf(
                    context = context,
                    business = settings.value.business,
                    summary = summary,
                    rows = rows,
                    accentArgb = accentArgb,
                )
            }
        }
        result.onSuccess { file ->
            _pdfExportState.value = PdfExportUiState.READY
            delay(500L)
            _pdfExportState.value = PdfExportUiState.IDLE
            InvoiceCanvasRenderer.sharePdf(context, file, "Statement - ${summary.customer.name}")
        }.onFailure {
            _pdfExportState.value = PdfExportUiState.IDLE
            toast("Could not generate statement PDF")
        }
    }

    // ---- Workers & Piece-work ----
    fun saveWorker(
        id: Long = 0L,
        name: String,
        phone: String,
        role: String,
        openingBalance: Double,
        notes: String,
        createdAt: Long = System.currentTimeMillis(),
        onSaved: (Long) -> Unit = {},
    ) = viewModelScope.launch {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            toast("Worker name is required")
            return@launch
        }
        val savedId = repository.saveWorker(
            WorkerEntity(
                id = id,
                name = cleanName,
                phone = phone.trim(),
                role = role.trim().ifBlank { "Tailor" },
                openingBalance = HisabCalculator.round2(openingBalance),
                notes = notes.trim(),
                createdAt = createdAt,
            )
        )
        toast(if (id == 0L) "$cleanName added" else "$cleanName updated")
        onSaved(savedId)
    }

    fun deleteWorker(worker: WorkerEntity) = viewModelScope.launch {
        repository.deleteWorker(worker)
        toast("${worker.name} deleted")
    }

    fun lastRateForPiece(pieceName: String): Double? {
        val key = pieceName.trim().lowercase()
        if (key.isEmpty()) return null
        return pieceRates.value.find { it.pieceNameKey == key }?.lastRate
    }

    fun saveWorkerWorkEntry(
        entryId: Long = 0L,
        workerId: Long,
        pieceName: String,
        pieces: Double,
        ratePerPiece: Double,
        dateIso: String,
    ) = viewModelScope.launch {
        val cleanPiece = pieceName.trim()
        val cleanPieces = HisabCalculator.round2(pieces)
        val cleanRate = HisabCalculator.round2(ratePerPiece)
        if (cleanPiece.isBlank() || cleanPieces <= 0.0 || cleanRate <= 0.0) {
            toast("Enter piece name, pieces, and rate")
            return@launch
        }
        val amount = HisabCalculator.round2(cleanPieces * cleanRate)
        val cleanDate = dateIso.ifBlank { HisabCalculator.todayIso() }
        repository.saveWorkerWorkEntry(
            WorkerWorkEntryEntity(
                id = entryId,
                workerId = workerId,
                pieceName = cleanPiece,
                pieces = cleanPieces,
                ratePerPiece = cleanRate,
                amount = amount,
                dateIso = cleanDate,
                dateMillis = HisabCalculator.isoToMillis(cleanDate),
            )
        )
        toast(if (entryId == 0L) "Work added (${HisabCalculator.formatInr(amount)})" else "Work updated")
    }

    fun deleteWorkerWorkEntry(id: Long) = viewModelScope.launch {
        repository.deleteWorkerWorkEntry(id)
        toast("Work entry deleted")
    }

    fun saveWorkerPayment(
        paymentId: Long = 0L,
        workerId: Long,
        amount: Double,
        note: String,
        dateIso: String,
    ) = viewModelScope.launch {
        val rounded = HisabCalculator.round2(amount)
        if (rounded <= 0.0) {
            toast("Enter a valid payment amount")
            return@launch
        }
        val cleanDate = dateIso.ifBlank { HisabCalculator.todayIso() }
        repository.saveWorkerPayment(
            WorkerPaymentEntity(
                id = paymentId,
                workerId = workerId,
                amount = rounded,
                note = note.trim(),
                dateIso = cleanDate,
                dateMillis = HisabCalculator.isoToMillis(cleanDate),
            )
        )
        toast(if (paymentId == 0L) "Payment saved" else "Payment updated")
    }

    fun deleteWorkerPayment(id: Long) = viewModelScope.launch {
        repository.deleteWorkerPayment(id)
        toast("Payment deleted")
    }

    fun workerTimelineFor(worker: WorkerEntity): List<WorkerTimelineRow> {
        return HisabCalculator.calculateWorkerTimeline(worker, workerWorkEntries.value, workerPayments.value)
    }

    fun shareWorkerStatementPdf(context: Context, summary: WorkerSummary) = viewModelScope.launch {
        _pdfExportState.value = PdfExportUiState.GENERATING
        val rows = workerTimelineFor(summary.worker)
        val accentArgb = settings.value.accent.lightPrimary.toArgb()
        val result = withContext(Dispatchers.IO) {
            runCatching {
                InvoiceCanvasRenderer.exportWorkerStatementPdf(
                    context = context,
                    business = settings.value.business,
                    summary = summary,
                    rows = rows,
                    accentArgb = accentArgb,
                )
            }
        }
        result.onSuccess { file ->
            _pdfExportState.value = PdfExportUiState.READY
            delay(500L)
            _pdfExportState.value = PdfExportUiState.IDLE
            InvoiceCanvasRenderer.sharePdf(context, file, "Worker Statement - ${summary.worker.name}")
        }.onFailure {
            _pdfExportState.value = PdfExportUiState.IDLE
            toast("Could not generate worker statement PDF")
        }
    }

    // ---- Billing Invoices ----
    fun saveInvoice(
        existingInvoice: BillingInvoiceEntity?,
        invoiceNo: String,
        dateIso: String,
        sellerName: String,
        customerId: Long?,
        customerName: String,
        customerAddress: String,
        items: List<InvoiceLineItem>,
        onSaved: (Long) -> Unit,
    ) = viewModelScope.launch {
        val validItems = items.filter { it.name.isNotBlank() || it.safeQty > 0.0 || it.safeRate > 0.0 }
        if (validItems.isEmpty()) {
            toast("Add at least one item")
            return@launch
        }

        val currentSettings = repository.getSettingsSnapshot()
        val finalNo: String
        val designId: String
        val colorId: String

        if (existingInvoice != null) {
            // Preserve existing design, color, and number on edit
            finalNo = invoiceNo.trim().ifBlank { existingInvoice.invoiceNo }
            designId = existingInvoice.designId
            colorId = existingInvoice.colorId
        } else {
            val allocated = repository.allocateNextInvoiceNo()
            val typedNum = HisabCalculator.extractNumericSuffix(invoiceNo)
            if (typedNum != null && typedNum >= allocated) {
                repository.ensureNextInvoiceAtLeast(typedNum + 1)
                finalNo = invoiceNo.trim()
            } else {
                finalNo = invoiceNo.trim().ifBlank {
                    HisabCalculator.formatInvoiceNumber(currentSettings.invoicePrefix, allocated)
                }
            }
            designId = currentSettings.defaultDesignId
            colorId = currentSettings.defaultColorId
        }

        val entity = BillingInvoiceEntity(
            id = existingInvoice?.id ?: 0L,
            invoiceNo = finalNo,
            dateIso = dateIso.ifBlank { HisabCalculator.todayIso() },
            designId = designId,
            colorId = colorId,
            sellerName = sellerName.trim(),
            customerId = customerId,
            customerName = customerName.trim(),
            customerAddress = customerAddress.trim(),
            itemsJson = HisabCalculator.serializeItems(validItems),
            totalAmount = HisabCalculator.calculateInvoiceTotal(validItems),
            totalQty = HisabCalculator.calculateInvoiceQty(validItems),
            createdAt = existingInvoice?.createdAt ?: System.currentTimeMillis(),
        )
        val savedId = repository.saveInvoice(entity)
        if (existingInvoice == null) repository.clearInvoiceDraft()
        toast(if (existingInvoice == null) "Invoice #$finalNo saved" else "Invoice #$finalNo updated")
        onSaved(savedId)
    }

    fun applyInvoiceTemplate(invoiceId: Long, designId: String, colorId: String) = viewModelScope.launch {
        repository.updateInvoiceStyle(invoiceId, designId, colorId)
        repository.updateDefaultTemplate(designId, colorId)
        toast("Template applied & saved as default")
    }

    fun deleteInvoice(invoiceId: Long) = viewModelScope.launch {
        // Deliberately NEVER decrements nextInvoiceNo so deleted numbers are never reused
        repository.deleteInvoice(invoiceId)
        toast("Invoice deleted")
    }

    fun exportAndShareInvoicePdf(context: Context, invoice: BillingInvoiceEntity) = viewModelScope.launch {
        _pdfExportState.value = PdfExportUiState.GENERATING
        val model = InvoiceRenderModel.from(invoice, settings.value.business)
        val result = withContext(Dispatchers.IO) {
            runCatching { InvoiceCanvasRenderer.exportInvoicePdf(context, model) }
        }
        result.onSuccess { file ->
            _pdfExportState.value = PdfExportUiState.READY
            delay(600L)
            _pdfExportState.value = PdfExportUiState.IDLE
            InvoiceCanvasRenderer.sharePdf(context, file, "Invoice #${invoice.invoiceNo}")
        }.onFailure {
            _pdfExportState.value = PdfExportUiState.IDLE
            toast("Could not create PDF, please try again")
        }
    }

    // ---- Factory Performance CRUD ----
    fun savePerformanceEntry(
        id: Long = 0L,
        type: String,
        design: String,
        pieces: Double,
        dateIso: String,
        note: String,
        customerName: String = "",
        amount: Double = 0.0,
        createdAt: Long = System.currentTimeMillis(),
        onSaved: () -> Unit = {},
    ) = viewModelScope.launch {
        val cleanDesign = design.trim()
        val cleanPieces = HisabCalculator.round2(pieces)
        if (cleanDesign.isBlank()) {
            toast("Enter design / piece name")
            return@launch
        }
        if (cleanPieces <= 0.0) {
            toast("Enter pieces greater than 0")
            return@launch
        }
        val cleanDate = dateIso.ifBlank { HisabCalculator.todayIso() }
        val entry = PerformanceEntryEntity(
            id = id,
            type = type,
            design = cleanDesign,
            pieces = cleanPieces,
            dateIso = cleanDate,
            dateMillis = HisabCalculator.isoToMillis(cleanDate),
            note = note.trim(),
            customerName = if (type == PerformanceEntryType.SOLD) customerName.trim() else "",
            amount = if (type == PerformanceEntryType.SOLD) HisabCalculator.round2(amount.coerceAtLeast(0.0)) else 0.0,
            createdAt = createdAt,
        )
        repository.savePerformanceEntry(entry)
        val allEntries = repository.getAllPerformanceEntriesOnce()
        val allInvoices = repository.getAllInvoicesOnce()
        val stockAfter = PerformanceCalculator.designInStockAllTime(cleanDesign, allEntries, allInvoices)
        val typeLabel = when (type) {
            PerformanceEntryType.CUT -> "Cutting"
            PerformanceEntryType.READY -> "Ready"
            else -> "Sold locally"
        }
        val baseMsg = if (id == 0L) {
            "$typeLabel saved (${HisabCalculator.formatQty(cleanPieces)} pcs)"
        } else {
            "$typeLabel updated"
        }
        if (stockAfter < -0.005) {
            toast("$baseMsg • Stock is negative, check entries")
        } else {
            toast(baseMsg)
        }
        onSaved()
    }

    fun deletePerformanceEntry(id: Long) = viewModelScope.launch {
        repository.deletePerformanceEntry(id)
        toast("Performance entry deleted")
    }

    // ---- Local & Google Drive Backup / Atomic Restore ----
    private suspend fun buildSnapshotJson(): String {
        val cfg = repository.getSettingsSnapshot()
        val snap = FullBackupSnapshot(
            business = cfg.business,
            themeMode = cfg.themeMode,
            accent = cfg.accent,
            invoicePrefix = cfg.invoicePrefix,
            nextInvoiceNo = cfg.nextInvoiceNo,
            defaultDesignId = cfg.defaultDesignId,
            defaultColorId = cfg.defaultColorId,
            alertDaysThreshold = cfg.alertDaysThreshold,
            upi = cfg.upi,
            customCategories = cfg.customCategories,
            customWorkerRoles = cfg.customWorkerRoles,
            customers = repository.getAllCustomersOnce(),
            customerLedgerEntries = repository.getAllCustomerLedgerEntriesOnce(),
            invoices = repository.getAllInvoicesOnce(),
            workers = repository.getAllWorkersOnce(),
            workerWorkEntries = repository.getAllWorkerWorkEntriesOnce(),
            workerPayments = repository.getAllWorkerPaymentsOnce(),
            pieceRates = repository.getAllPieceRatesOnce(),
            performanceEntries = repository.getAllPerformanceEntriesOnce(),
        )
        return BackupManager.toJson(snap)
    }

    // ---- SAF Persisted Drive Folder & Nightly Automatic Backup ----
    fun connectBackupFolder(treeUri: Uri) = viewModelScope.launch {
        val displayName = withContext(Dispatchers.IO) {
            SafDriveFolderManager.persistFolderPermission(appContext, treeUri)
        }
        val cfg = repository.getSettingsSnapshot()
        repository.updateBackupFolder(
            uri = treeUri.toString(),
            displayName = displayName,
            enableAutoNightly = true,
        )
        DailyBackupScheduler.rescheduleNow(
            context = appContext,
            enabled = true,
            hour = cfg.drive.backupHour,
            minute = cfg.drive.backupMinute,
        )
        toast("Drive folder connected: $displayName")
    }

    fun disconnectBackupFolder() = viewModelScope.launch {
        repository.disconnectBackupFolder()
        DailyBackupScheduler.rescheduleNow(appContext, enabled = false, hour = 23, minute = 30)
        toast("Drive folder disconnected")
    }

    fun setAutoNightlyBackup(enabled: Boolean) = viewModelScope.launch {
        val cfg = repository.getSettingsSnapshot()
        if (enabled && cfg.drive.folderUri.isBlank()) {
            toast("Connect a Drive folder first")
            return@launch
        }
        repository.setAutoNightlyEnabled(enabled)
        DailyBackupScheduler.rescheduleNow(
            context = appContext,
            enabled = enabled,
            hour = cfg.drive.backupHour,
            minute = cfg.drive.backupMinute,
        )
        toast(if (enabled) "Automatic nightly backup ON" else "Automatic nightly backup OFF")
    }

    fun updateBackupTime(hour: Int, minute: Int) = viewModelScope.launch {
        repository.setBackupTime(hour, minute)
        val cfg = repository.getSettingsSnapshot()
        if (cfg.drive.autoNightlyEnabled && cfg.drive.folderUri.isNotBlank()) {
            DailyBackupScheduler.rescheduleNow(
                context = appContext,
                enabled = true,
                hour = hour,
                minute = minute,
            )
        }
        toast("Nightly backup time set to ${BackupPolicy.formatTime12Hour(hour, minute)}")
    }

    fun backupNowToConnectedFolder(onFinished: (Boolean) -> Unit = {}) = viewModelScope.launch {
        val cfg = repository.getSettingsSnapshot()
        val folderUri = cfg.drive.folderUri.trim()
        if (folderUri.isBlank()) {
            toast("Connect a Drive folder first")
            onFinished(false)
            return@launch
        }
        _driveBusy.value = true
        _backupDoneTick.value = false
        val todayIso = BackupPolicy.localDateIso(System.currentTimeMillis())
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val json = BackupManager.buildFullSnapshotJson(appContext)
                SafDriveFolderManager.writeDailyBackup(
                    context = appContext,
                    treeUriStr = folderUri,
                    dateIso = todayIso,
                    jsonText = json,
                )
            }
        }
        _driveBusy.value = false
        result.onSuccess { written ->
            val now = System.currentTimeMillis()
            repository.recordBackupSuccess(now, written.fileName)
            val note = NotificationPolicy.buildBackupCompleted(now, written.fileName)
            dismissedNotificationKeys.remove(note.dedupeKey)
            repository.recordNotification(note, updateTextIfExists = true, nowMillis = now)
            _backupDoneTick.value = true
            toast("Backed up: ${BackupPolicy.displayFileNameWithoutExt(written.fileName)}")
            delay(850L)
            _backupDoneTick.value = false
            onFinished(true)
        }.onFailure { err ->
            val now = System.currentTimeMillis()
            val reason = err.localizedMessage ?: "Could not write to Drive folder"
            repository.recordBackupFailure(reason)
            val note = NotificationPolicy.buildBackupFailed(now)
            dismissedNotificationKeys.remove(note.dedupeKey)
            repository.recordNotification(note, updateTextIfExists = false, nowMillis = now)
            toast("Backup failed: $reason")
            onFinished(false)
        }
    }

    fun fetchSafFolderBackups() = viewModelScope.launch {
        val cfg = repository.getSettingsSnapshot()
        val folderUri = cfg.drive.folderUri.trim()
        if (folderUri.isBlank()) {
            toast("Connect a Drive folder first")
            return@launch
        }
        _driveBusy.value = true
        val res = withContext(Dispatchers.IO) {
            runCatching { SafDriveFolderManager.listBackupFiles(appContext, folderUri) }
        }
        _driveBusy.value = false
        res.onSuccess { files ->
            if (files.isEmpty()) {
                toast("No backup files found in connected folder")
            } else {
                _safBackups.value = files
            }
        }.onFailure {
            toast("Could not read backups from folder")
        }
    }

    fun dismissSafBackupsPicker() {
        _safBackups.value = null
    }

    fun testAutomaticBackupNow() = viewModelScope.launch {
        _driveBusy.value = true
        _testBackupResult.value = "Running automatic backup worker…"
        val workId = DailyBackupScheduler.enqueueImmediateTest(appContext)
        val finalInfo = WorkManager.getInstance(appContext)
            .getWorkInfoByIdFlow(workId)
            .first { info -> info != null && info.state.isFinished }
        _driveBusy.value = false
        when (finalInfo?.state) {
            WorkInfo.State.SUCCEEDED -> {
                val fileName = finalInfo.outputData.getString(DailyBackupWorker.KEY_FILE_NAME)
                    ?: BackupPolicy.fileNameForDate(BackupPolicy.localDateIso(System.currentTimeMillis()))
                val msg = "Backed up: ${BackupPolicy.displayFileNameWithoutExt(fileName)}"
                _testBackupResult.value = "Passed — $msg"
                toast(msg)
            }
            else -> {
                val err = finalInfo?.outputData?.getString(DailyBackupWorker.KEY_ERROR)
                    ?: "Backup failed. Check Drive folder connection."
                _testBackupResult.value = "Failed — $err"
                toast("Test backup failed: $err")
            }
        }
    }

    fun exportBackupToUri(
        uri: Uri,
        fileName: String = BackupPolicy.fileNameForDate(BackupPolicy.localDateIso(System.currentTimeMillis())),
        onFinished: (Boolean) -> Unit = {},
    ) = viewModelScope.launch {
        _driveBusy.value = true
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                val json = BackupManager.buildFullSnapshotJson(appContext)
                BackupManager.writeToUri(appContext, uri, json)
                repository.recordBackupSuccess(now, fileName)
                val note = NotificationPolicy.buildBackupCompleted(now, fileName)
                dismissedNotificationKeys.remove(note.dedupeKey)
                repository.recordNotification(note, updateTextIfExists = true, nowMillis = now)
            }
        }
        _driveBusy.value = false
        result.onSuccess {
            toast("Backed up: ${BackupPolicy.displayFileNameWithoutExt(fileName)}")
            onFinished(true)
        }.onFailure {
            val now = System.currentTimeMillis()
            val note = NotificationPolicy.buildBackupFailed(now)
            dismissedNotificationKeys.remove(note.dedupeKey)
            repository.recordNotification(note, updateTextIfExists = false, nowMillis = now)
            toast("Backup failed: ${it.localizedMessage ?: "error"}")
            onFinished(false)
        }
    }

    fun shareBackupFileFallback(context: Context) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val json = BackupManager.buildFullSnapshotJson(appContext)
                val name = BackupPolicy.fileNameForDate(BackupPolicy.localDateIso(System.currentTimeMillis()))
                BackupManager.createShareableBackupFile(context, json, name)
            }
        }
        result.onSuccess { file ->
            // Note: do NOT mark backup done here since share sheet cancellation cannot be verified
            BackupManager.shareBackupFile(context, file)
        }.onFailure {
            toast("Could not prepare backup file")
        }
    }

    fun connectGoogleDrive(
        activity: Activity,
        onNeedsConsent: (IntentSender) -> Unit,
    ) = viewModelScope.launch {
        _driveBusy.value = true
        when (val res = GoogleDriveBackupManager.connectGoogleDrive(activity)) {
            is DriveAuthResult.Authorized -> {
                repository.updateDriveAccount(res.email, true)
                toast("Connected Google Drive (${res.email})")
            }
            is DriveAuthResult.NeedsConsent -> {
                pendingDriveConsentEmail = res.email
                onNeedsConsent(res.intentSender)
            }
            is DriveAuthResult.Cancelled -> {
                // Cancelling sign-in never marks connected or backup done
                toast("Google sign-in cancelled")
            }
            is DriveAuthResult.Error -> {
                toast(res.message)
            }
        }
        _driveBusy.value = false
    }

    fun handleDriveConsentResult(context: Context, resultCode: Int, data: Intent?) = viewModelScope.launch {
        if (resultCode != Activity.RESULT_OK || data == null) {
            toast("Google Drive access cancelled")
            return@launch
        }
        val token = GoogleDriveBackupManager.extractTokenFromConsentResult(context, data)
        if (!token.isNullOrBlank()) {
            repository.updateDriveAccount(pendingDriveConsentEmail, true)
            toast("Google Drive connected ✓")
        } else {
            toast("Could not authorize Google Drive")
        }
    }

    fun disconnectGoogleDrive() = viewModelScope.launch {
        GoogleDriveBackupManager.clearSession()
        repository.updateDriveAccount("", false)
        toast("Disconnected Google Drive")
    }

    fun backupNowToDrive(context: Context) = viewModelScope.launch {
        _driveBusy.value = true
        val res = runCatching {
            val json = withContext(Dispatchers.IO) { buildSnapshotJson() }
            val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date())
            val name = "abaya-bill-backup-$stamp.json"
            GoogleDriveBackupManager.uploadBackup(context, name, json)
            val now = System.currentTimeMillis()
            repository.recordBackupSuccess(now, name)
            val note = NotificationPolicy.buildBackupCompleted(now, name)
            dismissedNotificationKeys.remove(note.dedupeKey)
            repository.recordNotification(note, updateTextIfExists = true, nowMillis = now)
        }
        _driveBusy.value = false
        res.onSuccess { toast("Backed up to Google Drive ✓") }
            .onFailure {
                val now = System.currentTimeMillis()
                val note = NotificationPolicy.buildBackupFailed(now)
                dismissedNotificationKeys.remove(note.dedupeKey)
                repository.recordNotification(note, updateTextIfExists = false, nowMillis = now)
                val msg = if (it.message == "NEEDS_RECONNECT") {
                    "Session expired — please tap Connect Google Drive again"
                } else {
                    "Drive backup failed: ${it.localizedMessage ?: "check internet"}"
                }
                toast(msg)
            }
    }

    fun fetchDriveBackups(context: Context) = viewModelScope.launch {
        _driveBusy.value = true
        val res = runCatching { GoogleDriveBackupManager.listBackups(context) }
        _driveBusy.value = false
        res.onSuccess { list ->
            if (list.isEmpty()) {
                toast("No backups found in 'Abaya Bill Backups' folder")
            } else {
                _driveBackups.value = list
            }
        }.onFailure {
            toast("Could not list Drive backups: ${it.localizedMessage ?: "error"}")
        }
    }

    fun dismissDriveBackupsPicker() {
        _driveBackups.value = null
    }

    fun stageRestoreFromDriveFile(context: Context, file: DriveBackupFile) = viewModelScope.launch {
        _driveBackups.value = null
        _driveBusy.value = true
        val res = runCatching {
            val text = GoogleDriveBackupManager.downloadBackupJson(context, file.id)
            BackupManager.parseJson(text)
        }
        _driveBusy.value = false
        res.onSuccess { snap ->
            _pendingRestoreSnapshot.value = snap
        }.onFailure {
            toast("Could not read Drive backup file")
        }
    }

    fun stageRestoreFromUri(uri: Uri) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val text = BackupManager.readFromUri(appContext, uri)
                BackupManager.parseJson(text)
            }
        }
        result.onSuccess { snapshot ->
            _pendingRestoreSnapshot.value = snapshot
        }.onFailure {
            toast("This is not a valid Abaya Bill backup file")
        }
    }

    fun cancelPendingRestore() {
        _pendingRestoreSnapshot.value = null
    }

    fun confirmPendingRestore() = viewModelScope.launch {
        val snapshot = _pendingRestoreSnapshot.value ?: return@launch
        val result = withContext(Dispatchers.IO) {
            runCatching {
                repository.atomicRestoreAll(
                    customers = snapshot.customers,
                    customerEntries = snapshot.customerLedgerEntries,
                    invoices = snapshot.invoices,
                    workers = snapshot.workers,
                    workEntries = snapshot.workerWorkEntries,
                    workerPayments = snapshot.workerPayments,
                    pieceRates = snapshot.pieceRates,
                    performanceEntries = snapshot.performanceEntries,
                )
                repository.updateBusiness(snapshot.business)
                repository.updateAppearance(snapshot.themeMode, snapshot.accent)
                repository.updateInvoiceDefaults(
                    designId = snapshot.defaultDesignId,
                    colorId = snapshot.defaultColorId,
                    prefix = snapshot.invoicePrefix,
                )
                repository.setNextInvoiceNo(snapshot.nextInvoiceNo)
                repository.setAlertDaysThreshold(snapshot.alertDaysThreshold)
                repository.updateUpiProfile(snapshot.upi)
                snapshot.customCategories.forEach { repository.addCustomCategory(it) }
                snapshot.customWorkerRoles.forEach { repository.addCustomWorkerRole(it) }
            }
        }
        _pendingRestoreSnapshot.value = null
        result.onSuccess { toast("Data restored ✓") }
            .onFailure { toast("Restore failed — existing data kept safe") }
    }
}
