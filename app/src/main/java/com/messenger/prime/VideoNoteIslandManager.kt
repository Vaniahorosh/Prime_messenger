package com.messenger.prime

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Outline
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.AccelerateInterpolator
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import eightbitlab.com.blurview.BlurView
import java.util.Locale

/**
 * Pure View Manager for the Top Video Note / Voice Island with tap-to-step
 * and long-press BlurView Slider speed control.
 */
class VideoNoteIslandManager(
    private val islandView: BlurView,
    private val btnPlayPause: ImageButton,
    private val tvSenderName: TextView,
    private val pbProgress: ProgressBar,
    private val tvDuration: TextView,
    private val btnSpeed: TextView,
    private val btnClose: ImageButton
) {
    var onPlayPauseClickListener: (() -> Unit)? = null
    var onSpeedClickListener: ((Float) -> Unit)? = null
    var onCloseClickListener: (() -> Unit)? = null

    var isRecordingActive: Boolean = false
        set(value) {
            field = value
            if (value) {
                hideIsland()
            }
        }

    private val speedMenuBlur: BlurView? = (islandView.context as? Activity)?.findViewById(R.id.layoutVideoSpeedMenuBlur)
        ?: islandView.rootView?.findViewById(R.id.layoutVideoSpeedMenuBlur)
    private val speedItemsContainer: LinearLayout? = speedMenuBlur?.findViewById(R.id.layoutVideoSpeedItemsContainer)
    private val speedMenuDismissView: View? = (islandView.context as? Activity)?.findViewById(R.id.viewVideoSpeedMenuDismiss)
        ?: islandView.rootView?.findViewById(R.id.viewVideoSpeedMenuDismiss)

    private val speedPopupController: SpeedSliderPopupController? =
        if (speedMenuBlur != null && speedItemsContainer != null && speedMenuDismissView != null) {
            SpeedSliderPopupController(
                menuBlur = speedMenuBlur,
                itemsContainer = speedItemsContainer,
                dismissView = speedMenuDismissView,
                anchorButton = btnSpeed
            ) { speed ->
                onSpeedClickListener?.invoke(speed)
            }
        } else {
            null
        }

    private var currentDurationMs = 0
    private var isBlurInitialized = false

    init {
        pbProgress.max = 1000

        btnPlayPause.setOnClickListener {
            onPlayPauseClickListener?.invoke()
        }

        btnSpeed.setOnClickListener {
            speedPopupController?.cycleNextSpeed() ?: run {
                val ctx = btnSpeed.context
                val next = SpeedSliderPopupController.nextStepSpeed(SpeedSliderPopupController.getSavedSpeed(ctx))
                SpeedSliderPopupController.saveSpeed(ctx, next)
                btnSpeed.text = SpeedSliderPopupController.formatCompactSpeed(next)
                onSpeedClickListener?.invoke(next)
            }
        }

        btnSpeed.setOnLongClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            speedPopupController?.openAnimated()
            speedPopupController != null
        }

        btnClose.setOnClickListener {
            hideIsland()
            onCloseClickListener?.invoke()
        }
    }

    private fun setupBlur() {
        try {
            val context = islandView.context
            val activity = context as? Activity ?: return
            val decorView = activity.window.decorView
            val rootView = decorView.findViewById<ViewGroup>(android.R.id.content) ?: return

            val density = context.resources.displayMetrics.density
            val cornerRadiusPx = 24f * density

            islandView.clipToOutline = true
            islandView.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx)
                }
            }

            val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val overlayColor = if (isDark) {
                Color.parseColor("#400F172A")
            } else {
                Color.parseColor("#40FFFFFF")
            }

            val windowBackground = decorView.background

            islandView.setupWith(rootView, createSafeBlurAlgorithm(context))
                .setFrameClearDrawable(windowBackground)
                .setOverlayColor(overlayColor)
                .setBlurRadius(16f)
                .setBlurAutoUpdate(true)
            islandView.invalidateOutline()
        } catch (t: Throwable) {
            Log.e("VideoIsland", "BlurView setup error", t)
        }
    }

    fun updatePlayPauseIcon(isPlaying: Boolean) {
        btnPlayPause.setImageResource(if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play)
    }

    fun applyAccent(accentColor: Int) {
        val csl = ColorStateList.valueOf(accentColor)
        pbProgress.progressTintList = csl
        btnSpeed.setTextColor(accentColor)
    }

    fun updateProgressUI(currentMs: Int, totalDurationMs: Int) {
        if (totalDurationMs > 0) {
            this.currentDurationMs = totalDurationMs
        }
        val dur = this.currentDurationMs
        if (dur > 0) {
            val safeCurMs = currentMs.coerceIn(0, dur)
            val maxVal = pbProgress.max.coerceAtLeast(1)
            pbProgress.progress = ((safeCurMs.toLong() * maxVal) / dur).toInt().coerceIn(0, maxVal)

            val curSec = safeCurMs / 1000
            val durSec = dur / 1000

            tvDuration.text = String.format(
                Locale.US,
                "%02d:%02d / %02d:%02d",
                curSec / 60, curSec % 60,
                durSec / 60, durSec % 60
            )
        }
    }

    fun getCurrentSpeed(context: Context): Float = SpeedSliderPopupController.getSavedSpeed(context)

    fun showIsland(senderName: String, durationMs: Int = 0) {
        if (isRecordingActive) return

        tvSenderName.text = senderName
        if (durationMs > 0) {
            this.currentDurationMs = durationMs
        }
        applyAccent(ColorAccentManager.getCurrentAccentColor(islandView.context))

        val isAlreadyVisible = islandView.visibility == View.VISIBLE

        if (!isAlreadyVisible) {
            islandView.animate().cancel()
            islandView.translationY = -24f
            islandView.alpha = 0f
            islandView.visibility = View.VISIBLE
            islandView.elevation = 8f * islandView.context.resources.displayMetrics.density
            islandView.bringToFront()

            if (!isBlurInitialized) {
                setupBlur()
                isBlurInitialized = true
            }
            setBlurAutoUpdateSafe(islandView, true)

            islandView.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(180)
                .setInterpolator(FastOutSlowInInterpolator())
                .start()
        }

        val savedSpeed = SpeedSliderPopupController.getSavedSpeed(islandView.context)
        btnSpeed.text = SpeedSliderPopupController.formatCompactSpeed(savedSpeed)

        if (!isAlreadyVisible) {
            updateProgressUI(0, durationMs)
        } else if (durationMs > 0) {
            updateProgressUI(
                ((pbProgress.progress.toLong() * durationMs) / pbProgress.max.coerceAtLeast(1)).toInt(),
                durationMs
            )
        }
    }

    fun hideIsland() {
        speedPopupController?.hideImmediate()

        if (islandView.visibility != View.VISIBLE) {
            setBlurAutoUpdateSafe(islandView, false)
            return
        }

        islandView.animate().cancel()
        islandView.animate()
            .translationY(-20f)
            .alpha(0f)
            .setDuration(150)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                islandView.visibility = View.GONE
                islandView.translationY = 0f
                islandView.alpha = 1f
                setBlurAutoUpdateSafe(islandView, false)
            }
            .start()
    }
}
