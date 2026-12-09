package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

val BrandBlack = Color(0xFF0F0F0F)
val BrandWhite = Color(0xFFFFFFFF)

/**
 * Computes WCAG 2.1 contrast ratio between two colors (range 1.0 to 21.0).
 */
fun contrastRatio(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

/**
 * Automatically chooses whichever of white (#FFFFFF) or near-black (#0F0F0F)
 * achieves the higher WCAG contrast ratio on [background].
 */
fun contrastingTextColor(background: Color): Color {
    return if (contrastRatio(background, BrandWhite) >= contrastRatio(background, BrandBlack)) {
        BrandWhite
    } else {
        BrandBlack
    }
}

/**
 * Same automatic WCAG contrast picker for Android graphic int colors (PDF & Canvas renderer).
 */
fun contrastingAndroidColor(bgArgb: Int): Int {
    val r = ((bgArgb shr 16) and 0xFF) / 255f
    val g = ((bgArgb shr 8) and 0xFF) / 255f
    val b = (bgArgb and 0xFF) / 255f
    val c = Color(r, g, b, 1f)
    return if (contrastingTextColor(c) == BrandWhite) {
        android.graphics.Color.WHITE
    } else {
        0xFF0F0F0F.toInt()
    }
}

// Universal Semantic Financial Colors (Receivable ALWAYS Green, Payable ALWAYS Red)
val ReceivableGreenLight = Color(0xFF16A34A)
val ReceivableGreenDark = Color(0xFF4ADE80)
val PayableRedLight = Color(0xFFDC2626)
val PayableRedDark = Color(0xFFF87171)
val WarningAmberLight = Color(0xFFD97706)
val WarningAmberDark = Color(0xFFFBBF24)

// Clean flat avatar colors for customer & worker initials
val PartyAvatarColors = listOf(
    Color(0xFFEA580C),
    Color(0xFF1D4ED8),
    Color(0xFF15803D),
    Color(0xFF7C3AED),
    Color(0xFFBE185D),
    Color(0xFF0F766E),
    Color(0xFF334155),
    Color(0xFFB45309),
)
