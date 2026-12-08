package com.example.pdf

import android.graphics.Color
import com.example.ui.theme.contrastingAndroidColor

data class InvoiceDesignSpec(
    val id: String,
    val name: String,
    val description: String,
)

data class InvoiceColorPalette(
    val id: String,
    val name: String,
    val headerBg: Int,
    val headerText: Int,
    val headerSubText: Int,
    val accentStrip: Int,
    val stripHeight: Float = 8f,
    val invoiceNoColor: Int,
    val tableHeadBg: Int,
    val tableHeadText: Int,
    val zebraBg: Int,
    val amountAccent: Int,
    val grandBg: Int,
    val grandText: Int,
    val pageBg: Int = Color.WHITE,
    val pageText: Int = 0xFF1B1F2A.toInt(),
    val lineColor: Int = 0xFFE6E9EF.toInt(),
    val boxBg: Int,
    val boxBorder: Int,
    val frameColor: Int = Color.WHITE,
)

object InvoiceTemplateRegistry {

    val designs: List<InvoiceDesignSpec> = listOf(
        InvoiceDesignSpec("d1", "Classic Band", "Full colored header, accent strip & bordered Bill From/To"),
        InvoiceDesignSpec("d2", "Minimal Clean", "White page, colored title text & crisp horizontal rules"),
        InvoiceDesignSpec("d3", "Split Header", "Colored seller half, white invoice half & gridded table"),
        InvoiceDesignSpec("d4", "Centered Pill", "Centered header with pill INVOICE badge & rounded table"),
        InvoiceDesignSpec("d5", "Side Stripe", "Bold left edge stripe with clean white header"),
        InvoiceDesignSpec("d6", "Rounded Card", "Seller card header, dashed rows & rounded totals card"),
    )

    val presets: List<InvoiceColorPalette> = listOf(
        makeLightPalette("t1", "Navy & Orange", 0xFF12285C, 0xFFE0561B, 0xFFFB923C, 0xFF12285C, 0xFFEEF2FB, 0xFFE0561B, 0xFFF4F6FB, 0xFFC7D0E6),
        makeLightPalette("t2", "Royal Blue", 0xFF2347B8, 0xFF3B82F6, 0xFFBCD2FF, 0xFF2347B8, 0xFFEAF0FF, 0xFF2347B8, 0xFFF3F6FF, 0xFFC3D2F5),
        makeLightPalette("t3", "Green", 0xFF17583A, 0xFF34D399, 0xFF4ADE80, 0xFF14603A, 0xFFEAFBF1, 0xFF14603A, 0xFFEFFBF4, 0xFFBFE9D0),
        makeLightPalette("t4", "Dark & Orange", 0xFF0B1224, 0xFFEA6A0A, 0xFFFB923C, 0xFF1E4A8C, 0xFFEEF3FB, 0xFF0B1224, 0xFFF4F6FA, 0xFFCFD6E4, stripHeight = 14f),
        // Dark & Gold (#1c1b2e page, #f3efe6 text, #f59e0b accent)
        InvoiceColorPalette(
            id = "t5",
            name = "Dark & Gold",
            headerBg = 0xFF1C1B2E.toInt(),
            headerText = 0xFFF59E0B.toInt(),
            headerSubText = 0xFFCFC8B8.toInt(),
            accentStrip = 0xFFF59E0B.toInt(),
            stripHeight = 8f,
            invoiceNoColor = 0xFFF59E0B.toInt(),
            tableHeadBg = 0xFF2B2945.toInt(),
            tableHeadText = 0xFFF59E0B.toInt(),
            zebraBg = 0xFF24233A.toInt(),
            amountAccent = 0xFFF59E0B.toInt(),
            grandBg = 0xFFF59E0B.toInt(),
            grandText = contrastingAndroidColor(0xFFF59E0B.toInt()),
            pageBg = 0xFF1C1B2E.toInt(),
            pageText = 0xFFF3EFE6.toInt(),
            lineColor = 0xFF34324A.toInt(),
            boxBg = 0xFF24233A.toInt(),
            boxBorder = 0xFF4A4468.toInt(),
            frameColor = 0xFF3B3556.toInt(),
        ),
        makeLightPalette("t6", "Amber", 0xFFE8590C, 0xFFFDBA74, 0xFFFFF1E0, 0xFFE8590C, 0xFFFFF4E8, 0xFFD9480F, 0xFFFFF8F1, 0xFFFBD3B0),
        makeLightPalette("t7", "Teal", 0xFF0F766E, 0xFF2DD4BF, 0xFF99F6E4, 0xFF0F766E, 0xFFECFDF9, 0xFF0F766E, 0xFFEFFCF9, 0xFFB5ECE3),
        makeLightPalette("t8", "Slate", 0xFF334155, 0xFF94A3B8, 0xFFCBD5E1, 0xFF334155, 0xFFF1F5F9, 0xFF334155, 0xFFF6F8FB, 0xFFCBD5E1),
        makeLightPalette("t9", "Royal Purple", 0xFF4C1D95, 0xFFA78BFA, 0xFFDDD6FE, 0xFF6D28D9, 0xFFF5F0FF, 0xFF6D28D9, 0xFFF8F5FF, 0xFFD9CCFF),
        makeLightPalette("t10", "Rose Pink", 0xFFBE185D, 0xFFF9A8D4, 0xFFFFE4F0, 0xFFBE185D, 0xFFFFF0F6, 0xFFBE185D, 0xFFFFF6FA, 0xFFFBCFE3),
    )

