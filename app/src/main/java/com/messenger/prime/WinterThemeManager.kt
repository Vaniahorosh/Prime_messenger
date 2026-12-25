package com.messenger.prime

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RelativeLayout
import androidx.appcompat.app.AppCompatDelegate
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.ContextCompat
import androidx.core.widget.NestedScrollView
import java.lang.ref.WeakReference
import java.util.Calendar

object WinterThemeManager {

    const val PREFS_NAME = "PrimeLocalDB"
    const val KEY_APP_THEME = "app_theme"
    const val THEME_WINTER = "winter"
    const val ACTION_WINTER_SETTINGS_CHANGED = "com.messenger.prime.WINTER_SETTINGS_CHANGED"

    private const val KEY_SNOW_ENABLED = "winter_snow_enabled"
    private const val KEY_SNOWFLAKE_STYLE = "winter_snowflake_style"
    private const val KEY_SNOW_INTENSITY = "winter_snow_intensity"
    private const val KEY_SNOW_SPEED = "winter_snow_speed"
    private const val KEY_SNOW_SIZE = "winter_snow_size"
    private const val KEY_WIND_STRENGTH = "winter_wind_strength"
    private const val KEY_SNOW_OPACITY = "winter_snow_opacity"
    private const val KEY_SNOWDRIFTS_ENABLED = "winter_snowdrifts_enabled"
    private const val KEY_SNOWDRIFT_HEIGHT = "winter_snowdrift_height"
    private const val KEY_SHOW_IN_CHAT = "winter_show_in_chat"
    private const val KEY_WINTER_NIGHT_MODE = "winter_night_mode"

    private const val KEY_NEW_YEAR_CELEBRATED_PREFIX = "new_year_celebrated_"

    private const val DEFAULT_SNOW_SIZE = 30
    private const val DRIFT_START_FLAKES = 45
    private const val DRIFT_FULL_FLAKES = 240

    @Volatile
    private var fallenFlakesTotal: Int = 0

    private val mainHandler = Handler(Looper.getMainLooper())
    private var midnightRunnable: Runnable? = null
    private var midnightTargetActivity: WeakReference<Activity>? = null

    enum class SnowflakeStyle(val key: String) {
        DOTS("dots"),
        M3E_SHAPES("m3e"),
        MIXED("mixed");

        companion object {
            fun fromKey(key: String?): SnowflakeStyle {
                return entries.firstOrNull { it.key == key } ?: M3E_SHAPES
            }
        }
    }

    enum class WinterNightMode(val key: String) {
        AUTO("auto"),
        LIGHT("light"),
        DARK("dark");

        companion object {
            fun fromKey(key: String?): WinterNightMode {
                return entries.firstOrNull { it.key == key } ?: AUTO
            }
        }
    }

    @JvmStatic
    fun isWinterSeasonNow(calendar: Calendar = Calendar.getInstance()): Boolean {
        val month = calendar.get(Calendar.MONTH)
        return month == Calendar.DECEMBER || month == Calendar.JANUARY || month == Calendar.FEBRUARY
    }

    @JvmStatic
    fun isNewYearNightNow(calendar: Calendar = Calendar.getInstance()): Boolean {
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        return month == Calendar.JANUARY && day == 1
    }

    @JvmStatic
    fun getCelebratedNewYear(calendar: Calendar = Calendar.getInstance()): Int {
        return calendar.get(Calendar.YEAR)
    }

    @JvmStatic
    fun getDefaultTheme(): String {
        return if (isWinterSeasonNow()) THEME_WINTER else "system"
    }

    @JvmStatic
    fun getEffectiveTheme(context: Context): String {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = sp.getString(KEY_APP_THEME, null)
        return if (saved.isNullOrBlank()) getDefaultTheme() else saved
    }

    @JvmStatic
    fun isUsingDefaultTheme(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !sp.contains(KEY_APP_THEME) || getEffectiveTheme(context) == getDefaultTheme()
    }

    @JvmStatic
    fun isWinterThemeActive(context: Context): Boolean {
        return getEffectiveTheme(context) == THEME_WINTER
    }

