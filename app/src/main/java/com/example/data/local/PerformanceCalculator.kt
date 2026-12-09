package com.example.data.local

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class PerformanceDateFilter(val label: String) {
    TODAY("Today"),
    THIS_WEEK("This week"),
    THIS_MONTH("This month"),
    ALL("All"),
}

data class DesignPerformanceRow(
    val designKey: String,
    val displayName: String,
    val cut: Double,
    val made: Double,
    val sold: Double,
    val inStock: Double,
) {
    val isNegativeStock: Boolean get() = inStock < -0.005
}

data class PerformanceReport(
    val totalCut: Double = 0.0,
    val totalMade: Double = 0.0,
    val totalSold: Double = 0.0,
    val soldFromInvoices: Double = 0.0,
    val soldLocally: Double = 0.0,
    val inStock: Double = 0.0,
    val inProgress: Double = 0.0,
    val byDesign: List<DesignPerformanceRow> = emptyList(),
    val filteredEntries: List<PerformanceEntryEntity> = emptyList(),
) {
    val hasNegativeStock: Boolean
        get() = inStock < -0.005 || byDesign.any { it.isNegativeStock }
}

/**
 * Pure-Kotlin factory performance calculator (Cutting, Ready, Sold locally + Invoices).
 * Design names are matched ignoring case and whitespace.
 */
object PerformanceCalculator {

    private val WHITESPACE_REGEX = Regex("\\s+")

    fun normalizeDesignKey(name: String): String =
        name.trim().lowercase(Locale.US).replace(WHITESPACE_REGEX, "")

    fun matchesDateFilter(
        dateIso: String,
        filter: PerformanceDateFilter,
        todayIso: String = HisabCalculator.todayIso(),
    ): Boolean {
        if (filter == PerformanceDateFilter.ALL) return true
        val clean = dateIso.trim()
        if (clean.length < 10) return false
        return when (filter) {
            PerformanceDateFilter.TODAY -> clean == todayIso
            PerformanceDateFilter.THIS_MONTH -> clean.take(7) == todayIso.take(7)
            PerformanceDateFilter.THIS_WEEK -> {
                val (startIso, endIso) = weekRangeIso(todayIso)
                clean in startIso..endIso
            }
            PerformanceDateFilter.ALL -> true
        }
    }

