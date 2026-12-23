package com.messenger.prime.wear

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

data class WearAccentOption(
    val id: String,
    val labelRes: Int,
    val color: Color
)

val WEAR_ACCENT_OPTIONS = listOf(
    WearAccentOption("teal", R.string.wear_accent_teal, Color(0xFF3CAEA3)),
    WearAccentOption("blue", R.string.wear_accent_blue, Color(0xFF3B82F6)),
    WearAccentOption("purple", R.string.wear_accent_purple, Color(0xFF8B5CF6)),
    WearAccentOption("amber", R.string.wear_accent_amber, Color(0xFFF59E0B)),
    WearAccentOption("rose", R.string.wear_accent_rose, Color(0xFFF43F5E))
)

/**
 * Prime Lite Wear OS Material 3 theme using the selected Prime accent
 * (default: authentic #3CAEA3 teal) and deep navy slate containers on pure OLED black.
 */
@Composable
fun WearLiteTheme(
    accentId: String = "teal",
    content: @Composable () -> Unit
) {
    val accent = remember(accentId) {
        WEAR_ACCENT_OPTIONS.firstOrNull { it.id == accentId }?.color
            ?: Color(0xFF3CAEA3)
    }

    val colorScheme = remember(accent) {
        val primaryDim = lerp(accent, Color.Black, 0.25f)
        val primaryContainer = lerp(Color(0xFF0F172A), accent, 0.26f)
        val onPrimaryContainer = lerp(accent, Color.White, 0.78f)
        val secondary = lerp(accent, Color(0xFFCBD5E1), 0.45f)

        ColorScheme(
            primary = accent,
            primaryDim = primaryDim,
            primaryContainer = primaryContainer,
            onPrimary = Color(0xFF06201D),
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            secondaryDim = lerp(secondary, Color.Black, 0.2f),
            secondaryContainer = Color(0xFF162133),
            onSecondary = Color(0xFF0A201E),
            onSecondaryContainer = Color(0xFFE2E8F0),
            tertiary = Color(0xFF93C5FD),
            tertiaryDim = Color(0xFF60A5FA),
            tertiaryContainer = Color(0xFF1E3A5F),
            onTertiary = Color(0xFF0B1F3A),
            onTertiaryContainer = Color(0xFFDBEAFE),
            surfaceContainerLow = Color(0xFF0F172A),
            surfaceContainer = Color(0xFF162136),
            surfaceContainerHigh = Color(0xFF1E2B42),
            onSurface = Color(0xFFF1F5F9),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF475569),
            outlineVariant = Color(0xFF283548),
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
