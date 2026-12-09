package com.example.data.local

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong
import org.json.JSONArray
import org.json.JSONObject

data class InvoiceLineItem(
    val name: String = "",
    val qty: Double = 0.0,
    val rate: Double = 0.0,
) {
    val safeQty: Double get() = qty.coerceAtLeast(0.0)
    val safeRate: Double get() = rate.coerceAtLeast(0.0)
    val lineAmount: Double get() = HisabCalculator.round2(safeQty * safeRate)
}

// ---- Unified Customer Ledger Models ----

sealed class CustomerTimelineEvent {
    abstract val sortDateIso: String
    abstract val sortMillis: Long
    abstract val sortCreatedAt: Long
    abstract val delta: Double // + increases receivable, - decreases receivable

    data class InvoiceEvent(val invoice: BillingInvoiceEntity) : CustomerTimelineEvent() {
        override val sortDateIso: String get() = invoice.dateIso
        override val sortMillis: Long get() = HisabCalculator.isoToMillis(invoice.dateIso)
        override val sortCreatedAt: Long get() = invoice.createdAt
        override val delta: Double get() = HisabCalculator.round2(invoice.totalAmount)
    }

    data class LedgerEvent(val entry: CustomerLedgerEntryEntity) : CustomerTimelineEvent() {
        override val sortDateIso: String get() = entry.dateIso
        override val sortMillis: Long get() = entry.dateMillis
        override val sortCreatedAt: Long get() = entry.createdAt
        override val delta: Double
            get() {
                val safe = HisabCalculator.round2(entry.amount.coerceAtLeast(0.0))
                return if (entry.entryType == CustomerEntryType.GAVE) safe else -safe
            }
    }
}

data class CustomerTimelineRow(
    val event: CustomerTimelineEvent,
    val runningBalance: Double,
)

data class CustomerSummary(
    val customer: CustomerEntity,
    val balance: Double,           // openingBalance + invoices + GAVE - GOT
    val totalInvoiced: Double,
    val totalGave: Double,
    val totalGot: Double,
    val eventCount: Int,
    val lastActivityMillis: Long,
    val recentNote: String,
    val hasTodayActivity: Boolean,
) {
    val isPending: Boolean get() = balance > 0.005
    val isAdvance: Boolean get() = balance < -0.005
    val absoluteBalance: Double get() = abs(balance)
    val billed: Double get() = HisabCalculator.round2(totalInvoiced + totalGave)
    val received: Double get() = HisabCalculator.round2(totalGot)
    val pending: Double get() = balance
}

data class CustomersTotals(
    val totalReceivable: Double = 0.0,
    val totalOpening: Double = 0.0,
    val totalBilled: Double = 0.0,
    val totalReceived: Double = 0.0,
    val totalPending: Double = 0.0,
    val customerCount: Int = 0,
    val todayCount: Int = 0,
    val pendingCount: Int = 0,
)

// ---- Workers Piece-Work Models ----

sealed class WorkerTimelineEvent {
    abstract val sortDateIso: String
    abstract val sortMillis: Long
    abstract val sortCreatedAt: Long
    abstract val delta: Double // + increases balance to pay, - decreases balance to pay

    data class WorkEvent(val work: WorkerWorkEntryEntity) : WorkerTimelineEvent() {
        override val sortDateIso: String get() = work.dateIso
        override val sortMillis: Long get() = work.dateMillis
        override val sortCreatedAt: Long get() = work.createdAt
        override val delta: Double get() = HisabCalculator.round2(work.amount.coerceAtLeast(0.0))
    }

    data class PaymentEvent(val payment: WorkerPaymentEntity) : WorkerTimelineEvent() {
        override val sortDateIso: String get() = payment.dateIso
        override val sortMillis: Long get() = payment.dateMillis
        override val sortCreatedAt: Long get() = payment.createdAt
        override val delta: Double get() = -HisabCalculator.round2(payment.amount.coerceAtLeast(0.0))
    }
}

data class WorkerTimelineRow(
    val event: WorkerTimelineEvent,
    val runningBalance: Double,
)

