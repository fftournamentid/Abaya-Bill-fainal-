package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.AppDatabase
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerEntryType
import com.example.data.local.CustomerLedgerEntryEntity
import com.example.data.local.HisabCalculator
import com.example.data.local.PerformanceEntryEntity
import com.example.data.local.PerformanceEntryType
import com.example.data.local.PieceRateMemoryEntity
import com.example.data.local.WorkerEntity
import com.example.data.local.WorkerPaymentEntity
import com.example.data.local.WorkerWorkEntryEntity
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.BusinessDetails
import com.example.data.prefs.UpiProfile
import com.example.data.repository.AppRepository
import com.example.ui.theme.AppAccent
import com.example.ui.theme.AppThemeMode
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

data class FullBackupSnapshot(
    val version: Int = 3,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val business: BusinessDetails,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accent: AppAccent = AppAccent.ORANGE,
    val invoicePrefix: String = "",
    val nextInvoiceNo: Int = 1,
    val defaultDesignId: String = "d1",
    val defaultColorId: String = "c2",
    val alertDaysThreshold: Int = 7,
    val upi: UpiProfile = UpiProfile(),
    val customCategories: List<String> = emptyList(),
    val customWorkerRoles: List<String> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val customerLedgerEntries: List<CustomerLedgerEntryEntity> = emptyList(),
    val invoices: List<BillingInvoiceEntity> = emptyList(),
    val workers: List<WorkerEntity> = emptyList(),
    val workerWorkEntries: List<WorkerWorkEntryEntity> = emptyList(),
    val workerPayments: List<WorkerPaymentEntity> = emptyList(),
    val pieceRates: List<PieceRateMemoryEntity> = emptyList(),
    val performanceEntries: List<PerformanceEntryEntity> = emptyList(),
)

object BackupManager {

    fun toJson(s: FullBackupSnapshot): String {
        val root = JSONObject().apply {
            put("app", "AbayaBill")
            put("version", s.version)
            put("schemaVersion", 3)
            put("exportedAtMillis", s.exportedAtMillis)
            put(
                "counts",
                JSONObject().apply {
                    put("customers", s.customers.size)
                    put("customerLedgerEntries", s.customerLedgerEntries.size)
                    put("invoices", s.invoices.size)
                    put("workers", s.workers.size)
                    put("workerWorkEntries", s.workerWorkEntries.size)
                    put("workerPayments", s.workerPayments.size)
                    put("pieceRates", s.pieceRates.size)
                    put("performanceEntries", s.performanceEntries.size)
                }
            )
            put("themeMode", s.themeMode.name)
            put("accent", s.accent.name)
            put("invoicePrefix", s.invoicePrefix)
            put("no", s.nextInvoiceNo)
            put("des", s.defaultDesignId)
            put("lay", s.defaultColorId)
            put("alertDays", s.alertDaysThreshold)
            put(
                "seller",
                JSONObject().apply {
                    put("name", s.business.name)
                    put("addr", s.business.address)
                    put("phone", s.business.phone)
                }
            )
            put(
                "upi",
                JSONObject().apply {
                    put("upiId", s.upi.upiId)
                    put("payeeName", s.upi.payeeName)
                }
            )
            put("customCategories", JSONArray(s.customCategories))
            put("customWorkerRoles", JSONArray(s.customWorkerRoles))
            put(
                "customers",
                JSONArray().apply {
                    s.customers.forEach { c ->
                        put(
                            JSONObject().apply {
                                put("id", c.id)
                                put("name", c.name)
                                put("mobile", c.mobile)
                                put("category", c.category)
                                put("openingBalance", c.openingBalance)
                                put("addr", c.address)
                                put("notes", c.notes)
                                put("createdAt", c.createdAt)
                            }
                        )
                    }
                }
            )
            put(
                "customerLedgerEntries",
                JSONArray().apply {
                    s.customerLedgerEntries.forEach { e ->
                        put(
                            JSONObject().apply {
                                put("id", e.id)
                                put("customerId", e.customerId)
                                put("entryType", e.entryType)
                                put("amount", e.amount)
                                put("note", e.note)
                                put("dateIso", e.dateIso)
                                put("dateMillis", e.dateMillis)
                                put("createdAt", e.createdAt)
                            }
                        )
                    }
                }
            )
            put(
                "invoices",
                JSONArray().apply {
                    s.invoices.forEach { inv ->
                        put(
                            JSONObject().apply {
                                put("id", inv.id)
                                put("no", inv.invoiceNo)
                                put("date", inv.dateIso)
                                put("design", inv.designId)
                                put("layout", inv.colorId)
                                put("sellerName", inv.sellerName)
                                if (inv.customerId != null) put("custId", inv.customerId)
                                put("custName", inv.customerName)
                                put("custAddr", inv.customerAddress)
                                put("items", JSONArray(inv.itemsJson.ifBlank { "[]" }))
                                put("total", inv.totalAmount)
                                put("totalQty", inv.totalQty)
                                put("createdAt", inv.createdAt)
                            }
                        )
                    }
                }
            )
            put(
                "workers",
                JSONArray().apply {
                    s.workers.forEach { w ->
                        put(
                            JSONObject().apply {
                                put("id", w.id)
                                put("name", w.name)
                                put("phone", w.phone)
                                put("role", w.role)
                                put("openingBalance", w.openingBalance)
                                put("notes", w.notes)
                                put("createdAt", w.createdAt)
                            }
                        )
                    }
                }
            )
            put(
                "workerWorkEntries",
                JSONArray().apply {
                    s.workerWorkEntries.forEach { w ->
                        put(
                            JSONObject().apply {
                                put("id", w.id)
                                put("workerId", w.workerId)
                                put("pieceName", w.pieceName)
                                put("pieces", w.pieces)
                                put("ratePerPiece", w.ratePerPiece)
                                put("amount", w.amount)
                                put("dateIso", w.dateIso)
                                put("dateMillis", w.dateMillis)
                                put("createdAt", w.createdAt)
                            }
                        )
                    }
                }
            )
            put(
                "workerPayments",
                JSONArray().apply {
                    s.workerPayments.forEach { p ->
                        put(
                            JSONObject().apply {
                                put("id", p.id)
                                put("workerId", p.workerId)
                                put("amount", p.amount)
                                put("note", p.note)
                                put("dateIso", p.dateIso)
                                put("dateMillis", p.dateMillis)
                                put("createdAt", p.createdAt)
                            }
                        )
                    }
                }
            )
            put(
                "pieceRates",
                JSONArray().apply {
                    s.pieceRates.forEach { r ->
                        put(
                            JSONObject().apply {
                                put("key", r.pieceNameKey)
                                put("displayName", r.displayName)
                                put("lastRate", r.lastRate)
                                put("updatedAt", r.updatedAt)
                            }
                        )
                    }
                }
            )
            put(
                "performanceEntries",
                JSONArray().apply {
                    s.performanceEntries.forEach { p ->
                        put(
                            JSONObject().apply {
                                put("id", p.id)
                                put("type", p.type)
                                put("design", p.design)
                                put("pieces", p.pieces)
                                put("dateIso", p.dateIso)
                                put("dateMillis", p.dateMillis)
                                put("note", p.note)
                                put("customerName", p.customerName)
                                put("amount", p.amount)
                                put("createdAt", p.createdAt)
                            }
                        )
                    }
                }
            )
        }
        return root.toString(2)
    }

