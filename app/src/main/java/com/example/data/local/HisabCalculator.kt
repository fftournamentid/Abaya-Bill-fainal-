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

data class BillingCustomerSummary(
    val customer: BillingCustomerEntity,
    val totalBilled: Double,
    val totalPaid: Double,
    val dueAmount: Double,
    val invoiceCount: Int,
)

enum class HisabBalanceKind {
    TO_RECEIVE, // Positive: owed to me (Green)
    TO_PAY,     // Negative: I owe them (Red)
    SETTLED,    // Zero
}

data class HisabPartySummary(
    val party: HisabPartyEntity,
    val netBalance: Double,     // +ve = To Receive, -ve = To Pay
    val totalGave: Double,
    val totalGot: Double,
    val entryCount: Int,
    val lastActivityMillis: Long,
    val lastNote: String,
    val hasTodayEntry: Boolean,
) {
    val kind: HisabBalanceKind
        get() = when {
            netBalance > 0.005 -> HisabBalanceKind.TO_RECEIVE
            netBalance < -0.005 -> HisabBalanceKind.TO_PAY
            else -> HisabBalanceKind.SETTLED
        }

    val displayAmount: Double get() = abs(netBalance)
}

data class HisabLedgerRow(
    val entry: HisabEntryEntity,
    val signedDelta: Double,    // +amount for GAVE, -amount for GOT
    val runningBalance: Double, // +ve = To Receive, -ve = To Pay
)

data class HisabTotals(
    val totalReceivable: Double = 0.0,
    val totalPayable: Double = 0.0,
    val partyCount: Int = 0,
    val todayCount: Int = 0,
    val pendingCount: Int = 0,
)

object HisabCalculator {

    private const val EPS = 0.005

    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    // ---- Billing Math (Abaya Bill) ----

    fun calculateInvoiceTotal(items: List<InvoiceLineItem>): Double =
        round2(items.sumOf { it.lineAmount })

    fun calculateInvoiceQty(items: List<InvoiceLineItem>): Double =
        round2(items.sumOf { it.safeQty })

    fun calculateBillingCustomerSummary(
        customer: BillingCustomerEntity,
        invoices: List<BillingInvoiceEntity>,
        payments: List<BillingPaymentEntity>,
    ): BillingCustomerSummary {
        val billed = round2(invoices.filter { it.customerId == customer.id }.sumOf { it.totalAmount })
        val paid = round2(payments.filter { it.customerId == customer.id }.sumOf { it.amount })
        val due = round2(billed - paid).let { if (abs(it) < EPS) 0.0 else it }
        return BillingCustomerSummary(
            customer = customer,
            totalBilled = billed,
            totalPaid = paid,
            dueAmount = due,
            invoiceCount = invoices.count { it.customerId == customer.id },
        )
    }

    fun calculateBillingTotalSales(invoices: List<BillingInvoiceEntity>): Double =
        round2(invoices.sumOf { it.totalAmount })

    fun calculateBillingTotalDue(
        customers: List<BillingCustomerEntity>,
        invoices: List<BillingInvoiceEntity>,
        payments: List<BillingPaymentEntity>,
    ): Double {
        val total = customers.sumOf { c ->
            calculateBillingCustomerSummary(c, invoices, payments).dueAmount
        }
        return round2(total).let { if (abs(it) < EPS) 0.0 else it }
    }

    // ---- My Hisab Math ----

    /**
     * Unified signed balance convention:
     * +amount for GAVE (Customer owes me more; or I paid Supplier so I owe less)
     * -amount for GOT (Customer paid me so they owe less; or Supplier gave goods so I owe more)
     * Positive netBalance = Receivable (To Receive, Green)
     * Negative netBalance = Payable (To Pay, Red)
     */
    fun hisabDelta(entryType: String, amount: Double): Double {
        val safe = round2(amount.coerceAtLeast(0.0))
        return if (entryType == HisabEntryType.GAVE) safe else -safe
    }

