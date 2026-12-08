package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.HisabBalanceKind
import com.example.data.local.HisabCalculator
import com.example.data.local.HisabEntryType
import com.example.data.local.HisabLedgerRow
import com.example.data.local.HisabPartySummary
import com.example.data.local.InvoiceLineItem
import com.example.data.local.PartyType
import com.example.data.prefs.BusinessDetails
import com.example.ui.theme.contrastingAndroidColor
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class InvoiceRenderModel(
    val invoiceNo: String,
    val dateIso: String,
    val designId: String,
    val colorId: String,
    val sellerName: String,
    val sellerAddress: String,
    val sellerPhone: String,
    val customerName: String,
    val customerAddress: String,
    val items: List<InvoiceLineItem>,
    val totalQty: Double,
    val totalAmount: Double,
) {
    companion object {
        fun from(invoice: BillingInvoiceEntity, business: BusinessDetails): InvoiceRenderModel {
            val items = HisabCalculator.parseItems(invoice.itemsJson)
            return InvoiceRenderModel(
                invoiceNo = invoice.invoiceNo,
                dateIso = invoice.dateIso,
                designId = invoice.designId,
                colorId = invoice.colorId,
                sellerName = invoice.sellerName.ifBlank { business.name.ifBlank { "—" } },
                sellerAddress = business.address,
                sellerPhone = business.phone,
                customerName = invoice.customerName.ifBlank { "—" },
                customerAddress = invoice.customerAddress,
                items = items,
                totalQty = invoice.totalQty,
                totalAmount = invoice.totalAmount,
            )
        }
    }
}

/**
 * Unified A4 logical-canvas renderer (794 x 1123+, auto-extending when rows exceed 11px minimum).
 * Used identically for:
 *  1) Live Invoice Preview in Compose
 *  2) Live uncropped A4 Design/Color Thumbnails (scaled by cellWidth / 794f)
 *  3) Native vector A4 PDF generation with embedded Noto Sans Devanagari font
 */
object InvoiceCanvasRenderer {

    const val LOGICAL_WIDTH = 794f
    const val BASE_A4_HEIGHT = 1123f

    @Volatile
    private var cachedDevanagari: Typeface? = null

    fun devanagariTypeface(context: Context): Typeface {
        return cachedDevanagari ?: runCatching {
            ResourcesCompat.getFont(context, R.font.noto_sans_devanagari)
        }.getOrNull()?.also { cachedDevanagari = it } ?: Typeface.SANS_SERIF
    }

    /**
     * Auto-fits row font size between 22px (few rows) and 11px (many rows).
     */
    fun computeRowFontSize(itemCount: Int): Float {
        val n = max(itemCount, 1)
        return (470f / (n * 2.45f)).coerceIn(11f, 22f)
    }

    /**
     * Computes exact logical page height (>= 1123f). Never clips rows even with 60+ items.
     */
    fun computeLogicalHeight(model: InvoiceRenderModel): Float {
        val rowFontSize = computeRowFontSize(model.items.size)
        val rowHeight = rowFontSize * 2.25f
        val headerHeight = when (model.designId) {
            "d4" -> 196f
            "d6" -> 158f
            else -> 148f
        }
        val billBoxHeight = 112f
        val tableHeaderHeight = 46f
        val rowsHeight = max(model.items.size, 1) * rowHeight
        val totalsAndFooterHeight = 230f
        val contentNeeded = headerHeight + 30f + billBoxHeight + 28f + tableHeaderHeight + rowsHeight + totalsAndFooterHeight
        return max(BASE_A4_HEIGHT, contentNeeded)
    }