    /**
     * Parses v3 full backups as well as legacy v1/v2 abaya-bill-backup.json files cleanly.
     */
    fun parseJson(jsonText: String): FullBackupSnapshot {
        val root = JSONObject(jsonText)
        if (!root.has("invoices") && !root.has("customers") && !root.has("workers")) {
            error("Not a valid Abaya Bill backup file")
        }

        val sellerObj = root.optJSONObject("seller")
        val business = BusinessDetails(
            name = sellerObj?.optString("name", "") ?: "",
            address = sellerObj?.optString("addr", "") ?: "",
            phone = sellerObj?.optString("phone", "") ?: "",
        )
        val upiObj = root.optJSONObject("upi")
        val upi = UpiProfile(
            upiId = upiObj?.optString("upiId", "") ?: "",
            payeeName = upiObj?.optString("payeeName", "") ?: "",
        )
        val themeMode = runCatching { AppThemeMode.valueOf(root.optString("themeMode", "SYSTEM")) }
            .getOrDefault(AppThemeMode.SYSTEM)
        val accent = runCatching { AppAccent.valueOf(root.optString("accent", "ORANGE")) }
            .getOrDefault(AppAccent.ORANGE)

        fun stringList(key: String): List<String> {
            val arr = root.optJSONArray(key) ?: return emptyList()
            return List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }

        val custArr = root.optJSONArray("customers") ?: JSONArray()
        val customers = List(custArr.length()) { i ->
            val o = custArr.getJSONObject(i)
            CustomerEntity(
                id = o.optLong("id", (i + 1).toLong()),
                name = o.getString("name"),
                mobile = o.optString("mobile", o.optString("phone", "")),
                category = o.optString("category", "General"),
                openingBalance = HisabCalculator.round2(o.optDouble("openingBalance", 0.0)),
                address = o.optString("addr", o.optString("address", "")),
                notes = o.optString("notes", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }
        val customerIdSet = customers.map { it.id }.toSet()

        val ledgerEntries = mutableListOf<CustomerLedgerEntryEntity>()
        val leArr = root.optJSONArray("customerLedgerEntries")
        if (leArr != null) {
            for (i in 0 until leArr.length()) {
                val o = leArr.getJSONObject(i)
                val cid = o.getLong("customerId")
                if (cid !in customerIdSet) continue
                val dateIso = o.optString("dateIso", HisabCalculator.todayIso())
                ledgerEntries.add(
                    CustomerLedgerEntryEntity(
                        id = o.optLong("id", 0L),
                        customerId = cid,
                        entryType = o.optString("entryType", CustomerEntryType.GOT),
                        amount = HisabCalculator.round2(o.getDouble("amount")),
                        note = o.optString("note", ""),
                        dateIso = dateIso,
                        dateMillis = o.optLong("dateMillis", HisabCalculator.isoToMillis(dateIso)),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        // Legacy v1/v2 "payments" array -> import as GOT entries
        val legacyPayArr = root.optJSONArray("payments")
        if (legacyPayArr != null && leArr == null) {
            for (i in 0 until legacyPayArr.length()) {
                val o = legacyPayArr.getJSONObject(i)
                val cid = o.optLong("custId", -1L)
                if (cid !in customerIdSet) continue
                val dateIso = o.optString("date", HisabCalculator.todayIso())
                ledgerEntries.add(
                    CustomerLedgerEntryEntity(
                        customerId = cid,
                        entryType = CustomerEntryType.GOT,
                        amount = HisabCalculator.round2(o.optDouble("amt", 0.0)),
                        note = o.optString("note", ""),
                        dateIso = dateIso,
                        dateMillis = HisabCalculator.isoToMillis(dateIso),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    )
                )
            }
        }

        val invArr = root.optJSONArray("invoices") ?: JSONArray()
        val invoices = List(invArr.length()) { i ->
            val o = invArr.getJSONObject(i)
            val itemsRaw = o.optJSONArray("items")?.toString() ?: o.optString("itemsJson", "[]")
            val parsedItems = HisabCalculator.parseItems(itemsRaw)
            val computedTotal = o.optDouble("total", Double.NaN).let {
                if (it.isNaN()) HisabCalculator.calculateInvoiceTotal(parsedItems) else HisabCalculator.round2(it)
            }
            val computedQty = o.optDouble("totalQty", Double.NaN).let {
                if (it.isNaN()) HisabCalculator.calculateInvoiceQty(parsedItems) else HisabCalculator.round2(it)
            }
            BillingInvoiceEntity(
                id = o.optLong("id", (i + 1).toLong()),
                invoiceNo = o.optString("no", HisabCalculator.formatInvoiceNumber("", i + 1)),
                dateIso = o.optString("date", HisabCalculator.todayIso()),
                designId = o.optString("design", "d1"),
                colorId = o.optString("layout", "c2"),
                sellerName = o.optString("sellerName", business.name),
                customerId = if (o.has("custId") && !o.isNull("custId")) o.optLong("custId") else null,
                customerName = o.optString("custName", ""),
                customerAddress = o.optString("custAddr", ""),
                itemsJson = itemsRaw,
                totalAmount = computedTotal,
                totalQty = computedQty,
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }

        val wArr = root.optJSONArray("workers") ?: JSONArray()
        val workers = List(wArr.length()) { i ->
            val o = wArr.getJSONObject(i)
            WorkerEntity(
                id = o.optLong("id", (i + 1).toLong()),
                name = o.getString("name"),
                phone = o.optString("phone", ""),
                role = o.optString("role", "Tailor"),
                openingBalance = HisabCalculator.round2(o.optDouble("openingBalance", 0.0)),
                notes = o.optString("notes", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }
        val workerIdSet = workers.map { it.id }.toSet()

        val wwArr = root.optJSONArray("workerWorkEntries") ?: JSONArray()
        val workEntries = (0 until wwArr.length()).mapNotNull { i ->
            val o = wwArr.getJSONObject(i)
            val wid = o.getLong("workerId")
            if (wid !in workerIdSet) return@mapNotNull null
            val dateIso = o.optString("dateIso", HisabCalculator.todayIso())
            val pieces = o.optDouble("pieces", 0.0)
            val rate = o.optDouble("ratePerPiece", 0.0)
            WorkerWorkEntryEntity(
                id = o.optLong("id", 0L),
                workerId = wid,
                pieceName = o.getString("pieceName"),
                pieces = HisabCalculator.round2(pieces),
                ratePerPiece = HisabCalculator.round2(rate),
                amount = HisabCalculator.round2(o.optDouble("amount", pieces * rate)),
                dateIso = dateIso,
                dateMillis = o.optLong("dateMillis", HisabCalculator.isoToMillis(dateIso)),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }

        val wpArr = root.optJSONArray("workerPayments") ?: JSONArray()
        val workerPayments = (0 until wpArr.length()).mapNotNull { i ->
            val o = wpArr.getJSONObject(i)
            val wid = o.getLong("workerId")
            if (wid !in workerIdSet) return@mapNotNull null
            val dateIso = o.optString("dateIso", HisabCalculator.todayIso())
            WorkerPaymentEntity(
                id = o.optLong("id", 0L),
                workerId = wid,
                amount = HisabCalculator.round2(o.getDouble("amount")),
                note = o.optString("note", ""),
                dateIso = dateIso,
                dateMillis = o.optLong("dateMillis", HisabCalculator.isoToMillis(dateIso)),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }

        val prArr = root.optJSONArray("pieceRates") ?: JSONArray()
        val pieceRates = List(prArr.length()) { i ->
            val o = prArr.getJSONObject(i)
            val disp = o.getString("displayName")
            PieceRateMemoryEntity(
                pieceNameKey = o.optString("key", disp.lowercase()),
                displayName = disp,
                lastRate = HisabCalculator.round2(o.getDouble("lastRate")),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
            )
        }

        val perfArr = root.optJSONArray("performanceEntries") ?: JSONArray()
        val performanceEntries = List(perfArr.length()) { i ->
            val o = perfArr.getJSONObject(i)
            val dateIso = o.optString("dateIso", HisabCalculator.todayIso())
            val rawType = o.optString("type", PerformanceEntryType.CUT)
            val safeType = when (rawType) {
                PerformanceEntryType.CUT, PerformanceEntryType.READY, PerformanceEntryType.SOLD -> rawType
                else -> PerformanceEntryType.CUT
            }
            PerformanceEntryEntity(
                id = o.optLong("id", 0L),
                type = safeType,
                design = o.optString("design", ""),
                pieces = HisabCalculator.round2(o.optDouble("pieces", 0.0).coerceAtLeast(0.0)),
                dateIso = dateIso,
                dateMillis = o.optLong("dateMillis", HisabCalculator.isoToMillis(dateIso)),
                note = o.optString("note", ""),
                customerName = o.optString("customerName", ""),
                amount = HisabCalculator.round2(o.optDouble("amount", 0.0).coerceAtLeast(0.0)),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }

        val maxInvNo = invoices.mapNotNull { HisabCalculator.extractNumericSuffix(it.invoiceNo) }.maxOrNull() ?: 0
        val nextNo = maxOf(root.optInt("no", 1), maxInvNo + 1)

        return FullBackupSnapshot(
            version = root.optInt("version", 3),
            exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis()),
            business = business,
            themeMode = themeMode,
            accent = accent,
            invoicePrefix = root.optString("invoicePrefix", ""),
            nextInvoiceNo = nextNo,
            defaultDesignId = root.optString("des", "d1"),
            defaultColorId = root.optString("lay", "c2"),
            alertDaysThreshold = root.optInt("alertDays", 7).coerceIn(1, 365),
            upi = upi,
            customCategories = stringList("customCategories"),
            customWorkerRoles = stringList("customWorkerRoles"),
            customers = customers,
            customerLedgerEntries = ledgerEntries,
            invoices = invoices,
            workers = workers,
            workerWorkEntries = workEntries,
            workerPayments = workerPayments,
            pieceRates = pieceRates,
            performanceEntries = performanceEntries,
        )
    }

    fun writeToUri(context: Context, uri: Uri, jsonText: String) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(jsonText.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Unable to open destination file")
    }

    fun readFromUri(context: Context, uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: error("Unable to open backup file")
    }

    /**
     * Fallback: exports JSON into FileProvider cache and shares via Android Share Sheet.
     */
    fun createShareableBackupFile(context: Context, jsonText: String, fileName: String): File {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(jsonText, Charsets.UTF_8)
        return file
    }

    fun shareBackupFile(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Save Abaya Bill Backup").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * Builds the complete JSON snapshot from Room + DataStore so both manual backups
     * and the automatic nightly WorkManager worker always write identical full backups.
     */
    suspend fun buildFullSnapshotJson(context: Context): String {
        val appCtx = context.applicationContext
        val prefs = AppPreferences(appCtx)
        val repo = AppRepository(AppDatabase.getInstance(appCtx), prefs)
        val cfg = repo.getSettingsSnapshot()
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
            customers = repo.getAllCustomersOnce(),
            customerLedgerEntries = repo.getAllCustomerLedgerEntriesOnce(),
            invoices = repo.getAllInvoicesOnce(),
            workers = repo.getAllWorkersOnce(),
            workerWorkEntries = repo.getAllWorkerWorkEntriesOnce(),
            workerPayments = repo.getAllWorkerPaymentsOnce(),
            pieceRates = repo.getAllPieceRatesOnce(),
            performanceEntries = repo.getAllPerformanceEntriesOnce(),
        )
        return toJson(snap)
    }
}
