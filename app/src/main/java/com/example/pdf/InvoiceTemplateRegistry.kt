package com.example.pdf

import android.graphics.Color
import com.example.ui.theme.contrastingAndroidColor
import com.example.ui.theme.contrastRatio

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
    val pageText: Int = 0xFF0F0F0F.toInt(),
    val lineColor: Int = 0xFFE5E5E5.toInt(),
    val boxBg: Int,
    val boxBorder: Int,
    val frameColor: Int = Color.WHITE,
)

object InvoiceTemplateRegistry {

    val designs: List<InvoiceDesignSpec> = listOf(
        InvoiceDesignSpec("d1", "Classic Band", "Full colored header, accent strip & bordered Bill From/To"),
        InvoiceDesignSpec("d2", "Minimal Clean", "Clean page, colored title text & crisp horizontal rules"),
        InvoiceDesignSpec("d3", "Split Header", "Colored seller half, clean invoice half & gridded table"),
        InvoiceDesignSpec("d4", "Centered Pill", "Centered header with pill INVOICE badge & rounded table"),
        InvoiceDesignSpec("d5", "Side Stripe", "Bold left edge stripe with clean header"),
        InvoiceDesignSpec("d6", "Rounded Card", "Seller card header, dashed rows & rounded totals card"),
    )

