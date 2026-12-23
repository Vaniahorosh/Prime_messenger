package com.messenger.prime

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import kotlin.math.roundToInt

object ChatBubbleStyleManager {

    const val PREFS_NAME = "PrimeLocalDB"
    const val ACTION_BUBBLE_STYLE_CHANGED = "com.messenger.prime.BUBBLE_STYLE_CHANGED"
    const val ACTION_BUBBLE_RADIUS_CHANGED = "com.messenger.prime.BUBBLE_RADIUS_CHANGED"

    const val KEY_BUBBLE_RADIUS_PERCENT = "settings_bubble_radius_percent"
    const val KEY_BUBBLE_STYLE = "settings_bubble_style"
    const val KEY_BUBBLE_TAIL_MODE = "settings_bubble_tail_mode"
    const val KEY_BUBBLE_GROUPING_ENABLED = "settings_bubble_grouping_enabled"
    const val KEY_BUBBLE_BORDER_ENABLED = "settings_bubble_border_enabled"
    const val KEY_BUBBLE_TEXT_SIZE_SP = "settings_bubble_text_size_sp"
    const val KEY_BUBBLE_DENSITY = "settings_bubble_density"
    const val KEY_BUBBLE_OUTGOING_COLOR = "settings_bubble_outgoing_color"
    const val KEY_BUBBLE_INCOMING_TINT = "settings_bubble_incoming_tint"
    const val KEY_BUBBLE_GLASS_OPACITY = "settings_bubble_glass_opacity"

    const val DEFAULT_RADIUS_PERCENT = 50
    const val DEFAULT_TEXT_SIZE_SP = 16
    const val MIN_TEXT_SIZE_SP = 13
    const val MAX_TEXT_SIZE_SP = 20
    const val DEFAULT_GLASS_OPACITY = 78
    const val MIN_GLASS_OPACITY = 35
    const val MAX_GLASS_OPACITY = 95
    const val GROUP_WINDOW_MS = 180_000L

    enum class BubbleStyle(val key: String) {
        CLASSIC("classic"),
        GLASS("glass"),
        GRADIENT("gradient"),
        OUTLINED("outlined");

        companion object {
            @JvmStatic
            fun fromKey(key: String?): BubbleStyle {
                return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CLASSIC
            }
        }
    }

    enum class BubbleTailMode(val key: String) {
        GROUP("group"),
        ALL("all"),
        NONE("none");

        companion object {
            @JvmStatic
            fun fromKey(key: String?): BubbleTailMode {
                return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: GROUP
            }
        }
    }

    enum class BubbleDensity(val key: String) {
        COMPACT("compact"),
        NORMAL("normal"),
        SPACIOUS("spacious");

        companion object {
            @JvmStatic
            fun fromKey(key: String?): BubbleDensity {
                return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NORMAL
            }
        }
    }

    enum class IncomingBubbleTint(val key: String) {
        NEUTRAL("neutral"),
        TINTED("tinted"),
        TRANSLUCENT("translucent");

        companion object {
            @JvmStatic
            fun fromKey(key: String?): IncomingBubbleTint {
                return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NEUTRAL
            }
        }
    }

    enum class GroupPosition {
        SINGLE,
        FIRST,
        MIDDLE,
        LAST
    }

    data class BubbleStyleConfig(
        val radiusPercent: Int = DEFAULT_RADIUS_PERCENT,
        val style: BubbleStyle = BubbleStyle.CLASSIC,
        val tailMode: BubbleTailMode = BubbleTailMode.GROUP,
        val groupingEnabled: Boolean = true,
        val borderEnabled: Boolean = false,
        val textSizeSp: Int = DEFAULT_TEXT_SIZE_SP,
        val density: BubbleDensity = BubbleDensity.NORMAL,
        @get:ColorInt val outgoingColorOverride: Int = 0,
        val incomingTint: IncomingBubbleTint = IncomingBubbleTint.NEUTRAL,
        val glassOpacityPercent: Int = DEFAULT_GLASS_OPACITY
    ) {
        fun isDefault(): Boolean {
            return radiusPercent == DEFAULT_RADIUS_PERCENT &&
                style == BubbleStyle.CLASSIC &&
                tailMode == BubbleTailMode.GROUP &&
                groupingEnabled &&
                !borderEnabled &&
                textSizeSp == DEFAULT_TEXT_SIZE_SP &&
                density == BubbleDensity.NORMAL &&
                outgoingColorOverride == 0 &&
                incomingTint == IncomingBubbleTint.NEUTRAL &&
                glassOpacityPercent == DEFAULT_GLASS_OPACITY
        }

        fun cacheSignature(): String {
            return "$radiusPercent:${style.key}:${tailMode.key}:$groupingEnabled:$borderEnabled:" +
                "$textSizeSp:${density.key}:$outgoingColorOverride:${incomingTint.key}:$glassOpacityPercent"
        }
    }

