package com.messenger.prime

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.doOnLayout
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.messenger.prime.databinding.ActivitySettingsAppearanceBinding
import com.messenger.prime.databinding.DialogColorPickerBinding
import com.messenger.prime.shapes.M3EShapes
import eightbitlab.com.blurview.BlurView
import org.json.JSONArray
import org.json.JSONObject

class SettingsAppearanceActivity : BaseSettingsDetailActivity() {

    private lateinit var b: ActivitySettingsAppearanceBinding
    private var isUpdatingFrameRotationUi = false

    private val frameStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            runOnUiThread {
                if (::b.isInitialized) {
                    syncAvatarFrameRotationRowState()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySettingsAppearanceBinding.inflate(layoutInflater)
        setContentView(b.root)

        val currentTheme = WinterThemeManager.getEffectiveTheme(this)

        setupDetailHeroChrome(
            rootView = b.root,
            heroStage = b.layoutAppearanceHeroStage,
            heroOverlay = b.layoutAppearanceHeroOverlay,
            scrollView = b.scrollAppearanceSettings,
            title = getString(R.string.settings_hub_appearance_title),
            subtitle = SettingsSupport.getThemeDisplayName(this, currentTheme),
            heroHeightFraction = 0.33f,
            heroMinDp = 240,
            heroMaxDp = 296,
            animatedCards = listOf(
                b.cardTheme,
                b.cardNavStyleSection,
                b.cardCategoriesAndNotes,
                b.cardColorAccent,
                b.cardBlurIntensity,
                b.cardLavaBg,
                b.cardAvatarFrameRotation,
                b.cardDisableAnimations
            )
        )

        b.vAppearanceHeroWallpaper.setLiveTempWallpaper(
            ChatWallpaper(
                id = "appearance_hero_backdrop",
                name = "Appearance",
                type = "MATERIAL",
                patternType = "material_geo",
                isAnimated = false
            )
        )
        b.vAppearanceHeroSnow.setPreviewMode(
            enabled = true,
            scale = 0.85f,
            forceDark = null,
            ignoreSystemInsets = true
        )
        b.vCardWinterPreviewSnow.setPreviewMode(
            enabled = true,
            scale = 0.42f,
            forceDark = null,
            ignoreSystemInsets = true
        )

        SettingsSupport.applySegmentedGroupShape(b.cardLavaBg, 0, 3)
        SettingsSupport.applySegmentedGroupShape(b.cardAvatarFrameRotation, 1, 3)
        SettingsSupport.applySegmentedGroupShape(b.cardDisableAnimations, 2, 3)

        setupThemeSection(currentTheme)
        setupNavStyleSection()
        setupCategoriesAndNotesSection()
        setupAccentSection()
        setupBlurIntensitySection()
        setupLavaBackgroundSection()
        setupAvatarFrameRotationSection()
        setupDisableAnimationsSection()
        updateAccentUi()
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter().apply {
            addAction(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED)
            addAction("com.messenger.prime.ANIMATIONS_TOGGLED")
            addAction("com.messenger.prime.AVATAR_CHANGED")
        }
        ContextCompat.registerReceiver(this, frameStateReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        if (::b.isInitialized) {
            applyBlurIntensity(b.blurPreviewInputBar, baseRadius = 20f)
            setBlurAutoUpdateSafe(b.blurPreviewInputBar, enabled = true)
            syncAvatarFrameRotationRowState()
            updateArchivePreviewAndSwipeUi()
        }
    }

    override fun onPause() {
        try {
            unregisterReceiver(frameStateReceiver)
        } catch (_: Exception) {}
        stopArchiveOpenPreviewAnimation()
        if (::b.isInitialized) {
            setBlurAutoUpdateSafe(b.blurPreviewInputBar, enabled = false)
            AvatarFrameHelper.stopFrameRotation(b.avatarFramePreview)
        }
        super.onPause()
    }

    override fun onDestroy() {
        stopArchiveOpenPreviewAnimation()
        if (::b.isInitialized) {
            AvatarFrameHelper.stopFrameRotation(b.avatarFramePreview)
        }
        super.onDestroy()
    }

    private fun setupThemeSection(currentTheme: String) {
        b.tvThemeSummary.text = SettingsSupport.getThemeDisplayName(this, currentTheme)
        updateThemeSelectionUI(currentTheme)
    }

    private fun updateThemeSelectionUI(themeStr: String) {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isNight = SettingsSupport.isDarkThemeActive(this)

        val isSystem = themeStr == "system"
        val isWinter = themeStr == WinterThemeManager.THEME_WINTER
        val isLight = themeStr == "light"
        val isDark = themeStr == "dark"
        val isTetoLight = themeStr == "teto_light"
        val isTetoDark = themeStr == "teto_dark"

        b.btnResetTheme.visibility = if (!WinterThemeManager.isUsingDefaultTheme(this)) View.VISIBLE else View.GONE
        b.btnResetTheme.setOnClickListener {
            getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                .edit().remove("app_theme").apply()
            applyThemeChange(WinterThemeManager.getDefaultTheme(), clearSavedExplicitly = true)
        }

        b.rbThemeSystem.isChecked = isSystem
        b.rbThemeWinter.isChecked = isWinter
        b.rbThemeLight.isChecked = isLight
        b.rbThemeDark.isChecked = isDark
        b.rbThemeTetoLight.isChecked = isTetoLight
        b.rbThemeTetoDark.isChecked = isTetoDark

        val radioTintList = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf(-android.R.attr.state_checked)
            ),
            intArrayOf(
                accentColor,
                if (isNight) Color.parseColor("#66FFFFFF") else Color.parseColor("#66000000")
            )
        )
        b.rbThemeSystem.buttonTintList = radioTintList
        b.rbThemeWinter.buttonTintList = radioTintList
        b.rbThemeLight.buttonTintList = radioTintList
        b.rbThemeDark.buttonTintList = radioTintList
        b.rbThemeTetoLight.buttonTintList = radioTintList
        b.rbThemeTetoDark.buttonTintList = radioTintList

        val strokeWidthActive = (2.5f * resources.displayMetrics.density).toInt()
        val strokeWidthInactive = (1f * resources.displayMetrics.density).toInt().coerceAtLeast(1)
        val inactiveStrokeColor = ContextCompat.getColor(this, R.color.prime_divider)
        fun applyCardState(card: com.google.android.material.card.MaterialCardView, selected: Boolean) {
            card.strokeWidth = if (selected) strokeWidthActive else strokeWidthInactive
            card.strokeColor = if (selected) accentColor else inactiveStrokeColor
            if (!PrimeTransitions.areAnimationsDisabled(this)) {
                card.animate().cancel()
                card.animate()
                    .scaleX(if (selected) 1.03f else 1.0f)
                    .scaleY(if (selected) 1.03f else 1.0f)
                    .translationZ(if (selected) 4f * resources.displayMetrics.density else 0f)
                    .setDuration(180)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }

        applyCardState(b.cardThemeSystem, isSystem)
        applyCardState(b.cardThemeWinter, isWinter)
        applyCardState(b.cardThemeLight, isLight)
        applyCardState(b.cardThemeDark, isDark)
        applyCardState(b.cardThemeTetoLight, isTetoLight)
        applyCardState(b.cardThemeTetoDark, isTetoDark)

        b.itemThemeSystem.setOnClickListener { if (!isSystem) applyThemeChange("system") }
        b.itemThemeWinter.setOnClickListener { if (!isWinter) applyThemeChange(WinterThemeManager.THEME_WINTER) }
        b.itemThemeLight.setOnClickListener { if (!isLight) applyThemeChange("light") }
        b.itemThemeDark.setOnClickListener { if (!isDark) applyThemeChange("dark") }
        b.itemThemeTetoLight.setOnClickListener { if (!isTetoLight) applyThemeChange("teto_light") }
        b.itemThemeTetoDark.setOnClickListener { if (!isTetoDark) applyThemeChange("teto_dark") }

        if (isTetoLight || isTetoDark) {
            b.cardTetoBanner.visibility = View.VISIBLE
            val tetoColor = if (isTetoDark) 0xFFFF4D6D.toInt() else 0xFFD80032.toInt()
            b.tvTetoBannerTitle.setTextColor(tetoColor)
            b.btnTetoSoundEasterEgg.tag = "do_not_tint"
            b.btnTetoSoundEasterEgg.setTextColor(tetoColor)
            b.btnTetoSoundEasterEgg.iconTint = ColorStateList.valueOf(tetoColor)
            b.btnTetoSoundEasterEgg.backgroundTintList = ColorStateList.valueOf(
                ColorUtils.setAlphaComponent(tetoColor, if (isNight) 44 else 24)
            )

            b.swTetoSound.setOnCheckedChangeListener(null)
            b.swTetoSound.isChecked = ColorAccentManager.isTetoSoundEnabled(this)
            b.swTetoSound.setOnCheckedChangeListener { _, isChecked ->
                ColorAccentManager.setTetoSoundEnabled(this, isChecked)
                if (isChecked) {
                    TetoVoiceSynthesizer.playTetoMicroChime()
                }
            }
            b.rowTetoSound.setOnClickListener { b.swTetoSound.toggle() }

            b.swTetoIcons.setOnCheckedChangeListener(null)
            b.swTetoIcons.isChecked = ColorAccentManager.isTetoCustomIconsEnabled(this)
            b.swTetoIcons.setOnCheckedChangeListener { _, isChecked ->
                ColorAccentManager.setTetoCustomIconsEnabled(this, isChecked)
                sendBroadcast(Intent("com.messenger.prime.THEME_CHANGED").setPackage(packageName))
            }
            b.rowTetoIcons.setOnClickListener { b.swTetoIcons.toggle() }

            b.btnTetoSoundEasterEgg.setOnClickListener { v ->
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                TetoVoiceSynthesizer.playTetoSound(this)
                PrimeNotification.show(this, getString(R.string.settings_teto_synth_toast))
            }
        } else {
            b.cardTetoBanner.visibility = View.GONE
        }

        setupWinterBanner(isWinter)
    }

    private fun setupWinterBanner(isWinter: Boolean) {
        if (!isWinter) {
            b.cardWinterBanner.visibility = View.GONE
            return
        }

        b.cardWinterBanner.visibility = View.VISIBLE
        b.tvWinterBannerSub.text = if (WinterThemeManager.isWinterSeasonNow()) {
            getString(R.string.settings_winter_banner_sub_auto)
        } else {
            getString(R.string.settings_winter_banner_sub)
        }

        val updateResetWinter = {
            b.btnResetWinter.visibility =
                if (WinterThemeManager.hasCustomWinterSettings(this)) View.VISIBLE else View.GONE
        }

        val syncSnowPreviews = {
            b.vCardWinterPreviewSnow.reloadConfig()
            val showHeroSnow = WinterThemeManager.isWinterThemeActive(this) &&
                (WinterThemeManager.isSnowEnabled(this) || WinterThemeManager.isSnowdriftsEnabled(this))
            b.vAppearanceHeroSnow.visibility = if (showHeroSnow) View.VISIBLE else View.GONE
            if (showHeroSnow) {
                b.vAppearanceHeroSnow.reloadConfig()
            }
            WinterThemeManager.attachOrUpdateOverlay(this)
            updateResetWinter()
        }

        b.swWinterSnow.setOnCheckedChangeListener(null)
        val snowEnabled = WinterThemeManager.isSnowEnabled(this)
        b.swWinterSnow.isChecked = snowEnabled
        b.layoutWinterSnowOptions.visibility = if (snowEnabled) View.VISIBLE else View.GONE
        b.swWinterSnow.setOnCheckedChangeListener { _, isChecked ->
            WinterThemeManager.setSnowEnabled(this, isChecked)
            if (!PrimeTransitions.areAnimationsDisabled(this)) {
                TransitionManager.beginDelayedTransition(
                    b.cardWinterBanner,
                    AutoTransition().apply { duration = 180L }
                )
            }
            b.layoutWinterSnowOptions.visibility = if (isChecked) View.VISIBLE else View.GONE
            syncSnowPreviews()
        }
        b.rowWinterSnow.setOnClickListener { b.swWinterSnow.toggle() }

        b.toggleGroupWinterStyle.clearOnButtonCheckedListeners()
        val styleBtnId = when (WinterThemeManager.getSnowflakeStyle(this)) {
            WinterThemeManager.SnowflakeStyle.DOTS -> R.id.btnWinterStyleDots
            WinterThemeManager.SnowflakeStyle.M3E_SHAPES -> R.id.btnWinterStyleM3e
            WinterThemeManager.SnowflakeStyle.MIXED -> R.id.btnWinterStyleMixed
        }
        b.toggleGroupWinterStyle.check(styleBtnId)
        b.toggleGroupWinterStyle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val style = when (checkedId) {
                R.id.btnWinterStyleDots -> WinterThemeManager.SnowflakeStyle.DOTS
                R.id.btnWinterStyleMixed -> WinterThemeManager.SnowflakeStyle.MIXED
                else -> WinterThemeManager.SnowflakeStyle.M3E_SHAPES
            }
            WinterThemeManager.setSnowflakeStyle(this, style)
            styleWinterToggleGroups()
            syncSnowPreviews()
        }

        fun bindWinterSlider(
            slider: Slider,
            label: TextView,
            initialValue: Int,
            onSave: (Int) -> Unit
        ) {
            slider.clearOnChangeListeners()
            val clamped = initialValue.toFloat().coerceIn(slider.valueFrom, slider.valueTo)
            slider.value = clamped
            label.text = getString(R.string.settings_percent_format, clamped.toInt())
            slider.addOnChangeListener { _, value, fromUser ->
                val intVal = value.toInt()
                label.text = getString(R.string.settings_percent_format, intVal)
                if (fromUser) {
                    onSave(intVal)
                    syncSnowPreviews()
                }
            }
        }

        bindWinterSlider(
            b.sliderWinterIntensity,
            b.tvWinterIntensityValue,
            WinterThemeManager.getSnowIntensity(this)
        ) { WinterThemeManager.setSnowIntensity(this, it) }

        b.swWinterDrifts.setOnCheckedChangeListener(null)
        val driftsEnabled = WinterThemeManager.isSnowdriftsEnabled(this)
        b.swWinterDrifts.isChecked = driftsEnabled
        b.layoutWinterDriftHeight.visibility = if (driftsEnabled) View.VISIBLE else View.GONE
        b.swWinterDrifts.setOnCheckedChangeListener { _, isChecked ->
            WinterThemeManager.setSnowdriftsEnabled(this, isChecked)
            if (!PrimeTransitions.areAnimationsDisabled(this)) {
                TransitionManager.beginDelayedTransition(
                    b.cardWinterBanner,
                    AutoTransition().apply { duration = 180L }
                )
            }
            b.layoutWinterDriftHeight.visibility = if (isChecked) View.VISIBLE else View.GONE
            syncSnowPreviews()
        }
        b.rowWinterDrifts.setOnClickListener { b.swWinterDrifts.toggle() }

        bindWinterSlider(
            b.sliderWinterDriftHeight,
            b.tvWinterDriftHeightValue,
            WinterThemeManager.getSnowdriftHeight(this)
        ) { WinterThemeManager.setSnowdriftHeight(this, it) }

        b.toggleGroupWinterNightMode.clearOnButtonCheckedListeners()
        val nightBtnId = when (WinterThemeManager.getWinterNightMode(this)) {
            WinterThemeManager.WinterNightMode.AUTO -> R.id.btnWinterNightAuto
            WinterThemeManager.WinterNightMode.LIGHT -> R.id.btnWinterNightLight
            WinterThemeManager.WinterNightMode.DARK -> R.id.btnWinterNightDark
        }
        b.toggleGroupWinterNightMode.check(nightBtnId)
        b.toggleGroupWinterNightMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val mode = when (checkedId) {
                R.id.btnWinterNightLight -> WinterThemeManager.WinterNightMode.LIGHT
                R.id.btnWinterNightDark -> WinterThemeManager.WinterNightMode.DARK
                else -> WinterThemeManager.WinterNightMode.AUTO
            }
            WinterThemeManager.setWinterNightMode(this, mode)
            ColorAccentManager.clearCache()
            AppCompatDelegate.setDefaultNightMode(
                WinterThemeManager.getNightModeForTheme(this, WinterThemeManager.THEME_WINTER)
            )
            PrimeApplication.refreshSplitEmbeddingRules(this)
            styleWinterToggleGroups()
            setupSwatches()
            updateAccentUi()
            syncSnowPreviews()
            sendBroadcast(Intent("com.messenger.prime.THEME_CHANGED").setPackage(packageName))
            sendBroadcast(Intent("com.messenger.prime.ACCENT_CHANGED").setPackage(packageName))
        }

