package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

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
 * Picks white or near-black text for maximum WCAG AA (>= 4.5:1) contrast on any background.
 */
fun contrastingTextColor(background: Color): Color {
    val white = Color.White
    val nearBlack = Color(0xFF090D16)
    return if (contrastRatio(background, white) >= contrastRatio(background, nearBlack)) white else nearBlack
}

/**
 * Same contrast picker for Android graphic int colors (used in native PDF / Canvas renderer).
 */
fun contrastingAndroidColor(bgArgb: Int): Int {
    val r = ((bgArgb shr 16) and 0xFF) / 255f
    val g = ((bgArgb shr 8) and 0xFF) / 255f
    val b = (bgArgb and 0xFF) / 255f
    val c = Color(r, g, b, 1f)
    return if (contrastingTextColor(c) == Color.White) android.graphics.Color.WHITE else 0xFF090D16.toInt()
}

// Universal Semantic Financial Colors (Receivable ALWAYS Green, Payable ALWAYS Red)
val ReceivableGreenLight = Color(0xFF047857)
val ReceivableGreenDark = Color(0xFF10B981)
val PayableRedLight = Color(0xFFBE123C)
val PayableRedDark = Color(0xFFF43F5E)
val WarningAmberLight = Color(0xFFD97706)
val WarningAmberDark = Color(0xFFF59E0B)

// Party Avatar Palette (clean flat tones)
val PartyAvatarColors = listOf(
    Color(0xFF7C3AED),
    Color(0xFF059669),
    Color(0xFF2563EB),
    Color(0xFFD97706),
    Color(0xFFDB2777),
    Color(0xFF0D9488),
    Color(0xFF4F46E5),
    Color(0xFFEA580C),
)