    @JvmStatic
    fun getWinterNightMode(context: Context): WinterNightMode {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WinterNightMode.fromKey(sp.getString(KEY_WINTER_NIGHT_MODE, WinterNightMode.AUTO.key))
    }

    @JvmStatic
    fun setWinterNightMode(context: Context, mode: WinterNightMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_WINTER_NIGHT_MODE, mode.key)
            .apply()
    }

    @JvmStatic
    fun getNightModeForTheme(context: Context, theme: String): Int {
        return when (theme) {
            "light", "teto_light" -> AppCompatDelegate.MODE_NIGHT_NO
            "dark", "teto_dark" -> AppCompatDelegate.MODE_NIGHT_YES
            THEME_WINTER -> when (getWinterNightMode(context)) {
                WinterNightMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                WinterNightMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                WinterNightMode.AUTO -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
    }

    @JvmStatic
    fun isDarkThemeForWinter(context: Context): Boolean {
        return when (getWinterNightMode(context)) {
            WinterNightMode.DARK -> true
            WinterNightMode.LIGHT -> false
            WinterNightMode.AUTO ->
                (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
        }
    }

    @JvmStatic
    fun isSnowEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SNOW_ENABLED, true)
    }

    @JvmStatic
    fun setSnowEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SNOW_ENABLED, enabled)
            .apply()
        if (!enabled) {
            resetDriftAccumulation()
        }
        notifyWinterSettingsChanged(context)
    }

    @JvmStatic
    fun getSnowflakeStyle(context: Context): SnowflakeStyle {
        val key = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SNOWFLAKE_STYLE, SnowflakeStyle.M3E_SHAPES.key)
        return SnowflakeStyle.fromKey(key)
    }

    @JvmStatic
    fun setSnowflakeStyle(context: Context, style: SnowflakeStyle) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SNOWFLAKE_STYLE, style.key)
            .apply()
        notifyWinterSettingsChanged(context)
    }

    @JvmStatic
    fun getSnowIntensity(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_SNOW_INTENSITY, 55)
            .coerceIn(10, 100)
    }

    @JvmStatic
    fun setSnowIntensity(context: Context, intensity: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SNOW_INTENSITY, intensity.coerceIn(10, 100))
            .apply()
        notifyWinterSettingsChanged(context)
    }

    @JvmStatic
    fun getSnowSpeed(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_SNOW_SPEED, 45)
            .coerceIn(10, 100)
    }

    @JvmStatic
    fun setSnowSpeed(context: Context, speed: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SNOW_SPEED, speed.coerceIn(10, 100))
            .apply()
        notifyWinterSettingsChanged(context)
    }

    @JvmStatic
    fun getSnowSize(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_SNOW_SIZE, DEFAULT_SNOW_SIZE)
            .coerceIn(10, 100)
    }

    @JvmStatic
    fun setSnowSize(context: Context, size: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SNOW_SIZE, size.coerceIn(10, 100))
            .apply()
        notifyWinterSettingsChanged(context)
    }

    @JvmStatic
    fun getWindStrength(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_WIND_STRENGTH, 35)
            .coerceIn(0, 100)
    }

    @JvmStatic
    fun setWindStrength(context: Context, wind: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_WIND_STRENGTH, wind.coerceIn(0, 100))
            .apply()
        notifyWinterSettingsChanged(context)
    }

    @JvmStatic
    fun getSnowOpacity(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_SNOW_OPACITY, 80)
            .coerceIn(25, 100)
    }

    @JvmStatic
    fun setSnowOpacity(context: Context, opacity: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SNOW_OPACITY, opacity.coerceIn(25, 100))
            .apply()
        notifyWinterSettingsChanged(context)
    }

    @JvmStatic
    fun isSnowdriftsEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SNOWDRIFTS_ENABLED, true)
    }

    @JvmStatic
    fun setSnowdriftsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SNOWDRIFTS_ENABLED, enabled)
            .apply()
        if (!enabled) {
            resetDriftAccumulation()
        }
        notifyWinterSettingsChanged(context)
    }

    @JvmStatic
    fun getSnowdriftHeight(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_SNOWDRIFT_HEIGHT, 45)
            .coerceIn(15, 100)
    }

    @JvmStatic
    fun setSnowdriftHeight(context: Context, height: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SNOWDRIFT_HEIGHT, height.coerceIn(15, 100))
            .apply()
        notifyWinterSettingsChanged(context)
    }

    @JvmStatic
    fun isShowInChatEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_IN_CHAT, true)
    }

    @JvmStatic
    fun setShowInChatEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOW_IN_CHAT, enabled)
            .apply()
        notifyWinterSettingsChanged(context)
    }

    @JvmStatic
    fun hasCustomWinterSettings(context: Context): Boolean {
        return !isSnowEnabled(context) ||
            getSnowflakeStyle(context) != SnowflakeStyle.M3E_SHAPES ||
            getSnowIntensity(context) != 55 ||
            getSnowSpeed(context) != 45 ||
            getSnowSize(context) != DEFAULT_SNOW_SIZE ||
            getWindStrength(context) != 35 ||
            getSnowOpacity(context) != 80 ||
            !isSnowdriftsEnabled(context) ||
            getSnowdriftHeight(context) != 45 ||
            !isShowInChatEnabled(context) ||
            getWinterNightMode(context) != WinterNightMode.AUTO
    }

    @JvmStatic
    fun resetWinterPreferences(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SNOW_ENABLED)
            .remove(KEY_SNOWFLAKE_STYLE)
            .remove(KEY_SNOW_INTENSITY)
            .remove(KEY_SNOW_SPEED)
            .remove(KEY_SNOW_SIZE)
            .remove(KEY_WIND_STRENGTH)
            .remove(KEY_SNOW_OPACITY)
            .remove(KEY_SNOWDRIFTS_ENABLED)
            .remove(KEY_SNOWDRIFT_HEIGHT)
            .remove(KEY_SHOW_IN_CHAT)
            .remove(KEY_WINTER_NIGHT_MODE)
            .apply()
        resetDriftAccumulation()
        notifyWinterSettingsChanged(context)
    }

    @JvmStatic
    fun recordFallenFlakes(count: Int) {
        if (count <= 0) return
        val next = fallenFlakesTotal + count
        fallenFlakesTotal = next.coerceAtMost(DRIFT_FULL_FLAKES + 100)
    }

    @JvmStatic
    fun resetDriftAccumulation() {
        fallenFlakesTotal = 0
    }

    @JvmStatic
    fun getDriftAccumulationProgress(): Float {
        val fallen = fallenFlakesTotal
        if (fallen <= DRIFT_START_FLAKES) return 0f
        val t = ((fallen - DRIFT_START_FLAKES).toFloat() /
            (DRIFT_FULL_FLAKES - DRIFT_START_FLAKES).toFloat()).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    @JvmStatic
    fun notifyWinterSettingsChanged(context: Context) {
        refreshAllAttachedOverlays()
        try {
            context.sendBroadcast(
                Intent(ACTION_WINTER_SETTINGS_CHANGED).setPackage(context.packageName)
            )
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun isOverlayAllowedForActivity(activity: Activity): Boolean {
        if (activity is SplashActivity ||
            activity is PhotoEditorActivity ||
            activity is CoverEditorActivity ||
            activity is WallpaperEditorActivity ||
            activity is RichEditorActivity ||
            activity is MediaPlayerActivity ||
            PrimePredictiveBack.isBottomSheetOrDialog(activity)
        ) {
            return false
        }
        if (activity is ChatPersonActivity || activity is AiChatActivity) {
            return isShowInChatEnabled(activity)
        }
        return true
    }

    private fun isCelebrationExcludedActivity(activity: Activity): Boolean {
        return activity is SplashActivity ||
            activity is PhotoEditorActivity ||
            activity is CoverEditorActivity ||
            activity is WallpaperEditorActivity ||
            activity is RichEditorActivity ||
            activity is MediaPlayerActivity ||
            PrimePredictiveBack.isBottomSheetOrDialog(activity)
    }

    @JvmStatic
    fun findRealRootContent(contentView: ViewGroup?): View? {
        if (contentView == null) return null
        for (i in 0 until contentView.childCount) {
            val child = contentView.getChildAt(i)
            if (child.id != R.id.winter_snow_overlay && child.id != R.id.winter_new_year_overlay) {
                return child
            }
        }
        return null
    }

    private fun buildLayoutParamsForParent(parent: ViewGroup): ViewGroup.LayoutParams {
        return when (parent) {
            is ConstraintLayout -> ConstraintLayout.LayoutParams(0, 0).apply {
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            }
            is FrameLayout -> FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            is CoordinatorLayout -> CoordinatorLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            is RelativeLayout -> RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            else -> ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    private fun ensureOpaqueProfileSheet(activity: Activity) {
        if (activity is SettingsActivity || activity is SettingsAccountActivity) {
            val scrollView = if (activity is SettingsActivity) {
                activity.findViewById<NestedScrollView>(R.id.nestedScrollView)
            } else {
                activity.findViewById<NestedScrollView>(R.id.scrollAccountSettings)
            }
            val sheetBg = activity.findViewById<View>(R.id.vProfileSheetBackground)
            val baseColor = ContextCompat.getColor(activity, R.color.prime_base)
            scrollView?.setBackgroundColor(baseColor)
            sheetBg?.alpha = 1f
        } else if (activity is PersonInformationActivity) {
            val nestedScroll = activity.findViewById<NestedScrollView>(R.id.nestedScrollView)
            val sheetBg = activity.findViewById<View>(R.id.vProfileSheetBackground)
            val isSheetVisible = sheetBg?.visibility == View.VISIBLE
            if (isSheetVisible) {
                nestedScroll?.setBackgroundColor(ContextCompat.getColor(activity, R.color.prime_base))
                sheetBg.alpha = 1f
            } else {
                nestedScroll?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
        }
    }

    @JvmStatic
    fun syncSheetSnowTranslation(sheet: View?, translationY: Float) {
        val parent = sheet?.parent as? ViewGroup ?: return
        val overlay = parent.findViewById<WinterSnowOverlayView>(R.id.winter_snow_overlay) ?: return
        val lp = overlay.layoutParams as? ConstraintLayout.LayoutParams
        val isFullTwoPane = lp != null &&
            lp.topToTop == ConstraintLayout.LayoutParams.PARENT_ID &&
            lp.startToStart == ConstraintLayout.LayoutParams.PARENT_ID
        val targetY = if (isFullTwoPane) 0f else translationY
        if (overlay.translationY != targetY) {
            overlay.translationY = targetY
        }
    }

    private fun isSettingsTwoPane(activity: SettingsActivity): Boolean {
        val headerLp = activity.findViewById<View>(R.id.headerStaticBlock)?.layoutParams
            as? ConstraintLayout.LayoutParams ?: return false
        return headerLp.endToStart != ConstraintLayout.LayoutParams.UNSET
    }

    private fun buildSheetOverlayLayoutParams(
        sheetBg: View,
        fullTwoPane: Boolean
    ): ConstraintLayout.LayoutParams {
        return if (fullTwoPane) {
            ConstraintLayout.LayoutParams(0, 0).apply {
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            }
        } else {
            ConstraintLayout.LayoutParams(0, 0).apply {
                topToTop = sheetBg.id
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                startToStart = sheetBg.id
                endToEnd = sheetBg.id
            }
        }
    }

    @JvmStatic
    fun attachOrUpdateOverlay(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        // TvNoticeActivity and WearPrimeActivity render snow via WinterSnowBackground in Compose.
        if (activity is TvNoticeActivity || activity is com.messenger.prime.wear.WearPrimeActivity) return

        val contentView = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val existing = contentView.findViewById<WinterSnowOverlayView>(R.id.winter_snow_overlay)

        val shouldShow = isWinterThemeActive(activity) &&
            isOverlayAllowedForActivity(activity) &&
            (isSnowEnabled(activity) || isSnowdriftsEnabled(activity))

        if (!shouldShow) {
            existing?.let {
                it.setAnimationPaused(true)
                it.visibility = View.GONE
            }
            ensureOpaqueProfileSheet(activity)
            return
        }

        val density = activity.resources.displayMetrics.density
        val isChat = activity is ChatPersonActivity || activity is AiChatActivity
        val targetParent: ViewGroup
        val insertIndex: Int
        val targetLayoutParams: ViewGroup.LayoutParams
        var targetElevation = 0f
        var targetTopCornerDp = 0f
        var targetTranslationY = 0f

        when (activity) {
            is ChatPersonActivity -> {
                val wallpaper = activity.findViewById<View>(R.id.vWallpaperBackground)
                val wallpaperParent = wallpaper?.parent as? ViewGroup
                if (wallpaper != null && wallpaperParent != null) {
                    targetParent = wallpaperParent
                    insertIndex = wallpaperParent.indexOfChild(wallpaper) + 1
                    targetLayoutParams = buildLayoutParamsForParent(wallpaperParent)
                } else {
                    val chatRoot = activity.findViewById<ViewGroup>(R.id.chatRoot) ?: contentView
                    targetParent = chatRoot
                    insertIndex = 0
                    targetLayoutParams = buildLayoutParamsForParent(chatRoot)
                }
            }
            is AiChatActivity -> {
                val wallpaper = activity.findViewById<View>(R.id.ivAiChatWallpaper)
                val wallpaperParent = wallpaper?.parent as? ViewGroup
                if (wallpaper != null && wallpaperParent != null) {
                    targetParent = wallpaperParent
                    insertIndex = wallpaperParent.indexOfChild(wallpaper) + 1
                    targetLayoutParams = buildLayoutParamsForParent(wallpaperParent)
                } else {
                    val aiRoot = activity.findViewById<ViewGroup>(R.id.rootAiChatContainer) ?: contentView
                    targetParent = aiRoot
                    insertIndex = 0
                    targetLayoutParams = buildLayoutParamsForParent(aiRoot)
                }
            }
            is ChatPlaceholderActivity -> {
                val wallpaper = activity.findViewById<View>(R.id.vRightPaneWallpaper)
                val wallpaperParent = wallpaper?.parent as? ViewGroup
                if (wallpaper != null && wallpaperParent != null) {
                    targetParent = wallpaperParent
                    insertIndex = wallpaperParent.indexOfChild(wallpaper) + 1
                    targetLayoutParams = buildLayoutParamsForParent(wallpaperParent)
                } else {
                    val realRoot = findRealRootContent(contentView) as? ViewGroup ?: contentView
                    targetParent = realRoot
                    insertIndex = 0
                    targetLayoutParams = buildLayoutParamsForParent(targetParent)
                }
            }
            is ChatListActivity -> {
                val leftPane = activity.findViewById<ViewGroup>(R.id.layoutLeftPaneChats)
                if (leftPane != null) {
                    targetParent = leftPane
                    insertIndex = 0
                    targetLayoutParams = buildLayoutParamsForParent(leftPane)
                } else {
                    // Compose AndroidView inflates activity_chat_list_content lazily after onResume;
                    // wait for its attach callback instead of placing snow behind ComposeView's opaque background.
                    return
                }
            }
            is LoginActivity -> {
                val loginRoot = activity.findViewById<ViewGroup>(R.id.rootConstraint)
                if (loginRoot != null) {
                    targetParent = loginRoot
                    insertIndex = 0
                    targetLayoutParams = buildLayoutParamsForParent(loginRoot)
                } else {
                    return
                }
            }
            is BanActivity -> {
                val banRoot = activity.findViewById<View>(R.id.blurBanCard)?.parent as? ViewGroup
                if (banRoot != null) {
                    targetParent = banRoot
                    insertIndex = 0
                    targetLayoutParams = buildLayoutParamsForParent(banRoot)
                } else {
                    // Compose AndroidView inflates activity_ban_content lazily after onResume.
                    return
                }
            }
            is BaseSettingsDetailActivity -> {
                if (activity is SettingsAccountActivity) {
                    ensureOpaqueProfileSheet(activity)
                    val sheetBg = activity.findViewById<View>(R.id.vProfileSheetBackground)
                    val sheetParent = sheetBg?.parent as? ConstraintLayout
                    if (sheetBg != null && sheetParent != null && sheetBg.visibility == View.VISIBLE) {
                        targetParent = sheetParent
                        insertIndex = sheetParent.indexOfChild(sheetBg) + 1
                        targetLayoutParams = buildSheetOverlayLayoutParams(sheetBg, fullTwoPane = false)
                        targetElevation = 1.5f * density
                        targetTopCornerDp = 28f
                        targetTranslationY = sheetBg.translationY
                    } else {
                        return
                    }
                } else {
                    val detailSheet = activity.findViewById<ViewGroup>(R.id.layoutDetailSheet)
                    if (detailSheet != null) {
                        targetParent = detailSheet
                        insertIndex = 0
                        targetLayoutParams = buildLayoutParamsForParent(detailSheet)
                        targetTopCornerDp = 28f
                    } else {
                        targetParent = contentView
                        insertIndex = 0
                        targetLayoutParams = buildLayoutParamsForParent(contentView)
                    }
                }
            }
            is HiActivity -> {
                val composeBg = activity.findViewById<View>(R.id.composeBackground)
                val composeParent = composeBg?.parent as? ViewGroup
                if (composeBg != null && composeParent != null) {
                    targetParent = composeParent
                    insertIndex = composeParent.indexOfChild(composeBg) + 1
                    targetLayoutParams = buildLayoutParamsForParent(composeParent)
                } else {
                    val realRoot = findRealRootContent(contentView) as? ViewGroup ?: contentView
                    targetParent = realRoot
                    insertIndex = 0
                    targetLayoutParams = buildLayoutParamsForParent(targetParent)
                }
            }
            is SettingsActivity -> {
                ensureOpaqueProfileSheet(activity)
                val sheetBg = activity.findViewById<View>(R.id.vProfileSheetBackground)
                val sheetParent = sheetBg?.parent as? ConstraintLayout
                if (sheetBg != null && sheetParent != null && sheetBg.visibility == View.VISIBLE) {
                    val twoPane = isSettingsTwoPane(activity)
                    targetParent = sheetParent
                    insertIndex = sheetParent.indexOfChild(sheetBg) + 1
                    targetLayoutParams = buildSheetOverlayLayoutParams(sheetBg, fullTwoPane = twoPane)
                    targetElevation = 1.5f * density
                    targetTopCornerDp = if (twoPane) 0f else 28f
                    targetTranslationY = if (twoPane) 0f else sheetBg.translationY
                } else {
                    val realRoot = findRealRootContent(contentView) as? ViewGroup ?: contentView
                    targetParent = realRoot
                    insertIndex = 0
                    targetLayoutParams = buildLayoutParamsForParent(targetParent)
                }
            }
            is PersonInformationActivity -> {
                ensureOpaqueProfileSheet(activity)
                val sheetBg = activity.findViewById<View>(R.id.vProfileSheetBackground)
                val sheetParent = sheetBg?.parent as? ConstraintLayout
                if (sheetBg != null && sheetParent != null && sheetBg.visibility == View.VISIBLE) {
                    targetParent = sheetParent
                    insertIndex = sheetParent.indexOfChild(sheetBg) + 1
                    targetLayoutParams = buildSheetOverlayLayoutParams(sheetBg, fullTwoPane = false)
                    targetElevation = 1.5f * density
                    targetTopCornerDp = 28f
                    targetTranslationY = sheetBg.translationY
                } else {
                    val infoRoot = activity.findViewById<ViewGroup>(R.id.personInfoRoot) ?: contentView
                    targetParent = infoRoot
                    insertIndex = 0
                    targetLayoutParams = buildLayoutParamsForParent(infoRoot)
                }
            }
            else -> {
                val realRoot = findRealRootContent(contentView)
                if (realRoot is ConstraintLayout ||
                    realRoot is FrameLayout ||
                    realRoot is CoordinatorLayout ||
                    realRoot is RelativeLayout
                ) {
                    targetParent = realRoot
                    insertIndex = 0
                    targetLayoutParams = buildLayoutParamsForParent(realRoot)
                } else {
                    val rootBackground = realRoot?.background
                    if (rootBackground != null) {
                        if (contentView.background == null) {
                            contentView.background = rootBackground
                        }
                        realRoot.background = null
                    } else if (contentView.background == null) {
                        contentView.setBackgroundColor(ContextCompat.getColor(activity, R.color.prime_base))
                    }
                    targetParent = contentView
                    insertIndex = 0
                    targetLayoutParams = buildLayoutParamsForParent(contentView)
                }
            }
        }

        val overlay: WinterSnowOverlayView
        if (existing != null) {
            if (existing.parent !== targetParent) {
                (existing.parent as? ViewGroup)?.removeView(existing)
                val safeIndex = insertIndex.coerceIn(0, targetParent.childCount)
                targetParent.addView(existing, safeIndex, targetLayoutParams)
            } else {
                existing.layoutParams = targetLayoutParams
            }
            overlay = existing
        } else {
            overlay = WinterSnowOverlayView(activity).apply {
                id = R.id.winter_snow_overlay
                tag = "do_not_tint"
            }
            val safeIndex = insertIndex.coerceIn(0, targetParent.childCount)
            targetParent.addView(overlay, safeIndex, targetLayoutParams)
        }

        overlay.elevation = targetElevation
        overlay.translationY = targetTranslationY
        overlay.setTopCornerRadiusDp(targetTopCornerDp)
        overlay.visibility = View.VISIBLE
        overlay.setPlacementModes(subtleChat = isChat, backgroundBehindUi = true)
        overlay.reloadConfig()
        overlay.setAnimationPaused(false)
    }

    @JvmStatic
    fun pauseOverlay(activity: Activity) {
        val contentView = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val existing = contentView.findViewById<WinterSnowOverlayView>(R.id.winter_snow_overlay)
        existing?.setAnimationPaused(true)
    }

    @JvmStatic
    fun detachOverlay(activity: Activity) {
        val contentView = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val existing = contentView.findViewById<WinterSnowOverlayView>(R.id.winter_snow_overlay)
        if (existing != null) {
            existing.setAnimationPaused(true)
            (existing.parent as? ViewGroup)?.removeView(existing)
        }
    }

    @JvmStatic
    fun refreshAllAttachedOverlays() {
        for (ref in PrimeApplication.activityStack) {
            val act = ref.get() ?: continue
            if (!act.isFinishing && !act.isDestroyed) {
                act.runOnUiThread {
                    attachOrUpdateOverlay(act)
                }
            }
        }
    }

    @JvmStatic
    fun attachOrUpdateNewYearCelebration(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (isCelebrationExcludedActivity(activity)) return

        val now = Calendar.getInstance()
        val contentView = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val existing = contentView.findViewById<NewYearCelebrationView>(R.id.winter_new_year_overlay)

        if (!isNewYearNightNow(now)) {
            if (existing != null) {
                existing.setAnimationPaused(true)
                (existing.parent as? ViewGroup)?.removeView(existing)
            }
            scheduleMidnightTriggerIfNeeded(activity, now)
            return
        }

        cancelMidnightTrigger()
        attachCelebrationOverlayIfNeeded(activity, contentView, existing)

        val year = getCelebratedNewYear(now)
        val sp = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val shownKey = "$KEY_NEW_YEAR_CELEBRATED_PREFIX$year"
        if (!sp.getBoolean(shownKey, false)) {
            sp.edit()
                .putBoolean(shownKey, true)
                .apply()
            postNewYearGreetingNotification(activity, contentView, year)
        }

        scheduleEndOfCelebrationIfNeeded(activity, now)
    }

    private fun attachCelebrationOverlayIfNeeded(
        activity: Activity,
        contentView: ViewGroup,
        existing: NewYearCelebrationView?
    ) {
        if (PrimeTransitions.areAnimationsDisabled(activity)) {
            if (existing != null) {
                existing.setAnimationPaused(true)
                (existing.parent as? ViewGroup)?.removeView(existing)
            }
            return
        }

        if (existing != null) {
            existing.setAnimationPaused(false)
            existing.bringToFront()
        } else {
            lateinit var celebrationView: NewYearCelebrationView
            celebrationView = NewYearCelebrationView(activity) {
                (celebrationView.parent as? ViewGroup)?.removeView(celebrationView)
            }
            contentView.addView(
                celebrationView,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            celebrationView.bringToFront()
        }

        contentView.findViewById<View>(R.id.notificationBlurView)?.bringToFront()
    }

    private fun postNewYearGreetingNotification(
        activity: Activity,
        contentView: ViewGroup,
        year: Int
    ) {
        val title = activity.getString(R.string.new_year_greeting_title, year)
        val subtitle = activity.getString(R.string.new_year_greeting_subtitle)
        val notificationMessage = "$title\n$subtitle"
        val isDark = SettingsSupport.isDarkThemeActive(activity)
        val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
        val winterIceColor = if (isDark) 0xFF7DD3FC.toInt() else 0xFF0284C7.toInt()
        val tintColor = androidx.core.graphics.ColorUtils.blendARGB(accentColor, winterIceColor, 0.55f)

        contentView.post {
            if (!activity.isFinishing && !activity.isDestroyed) {
                PrimeNotification.show(
                    context = activity,
                    message = notificationMessage,
                    iconRes = R.drawable.ic_winter_snow,
                    iconTint = tintColor,
                    durationMs = 5200L
                )
            }
        }
    }

    private fun scheduleMidnightTriggerIfNeeded(activity: Activity, now: Calendar) {
        val month = now.get(Calendar.MONTH)
        val day = now.get(Calendar.DAY_OF_MONTH)
        if (month != Calendar.DECEMBER || day != 31) {
            cancelMidnightTrigger()
            return
        }

        val midnight = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 100)
        }
        val delayMs = (midnight.timeInMillis - now.timeInMillis).coerceAtLeast(100L)

        cancelMidnightTrigger()
        midnightTargetActivity = WeakReference(activity)
        val task = Runnable {
            val target = midnightTargetActivity?.get() ?: return@Runnable
            if (!target.isFinishing && !target.isDestroyed && !isCelebrationExcludedActivity(target)) {
                attachOrUpdateNewYearCelebration(target)
            }
        }
        midnightRunnable = task
        mainHandler.postDelayed(task, delayMs)
    }

    private fun scheduleEndOfCelebrationIfNeeded(activity: Activity, now: Calendar) {
        if (!isNewYearNightNow(now)) return

        val nextMidnight = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 100)
        }
        val delayMs = (nextMidnight.timeInMillis - now.timeInMillis).coerceAtLeast(100L)

        cancelMidnightTrigger()
        midnightTargetActivity = WeakReference(activity)
        val task = Runnable {
            val target = midnightTargetActivity?.get() ?: return@Runnable
            if (!target.isFinishing && !target.isDestroyed) {
                val content = target.findViewById<ViewGroup>(android.R.id.content)
                val overlay = content?.findViewById<NewYearCelebrationView>(R.id.winter_new_year_overlay)
                overlay?.dismissSmoothly()
            }
        }
        midnightRunnable = task
        mainHandler.postDelayed(task, delayMs)
    }

    private fun cancelMidnightTrigger() {
        midnightRunnable?.let { mainHandler.removeCallbacks(it) }
        midnightRunnable = null
        midnightTargetActivity = null
    }

    @JvmStatic
    fun pauseNewYearCelebration(activity: Activity) {
        if (midnightTargetActivity?.get() === activity) {
            cancelMidnightTrigger()
        }
        val contentView = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val existing = contentView.findViewById<NewYearCelebrationView>(R.id.winter_new_year_overlay)
        existing?.setAnimationPaused(true)
    }

    @JvmStatic
    fun detachNewYearCelebration(activity: Activity) {
        if (midnightTargetActivity?.get() === activity) {
            cancelMidnightTrigger()
        }
        val contentView = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val existing = contentView.findViewById<NewYearCelebrationView>(R.id.winter_new_year_overlay)
        if (existing != null) {
            existing.setAnimationPaused(true)
            (existing.parent as? ViewGroup)?.removeView(existing)
        }
    }
}