        bindWinterSlider(
            b.sliderWinterSpeed,
            b.tvWinterSpeedValue,
            WinterThemeManager.getSnowSpeed(this)
        ) { WinterThemeManager.setSnowSpeed(this, it) }

        bindWinterSlider(
            b.sliderWinterSize,
            b.tvWinterSizeValue,
            WinterThemeManager.getSnowSize(this)
        ) { WinterThemeManager.setSnowSize(this, it) }

        bindWinterSlider(
            b.sliderWinterWind,
            b.tvWinterWindValue,
            WinterThemeManager.getWindStrength(this)
        ) { WinterThemeManager.setWindStrength(this, it) }

        bindWinterSlider(
            b.sliderWinterOpacity,
            b.tvWinterOpacityValue,
            WinterThemeManager.getSnowOpacity(this)
        ) { WinterThemeManager.setSnowOpacity(this, it) }

        b.swWinterShowInChat.setOnCheckedChangeListener(null)
        b.swWinterShowInChat.isChecked = WinterThemeManager.isShowInChatEnabled(this)
        b.swWinterShowInChat.setOnCheckedChangeListener { _, isChecked ->
            WinterThemeManager.setShowInChatEnabled(this, isChecked)
            updateResetWinter()
        }
        b.rowWinterShowInChat.setOnClickListener { b.swWinterShowInChat.toggle() }

        b.btnResetWinter.setOnClickListener {
            val prevNight = WinterThemeManager.getWinterNightMode(this)
            WinterThemeManager.resetWinterPreferences(this)
            if (prevNight != WinterThemeManager.WinterNightMode.AUTO) {
                ColorAccentManager.clearCache()
                AppCompatDelegate.setDefaultNightMode(
                    WinterThemeManager.getNightModeForTheme(this, WinterThemeManager.THEME_WINTER)
                )
                PrimeApplication.refreshSplitEmbeddingRules(this)
                setupSwatches()
                sendBroadcast(Intent("com.messenger.prime.THEME_CHANGED").setPackage(packageName))
                sendBroadcast(Intent("com.messenger.prime.ACCENT_CHANGED").setPackage(packageName))
            }
            setupWinterBanner(true)
            updateAccentUi()
            syncSnowPreviews()
            PrimeNotification.show(this, getString(R.string.settings_winter_reset_toast))
        }

