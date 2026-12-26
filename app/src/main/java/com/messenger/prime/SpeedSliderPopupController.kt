package com.messenger.prime

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.AccelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.google.android.material.slider.Slider
import eightbitlab.com.blurview.BlurView
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class SpeedSliderPopupController(
    private val menuBlur: BlurView,
    private val itemsContainer: ViewGroup,
    private val dismissView: View,
    private val anchorButton: TextView,
    private val onSpeedChanged: (Float) -> Unit
) {
    companion object {
        private val STEP_PRESETS = floatArrayOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        private val QUICK_PRESETS = floatArrayOf(0.5f, 1.0f, 1.5f, 2.0f)
        private const val PREF_FILE = "PrimeLocalDB"
        private const val PREF_KEY = "video_note_playback_speed"

        @JvmStatic
        fun getSavedSpeed(context: Context): Float {
            val sp = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
            return sp.getFloat(PREF_KEY, 1.0f).coerceIn(0.5f, 3.0f)
        }

        @JvmStatic
        fun saveSpeed(context: Context, speed: Float) {
            val clamped = ((speed.coerceIn(0.5f, 3.0f) * 20f).roundToInt()) / 20f
            context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE).edit {
                putFloat(PREF_KEY, clamped)
            }
        }

        @JvmStatic
        fun formatCompactSpeed(speed: Float): String {
            val rounded = ((speed * 20f).roundToInt()) / 20f
            return when {
                abs(rounded - rounded.toInt()) < 0.01f -> String.format(Locale.US, "%d.0x", rounded.toInt())
                abs(rounded * 10f - (rounded * 10f).roundToInt()) < 0.05f -> String.format(Locale.US, "%.1fx", rounded)
                else -> String.format(Locale.US, "%.2fx", rounded)
            }
        }

        @JvmStatic
        fun nextStepSpeed(current: Float): Float {
            for (preset in STEP_PRESETS) {
                if (preset > current + 0.02f) {
                    return preset
                }
            }
            return STEP_PRESETS.first()
        }
    }

    private var isOpen = false
    private var isBlurInitialized = false
    private var isContentInflated = false
    private var tvSliderValue: TextView? = null
    private var slider: Slider? = null
    private var presetsContainer: LinearLayout? = null
    private var isUpdatingProgrammatically = false

    init {
        dismissView.setOnClickListener {
            closeAnimated()
        }
    }

    fun cycleNextSpeed() {
        val ctx = anchorButton.context
        val next = nextStepSpeed(getSavedSpeed(ctx))
        saveSpeed(ctx, next)
        anchorButton.text = formatCompactSpeed(next)
        anchorButton.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        anchorButton.animate().cancel()
        anchorButton.scaleX = 0.90f
        anchorButton.scaleY = 0.90f
        anchorButton.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(140L)
            .setInterpolator(FastOutSlowInInterpolator())
            .start()
        onSpeedChanged(next)
    }

    fun openAnimated() {
        val ctx = menuBlur.context
        ensureContentInflated(ctx)
        syncPopupUi(ctx, getSavedSpeed(ctx))

        if (!isBlurInitialized) {
            setupBlur(menuBlur)
            isBlurInitialized = true
        }

        isOpen = true
        val density = ctx.resources.displayMetrics.density
        dismissView.elevation = 30f * density
        menuBlur.elevation = 32f * density

        dismissView.visibility = View.VISIBLE
        dismissView.bringToFront()

        menuBlur.visibility = View.VISIBLE
        menuBlur.bringToFront()

        applyBlurIntensity(menuBlur, 18f)
        setBlurAutoUpdateSafe(menuBlur, true)
        menuBlur.post {
            if (isOpen) {
                setBlurAutoUpdateSafe(menuBlur, true)
                menuBlur.invalidate()
            }
        }

        menuBlur.pivotX = menuBlur.width.toFloat().coerceAtLeast(180f * density)
        menuBlur.pivotY = 0f
        menuBlur.scaleX = 0.92f
        menuBlur.scaleY = 0.92f
        menuBlur.alpha = 0f

        menuBlur.animate().cancel()
        menuBlur.animate()
            .scaleX(1.0f)
            .scaleY(1.0f)
            .alpha(1.0f)
            .setDuration(160L)
            .setInterpolator(FastOutSlowInInterpolator())
            .start()
    }

    fun closeAnimated(onComplete: (() -> Unit)? = null) {
        dismissView.visibility = View.GONE
        if (!isOpen) {
            menuBlur.visibility = View.GONE
            setBlurAutoUpdateSafe(menuBlur, false)
            onComplete?.invoke()
            return
        }

        isOpen = false
        menuBlur.animate().cancel()
        menuBlur.animate()
            .scaleX(0.92f)
            .scaleY(0.92f)
            .alpha(0f)
            .setDuration(130L)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                menuBlur.visibility = View.GONE
                menuBlur.scaleX = 1.0f
                menuBlur.scaleY = 1.0f
                menuBlur.alpha = 1.0f
                setBlurAutoUpdateSafe(menuBlur, false)
                onComplete?.invoke()
            }
            .start()
    }

    fun hideImmediate() {
        isOpen = false
        dismissView.visibility = View.GONE
        menuBlur.animate().cancel()
        menuBlur.visibility = View.GONE
        menuBlur.scaleX = 1f
        menuBlur.scaleY = 1f
        menuBlur.alpha = 1f
        setBlurAutoUpdateSafe(menuBlur, false)
    }

    private fun ensureContentInflated(context: Context) {
        if (isContentInflated) return
        isContentInflated = true
        itemsContainer.removeAllViews()
        val view = LayoutInflater.from(context).inflate(R.layout.layout_speed_slider_content, itemsContainer, false)
        itemsContainer.addView(view)

        tvSliderValue = view.findViewById(R.id.tvSpeedSliderValue)
        slider = view.findViewById(R.id.sliderPlaybackSpeed)
        presetsContainer = view.findViewById(R.id.layoutSpeedQuickPresets)

        slider?.addOnChangeListener { _, value, fromUser ->
            if (!fromUser || isUpdatingProgrammatically) return@addOnChangeListener
            val snapped = ((value.coerceIn(0.5f, 3.0f) * 20f).roundToInt()) / 20f
            saveSpeed(context, snapped)
            tvSliderValue?.text = String.format(Locale.US, "%.2fx", snapped)
            anchorButton.text = formatCompactSpeed(snapped)
            refreshPresetChips(context, snapped)
            onSpeedChanged(snapped)
        }
    }

    private fun syncPopupUi(context: Context, speed: Float) {
        val snapped = ((speed.coerceIn(0.5f, 3.0f) * 20f).roundToInt()) / 20f
        val accent = ColorAccentManager.getCurrentAccentColor(context)
        val csl = ColorStateList.valueOf(accent)
        val inactiveTrack = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accent, 52))

        tvSliderValue?.setTextColor(accent)
        tvSliderValue?.text = String.format(Locale.US, "%.2fx", snapped)

        isUpdatingProgrammatically = true
        slider?.apply {
            thumbTintList = csl
            trackActiveTintList = csl
            trackInactiveTintList = inactiveTrack
            value = snapped.coerceIn(valueFrom, valueTo)
        }
        isUpdatingProgrammatically = false

        refreshPresetChips(context, snapped)
    }

    private fun refreshPresetChips(context: Context, currentSpeed: Float) {
        val container = presetsContainer ?: return
        val density = context.resources.displayMetrics.density
        val accent = ColorAccentManager.getCurrentAccentColor(context)
        val onAccent = ColorAccentManager.getOnAccentColor(accent)
        val textPrimary = ContextCompat.getColor(context, R.color.prime_text_primary)
        val idleBg = ContextCompat.getColor(context, R.color.glass_white_10)
        val strokeCol = ContextCompat.getColor(context, R.color.chat_island_stroke)

        container.removeAllViews()
        QUICK_PRESETS.forEachIndexed { idx, preset ->
            val isSelected = abs(preset - currentSpeed) < 0.04f
            val tv = TextView(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, (34 * density).toInt(), 1f).apply {
                    if (idx > 0) marginStart = (6 * density).toInt()
                }
                gravity = Gravity.CENTER
                text = formatCompactSpeed(preset)
                textSize = 12f
                fontFeatureSettings = "tnum"
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (isSelected) onAccent else textPrimary)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 10f * density
                    setColor(if (isSelected) accent else idleBg)
                    if (!isSelected) {
                        setStroke((1 * density).toInt().coerceAtLeast(1), strokeCol)
                    }
                }
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    saveSpeed(context, preset)
                    anchorButton.text = formatCompactSpeed(preset)
                    syncPopupUi(context, preset)
                    onSpeedChanged(preset)
                    closeAnimated()
                }
            }
            container.addView(tv)
        }
    }

    private fun setupBlur(menu: BlurView) {
        try {
            val context = menu.context
            val activity = findActivity(context) ?: return
            val decorView = activity.window.decorView
            val rootView = decorView.findViewById<ViewGroup>(android.R.id.content)
                ?: (decorView as? ViewGroup)
                ?: return

            val density = context.resources.displayMetrics.density
            val cornerRadiusPx = 20f * density
            val overlayColor = getDefaultBlurOverlayColor(context)
            val windowBg = anchorButton.rootView?.background ?: decorView.background
            val blurTarget = findBlurTargetForAnchor(anchorButton, menu, rootView)
            if (blurTarget != null) {
                menu.setupBlurTarget(
                    blurTarget = blurTarget,
                    blurRadius = 18f,
                    tintColor = overlayColor,
                    frameClearDrawable = windowBg
                )
            } else {
                menu.setupBlur(
                    rootView = rootView,
                    blurRadius = 18f,
                    tintColor = overlayColor,
                    frameClearDrawable = windowBg
                )
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                menu.outlineAmbientShadowColor = Color.BLACK
                menu.outlineSpotShadowColor = Color.BLACK
            }
            menu.clipToOutline = true
            menu.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    if (view.width > 0 && view.height > 0) {
                        outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx)
                    }
                }
            }
            menu.invalidateOutline()
        } catch (t: Throwable) {
            Log.e("SpeedSliderPopup", "Speed BlurView setup error", t)
        }
    }
}
