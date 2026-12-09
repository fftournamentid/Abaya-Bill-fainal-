package com.example

import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerEntryType
import com.example.data.local.CustomerLedgerEntryEntity
import com.example.data.local.HisabCalculator
import com.example.data.local.InvoiceLineItem
import com.example.data.local.PerformanceCalculator
import com.example.data.local.PerformanceDateFilter
import com.example.data.local.PerformanceEntryEntity
import com.example.data.local.PerformanceEntryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HisabAndPerformanceTest {

    @Test
    fun customersTotals_pendingEqualsSumOfAllCustomerBalances() {
        val customers = listOf(
            // Customer 1: opening + invoice + You Gave - You Got = 1000 + 5000 + 400 - 2200 = +4200
            CustomerEntity(id = 1L, name = "Amina Boutique", openingBalance = 1000.0),
            // Customer 2: settled exactly to 0 -> 0 + 3000 - 3000 = 0
            CustomerEntity(id = 2L, name = "Noor Garments", openingBalance = 0.0),
            // Customer 3: advance paid (negative balance) -> 500 + 2000 - 3100 = -600
            CustomerEntity(id = 3L, name = "Sana Wholesale", openingBalance = 500.0),
            // Customer 4: opening balance only, no transactions -> +750
            CustomerEntity(id = 4L, name = "Farha Traders", openingBalance = 750.0),
        )

        val invoices = listOf(
            BillingInvoiceEntity(
                id = 101L,
                invoiceNo = "001",
                dateIso = "2026-12-09",
                customerId = 1L,
                customerName = "Amina Boutique",
                totalAmount = 5000.0,
                totalQty = 10.0,
                createdAt = 100L,
            ),
            BillingInvoiceEntity(
                id = 102L,
                invoiceNo = "002",
                dateIso = "2026-12-09",
                customerId = 2L,
                customerName = "Noor Garments",
                totalAmount = 3000.0,
                totalQty = 6.0,
                createdAt = 110L,
            ),
            BillingInvoiceEntity(
                id = 103L,
                invoiceNo = "003",
                dateIso = "2026-12-08",
                customerId = 3L,
                customerName = "Sana Wholesale",
                totalAmount = 2000.0,
                totalQty = 4.0,
                createdAt = 120L,
            ),
        )

        val entries = listOf(
            CustomerLedgerEntryEntity(
                id = 1L,
                customerId = 1L,
                entryType = CustomerEntryType.GAVE,
                amount = 400.0,
                note = "Transport",
                dateIso = "2026-12-09",
                dateMillis = HisabCalculator.isoToMillis("2026-12-09"),
                createdAt = 200L,
            ),
            CustomerLedgerEntryEntity(
                id = 2L,
                customerId = 1L,
                entryType = CustomerEntryType.GOT,
                amount = 2200.0,
                note = "UPI",
                dateIso = "2026-12-09",
                dateMillis = HisabCalculator.isoToMillis("2026-12-09"),
                createdAt = 210L,
            ),
            CustomerLedgerEntryEntity(
                id = 3L,
                customerId = 2L,
                entryType = CustomerEntryType.GOT,
                amount = 3000.0,
                note = "Cash",
                dateIso = "2026-12-09",
                dateMillis = HisabCalculator.isoToMillis("2026-12-09"),
                createdAt = 220L,
            ),
            CustomerLedgerEntryEntity(
                id = 4L,
                customerId = 3L,
                entryType = CustomerEntryType.GOT,
                amount = 3100.0,
                note = "Advance",
                dateIso = "2026-12-09",
                dateMillis = HisabCalculator.isoToMillis("2026-12-09"),
                createdAt = 230L,
            ),
        )

        val summaries = customers.map { c ->
            HisabCalculator.calculateCustomerSummary(c, invoices, entries, todayIsoDate = "2026-12-09")
        }

        // Per-customer checks
        val c1 = summaries[0]
        assertEquals(5400.0, c1.billed, 0.001)
        assertEquals(2200.0, c1.received, 0.001)
        assertEquals(4200.0, c1.pending, 0.001)
        assertEquals(c1.balance, c1.pending, 0.001)

        val c2 = summaries[1]
        assertEquals(3000.0, c2.billed, 0.001)
        assertEquals(3000.0, c2.received, 0.001)
        assertEquals(0.0, c2.pending, 0.001)

        val c3 = summaries[2]
        assertEquals(2000.0, c3.billed, 0.001)
        assertEquals(3100.0, c3.received, 0.001)
        assertEquals(-600.0, c3.pending, 0.001)

        val c4 = summaries[3]
        assertEquals(0.0, c4.billed, 0.001)
        assertEquals(0.0, c4.received, 0.001)
        assertEquals(750.0, c4.pending, 0.001)

        // Totals check: Pending = Opening + Billed - Received == sum of all customer balances
        val totals = HisabCalculator.calculateCustomersTotals(summaries)
        val sumOfCustomerBalances = HisabCalculator.normalizeZero(summaries.sumOf { it.balance })

        assertEquals(2250.0, totals.totalOpening, 0.001)
        assertEquals(10400.0, totals.totalBilled, 0.001)
        assertEquals(8300.0, totals.totalReceived, 0.001)
        assertEquals(4350.0, totals.totalPending, 0.001)
        assertEquals(
            "Pending must equal sum of all customer balances",
            sumOfCustomerBalances,
            totals.totalPending,
            0.001,
        )
        assertEquals(
            "Pending must equal totalOpening + totalBilled - totalReceived",
            HisabCalculator.normalizeZero(totals.totalOpening + totals.totalBilled - totals.totalReceived),
            totals.totalPending,
            0.001,
        )
        // Receivable (used on Home) sums only positive balances: 4200 + 750 = 4950
        assertEquals(4950.0, totals.totalReceivable, 0.001)
    }

    @Test
    fun performanceReport_aggregatesCutMadeSoldAndInvoicesIgnoringCaseAndSpaces() {
        val entries = listOf(
            PerformanceEntryEntity(
                id = 1L,
                type = PerformanceEntryType.CUT,
                design = "Dubai Abaya",
                pieces = 50.0,
                dateIso = "2026-12-09",
                dateMillis = HisabCalculator.isoToMillis("2026-12-09"),
            ),
            PerformanceEntryEntity(
                id = 2L,
                type = PerformanceEntryType.READY,
                design = "  dubai   abaya ",
                pieces = 35.0,
                dateIso = "2026-12-09",
                dateMillis = HisabCalculator.isoToMillis("2026-12-09"),
            ),
            PerformanceEntryEntity(
                id = 3L,
                type = PerformanceEntryType.SOLD,
                design = "DUBAIABAYA",
                pieces = 5.0,
                dateIso = "2026-12-09",
                dateMillis = HisabCalculator.isoToMillis("2026-12-09"),
                customerName = "Walk-in",
                amount = 4500.0,
            ),
            // Second design where Made > Cut -> In progress stays 0 (not negative)
            PerformanceEntryEntity(
                id = 4L,
                type = PerformanceEntryType.READY,
                design = "Nida Kaftan",
                pieces = 20.0,
                dateIso = "2026-12-09",
                dateMillis = HisabCalculator.isoToMillis("2026-12-09"),
            ),
        )

        val invoices = listOf(
            BillingInvoiceEntity(
                id = 10L,
                invoiceNo = "010",
                dateIso = "2026-12-09",
                customerName = "Amina Boutique",
                itemsJson = "MOCK_INV_1",
                totalAmount = 12000.0,
                totalQty = 12.0,
            ),
        )

        val parser: (String) -> List<InvoiceLineItem> = { raw ->
            if (raw == "MOCK_INV_1") {
                listOf(
                    InvoiceLineItem(name = "dubai abaya", qty = 10.0, rate = 1000.0),
                    InvoiceLineItem(name = "Nida Kaftan", qty = 2.0, rate = 1000.0),
                )
            } else {
                emptyList()
            }
        }

        val report = PerformanceCalculator.calculateReport(
            entries = entries,
            invoices = invoices,
            filter = PerformanceDateFilter.TODAY,
            todayIso = "2026-12-09",
            itemsParser = parser,
        )

        // Cut = 50, Made = 35 + 20 = 55, Sold = 5 (local) + 12 (invoices) = 17
        // In stock = 55 - 17 = 38, In progress = max(0, 50 - 55) = 0
        assertEquals(50.0, report.totalCut, 0.001)
        assertEquals(55.0, report.totalMade, 0.001)
        assertEquals(17.0, report.totalSold, 0.001)
        assertEquals(12.0, report.soldFromInvoices, 0.001)
        assertEquals(5.0, report.soldLocally, 0.001)
        assertEquals(38.0, report.inStock, 0.001)
        assertEquals(0.0, report.inProgress, 0.001)
        assertFalse(report.hasNegativeStock)

        // All variants of "Dubai Abaya" merged into one row + one row for "Nida Kaftan"
        assertEquals(2, report.byDesign.size)
        val dubai = report.byDesign.first { it.designKey == "dubaiabaya" }
        assertEquals(50.0, dubai.cut, 0.001)
        assertEquals(35.0, dubai.made, 0.001)
        assertEquals(15.0, dubai.sold, 0.001) // 5 local + 10 invoice
        assertEquals(20.0, dubai.inStock, 0.001)
        assertFalse(dubai.isNegativeStock)

        val kaftan = report.byDesign.first { it.designKey == "nidakaftan" }
        assertEquals(0.0, kaftan.cut, 0.001)
        assertEquals(20.0, kaftan.made, 0.001)
        assertEquals(2.0, kaftan.sold, 0.001)
        assertEquals(18.0, kaftan.inStock, 0.001)

        // Suggestions deduplicate ignoring case and spaces
        val suggestions = PerformanceCalculator.collectDesignSuggestions(entries, invoices, parser)
        assertEquals(2, suggestions.size)
    }

    @Test
    fun performanceReport_flagsNegativeStockWhenSoldExceedsMade() {
        val entries = listOf(
            PerformanceEntryEntity(
                id = 1L,
                type = PerformanceEntryType.CUT,
                design = "Umbrella Abaya",
                pieces = 15.0,
                dateIso = "2026-12-09",
                dateMillis = HisabCalculator.isoToMillis("2026-12-09"),
            ),
            PerformanceEntryEntity(
                id = 2L,
                type = PerformanceEntryType.READY,
                design = "Umbrella Abaya",
                pieces = 5.0,
                dateIso = "2026-12-09",
                dateMillis = HisabCalculator.isoToMillis("2026-12-09"),
            ),
            PerformanceEntryEntity(
                id = 3L,
                type = PerformanceEntryType.SOLD,
                design = "umbrella abaya",
                pieces = 9.0,
                dateIso = "2026-12-09",
                dateMillis = HisabCalculator.isoToMillis("2026-12-09"),
            ),
        )

        val report = PerformanceCalculator.calculateReport(
            entries = entries,
            invoices = emptyList(),
            filter = PerformanceDateFilter.ALL,
            todayIso = "2026-12-09",
        )

        assertEquals(10.0, report.inProgress, 0.001) // max(0, 15 - 5)
        assertEquals(-4.0, report.inStock, 0.001)    // 5 - 9
        assertTrue(report.hasNegativeStock)
        assertTrue(report.byDesign.single().isNegativeStock)
    }

    @Test
    fun performanceReport_dateFiltersPartitionTodayWeekMonthAndAll() {
        // 2026-12-09 is a Wednesday -> week is Monday 2026-12-07 .. Sunday 2026-12-13
        val today = "2026-12-09"
        assertEquals("2026-12-07" to "2026-12-13", PerformanceCalculator.weekRangeIso(today))

        val entries = listOf(
            PerformanceEntryEntity(id = 1L, type = PerformanceEntryType.CUT, design = "A", pieces = 10.0, dateIso = "2026-12-09", dateMillis = 1L), // Today
            PerformanceEntryEntity(id = 2L, type = PerformanceEntryType.CUT, design = "A", pieces = 20.0, dateIso = "2026-12-07", dateMillis = 2L), // Same week
            PerformanceEntryEntity(id = 3L, type = PerformanceEntryType.CUT, design = "A", pieces = 30.0, dateIso = "2026-12-02", dateMillis = 3L), // Same month, earlier week
            PerformanceEntryEntity(id = 4L, type = PerformanceEntryType.CUT, design = "A", pieces = 40.0, dateIso = "2026-11-25", dateMillis = 4L), // Previous month
        )

        assertEquals(10.0, PerformanceCalculator.calculateReport(entries, emptyList(), PerformanceDateFilter.TODAY, today).totalCut, 0.001)
        assertEquals(30.0, PerformanceCalculator.calculateReport(entries, emptyList(), PerformanceDateFilter.THIS_WEEK, today).totalCut, 0.001)
        assertEquals(60.0, PerformanceCalculator.calculateReport(entries, emptyList(), PerformanceDateFilter.THIS_MONTH, today).totalCut, 0.001)
        assertEquals(100.0, PerformanceCalculator.calculateReport(entries, emptyList(), PerformanceDateFilter.ALL, today).totalCut, 0.001)
    }
}