    fun drawInvoice(
        canvas: Canvas,
        model: InvoiceRenderModel,
        baseTypeface: Typeface,
    ) {
        val p = InvoiceTemplateRegistry.paletteFor(model.colorId)
        val design = model.designId
        val logicalHeight = computeLogicalHeight(model)
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

        val margin = if (design == "d5") 60f else 48f
        val rightEdge = LOGICAL_WIDTH - 48f
        val contentWidth = rightEdge - margin

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        fun textPaint(
            color: Int,
            size: Float,
            bold: Boolean = false,
            align: Paint.Align = Paint.Align.LEFT,
        ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = size
            this.typeface = if (bold) boldTypeface else baseTypeface
            this.textAlign = align
        }

        // Page background + subtle frame border
        fillPaint.color = p.pageBg
        canvas.drawRect(0f, 0f, LOGICAL_WIDTH, logicalHeight, fillPaint)
        strokePaint.color = p.frameColor
        strokePaint.strokeWidth = 6f
        canvas.drawRect(3f, 3f, LOGICAL_WIDTH - 3f, logicalHeight - 3f, strokePaint)

        // Side Stripe (d5)
        if (design == "d5") {
            fillPaint.color = p.accentStrip
            canvas.drawRect(0f, 0f, 34f, logicalHeight, fillPaint)
        }

        val sellerSub = listOf(
            model.sellerAddress,
            model.sellerPhone.takeIf { it.isNotBlank() }?.let { "Tel: $it" }
        ).filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")

        var y: Float

        // ---- HEADER (6 distinct structural designs) ----
        when (design) {
            "d2" -> {
                // Minimal Clean: white page, colored title, thin accent line
                val titleColor = p.amountAccent
                val mutedOnPage = Color.argb(175, Color.red(p.pageText), Color.green(p.pageText), Color.blue(p.pageText))
                canvas.drawText(ellipsize(model.sellerName, 24), margin, 82f, textPaint(titleColor, 34f, true))
                if (sellerSub.isNotBlank()) {
                    canvas.drawText(ellipsize(sellerSub, 44), margin, 110f, textPaint(mutedOnPage, 15f))
                }
                canvas.drawText("INVOICE", rightEdge, 78f, textPaint(titleColor, 36f, true, Paint.Align.RIGHT))
                canvas.drawText("#${model.invoiceNo}", rightEdge, 106f, textPaint(titleColor, 20f, true, Paint.Align.RIGHT))
                canvas.drawText("Date: ${model.dateIso}", rightEdge, 128f, textPaint(mutedOnPage, 15f, false, Paint.Align.RIGHT))
                fillPaint.color = titleColor
                canvas.drawRect(margin, 144f, rightEdge, 147f, fillPaint)
                y = 172f
            }

            "d3" -> {
                // Split Header: 58% colored left (seller), 42% page right (invoice)
                val splitX = LOGICAL_WIDTH * 0.58f
                fillPaint.color = p.headerBg
                canvas.drawRect(0f, 0f, splitX, 144f, fillPaint)
                canvas.drawText(ellipsize(model.sellerName, 19), margin, 74f, textPaint(p.headerText, 32f, true))
                if (sellerSub.isNotBlank()) {
                    canvas.drawText(ellipsize(sellerSub, 34), margin, 104f, textPaint(p.headerSubText, 15f))
                }
                val mutedOnPage = Color.argb(175, Color.red(p.pageText), Color.green(p.pageText), Color.blue(p.pageText))
                canvas.drawText("INVOICE", rightEdge, 72f, textPaint(p.amountAccent, 36f, true, Paint.Align.RIGHT))
                canvas.drawText("#${model.invoiceNo}", rightEdge, 102f, textPaint(p.amountAccent, 21f, true, Paint.Align.RIGHT))
                canvas.drawText("Date: ${model.dateIso}", rightEdge, 126f, textPaint(mutedOnPage, 15f, false, Paint.Align.RIGHT))
                fillPaint.color = p.accentStrip
                canvas.drawRect(0f, 144f, LOGICAL_WIDTH, 144f + p.stripHeight, fillPaint)
                y = 144f + p.stripHeight + 26f
            }

            "d4" -> {
                // Centered Pill: centered header with pill INVOICE badge
                fillPaint.color = p.headerBg
                canvas.drawRect(0f, 0f, LOGICAL_WIDTH, 190f, fillPaint)
                val cx = LOGICAL_WIDTH / 2f
                canvas.drawText(ellipsize(model.sellerName, 26), cx, 58f, textPaint(p.headerText, 34f, true, Paint.Align.CENTER))
                if (sellerSub.isNotBlank()) {
                    canvas.drawText(ellipsize(sellerSub, 56), cx, 84f, textPaint(p.headerSubText, 15f, false, Paint.Align.CENTER))
                }
                val pillRect = RectF(cx - 108f, 100f, cx + 108f, 140f)
                fillPaint.color = p.accentStrip
                canvas.drawRoundRect(pillRect, 20f, 20f, fillPaint)
                val pillTextColor = contrastingAndroidColor(p.accentStrip)
                canvas.drawText("INVOICE", cx, 129f, textPaint(pillTextColor, 24f, true, Paint.Align.CENTER))
                canvas.drawText("#${model.invoiceNo}  •  Date: ${model.dateIso}", cx, 168f, textPaint(p.headerSubText, 16f, true, Paint.Align.CENTER))
                y = 216f
            }

            "d5" -> {
                // Side Stripe: white header with colored text and bottom accent border
                val titleColor = p.amountAccent
                val mutedOnPage = Color.argb(175, Color.red(p.pageText), Color.green(p.pageText), Color.blue(p.pageText))
                canvas.drawText(ellipsize(model.sellerName, 22), margin, 74f, textPaint(titleColor, 34f, true))
                if (sellerSub.isNotBlank()) {
                    canvas.drawText(ellipsize(sellerSub, 40), margin, 104f, textPaint(mutedOnPage, 15f))
                }
                canvas.drawText("INVOICE", rightEdge, 72f, textPaint(titleColor, 36f, true, Paint.Align.RIGHT))
                canvas.drawText("#${model.invoiceNo}", rightEdge, 102f, textPaint(titleColor, 20f, true, Paint.Align.RIGHT))
                canvas.drawText("Date: ${model.dateIso}", rightEdge, 126f, textPaint(mutedOnPage, 15f, false, Paint.Align.RIGHT))
                fillPaint.color = p.accentStrip
                canvas.drawRect(34f, 144f, LOGICAL_WIDTH, 148f, fillPaint)
                y = 174f
            }

            "d6" -> {
                // Rounded Card: colored seller card on left, invoice info on right
                val cardRect = RectF(margin, 32f, margin + contentWidth * 0.62f, 142f)
                fillPaint.color = p.headerBg
                canvas.drawRoundRect(cardRect, 16f, 16f, fillPaint)
                canvas.drawText(ellipsize(model.sellerName, 20), cardRect.left + 24f, cardRect.top + 52f, textPaint(p.headerText, 30f, true))
                if (sellerSub.isNotBlank()) {
                    canvas.drawText(ellipsize(sellerSub, 34), cardRect.left + 24f, cardRect.top + 82f, textPaint(p.headerSubText, 14f))
                }
                val mutedOnPage = Color.argb(175, Color.red(p.pageText), Color.green(p.pageText), Color.blue(p.pageText))
                canvas.drawText("INVOICE", rightEdge, 72f, textPaint(p.amountAccent, 36f, true, Paint.Align.RIGHT))
                canvas.drawText("#${model.invoiceNo}", rightEdge, 104f, textPaint(p.amountAccent, 21f, true, Paint.Align.RIGHT))
                canvas.drawText("Date: ${model.dateIso}", rightEdge, 130f, textPaint(mutedOnPage, 15f, false, Paint.Align.RIGHT))
                y = 168f
            }

            else -> {
                // d1: Classic Band
                fillPaint.color = p.headerBg
                canvas.drawRect(0f, 0f, LOGICAL_WIDTH, 144f, fillPaint)
                canvas.drawText(ellipsize(model.sellerName, 22), margin, 74f, textPaint(p.headerText, 34f, true))
                if (sellerSub.isNotBlank()) {
                    canvas.drawText(ellipsize(sellerSub, 42), margin, 104f, textPaint(p.headerSubText, 16f))
                }
                canvas.drawText("INVOICE", rightEdge, 70f, textPaint(p.headerText, 36f, true, Paint.Align.RIGHT))
                canvas.drawText("#${model.invoiceNo}", rightEdge, 100f, textPaint(p.invoiceNoColor, 21f, true, Paint.Align.RIGHT))
                canvas.drawText("Date: ${model.dateIso}", rightEdge, 124f, textPaint(p.headerSubText, 15f, false, Paint.Align.RIGHT))
                fillPaint.color = p.accentStrip
                canvas.drawRect(0f, 144f, LOGICAL_WIDTH, 144f + p.stripHeight, fillPaint)
                y = 144f + p.stripHeight + 26f
            }
        }

        // ---- BILL FROM / BILL TO BOXES ----
        val boxHeight = 104f
        val halfW = contentWidth / 2f
        val labelColor = Color.argb(170, Color.red(p.pageText), Color.green(p.pageText), Color.blue(p.pageText))
        val subTextColor = Color.argb(210, Color.red(p.pageText), Color.green(p.pageText), Color.blue(p.pageText))

        when (design) {
            "d2" -> {
                // Borderless minimal two-column layout
                canvas.drawText("BILL FROM", margin, y + 18f, textPaint(labelColor, 13f, true))
                canvas.drawText(ellipsize(model.sellerName, 22), margin, y + 48f, textPaint(p.amountAccent, 24f, true))
                if (sellerSub.isNotBlank()) {
                    canvas.drawText(ellipsize(sellerSub, 34), margin, y + 74f, textPaint(subTextColor, 15f))
                }
                canvas.drawText("BILL TO", rightEdge, y + 18f, textPaint(labelColor, 13f, true, Paint.Align.RIGHT))
                canvas.drawText(ellipsize(model.customerName, 22), rightEdge, y + 48f, textPaint(p.amountAccent, 24f, true, Paint.Align.RIGHT))
                if (model.customerAddress.isNotBlank()) {
                    canvas.drawText(ellipsize(model.customerAddress, 34), rightEdge, y + 74f, textPaint(subTextColor, 15f, false, Paint.Align.RIGHT))
                }
            }

            "d3" -> {
                // Two separate bordered cards
                val gap = 16f
                val cardW = (contentWidth - gap) / 2f
                val leftRect = RectF(margin, y, margin + cardW, y + boxHeight)
                val rightRect = RectF(margin + cardW + gap, y, rightEdge, y + boxHeight)
                fillPaint.color = p.boxBg
                strokePaint.color = p.boxBorder
                strokePaint.strokeWidth = 2f
                canvas.drawRoundRect(leftRect, 12f, 12f, fillPaint)
                canvas.drawRoundRect(leftRect, 12f, 12f, strokePaint)
                canvas.drawRoundRect(rightRect, 12f, 12f, fillPaint)
                canvas.drawRoundRect(rightRect, 12f, 12f, strokePaint)

                canvas.drawText("BILL FROM", leftRect.left + 18f, leftRect.top + 26f, textPaint(labelColor, 13f, true))
                canvas.drawText(ellipsize(model.sellerName, 20), leftRect.left + 18f, leftRect.top + 56f, textPaint(p.amountAccent, 22f, true))
                if (sellerSub.isNotBlank()) {
                    canvas.drawText(ellipsize(sellerSub, 30), leftRect.left + 18f, leftRect.top + 82f, textPaint(subTextColor, 14f))
                }
                canvas.drawText("BILL TO", rightRect.left + 18f, rightRect.top + 26f, textPaint(labelColor, 13f, true))
                canvas.drawText(ellipsize(model.customerName, 20), rightRect.left + 18f, rightRect.top + 56f, textPaint(p.amountAccent, 22f, true))
                if (model.customerAddress.isNotBlank()) {
                    canvas.drawText(ellipsize(model.customerAddress, 30), rightRect.left + 18f, rightRect.top + 82f, textPaint(subTextColor, 14f))
                }
            }

            else -> {
                // Single unified bordered box split cleanly in the middle
                val boxRect = RectF(margin, y, rightEdge, y + boxHeight)
                fillPaint.color = p.boxBg
                strokePaint.color = p.boxBorder
                strokePaint.strokeWidth = 2f
                canvas.drawRoundRect(boxRect, 12f, 12f, fillPaint)
                canvas.drawRoundRect(boxRect, 12f, 12f, strokePaint)
                canvas.drawLine(margin + halfW, y, margin + halfW, y + boxHeight, strokePaint)

                canvas.drawText("BILL FROM", margin + 18f, y + 26f, textPaint(labelColor, 13f, true))
                canvas.drawText(ellipsize(model.sellerName, 20), margin + 18f, y + 56f, textPaint(p.amountAccent, 22f, true))
                if (sellerSub.isNotBlank()) {
                    canvas.drawText(ellipsize(sellerSub, 30), margin + 18f, y + 82f, textPaint(subTextColor, 14f))
                }
                val rightX = margin + halfW + 18f
                canvas.drawText("BILL TO", rightX, y + 26f, textPaint(labelColor, 13f, true))
                canvas.drawText(ellipsize(model.customerName, 20), rightX, y + 56f, textPaint(p.amountAccent, 22f, true))
                if (model.customerAddress.isNotBlank()) {
                    canvas.drawText(ellipsize(model.customerAddress, 30), rightX, y + 82f, textPaint(subTextColor, 14f))
                }
            }
        }

        y += boxHeight + 26f

        // ---- ITEMS TABLE ----
        val colNameX = margin + 12f
        val colQtyX = margin + contentWidth * 0.49f
        val colPriceX = margin + contentWidth * 0.72f
        val colAmtX = rightEdge - 12f

        val thHeight = 44f
        when (design) {
            "d2" -> {
                // Minimal Clean: no fill, colored header text + bottom border
                val thTextPaint = textPaint(p.amountAccent, 14f, true)
                val thCenter = textPaint(p.amountAccent, 14f, true, Paint.Align.CENTER)
                val thRight = textPaint(p.amountAccent, 14f, true, Paint.Align.RIGHT)
                canvas.drawText("PRODUCT NAME", colNameX, y + 28f, thTextPaint)
                canvas.drawText("QTY", colQtyX, y + 28f, thCenter)
                canvas.drawText("PRICE (₹)", colPriceX, y + 28f, thRight)
                canvas.drawText("AMOUNT (₹)", colAmtX, y + 28f, thRight)
                fillPaint.color = p.amountAccent
                canvas.drawRect(margin, y + thHeight - 2f, rightEdge, y + thHeight, fillPaint)
            }
            "d4" -> {
                // Centered Pill: rounded table header bar
                fillPaint.color = p.tableHeadBg
                canvas.drawRoundRect(RectF(margin, y, rightEdge, y + thHeight), 10f, 10f, fillPaint)
                drawTableHeaderLabels(canvas, p.tableHeadText, colNameX, colQtyX, colPriceX, colAmtX, y + 28f, boldTypeface)
            }
            "d5" -> {
                // Side Stripe: accent left border on table header
                fillPaint.color = p.tableHeadBg
                canvas.drawRect(margin, y, rightEdge, y + thHeight, fillPaint)
                fillPaint.color = p.accentStrip
                canvas.drawRect(margin, y, margin + 6f, y + thHeight, fillPaint)
                drawTableHeaderLabels(canvas, p.tableHeadText, colNameX + 4f, colQtyX, colPriceX, colAmtX, y + 28f, boldTypeface)
            }
            else -> {
                fillPaint.color = p.tableHeadBg
                canvas.drawRect(margin, y, rightEdge, y + thHeight, fillPaint)
                if (design == "d3") {
                    strokePaint.color = p.boxBorder
                    strokePaint.strokeWidth = 1f
                    canvas.drawRect(margin, y, rightEdge, y + thHeight, strokePaint)
                }
                drawTableHeaderLabels(canvas, p.tableHeadText, colNameX, colQtyX, colPriceX, colAmtX, y + 28f, boldTypeface)
            }
        }

        y += thHeight

        val rowFontSize = computeRowFontSize(model.items.size)
        val rowHeight = rowFontSize * 2.25f
        val namePaint = textPaint(p.pageText, rowFontSize, false, Paint.Align.LEFT)
        val serialPaint = textPaint(Color.argb(155, Color.red(p.pageText), Color.green(p.pageText), Color.blue(p.pageText)), rowFontSize * 0.9f, false, Paint.Align.LEFT)
        val qtyPaint = textPaint(p.pageText, rowFontSize, false, Paint.Align.CENTER)
        val pricePaint = textPaint(p.pageText, rowFontSize, false, Paint.Align.RIGHT)
        val amtPaint = textPaint(p.amountAccent, rowFontSize, true, Paint.Align.RIGHT)

        val dashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.boxBorder
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }
        val rowLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (design == "d3") p.boxBorder else p.lineColor
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        model.items.forEachIndexed { idx, item ->
            val useZebra = idx % 2 == 1 && design != "d2" && design != "d6"
            if (useZebra) {
                fillPaint.color = p.zebraBg
                canvas.drawRect(margin, y, rightEdge, y + rowHeight, fillPaint)
            }

            val baseline = y + rowHeight * 0.68f
            val serialStr = "${idx + 1}."
            val serialW = max(28f, rowFontSize * 1.85f)
            canvas.drawText(serialStr, colNameX, baseline, serialPaint)
            canvas.drawText(ellipsize(item.name.ifBlank { "—" }, 28), colNameX + serialW, baseline, namePaint)
            canvas.drawText(HisabCalculator.formatQty(item.safeQty), colQtyX, baseline, qtyPaint)
            canvas.drawText(HisabCalculator.formatNumberIn(item.safeRate), colPriceX, baseline, pricePaint)
            canvas.drawText(HisabCalculator.formatNumberIn(item.lineAmount), colAmtX, baseline, amtPaint)

            if (design == "d6") {
                canvas.drawLine(margin, y + rowHeight, rightEdge, y + rowHeight, dashedPaint)
            } else if (design == "d3") {
                canvas.drawRect(margin, y, rightEdge, y + rowHeight, rowLinePaint)
                canvas.drawLine(margin + contentWidth * 0.40f, y, margin + contentWidth * 0.40f, y + rowHeight, rowLinePaint)
                canvas.drawLine(margin + contentWidth * 0.58f, y, margin + contentWidth * 0.58f, y + rowHeight, rowLinePaint)
                canvas.drawLine(margin + contentWidth * 0.76f, y, margin + contentWidth * 0.76f, y + rowHeight, rowLinePaint)
            } else {
                canvas.drawLine(margin, y + rowHeight, rightEdge, y + rowHeight, rowLinePaint)
            }
            y += rowHeight
        }

