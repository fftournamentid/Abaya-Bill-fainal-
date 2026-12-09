package com.example.ui.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class AppAccent(
    val label: String,
    val lightPrimary: Color,
    val darkPrimary: Color,
) {
    ORANGE("Orange", Color(0xFFEA580C), Color(0xFFFB923C)),
    BLUE("Blue", Color(0xFF1D4ED8), Color(0xFF60A5FA)),
    GREEN("Green", Color(0xFF15803D), Color(0xFF4ADE80)),
    PURPLE("Purple", Color(0xFF7C3AED), Color(0xFFC084FC)),
    RED("Red", Color(0xFFDC2626), Color(0xFFF87171)),
    MONO("Mono", Color(0xFF0F0F0F), Color(0xFFFFFFFF)),
}

@Immutable
data class AppSemanticColors(
    val background: Color,
    val surface: Color,
    val onBackground: Color,
    val onSurface: Color,
    val primary: Color,
    val onPrimary: Color,
    val success: Color,        // Always green (money to receive)
    val onSuccess: Color,
    val danger: Color,         // Always red (money to pay)
    val onDanger: Color,
    val warning: Color,
    val outline: Color,
    val mutedText: Color,
    val disabledFill: Color,
    val disabledText: Color,
    val isDark: Boolean,
)

val LocalAppColors = staticCompositionLocalOf {
    buildSemanticColors(AppAccent.ORANGE, isDark = false)
}

val LocalReducedMotion = staticCompositionLocalOf { false }

fun buildSemanticColors(accent: AppAccent, isDark: Boolean): AppSemanticColors {
    val bg = if (isDark) Color(0xFF0F0F0F) else Color(0xFFFFFFFF)
    val surface = if (isDark) Color(0xFF1A1A1A) else Color(0xFFF7F7F7)
    val outline = if (isDark) Color(0xFF303030) else Color(0xFFE5E5E5)
    val muted = if (isDark) Color(0xFFAAAAAA) else Color(0xFF606060)
    val primary = if (isDark) accent.darkPrimary else accent.lightPrimary
    val success = if (isDark) ReceivableGreenDark else ReceivableGreenLight
    val danger = if (isDark) PayableRedDark else PayableRedLight
    val warning = if (isDark) WarningAmberDark else WarningAmberLight
    val disabledFill = if (isDark) Color(0xFF2B2B2B) else Color(0xFFE2E2E2)
    val disabledText = if (isDark) Color(0xFF9E9E9E) else Color(0xFF5C5C5C)

    return AppSemanticColors(
        background = bg,
        surface = surface,
        onBackground = contrastingTextColor(bg),
        onSurface = contrastingTextColor(surface),
        primary = primary,
        onPrimary = contrastingTextColor(primary),
        success = success,
        onSuccess = contrastingTextColor(success),
        danger = danger,
        onDanger = contrastingTextColor(danger),
        warning = warning,
        outline = outline,
        mutedText = muted,
        disabledFill = disabledFill,
        disabledText = disabledText,
        isDark = isDark,
    )
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun AbayaBillTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    accent: AppAccent = AppAccent.ORANGE,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> systemDark
    }

    val semantic = remember(accent, isDark) { buildSemanticColors(accent, isDark) }
    val reducedMotion = rememberReducedMotion()

    val colorScheme: ColorScheme = if (isDark) {
        darkColorScheme(
            primary = semantic.primary,
            onPrimary = semantic.onPrimary,
            primaryContainer = semantic.primary.copy(alpha = 0.2f),
            onPrimaryContainer = semantic.onSurface,
            secondary = semantic.primary,
            onSecondary = semantic.onPrimary,
            secondaryContainer = semantic.primary.copy(alpha = 0.16f),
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
            onPrimaryContainer = semantic.onSurface,
            secondary = semantic.primary,
            onSecondary = semantic.onPrimary,
            secondaryContainer = semantic.primary.copy(alpha = 0.12f),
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
    }

    CompositionLocalProvider(
        LocalAppColors provides semantic,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content,
        )
    }
}