    fun calculateHisabPartySummary(
        party: HisabPartyEntity,
        entries: List<HisabEntryEntity>,
        todayIsoDate: String = todayIso(),
    ): HisabPartySummary {
        var net = 0.0
        var gave = 0.0
        var got = 0.0
        var lastMillis = party.createdAt
        var lastNote = ""
        var hasToday = false

        val sorted = entries.sortedWith(
            compareBy<HisabEntryEntity> { it.dateMillis }.thenBy { it.createdAt }.thenBy { it.id }
        )

        for (e in sorted) {
            val amt = round2(e.amount.coerceAtLeast(0.0))
            if (e.entryType == HisabEntryType.GAVE) {
                gave += amt
                net += amt
            } else {
                got += amt
                net -= amt
            }
            if (e.dateMillis >= lastMillis) {
                lastMillis = e.dateMillis
                lastNote = e.note.ifBlank {
                    if (e.isOpening) "Opening balance"
                    else if (e.entryType == HisabEntryType.GAVE) "You gave ${formatInr(amt)}"
                    else "You got ${formatInr(amt)}"
                }
            }
            if (e.dateIso == todayIsoDate) hasToday = true
        }

        val normalized = round2(net).let { if (abs(it) < EPS) 0.0 else it }
        return HisabPartySummary(
            party = party,
            netBalance = normalized,
            totalGave = round2(gave),
            totalGot = round2(got),
            entryCount = entries.size,
            lastActivityMillis = lastMillis,
            lastNote = lastNote,
            hasTodayEntry = hasToday,
        )
    }

    fun calculateHisabRunningLedger(entries: List<HisabEntryEntity>): List<HisabLedgerRow> {
        val sorted = entries.sortedWith(
            compareBy<HisabEntryEntity> { it.dateMillis }.thenBy { it.createdAt }.thenBy { it.id }
        )
        var running = 0.0
        return sorted.map { entry ->
            val delta = hisabDelta(entry.entryType, entry.amount)
            running = round2(running + delta).let { if (abs(it) < EPS) 0.0 else it }
            HisabLedgerRow(
                entry = entry,
                signedDelta = delta,
                runningBalance = running,
            )
        }
    }

    fun calculateHisabTotals(
        summaries: List<HisabPartySummary>,
    ): HisabTotals {
        var receivable = 0.0
        var payable = 0.0
        var today = 0
        var pending = 0
        for (s in summaries) {
            if (s.hasTodayEntry) today++
            when (s.kind) {
                HisabBalanceKind.TO_RECEIVE -> {
                    receivable += s.netBalance
                    pending++
                }
                HisabBalanceKind.TO_PAY -> {
                    payable += abs(s.netBalance)
                    pending++
                }
                HisabBalanceKind.SETTLED -> Unit
            }
        }
        return HisabTotals(
            totalReceivable = round2(receivable),
            totalPayable = round2(payable),
            partyCount = summaries.size,
            todayCount = today,
            pendingCount = pending,
        )
    }

    fun isAlertOverdue(summary: HisabPartySummary, thresholdDays: Int, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (summary.kind == HisabBalanceKind.SETTLED) return false
        val cutoff = nowMillis - thresholdDays.coerceAtLeast(1) * 24L * 60L * 60L * 1000L
        return summary.lastActivityMillis <= cutoff
    }

    // ---- Formatting & Serialization ----

    fun formatNumberIn(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 2
        }
        val safe = if (abs(amount) < EPS) 0.0 else round2(amount)
        return nf.format(abs(safe))
    }

    fun formatInr(amount: Double): String = "₹${formatNumberIn(amount)}"

    fun formatSignedInr(amount: Double): String {
        val sign = when {
            amount > EPS -> ""
            amount < -EPS -> "−"
            else -> ""
        }
        return "$sign${formatInr(amount)}"
    }

    fun formatQty(qty: Double): String {
        val safe = round2(qty.coerceAtLeast(0.0))
        return if (safe % 1.0 == 0.0) safe.toLong().toString() else safe.toString()
    }

    fun padInvoiceNo(number: Int): String = number.toString().padStart(3, '0')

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