    val customSwatches: List<Int> = listOf(
        0xFF1D4ED8.toInt(), 0xFF047857.toInt(), 0xFF7E22CE.toInt(), 0xFFB91C1C.toInt(),
        0xFFC2410C.toInt(), 0xFF0369A1.toInt(), 0xFF4338CA.toInt(), 0xFF9D174D.toInt(),
        0xFF15803D.toInt(), 0xFFA16207.toInt(), 0xFF0F172A.toInt(), 0xFF4D7C0F.toInt(),
    )

    fun designFor(id: String): InvoiceDesignSpec =
        designs.find { it.id == id } ?: designs.first()

    fun paletteFor(id: String): InvoiceColorPalette {
        if (id.startsWith("custom:")) {
            val hex = id.removePrefix("custom:")
            val parsed = runCatching { Color.parseColor(hex) }.getOrNull()
            if (parsed != null) return deriveCustomPalette(id, parsed)
        }
        return presets.find { it.id == id } ?: presets[2] // Default Green (t3)
    }

    fun customColorId(argb: Int): String = String.format("custom:#%06X", 0xFFFFFF and argb)

    fun deriveCustomPalette(id: String, primaryArgb: Int): InvoiceColorPalette {
        val headerText = contrastingAndroidColor(primaryArgb)
        val headerSub = Color.argb(215, Color.red(headerText), Color.green(headerText), Color.blue(headerText))
        val accentStrip = blendWith(primaryArgb, Color.WHITE, 0.35f)
        val zebraBg = blendWith(primaryArgb, Color.WHITE, 0.91f)
        val boxBg = blendWith(primaryArgb, Color.WHITE, 0.94f)
        val boxBorder = blendWith(primaryArgb, Color.WHITE, 0.72f)
        val amountAccent = if (contrastingAndroidColor(Color.WHITE) == primaryArgb) primaryArgb else darkenIfTooLight(primaryArgb)

        return InvoiceColorPalette(
            id = id,
            name = "Custom",
            headerBg = primaryArgb,
            headerText = headerText,
            headerSubText = headerSub,
            accentStrip = accentStrip,
            stripHeight = 8f,
            invoiceNoColor = if (headerText == Color.WHITE) blendWith(primaryArgb, Color.WHITE, 0.65f) else 0xFF111827.toInt(),
            tableHeadBg = primaryArgb,
            tableHeadText = headerText,
            zebraBg = zebraBg,
            amountAccent = amountAccent,
            grandBg = primaryArgb,
            grandText = headerText,
            pageBg = Color.WHITE,
            pageText = 0xFF1B1F2A.toInt(),
            lineColor = 0xFFE6E9EF.toInt(),
            boxBg = boxBg,
            boxBorder = boxBorder,
            frameColor = Color.WHITE,
        )
    }

    private fun makeLightPalette(
        id: String,
        name: String,
        headerBg: Long,
        accentStrip: Long,
        invoiceNoColor: Long,
        tableHeadBg: Long,
        zebraBg: Long,
        amountAccent: Long,
        boxBg: Long,
        boxBorder: Long,
        stripHeight: Float = 8f,
    ): InvoiceColorPalette {
        val hb = headerBg.toInt()
        val th = tableHeadBg.toInt()
        val headerText = contrastingAndroidColor(hb)
        val tableHeadText = contrastingAndroidColor(th)
        val subText = Color.argb(218, Color.red(headerText), Color.green(headerText), Color.blue(headerText))
        return InvoiceColorPalette(
            id = id,
            name = name,
            headerBg = hb,
            headerText = headerText,
            headerSubText = subText,
            accentStrip = accentStrip.toInt(),
            stripHeight = stripHeight,
            invoiceNoColor = invoiceNoColor.toInt(),
            tableHeadBg = th,
            tableHeadText = tableHeadText,
            zebraBg = zebraBg.toInt(),
            amountAccent = amountAccent.toInt(),
            grandBg = th,
            grandText = tableHeadText,
            pageBg = Color.WHITE,
            pageText = 0xFF1B1F2A.toInt(),
            lineColor = 0xFFE6E9EF.toInt(),
            boxBg = boxBg.toInt(),
            boxBorder = boxBorder.toInt(),
            frameColor = Color.WHITE,
        )
    }

    private fun blendWith(color: Int, target: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(color) * inv + Color.red(target) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * inv + Color.green(target) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * inv + Color.blue(target) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun darkenIfTooLight(color: Int): Int {
        return if (contrastingAndroidColor(color) == Color.WHITE) {
            color
        } else {
            blendWith(color, Color.BLACK, 0.45f)
        }
    }
}
