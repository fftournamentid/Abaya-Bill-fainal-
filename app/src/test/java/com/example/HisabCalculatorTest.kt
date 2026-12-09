package com.example

import androidx.compose.ui.graphics.Color
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerEntryType
import com.example.data.local.CustomerLedgerEntryEntity
import com.example.data.local.HisabCalculator
import com.example.data.local.InvoiceLineItem
import com.example.data.local.WorkerEntity
import com.example.data.local.WorkerPaymentEntity
import com.example.data.local.WorkerWorkEntryEntity
import com.example.pdf.InvoiceCanvasRenderer
import com.example.pdf.InvoiceRenderModel
import com.example.pdf.InvoiceTemplateRegistry
import com.example.ui.theme.AppAccent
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
    fun unifiedCustomerBalance_combinesOpeningInvoicesYouGaveAndYouGot() {
        val cust = CustomerEntity(
            id = 1L,
            name = "Zoya Boutique",
            mobile = "9876543210",
            openingBalance = 1000.0,
        )
        val invoices = listOf(
            BillingInvoiceEntity(
                id = 10L,
                invoiceNo = "AB-001",
                dateIso = "2026-05-01",
                customerId = 1L,
                customerName = "Zoya Boutique",
                totalAmount = 5000.0,
                totalQty = 10.0,
                createdAt = 100L,
            ),
        )
        val entries = listOf(
            CustomerLedgerEntryEntity(
                id = 20L,
                customerId = 1L,
                entryType = CustomerEntryType.GAVE,
                amount = 500.0,
                note = "Courier charges",
                dateIso = "2026-05-02",
                dateMillis = HisabCalculator.isoToMillis("2026-05-02"),
                createdAt = 200L,
            ),
            CustomerLedgerEntryEntity(
                id = 21L,
                customerId = 1L,
                entryType = CustomerEntryType.GOT,
                amount = 2500.0,
                note = "UPI",
                dateIso = "2026-05-03",
                dateMillis = HisabCalculator.isoToMillis("2026-05-03"),
                createdAt = 300L,
            ),
        )

        val summary = HisabCalculator.calculateCustomerSummary(cust, invoices, entries, todayIsoDate = "2026-05-03")
        // 1000 + 5000 + 500 - 2500 = 4000
        assertEquals(4000.0, summary.balance, 0.001)
        assertTrue(summary.isPending)
        assertTrue(summary.hasTodayActivity)

        val timeline = HisabCalculator.calculateCustomerTimeline(cust, invoices, entries)
        assertEquals(3, timeline.size)
        assertEquals(6000.0, timeline[0].runningBalance, 0.001)
        assertEquals(6500.0, timeline[1].runningBalance, 0.001)
        assertEquals(4000.0, timeline[2].runningBalance, 0.001)
    }

    @Test
    fun workerLedger_calculatesBalanceAdvanceAndMonthlyTotals() {
        val worker = WorkerEntity(
            id = 7L,
            name = "Imran Tailor",
            role = "Tailor",
            openingBalance = 200.0,
        )
        val works = listOf(
            WorkerWorkEntryEntity(
                id = 1L,
                workerId = 7L,
                pieceName = "Black Nida Abaya",
                pieces = 10.0,
                ratePerPiece = 150.0,
                amount = 1500.0,
                dateIso = "2026-05-04",
                dateMillis = HisabCalculator.isoToMillis("2026-05-04"),
                createdAt = 10L,
            ),
            WorkerWorkEntryEntity(
                id = 2L,
                workerId = 7L,
                pieceName = "Dubai Stone Abaya",
                pieces = 5.0,
                ratePerPiece = 200.0,
                amount = 1000.0,
                dateIso = "2026-04-20",
                dateMillis = HisabCalculator.isoToMillis("2026-04-20"),
                createdAt = 5L,
            ),
        )
        val payments = listOf(
            WorkerPaymentEntity(
                id = 1L,
                workerId = 7L,
                amount = 3000.0,
                note = "Advance cash",
                dateIso = "2026-05-05",
                dateMillis = HisabCalculator.isoToMillis("2026-05-05"),
                createdAt = 20L,
            ),
        )

        val summary = HisabCalculator.calculateWorkerSummary(worker, works, payments, todayIsoDate = "2026-05-05")
        // Earned = 200 + 1500 + 1000 = 2700; Paid = 3000 => Balance = -300 (Advance Rs 300)
        assertEquals(2700.0, summary.totalEarned, 0.001)
        assertEquals(3000.0, summary.totalPaid, 0.001)
        assertEquals(-300.0, summary.balanceToPay, 0.001)
        assertTrue(summary.isAdvance)
        assertFalse(summary.isPending)
        assertEquals(300.0, summary.absoluteBalance, 0.001)
        assertEquals(10.0, summary.piecesThisMonth, 0.001)
        assertEquals(3000.0, summary.paidThisMonth, 0.001)
        assertTrue(summary.hasTodayActivity)

        val timeline = HisabCalculator.calculateWorkerTimeline(worker, works, payments)
        assertEquals(3, timeline.size)
        assertEquals(1200.0, timeline[0].runningBalance, 0.001)
        assertEquals(2700.0, timeline[1].runningBalance, 0.001)
        assertEquals(-300.0, timeline[2].runningBalance, 0.001)
    }

    @Test
    fun invoicePrefixAndMonotonicNumbering_worksProperly() {
        assertEquals("001", HisabCalculator.formatInvoiceNumber("", 1))
        assertEquals("AB-042", HisabCalculator.formatInvoiceNumber("AB-", 42))
        assertEquals(42, HisabCalculator.extractNumericSuffix("AB-042"))
        assertEquals(125, HisabCalculator.extractNumericSuffix("INV125"))
    }

    @Test
    fun invoiceA4Layout_handlesSmallMediumAnd60ItemsWithoutOverflow() {
        fun modelWith(count: Int): InvoiceRenderModel {
            val items = List(count) { i -> InvoiceLineItem("Abaya #${i + 1}", 5.0, 950.0) }
            return InvoiceRenderModel(
                invoiceNo = "001",
                dateIso = "2026-05-05",
                designId = "d1",
                colorId = "c1",
                sellerName = "Noor Abaya Factory",
                sellerAddress = "Mumbai",
                sellerPhone = "9876543210",
                customerName = "Ayesha Garments",
                customerAddress = "Delhi",
                items = items,
                totalQty = HisabCalculator.calculateInvoiceQty(items),
                totalAmount = HisabCalculator.calculateInvoiceTotal(items),
            )
        }

        val h1 = InvoiceCanvasRenderer.computeLogicalHeight(modelWith(1))
        val h10 = InvoiceCanvasRenderer.computeLogicalHeight(modelWith(10))
        val h60 = InvoiceCanvasRenderer.computeLogicalHeight(modelWith(60))

        assertEquals(InvoiceCanvasRenderer.BASE_A4_HEIGHT, h1, 0.01f)
        assertEquals(InvoiceCanvasRenderer.BASE_A4_HEIGHT, h10, 0.01f)
        assertTrue("60 items should smoothly grow height beyond A4 base", h60 > InvoiceCanvasRenderer.BASE_A4_HEIGHT)
        assertTrue("Row font stays readable >= 11pt", InvoiceCanvasRenderer.computeRowFontSize(60) >= 11f)
    }

    @Test
    fun allSixAppAccents_passWcagAaContrastInLightAndDark() {
        for (accent in AppAccent.entries) {
            for (dark in listOf(false, true)) {
                val c = buildSemanticColors(accent = accent, isDark = dark)
                val primaryRatio = contrastRatio(c.onPrimary, c.primary)
                val surfaceRatio = contrastRatio(c.onSurface, c.surface)
                val successRatio = contrastRatio(c.onSuccess, c.success)
                val dangerRatio = contrastRatio(c.onDanger, c.danger)

                assertTrue("${accent.name} dark=$dark primary contrast=$primaryRatio", primaryRatio >= 4.5f)
                assertTrue("${accent.name} dark=$dark surface contrast=$surfaceRatio", surfaceRatio >= 4.5f)
                assertTrue("${accent.name} dark=$dark success contrast=$successRatio", successRatio >= 4.5f)
                assertTrue("${accent.name} dark=$dark danger contrast=$dangerRatio", dangerRatio >= 4.5f)
            }
        }
    }

    @Test
    fun allTwelveInvoicePalettesAndCustomColors_passWcagAaContrast() {
        assertEquals(12, InvoiceTemplateRegistry.presets.size)
        val allToCheck = InvoiceTemplateRegistry.presets +
            InvoiceTemplateRegistry.customSwatches.map { InvoiceTemplateRegistry.paletteFor(InvoiceTemplateRegistry.customColorId(it)) }

        for (pal in allToCheck) {
            val headerRatio = contrastRatio(Color(pal.headerText), Color(pal.headerBg))
            val thRatio = contrastRatio(Color(pal.tableHeadText), Color(pal.tableHeadBg))
            val totalRatio = contrastRatio(Color(pal.grandText), Color(pal.grandBg))
            val accentOnPageRatio = contrastRatio(Color(pal.amountAccent), Color(pal.pageBg))

            assertTrue("${pal.name} header contrast=$headerRatio", headerRatio >= 4.5f)
            assertTrue("${pal.name} table head contrast=$thRatio", thRatio >= 4.5f)
            assertTrue("${pal.name} grand total contrast=$totalRatio", totalRatio >= 4.5f)
            assertTrue("${pal.name} accent on page contrast=$accentOnPageRatio", accentOnPageRatio >= 4.5f)
        }
    }

    @Test
    fun upiQrGenerator_producesValidSquareMatrix() {
        val qr = QrCodeGenerator.encode("upi://pay?pa=abayabill@okicici&pn=Abaya%20Bill&cu=INR")
        assertNotNull("QR matrix should not be null", qr)
        val matrix = qr!!
        assertTrue("QR size >= 21", matrix.size >= 21)
        assertEquals(matrix.size, matrix.modules.size)
        assertEquals(matrix.size, matrix.modules[0].size)
        assertTrue("Top-left finder corner must be dark", matrix.modules[0][0])
    }
}