        styleWinterToggleGroups()
        updateResetWinter()
    }

    private fun styleWinterToggleGroups() {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val secondaryText = ContextCompat.getColor(this, R.color.prime_text_secondary)
        val dividerStroke = ContextCompat.getColor(this, R.color.prime_divider)
        val selectedBg = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, if (isDark) 52 else 28))
        val unselectedBg = ColorStateList.valueOf(Color.TRANSPARENT)
        val selectedStroke = ColorStateList.valueOf(accentColor)
        val unselectedStroke = ColorStateList.valueOf(dividerStroke)
        val strokePx = (1 * resources.displayMetrics.density).toInt().coerceAtLeast(1)

        fun styleGroup(group: MaterialButtonToggleGroup) {
            val checkedId = group.checkedButtonId
            for (i in 0 until group.childCount) {
                val btn = group.getChildAt(i) as? MaterialButton ?: continue
                btn.tag = "do_not_tint"
                val isSelected = btn.id == checkedId
                btn.backgroundTintList = if (isSelected) selectedBg else unselectedBg
                btn.setTextColor(if (isSelected) accentColor else secondaryText)
                btn.strokeColor = if (isSelected) selectedStroke else unselectedStroke
                btn.strokeWidth = strokePx
            }
        }

        styleGroup(b.toggleGroupWinterStyle)
        styleGroup(b.toggleGroupWinterNightMode)
    }

    private fun applyThemeChange(newTheme: String, clearSavedExplicitly: Boolean = false) {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentTheme = WinterThemeManager.getEffectiveTheme(this)

        if (newTheme != currentTheme || clearSavedExplicitly) {
            if (!clearSavedExplicitly) {
                sharedPrefs.edit().putString("app_theme", newTheme).apply()
            }

            val mode = WinterThemeManager.getNightModeForTheme(this, newTheme)
            AppCompatDelegate.setDefaultNightMode(mode)
            PrimeApplication.refreshSplitEmbeddingRules(this)

            if (newTheme == "teto_light" || newTheme == "teto_dark") {
                val tetoColor = if (newTheme == "teto_light") 0xFFD80032.toInt() else 0xFFFF4D6D.toInt()
                ColorAccentManager.setAccentCustom(this, tetoColor)
            } else if (currentTheme == "teto_light" || currentTheme == "teto_dark") {
                ColorAccentManager.setAccentDefault(this)
            }
            ColorAccentManager.clearCache()

            val displayName = SettingsSupport.getThemeDisplayName(this, newTheme)
            b.tvThemeSummary.text = displayName
            updateDetailSubtitle(b.root, displayName)
            updateThemeSelectionUI(newTheme)
            setupSwatches()
            updateAccentUi()

            WinterThemeManager.attachOrUpdateOverlay(this)
            WinterThemeManager.refreshAllAttachedOverlays()

            sendBroadcast(Intent("com.messenger.prime.THEME_CHANGED").setPackage(packageName))
            sendBroadcast(Intent("com.messenger.prime.ACCENT_CHANGED").setPackage(packageName))
        }
    }

    private fun setupNavStyleSection() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        var currentNavStyle = sharedPrefs.getString("navigation_style", "bottom_bar") ?: "bottom_bar"

        val updateNavStyleUi = { animate: Boolean ->
            val isIsland = currentNavStyle == "island"
            b.rbStyleIsland.isChecked = isIsland
            b.rbStyleBottomBar.isChecked = !isIsland
            b.btnResetNavStyle.visibility = if (!isIsland) View.VISIBLE else View.GONE

            if (animate) {
                TransitionManager.beginDelayedTransition(
                    b.cardNavStyleSection,
                    AutoTransition().apply { duration = 200L }
                )
            }
            b.layoutNavOrder.visibility = if (!isIsland) View.VISIBLE else View.GONE
            b.layoutNavIslandConfig.visibility = if (isIsland) View.VISIBLE else View.GONE

            val accentColor = ColorAccentManager.getCurrentAccentColor(this)
            val isNight = SettingsSupport.isDarkThemeActive(this)

            val radioTintList = ColorStateList(
                arrayOf(
                    intArrayOf(android.R.attr.state_checked),
                    intArrayOf(-android.R.attr.state_checked)
                ),
                intArrayOf(
                    accentColor,
                    if (isNight) Color.parseColor("#66FFFFFF") else Color.parseColor("#66000000")
                )
            )
            b.rbStyleIsland.buttonTintList = radioTintList
            b.rbStyleBottomBar.buttonTintList = radioTintList

            b.rbStyleIsland.setTextColor(
                if (isIsland) accentColor else ContextCompat.getColor(this, R.color.prime_text_primary)
            )
            b.rbStyleBottomBar.setTextColor(
                if (!isIsland) accentColor else ContextCompat.getColor(this, R.color.prime_text_primary)
            )

            val activeStrokePx = (2 * resources.displayMetrics.density).toInt()
            val inactiveStrokePx = (1 * resources.displayMetrics.density).toInt().coerceAtLeast(1)
            val inactiveStrokeColor = ContextCompat.getColor(this, R.color.prime_divider)
            b.cardStyleIsland.strokeColor = if (isIsland) accentColor else inactiveStrokeColor
            b.cardStyleIsland.strokeWidth = if (isIsland) activeStrokePx else inactiveStrokePx

            b.cardStyleBottomBar.strokeColor = if (!isIsland) accentColor else inactiveStrokeColor
            b.cardStyleBottomBar.strokeWidth = if (!isIsland) activeStrokePx else inactiveStrokePx

            b.vNavIslandPreviewAvatar.backgroundTintList = ColorStateList.valueOf(accentColor)
            b.ivNavBottomPreviewActiveTab.imageTintList = ColorStateList.valueOf(accentColor)

            if (!PrimeTransitions.areAnimationsDisabled(this)) {
                val decel = DecelerateInterpolator()
                b.cardStyleIsland.animate().cancel()
                b.cardStyleIsland.animate()
                    .scaleX(if (isIsland) 1.02f else 1.0f)
                    .scaleY(if (isIsland) 1.02f else 1.0f)
                    .setDuration(180)
                    .setInterpolator(decel)
                    .start()

                b.cardStyleBottomBar.animate().cancel()
                b.cardStyleBottomBar.animate()
                    .scaleX(if (!isIsland) 1.02f else 1.0f)
                    .scaleY(if (!isIsland) 1.02f else 1.0f)
                    .setDuration(180)
                    .setInterpolator(decel)
                    .start()
            }
        }

        val setStyle = { style: String ->
            if (currentNavStyle != style) {
                currentNavStyle = style
                sharedPrefs.edit().putString("navigation_style", style).apply()
                updateNavStyleUi(true)
                updateHeroAppearanceShowcase()
                sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
            }
        }

        b.btnResetNavStyle.setOnClickListener {
            sharedPrefs.edit().remove("navigation_style").apply()
            setStyle("island")
        }

        b.switchAiContactIsland.setOnCheckedChangeListener(null)
        b.switchAiContactIsland.isChecked = sharedPrefs.getBoolean("ai_chat_contact_enabled", true)
        b.switchAiContactIsland.setOnCheckedChangeListener { _, isChecked ->
            sharedPrefs.edit().putBoolean("ai_chat_contact_enabled", isChecked).apply()
            sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
        }
        b.rowAiContactIsland.setOnClickListener { b.switchAiContactIsland.toggle() }

        b.switchIslandPullToSettings.setOnCheckedChangeListener(null)
        b.switchIslandPullToSettings.isChecked = sharedPrefs.getBoolean("island_pull_to_settings_enabled", true)
        b.switchIslandPullToSettings.setOnCheckedChangeListener { _, isChecked ->
            sharedPrefs.edit().putBoolean("island_pull_to_settings_enabled", isChecked).apply()
            sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
        }
        b.rowIslandPullToSettings.setOnClickListener { b.switchIslandPullToSettings.toggle() }

        b.switchNavShowLabels.setOnCheckedChangeListener(null)
        b.switchNavShowLabels.isChecked = sharedPrefs.getBoolean("nav_show_labels", false)
        b.switchNavShowLabels.setOnCheckedChangeListener { _, isChecked ->
            sharedPrefs.edit().putBoolean("nav_show_labels", isChecked).apply()
            sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
        }
        b.rowNavShowLabels.setOnClickListener { b.switchNavShowLabels.toggle() }

        b.switchArchiveEnabled.setOnCheckedChangeListener(null)
        b.switchArchiveEnabled.isChecked = ArchiveManager.isArchiveEnabled(this)
        b.switchArchiveEnabled.setOnCheckedChangeListener { _, isChecked ->
            ArchiveManager.setArchiveEnabled(this, isChecked)
            sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
            updateArchivePreviewAndSwipeUi()
        }
        b.rowArchiveEnabled.setOnClickListener { b.switchArchiveEnabled.toggle() }

        val openArchiveClick = View.OnClickListener {
            PrimeTransitions.startActivityWithTransition(this, Intent(this, ArchiveActivity::class.java))
        }
        b.cardArchiveSettingsPreview.setOnClickListener(openArchiveClick)
        b.btnOpenArchiveFromSettings.setOnClickListener(openArchiveClick)

        setupInlineLeftSwipeWheel()
        updateArchivePreviewAndSwipeUi()
        updateNavStyleUi(false)

        b.cardStyleIsland.setOnClickListener { setStyle("island"); updateArchivePreviewAndSwipeUi() }
        b.rbStyleIsland.setOnClickListener { setStyle("island"); updateArchivePreviewAndSwipeUi() }
        b.cardStyleBottomBar.setOnClickListener { setStyle("bottom_bar"); updateArchivePreviewAndSwipeUi() }
        b.rbStyleBottomBar.setOnClickListener { setStyle("bottom_bar"); updateArchivePreviewAndSwipeUi() }

        setupNavOrderSection()
    }

    private var archivePreviewAnimator: android.animation.AnimatorSet? = null
    private var isArchivePreviewRunning = false

    private fun stopArchiveOpenPreviewAnimation() {
        isArchivePreviewRunning = false
        archivePreviewAnimator?.cancel()
        archivePreviewAnimator = null
    }

    private fun startArchiveOpenPreviewAnimation(navStyle: String, accent: Int) {
        if (!::b.isInitialized || isFinishing || isDestroyed) return
        stopArchiveOpenPreviewAnimation()
        isArchivePreviewRunning = true

        val density = resources.displayMetrics.density
        val isIsland = navStyle == "island"
        val textPrimary = ContextCompat.getColor(this@SettingsAppearanceActivity, R.color.prime_text_primary)
        b.mockArchiveIslandPill.visibility = if (isIsland) View.VISIBLE else View.GONE
        b.mockArchiveBottomPill.visibility = if (isIsland) View.GONE else View.VISIBLE

        b.flArchiveHowToStage.background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = 14f * density
            setColor(ContextCompat.getColor(this@SettingsAppearanceActivity, R.color.prime_surface))
        }
        b.viewArchiveTouchIndicator.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(accent, 96))
            setStroke((2f * density).toInt().coerceAtLeast(1), accent)
        }
        b.viewArchiveTouchIndicator.translationX = if (isIsland) (-28f * density) else (-45f * density)
        b.viewArchiveTouchIndicator.translationY = if (isIsland) (-26f * density) else (28f * density)
        b.layoutArchiveMockScreen.background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = 16f * density
            setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(accent, 34))
            setStroke((1f * density).toInt().coerceAtLeast(1), accent)
        }

        fun runCycle() {
            if (!isArchivePreviewRunning || !::b.isInitialized || isFinishing || isDestroyed) return

            val activePill = if (isIsland) b.mockArchiveIslandPill else b.mockArchiveBottomPill
            b.layoutArchiveMockNav.alpha = 1f
            b.layoutArchiveMockNav.scaleX = 1f
            b.layoutArchiveMockNav.scaleY = 1f
            activePill.scaleX = 1f
            activePill.scaleY = 1f
            activePill.translationY = 0f
            b.tvMockPrimeWord.setTextColor(textPrimary)
            b.ivMockBottomChats.imageTintList = android.content.res.ColorStateList.valueOf(textPrimary)
            b.ivMockBottomChats.scaleX = 1f
            b.ivMockBottomChats.scaleY = 1f

            b.layoutArchiveMockScreen.alpha = 0f
            b.layoutArchiveMockScreen.scaleX = if (isIsland) 0.88f else 0.96f
            b.layoutArchiveMockScreen.scaleY = if (isIsland) 0.88f else 0.96f
            b.layoutArchiveMockScreen.translationY = if (isIsland) (-14f * density) else (22f * density)

            b.viewArchiveTouchIndicator.alpha = 0f
            b.viewArchiveTouchIndicator.scaleX = 0.6f
            b.viewArchiveTouchIndicator.scaleY = 0.6f

            val touchFadeIn = android.animation.ObjectAnimator.ofFloat(b.viewArchiveTouchIndicator, View.ALPHA, 0f, 1f).setDuration(200L)
            val touchScaleInX = android.animation.ObjectAnimator.ofFloat(b.viewArchiveTouchIndicator, View.SCALE_X, 0.6f, 1.0f).setDuration(200L)
            val touchScaleInY = android.animation.ObjectAnimator.ofFloat(b.viewArchiveTouchIndicator, View.SCALE_Y, 0.6f, 1.0f).setDuration(200L)
            val pillPressX = android.animation.ObjectAnimator.ofFloat(activePill, View.SCALE_X, 1f, 0.95f).setDuration(200L)
            val pillPressY = android.animation.ObjectAnimator.ofFloat(activePill, View.SCALE_Y, 1f, 0.95f).setDuration(200L)
            val chatsIconPressX = android.animation.ObjectAnimator.ofFloat(b.ivMockBottomChats, View.SCALE_X, 1f, 0.82f).setDuration(200L)
            val chatsIconPressY = android.animation.ObjectAnimator.ofFloat(b.ivMockBottomChats, View.SCALE_Y, 1f, 0.82f).setDuration(200L)
            val pillPressShift = android.animation.ObjectAnimator.ofFloat(
                activePill,
                View.TRANSLATION_Y,
                0f,
                if (isIsland) (-1.5f * density) else (2f * density)
            ).setDuration(200L)

            val pressSet = android.animation.AnimatorSet().apply {
                if (isIsland) {
                    playTogether(touchFadeIn, touchScaleInX, touchScaleInY, pillPressX, pillPressY, pillPressShift)
                } else {
                    playTogether(touchFadeIn, touchScaleInX, touchScaleInY, pillPressX, pillPressY, pillPressShift, chatsIconPressX, chatsIconPressY)
                }
                startDelay = 340L
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationStart(animation: android.animation.Animator) {
                        if (!::b.isInitialized) return
                        if (isIsland) {
                            b.tvMockPrimeWord.setTextColor(accent)
                        } else {
                            b.ivMockBottomChats.imageTintList = android.content.res.ColorStateList.valueOf(accent)
                        }
                    }
                })
            }

            val holdPulseX = android.animation.ObjectAnimator.ofFloat(b.viewArchiveTouchIndicator, View.SCALE_X, 1.0f, 1.3f, 1.05f).setDuration(600L)
            val holdPulseY = android.animation.ObjectAnimator.ofFloat(b.viewArchiveTouchIndicator, View.SCALE_Y, 1.0f, 1.3f, 1.05f).setDuration(600L)
            val holdSet = android.animation.AnimatorSet().apply {
                playTogether(holdPulseX, holdPulseY)
            }

            val navFadeOut = android.animation.ObjectAnimator.ofFloat(b.layoutArchiveMockNav, View.ALPHA, 1f, 0f).setDuration(240L)
            val touchFadeOut = android.animation.ObjectAnimator.ofFloat(b.viewArchiveTouchIndicator, View.ALPHA, 1f, 0f).setDuration(180L)
            val screenFadeIn = android.animation.ObjectAnimator.ofFloat(b.layoutArchiveMockScreen, View.ALPHA, 0f, 1f).setDuration(280L)
            val screenScaleX = android.animation.ObjectAnimator.ofFloat(b.layoutArchiveMockScreen, View.SCALE_X, b.layoutArchiveMockScreen.scaleX, 1f).setDuration(280L)
            val screenScaleY = android.animation.ObjectAnimator.ofFloat(b.layoutArchiveMockScreen, View.SCALE_Y, b.layoutArchiveMockScreen.scaleY, 1f).setDuration(280L)
            val screenSlideIn = android.animation.ObjectAnimator.ofFloat(
                b.layoutArchiveMockScreen,
                View.TRANSLATION_Y,
                if (isIsland) (-14f * density) else (22f * density),
                0f
            ).setDuration(280L)
            val openSet = android.animation.AnimatorSet().apply {
                playTogether(navFadeOut, touchFadeOut, screenFadeIn, screenScaleX, screenScaleY, screenSlideIn)
            }

            val screenFadeOut = android.animation.ObjectAnimator.ofFloat(b.layoutArchiveMockScreen, View.ALPHA, 1f, 0f).apply {
                duration = 250L
                startDelay = 1100L
            }

            val cycle = android.animation.AnimatorSet().apply {
                playSequentially(pressSet, holdSet, openSet, screenFadeOut)
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (isArchivePreviewRunning && ::b.isInitialized && !isFinishing && !isDestroyed) {
                            b.flArchiveHowToStage.postDelayed({ runCycle() }, 180L)
                        }
                    }
                })
            }
            archivePreviewAnimator = cycle
            cycle.start()
        }

        runCycle()
    }

    private fun updateArchivePreviewAndSwipeUi() {
        if (!::b.isInitialized) return
        val enabled = ArchiveManager.isArchiveEnabled(this)
        b.cardArchiveSettingsPreview.visibility = if (enabled) View.VISIBLE else View.GONE
        updateLeftSwipeSelectionText(ArchiveManager.getChatLeftSwipeAction(this))
        if (!enabled) {
            stopArchiveOpenPreviewAnimation()
            return
        }

        val accent = ArchiveManager.resolveAccentColor(this)
        val iconRes = ArchiveManager.getCustomIconDrawableRes(ArchiveManager.getCustomIcon(this))
        val customTitle = ArchiveManager.getCustomTitle(this)

        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val navStyle = sharedPrefs.getString("navigation_style", "bottom_bar") ?: "bottom_bar"

        b.ivArchivePreviewIcon.visibility = if (ArchiveManager.isShowHeaderIcon(this)) View.VISIBLE else View.GONE
        b.ivArchivePreviewIcon.setImageResource(iconRes)
        b.ivArchivePreviewIcon.imageTintList = android.content.res.ColorStateList.valueOf(accent)
        b.btnOpenArchiveFromSettings.setTextColor(accent)
        b.ivArchiveMockOpenIcon.setImageResource(iconRes)
        b.ivArchiveMockOpenIcon.imageTintList = android.content.res.ColorStateList.valueOf(accent)
        b.tvArchiveMockOpenTitle.text = "$customTitle открыт"

        b.tvArchivePreviewTitle.text = "Как открыть $customTitle"
        b.tvArchivePreviewSubtitle.text = if (navStyle == "island") {
            "Зажмите надпись «Prime» в островке"
        } else {
            "Зажмите иконку «Чаты» в панели"
        }

        startArchiveOpenPreviewAnimation(navStyle, accent)
    }

    private fun updateLeftSwipeSelectionText(action: String) {
        if (!::b.isInitialized) return
        b.tvLeftSwipeActionValue.text = if (action == ArchiveManager.DEFAULT_CHAT_LEFT_SWIPE_ACTION) {
            ArchiveManager.getChatLeftSwipeDisplayLabel(action)
        } else {
            "${ArchiveManager.getChatLeftSwipeLabel(action)} • по умолчанию: ${ArchiveManager.getChatLeftSwipeLabel(ArchiveManager.DEFAULT_CHAT_LEFT_SWIPE_ACTION)}"
        }
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun setupInlineLeftSwipeWheel() {
        val options = listOf(
            "archive" to "В архив",
            "delete" to "Удалить чат (по умолчанию)",
            "pin" to "Закрепить / Открепить",
            "mute" to "Отключить / Включить звук",
            "none" to "Отключено"
        )
        val current = ArchiveManager.getChatLeftSwipeAction(this)
        var selectedIndex = options.indexOfFirst { it.first == current }.takeIf { it >= 0 } ?: 1

        val density = resources.displayMetrics.density
        val itemHeightPx = (44 * density).toInt()
        val textPrimary = ContextCompat.getColor(this, R.color.prime_text_primary)
        val textSecondary = ContextCompat.getColor(this, R.color.prime_text_secondary)
        val accent = ColorAccentManager.getCurrentAccentColor(this)

        b.viewLeftSwipeWheelHighlight.background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = 14f * density
            setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(accent, 26))
            setStroke((1.5f * density).toInt().coerceAtLeast(1), accent)
        }

        val layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this)
        b.rvLeftSwipeWheel.layoutManager = layoutManager
        b.rvLeftSwipeWheel.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN,
                android.view.MotionEvent.ACTION_MOVE -> v.parent?.requestDisallowInterceptTouchEvent(true)
                android.view.MotionEvent.ACTION_UP,
                android.view.MotionEvent.ACTION_CANCEL -> v.parent?.requestDisallowInterceptTouchEvent(false)
            }
            false
        }

        val snapHelper = androidx.recyclerview.widget.LinearSnapHelper()
        b.rvLeftSwipeWheel.onFlingListener = null
        snapHelper.attachToRecyclerView(b.rvLeftSwipeWheel)

        b.rvLeftSwipeWheel.adapter = object : androidx.recyclerview.widget.RecyclerView.Adapter<androidx.recyclerview.widget.RecyclerView.ViewHolder>() {
            override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): androidx.recyclerview.widget.RecyclerView.ViewHolder {
                val tv = android.widget.TextView(parent.context).apply {
                    layoutParams = androidx.recyclerview.widget.RecyclerView.LayoutParams(
                        androidx.recyclerview.widget.RecyclerView.LayoutParams.MATCH_PARENT,
                        itemHeightPx
                    )
                    gravity = android.view.Gravity.CENTER
                    textSize = 14.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }
                return object : androidx.recyclerview.widget.RecyclerView.ViewHolder(tv) {}
            }

            override fun getItemCount(): Int = options.size

            override fun onBindViewHolder(holder: androidx.recyclerview.widget.RecyclerView.ViewHolder, position: Int) {
                val tv = holder.itemView as android.widget.TextView
                tv.text = options[position].second
                val isCenter = position == selectedIndex
                tv.setTextColor(if (isCenter) textPrimary else textSecondary)
                tv.alpha = if (isCenter) 1f else 0.42f
                tv.scaleX = if (isCenter) 1f else 0.9f
                tv.scaleY = if (isCenter) 1f else 0.9f
                tv.setOnClickListener {
                    if (position != selectedIndex) {
                        selectedIndex = position
                        val chosen = options[position].first
                        ArchiveManager.setChatLeftSwipeAction(this@SettingsAppearanceActivity, chosen)
                        updateLeftSwipeSelectionText(chosen)
                        b.rvLeftSwipeWheel.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                    }
                    b.rvLeftSwipeWheel.smoothScrollToPosition(position)
                }
            }
        }

        fun styleWheelChildren() {
            val centerY = b.rvLeftSwipeWheel.height / 2f
            if (centerY <= 0f) return
            for (i in 0 until b.rvLeftSwipeWheel.childCount) {
                val child = b.rvLeftSwipeWheel.getChildAt(i) ?: continue
                val childCenter = (child.top + child.bottom) / 2f
                val dist = kotlin.math.abs(centerY - childCenter)
                val fraction = (1f - (dist / (itemHeightPx * 1.25f))).coerceIn(0f, 1f)
                child.alpha = 0.4f + 0.6f * fraction
                val scale = 0.88f + 0.12f * fraction
                child.scaleX = scale
                child.scaleY = scale
                (child as? android.widget.TextView)?.setTextColor(
                    if (fraction > 0.65f) textPrimary else textSecondary
                )
            }
        }

        fun commitSnappedCenter(recyclerView: androidx.recyclerview.widget.RecyclerView, haptic: Boolean) {
            val snapView = snapHelper.findSnapView(layoutManager) ?: return
            val pos = layoutManager.getPosition(snapView)
            if (pos in options.indices) {
                val chosen = options[pos].first
                val changed = pos != selectedIndex
                selectedIndex = pos
                ArchiveManager.setChatLeftSwipeAction(this@SettingsAppearanceActivity, chosen)
                updateLeftSwipeSelectionText(chosen)
                if (changed && haptic) {
                    recyclerView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                }
            }
        }

        b.rvLeftSwipeWheel.clearOnScrollListeners()
        b.rvLeftSwipeWheel.addOnScrollListener(object : androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: androidx.recyclerview.widget.RecyclerView, dx: Int, dy: Int) {
                styleWheelChildren()
                commitSnappedCenter(recyclerView, haptic = true)
            }

            override fun onScrollStateChanged(recyclerView: androidx.recyclerview.widget.RecyclerView, newState: Int) {
                if (newState == androidx.recyclerview.widget.RecyclerView.SCROLL_STATE_IDLE) {
                    styleWheelChildren()
                    commitSnappedCenter(recyclerView, haptic = false)
                }
            }
        })

        b.rvLeftSwipeWheel.post {
            layoutManager.scrollToPositionWithOffset(selectedIndex, 0)
            b.rvLeftSwipeWheel.post { styleWheelChildren() }
        }
    }

    private fun setupNavOrderSection() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val defaultOrder = "chats,ai,hub,profile"
        val currentOrderStr = sharedPrefs.getString("nav_buttons_order", defaultOrder) ?: defaultOrder
        val currentOrder = currentOrderStr.split(",")
            .filter { it.isNotEmpty() && it != "devices" }
            .map { if (it == "search" || it == "downloads") "hub" else it }
            .distinct()

        val isHubVisible = {
            if (sharedPrefs.contains("nav_button_hub_visible")) {
                sharedPrefs.getBoolean("nav_button_hub_visible", true)
            } else {
                sharedPrefs.getBoolean("nav_button_search_visible", true) ||
                    sharedPrefs.getBoolean("nav_button_downloads_visible", true)
            }
        }

        val updateResetNavOrderVisibility = {
            val orderStr = (sharedPrefs.getString("nav_buttons_order", defaultOrder) ?: defaultOrder)
                .split(",")
                .filter { it.isNotEmpty() && it != "devices" }
                .map { if (it == "search" || it == "downloads") "hub" else it }
                .distinct()
                .joinToString(",")
            val isChanged = orderStr != defaultOrder ||
                !sharedPrefs.getBoolean("nav_button_chats_visible", true) ||
                !sharedPrefs.getBoolean("nav_button_ai_visible", true) ||
                !isHubVisible()
            b.btnResetNavOrder.visibility = if (isChanged) View.VISIBLE else View.GONE
        }

        updateResetNavOrderVisibility()

        b.btnResetNavOrder.setOnClickListener {
            sharedPrefs.edit()
                .remove("nav_buttons_order")
                .remove("nav_button_chats_visible")
                .remove("nav_button_devices_visible")
                .remove("nav_button_ai_visible")
                .remove("nav_button_hub_visible")
                .remove("nav_button_search_visible")
                .remove("nav_button_downloads_visible")
                .apply()
            setupNavOrderSection()
            sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
        }

        val buttonConfigs = mutableListOf<BottomBarButtonConfig>()
        val allIds = listOf("chats", "ai", "hub", "profile")
        val orderToUse = if (currentOrder.containsAll(allIds)) currentOrder else defaultOrder.split(",")

        for (id in orderToUse) {
            when (id) {
                "chats" -> buttonConfigs.add(
                    BottomBarButtonConfig("chats", getString(R.string.settings_nav_order_chats), R.drawable.ic_nav_chats, sharedPrefs.getBoolean("nav_button_chats_visible", true))
                )
                "ai" -> buttonConfigs.add(
                    BottomBarButtonConfig("ai", getString(R.string.settings_nav_order_ai), R.drawable.ic_prime_ai, sharedPrefs.getBoolean("nav_button_ai_visible", true))
                )
                "hub" -> buttonConfigs.add(
                    BottomBarButtonConfig("hub", getString(R.string.settings_nav_order_search_hub), R.drawable.ic_hub, isHubVisible())
                )
                "profile" -> buttonConfigs.add(
                    BottomBarButtonConfig("profile", getString(R.string.settings_nav_order_profile), R.drawable.ic_person, true, isMandatory = true)
                )
            }
        }

        val commitNavConfig = {
            val newOrder = buttonConfigs.joinToString(",") { it.id }
            val editor = sharedPrefs.edit()
            editor.putString("nav_buttons_order", newOrder)
            buttonConfigs.forEach {
                if (it.id != "profile") {
                    editor.putBoolean("nav_button_${it.id}_visible", it.isVisible)
                    if (it.id == "hub") {
                        editor.putBoolean("nav_button_search_visible", it.isVisible)
                        editor.putBoolean("nav_button_downloads_visible", it.isVisible)
                    }
                }
            }
            editor.apply()
            updateResetNavOrderVisibility()
            sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
        }

        lateinit var touchHelper: ItemTouchHelper
        val adapter = NavButtonsAdapter(
            items = buttonConfigs,
            onConfigChanged = { commitNavConfig() },
            onStartDrag = { holder -> touchHelper.startDrag(holder) }
        )

        touchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN,
            0
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                val from = viewHolder.bindingAdapterPosition
                val to = target.bindingAdapterPosition
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false
                adapter.moveItem(from, to)
                return true
            }

            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                commitNavConfig()
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}
        })

        b.rvNavButtons.layoutManager = LinearLayoutManager(this)
        b.rvNavButtons.adapter = adapter
        touchHelper.attachToRecyclerView(b.rvNavButtons)
    }

    private fun setupCategoriesAndNotesSection() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)

        b.switchCategoryChips.setOnCheckedChangeListener(null)
        b.switchCategoryChips.isChecked = sharedPrefs.getBoolean("category_chips_enabled", true)
        b.switchCategoryChips.setOnCheckedChangeListener { _, isChecked ->
            sharedPrefs.edit().putBoolean("category_chips_enabled", isChecked).apply()
            sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
        }
        b.rowCategoryChips.setOnClickListener { b.switchCategoryChips.toggle() }

        b.switchNotesChat.setOnCheckedChangeListener(null)
        b.switchNotesChat.isChecked = sharedPrefs.getBoolean("notes_chat_enabled", true)
        b.switchNotesChat.setOnCheckedChangeListener { _, isChecked ->
            sharedPrefs.edit().putBoolean("notes_chat_enabled", isChecked).apply()
            sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
        }
        b.rowNotesChat.setOnClickListener { b.switchNotesChat.toggle() }

        b.btnAddCustomCategory.setOnClickListener {
            showAddCustomCategoryDialog()
        }

        renderCategoriesList()
    }

    private fun renderCategoriesList() {
        b.containerCategoriesList.removeAllViews()

        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val jsonStr = sharedPrefs.getString("custom_categories_json", "[]") ?: "[]"
        val customCats = mutableListOf<Triple<String, String, List<String>>>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id", "")
                val name = obj.optString("name", "")
                val chatsArr = obj.optJSONArray("chats")
                val chatsList = mutableListOf<String>()
                if (chatsArr != null) {
                    for (j in 0 until chatsArr.length()) {
                        chatsList.add(chatsArr.optString(j))
                    }
                }
                if (id.isNotEmpty() && name.isNotEmpty()) {
                    customCats.add(Triple(id, name, chatsList))
                }
            }
        } catch (_: Exception) {}

        if (customCats.isEmpty()) {
            val tvEmpty = TextView(this).apply {
                text = getString(R.string.settings_custom_categories_empty)
                setTextColor(ContextCompat.getColor(this@SettingsAppearanceActivity, R.color.prime_text_secondary))
                textSize = 12f
                setPadding(0, 4, 0, 4)
            }
            b.containerCategoriesList.addView(tvEmpty)
            return
        }

        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val density = resources.displayMetrics.density
        val pad = (8 * density).toInt()
        val btnSize = (40 * density).toInt()
        val btnPad = (10 * density).toInt()
        val typedArray = obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackgroundBorderless))
        val borderlessRes = typedArray.getResourceId(0, 0)
        typedArray.recycle()

        for (index in customCats.indices) {
            val (catId, catName, catChats) = customCats[index]

            val itemRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = (48 * density).toInt()
                setPadding(0, pad, 0, pad)
            }

            val textLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = pad
                }
            }

            val tvTitle = TextView(this).apply {
                text = catName
                setTextColor(ContextCompat.getColor(this@SettingsAppearanceActivity, R.color.prime_text_primary))
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }

            val chatsSummary = if (catChats.isEmpty()) {
                getString(R.string.settings_custom_category_no_chats_in)
            } else {
                getString(R.string.settings_custom_category_chats_format, catChats.joinToString(", "))
            }
            val tvSubtitle = TextView(this).apply {
                text = chatsSummary
                setTextColor(ContextCompat.getColor(this@SettingsAppearanceActivity, R.color.prime_text_secondary))
                textSize = 12f
            }

            textLayout.addView(tvTitle)
            textLayout.addView(tvSubtitle)
            itemRow.addView(textLayout)

            val btnEdit = ImageButton(this).apply {
                layoutParams = LinearLayout.LayoutParams(btnSize, btnSize)
                setImageResource(R.drawable.ic_edit)
                setBackgroundResource(borderlessRes)
                imageTintList = ColorStateList.valueOf(accentColor)
                setPadding(btnPad, btnPad, btnPad, btnPad)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setOnClickListener { showEditCustomCategoryDialog(catId, catName, catChats) }
            }
            itemRow.addView(btnEdit)

            if (index > 0) {
                val btnUp = ImageButton(this).apply {
                    layoutParams = LinearLayout.LayoutParams(btnSize, btnSize)
                    setImageResource(R.drawable.ic_arrow_up)
                    setBackgroundResource(borderlessRes)
                    imageTintList = ColorStateList.valueOf(accentColor)
                    setPadding(btnPad, btnPad, btnPad, btnPad)
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    setOnClickListener { moveCategory(index, index - 1) }
                }
                itemRow.addView(btnUp)
            }

            if (index < customCats.size - 1) {
                val btnDown = ImageButton(this).apply {
                    layoutParams = LinearLayout.LayoutParams(btnSize, btnSize)
                    setImageResource(R.drawable.ic_expand_more)
                    setBackgroundResource(borderlessRes)
                    imageTintList = ColorStateList.valueOf(accentColor)
                    setPadding(btnPad, btnPad, btnPad, btnPad)
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    setOnClickListener { moveCategory(index, index + 1) }
                }
                itemRow.addView(btnDown)
            }

            val btnDelete = ImageButton(this).apply {
                layoutParams = LinearLayout.LayoutParams(btnSize, btnSize)
                setImageResource(R.drawable.ic_trash)
                setBackgroundResource(borderlessRes)
                imageTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(this@SettingsAppearanceActivity, R.color.prime_danger)
                )
                setPadding(btnPad, btnPad, btnPad, btnPad)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setOnClickListener {
                    deleteCustomCategory(catId)
                    renderCategoriesList()
                    PrimeNotification.show(
                        this@SettingsAppearanceActivity,
                        getString(R.string.settings_custom_category_deleted_format, catName)
                    )
                    sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
                }
            }
            itemRow.addView(btnDelete)

            b.containerCategoriesList.addView(itemRow)
        }
    }

    private fun moveCategory(fromIdx: Int, toIdx: Int) {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val jsonStr = sharedPrefs.getString("custom_categories_json", "[]") ?: "[]"
        try {
            val array = JSONArray(jsonStr)
            if (fromIdx in 0 until array.length() && toIdx in 0 until array.length()) {
                val list = mutableListOf<JSONObject>()
                for (i in 0 until array.length()) list.add(array.getJSONObject(i))
                val moved = list.removeAt(fromIdx)
                list.add(toIdx, moved)
                val newArray = JSONArray()
                list.forEach { newArray.put(it) }
                sharedPrefs.edit().putString("custom_categories_json", newArray.toString()).apply()
                renderCategoriesList()
                sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
            }
        } catch (_: Exception) {}
    }

    private fun showEditCustomCategoryDialog(catId: String, currentName: String, currentChats: List<String>) {
        val density = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, (4 * density).toInt(), 0, (4 * density).toInt())
        }

        val inputName = PrimeBlurDialog.createStyledInput(
            context = this@SettingsAppearanceActivity,
            hint = getString(R.string.settings_custom_category_name_hint),
            initialText = currentName
        )
        container.addView(inputName)

        val chatNames = collectAvailableChatNames()
        val selectedChats = currentChats.toMutableSet()
        if (chatNames.isNotEmpty()) {
            val tvLabel = TextView(this).apply {
                text = getString(R.string.settings_custom_category_select_chats)
                setTextColor(ContextCompat.getColor(this@SettingsAppearanceActivity, R.color.prime_text_secondary))
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(0, (16 * density).toInt(), 0, (8 * density).toInt())
            }
            container.addView(tvLabel)

            val maxHeightPx = (240 * density).toInt()
            val scrollView = object : ScrollView(this) {
                override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                    val cappedSpec = MeasureSpec.makeMeasureSpec(maxHeightPx, MeasureSpec.AT_MOST)
                    super.onMeasure(widthMeasureSpec, cappedSpec)
                }
            }
            val listContainer = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }
            for (chatName in chatNames) {
                val cb = CheckBox(this).apply {
                    text = chatName
                    textSize = 14f
                    minimumHeight = (48 * density).toInt()
                    setTextColor(ContextCompat.getColor(this@SettingsAppearanceActivity, R.color.prime_text_primary))
                    isChecked = selectedChats.contains(chatName)
                    setOnCheckedChangeListener { _, isChecked ->
                        if (isChecked) selectedChats.add(chatName) else selectedChats.remove(chatName)
                    }
                }
                listContainer.addView(cb)
            }
            scrollView.addView(listContainer)
            container.addView(scrollView)
        }

        PrimeBlurDialog.show(
            activity = this,
            title = getString(R.string.settings_custom_category_edit),
            message = null,
            positiveText = getString(R.string.action_save),
            negativeText = getString(R.string.action_cancel),
            customView = container,
            onPositive = {
                val categoryName = inputName.text.toString().trim()
                if (categoryName.isNotEmpty()) {
                    updateCustomCategory(catId, categoryName, selectedChats.toList())
                    renderCategoriesList()
                    PrimeNotification.show(this, getString(R.string.settings_custom_category_updated))
                    sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
                }
            }
        )
    }

    private fun showAddCustomCategoryDialog() {
        val density = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, (4 * density).toInt(), 0, (4 * density).toInt())
        }

        val inputName = PrimeBlurDialog.createStyledInput(
            context = this@SettingsAppearanceActivity,
            hint = getString(R.string.settings_custom_category_name_example)
        )
        container.addView(inputName)

        val chatNames = collectAvailableChatNames()
        val selectedChats = mutableSetOf<String>()
        if (chatNames.isNotEmpty()) {
            val tvLabel = TextView(this).apply {
                text = getString(R.string.settings_custom_category_select_for)
                setTextColor(ContextCompat.getColor(this@SettingsAppearanceActivity, R.color.prime_text_secondary))
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(0, (16 * density).toInt(), 0, (8 * density).toInt())
            }
            container.addView(tvLabel)

            val maxHeightPx = (240 * density).toInt()
            val scrollView = object : ScrollView(this) {
                override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                    val cappedSpec = MeasureSpec.makeMeasureSpec(maxHeightPx, MeasureSpec.AT_MOST)
                    super.onMeasure(widthMeasureSpec, cappedSpec)
                }
            }
            val listContainer = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }
            for (chatName in chatNames) {
                val cb = CheckBox(this).apply {
                    text = chatName
                    textSize = 14f
                    minimumHeight = (48 * density).toInt()
                    setTextColor(ContextCompat.getColor(this@SettingsAppearanceActivity, R.color.prime_text_primary))
                    setOnCheckedChangeListener { _, isChecked ->
                        if (isChecked) selectedChats.add(chatName) else selectedChats.remove(chatName)
                    }
                }
                listContainer.addView(cb)
            }
            scrollView.addView(listContainer)
            container.addView(scrollView)
        }

        PrimeBlurDialog.show(
            activity = this,
            title = getString(R.string.settings_custom_category_create_title),
            message = null,
            positiveText = getString(R.string.action_save),
            negativeText = getString(R.string.action_cancel),
            customView = container,
            onPositive = {
                val categoryName = inputName.text.toString().trim()
                if (categoryName.isNotEmpty()) {
                    saveCustomCategory(categoryName, selectedChats.toList())
                    renderCategoriesList()
                    PrimeNotification.show(
                        this,
                        getString(R.string.settings_custom_category_created_format, categoryName)
                    )
                    sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
                }
            }
        )
    }

    private fun collectAvailableChatNames(): List<String> {
        val jsonChats = ChatHistoryManager.getPersistedChatsJson(this)
        val chatNames = mutableListOf<String>()
        try {
            val array = JSONArray(jsonChats)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val name = obj.optString("name", "")
                if (name.isNotEmpty() && name != "Заметки" && name != "AI Prime Chat" && !chatNames.contains(name)) {
                    chatNames.add(name)
                }
            }
        } catch (_: Exception) {}
        return chatNames
    }

    private fun updateCustomCategory(id: String, name: String, chats: List<String>) {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val jsonStr = sharedPrefs.getString("custom_categories_json", "[]") ?: "[]"
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                if (obj.optString("id") == id) {
                    obj.put("name", name)
                    val chatsArray = JSONArray()
                    chats.forEach { chatsArray.put(it) }
                    obj.put("chats", chatsArray)
                    break
                }
            }
            sharedPrefs.edit().putString("custom_categories_json", array.toString()).apply()
        } catch (_: Exception) {}
    }

    private fun saveCustomCategory(name: String, chats: List<String>) {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val jsonStr = sharedPrefs.getString("custom_categories_json", "[]") ?: "[]"
        val array = try { JSONArray(jsonStr) } catch (_: Exception) { JSONArray() }

        val newObj = JSONObject().apply {
            put("id", "cat_${System.currentTimeMillis()}")
            put("name", name)
            val chatsArray = JSONArray()
            chats.forEach { chatsArray.put(it) }
            put("chats", chatsArray)
        }
        array.put(newObj)
        sharedPrefs.edit().putString("custom_categories_json", array.toString()).apply()
    }

    private fun deleteCustomCategory(id: String) {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val jsonStr = sharedPrefs.getString("custom_categories_json", "[]") ?: "[]"
        try {
            val array = JSONArray(jsonStr)
            val newArray = JSONArray()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                if (obj.optString("id") != id) {
                    newArray.put(obj)
                }
            }
            sharedPrefs.edit().putString("custom_categories_json", newArray.toString()).apply()
        } catch (_: Exception) {}
    }

    private fun setupAccentSection() {
        val updateResetAccentVisibility = {
            b.btnResetAccent.visibility =
                if (ColorAccentManager.getAccentType(this) != ColorAccentManager.ACCENT_TYPE_DEFAULT) View.VISIBLE
                else View.GONE
        }
        updateResetAccentVisibility()

        b.btnResetAccent.setOnClickListener {
            ColorAccentManager.setAccentDefault(this)
            onAccentColorChanged()
            updateResetAccentVisibility()
        }

        b.switchMonetAccent.setOnCheckedChangeListener(null)
        b.switchMonetAccent.isChecked = (ColorAccentManager.getAccentType(this) == ColorAccentManager.ACCENT_TYPE_SYSTEM)
        b.switchMonetAccent.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                ColorAccentManager.setAccentSystem(this)
            } else if (ColorAccentManager.getAccentType(this) == ColorAccentManager.ACCENT_TYPE_SYSTEM) {
                ColorAccentManager.setAccentDefault(this)
            }
            onAccentColorChanged()
            updateResetAccentVisibility()
        }
        b.rowMonetAccent.setOnClickListener { b.switchMonetAccent.toggle() }

        setupSwatches()
        b.btnCustomPicker.setOnClickListener { showCustomColorSpectrumPicker() }
    }

    private fun setupSwatches() {
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val accentType = ColorAccentManager.getAccentType(this)
        val density = resources.displayMetrics.density
        val dp40 = (40 * density).toInt()
        val dp8 = (8 * density).toInt()
        val strokeColorDefault = ContextCompat.getColor(this, R.color.chat_island_stroke)
        val activeRingLight = ContextCompat.getColor(this, R.color.prime_text_primary)

        b.layoutSwatches.tag = "do_not_tint"
        b.layoutSwatches.removeAllViews()

        ColorAccentManager.PRESET_COLORS.forEachIndexed { index, preset ->
            val swatchColor = if (isDark) preset.darkColor else preset.lightColor
            val isSelected = when (accentType) {
                ColorAccentManager.ACCENT_TYPE_SYSTEM -> false
                ColorAccentManager.ACCENT_TYPE_DEFAULT -> index == 0
                ColorAccentManager.ACCENT_TYPE_CUSTOM -> (swatchColor == accentColor) ||
                    (preset.lightColor == accentColor || preset.darkColor == accentColor)
                else -> index == 0
            }

            val btn = MaterialButton(this).apply {
                tag = "do_not_tint"
                layoutParams = LinearLayout.LayoutParams(dp40, dp40).apply { marginEnd = dp8 }
                insetTop = 0
                insetBottom = 0
                cornerRadius = dp40 / 2
                backgroundTintList = ColorStateList.valueOf(swatchColor)
                if (isSelected) {
                    val ringColor = if (ColorUtils.calculateLuminance(swatchColor) > 0.6) activeRingLight else Color.WHITE
                    strokeColor = ColorStateList.valueOf(ringColor)
                    strokeWidth = (2.5f * density).toInt()
                } else {
                    strokeColor = ColorStateList.valueOf(strokeColorDefault)
                    strokeWidth = (1 * density).toInt()
                }
                setOnClickListener {
                    if (index == 0) {
                        ColorAccentManager.setAccentDefault(this@SettingsAppearanceActivity)
                    } else {
                        ColorAccentManager.setAccentCustom(this@SettingsAppearanceActivity, swatchColor)
                    }
                    onAccentColorChanged()
                }
            }
            b.layoutSwatches.addView(btn)
        }
    }

    private fun onAccentColorChanged() {
        updateAccentUi()
        sendBroadcast(Intent("com.messenger.prime.ACCENT_CHANGED").setPackage(packageName))
        SettingsSupport.restartApp(this)
    }

    private fun showCustomColorSpectrumPicker() {
        val dialogBinding = DialogColorPickerBinding.inflate(layoutInflater)
        dialogBinding.root.setViewTreeLifecycleOwner(this)
        dialogBinding.root.setViewTreeSavedStateRegistryOwner(this)
        dialogBinding.btnPipette.visibility = View.GONE

        val blurCard = dialogBinding.root.findViewById<BlurView>(R.id.blurDialogCard)
        if (blurCard != null) {
            val rootView = window.decorView.findViewById<ViewGroup>(android.R.id.content)
                ?: window.decorView as ViewGroup
            val overlayColor = getDefaultBlurOverlayColor(this)
            blurCard.setupBlur(rootView, 16f, overlayColor, window.decorView.background)
        }

        val dialog = MaterialAlertDialogBuilder(this, R.style.Theme_Prime_AlertDialog)
            .setView(dialogBinding.root)
            .create()

        dialog.window?.let { win ->
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            win.setDimAmount(0.35f)
        }

        dialog.setOnShowListener {
            if (blurCard != null && !PrimeTransitions.areAnimationsDisabled(this)) {
                val density = resources.displayMetrics.density
                blurCard.alpha = 0f
                blurCard.scaleX = 0.94f
                blurCard.scaleY = 0.94f
                blurCard.translationY = 16f * density
                blurCard.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .translationY(0f)
                    .setDuration(200L)
                    .setInterpolator(androidx.interpolator.view.animation.FastOutSlowInInterpolator())
                    .start()
            }
        }

        var selectedColorInt = ColorAccentManager.getCurrentAccentColor(this)
        var isInternalChange = false

        fun updateDialogColors(color: Int) {
            if (isInternalChange) return
            isInternalChange = true
            try {
                dialogBinding.viewColorPreview.backgroundTintList = ColorStateList.valueOf(color)
                val hexStr = String.format("#%06X", 0xFFFFFF and color)
                if (dialogBinding.etHex.text?.toString() != hexStr) dialogBinding.etHex.setText(hexStr)
                val rStr = Color.red(color).toString()
                if (dialogBinding.etR.text?.toString() != rStr) dialogBinding.etR.setText(rStr)
                val gStr = Color.green(color).toString()
                if (dialogBinding.etG.text?.toString() != gStr) dialogBinding.etG.setText(gStr)
                val bStr = Color.blue(color).toString()
                if (dialogBinding.etB.text?.toString() != bStr) dialogBinding.etB.setText(bStr)
            } catch (_: Exception) {
            } finally {
                isInternalChange = false
            }
        }

        updateDialogColors(selectedColorInt)

        dialogBinding.spectrumView.setOnColorChangedListener { color ->
            selectedColorInt = color
            updateDialogColors(color)
        }

        val rgbWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (isInternalChange) return
                try {
                    val r = dialogBinding.etR.text.toString().toInt().coerceIn(0, 255)
                    val g = dialogBinding.etG.text.toString().toInt().coerceIn(0, 255)
                    val bVal = dialogBinding.etB.text.toString().toInt().coerceIn(0, 255)
                    val color = Color.rgb(r, g, bVal)
                    selectedColorInt = color
                    isInternalChange = true
                    dialogBinding.etHex.setText(String.format("#%06X", 0xFFFFFF and color))
                    dialogBinding.viewColorPreview.backgroundTintList = ColorStateList.valueOf(color)
                } catch (_: Exception) {
                } finally {
                    isInternalChange = false
                }
            }
        }

        val hexWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (isInternalChange) return
                try {
                    val color = Color.parseColor(s.toString())
                    selectedColorInt = color
                    isInternalChange = true
                    dialogBinding.etR.setText(Color.red(color).toString())
                    dialogBinding.etG.setText(Color.green(color).toString())
                    dialogBinding.etB.setText(Color.blue(color).toString())
                    dialogBinding.viewColorPreview.backgroundTintList = ColorStateList.valueOf(color)
                } catch (_: Exception) {
                } finally {
                    isInternalChange = false
                }
            }
        }

        dialogBinding.etHex.addTextChangedListener(hexWatcher)
        dialogBinding.etR.addTextChangedListener(rgbWatcher)
        dialogBinding.etG.addTextChangedListener(rgbWatcher)
        dialogBinding.etB.addTextChangedListener(rgbWatcher)

        dialogBinding.btnApplyColor.setOnClickListener {
            try {
                var hex = dialogBinding.etHex.text.toString().trim()
                if (!hex.startsWith("#")) hex = "#$hex"
                selectedColorInt = Color.parseColor(hex)
            } catch (_: Exception) {}

            ColorAccentManager.setAccentCustom(this, selectedColorInt)
            onAccentColorChanged()
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun setupBlurIntensitySection() {
        val previewClearBg = ColorDrawable(ContextCompat.getColor(this, R.color.prime_base))
        b.blurPreviewInputBar.setupBlur(
            rootView = b.layoutBlurPreviewStage,
            blurRadius = 20f,
            frameClearDrawable = previewClearBg
        )

        val updateBlurUi = { level: Int ->
            val clamped = level.coerceIn(0, 100)
            b.tvBlurIntensityValue.text = getString(R.string.settings_percent_format, clamped)
            b.tvBlurSummary.text = when {
                clamped <= 15 -> getString(R.string.settings_blur_level_glass)
                clamped >= 95 -> getString(R.string.settings_blur_level_full)
                else -> getString(R.string.settings_blur_level_balanced)
            }
            b.btnResetBlurIntensity.visibility = if (clamped != DEFAULT_BLUR_INTENSITY) View.VISIBLE else View.GONE
            applyBlurIntensity(b.blurPreviewInputBar, baseRadius = 20f, level = clamped)
        }

        val initialLevel = getBlurIntensity(this)
        b.sliderBlurIntensity.clearOnChangeListeners()
        b.sliderBlurIntensity.value = initialLevel.toFloat()
        updateBlurUi(initialLevel)
        b.blurPreviewInputBar.doOnLayout {
            applyBlurIntensity(
                b.blurPreviewInputBar,
                baseRadius = 20f,
                level = b.sliderBlurIntensity.value.toInt()
            )
        }

        b.sliderBlurIntensity.addOnChangeListener { _, value, fromUser ->
            val level = value.toInt().coerceIn(0, 100)
            updateBlurUi(level)
            if (fromUser) {
                setBlurIntensity(this, level)
            }
        }

        b.sliderBlurIntensity.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {}

            override fun onStopTrackingTouch(slider: Slider) {
                sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
            }
        })

        b.btnResetBlurIntensity.setOnClickListener {
            b.sliderBlurIntensity.value = DEFAULT_BLUR_INTENSITY.toFloat()
            setBlurIntensity(this, DEFAULT_BLUR_INTENSITY)
            updateBlurUi(DEFAULT_BLUR_INTENSITY)
            sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
        }
    }

    private fun setupLavaBackgroundSection() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val isDark = SettingsSupport.isDarkThemeActive(this)

        b.composeLavaPreview.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        val renderPreview = {
            val currentLavaOn = sharedPrefs.getBoolean("settings_lava_bg", true)
            val animsDisabled = PrimeTransitions.areAnimationsDisabled(this)
            b.composeLavaPreview.setContent {
                PrimeTheme(darkTheme = isDark) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (currentLavaOn && !animsDisabled) {
                            AnimatedBackground(darkTheme = isDark, ignoreSettingsToggle = false)
                        } else {
                            Text(
                                text = stringResource(R.string.settings_lava_preview_off),
                                color = colorResource(R.color.prime_text_secondary),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        b.switchLavaBg.setOnCheckedChangeListener(null)
        val isLavaOn = sharedPrefs.getBoolean("settings_lava_bg", true)
        b.switchLavaBg.isChecked = isLavaOn
        b.btnResetLava.visibility = if (!isLavaOn) View.VISIBLE else View.GONE
        renderPreview()

        b.btnResetLava.setOnClickListener {
            b.switchLavaBg.isChecked = true
        }

        b.switchLavaBg.setOnCheckedChangeListener { _, isChecked ->
            sharedPrefs.edit().putBoolean("settings_lava_bg", isChecked).apply()
            b.btnResetLava.visibility = if (!isChecked) View.VISIBLE else View.GONE
            renderPreview()
            LavaBackgroundState.onActivityResumed()
            sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
            SettingsSupport.restartApp(this)
        }
    }

    private fun setupAvatarFrameRotationSection() {
        b.switchAvatarFrameRotation.setOnCheckedChangeListener(null)
        b.sliderAvatarFrameSpeed.clearOnChangeListeners()
        b.sliderAvatarFrameSpeed.clearOnSliderTouchListeners()

        val savedSpeed = AvatarFrameHelper.getFrameRotationSpeedPercent(this)
        b.sliderAvatarFrameSpeed.value = savedSpeed.toFloat()

        syncAvatarFrameRotationRowState()

        b.switchAvatarFrameRotation.setOnCheckedChangeListener { _, isChecked ->
            if (isUpdatingFrameRotationUi) return@setOnCheckedChangeListener
            AvatarFrameHelper.setFrameRotationEnabled(this, isChecked)
            syncAvatarFrameRotationRowState()
        }

        b.rowAvatarFrameRotation.setOnClickListener {
            if (b.switchAvatarFrameRotation.isEnabled) {
                b.switchAvatarFrameRotation.toggle()
            }
        }

        b.sliderAvatarFrameSpeed.addOnChangeListener { _, value, fromUser ->
            val snapped = AvatarFrameHelper.normalizeRotationSpeedPercent(value.toInt())
            updateAvatarFrameSpeedUi(snapped)
            if (fromUser) {
                AvatarFrameHelper.setFrameRotationSpeedPercent(this, snapped, notify = false)
                AvatarFrameHelper.syncFrameRotation(b.avatarFramePreview, this)
                updateAvatarFramePreviewStatus()
            }
        }

        b.sliderAvatarFrameSpeed.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {}

            override fun onStopTrackingTouch(slider: Slider) {
                sendBroadcast(Intent(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED).setPackage(packageName))
            }
        })

        b.btnResetAvatarFrameSpeed.setOnClickListener {
            val defaultSpeed = AvatarFrameHelper.DEFAULT_ROTATION_SPEED_PERCENT
            b.sliderAvatarFrameSpeed.value = defaultSpeed.toFloat()
            AvatarFrameHelper.setFrameRotationSpeedPercent(this, defaultSpeed, notify = true)
            syncAvatarFrameRotationRowState()
        }
    }

    private fun updateAvatarFrameSpeedUi(speedPercent: Int) {
        val label = AvatarFrameHelper.formatRotationSpeedLabel(speedPercent)
        b.tvAvatarFrameSpeedValue.text = getString(R.string.settings_appearance_frame_speed_format, label)
        b.btnResetAvatarFrameSpeed.visibility =
            if (speedPercent != AvatarFrameHelper.DEFAULT_ROTATION_SPEED_PERCENT) View.VISIBLE else View.GONE
    }

    private fun updateAvatarFramePreviewStatus() {
        val frameKey = AvatarFrameHelper.getSavedFrameKey(this)
        b.tvAvatarFramePreviewName.text = AvatarFrameHelper.getDisplayName(this, frameKey)
        b.tvAvatarFramePreviewStatus.text = when {
            PrimeTransitions.areAnimationsDisabled(this) ->
                getString(R.string.settings_appearance_frame_rotation_disabled_global)
            frameKey == AvatarFrameHelper.DEFAULT_FRAME_KEY ->
                getString(R.string.settings_account_frame_default_name)
            !AvatarFrameHelper.isFrameRotationEnabled(this) ->
                getString(R.string.settings_lava_preview_off)
            else -> {
                val speedText = getString(
                    R.string.settings_appearance_frame_speed_format,
                    AvatarFrameHelper.formatRotationSpeedLabel(AvatarFrameHelper.getFrameRotationSpeedPercent(this))
                )
                "${getString(R.string.settings_appearance_frame_speed_title)} · $speedText"
            }
        }
    }

    private fun syncAvatarFrameRotationRowState() {
        val globalDisabled = PrimeTransitions.areAnimationsDisabled(this)
        val isDefaultFrame = AvatarFrameHelper.isDefaultFrame(this)
        val savedRotationEnabled = AvatarFrameHelper.isFrameRotationEnabled(this)
        val canToggleRotation = !globalDisabled && !isDefaultFrame
        val effectiveChecked = canToggleRotation && savedRotationEnabled

        isUpdatingFrameRotationUi = true
        b.switchAvatarFrameRotation.isEnabled = canToggleRotation
        b.switchAvatarFrameRotation.isChecked = effectiveChecked
        isUpdatingFrameRotationUi = false

        b.rowAvatarFrameRotation.isClickable = canToggleRotation
        b.rowAvatarFrameRotation.alpha = if (canToggleRotation) 1f else 0.55f
        b.tvSubtitleAvatarFrameRotation.text = getString(
            when {
                globalDisabled -> R.string.settings_appearance_frame_rotation_disabled_global
                isDefaultFrame -> R.string.settings_appearance_frame_rotation_disabled_default
                else -> R.string.settings_appearance_frame_rotation_sub
            }
        )

        val speedPercent = AvatarFrameHelper.getFrameRotationSpeedPercent(this)
        if (b.sliderAvatarFrameSpeed.value.toInt() != speedPercent) {
            b.sliderAvatarFrameSpeed.value = speedPercent.toFloat()
        }
        updateAvatarFrameSpeedUi(speedPercent)

        val speedEnabled = canToggleRotation && effectiveChecked
        b.sliderAvatarFrameSpeed.isEnabled = speedEnabled
        b.btnResetAvatarFrameSpeed.isEnabled = speedEnabled
        b.layoutAvatarFrameSpeed.alpha = if (speedEnabled) 1f else 0.50f

        AvatarFrameHelper.bindFrameLayout(b.avatarFramePreview, this, strokeWidthDp = 1.5f)
        val avatarUri = AvatarManager.getMyAvatarUri(this)
        val previewName = AvatarManager.getMyDisplayName(this).ifBlank { getString(R.string.settings_default_me) }
        val previewSizePx = (56 * resources.displayMetrics.density).toInt()
        if (!avatarUri.isNullOrEmpty()) {
            b.ivAvatarFramePreview.visibility = View.VISIBLE
            b.tvAvatarFramePreviewInitial.visibility = View.GONE
            AvatarFrameHelper.loadFullBleedAvatar(
                context = this,
                avatarSource = avatarUri,
                imageView = b.ivAvatarFramePreview,
                fallbackName = previewName,
                sizePx = previewSizePx
            )
        } else {
            b.ivAvatarFramePreview.visibility = View.GONE
            b.tvAvatarFramePreviewInitial.visibility = View.VISIBLE
            b.tvAvatarFramePreviewInitial.text = previewName.take(1).uppercase()
            b.tvAvatarFramePreviewInitial.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 0f
                setColor(ColorAccentManager.getAvatarColor(previewName))
            }
        }
        updateAvatarFramePreviewStatus()
        AvatarFrameHelper.syncFrameRotation(b.avatarFramePreview, this)
    }

    private fun setupDisableAnimationsSection() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        b.switchDisableAnimations.setOnCheckedChangeListener(null)
        b.switchDisableAnimations.isChecked = sharedPrefs.getBoolean("disable_animations", false)
        b.switchDisableAnimations.setOnCheckedChangeListener { _, isChecked ->
            sharedPrefs.edit().putBoolean("disable_animations", isChecked).apply()
            PrimeTransitions.applyGlobalAnimationScale(this)
            syncAvatarFrameRotationRowState()
            sendBroadcast(Intent("com.messenger.prime.ANIMATIONS_TOGGLED").setPackage(packageName))
        }
        b.rowDisableAnimations.setOnClickListener { b.switchDisableAnimations.toggle() }
    }

    private fun updateAccentUi() {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val colorStateList = ColorStateList.valueOf(accentColor)

        SettingsSupport.applyM3EBadgeIcon(b.ivIconTheme, accentColor, M3EShapes.flower, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivWinterBannerIcon, accentColor, M3EShapes.cookie12Sided, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconNavStyle, accentColor, M3EShapes.cookie4Sided, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconCategoriesAndNotes, accentColor, M3EShapes.cookie6Sided, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconAccent, accentColor, M3EShapes.verySunny, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconBlurIntensity, accentColor, M3EShapes.gem, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconLava, accentColor, M3EShapes.clover4Leaf, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconAvatarFrameRotation, accentColor, M3EShapes.sunny, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconDisableAnimations, accentColor, M3EShapes.circle, isDark)

        b.tvTitleTheme.setTextColor(accentColor)
        b.tvWinterBannerTitle.setTextColor(accentColor)
        b.tvTitleNavStyle.setTextColor(accentColor)
        b.tvTitleCategoriesAndNotes.setTextColor(accentColor)
        b.tvTitleAccent.setTextColor(accentColor)
        b.tvTitleBlurIntensity.setTextColor(accentColor)
        b.tvTitleLava.setTextColor(accentColor)
        b.tvTitleAvatarFrameRotation.setTextColor(accentColor)
        b.tvTitleDisableAnimations.setTextColor(accentColor)

        val inactiveTrackTint = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, 60))
        val haloTint = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, 32))
        listOf(
            b.sliderBlurIntensity,
            b.sliderAvatarFrameSpeed,
            b.sliderWinterIntensity,
            b.sliderWinterDriftHeight,
            b.sliderWinterSpeed,
            b.sliderWinterSize,
            b.sliderWinterWind,
            b.sliderWinterOpacity
        ).forEach { slider ->
            slider.thumbTintList = colorStateList
            slider.trackActiveTintList = colorStateList
            slider.trackInactiveTintList = inactiveTrackTint
            slider.haloTintList = haloTint
        }
        listOf(
            b.tvBlurIntensityValue,
            b.tvAvatarFrameSpeedValue,
            b.tvWinterIntensityValue,
            b.tvWinterDriftHeightValue,
            b.tvWinterSpeedValue,
            b.tvWinterSizeValue,
            b.tvWinterWindValue,
            b.tvWinterOpacityValue
        ).forEach { it.setTextColor(accentColor) }
        listOf(
            b.ivBlurPreviewEmoji,
            b.ivBlurPreviewAttach,
            b.ivBlurPreviewSend
        ).forEach { it.imageTintList = colorStateList }
        b.tvBlurPreviewSampleMsg.backgroundTintList = colorStateList
        b.tvBlurPreviewSampleMsg.setTextColor(ColorAccentManager.getOnAccentColor(accentColor))
        b.vNavIslandPreviewAvatar.backgroundTintList = colorStateList
        b.ivNavBottomPreviewActiveTab.imageTintList = colorStateList

        val matchedPreset = ColorAccentManager.PRESET_COLORS.find {
            it.lightColor == accentColor || it.darkColor == accentColor
        }
        val lightPreviewTint = ColorStateList.valueOf(matchedPreset?.lightColor ?: accentColor)
        val darkPreviewTint = ColorStateList.valueOf(matchedPreset?.darkColor ?: accentColor)
        b.vThemeSystemBubbleOutLight.backgroundTintList = lightPreviewTint
        b.vThemeSystemBubbleOutDark.backgroundTintList = darkPreviewTint
        b.vThemeLightBubbleOut.backgroundTintList = lightPreviewTint
        b.vThemeDarkBubbleOut.backgroundTintList = darkPreviewTint

        styleWinterToggleGroups()

        b.tvAccentSummary.text = ColorAccentManager.getAccentSummary(this)
        b.vAccentColorPreview.backgroundTintList = colorStateList

        val tonalBg = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, if (isDark) 52 else 26))
        listOf(b.btnCustomPicker, b.btnAddCustomCategory).forEach { btn ->
            btn.tag = "do_not_tint"
            btn.backgroundTintList = tonalBg
            btn.setTextColor(accentColor)
            btn.iconTint = colorStateList
            btn.strokeWidth = 0
        }

        updateHeroAppearanceShowcase()
        ColorAccentManager.tintViewTree(b.root, accentColor)
    }

    private fun updateHeroAppearanceShowcase() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentTheme = WinterThemeManager.getEffectiveTheme(this)
        val currentNavStyle = sharedPrefs.getString("navigation_style", "bottom_bar") ?: "bottom_bar"
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val accentTint = ColorStateList.valueOf(accentColor)

        val isIsland = currentNavStyle == "island"
        b.layoutHeroPreviewIsland.visibility = if (isIsland) View.VISIBLE else View.GONE
        b.layoutHeroPreviewBottomBar.visibility = if (!isIsland) View.VISIBLE else View.GONE

        b.vHeroIslandDot.backgroundTintList = accentTint
        b.vHeroPreviewBubbleOut.backgroundTintList = accentTint
        b.vHeroBottomTabActive.backgroundTintList = accentTint
        b.vHeroAccentDot.backgroundTintList = accentTint

        b.tvHeroThemeBadge.text = SettingsSupport.getThemeDisplayName(this, currentTheme)
        b.tvHeroAccentBadge.text = ColorAccentManager.getAccentSummary(this)
        b.vAppearanceHeroWallpaper.updateThemeColors(skipImageDecode = true, forcePreviewShapes = true)

        val showHeroSnow = currentTheme == WinterThemeManager.THEME_WINTER &&
            (WinterThemeManager.isSnowEnabled(this) || WinterThemeManager.isSnowdriftsEnabled(this))
        b.vAppearanceHeroSnow.visibility = if (showHeroSnow) View.VISIBLE else View.GONE
        if (showHeroSnow) {
            b.vAppearanceHeroSnow.reloadConfig()
        }
        b.vCardWinterPreviewSnow.reloadConfig()
    }
}