data class WorkerSummary(
    val worker: WorkerEntity,
    val totalEarned: Double,       // openingBalance + sum(work amounts)
    val totalPaid: Double,         // sum(payments)
    val balanceToPay: Double,      // totalEarned - totalPaid (negative => Advance)
    val piecesThisMonth: Double,
    val paidThisMonth: Double,
    val lastActivityMillis: Long,
    val hasTodayActivity: Boolean,
) {
    val isPending: Boolean get() = balanceToPay > 0.005
    val isAdvance: Boolean get() = balanceToPay < -0.005
    val absoluteBalance: Double get() = abs(balanceToPay)
}

data class WorkersTotals(
    val totalToPay: Double = 0.0,
    val paidThisMonth: Double = 0.0,
    val workerCount: Int = 0,
    val pendingCount: Int = 0,
)

object HisabCalculator {

    private const val EPS = 0.005
    private val LOCALE_EN_IN: Locale = Locale.Builder().setLanguage("en").setRegion("IN").build()

    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    fun normalizeZero(value: Double): Double {
        val r = round2(value)
        return if (abs(r) < EPS) 0.0 else r
    }

    // ---- Invoice Math ----

    fun calculateInvoiceTotal(items: List<InvoiceLineItem>): Double =
        round2(items.sumOf { it.lineAmount })

    fun calculateInvoiceQty(items: List<InvoiceLineItem>): Double =
        round2(items.sumOf { it.safeQty })

    fun calculateTotalSales(invoices: List<BillingInvoiceEntity>): Double =
        round2(invoices.sumOf { it.totalAmount })

    fun formatInvoiceNumber(prefix: String, number: Int): String {
        val padded = number.toString().padStart(3, '0')
        val cleanPrefix = prefix.trim()
        return if (cleanPrefix.isEmpty()) padded else "$cleanPrefix$padded"
    }

    fun extractNumericSuffix(invoiceNo: String): Int? {
        val digits = invoiceNo.trim().takeLastWhile { it.isDigit() }
        return digits.toIntOrNull()
    }

    // ---- Unified Customer Ledger Math ----

    /**
     * Balance = opening balance + invoices + "You Gave" - "You Got".
     */
    fun calculateCustomerSummary(
        customer: CustomerEntity,
        invoices: List<BillingInvoiceEntity>,
        entries: List<CustomerLedgerEntryEntity>,
        todayIsoDate: String = todayIso(),
    ): CustomerSummary {
        val custInvoices = invoices.filter { it.customerId == customer.id }
        val custEntries = entries.filter { it.customerId == customer.id }

        val totalInv = round2(custInvoices.sumOf { it.totalAmount.coerceAtLeast(0.0) })
        val totalGave = round2(custEntries.filter { it.entryType == CustomerEntryType.GAVE }.sumOf { it.amount.coerceAtLeast(0.0) })
        val totalGot = round2(custEntries.filter { it.entryType == CustomerEntryType.GOT }.sumOf { it.amount.coerceAtLeast(0.0) })
        val opening = round2(customer.openingBalance.coerceAtLeast(0.0))
        val balance = normalizeZero(opening + totalInv + totalGave - totalGot)

        val events = buildCustomerEventsSortedAsc(custInvoices, custEntries)
        var lastMillis = customer.createdAt
        var recentNote = customer.notes.ifBlank {
            if (opening > EPS) "Opening balance ${formatInr(opening)}" else ""
        }
        var hasToday = false

        for (ev in events) {
            if (ev.sortMillis >= lastMillis) {
                lastMillis = ev.sortMillis
                recentNote = when (ev) {
                    is CustomerTimelineEvent.InvoiceEvent ->
                        "Invoice #${ev.invoice.invoiceNo} • ${formatInr(ev.invoice.totalAmount)}"
                    is CustomerTimelineEvent.LedgerEvent ->
                        ev.entry.note.ifBlank {
                            if (ev.entry.entryType == CustomerEntryType.GAVE) {
                                "You gave ${formatInr(ev.entry.amount)}"
                            } else {
                                "Payment received ${formatInr(ev.entry.amount)}"
                            }
                        }
                }
            }
            if (ev.sortDateIso == todayIsoDate) hasToday = true
        }

        return CustomerSummary(
            customer = customer,
            balance = balance,
            totalInvoiced = totalInv,
            totalGave = totalGave,
            totalGot = totalGot,
            eventCount = events.size,
            lastActivityMillis = lastMillis,
            recentNote = recentNote,
            hasTodayActivity = hasToday,
        )
    }

