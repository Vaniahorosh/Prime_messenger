package com.messenger.prime

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.ColorInt
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.DynamicColors
import com.google.android.material.floatingactionbutton.FloatingActionButton

object ColorAccentManager {

    const val ACCENT_TYPE_DEFAULT = "default"
    const val ACCENT_TYPE_SYSTEM = "system"
    const val ACCENT_TYPE_CUSTOM = "custom"

    @Volatile private var cachedAccentType: String? = null
    @Volatile private var cachedAccentColor: Int? = null
    @Volatile private var cachedAccentIsDark: Boolean? = null
    @Volatile private var cachedIncomingKey: String? = null
    @Volatile private var cachedIncomingState: android.graphics.drawable.Drawable.ConstantState? = null
    @Volatile private var cachedOutgoingKey: String? = null
    @Volatile private var cachedOutgoingState: android.graphics.drawable.Drawable.ConstantState? = null

    @JvmStatic
    fun clearCache() {
        cachedAccentType = null
        cachedAccentColor = null
        cachedAccentIsDark = null
        cachedIncomingKey = null
        cachedIncomingState = null
        cachedOutgoingKey = null
        cachedOutgoingState = null
    }

    val PRESET_COLORS = listOf(
        PresetColor("Фирменный", 0xFF154B87.toInt(), 0xFF4D9FFF.toInt(), 0),
        PresetColor("Изумрудный", 0xFF00897B.toInt(), 0xFF26A69A.toInt(), R.style.ThemeOverlay_Prime_Emerald),
        PresetColor("Фиолетовый", 0xFF7C4DFF.toInt(), 0xFFB388FF.toInt(), R.style.ThemeOverlay_Prime_Purple),
        PresetColor("Янтарный", 0xFFFB8C00.toInt(), 0xFFFFB74D.toInt(), R.style.ThemeOverlay_Prime_Amber),
        PresetColor("Рубиновый", 0xFFE53935.toInt(), 0xFFFF5252.toInt(), R.style.ThemeOverlay_Prime_Ruby),
        PresetColor("Голубой", 0xFF00ACC1.toInt(), 0xFF4DD0E1.toInt(), R.style.ThemeOverlay_Prime_Cyan),
        PresetColor("Розовый", 0xFFE91E63.toInt(), 0xFFFF4081.toInt(), R.style.ThemeOverlay_Prime_Pink),
        PresetColor("Касане Тето", 0xFFD80032.toInt(), 0xFFFF4D6D.toInt(), R.style.ThemeOverlay_Prime_Teto)
    )

    data class PresetColor(
        val name: String,
        @ColorInt val lightColor: Int,
        @ColorInt val darkColor: Int,
        val overlayRes: Int
    )

    @JvmStatic
    fun isTetoTheme(context: Context): Boolean {
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val theme = sp.getString("app_theme", "system") ?: "system"
        if (theme == "teto_light" || theme == "teto_dark") return true

        val type = sp.getString("accent_type", ACCENT_TYPE_DEFAULT) ?: ACCENT_TYPE_DEFAULT
        if (type == ACCENT_TYPE_CUSTOM) {
            val customColor = sp.getInt("accent_custom_color", 0)
            if (customColor == 0xFFD80032.toInt() || customColor == 0xFFFF4D6D.toInt()) {
                return true
            }
        }
        return false
    }

    @JvmStatic
    fun isTetoSoundEnabled(context: Context): Boolean {
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        return sp.getBoolean("teto_sound_enabled", true)
    }

    @JvmStatic
    fun setTetoSoundEnabled(context: Context, enabled: Boolean) {
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        sp.edit().putBoolean("teto_sound_enabled", enabled).apply()
    }

    @JvmStatic
    fun isTetoCustomIconsEnabled(context: Context): Boolean {
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        return sp.getBoolean("teto_custom_icons_enabled", true)
    }

    @JvmStatic
    fun setTetoCustomIconsEnabled(context: Context, enabled: Boolean) {
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        sp.edit().putBoolean("teto_custom_icons_enabled", enabled).apply()
    }

    @JvmStatic
    fun getMicIconRes(context: Context): Int {
        return if (isTetoTheme(context) && isTetoCustomIconsEnabled(context)) R.drawable.ic_teto_drills else R.drawable.ic_mic
    }

    @JvmStatic
    fun getAttachIconRes(context: Context): Int {
        return if (isTetoTheme(context) && isTetoCustomIconsEnabled(context)) R.drawable.ic_teto_baguette else R.drawable.ic_photo
    }