    data class BubblePalette(
        @get:ColorInt val backgroundStart: Int,
        @get:ColorInt val backgroundEnd: Int,
        @get:ColorInt val strokeColor: Int,
        val strokeWidthPx: Int,
        @get:ColorInt val textPrimary: Int,
        @get:ColorInt val textSecondary: Int,
        @get:ColorInt val cardOverlayBg: Int,
        @get:ColorInt val cardStrokeColor: Int,
        @get:ColorInt val accentHighlight: Int,
        val useGradient: Boolean
    )

    @Volatile
    private var cachedConfig: BubbleStyleConfig? = null

    @JvmStatic
    fun clearCache() {
        cachedConfig = null
    }

    @JvmStatic
    fun clampRadiusPercent(percent: Int): Int = percent.coerceIn(0, 100)

    @JvmStatic
    fun clampTextSizeSp(sizeSp: Int): Int = sizeSp.coerceIn(MIN_TEXT_SIZE_SP, MAX_TEXT_SIZE_SP)

    @JvmStatic
    fun clampGlassOpacity(opacityPercent: Int): Int = opacityPercent.coerceIn(MIN_GLASS_OPACITY, MAX_GLASS_OPACITY)

    @JvmStatic
    fun getConfig(context: Context): BubbleStyleConfig {
        cachedConfig?.let { return it }
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = BubbleStyleConfig(
            radiusPercent = clampRadiusPercent(sp.getInt(KEY_BUBBLE_RADIUS_PERCENT, DEFAULT_RADIUS_PERCENT)),
            style = BubbleStyle.fromKey(sp.getString(KEY_BUBBLE_STYLE, BubbleStyle.CLASSIC.key)),
            tailMode = BubbleTailMode.fromKey(sp.getString(KEY_BUBBLE_TAIL_MODE, BubbleTailMode.GROUP.key)),
            groupingEnabled = sp.getBoolean(KEY_BUBBLE_GROUPING_ENABLED, true),
            borderEnabled = sp.getBoolean(KEY_BUBBLE_BORDER_ENABLED, false),
            textSizeSp = clampTextSizeSp(sp.getInt(KEY_BUBBLE_TEXT_SIZE_SP, DEFAULT_TEXT_SIZE_SP)),
            density = BubbleDensity.fromKey(sp.getString(KEY_BUBBLE_DENSITY, BubbleDensity.NORMAL.key)),
            outgoingColorOverride = sp.getInt(KEY_BUBBLE_OUTGOING_COLOR, 0),
            incomingTint = IncomingBubbleTint.fromKey(sp.getString(KEY_BUBBLE_INCOMING_TINT, IncomingBubbleTint.NEUTRAL.key)),
            glassOpacityPercent = clampGlassOpacity(sp.getInt(KEY_BUBBLE_GLASS_OPACITY, DEFAULT_GLASS_OPACITY))
        )
        cachedConfig = loaded
        return loaded
    }

