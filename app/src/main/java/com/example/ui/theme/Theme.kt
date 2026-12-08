package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class AppThemePreset(
    val label: String,
    val previewPrimaryHex: Long,
    val previewAccentHex: Long,
    val forcesDarkByDefault: Boolean = false,
) {
    VIOLET_ORANGE("Violet & Orange", 0xFF7C3AED, 0xFFF97316),
    EMERALD_DARK("Emerald Dark", 0xFF10B981, 0xFFF43F5E, forcesDarkByDefault = true),
    NAVY_GOLD("Navy & Gold", 0xFF1E3A8A, 0xFFD97706),
    TEAL("Teal", 0xFF0F766E, 0xFF0EA5E9),
    ROSE("Rose", 0xFFBE185D, 0xFF0D9488),
    SLATE("Slate", 0xFF334155, 0xFFEA580C),
}

@Immutable
data class AppSemanticColors(
    val background: Color,
    val surface: Color,
    val onBackground: Color,
    val onSurface: Color,
    val primary: Color,
    val onPrimary: Color,
    val accent: Color,
    val onAccent: Color,
    val success: Color,      // Receivable (always green)
    val onSuccess: Color,
    val danger: Color,       // Payable (always red)
    val onDanger: Color,
    val warning: Color,
    val outline: Color,
    val mutedText: Color,
    val isDark: Boolean,
)

val LocalAppColors = staticCompositionLocalOf {
    buildSemanticColors(AppThemePreset.VIOLET_ORANGE, isDark = false)
}

fun buildSemanticColors(preset: AppThemePreset, isDark: Boolean): AppSemanticColors {
    val bg: Color
    val surface: Color
    val primary: Color
    val accent: Color
    val outline: Color
    val muted: Color

    if (preset == AppThemePreset.EMERALD_DARK && isDark) {
        // Exact palette from My Hisab screenshot specification
        bg = Color(0xFF05080D)
        surface = Color(0xFF0F1626)
        primary = Color(0xFF10B981)
        accent = Color(0xFFF43F5E)
        outline = Color(0xFF1E293B)
        muted = Color(0xFF94A3B8)
    } else if (!isDark) {
        when (preset) {
            AppThemePreset.VIOLET_ORANGE -> {
                bg = Color(0xFFFAF5FF)
                surface = Color(0xFFFFFFFF)
                primary = Color(0xFF7C3AED)
                accent = Color(0xFFF97316)
                outline = Color(0xFFEADCFF)
                muted = Color(0xFF6B5B85)
            }
            AppThemePreset.EMERALD_DARK -> {
                bg = Color(0xFFF0FDF8)
                surface = Color(0xFFFFFFFF)
                primary = Color(0xFF047857)
                accent = Color(0xFFBE123C)
                outline = Color(0xFFD1FAE5)
                muted = Color(0xFF475569)
            }
            AppThemePreset.NAVY_GOLD -> {
                bg = Color(0xFFF4F7FC)
                surface = Color(0xFFFFFFFF)
                primary = Color(0xFF1E3A8A)
                accent = Color(0xFFB45309)
                outline = Color(0xFFD6E0F0)
                muted = Color(0xFF52607A)
            }
            AppThemePreset.TEAL -> {
                bg = Color(0xFFF2FBF9)
                surface = Color(0xFFFFFFFF)
                primary = Color(0xFF0F766E)
                accent = Color(0xFF0369A1)
                outline = Color(0xFFCCF0E8)
                muted = Color(0xFF4B6B68)
            }
            AppThemePreset.ROSE -> {
                bg = Color(0xFFFFF5F8)
                surface = Color(0xFFFFFFFF)
                primary = Color(0xFFBE185D)
                accent = Color(0xFF0F766E)
                outline = Color(0xFFF9D1E1)
                muted = Color(0xFF754A5D)
            }
            AppThemePreset.SLATE -> {
                bg = Color(0xFFF8FAFC)
                surface = Color(0xFFFFFFFF)
                primary = Color(0xFF334155)
                accent = Color(0xFFC2410C)
                outline = Color(0xFFE2E8F0)
                muted = Color(0xFF64748B)
            }
        }
    } else {
        when (preset) {
            AppThemePreset.VIOLET_ORANGE -> {
                bg = Color(0xFF150D24)
                surface = Color(0xFF211338)
                primary = Color(0xFFA78BFA)
                accent = Color(0xFFFB923C)
                outline = Color(0xFF35224F)
                muted = Color(0xFFB4A3CF)
            }
            AppThemePreset.EMERALD_DARK -> {
                bg = Color(0xFF05080D)
                surface = Color(0xFF0F1626)
                primary = Color(0xFF10B981)
                accent = Color(0xFFF43F5E)
                outline = Color(0xFF1E293B)
                muted = Color(0xFF94A3B8)
            }
            AppThemePreset.NAVY_GOLD -> {
                bg = Color(0xFF0B1224)
                surface = Color(0xFF14203B)
                primary = Color(0xFF93C5FD)
                accent = Color(0xFFFBBF24)
                outline = Color(0xFF253559)
                muted = Color(0xFFA3B2CE)
            }
            AppThemePreset.TEAL -> {
                bg = Color(0xFF071A19)
                surface = Color(0xFF0F2927)
                primary = Color(0xFF2DD4BF)
                accent = Color(0xFF38BDF8)
                outline = Color(0xFF1E423F)
                muted = Color(0xFF94C2BD)
            }
            AppThemePreset.ROSE -> {
                bg = Color(0xFF1C0B14)
                surface = Color(0xFF2B1120)
                primary = Color(0xFFF9A8D4)
                accent = Color(0xFF2DD4BF)
                outline = Color(0xFF4A2037)
                muted = Color(0xFFD4A2BC)
            }
            AppThemePreset.SLATE -> {
                bg = Color(0xFF0F172A)
                surface = Color(0xFF1E293B)
                primary = Color(0xFFCBD5E1)
                accent = Color(0xFFFB923C)
                outline = Color(0xFF334155)
                muted = Color(0xFF94A3B8)
            }
        }
    }

    val success = if (isDark) ReceivableGreenDark else ReceivableGreenLight
    val danger = if (isDark) PayableRedDark else PayableRedLight
    val warning = if (isDark) WarningAmberDark else WarningAmberLight

    return AppSemanticColors(
        background = bg,
        surface = surface,
        onBackground = contrastingTextColor(bg),
        onSurface = contrastingTextColor(surface),
        primary = primary,
        onPrimary = contrastingTextColor(primary),
        accent = accent,
        onAccent = contrastingTextColor(accent),
        success = success,
        onSuccess = contrastingTextColor(success),
        danger = danger,
        onDanger = contrastingTextColor(danger),
        warning = warning,
        outline = outline,
        mutedText = muted,
        isDark = isDark,
    )
}