    /**
     * Returns Monday..Sunday inclusive ISO dates for the calendar week containing [todayIso].
     */
    fun weekRangeIso(todayIso: String): Pair<String, String> {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayDate = runCatching { sdf.parse(todayIso) }.getOrNull() ?: return todayIso to todayIso
        val startCal = Calendar.getInstance(Locale.US).apply {
            time = todayDate
            firstDayOfWeek = Calendar.MONDAY
            val dayOfWeek = get(Calendar.DAY_OF_WEEK)
            val daysFromMonday = (dayOfWeek - Calendar.MONDAY + 7) % 7
            add(Calendar.DAY_OF_YEAR, -daysFromMonday)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 6)
        }
        return sdf.format(startCal.time) to sdf.format(endCal.time)
    }

    /**
     * Collects unique design / product name suggestions from earlier performance entries and invoices.
     */
    fun collectDesignSuggestions(
        entries: List<PerformanceEntryEntity>,
        invoices: List<BillingInvoiceEntity>,
        itemsParser: (String) -> List<InvoiceLineItem> = HisabCalculator::parseItems,
    ): List<String> {
        val seen = LinkedHashMap<String, String>()
        entries.forEach { e ->
            val trimmed = e.design.trim()
            val key = normalizeDesignKey(trimmed)
            if (key.isNotEmpty() && key !in seen) {
                seen[key] = trimmed
            }
        }
        invoices.forEach { inv ->
            itemsParser(inv.itemsJson).forEach { item ->
                val trimmed = item.name.trim()
                val key = normalizeDesignKey(trimmed)
                if (key.isNotEmpty() && key !in seen) {
                    seen[key] = trimmed
                }
            }
        }
        return seen.values.toList()
    }

    /**
     * Computes Overview totals, By Design breakdown, and filtered History entries.
     * - Cut = CUT entries
     * - Made = READY entries
     * - Sold = quantities from saved invoices + SOLD (locally sold) entries
     * - In stock = Made - Sold (can be negative -> shows warning)
     * - In progress = max(0, Cut - Made)
     */
    fun calculateReport(
        entries: List<PerformanceEntryEntity>,
        invoices: List<BillingInvoiceEntity>,
        filter: PerformanceDateFilter,
        todayIso: String = HisabCalculator.todayIso(),
        itemsParser: (String) -> List<InvoiceLineItem> = HisabCalculator::parseItems,
    ): PerformanceReport {
        val filteredEntries = entries.filter { matchesDateFilter(it.dateIso, filter, todayIso) }
        val filteredInvoices = invoices.filter { matchesDateFilter(it.dateIso, filter, todayIso) }

        var totalCut = 0.0
        var totalMade = 0.0
        var soldLocally = 0.0
        var soldFromInvoices = 0.0

        data class MutableAcc(
            var displayName: String,
            var cut: Double = 0.0,
            var made: Double = 0.0,
            var sold: Double = 0.0,
        )

        val map = LinkedHashMap<String, MutableAcc>()
        fun accFor(rawName: String): MutableAcc {
            val trimmed = rawName.trim().ifBlank { "Unnamed" }
            val key = normalizeDesignKey(trimmed).ifBlank { "unnamed" }
            return map.getOrPut(key) { MutableAcc(displayName = trimmed) }
        }

        for (e in filteredEntries) {
            val qty = HisabCalculator.round2(e.pieces.coerceAtLeast(0.0))
            if (qty <= 0.0) continue
            val acc = accFor(e.design)
            when (e.type) {
                PerformanceEntryType.CUT -> {
                    totalCut += qty
                    acc.cut += qty
                }
                PerformanceEntryType.READY -> {
                    totalMade += qty
                    acc.made += qty
                }
                PerformanceEntryType.SOLD -> {
                    soldLocally += qty
                    acc.sold += qty
                }
            }
        }

        for (inv in filteredInvoices) {
            val items = itemsParser(inv.itemsJson)
            if (items.isNotEmpty()) {
                for (item in items) {
                    val qty = HisabCalculator.round2(item.safeQty)
                    if (qty <= 0.0) continue
                    soldFromInvoices += qty
                    val acc = accFor(item.name.ifBlank { "Invoice Item" })
                    acc.sold += qty
                }
            } else if (inv.totalQty > 0.0) {
                val qty = HisabCalculator.round2(inv.totalQty)
                soldFromInvoices += qty
                val acc = accFor("Invoice Item")
                acc.sold += qty
            }
        }

        val rCut = HisabCalculator.round2(totalCut)
        val rMade = HisabCalculator.round2(totalMade)
        val rSoldInv = HisabCalculator.round2(soldFromInvoices)
        val rSoldLoc = HisabCalculator.round2(soldLocally)
        val rSold = HisabCalculator.round2(rSoldInv + rSoldLoc)
        val rInStock = HisabCalculator.normalizeZero(rMade - rSold)
        val rInProgress = HisabCalculator.normalizeZero((rCut - rMade).coerceAtLeast(0.0))

        val rows = map.entries
            .map { (key, acc) ->
                val c = HisabCalculator.round2(acc.cut)
                val m = HisabCalculator.round2(acc.made)
                val s = HisabCalculator.round2(acc.sold)
                val stock = HisabCalculator.normalizeZero(m - s)
                DesignPerformanceRow(
                    designKey = key,
                    displayName = acc.displayName,
                    cut = c,
                    made = m,
                    sold = s,
                    inStock = stock,
                )
            }
            .sortedWith(
                compareByDescending<DesignPerformanceRow> { it.cut + it.made + it.sold }
                    .thenBy { it.displayName.lowercase(Locale.US) }
            )

        return PerformanceReport(
            totalCut = rCut,
            totalMade = rMade,
            totalSold = rSold,
            soldFromInvoices = rSoldInv,
            soldLocally = rSoldLoc,
            inStock = rInStock,
            inProgress = rInProgress,
            byDesign = rows,
            filteredEntries = filteredEntries,
        )
    }

    /**
     * Checks whether saving a new/edited SOLD entry causes negative all-time stock for that design.
     */
    fun designInStockAllTime(
        designName: String,
        entries: List<PerformanceEntryEntity>,
        invoices: List<BillingInvoiceEntity>,
    ): Double {
        val targetKey = normalizeDesignKey(designName)
        if (targetKey.isEmpty()) return 0.0
        val report = calculateReport(entries, invoices, PerformanceDateFilter.ALL)
        return report.byDesign.firstOrNull { it.designKey == targetKey }?.inStock ?: 0.0
    }
}