        // ---- TOTALS BOX & FOOTER (anchored cleanly near bottom of single A4 page) ----
        val footerHeight = 76f
        val totalsHeight = 104f
        val bottomAnchor = logicalHeight - 38f
        val totalsTop = max(y + 22f, bottomAnchor - footerHeight - 32f - totalsHeight)

        val fullWidthTotals = design == "d3" || design == "d4" || design == "d6"
        val totalsLeft = if (fullWidthTotals) margin else rightEdge - contentWidth * 0.56f
        val totalsRect = RectF(totalsLeft, totalsTop, rightEdge, totalsTop + totalsHeight)

        if (design == "d2") {
            canvas.drawText("Total Qty", totalsLeft + 10f, totalsTop + 30f, textPaint(p.pageText, 18f))
            canvas.drawText("${HisabCalculator.formatQty(model.totalQty)} pcs", rightEdge - 10f, totalsTop + 30f, textPaint(p.pageText, 18f, true, Paint.Align.RIGHT))
            fillPaint.color = p.amountAccent
            canvas.drawRect(totalsLeft, totalsTop + 44f, rightEdge, totalsTop + 47f, fillPaint)
            canvas.drawText("TOTAL AMOUNT", totalsLeft + 10f, totalsTop + 82f, textPaint(p.amountAccent, 18f, true))
            canvas.drawText(HisabCalculator.formatInr(model.totalAmount), rightEdge - 10f, totalsTop + 85f, textPaint(p.amountAccent, 28f, true, Paint.Align.RIGHT))
        } else {
            val radius = if (design == "d6") 16f else 12f
            fillPaint.color = p.pageBg
            canvas.drawRoundRect(totalsRect, radius, radius, fillPaint)

            // Top qty row
            canvas.drawText("Total Qty", totalsRect.left + 18f, totalsRect.top + 30f, textPaint(p.pageText, 17f))
            canvas.drawText("${HisabCalculator.formatQty(model.totalQty)} pcs", totalsRect.right - 18f, totalsRect.top + 30f, textPaint(p.pageText, 17f, true, Paint.Align.RIGHT))

            // Grand total bar
            val grandRect = RectF(totalsRect.left, totalsRect.top + 46f, totalsRect.right, totalsRect.bottom)
            fillPaint.color = p.grandBg
            canvas.drawRoundRect(grandRect, if (design == "d6") 14f else 10f, if (design == "d6") 14f else 10f, fillPaint)
            canvas.drawText("TOTAL AMOUNT", grandRect.left + 18f, grandRect.top + 37f, textPaint(p.grandText, 18f, true))
            canvas.drawText(HisabCalculator.formatInr(model.totalAmount), grandRect.right - 18f, grandRect.top + 39f, textPaint(p.grandText, 28f, true, Paint.Align.RIGHT))

            strokePaint.color = p.boxBorder
            strokePaint.strokeWidth = 2f
            canvas.drawRoundRect(totalsRect, radius, radius, strokePaint)
        }