    @JvmStatic
    fun getAccentType(context: Context): String {
        cachedAccentType?.let { return it }
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val type = sp.getString("accent_type", ACCENT_TYPE_DEFAULT) ?: ACCENT_TYPE_DEFAULT
        cachedAccentType = type
        return type
    }

    @JvmStatic
    fun getCurrentAccentColor(context: Context): Int {
        val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val cachedColor = cachedAccentColor
        if (cachedColor != null && cachedAccentIsDark == isDark) {
            return cachedColor
        }

        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val type = getAccentType(context)

        val resolved = when (type) {
            ACCENT_TYPE_SYSTEM -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try {
                        val colorRes = if (isDark) android.R.color.system_accent1_300 else android.R.color.system_accent1_600
                        context.getColor(colorRes)
                    } catch (_: Exception) {
                        getDefaultColor(context)
                    }
                } else {
                    getDefaultColor(context)
                }
            }
            ACCENT_TYPE_CUSTOM -> {
                val savedColor = sp.getInt("accent_custom_color", getDefaultColor(context))
                val matchedPreset = PRESET_COLORS.find { it.lightColor == savedColor || it.darkColor == savedColor }
                if (matchedPreset != null) {
                    if (isDark) matchedPreset.darkColor else matchedPreset.lightColor
                } else {
                    savedColor
                }
            }
            else -> getDefaultColor(context)
        }
        cachedAccentColor = resolved
        cachedAccentIsDark = isDark
        return resolved
    }

    @JvmStatic
    fun getDefaultColor(context: Context): Int {
        val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        return if (isDark) Color.parseColor("#4D9FFF") else Color.parseColor("#154B87")
    }

    @JvmStatic
    fun getOnAccentColor(@ColorInt accentColor: Int): Int {
        return if (androidx.core.graphics.ColorUtils.calculateLuminance(accentColor) > 0.45) {
            Color.parseColor("#0F172A")
        } else {
            Color.WHITE
        }
    }

    @JvmStatic
    fun getThemeOverlayRes(context: Context): Int {
        val currentColor = getCurrentAccentColor(context)
        val matchedPreset = PRESET_COLORS.find { it.lightColor == currentColor || it.darkColor == currentColor }
        return matchedPreset?.overlayRes ?: 0
    }

    @JvmStatic
    fun getPresetDisplayName(context: Context, preset: PresetColor): String {
        return when (preset.lightColor) {
            0xFF154B87.toInt() -> PrimeLocaleManager.getString(context, R.string.settings_accent_default)
            0xFF00897B.toInt() -> PrimeLocaleManager.getString(context, R.string.settings_accent_emerald)
            0xFF7C4DFF.toInt() -> PrimeLocaleManager.getString(context, R.string.settings_accent_purple)
            0xFFFB8C00.toInt() -> PrimeLocaleManager.getString(context, R.string.settings_accent_amber)
            0xFFE53935.toInt() -> PrimeLocaleManager.getString(context, R.string.settings_accent_ruby)
            0xFF00ACC1.toInt() -> PrimeLocaleManager.getString(context, R.string.settings_accent_cyan)
            0xFFE91E63.toInt() -> PrimeLocaleManager.getString(context, R.string.settings_accent_pink)
            0xFFD80032.toInt() -> PrimeLocaleManager.getString(context, R.string.settings_accent_teto)
            else -> preset.name
        }
    }

    @JvmStatic
    fun getAccentSummary(context: Context): String {
        val type = getAccentType(context)
        if (type == ACCENT_TYPE_SYSTEM) return PrimeLocaleManager.getString(context, R.string.settings_accent_monet_summary)
        if (type == ACCENT_TYPE_DEFAULT) return PrimeLocaleManager.getString(context, R.string.settings_accent_default)

        val currentColor = getCurrentAccentColor(context)
        val matchedPreset = PRESET_COLORS.find { it.lightColor == currentColor || it.darkColor == currentColor }
        if (matchedPreset != null) {
            return getPresetDisplayName(context, matchedPreset)
        }

        return String.format("#%06X", (0xFFFFFF and currentColor))
    }

    @JvmStatic
    fun setAccentDefault(context: Context) {
        clearCache()
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        sp.edit()
            .putString("accent_type", ACCENT_TYPE_DEFAULT)
            .remove("accent_custom_color")
            .apply()
        try {
            val accentHex = String.format(java.util.Locale.US, "#%06X", 0xFFFFFF and getCurrentAccentColor(context))
            PluginRuntime.dispatchThemeChanged(context, WinterThemeManager.getEffectiveTheme(context), accentHex)
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun setAccentSystem(context: Context) {
        clearCache()
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        sp.edit()
            .putString("accent_type", ACCENT_TYPE_SYSTEM)
            .apply()
        try {
            val accentHex = String.format(java.util.Locale.US, "#%06X", 0xFFFFFF and getCurrentAccentColor(context))
            PluginRuntime.dispatchThemeChanged(context, WinterThemeManager.getEffectiveTheme(context), accentHex)
        } catch (_: Exception) {}
    }

    private val AVATAR_COLORS_INT = intArrayOf(
        0xFFF44336.toInt(), 0xFFE91E63.toInt(), 0xFF9C27B0.toInt(), 0xFF673AB7.toInt(),
        0xFF3F51B5.toInt(), 0xFF2196F3.toInt(), 0xFF03A9F4.toInt(), 0xFF00BCD4.toInt(),
        0xFF009688.toInt(), 0xFF4CAF50.toInt(), 0xFF8BC34A.toInt(), 0xFFCDDC39.toInt(),
        0xFFFFEB3B.toInt(), 0xFFFFC107.toInt(), 0xFFFF9800.toInt(), 0xFFFF5722.toInt()
    )

    @JvmStatic
    fun getAvatarColor(name: String): Int {
        val hash = name.hashCode()
        val index = (if (hash == Int.MIN_VALUE) 0 else kotlin.math.abs(hash)) % AVATAR_COLORS_INT.size
        return AVATAR_COLORS_INT[index]
    }

    @JvmStatic
    fun setAccentCustom(context: Context, colorInt: Int) {
        clearCache()
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        sp.edit()
            .putString("accent_type", ACCENT_TYPE_CUSTOM)
            .putInt("accent_custom_color", colorInt)
            .apply()
        try {
            val accentHex = String.format(java.util.Locale.US, "#%06X", 0xFFFFFF and colorInt)
            PluginRuntime.dispatchThemeChanged(context, WinterThemeManager.getEffectiveTheme(context), accentHex)
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun applyAccentToActivity(activity: Activity) {
        if (getAccentType(activity) == ACCENT_TYPE_SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            DynamicColors.applyToActivityIfAvailable(activity)
        } else {
            val overlayRes = getThemeOverlayRes(activity)
            if (overlayRes != 0) {
                activity.theme.applyStyle(overlayRes, true)
            }
        }
    }

    @JvmStatic
    fun tintTextViews(context: Context, vararg textViews: TextView?) {
        val accentColor = getCurrentAccentColor(context)
        for (tv in textViews) {
            tv?.setTextColor(accentColor)
        }
    }

    @JvmStatic
    fun tintViews(context: Context, vararg views: View?) {
        val accentColor = getCurrentAccentColor(context)
        val colorStateList = ColorStateList.valueOf(accentColor)

        for (v in views) {
            if (v == null) continue
            when (v) {
                is TextView -> v.setTextColor(accentColor)
                is FloatingActionButton -> v.backgroundTintList = colorStateList
                is MaterialButton -> {
                    if (v.icon != null && v.text.isNullOrEmpty()) {
                        v.iconTint = colorStateList
                    } else {
                        v.backgroundTintList = colorStateList
                    }
                }
                is ImageView -> v.imageTintList = colorStateList
                is ProgressBar -> {
                    v.indeterminateTintList = colorStateList
                    v.progressTintList = colorStateList
                }
            }
        }
    }

    @JvmStatic
    @JvmOverloads
    fun tintViewTree(view: View?, accentColor: Int, force: Boolean = false) {
        if (view == null) return
        if (!force && view.getTag(R.id.tag_tinted_accent) == accentColor) return
        tintViewTreeInternal(view, accentColor, ColorStateList.valueOf(accentColor))
        view.setTag(R.id.tag_tinted_accent, accentColor)
    }

    private fun tintViewTreeInternal(view: View, accentColor: Int, colorStateList: ColorStateList) {
        if ("do_not_tint" == view.tag) return

        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                view.getChildAt(i)?.let { tintViewTreeInternal(it, accentColor, colorStateList) }
            }
        }

        when (view) {
            is FloatingActionButton -> {
                view.backgroundTintList = colorStateList
            }
            is MaterialButton -> {
                if (view.icon != null && view.text.isNullOrEmpty()) {
                    view.iconTint = colorStateList
                } else if (view.backgroundTintList != null && isBrandColor(view.backgroundTintList!!.defaultColor)) {
                    view.backgroundTintList = colorStateList
                }
            }
            is ImageView -> {
                val tint = view.imageTintList
                if (tint != null && isBrandColor(tint.defaultColor)) {
                    view.imageTintList = colorStateList
                }
            }
            is ProgressBar -> {
                view.indeterminateTintList = colorStateList
                view.progressTintList = colorStateList
            }
            is TextView -> {
                val currentTextColors = view.textColors
                if (currentTextColors != null) {
                    val defaultColor = currentTextColors.defaultColor
                    if (isBrandColor(defaultColor)) {
                        view.setTextColor(accentColor)
                    }
                }
            }
        }
    }

    @JvmStatic
    fun isBrandColor(colorInt: Int): Boolean {
        if (colorInt == 0) return false
        val alpha = (colorInt ushr 24)
        if (alpha == 0) return false

        val rgb = colorInt and 0x00FFFFFF
        val isBrandHex = rgb == 0x154B87 ||
                        rgb == 0x4D9FFF ||
                        rgb == 0x154A86 ||
                        rgb == 0x007BFF ||
                        rgb == 0x38BDF8 ||
                        rgb == 0x3B82F6 ||
                        rgb == 0x2563EB ||
                        rgb == 0x1D4ED8 ||
                        rgb == 0x1E62B0 ||
                        rgb == 0x2196F3 ||
                        rgb == 0x64B5F6 ||
                        rgb == 0x00897B ||
                        rgb == 0x26A69A ||
                        rgb == 0x7C4DFF ||
                        rgb == 0xB388FF ||
                        rgb == 0xFB8C00 ||
                        rgb == 0xFFB74D ||
                        rgb == 0xE53935 ||
                        rgb == 0xFF5252 ||
                        rgb == 0x00ACC1 ||
                        rgb == 0x4DD0E1 ||
                        rgb == 0xE91E63 ||
                        rgb == 0xFF4081 ||
                        rgb == 0xD80032 ||
                        rgb == 0xFF4D6D

        if (isBrandHex) return true

        return PRESET_COLORS.any { (it.lightColor and 0x00FFFFFF) == rgb || (it.darkColor and 0x00FFFFFF) == rgb }
    }

    @JvmStatic
    fun getBubbleRadiusPx(context: Context, percent: Int): Float {
        val density = context.resources.displayMetrics.density
        val clamped = percent.coerceIn(0, 100)
        val minDp = 4f
        val maxDp = 24f
        return (minDp + (maxDp - minDp) * (clamped / 100f)) * density
    }

    @JvmStatic
    fun getBubbleTailRadiusPx(context: Context, radiusPx: Float): Float {
        val density = context.resources.displayMetrics.density
        return minOf(radiusPx, 4f * density)
    }

    @JvmStatic
    fun getBubbleCornerRadiusPx(context: Context): Float {
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val percent = sp.getInt("settings_bubble_radius_percent", 50)
        return getBubbleRadiusPx(context, percent)
    }

    @JvmStatic
    fun createIncomingBubbleDrawable(context: Context): GradientDrawable {
        val isDark = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val percent = sp.getInt("settings_bubble_radius_percent", 50)
        val density = context.resources.displayMetrics.density
        val key = "$isDark:$percent:$density"
        if (key == cachedIncomingKey) {
            val cached = cachedIncomingState?.newDrawable()?.mutate() as? GradientDrawable
            if (cached != null) return cached
        }

        val radiusPx = getBubbleRadiusPx(context, percent)
        val tailRadius = getBubbleTailRadiusPx(context, radiusPx)
        val radii = floatArrayOf(
            radiusPx, radiusPx,
            radiusPx, radiusPx,
            radiusPx, radiusPx,
            tailRadius, tailRadius
        )

        val bgCol = if (isDark) Color.parseColor("#1E293B") else Color.WHITE

        val drawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadii = radii
            setColor(bgCol)
        }
        cachedIncomingKey = key
        cachedIncomingState = drawable.constantState
        return drawable
    }

    @JvmStatic
    fun createOutgoingBubbleDrawable(context: Context): GradientDrawable {
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val percent = sp.getInt("settings_bubble_radius_percent", 50)
        val accentColor = getCurrentAccentColor(context)
        val density = context.resources.displayMetrics.density
        val key = "$accentColor:$percent:$density"
        if (key == cachedOutgoingKey) {
            val cached = cachedOutgoingState?.newDrawable()?.mutate() as? GradientDrawable
            if (cached != null) return cached
        }

        val radiusPx = getBubbleRadiusPx(context, percent)
        val tailRadius = getBubbleTailRadiusPx(context, radiusPx)

        val radii = floatArrayOf(
            radiusPx, radiusPx, // top-left
            radiusPx, radiusPx, // top-right
            tailRadius, tailRadius, // bottom-right (tail)
            radiusPx, radiusPx  // bottom-left
        )

        val drawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadii = radii
            setColor(accentColor)
        }
        cachedOutgoingKey = key
        cachedOutgoingState = drawable.constantState
        return drawable
    }
}
