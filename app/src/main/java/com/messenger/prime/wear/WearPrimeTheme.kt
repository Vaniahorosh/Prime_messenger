package com.messenger.prime.wear

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import com.messenger.prime.ColorAccentManager

/**
 * Wear OS Material 3 theme tuned for OLED watch displays:
 * pure black background, high-contrast neutral surface containers,
 * and the active Prime accent color from ColorAccentManager.
 */
@Composable
fun WearPrimeTheme(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val accentInt = remember(context) {
        ColorAccentManager.getCurrentAccentColor(context)
    }
    val onAccentInt = remember(accentInt) {
        ColorAccentManager.getOnAccentColor(accentInt)
    }

    val colorScheme = remember(accentInt, onAccentInt) {
        val primary = Color(accentInt)
        val onPrimary = Color(onAccentInt)
        val primaryDim = Color(ColorUtils.blendARGB(accentInt, 0xFF000000.toInt(), 0.25f))
        val primaryContainer = Color(ColorUtils.blendARGB(0xFF0F172A.toInt(), accentInt, 0.30f))
        val onPrimaryContainer = Color(ColorUtils.blendARGB(accentInt, 0xFFFFFFFF.toInt(), 0.78f))
        val secondary = Color(ColorUtils.blendARGB(accentInt, 0xFFCBD5E1.toInt(), 0.48f))
        val secondaryContainer = Color(0xFF1F2633)

        ColorScheme(
            primary = primary,
            primaryDim = primaryDim,
            primaryContainer = primaryContainer,
            onPrimary = onPrimary,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            secondaryDim = secondary,
            secondaryContainer = secondaryContainer,
            onSecondary = Color(0xFF0F172A),
            onSecondaryContainer = Color(0xFFE2E8F0),
            tertiary = Color(0xFF93C5FD),
            tertiaryDim = Color(0xFF60A5FA),
            tertiaryContainer = Color(0xFF1E3A5F),
            onTertiary = Color(0xFF0B1F3A),
            onTertiaryContainer = Color(0xFFDBEAFE),
            surfaceContainerLow = Color(0xFF14171D),
            surfaceContainer = Color(0xFF1C2029),
            surfaceContainerHigh = Color(0xFF262C38),
            onSurface = Color(0xFFF1F5F9),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF475569),
            outlineVariant = Color(0xFF2E3646),
            background = Color.Black,
            onBackground = Color(0xFFF1F5F9),
            error = Color(0xFFEF5350),
            errorDim = Color(0xFFD32F2F),
            errorContainer = Color(0xFF4C1D1D),
            onError = Color.White,
            onErrorContainer = Color(0xFFFEE2E2)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