        // ---- FOOTER & SIGNATURE ----
        val footerY = bottomAnchor
        canvas.drawText("Thank you for your business.", margin, footerY, textPaint(p.pageText, 16f))
        val sigLineStart = rightEdge - 240f
        strokePaint.color = p.boxBorder
        strokePaint.strokeWidth = 2f
        canvas.drawLine(sigLineStart, footerY - 40f, rightEdge, footerY - 40f, strokePaint)
        canvas.drawText("AUTHORIZED SIGNATURE", rightEdge, footerY - 22f, textPaint(labelColor, 12f, true, Paint.Align.RIGHT))
        canvas.drawText(ellipsize(model.sellerName, 26), rightEdge, footerY, textPaint(p.amountAccent, 18f, true, Paint.Align.RIGHT))
    }

    private fun drawTableHeaderLabels(
        canvas: Canvas,
        textColor: Int,
        nameX: Float,
        qtyX: Float,
        priceX: Float,
        amtX: Float,
        baselineY: Float,
        boldTypeface: Typeface,
    ) {
        val left = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = textColor; textSize = 14f; typeface = boldTypeface; textAlign = Paint.Align.LEFT }
        val center = Paint(left).apply { textAlign = Paint.Align.CENTER }
        val right = Paint(left).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("PRODUCT NAME", nameX, baselineY, left)
        canvas.drawText("QTY", qtyX, baselineY, center)
        canvas.drawText("PRICE (₹)", priceX, baselineY, right)
        canvas.drawText("AMOUNT (₹)", amtX, baselineY, right)
    }

    private fun ellipsize(text: String, maxChars: Int): String {
        return if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
    }

    // ---- Native PDF Exports (Invoice + My Hisab Statement) ----

    fun exportInvoicePdf(
        context: Context,
        model: InvoiceRenderModel,
    ): File {
        val logicalHeight = computeLogicalHeight(model)
        val scale = 595f / LOGICAL_WIDTH // Standard A4 width in PDF points (210mm = 595pt)
        val pdfW = 595
        val pdfH = (logicalHeight * scale).roundToInt().coerceAtLeast(842)

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pdfW, pdfH, 1).create())
        page.canvas.save()
        page.canvas.scale(scale, scale)
        drawInvoice(page.canvas, model, devanagariTypeface(context))
        page.canvas.restore()
        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val out = File(dir, "Invoice-${model.invoiceNo.ifBlank { "Bill" }}.pdf")
        FileOutputStream(out).use { doc.writeTo(it) }
        doc.close()
        return out
    }

    fun exportHisabStatementPdf(
        context: Context,
        business: BusinessDetails,
        summary: HisabPartySummary,
        rows: List<HisabLedgerRow>,
    ): File {
        val tf = devanagariTypeface(context)
        val boldTf = Typeface.create(tf, Typeface.BOLD)
        val pageW = 595
        val pageH = 842
        val margin = 36f

        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var canvas = page.canvas

        val green = 0xFF059669.toInt()
        val red = 0xFFE11D48.toInt()
        val headerBg = 0xFF0F1626.toInt()
        val borderColor = 0xFFD1D5DB.toInt()
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderColor; strokeWidth = 1f }

        fun tp(color: Int, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = size
                typeface = if (bold) boldTf else tf
                textAlign = align
            }

        fill.color = Color.WHITE
        canvas.drawRect(0f, 0f, pageW.toFloat(), pageH.toFloat(), fill)
        fill.color = headerBg
        canvas.drawRect(0f, 0f, pageW.toFloat(), 92f, fill)
        fill.color = green
        canvas.drawRect(0f, 92f, pageW.toFloat(), 97f, fill)

        val bizName = business.name.ifBlank { "My Hisab" }
        canvas.drawText(ellipsize(bizName, 30), margin, 42f, tp(Color.WHITE, 20f, true))
        val bizSub = listOf(business.address, business.phone).filter { it.isNotBlank() }.joinToString(" • ")
        if (bizSub.isNotBlank()) canvas.drawText(ellipsize(bizSub, 52), margin, 64f, tp(0xFFD1D5DB.toInt(), 10f))
        canvas.drawText("ACCOUNT STATEMENT", pageW - margin, 42f, tp(Color.WHITE, 16f, true, Paint.Align.RIGHT))
        canvas.drawText("Date: ${HisabCalculator.todayIso()}", pageW - margin, 64f, tp(0xFFD1D5DB.toInt(), 10f, false, Paint.Align.RIGHT))

        var y = 118f
        val statusColor = when (summary.kind) {
            HisabBalanceKind.TO_RECEIVE -> green
            HisabBalanceKind.TO_PAY -> red
            HisabBalanceKind.SETTLED -> 0xFF334155.toInt()
        }
        val statusText = when (summary.kind) {
            HisabBalanceKind.TO_RECEIVE -> "To Receive (लेने हैं)"
            HisabBalanceKind.TO_PAY -> "To Pay (देने हैं)"
            HisabBalanceKind.SETTLED -> "Settled"
        }

        fill.color = 0xFFF8FAFC.toInt()
        val box = RectF(margin, y, pageW - margin, y + 66f)
        canvas.drawRoundRect(box, 8f, 8f, fill)
        canvas.drawText(summary.party.name, margin + 12f, y + 24f, tp(0xFF111827.toInt(), 14f, true))
        val partySub = listOf(
            if (summary.party.partyType == PartyType.CUSTOMER) "Customer" else "Supplier",
            summary.party.mobile,
            summary.party.category
        ).filter { it.isNotBlank() }.joinToString(" • ")
        canvas.drawText(partySub, margin + 12f, y + 44f, tp(0xFF64748B.toInt(), 10f))
        canvas.drawText(statusText, pageW - margin - 12f, y + 22f, tp(statusColor, 10f, true, Paint.Align.RIGHT))
        canvas.drawText(HisabCalculator.formatInr(summary.displayAmount), pageW - margin - 12f, y + 48f, tp(statusColor, 18f, true, Paint.Align.RIGHT))

        y += 84f

        fun drawHeaderRow(c: Canvas, topY: Float) {
            fill.color = headerBg
            c.drawRect(margin, topY, pageW - margin, topY + 24f, fill)
            c.drawText("DATE", margin + 8f, topY + 16f, tp(Color.WHITE, 9f, true))
            c.drawText("NOTE", margin + 84f, topY + 16f, tp(Color.WHITE, 9f, true))
            c.drawText("YOU GAVE", margin + 320f, topY + 16f, tp(Color.WHITE, 9f, true, Paint.Align.RIGHT))
            c.drawText("YOU GOT", margin + 412f, topY + 16f, tp(Color.WHITE, 9f, true, Paint.Align.RIGHT))
            c.drawText("BALANCE", pageW - margin - 8f, topY + 16f, tp(Color.WHITE, 9f, true, Paint.Align.RIGHT))
        }

        drawHeaderRow(canvas, y)
        y += 24f

        rows.forEachIndexed { idx, row ->
            if (y > pageH - 72f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                canvas = page.canvas
                fill.color = Color.WHITE
                canvas.drawRect(0f, 0f, pageW.toFloat(), pageH.toFloat(), fill)
                y = 40f
                drawHeaderRow(canvas, y)
                y += 24f
            }
            if (idx % 2 == 1) {
                fill.color = 0xFFF8FAFC.toInt()
                canvas.drawRect(margin, y, pageW - margin, y + 24f, fill)
            }
            val e = row.entry
            canvas.drawText(e.dateIso, margin + 8f, y + 16f, tp(0xFF1E293B.toInt(), 9.5f))
            val noteTxt = e.note.ifBlank { if (e.isOpening) "Opening balance" else "—" }
            canvas.drawText(ellipsize(noteTxt, 28), margin + 84f, y + 16f, tp(0xFF1E293B.toInt(), 9.5f))
            if (e.entryType == HisabEntryType.GAVE) {
                canvas.drawText(HisabCalculator.formatInr(e.amount), margin + 320f, y + 16f, tp(red, 9.5f, true, Paint.Align.RIGHT))
            } else {
                canvas.drawText(HisabCalculator.formatInr(e.amount), margin + 412f, y + 16f, tp(green, 9.5f, true, Paint.Align.RIGHT))
            }
            val runTag = when {
                row.runningBalance > 0.005 -> " Rec"
                row.runningBalance < -0.005 -> " Pay"
                else -> ""
            }
            canvas.drawText(HisabCalculator.formatInr(abs(row.runningBalance)) + runTag, pageW - margin - 8f, y + 16f, tp(0xFF1E293B.toInt(), 9.5f, true, Paint.Align.RIGHT))
            canvas.drawLine(margin, y + 24f, pageW - margin, y + 24f, line)
            y += 24f
        }

        canvas.drawText("Generated offline by Abaya Bill • My Hisab", margin, pageH - 28f, tp(0xFF64748B.toInt(), 9f))
        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safe = summary.party.name.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "Party" }
        val out = File(dir, "Hisab-Statement-$safe.pdf")
        FileOutputStream(out).use { doc.writeTo(it) }
        doc.close()
        return out
    }

    fun sharePdf(context: Context, file: File, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