    // All 12 color palettes from Master Prompt Section 8
    val presets: List<InvoiceColorPalette> = listOf(
        makeLightPalette("c1", "Black & White", 0xFF0F0F0F, 0xFF6B6B6B, 0xFF0F0F0F, 0xFFF3F3F3, 0xFF0F0F0F, 0xFFF7F7F7, 0xFFD4D4D4),
        makeLightPalette("c2", "Orange & White", 0xFFEA580C, 0xFFFDBA74, 0xFFEA580C, 0xFFFFF4E8, 0xFFC2410C, 0xFFFFF8F2, 0xFFFCD9B6),
        makeLightPalette("c3", "Navy & Orange", 0xFF12285C, 0xFFE0561B, 0xFF12285C, 0xFFEEF2FB, 0xFFC2410C, 0xFFF4F6FB, 0xFFC7D0E6),
        makeLightPalette("c4", "Royal Blue", 0xFF2347B8, 0xFF3B82F6, 0xFF2347B8, 0xFFEAF0FF, 0xFF2347B8, 0xFFF3F6FF, 0xFFC3D2F5),
        makeLightPalette("c5", "Green", 0xFF17583A, 0xFF34D399, 0xFF14603A, 0xFFEAFAF1, 0xFF14603A, 0xFFEFFBF4, 0xFFBFE9D0),
        makeLightPalette("c6", "Dark & Orange", 0xFF0B1224, 0xFFEA6A0A, 0xFF1E4A8C, 0xFFEEF3FB, 0xFF0B1224, 0xFFF4F6FA, 0xFFCFD6E4, stripHeight = 14f),
        // 7. Dark & Gold: page #1C1B2E, text #F3EFE6, accent #F59E0B, table head #2B2945, zebra #24233A
        InvoiceColorPalette(
            id = "c7",
            name = "Dark & Gold",
            headerBg = 0xFF1C1B2E.toInt(),
            headerText = 0xFFF59E0B.toInt(),
            headerSubText = 0xFFDAD4C5.toInt(),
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
        makeLightPalette("c8", "Teal", 0xFF0F766E, 0xFF2DD4BF, 0xFF0F766E, 0xFFECFDF9, 0xFF0F766E, 0xFFEFFCF9, 0xFFB5ECE3),
        makeLightPalette("c9", "Slate", 0xFF334155, 0xFF94A3B8, 0xFF334155, 0xFFF1F5F9, 0xFF334155, 0xFFF6F8FB, 0xFFCBD5E1),
        makeLightPalette("c10", "Royal Purple", 0xFF4C1D95, 0xFFA78BFA, 0xFF6D28D9, 0xFFF5F0FF, 0xFF5B21B6, 0xFFF8F5FF, 0xFFD9CCFF),
        makeLightPalette("c11", "Rose Pink", 0xFFBE185D, 0xFFF9A8D4, 0xFFBE185D, 0xFFFFF0F6, 0xFFBE185D, 0xFFFFF6FA, 0xFFFBCFE3),
        makeLightPalette("c12", "Amber", 0xFFE8590C, 0xFFFDBA74, 0xFFE8590C, 0xFFFFF4E8, 0xFFC2410C, 0xFFFFF8F1, 0xFFFBD3B0),
    )

    // Backward-compatible mapping from older t1..t10 IDs
    private val legacyMap = mapOf(
        "t1" to "c3",
        "t2" to "c4",
        "t3" to "c5",
        "t4" to "c6",
        "t5" to "c7",
        "t6" to "c12",
        "t7" to "c8",
        "t8" to "c9",
        "t9" to "c10",
        "t10" to "c11",
    )

    val customSwatches: List<Int> = listOf(
        0xFFEA580C.toInt(), 0xFF1D4ED8.toInt(), 0xFF15803D.toInt(), 0xFF7C3AED.toInt(),
        0xFFDC2626.toInt(), 0xFF0F766E.toInt(), 0xFF4338CA.toInt(), 0xFF9D174D.toInt(),
        0xFFB45309.toInt(), 0xFF0F0F0F.toInt(), 0xFF0369A1.toInt(), 0xFF3F6212.toInt(),
    )

    fun designFor(id: String): InvoiceDesignSpec =
        designs.find { it.id == id } ?: designs.first()

    fun paletteFor(id: String): InvoiceColorPalette {
        if (id.startsWith("custom:")) {
            val hex = id.removePrefix("custom:")
            val parsed = parseHexArgb(hex)
            if (parsed != null) return deriveCustomPalette(id, parsed)
        }
        val mapped = legacyMap[id] ?: id
        return presets.find { it.id == mapped } ?: presets[1] // Default Orange & White (c2)
    }

    fun customColorId(argb: Int): String = String.format("custom:#%06X", 0xFFFFFF and argb)

    fun deriveCustomPalette(id: String, primaryArgb: Int): InvoiceColorPalette {
        val headerText = contrastingAndroidColor(primaryArgb)
        val headerSub = withAlpha(headerText, 220)
        val accentStrip = blendWith(primaryArgb, 0xFFFFFFFF.toInt(), 0.35f)
        val zebraBg = blendWith(primaryArgb, 0xFFFFFFFF.toInt(), 0.92f)
        val boxBg = blendWith(primaryArgb, 0xFFFFFFFF.toInt(), 0.95f)
        val boxBorder = blendWith(primaryArgb, 0xFFFFFFFF.toInt(), 0.72f)
        val amountAccent = ensureReadableOnWhite(primaryArgb)

        return InvoiceColorPalette(
            id = id,
            name = "Custom",
            headerBg = primaryArgb,
            headerText = headerText,
            headerSubText = headerSub,
            accentStrip = accentStrip,
            stripHeight = 8f,
            invoiceNoColor = headerText,
            tableHeadBg = primaryArgb,
            tableHeadText = headerText,
            zebraBg = zebraBg,
            amountAccent = amountAccent,
            grandBg = primaryArgb,
            grandText = headerText,
            pageBg = 0xFFFFFFFF.toInt(),
            pageText = 0xFF0F0F0F.toInt(),
            lineColor = 0xFFE5E5E5.toInt(),
            boxBg = boxBg,
            boxBorder = boxBorder,
            frameColor = 0xFFFFFFFF.toInt(),
        )
    }

    private fun makeLightPalette(
        id: String,
        name: String,
        headerBg: Long,
        accentStrip: Long,
        tableHeadBg: Long,
        zebraBg: Long,
        amountAccent: Long,
        boxBg: Long,
        boxBorder: Long,
        stripHeight: Float = 8f,
    ): InvoiceColorPalette {
        val hBg = headerBg.toInt()
        val tBg = tableHeadBg.toInt()
        val hText = contrastingAndroidColor(hBg)
        val tText = contrastingAndroidColor(tBg)
        val hSub = withAlpha(hText, 220)
        return InvoiceColorPalette(
            id = id,
            name = name,
            headerBg = hBg,
            headerText = hText,
            headerSubText = hSub,
            accentStrip = accentStrip.toInt(),
            stripHeight = stripHeight,
            invoiceNoColor = hText,
            tableHeadBg = tBg,
            tableHeadText = tText,
            zebraBg = zebraBg.toInt(),
            amountAccent = ensureReadableOnWhite(amountAccent.toInt()),
            grandBg = tBg,
            grandText = tText,
            pageBg = 0xFFFFFFFF.toInt(),
            pageText = 0xFF0F0F0F.toInt(),
            lineColor = 0xFFE5E5E5.toInt(),
            boxBg = boxBg.toInt(),
            boxBorder = boxBorder.toInt(),
            frameColor = 0xFFFFFFFF.toInt(),
        )
    }

    /**
     * Pure Kotlin RGB helpers so InvoiceTemplateRegistry is 100% JVM unit-testable without Android mocks!
     */
    private fun red(c: Int) = (c shr 16) and 0xFF
    private fun green(c: Int) = (c shr 8) and 0xFF
    private fun blue(c: Int) = c and 0xFF
    private fun argb(a: Int, r: Int, g: Int, b: Int) =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    private fun withAlpha(c: Int, alpha: Int): Int = argb(alpha, red(c), green(c), blue(c))

    private fun parseHexArgb(hex: String): Int? {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6 && clean.length != 8) return null
        val value = clean.toLongOrNull(16) ?: return null
        return if (clean.length == 6) (0xFF000000L or value).toInt() else value.toInt()
    }

    private fun blendWith(color: Int, target: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (red(color) * inv + red(target) * ratio).toInt().coerceIn(0, 255)
        val g = (green(color) * inv + green(target) * ratio).toInt().coerceIn(0, 255)
        val b = (blue(color) * inv + blue(target) * ratio).toInt().coerceIn(0, 255)
        return argb(255, r, g, b)
    }

    private fun ensureReadableOnWhite(argbColor: Int): Int {
        val white = androidx.compose.ui.graphics.Color.White
        var current = argbColor
        repeat(6) {
            val cc = androidx.compose.ui.graphics.Color(
                red(current) / 255f,
                green(current) / 255f,
                blue(current) / 255f,
                1f,
            )
            if (contrastRatio(cc, white) >= 4.5f) return current
            current = blendWith(current, 0xFF0F0F0F.toInt(), 0.2f)
        }
        return current
    }
}
