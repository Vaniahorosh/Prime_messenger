package com.messenger.prime

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import dev.chrisbanes.haze.HazeState

/**
 * Shared HazeState for Compose screens that render frosted glass overlays
 * over Compose backgrounds/content.
 */
val LocalPrimeHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Canonical Material 3 Expressive shape scale for Prime Messenger.
 * Matches XML ShapeAppearance.Material3.Corner.* tokens.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val PrimeExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    largeIncreased = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp)
)

/**
 * Material 3 Expressive typography hierarchy using clean Regular (400) and Medium (500)
 * weights with expressive display/headline rhythm and crisp tabular readability.
 */
val PrimeExpressiveTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.25.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
)

/**
 * Builds a complete M3 tonal ColorScheme matching Prime's XML surface container ramp
 * and active ColorAccentManager accent (or dynamic Monet color scheme on Android 12+).
 */
private fun buildPrimeColorScheme(context: Context, darkTheme: Boolean): ColorScheme {
    val accentType = ColorAccentManager.getAccentType(context)
    if (accentType == ColorAccentManager.ACCENT_TYPE_SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }

    val accentInt = ColorAccentManager.getCurrentAccentColor(context)
    val onAccentInt = ColorAccentManager.getOnAccentColor(accentInt)
    val accent = Color(accentInt)
    val onAccent = Color(onAccentInt)

    return if (darkTheme) {
        val primaryContainer = Color(ColorUtils.blendARGB(0xFF0F172A.toInt(), accentInt, 0.28f))
        val onPrimaryContainer = Color(ColorUtils.blendARGB(accentInt, 0xFFFFFFFF.toInt(), 0.72f))
        val secondary = Color(ColorUtils.blendARGB(accentInt, 0xFFCBD5E1.toInt(), 0.45f))
        val secondaryContainer = Color(ColorUtils.blendARGB(0xFF1E293B.toInt(), accentInt, 0.18f))

        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = Color(0xFF0F172A),
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = Color(0xFFE2E8F0),
            tertiary = Color(0xFF93C5FD),
            onTertiary = Color(0xFF0B1F3A),
            tertiaryContainer = Color(0xFF1E3A5F),
            onTertiaryContainer = Color(0xFFDBEAFE),
            background = Color(0xFF0F172A),
            onBackground = Color(0xFFE2E8F0),
            surface = Color(0xFF0F172A),
            onSurface = Color(0xFFE2E8F0),
            surfaceVariant = Color(0xFF1E293B),
            onSurfaceVariant = Color(0xFF94A3B8),
            surfaceContainerLowest = Color(0xFF0B1120),
            surfaceContainerLow = Color(0xFF141E30),
            surfaceContainer = Color(0xFF1E293B),
            surfaceContainerHigh = Color(0xFF263349),
            surfaceContainerHighest = Color(0xFF334155),
            outline = Color(0xFF475569),
            outlineVariant = Color(0xFF334155),
            error = Color(0xFFEF5350),
            onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFF4C1D1D),
            onErrorContainer = Color(0xFFFEE2E2)
        )
    } else {
        val primaryContainer = Color(ColorUtils.blendARGB(0xFFFFFFFF.toInt(), accentInt, 0.14f))
        val onPrimaryContainer = Color(ColorUtils.blendARGB(accentInt, 0xFF000000.toInt(), 0.35f))
        val secondary = Color(ColorUtils.blendARGB(accentInt, 0xFF475569.toInt(), 0.55f))
        val secondaryContainer = Color(ColorUtils.blendARGB(0xFFF1F5F9.toInt(), accentInt, 0.10f))

        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = Color(0xFF0F172A),
            tertiary = Color(0xFF2563EB),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFDBEAFE),
            onTertiaryContainer = Color(0xFF1E3A8A),
            background = Color(0xFFF8FAFC),
            onBackground = Color(0xFF0F172A),
            surface = Color(0xFFF8FAFC),
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFF1F5F9),
            onSurfaceVariant = Color(0xFF64748B),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF4F7FA),
            surfaceContainer = Color(0xFFEEF2F6),
            surfaceContainerHigh = Color(0xFFE6ECF2),
            surfaceContainerHighest = Color(0xFFDDE5EE),
            outline = Color(0xFFCBD5E1),
            outlineVariant = Color(0xFFE2E8F0),
            error = Color(0xFFDC2626),
            onError = Color.White,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF7F1D1D)
        )
    }
}

/**
 * Root Material 3 Expressive theme for all Jetpack Compose screens in Prime Messenger.
 * Applies MaterialExpressiveTheme with physics-based MotionScheme.expressive(),
 * full tonal surface container ramp, M3E shape scale, and expressive typography.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PrimeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    hazeState: HazeState? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val accentKey = remember(context, darkTheme) {
        "${ColorAccentManager.getAccentType(context)}:${ColorAccentManager.getCurrentAccentColor(context)}:$darkTheme"
    }
    val colorScheme = remember(accentKey) {
        buildPrimeColorScheme(context, darkTheme)
    }

    CompositionLocalProvider(
        LocalPrimeHazeState provides (hazeState ?: LocalPrimeHazeState.current)
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = PrimeExpressiveShapes,
            typography = PrimeExpressiveTypography,
            content = content
        )
    }
}