@Composable
fun AbayaBillTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    preset: AppThemePreset = AppThemePreset.VIOLET_ORANGE,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> if (preset.forcesDarkByDefault) true else systemDark
    }

    val semantic = buildSemanticColors(preset, isDark)
    val colorScheme: ColorScheme = if (isDark) {
        darkColorScheme(
            primary = semantic.primary,
            onPrimary = semantic.onPrimary,
            primaryContainer = semantic.primary.copy(alpha = 0.2f),
            onPrimaryContainer = semantic.onSurface,
            secondary = semantic.accent,
            onSecondary = semantic.onAccent,
            secondaryContainer = semantic.accent.copy(alpha = 0.2f),
            onSecondaryContainer = semantic.onSurface,
            background = semantic.background,
            onBackground = semantic.onBackground,
            surface = semantic.surface,
            onSurface = semantic.onSurface,
            surfaceVariant = semantic.surface,
            onSurfaceVariant = semantic.mutedText,
            outline = semantic.outline,
            outlineVariant = semantic.outline,
            error = semantic.danger,
            onError = semantic.onDanger,
        )
    } else {
        lightColorScheme(
            primary = semantic.primary,
            onPrimary = semantic.onPrimary,
            primaryContainer = semantic.primary.copy(alpha = 0.14f),
            onPrimaryContainer = semantic.primary,
            secondary = semantic.accent,
            onSecondary = semantic.onAccent,
            secondaryContainer = semantic.accent.copy(alpha = 0.14f),
            onSecondaryContainer = semantic.accent,
            background = semantic.background,
            onBackground = semantic.onBackground,
            surface = semantic.surface,
            onSurface = semantic.onSurface,
            surfaceVariant = semantic.background,
            onSurfaceVariant = semantic.mutedText,
            outline = semantic.outline,
            outlineVariant = semantic.outline,
            error = semantic.danger,
            onError = semantic.onDanger,
        )
    }

    CompositionLocalProvider(LocalAppColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content,
        )
    }
}