    @JvmStatic
    fun setBubbleRadiusPercent(context: Context, percent: Int) {
        val clamped = clampRadiusPercent(percent)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_BUBBLE_RADIUS_PERCENT, clamped).apply()
        clearCache()
        ColorAccentManager.clearCache()
    }

    @JvmStatic
    fun setBubbleStyle(context: Context, style: BubbleStyle) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_BUBBLE_STYLE, style.key).apply()
        clearCache()
        ColorAccentManager.clearCache()
    }

    @JvmStatic
    fun setBubbleTailMode(context: Context, mode: BubbleTailMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_BUBBLE_TAIL_MODE, mode.key).apply()
        clearCache()
        ColorAccentManager.clearCache()
    }

    @JvmStatic
    fun setGroupingEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_BUBBLE_GROUPING_ENABLED, enabled).apply()
        clearCache()
        ColorAccentManager.clearCache()
    }

    @JvmStatic
    fun setBorderEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_BUBBLE_BORDER_ENABLED, enabled).apply()
        clearCache()
        ColorAccentManager.clearCache()
    }

    @JvmStatic
    fun setTextSizeSp(context: Context, sizeSp: Int) {
        val clamped = clampTextSizeSp(sizeSp)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_BUBBLE_TEXT_SIZE_SP, clamped).apply()
        clearCache()
        ColorAccentManager.clearCache()
    }

    @JvmStatic
    fun setDensity(context: Context, density: BubbleDensity) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_BUBBLE_DENSITY, density.key).apply()
        clearCache()
        ColorAccentManager.clearCache()
    }

    @JvmStatic
    fun setOutgoingColorOverride(context: Context, @ColorInt colorInt: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_BUBBLE_OUTGOING_COLOR, colorInt).apply()
        clearCache()
        ColorAccentManager.clearCache()
    }

    @JvmStatic
    fun setIncomingTint(context: Context, tint: IncomingBubbleTint) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_BUBBLE_INCOMING_TINT, tint.key).apply()
        clearCache()
        ColorAccentManager.clearCache()
    }

    @JvmStatic
    fun setGlassOpacityPercent(context: Context, opacityPercent: Int) {
        val clamped = clampGlassOpacity(opacityPercent)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_BUBBLE_GLASS_OPACITY, clamped).apply()
        clearCache()
        ColorAccentManager.clearCache()
    }

    @JvmStatic
    fun resetAll(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BUBBLE_RADIUS_PERCENT, DEFAULT_RADIUS_PERCENT)
            .putString(KEY_BUBBLE_STYLE, BubbleStyle.CLASSIC.key)
            .putString(KEY_BUBBLE_TAIL_MODE, BubbleTailMode.GROUP.key)
            .putBoolean(KEY_BUBBLE_GROUPING_ENABLED, true)
            .putBoolean(KEY_BUBBLE_BORDER_ENABLED, false)
            .putInt(KEY_BUBBLE_TEXT_SIZE_SP, DEFAULT_TEXT_SIZE_SP)
            .putString(KEY_BUBBLE_DENSITY, BubbleDensity.NORMAL.key)
            .putInt(KEY_BUBBLE_OUTGOING_COLOR, 0)
            .putString(KEY_BUBBLE_INCOMING_TINT, IncomingBubbleTint.NEUTRAL.key)
            .putInt(KEY_BUBBLE_GLASS_OPACITY, DEFAULT_GLASS_OPACITY)
            .apply()
        clearCache()
        ColorAccentManager.clearCache()
    }

    @JvmStatic
    fun computeGroupPosition(
        groupingEnabled: Boolean,
        selfGroupable: Boolean,
        samePrevSender: Boolean,
        prevSameDay: Boolean,
        prevGapMs: Long,
        prevGroupable: Boolean,
        sameNextSender: Boolean,
        nextSameDay: Boolean,
        nextGapMs: Long,
        nextGroupable: Boolean
    ): GroupPosition {
        if (!groupingEnabled || !selfGroupable) return GroupPosition.SINGLE

        val joinedPrev = samePrevSender && prevSameDay && prevGroupable && prevGapMs in 0L..GROUP_WINDOW_MS
        val joinedNext = sameNextSender && nextSameDay && nextGroupable && nextGapMs in 0L..GROUP_WINDOW_MS

        return when {
            joinedPrev && joinedNext -> GroupPosition.MIDDLE
            joinedPrev -> GroupPosition.LAST
            joinedNext -> GroupPosition.FIRST
            else -> GroupPosition.SINGLE
        }
    }

    @JvmStatic
    fun computeInnerRadiusPx(baseRadiusPx: Float, tailRadiusPx: Float, density: Float): Float {
        return minOf(baseRadiusPx, maxOf(tailRadiusPx, 6f * density))
    }

    @JvmStatic
    fun computeCornerRadiiPx(
        baseRadiusPx: Float,
        tailRadiusPx: Float,
        innerRadiusPx: Float,
        isOutgoing: Boolean,
        groupPos: GroupPosition,
        tailMode: BubbleTailMode
    ): FloatArray {
        val bottomCorner = when (tailMode) {
            BubbleTailMode.NONE -> baseRadiusPx
            BubbleTailMode.ALL -> tailRadiusPx
            BubbleTailMode.GROUP -> when (groupPos) {
                GroupPosition.SINGLE, GroupPosition.LAST -> tailRadiusPx
                GroupPosition.FIRST, GroupPosition.MIDDLE -> innerRadiusPx
            }
        }

        val topSharedCorner = when (groupPos) {
            GroupPosition.MIDDLE, GroupPosition.LAST -> innerRadiusPx
            GroupPosition.SINGLE, GroupPosition.FIRST -> baseRadiusPx
        }

        val bottomSharedCorner = when (groupPos) {
            GroupPosition.FIRST, GroupPosition.MIDDLE -> when (tailMode) {
                BubbleTailMode.ALL -> tailRadiusPx
                BubbleTailMode.GROUP, BubbleTailMode.NONE -> innerRadiusPx
            }
            GroupPosition.SINGLE, GroupPosition.LAST -> bottomCorner
        }

        val tl: Float
        val tr: Float
        val br: Float
        val bl: Float
        if (isOutgoing) {
            tl = baseRadiusPx
            tr = topSharedCorner
            br = bottomSharedCorner
            bl = baseRadiusPx
        } else {
            tl = topSharedCorner
            tr = baseRadiusPx
            br = baseRadiusPx
            bl = bottomSharedCorner
        }

        return floatArrayOf(tl, tl, tr, tr, br, br, bl, bl)
    }

    @JvmStatic
    fun computeBubblePaddingDp(density: BubbleDensity): IntArray {
        return when (density) {
            BubbleDensity.COMPACT -> intArrayOf(12, 8)
            BubbleDensity.NORMAL -> intArrayOf(14, 10)
            BubbleDensity.SPACIOUS -> intArrayOf(16, 12)
        }
    }

    @JvmStatic
    fun computeRowVerticalPaddingDp(density: BubbleDensity, groupPos: GroupPosition): IntArray {
        val outerGap = when (density) {
            BubbleDensity.COMPACT -> 4
            BubbleDensity.NORMAL -> 6
            BubbleDensity.SPACIOUS -> 8
        }
        val innerGap = when (density) {
            BubbleDensity.COMPACT -> 2
            BubbleDensity.NORMAL -> 3
            BubbleDensity.SPACIOUS -> 4
        }
        val topDp = if (groupPos == GroupPosition.MIDDLE || groupPos == GroupPosition.LAST) innerGap else outerGap
        val bottomDp = if (groupPos == GroupPosition.FIRST || groupPos == GroupPosition.MIDDLE) innerGap else outerGap
        return intArrayOf(topDp, bottomDp)
    }

    @JvmStatic
    fun isLightColor(@ColorInt color: Int): Boolean {
        val r = ((color ushr 16) and 0xFF) / 255.0
        val g = ((color ushr 8) and 0xFF) / 255.0
        val b = (color and 0xFF) / 255.0
        val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
        return lum > 0.48
    }

    @JvmStatic
    fun blendColors(@ColorInt from: Int, @ColorInt to: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val fromA = (from ushr 24) and 0xFF
        val fromR = (from ushr 16) and 0xFF
        val fromG = (from ushr 8) and 0xFF
        val fromB = from and 0xFF
        val toA = (to ushr 24) and 0xFF
        val toR = (to ushr 16) and 0xFF
        val toG = (to ushr 8) and 0xFF
        val toB = to and 0xFF
        val a = (fromA + (toA - fromA) * t).roundToInt().coerceIn(0, 255)
        val r = (fromR + (toR - fromR) * t).roundToInt().coerceIn(0, 255)
        val g = (fromG + (toG - fromG) * t).roundToInt().coerceIn(0, 255)
        val b = (fromB + (toB - fromB) * t).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    @JvmStatic
    fun resolveBubblePalette(
        config: BubbleStyleConfig,
        @ColorInt accentColor: Int,
        isDark: Boolean,
        density: Float,
        isOutgoing: Boolean
    ): BubblePalette {
        val defaultSurface = if (isDark) Color.parseColor("#1E293B") else Color.WHITE
        val defaultTextPrimary = if (isDark) Color.parseColor("#F1F5F9") else Color.parseColor("#1E293B")
        val defaultTextSecondary = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")
        return resolveBubblePalette(
            config = config,
            accentColor = accentColor,
            isDark = isDark,
            density = density,
            isOutgoing = isOutgoing,
            themeSurface = defaultSurface,
            themeTextPrimary = defaultTextPrimary,
            themeTextSecondary = defaultTextSecondary
        )
    }

    @JvmStatic
    fun resolveBubblePalette(
        config: BubbleStyleConfig,
        @ColorInt accentColor: Int,
        isDark: Boolean,
        density: Float,
        isOutgoing: Boolean,
        @ColorInt themeSurface: Int,
        @ColorInt themeTextPrimary: Int,
        @ColorInt themeTextSecondary: Int
    ): BubblePalette {
        val effectiveAccent = if (config.outgoingColorOverride != 0) config.outgoingColorOverride else accentColor
        val glassAlpha = ((clampGlassOpacity(config.glassOpacityPercent) / 100f) * 255f).roundToInt().coerceIn(85, 244)
        val hairlinePx = (1f * density).roundToInt().coerceAtLeast(1)
        val outlinedPx = (1.5f * density).roundToInt().coerceAtLeast(2)

        if (isOutgoing) {
            val onAccent = if (isLightColor(effectiveAccent)) Color.parseColor("#0F172A") else Color.WHITE
            val onAccentSecondary = ColorUtils.setAlphaComponent(onAccent, 198)
            val onAccentOverlay = ColorUtils.setAlphaComponent(onAccent, 36)
            val onAccentCardStroke = ColorUtils.setAlphaComponent(onAccent, 56)

            return when (config.style) {
                BubbleStyle.CLASSIC -> {
                    val strokeColor = if (config.borderEnabled) {
                        ColorUtils.setAlphaComponent(onAccent, 72)
                    } else {
                        ColorUtils.setAlphaComponent(onAccent, 26)
                    }
                    BubblePalette(
                        backgroundStart = effectiveAccent,
                        backgroundEnd = effectiveAccent,
                        strokeColor = strokeColor,
                        strokeWidthPx = hairlinePx,
                        textPrimary = onAccent,
                        textSecondary = onAccentSecondary,
                        cardOverlayBg = onAccentOverlay,
                        cardStrokeColor = onAccentCardStroke,
                        accentHighlight = onAccent,
                        useGradient = false
                    )
                }
                BubbleStyle.GLASS -> {
                    val baseMix = blendColors(
                        themeSurface,
                        effectiveAccent,
                        if (isDark) 0.70f else 0.78f
                    )
                    val glassFill = ColorUtils.setAlphaComponent(baseMix, glassAlpha)
                    val glassBorder = ColorUtils.setAlphaComponent(
                        blendColors(effectiveAccent, Color.WHITE, if (isDark) 0.30f else 0.40f),
                        if (config.borderEnabled) 156 else 104
                    )
                    val glassText = if (isLightColor(baseMix)) Color.parseColor("#0F172A") else Color.WHITE
                    BubblePalette(
                        backgroundStart = glassFill,
                        backgroundEnd = glassFill,
                        strokeColor = glassBorder,
                        strokeWidthPx = hairlinePx,
                        textPrimary = glassText,
                        textSecondary = ColorUtils.setAlphaComponent(glassText, 196),
                        cardOverlayBg = ColorUtils.setAlphaComponent(glassText, 36),
                        cardStrokeColor = ColorUtils.setAlphaComponent(glassText, 56),
                        accentHighlight = glassText,
                        useGradient = false
                    )
                }
                BubbleStyle.GRADIENT -> {
                    val startCol = blendColors(effectiveAccent, Color.WHITE, if (isDark) 0.10f else 0.08f)
                    val endCol = blendColors(effectiveAccent, Color.BLACK, if (isDark) 0.12f else 0.10f)
                    val strokeColor = if (config.borderEnabled) {
                        ColorUtils.setAlphaComponent(onAccent, 72)
                    } else {
                        ColorUtils.setAlphaComponent(onAccent, 26)
                    }
                    BubblePalette(
                        backgroundStart = startCol,
                        backgroundEnd = endCol,
                        strokeColor = strokeColor,
                        strokeWidthPx = hairlinePx,
                        textPrimary = onAccent,
                        textSecondary = onAccentSecondary,
                        cardOverlayBg = onAccentOverlay,
                        cardStrokeColor = onAccentCardStroke,
                        accentHighlight = onAccent,
                        useGradient = true
                    )
                }
                BubbleStyle.OUTLINED -> {
                    val fillCol = ColorUtils.setAlphaComponent(
                        blendColors(themeSurface, effectiveAccent, if (isDark) 0.20f else 0.09f),
                        if (isDark) 232 else 244
                    )
                    val highlight = if (isDark) blendColors(effectiveAccent, Color.WHITE, 0.2f) else effectiveAccent
                    BubblePalette(
                        backgroundStart = fillCol,
                        backgroundEnd = fillCol,
                        strokeColor = ColorUtils.setAlphaComponent(effectiveAccent, 215),
                        strokeWidthPx = outlinedPx,
                        textPrimary = themeTextPrimary,
                        textSecondary = themeTextSecondary,
                        cardOverlayBg = ColorUtils.setAlphaComponent(effectiveAccent, if (isDark) 42 else 22),
                        cardStrokeColor = ColorUtils.setAlphaComponent(effectiveAccent, 72),
                        accentHighlight = highlight,
                        useGradient = false
                    )
                }
            }
        } else {
            val baseNeutral = themeSurface
            val textPrimary = themeTextPrimary
            val textSecondary = themeTextSecondary
            val cardBg = if (isDark) ColorUtils.setAlphaComponent(Color.WHITE, 22) else ColorUtils.setAlphaComponent(themeTextPrimary, 12)
            val cardStroke = ColorUtils.setAlphaComponent(accentColor, 42)

            val tintedBase = when (config.incomingTint) {
                IncomingBubbleTint.NEUTRAL -> baseNeutral
                IncomingBubbleTint.TINTED -> blendColors(baseNeutral, accentColor, if (isDark) 0.14f else 0.07f)
                IncomingBubbleTint.TRANSLUCENT -> ColorUtils.setAlphaComponent(baseNeutral, glassAlpha)
            }

            val subtleIncomingStroke = if (isDark) {
                ColorUtils.setAlphaComponent(Color.WHITE, if (config.borderEnabled) 56 else 26)
            } else {
                ColorUtils.setAlphaComponent(themeTextPrimary, if (config.borderEnabled) 38 else 18)
            }

            return when (config.style) {
                BubbleStyle.CLASSIC -> {
                    BubblePalette(
                        backgroundStart = tintedBase,
                        backgroundEnd = tintedBase,
                        strokeColor = subtleIncomingStroke,
                        strokeWidthPx = hairlinePx,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        cardOverlayBg = cardBg,
                        cardStrokeColor = cardStroke,
                        accentHighlight = accentColor,
                        useGradient = false
                    )
                }
                BubbleStyle.GLASS -> {
                    val glassBase = if (config.incomingTint == IncomingBubbleTint.TINTED) {
                        blendColors(baseNeutral, accentColor, if (isDark) 0.16f else 0.09f)
                    } else baseNeutral
                    val glassFill = ColorUtils.setAlphaComponent(glassBase, glassAlpha)
                    val glassStroke = if (isDark) {
                        ColorUtils.setAlphaComponent(Color.WHITE, if (config.borderEnabled) 72 else 46)
                    } else {
                        ColorUtils.setAlphaComponent(Color.parseColor("#0F172A"), if (config.borderEnabled) 52 else 28)
                    }
                    BubblePalette(
                        backgroundStart = glassFill,
                        backgroundEnd = glassFill,
                        strokeColor = glassStroke,
                        strokeWidthPx = hairlinePx,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        cardOverlayBg = if (isDark) Color.parseColor("#24FFFFFF") else Color.parseColor("#C8F1F5F9"),
                        cardStrokeColor = cardStroke,
                        accentHighlight = accentColor,
                        useGradient = false
                    )
                }
                BubbleStyle.GRADIENT -> {
                    val base = if (config.incomingTint == IncomingBubbleTint.TINTED) {
                        blendColors(baseNeutral, accentColor, if (isDark) 0.18f else 0.09f)
                    } else baseNeutral
                    val startCol = if (isDark) blendColors(base, Color.WHITE, 0.06f) else base
                    val endCol = if (isDark) blendColors(base, Color.BLACK, 0.12f) else blendColors(base, Color.parseColor("#E2E8F0"), 0.45f)
                    val finalStart = if (config.incomingTint == IncomingBubbleTint.TRANSLUCENT) ColorUtils.setAlphaComponent(startCol, glassAlpha) else startCol
                    val finalEnd = if (config.incomingTint == IncomingBubbleTint.TRANSLUCENT) ColorUtils.setAlphaComponent(endCol, glassAlpha) else endCol
                    val stroke = if (config.borderEnabled) {
                        if (isDark) ColorUtils.setAlphaComponent(Color.WHITE, 34)
                        else ColorUtils.setAlphaComponent(Color.parseColor("#0F172A"), 24)
                    } else Color.TRANSPARENT
                    BubblePalette(
                        backgroundStart = finalStart,
                        backgroundEnd = finalEnd,
                        strokeColor = stroke,
                        strokeWidthPx = if (config.borderEnabled) hairlinePx else 0,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        cardOverlayBg = cardBg,
                        cardStrokeColor = cardStroke,
                        accentHighlight = accentColor,
                        useGradient = true
                    )
                }
                BubbleStyle.OUTLINED -> {
                    val baseFill = if (config.incomingTint == IncomingBubbleTint.TRANSLUCENT) {
                        ColorUtils.setAlphaComponent(baseNeutral, (glassAlpha * 0.85f).roundToInt())
                    } else if (config.incomingTint == IncomingBubbleTint.TINTED) {
                        ColorUtils.setAlphaComponent(blendColors(baseNeutral, accentColor, 0.08f), if (isDark) 216 else 238)
                    } else {
                        ColorUtils.setAlphaComponent(baseNeutral, if (isDark) 210 else 238)
                    }
                    val borderCol = if (isDark) {
                        ColorUtils.setAlphaComponent(Color.parseColor("#94A3B8"), 130)
                    } else {
                        ColorUtils.setAlphaComponent(Color.parseColor("#64748B"), 110)
                    }
                    BubblePalette(
                        backgroundStart = baseFill,
                        backgroundEnd = baseFill,
                        strokeColor = borderCol,
                        strokeWidthPx = outlinedPx,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        cardOverlayBg = cardBg,
                        cardStrokeColor = cardStroke,
                        accentHighlight = accentColor,
                        useGradient = false
                    )
                }
            }
        }
    }

    @JvmStatic
    @JvmOverloads
    fun createBubbleDrawable(
        context: Context,
        isOutgoing: Boolean,
        groupPos: GroupPosition = GroupPosition.SINGLE,
        config: BubbleStyleConfig = getConfig(context),
        @ColorInt accentColor: Int = ColorAccentManager.getCurrentAccentColor(context)
    ): GradientDrawable {
        val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val density = context.resources.displayMetrics.density
        val baseRadiusPx = ColorAccentManager.getBubbleRadiusPx(context, config.radiusPercent)
        val tailRadiusPx = ColorAccentManager.getBubbleTailRadiusPx(context, baseRadiusPx)
        val innerRadiusPx = computeInnerRadiusPx(baseRadiusPx, tailRadiusPx, density)
        val radii = computeCornerRadiiPx(baseRadiusPx, tailRadiusPx, innerRadiusPx, isOutgoing, groupPos, config.tailMode)
        val themeSurface = androidx.core.content.ContextCompat.getColor(context, R.color.chat_bubble_incoming_bg)
        val themeTextPrimary = androidx.core.content.ContextCompat.getColor(context, R.color.prime_text_primary)
        val themeTextSecondary = androidx.core.content.ContextCompat.getColor(context, R.color.prime_text_secondary)
        val palette = resolveBubblePalette(
            config = config,
            accentColor = accentColor,
            isDark = isDark,
            density = density,
            isOutgoing = isOutgoing,
            themeSurface = themeSurface,
            themeTextPrimary = themeTextPrimary,
            themeTextSecondary = themeTextSecondary
        )

        return applyPaletteToDrawable(null, palette, radii)
    }

    @JvmStatic
    fun applyPaletteToDrawable(
        existing: GradientDrawable?,
        palette: BubblePalette,
        radii: FloatArray
    ): GradientDrawable {
        val drawable = existing ?: GradientDrawable()
        drawable.shape = GradientDrawable.RECTANGLE
        drawable.cornerRadii = radii
        if (palette.useGradient) {
            drawable.orientation = GradientDrawable.Orientation.TL_BR
            drawable.colors = intArrayOf(palette.backgroundStart, palette.backgroundEnd)
        } else {
            drawable.setColor(palette.backgroundStart)
        }
        if (palette.strokeWidthPx > 0 && Color.alpha(palette.strokeColor) > 0) {
            drawable.setStroke(palette.strokeWidthPx, palette.strokeColor)
        } else {
            drawable.setStroke(0, Color.TRANSPARENT)
        }
        return drawable
    }
}