    fun calculateCustomerTimeline(
        customer: CustomerEntity,
        invoices: List<BillingInvoiceEntity>,
        entries: List<CustomerLedgerEntryEntity>,
    ): List<CustomerTimelineRow> {
        val events = buildCustomerEventsSortedAsc(
            invoices.filter { it.customerId == customer.id },
            entries.filter { it.customerId == customer.id },
        )
        var running = round2(customer.openingBalance.coerceAtLeast(0.0))
        return events.map { ev ->
            running = normalizeZero(running + ev.delta)
            CustomerTimelineRow(event = ev, runningBalance = running)
        }
    }

    private fun buildCustomerEventsSortedAsc(
        invoices: List<BillingInvoiceEntity>,
        entries: List<CustomerLedgerEntryEntity>,
    ): List<CustomerTimelineEvent> {
        val list = ArrayList<CustomerTimelineEvent>(invoices.size + entries.size)
        invoices.forEach { list.add(CustomerTimelineEvent.InvoiceEvent(it)) }
        entries.forEach { list.add(CustomerTimelineEvent.LedgerEvent(it)) }
        return list.sortedWith(
            compareBy<CustomerTimelineEvent> { it.sortDateIso }.thenBy { it.sortCreatedAt }
        )
    }

    fun calculateCustomersTotals(summaries: List<CustomerSummary>): CustomersTotals {
        var totalRec = 0.0
        var totalOpening = 0.0
        var totalBilled = 0.0
        var totalReceived = 0.0
        var today = 0
        var pending = 0
        for (s in summaries) {
            totalOpening += round2(s.customer.openingBalance.coerceAtLeast(0.0))
            totalBilled += s.billed
            totalReceived += s.received
            if (s.hasTodayActivity) today++
            if (s.balance > EPS) {
                totalRec += s.balance
                pending++
            }
        }
        val rOpening = round2(totalOpening)
        val rBilled = round2(totalBilled)
        val rReceived = round2(totalReceived)
        val rPending = normalizeZero(rOpening + rBilled - rReceived)
        return CustomersTotals(
            totalReceivable = round2(totalRec),
            totalOpening = rOpening,
            totalBilled = rBilled,
            totalReceived = rReceived,
            totalPending = rPending,
            customerCount = summaries.size,
            todayCount = today,
            pendingCount = pending,
        )
    }

    fun isCustomerAlertOverdue(
        summary: CustomerSummary,
        thresholdDays: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        if (!summary.isPending) return false
        val cutoff = nowMillis - thresholdDays.coerceAtLeast(1) * 24L * 60L * 60L * 1000L
        return summary.lastActivityMillis <= cutoff
    }

    // ---- Workers Piece-Work Math ----

    /**
     * Balance to pay = opening balance + all work amounts - all payments.
     * Negative balance means Advance Rs X paid to the worker.
     */
    fun calculateWorkerSummary(
        worker: WorkerEntity,
        workEntries: List<WorkerWorkEntryEntity>,
        payments: List<WorkerPaymentEntity>,
        todayIsoDate: String = todayIso(),
    ): WorkerSummary {
        val wWork = workEntries.filter { it.workerId == worker.id }
        val wPay = payments.filter { it.workerId == worker.id }
        val monthPrefix = todayIsoDate.take(7) // YYYY-MM

        val opening = round2(worker.openingBalance)
        val workSum = round2(wWork.sumOf { it.amount.coerceAtLeast(0.0) })
        val totalEarned = round2(opening + workSum)
        val totalPaid = round2(wPay.sumOf { it.amount.coerceAtLeast(0.0) })
        val balance = normalizeZero(totalEarned - totalPaid)

        val piecesMonth = round2(wWork.filter { it.dateIso.startsWith(monthPrefix) }.sumOf { it.pieces.coerceAtLeast(0.0) })
        val paidMonth = round2(wPay.filter { it.dateIso.startsWith(monthPrefix) }.sumOf { it.amount.coerceAtLeast(0.0) })

        var lastMillis = worker.createdAt
        var hasToday = false
        for (w in wWork) {
            if (w.dateMillis > lastMillis) lastMillis = w.dateMillis
            if (w.dateIso == todayIsoDate) hasToday = true
        }
        for (p in wPay) {
            if (p.dateMillis > lastMillis) lastMillis = p.dateMillis
            if (p.dateIso == todayIsoDate) hasToday = true
        }

        return WorkerSummary(
            worker = worker,
            totalEarned = totalEarned,
            totalPaid = totalPaid,
            balanceToPay = balance,
            piecesThisMonth = piecesMonth,
            paidThisMonth = paidMonth,
            lastActivityMillis = lastMillis,
            hasTodayActivity = hasToday,
        )
    }

