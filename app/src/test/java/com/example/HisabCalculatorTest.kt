package com.example

import com.example.data.local.BillingCustomerEntity
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.BillingPaymentEntity
import com.example.data.local.HisabBalanceKind
import com.example.data.local.HisabCalculator
import com.example.data.local.HisabEntryEntity
import com.example.data.local.HisabEntryType
import com.example.data.local.HisabPartyEntity
import com.example.data.local.InvoiceLineItem
import com.example.data.local.PartyType
import com.example.pdf.InvoiceCanvasRenderer
import com.example.pdf.InvoiceRenderModel
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.buildSemanticColors
import com.example.ui.theme.contrastRatio
import com.example.util.QrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HisabCalculatorTest {

    @Test
    fun billingCustomerDueAndSalesTotals_areAccurate() {
        val c1 = BillingCustomerEntity(id = 1L, name = "Amina Garments", phone = "9876543210")
        val c2 = BillingCustomerEntity(id = 2L, name = "Zoya House", phone = "9123456789")

        val invoices = listOf(
            BillingInvoiceEntity(
                id = 10L, invoiceNo = "001", dateIso = "2026-12-01",
                customerId = 1L, customerName = "Amina Garments",
                itemsJson = "[]", totalAmount = 15000.0, totalQty = 20.0,
            ),
            BillingInvoiceEntity(
                id = 11L, invoiceNo = "002", dateIso = "2026-12-02",
                customerId = 1L, customerName = "Amina Garments",
                itemsJson = "[]", totalAmount = 5000.0, totalQty = 8.0,
            ),
            BillingInvoiceEntity(
                id = 12L, invoiceNo = "003", dateIso = "2026-12-03",
                customerId = 2L, customerName = "Zoya House",
                itemsJson = "[]", totalAmount = 12500.50, totalQty = 15.0,
            ),
        )
        val payments = listOf(
            BillingPaymentEntity(id = 1L, customerId = 1L, dateIso = "2026-12-03", amount = 8500.0),
            BillingPaymentEntity(id = 2L, customerId = 2L, dateIso = "2026-12-04", amount = 12500.50),
        )

        val s1 = HisabCalculator.calculateBillingCustomerSummary(c1, invoices, payments)
        val s2 = HisabCalculator.calculateBillingCustomerSummary(c2, invoices, payments)

        assertEquals(20000.0, s1.totalBilled, 0.001)
        assertEquals(8500.0, s1.totalPaid, 0.001)
        assertEquals(11500.0, s1.dueAmount, 0.001)
        assertEquals(2, s1.invoiceCount)

        assertEquals(0.0, s2.dueAmount, 0.001)
        assertEquals(32500.50, HisabCalculator.calculateBillingTotalSales(invoices), 0.001)
        assertEquals(11500.0, HisabCalculator.calculateBillingTotalDue(listOf(c1, c2), invoices, payments), 0.001)
    }

    @Test
    fun invoiceLineItem_andTotals_handleDecimalsAndClampNegatives() {
        val items = listOf(
            InvoiceLineItem(name = "Pari Hit Abaya", qty = 12.0, rate = 650.0),
            InvoiceLineItem(name = "परी हिट कढ़ाई", qty = 2.5, rate = 810.5),
            InvoiceLineItem(name = "Invalid negative", qty = -5.0, rate = 100.0),
        )
        assertEquals(7800.0, items[0].lineAmount, 0.001)
        assertEquals(2026.25, items[1].lineAmount, 0.001)
        assertEquals(0.0, items[2].lineAmount, 0.001)
        assertEquals(14.5, HisabCalculator.calculateInvoiceQty(items), 0.001)
        assertEquals(9826.25, HisabCalculator.calculateInvoiceTotal(items), 0.001)
        assertEquals("007", HisabCalculator.padInvoiceNo(7))
    }

    @Test
    fun myHisab_signedLedgerRunningBalanceAndTotals_areAccurate() {
        val now = 1_750_000_000_000L
        val tenDaysAgo = now - 10L * 24L * 60L * 60L * 1000L

        val customer = HisabPartyEntity(
            id = 1L, name = "Noor Retail", partyType = PartyType.CUSTOMER,
            mobile = "9876500001", createdAt = tenDaysAgo,
        )
        val supplier = HisabPartyEntity(
            id = 2L, name = "Surat Fabric Mill", partyType = PartyType.SUPPLIER,
            mobile = "9876500002", createdAt = tenDaysAgo,
        )

        val custEntries = listOf(
            HisabEntryEntity(id = 1, partyId = 1L, entryType = HisabEntryType.GAVE, amount = 10000.0, dateIso = "2026-12-01", dateMillis = tenDaysAgo),
            HisabEntryEntity(id = 2, partyId = 1L, entryType = HisabEntryType.GOT, amount = 3500.0, dateIso = "2026-12-02", dateMillis = tenDaysAgo + 1000L),
        )
        val suppEntries = listOf(
            HisabEntryEntity(id = 3, partyId = 2L, entryType = HisabEntryType.GOT, amount = 12000.0, dateIso = "2026-12-08", dateMillis = now),
            HisabEntryEntity(id = 4, partyId = 2L, entryType = HisabEntryType.GAVE, amount = 4000.0, dateIso = "2026-12-08", dateMillis = now + 500L),
        )

        val custSummary = HisabCalculator.calculateHisabPartySummary(customer, custEntries, todayIsoDate = "2026-12-08")
        val suppSummary = HisabCalculator.calculateHisabPartySummary(supplier, suppEntries, todayIsoDate = "2026-12-08")

        assertEquals(HisabBalanceKind.TO_RECEIVE, custSummary.kind)
        assertEquals(6500.0, custSummary.netBalance, 0.001)
        assertTrue(HisabCalculator.isAlertOverdue(custSummary, thresholdDays = 7, nowMillis = now))

        assertEquals(HisabBalanceKind.TO_PAY, suppSummary.kind)
        assertEquals(-8000.0, suppSummary.netBalance, 0.001)
        assertEquals(8000.0, suppSummary.displayAmount, 0.001)
        assertFalse(HisabCalculator.isAlertOverdue(suppSummary, thresholdDays = 7, nowMillis = now))

        val totals = HisabCalculator.calculateHisabTotals(listOf(custSummary, suppSummary))
        assertEquals(6500.0, totals.totalReceivable, 0.001)
        assertEquals(8000.0, totals.totalPayable, 0.001)
        assertEquals(2, totals.partyCount)
        assertEquals(1, totals.todayCount)
        assertEquals(2, totals.pendingCount)

        val ledger = HisabCalculator.calculateHisabRunningLedger(custEntries)
        assertEquals(2, ledger.size)
        assertEquals(10000.0, ledger[0].runningBalance, 0.001)
        assertEquals(6500.0, ledger[1].runningBalance, 0.001)
    }

    @Test
    fun invoiceA4Layout_autoFitsAndNeverClipsFor1_10_60Items() {
        fun sampleModel(count: Int) = InvoiceRenderModel(
            invoiceNo = "001",
            dateIso = "2026-12-08",
            designId = "d1",
            colorId = "t3",
            sellerName = "Abaya House",
            sellerAddress = "Surat",
            sellerPhone = "9876543210",
            customerName = "Amina Traders",
            customerAddress = "Mumbai",
            items = List(count) { InvoiceLineItem("Item ${it + 1}", qty = 2.0, rate = 500.0) },
            totalQty = count * 2.0,
            totalAmount = count * 1000.0,
        )

        val f1 = InvoiceCanvasRenderer.computeRowFontSize(1)
        val f10 = InvoiceCanvasRenderer.computeRowFontSize(10)
        val f60 = InvoiceCanvasRenderer.computeRowFontSize(60)
        assertEquals(22f, f1, 0.01f)
        assertTrue(f10 in 11f..22f)
        assertEquals(11f, f60, 0.01f)

        val h1 = InvoiceCanvasRenderer.computeLogicalHeight(sampleModel(1))
        val h10 = InvoiceCanvasRenderer.computeLogicalHeight(sampleModel(10))
        val h60 = InvoiceCanvasRenderer.computeLogicalHeight(sampleModel(60))
        assertEquals(InvoiceCanvasRenderer.BASE_A4_HEIGHT, h1, 0.01f)
        assertTrue(h10 >= InvoiceCanvasRenderer.BASE_A4_HEIGHT)
        assertTrue("60 items must auto-extend past standard A4 height so nothing clips", h60 > InvoiceCanvasRenderer.BASE_A4_HEIGHT)
    }

    @Test
    fun allAppThemePresets_meetWcagAaTextContrast() {
        for (preset in AppThemePreset.entries) {
            for (dark in listOf(false, true)) {
                val c = buildSemanticColors(preset, dark)
                assertTrue("${preset.name} dark=$dark bg contrast", contrastRatio(c.background, c.onBackground) >= 4.5f)
                assertTrue("${preset.name} dark=$dark surface contrast", contrastRatio(c.surface, c.onSurface) >= 4.5f)
                assertTrue("${preset.name} dark=$dark primary contrast", contrastRatio(c.primary, c.onPrimary) >= 4.5f)
                assertTrue("${preset.name} dark=$dark accent contrast", contrastRatio(c.accent, c.onAccent) >= 4.5f)
                assertTrue("${preset.name} dark=$dark success contrast", contrastRatio(c.success, c.onSuccess) >= 4.5f)
                assertTrue("${preset.name} dark=$dark danger contrast", contrastRatio(c.danger, c.onDanger) >= 4.5f)
            }
        }
    }

    @Test
    fun qrCodeGenerator_encodesValidUpiMatrix() {
        val uri = "upi://pay?pa=abayabill@upi&pn=Abaya%20Bill&cu=INR"
        val matrix = QrCodeGenerator.encode(uri)
        assertNotNull(matrix)
        val m = matrix!!
        assertTrue("QR size must be at least Version 1 (21x21)", m.size >= 21)
        assertEquals(m.size, m.modules.size)
        // Top-left finder pattern corner must be dark (true)
        assertTrue(m.modules[0][0])
        assertTrue(m.modules[0][6])
        assertTrue(m.modules[6][0])
    }
}