data class BottomBarButtonConfig(
    val id: String,
    val title: String,
    val iconRes: Int,
    var isVisible: Boolean,
    val isMandatory: Boolean = false
)

class NavButtonsAdapter(
    private val items: MutableList<BottomBarButtonConfig>,
    private val onConfigChanged: () -> Unit,
    private val onStartDrag: (RecyclerView.ViewHolder) -> Unit
) : RecyclerView.Adapter<NavButtonsAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(android.R.id.icon)
        val tvTitle: TextView = view.findViewById(android.R.id.title)
        val switchVisibility: MaterialSwitch = view.findViewById(android.R.id.checkbox)
        val ivDragHandle: ImageView = view.findViewById(android.R.id.icon2)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val context = parent.context
        val scale = context.resources.displayMetrics.density
        val view = LinearLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = (48 * scale).toInt()

            val paddingV = (8 * scale).toInt()
            setPadding(0, paddingV, 0, paddingV)

            val typedArray = context.obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground))
            setBackgroundResource(typedArray.getResourceId(0, 0))
            typedArray.recycle()

            val icon = ImageView(context).apply {
                id = android.R.id.icon
                layoutParams = LinearLayout.LayoutParams((24 * scale).toInt(), (24 * scale).toInt()).apply {
                    marginEnd = (16 * scale).toInt()
                }
            }
            addView(icon)

            val title = TextView(context).apply {
                id = android.R.id.title
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setTextColor(ContextCompat.getColor(context, R.color.prime_text_primary))
                textSize = 15f
            }
            addView(title)

            val switch = MaterialSwitch(context).apply {
                id = android.R.id.checkbox
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            addView(switch)

            val dragHandleSize = (40 * scale).toInt()
            val dragHandlePad = (8 * scale).toInt()
            val dragHandle = ImageView(context).apply {
                id = android.R.id.icon2
                layoutParams = LinearLayout.LayoutParams(dragHandleSize, dragHandleSize).apply {
                    marginStart = (8 * scale).toInt()
                }
                setPadding(dragHandlePad, dragHandlePad, dragHandlePad, dragHandlePad)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setImageResource(R.drawable.ic_drag_handle)
                imageTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.prime_text_secondary)
                )
            }
            addView(dragHandle)
        }
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.ivIcon.setImageResource(item.iconRes)
        val accent = ColorAccentManager.getCurrentAccentColor(holder.itemView.context)
        holder.ivIcon.imageTintList = ColorStateList.valueOf(accent)
        holder.tvTitle.text = item.title

        holder.switchVisibility.setOnCheckedChangeListener(null)
        holder.switchVisibility.isChecked = item.isVisible
        holder.switchVisibility.isEnabled = !item.isMandatory
        holder.switchVisibility.alpha = if (item.isMandatory) 0.5f else 1f

        holder.switchVisibility.setOnCheckedChangeListener { _, isChecked ->
            item.isVisible = isChecked
            onConfigChanged()
        }

        holder.itemView.isClickable = !item.isMandatory
        holder.itemView.setOnClickListener {
            if (!item.isMandatory) {
                holder.switchVisibility.toggle()
            }
        }

        holder.ivDragHandle.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                onStartDrag(holder)
            }
            false
        }
    }

    override fun getItemCount() = items.size

    fun moveItem(fromPosition: Int, toPosition: Int) {
        val item = items.removeAt(fromPosition)
        items.add(toPosition, item)
        notifyItemMoved(fromPosition, toPosition)
    }
}