    fun calculateWorkerTimeline(
        worker: WorkerEntity,
        workEntries: List<WorkerWorkEntryEntity>,
        payments: List<WorkerPaymentEntity>,
    ): List<WorkerTimelineRow> {
        val list = ArrayList<WorkerTimelineEvent>(workEntries.size + payments.size)
        workEntries.filter { it.workerId == worker.id }.forEach { list.add(WorkerTimelineEvent.WorkEvent(it)) }
        payments.filter { it.workerId == worker.id }.forEach { list.add(WorkerTimelineEvent.PaymentEvent(it)) }
        val sorted = list.sortedWith(
            compareBy<WorkerTimelineEvent> { it.sortDateIso }.thenBy { it.sortCreatedAt }
        )
        var running = round2(worker.openingBalance)
        return sorted.map { ev ->
            running = normalizeZero(running + ev.delta)
            WorkerTimelineRow(event = ev, runningBalance = running)
        }
    }

    fun calculateWorkersTotals(summaries: List<WorkerSummary>): WorkersTotals {
        var totalToPay = 0.0
        var paidMonth = 0.0
        var pending = 0
        for (s in summaries) {
            paidMonth += s.paidThisMonth
            if (s.balanceToPay > EPS) {
                totalToPay += s.balanceToPay
                pending++
            }
        }
        return WorkersTotals(
            totalToPay = round2(totalToPay),
            paidThisMonth = round2(paidMonth),
            workerCount = summaries.size,
            pendingCount = pending,
        )
    }

    // ---- Formatting & Serialization ----

    fun formatNumberIn(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(LOCALE_EN_IN).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 2
        }
        val safe = normalizeZero(amount)
        return nf.format(abs(safe))
    }

    fun formatInr(amount: Double): String = "₹${formatNumberIn(amount)}"

    fun formatSignedInr(amount: Double): String {
        val sign = if (amount < -EPS) "−" else ""
        return "$sign${formatInr(amount)}"
    }

    fun formatQty(qty: Double): String {
        val safe = round2(qty.coerceAtLeast(0.0))
        return if (safe % 1.0 == 0.0) safe.toLong().toString() else safe.toString()
    }

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun isoToMillis(iso: String): Long {
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.parse(iso)?.time ?: System.currentTimeMillis()
        }.getOrDefault(System.currentTimeMillis())
    }

    fun formatDateDisplay(iso: String): String {
        return runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(iso) ?: return iso
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(date)
        }.getOrDefault(iso)
    }

    fun formatMonthLabel(yearMonth: String): String {
        return runCatching {
            val parser = SimpleDateFormat("yyyy-MM", Locale.US)
            val date = parser.parse(yearMonth) ?: return yearMonth
            SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(date)
        }.getOrDefault(yearMonth)
    }

    fun formatMillisDate(millis: Long): String {
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun formatLiveHeaderDateTime(nowMillis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(nowMillis))
    }

    fun isWithinDays(millis: Long, days: Int, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -days)
        }
        return millis >= cal.timeInMillis
    }

    fun serializeItems(items: List<InvoiceLineItem>): String {
        val arr = JSONArray()
        for (item in items) {
            if (item.name.isBlank() && item.safeQty == 0.0 && item.safeRate == 0.0) continue
            arr.put(
                JSONObject().apply {
                    put("n", item.name.trim())
                    put("p", item.safeQty)
                    put("r", item.safeRate)
                }
            )
        }
        return arr.toString()
    }

    fun parseItems(json: String): List<InvoiceLineItem> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                InvoiceLineItem(
                    name = o.optString("n", o.optString("name", "")),
                    qty = o.optDouble("p", o.optDouble("qty", 0.0)).coerceAtLeast(0.0),
                    rate = o.optDouble("r", o.optDouble("rate", 0.0)).coerceAtLeast(0.0),
                )
            }
        }.getOrDefault(emptyList())
    }
}
