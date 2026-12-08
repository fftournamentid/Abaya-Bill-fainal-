package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.BillingCustomerEntity
import com.example.data.local.BillingCustomerSummary
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.BillingPaymentEntity
import com.example.data.local.HisabCalculator
import com.example.data.local.HisabEntryEntity
import com.example.data.local.HisabEntryType
import com.example.data.local.HisabLedgerRow
import com.example.data.local.HisabPartyEntity
import com.example.data.local.HisabPartySummary
import com.example.data.local.HisabTotals
import com.example.data.local.InvoiceLineItem
import com.example.data.local.PartyType
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.AppSettings
import com.example.data.prefs.BusinessDetails
import com.example.data.prefs.DriveBackupConfig
import com.example.data.prefs.UpiProfile
import com.example.data.repository.AppRepository
import com.example.pdf.InvoiceCanvasRenderer
import com.example.pdf.InvoiceRenderModel
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.AppThemePreset
import com.example.util.BackupManager
import com.example.util.FullBackupSnapshot
import com.example.util.ReminderHelper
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

    // ---- Billing Flows ----
    val billingCustomers: StateFlow<List<BillingCustomerEntity>> = repository.billingCustomers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val billingInvoices: StateFlow<List<BillingInvoiceEntity>> = repository.billingInvoices.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val billingPayments: StateFlow<List<BillingPaymentEntity>> = repository.billingPayments.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val billingCustomerSummaries: StateFlow<List<BillingCustomerSummary>> = combine(
        repository.billingCustomers,
        repository.billingInvoices,
        repository.billingPayments,
    ) { customers, invoices, payments ->
        customers.map { c -> HisabCalculator.calculateBillingCustomerSummary(c, invoices, payments) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    // ---- My Hisab Flows ----
    val hisabParties: StateFlow<List<HisabPartyEntity>> = repository.hisabParties.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val hisabEntries: StateFlow<List<HisabEntryEntity>> = repository.hisabEntries.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val hisabPartySummaries: StateFlow<List<HisabPartySummary>> = combine(
        repository.hisabParties,
        repository.hisabEntries,
    ) { parties, entries ->
        val byParty = entries.groupBy { it.partyId }
        val today = HisabCalculator.todayIso()
        parties.map { p -> HisabCalculator.calculateHisabPartySummary(p, byParty[p.id].orEmpty(), today) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val hisabTotals: StateFlow<HisabTotals> = combine(
        hisabPartySummaries,
        settings,
    ) { summaries, _ ->
        HisabCalculator.calculateHisabTotals(summaries)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HisabTotals(),
    )

    private val _pdfExportState = MutableStateFlow(PdfExportUiState.IDLE)
    val pdfExportState: StateFlow<PdfExportUiState> = _pdfExportState.asStateFlow()

    private val _pendingRestoreSnapshot = MutableStateFlow<FullBackupSnapshot?>(null)
    val pendingRestoreSnapshot: StateFlow<FullBackupSnapshot?> = _pendingRestoreSnapshot.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private fun toast(text: String) {
        _messages.tryEmit(text)
    }

    // ---- Settings & Appearance ----
    fun updateAppearance(mode: AppThemeMode, preset: AppThemePreset) = viewModelScope.launch {
        repository.updateAppearance(mode, preset)
        toast("Appearance updated")
    }

    fun updateBusiness(details: BusinessDetails) = viewModelScope.launch {
        repository.updateBusiness(details)
        toast("Business details saved")
    }

    fun updateDriveConfig(config: DriveBackupConfig) = viewModelScope.launch {
        repository.updateDriveConfig(config)
        toast(if (config.connected) "Google Drive settings saved" else "Drive settings updated")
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

    fun setAlertDaysThreshold(days: Int) = viewModelScope.launch {
        repository.setAlertDaysThreshold(days)
    }

    // ---- Billing Customers & Payments ----
    fun saveBillingCustomer(
        id: Long = 0L,
        name: String,
        phone: String,
        address: String,
        onSaved: (Long) -> Unit = {},
    ) = viewModelScope.launch {
        val clean = name.trim()
        if (clean.isBlank()) {
            toast("Customer name is required")
            return@launch
        }
        val savedId = repository.saveBillingCustomer(
            BillingCustomerEntity(
                id = id,
                name = clean,
                phone = phone.trim(),
                address = address.trim(),
            )
        )
        toast(if (id == 0L) "Customer created" else "Customer updated")
        onSaved(savedId)
    }

    fun deleteBillingCustomer(customer: BillingCustomerEntity) = viewModelScope.launch {
        repository.deleteBillingCustomer(customer)
        toast("Customer deleted")
    }

    fun addBillingPayment(customerId: Long, amount: Double, note: String) = viewModelScope.launch {
        val rounded = HisabCalculator.round2(amount)
        if (rounded <= 0.0) {
            toast("Enter a valid payment amount")
            return@launch
        }
        repository.saveBillingPayment(
            BillingPaymentEntity(
                customerId = customerId,
                dateIso = HisabCalculator.todayIso(),
                amount = rounded,
                note = note.trim(),
            )
        )
        toast("Payment added")
    }

    fun deleteBillingPayment(paymentId: Long) = viewModelScope.launch {
        repository.deleteBillingPayment(paymentId)
        toast("Payment deleted")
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
            // Preserve existing design, color, and invoice number on edit!
            finalNo = invoiceNo.trim().ifBlank { existingInvoice.invoiceNo }
            designId = existingInvoice.designId
            colorId = existingInvoice.colorId
        } else {
            val allocated = repository.allocateNextInvoiceNo()
            val typedInt = invoiceNo.trim().toIntOrNull()
            if (typedInt != null && typedInt >= allocated) {
                repository.ensureNextInvoiceAtLeast(typedInt + 1)
                finalNo = invoiceNo.trim()
            } else {
                finalNo = invoiceNo.trim().ifBlank { HisabCalculator.padInvoiceNo(allocated) }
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
        val savedId = repository.saveBillingInvoice(entity)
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
        repository.deleteBillingInvoice(invoiceId)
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
            delay(650L)
            _pdfExportState.value = PdfExportUiState.IDLE
            InvoiceCanvasRenderer.sharePdf(context, file, "Invoice #${invoice.invoiceNo}")
        }.onFailure {
            _pdfExportState.value = PdfExportUiState.IDLE
            toast("Could not create PDF, please try again")
        }
    }

    // ---- My Hisab Ledger ----
    fun saveHisabParty(
        id: Long = 0L,
        name: String,
        partyType: String,
        mobile: String,
        category: String,
        openingBalance: Double,
        address: String,
        notes: String,
        onSaved: (Long) -> Unit = {},
    ) = viewModelScope.launch {
        val cleanName = name.trim()
        val cleanMobile = mobile.trim()
        if (cleanName.isBlank()) {
            toast("Party name is required")
            return@launch
        }
        if (cleanMobile.isBlank()) {
            toast("Mobile number is required")
            return@launch
        }

        val partyId = repository.saveHisabParty(
            HisabPartyEntity(
                id = id,
                name = cleanName,
                partyType = partyType,
                mobile = cleanMobile,
                category = category.trim().ifBlank { "General" },
                address = address.trim(),
                notes = notes.trim(),
            )
        )

        val cleanOpening = HisabCalculator.round2(openingBalance)
        if (id == 0L && cleanOpening > 0.0) {
            // Opening balance counts as first entry:
            // Customer opening -> GAVE (they owe me), Supplier opening -> GOT (I owe them)
            val entryType = if (partyType == PartyType.CUSTOMER) HisabEntryType.GAVE else HisabEntryType.GOT
            val today = HisabCalculator.todayIso()
            repository.saveHisabEntry(
                HisabEntryEntity(
                    partyId = partyId,
                    entryType = entryType,
                    amount = cleanOpening,
                    note = "Opening balance",
                    dateIso = today,
                    dateMillis = HisabCalculator.isoToMillis(today),
                    isOpening = true,
                )
            )
        }
        toast(if (id == 0L) "$cleanName added to My Hisab" else "$cleanName updated")
        onSaved(partyId)
    }

    fun deleteHisabParty(party: HisabPartyEntity) = viewModelScope.launch {
        repository.deleteHisabParty(party)
        toast("${party.name} deleted")
    }

    fun saveHisabEntry(
        entryId: Long = 0L,
        partyId: Long,
        entryType: String,
        amount: Double,
        note: String,
        dateIso: String,
        isOpening: Boolean = false,
    ) = viewModelScope.launch {
        val rounded = HisabCalculator.round2(amount)
        if (rounded <= 0.0) {
            toast("Enter a valid amount greater than 0")
            return@launch
        }
        val cleanDate = dateIso.ifBlank { HisabCalculator.todayIso() }
        repository.saveHisabEntry(
            HisabEntryEntity(
                id = entryId,
                partyId = partyId,
                entryType = entryType,
                amount = rounded,
                note = note.trim(),
                dateIso = cleanDate,
                dateMillis = HisabCalculator.isoToMillis(cleanDate),
                isOpening = isOpening,
            )
        )
        toast(if (entryId == 0L) "Entry saved" else "Entry updated")
    }

    fun deleteHisabEntry(entryId: Long) = viewModelScope.launch {
        repository.deleteHisabEntry(entryId)
        toast("Entry deleted")
    }

    fun importBillingCustomersToHisab() = viewModelScope.launch {
        val billing = repository.getBillingCustomersOnce()
        val existing = repository.getHisabPartiesOnce()
        val existingKeys = existing.map { "${it.name.lowercase()}|${it.mobile.filter(Char::isDigit)}" }.toSet()
        var imported = 0
        for (c in billing) {
            val key = "${c.name.lowercase()}|${c.phone.filter(Char::isDigit)}"
            if (key !in existingKeys) {
                repository.saveHisabParty(
                    HisabPartyEntity(
                        name = c.name,
                        partyType = PartyType.CUSTOMER,
                        mobile = c.phone.ifBlank { "N/A" },
                        category = "Customer",
                        address = c.address,
                        notes = "Imported from billing customers",
                    )
                )
                imported++
            }
        }
        toast(if (imported > 0) "Imported $imported billing customer(s) into My Hisab" else "All billing customers are already in My Hisab")
    }

    fun hisabRowsForParty(partyId: Long, allEntries: List<HisabEntryEntity>): List<HisabLedgerRow> {
        return HisabCalculator.calculateHisabRunningLedger(allEntries.filter { it.partyId == partyId })
    }

    fun shareHisabStatementPdf(context: Context, summary: HisabPartySummary) = viewModelScope.launch {
        _pdfExportState.value = PdfExportUiState.GENERATING
        val rows = hisabRowsForParty(summary.party.id, hisabEntries.value)
        val result = withContext(Dispatchers.IO) {
            runCatching {
                InvoiceCanvasRenderer.exportHisabStatementPdf(context, settings.value.business, summary, rows)
            }
        }
        result.onSuccess { file ->
            _pdfExportState.value = PdfExportUiState.READY
            delay(500L)
            _pdfExportState.value = PdfExportUiState.IDLE
            InvoiceCanvasRenderer.sharePdf(context, file, "Statement - ${summary.party.name}")
        }.onFailure {
            _pdfExportState.value = PdfExportUiState.IDLE
            toast("Could not generate statement PDF")
        }
    }

    // ---- Backup & Safe Confirmed Atomic Restore ----
    fun exportBackupToUri(uri: Uri) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val cfg = repository.getSettingsSnapshot()
                val snapshot = FullBackupSnapshot(
                    business = cfg.business,
                    nextInvoiceNo = cfg.nextInvoiceNo,
                    defaultDesignId = cfg.defaultDesignId,
                    defaultColorId = cfg.defaultColorId,
                    upi = cfg.upi,
                    customCategories = cfg.customCategories,
                    billingCustomers = repository.getBillingCustomersOnce(),
                    billingInvoices = repository.getBillingInvoicesOnce(),
                    billingPayments = repository.getBillingPaymentsOnce(),
                    hisabParties = repository.getHisabPartiesOnce(),
                    hisabEntries = repository.getHisabEntriesOnce(),
                )
                val json = BackupManager.toJson(snapshot)
                BackupManager.writeToUri(appContext, uri, json)
                // Only recorded AFTER write succeeds (cancelling picker never triggers this!)
                repository.recordBackupSuccess(System.currentTimeMillis())
            }
        }
        result.onSuccess {
            toast("Backup saved ✓")
        }.onFailure {
            toast("Backup failed: ${it.localizedMessage ?: "error"}")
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
                    billingCustomers = snapshot.billingCustomers,
                    billingInvoices = snapshot.billingInvoices,
                    billingPayments = snapshot.billingPayments,
                    hisabParties = snapshot.hisabParties,
                    hisabEntries = snapshot.hisabEntries,
                )
                repository.updateBusiness(snapshot.business)
                repository.setNextInvoiceNo(snapshot.nextInvoiceNo)
                repository.updateDefaultTemplate(snapshot.defaultDesignId, snapshot.defaultColorId)
                repository.updateUpiProfile(snapshot.upi)
                snapshot.customCategories.forEach { repository.addCustomCategory(it) }
            }
        }
        _pendingRestoreSnapshot.value = null
        result.onSuccess {
            toast("Data restored ✓")
        }.onFailure {
            toast("Restore failed — existing data kept safe")
        }
    }
}
