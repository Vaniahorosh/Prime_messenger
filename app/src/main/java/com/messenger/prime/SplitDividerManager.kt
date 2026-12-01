package com.messenger.prime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.WindowSdkExtensions
import androidx.window.embedding.ActivityEmbeddingController
import androidx.window.embedding.EmbeddingAnimationParams
import androidx.window.embedding.SplitAttributes
import androidx.window.embedding.SplitController
import androidx.window.embedding.SplitInfo
import androidx.window.layout.WindowMetricsCalculator
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Provides a live, app-controlled M3E split divider handle for tablet multi-pane splits.
 *
 * Unlike Android's built-in DraggableDividerAttributes (which obscures both split panes behind
 * a solid opaque veil while dragging), this controller keeps the divider type set to `fixed`
 * and updates [SplitController.updateSplitAttributes] live at display-paced intervals with zero
 * content blanking.
 */
object SplitDividerManager {

    private const val PREF_NAME = "PrimeLocalDB"
    private const val PREF_KEY_SPLIT_RATIO = "tablet_split_ratio"

    const val DEFAULT_SPLIT_RATIO = 0.38f
    const val MIN_SPLIT_RATIO = 0.28f
    const val MAX_SPLIT_RATIO = 0.52f
    private const val DISPATCH_INTERVAL_MS = 16L
    private const val MIN_RATIO_DELTA = 0.002f

    @Volatile
    private var cachedRatio: Float? = null

    @Volatile
    private var isCalculatorRegistered = false

    @JvmStatic
    fun getSavedRatio(context: Context): Float {
        cachedRatio?.let { return it }
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = sp.getFloat(PREF_KEY_SPLIT_RATIO, DEFAULT_SPLIT_RATIO)
        val clamped = raw.coerceIn(MIN_SPLIT_RATIO, MAX_SPLIT_RATIO)
        cachedRatio = clamped
        return clamped
    }

    private fun updateActiveRatio(context: Context, ratio: Float, persist: Boolean) {
        val clamped = ratio.coerceIn(MIN_SPLIT_RATIO, MAX_SPLIT_RATIO)
        cachedRatio = clamped
        if (persist) {
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit {
                putFloat(PREF_KEY_SPLIT_RATIO, clamped)
            }
        }
    }

    private fun isRatioSplitType(splitType: SplitAttributes.SplitType): Boolean {
        return (splitType != SplitAttributes.SplitType.SPLIT_TYPE_EXPAND) &&
            (splitType != SplitAttributes.SplitType.SPLIT_TYPE_HINGE)
    }

    private fun extractRatio(splitType: SplitAttributes.SplitType, fallback: Float): Float {
        if (!isRatioSplitType(splitType)) return fallback
        val parsed = splitType.toString().removePrefix("ratio:").toFloatOrNull()
        return (parsed ?: fallback).coerceIn(MIN_SPLIT_RATIO, MAX_SPLIT_RATIO)
    }

    @JvmStatic
    fun registerSplitAttributesCalculator(context: Context) {
        if (isCalculatorRegistered) return
        try {
            if (WindowSdkExtensions.getInstance().extensionVersion >= 2) {
                SplitController.getInstance(context).setSplitAttributesCalculator { params ->
                    val defaultAttrs = params.defaultSplitAttributes
                    val parentBounds = params.parentWindowMetrics.bounds
                    val densityDpi = params.parentConfiguration.densityDpi
                    val density = if (densityDpi > 0) {
                        densityDpi / 160f
                    } else {
                        context.resources.displayMetrics.density
                    }.coerceAtLeast(0.5f)
                    val parentWidthDp = parentBounds.width() / density
                    val parentSmallestWidthDp = minOf(parentBounds.width(), parentBounds.height()) / density
                    val configSmallestWidthDp = params.parentConfiguration.smallestScreenWidthDp
                    val canSplit = params.areDefaultConstraintsSatisfied &&
                        isRatioSplitType(defaultAttrs.splitType) &&
                        configSmallestWidthDp >= 600 &&
                        parentWidthDp >= 599f &&
                        parentSmallestWidthDp >= 599f

                    if (!canSplit) {
                        val expandBuilder = SplitAttributes.Builder()
                            .setSplitType(SplitAttributes.SplitType.SPLIT_TYPE_EXPAND)
                        if (WindowSdkExtensions.getInstance().extensionVersion >= 5) {
                            expandBuilder.setAnimationParams(defaultAttrs.animationParams)
                        }
                        return@setSplitAttributesCalculator expandBuilder.build()
                    }
                    val ratio = getSavedRatio(context)
                    buildSplitAttributes(
                        original = defaultAttrs,
                        ratio = ratio,
                        jumpCutChange = false,
                    )
                }
                isCalculatorRegistered = true
            }
        } catch (_: Throwable) {
        }
    }

    private fun buildSplitAttributes(
        original: SplitAttributes,
        ratio: Float,
        jumpCutChange: Boolean,
    ): SplitAttributes {
        val builder = SplitAttributes.Builder()
            .setSplitType(SplitAttributes.SplitType.ratio(ratio.coerceIn(MIN_SPLIT_RATIO, MAX_SPLIT_RATIO)))
            .setLayoutDirection(original.layoutDirection)

        if (WindowSdkExtensions.getInstance().extensionVersion >= 5) {
            val origAnim = original.animationParams
            val animBuilder = EmbeddingAnimationParams.Builder()
                .setAnimationBackground(origAnim.animationBackground)
            if (WindowSdkExtensions.getInstance().extensionVersion >= 7) {
                animBuilder
                    .setOpenAnimation(origAnim.openAnimation)
                    .setCloseAnimation(origAnim.closeAnimation)
                    .setChangeAnimation(
                        if (jumpCutChange) {
                            EmbeddingAnimationParams.AnimationSpec.JUMP_CUT
                        } else {
                            origAnim.changeAnimation
                        },
                    )
            }
            builder.setAnimationParams(animBuilder.build())
        }
        if (WindowSdkExtensions.getInstance().extensionVersion >= 6) {
            builder.setDividerAttributes(original.dividerAttributes)
        }
        return builder.build()
    }

    private fun updateSplitAttributesSafe(
        splitController: SplitController,
        splitInfo: SplitInfo,
        updated: SplitAttributes
    ) {
        if (WindowSdkExtensions.getInstance().extensionVersion >= 3) {
            splitController.updateSplitAttributes(splitInfo, updated)
        }
    }

    private fun observeParentHostWidth(
        activity: AppCompatActivity,
        embeddingController: ActivityEmbeddingController,
        onWidthChanged: (Int) -> Unit
    ) {
        if (WindowSdkExtensions.getInstance().extensionVersion >= 6) {
            activity.lifecycleScope.launch {
                activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    try {
                        embeddingController.embeddedActivityWindowInfo(activity).collect { info ->
                        if (info.isEmbedded && (info.parentHostBounds.width() > 0)) {
                            onWidthChanged(info.parentHostBounds.width())
                        }
                    }
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }

    private fun isHorizontalSplit(direction: SplitAttributes.LayoutDirection): Boolean {
        return direction != SplitAttributes.LayoutDirection.TOP_TO_BOTTOM &&
            direction != SplitAttributes.LayoutDirection.BOTTOM_TO_TOP
    }

    private fun isPrimaryOnLeft(
        activity: AppCompatActivity,
        direction: SplitAttributes.LayoutDirection
    ): Boolean {
        return when (direction) {
            SplitAttributes.LayoutDirection.LEFT_TO_RIGHT -> true
            SplitAttributes.LayoutDirection.RIGHT_TO_LEFT -> false
            else -> activity.resources.configuration.layoutDirection != View.LAYOUT_DIRECTION_RTL
        }
    }

    private class DividerHandleContainer(context: Context) : FrameLayout(context) {
        override fun performClick(): Boolean {
            super.performClick()
            return true
        }
    }

    @JvmStatic
    fun attach(activity: AppCompatActivity, isPrimaryPane: Boolean) {
        val hasExtension3 = try {
            WindowSdkExtensions.getInstance().extensionVersion >= 3
        } catch (_: Throwable) {
            false
        }
        if (!hasExtension3) return

        val isTabletDisplay = try {
            val maxBounds = WindowMetricsCalculator.getOrCreate().computeMaximumWindowMetrics(activity).bounds
            val density = activity.resources.displayMetrics.density.coerceAtLeast(0.5f)
            val maxSmallestWidthDp = minOf(maxBounds.width(), maxBounds.height()) / density
            maxSmallestWidthDp >= 599f
        } catch (_: Throwable) {
            activity.resources.configuration.smallestScreenWidthDp >= 600
        }
        if (!isTabletDisplay) return

        val contentRoot = activity.findViewById<FrameLayout>(android.R.id.content) ?: return
        val existing = contentRoot.findViewById<View>(R.id.prime_split_divider_handle)
        if (existing != null) return

        val density = activity.resources.displayMetrics.density
        val hitWidthPx = ((if (isPrimaryPane) 20 else 16) * density).toInt()
        val hitHeightPx = (96 * density).toInt()
        val pillWidthPx = ((if (isPrimaryPane) 4 else 3) * density).toInt()
        val pillHeightPx = (36 * density).toInt()
        val pillEdgeInsetPx = ((if (isPrimaryPane) 4 else 3) * density).toInt()
        val dragStartSlopPx = (4 * density).coerceAtMost(ViewConfiguration.get(activity).scaledTouchSlop.toFloat())

        val handleContainer = DividerHandleContainer(activity).apply {
            id = R.id.prime_split_divider_handle
            visibility = View.GONE
            isClickable = true
            isFocusable = false
            clipToPadding = false
            clipChildren = false
        }

        val pillDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 999f * density
        }

        val pillView = View(activity).apply {
            background = pillDrawable
            alpha = if (isPrimaryPane) 1f else 0f
        }

        fun updatePillColor(active: Boolean) {
            val baseColor = if (active) {
                ColorAccentManager.getCurrentAccentColor(activity)
            } else {
                ContextCompat.getColor(activity, R.color.prime_text_secondary)
            }
            val colorWithAlpha = if (active) {
                ColorUtils.setAlphaComponent(baseColor, 235)
            } else if (isPrimaryPane) {
                ColorUtils.setAlphaComponent(baseColor, 96)
            } else {
                ColorUtils.setAlphaComponent(baseColor, 0)
            }
            pillDrawable.setColor(colorWithAlpha)
        }

        updatePillColor(active = false)

        val pillLp = FrameLayout.LayoutParams(pillWidthPx, pillHeightPx).apply {
            gravity = Gravity.CENTER_VERTICAL
        }
        handleContainer.addView(pillView, pillLp)

        val containerLp = FrameLayout.LayoutParams(hitWidthPx, hitHeightPx).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        contentRoot.addView(handleContainer, containerLp)
        handleContainer.bringToFront()

        val splitController = SplitController.getInstance(activity)
        val embeddingController = ActivityEmbeddingController.getInstance(activity)

        var currentSplit: SplitInfo? = null
        var lastParentHostWidthPx = 0
        var lastEdgeGravity = Gravity.END
        var isDraggingNow = false

        fun updateHandleSide(primaryOnLeft: Boolean) {
            val onRightEdgeOfPane = if (isPrimaryPane) primaryOnLeft else !primaryOnLeft
            val targetEdgeGravity = if (onRightEdgeOfPane) Gravity.END else Gravity.START
            if (lastEdgeGravity != targetEdgeGravity ||
                (handleContainer.layoutParams as? FrameLayout.LayoutParams)?.gravity != (targetEdgeGravity or Gravity.CENTER_VERTICAL)
            ) {
                lastEdgeGravity = targetEdgeGravity
                val lp = handleContainer.layoutParams as? FrameLayout.LayoutParams
                if (lp != null) {
                    lp.gravity = targetEdgeGravity or Gravity.CENTER_VERTICAL
                    handleContainer.layoutParams = lp
                }
                val pLp = pillView.layoutParams as? FrameLayout.LayoutParams
                if (pLp != null) {
                    pLp.gravity = targetEdgeGravity or Gravity.CENTER_VERTICAL
                    pLp.marginEnd = if (onRightEdgeOfPane) pillEdgeInsetPx else 0
                    pLp.marginStart = if (onRightEdgeOfPane) 0 else pillEdgeInsetPx
                    pillView.layoutParams = pLp
                }
            }
        }

        // Initial side positioning before first split emission
        updateHandleSide(activity.resources.configuration.layoutDirection != View.LAYOUT_DIRECTION_RTL)

        observeParentHostWidth(activity, embeddingController) { widthPx ->
            lastParentHostWidthPx = widthPx
        }

        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                splitController.splitInfoList(activity).collect { splits ->
                    val active = splits.lastOrNull { info ->
                        info.contains(activity) &&
                            isRatioSplitType(info.splitAttributes.splitType) &&
                            isHorizontalSplit(info.splitAttributes.layoutDirection)
                    }
                    currentSplit = active

                    if (active == null) {
                        if (handleContainer.visibility != View.GONE && !isDraggingNow) {
                            handleContainer.animate().cancel()
                            handleContainer.visibility = View.GONE
                        }
                    } else {
                        val primaryOnLeft = isPrimaryOnLeft(activity, active.splitAttributes.layoutDirection)
                        updateHandleSide(primaryOnLeft)
                        if (!isDraggingNow) {
                            updatePillColor(active = false)
                        }
                        if (handleContainer.visibility != View.VISIBLE) {
                            handleContainer.alpha = 0f
                            handleContainer.visibility = View.VISIBLE
                            handleContainer.bringToFront()
                            if (PrimeTransitions.areAnimationsDisabled(activity)) {
                                handleContainer.alpha = 1f
                            } else {
                                handleContainer.animate()
                                    .alpha(1f)
                                    .setDuration(160L)
                                    .setInterpolator(FastOutSlowInInterpolator())
                                    .start()
                            }
                        } else {
                            handleContainer.bringToFront()
                        }
                    }
                }
            }
        }

        val easeInterpolator = FastOutSlowInInterpolator()

        @SuppressLint("ClickableViewAccessibility")
        val touchListener = object : View.OnTouchListener {
            private var downRawX = 0f
            private var downRawY = 0f
            private var startRatio = DEFAULT_SPLIT_RATIO
            private var taskWidthPx = 0f
            private var primaryOnLeft = true
            private var hasCapturedDrag = false
            private var cancelledForVerticalScroll = false
            private var lastDispatchedMs = 0L
            private var lastDispatchedRatio = -1f
            private var latestTargetRatio = DEFAULT_SPLIT_RATIO

            private fun animatePillActive(active: Boolean) {
                updatePillColor(active)
                val targetAlpha = if (active) 1f else if (isPrimaryPane) 1f else 0f
                val targetScaleX = if (active) 1.25f else 1f
                val targetScaleY = if (active) 1.18f else 1f
                if (PrimeTransitions.areAnimationsDisabled(activity)) {
                    pillView.alpha = targetAlpha
                    pillView.scaleX = targetScaleX
                    pillView.scaleY = targetScaleY
                } else {
                    pillView.animate()
                        .alpha(targetAlpha)
                        .scaleX(targetScaleX)
                        .scaleY(targetScaleY)
                        .setDuration(160L)
                        .setInterpolator(easeInterpolator)
                        .start()
                }
            }

            private fun computeTaskWidthPx(ratio: Float): Float {
                if (lastParentHostWidthPx > 0) {
                    return lastParentHostWidthPx.toFloat()
                }
                val decorWidth = activity.window?.decorView?.width?.takeIf { it > 0 }
                    ?: contentRoot.width.takeIf { it > 0 }
                    ?: activity.resources.displayMetrics.widthPixels
                val paneRatio = if (isPrimaryPane) ratio else (1f - ratio)
                return if (paneRatio > 0.05f) decorWidth / paneRatio else decorWidth * 2f
            }

            private fun dispatchSplitRatio(split: SplitInfo, ratio: Float, jumpCut: Boolean) {
                try {
                    val updated = buildSplitAttributes(
                        original = split.splitAttributes,
                        ratio = ratio,
                        jumpCutChange = jumpCut,
                    )
                    updateSplitAttributesSafe(splitController, split, updated)
                } catch (_: Throwable) {
                }
            }

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                val split = currentSplit ?: return false
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = event.rawX
                        downRawY = event.rawY
                        startRatio = extractRatio(split.splitAttributes.splitType, getSavedRatio(activity))
                        latestTargetRatio = startRatio
                        lastDispatchedRatio = startRatio
                        lastDispatchedMs = 0L
                        taskWidthPx = computeTaskWidthPx(startRatio).coerceAtLeast(1f)
                        primaryOnLeft = isPrimaryOnLeft(activity, split.splitAttributes.layoutDirection)
                        hasCapturedDrag = isPrimaryPane
                        cancelledForVerticalScroll = false
                        isDraggingNow = hasCapturedDrag

                        if (hasCapturedDrag) {
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            animatePillActive(active = true)
                            try {
                                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            } catch (_: Throwable) {
                            }
                        }
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        if (cancelledForVerticalScroll) return false
                        val dx = event.rawX - downRawX
                        val dy = event.rawY - downRawY

                        if (!hasCapturedDrag) {
                            if (abs(dy) > dragStartSlopPx * 2f && abs(dy) > abs(dx) * 1.4f) {
                                cancelledForVerticalScroll = true
                                return false
                            }
                            if (abs(dx) >= dragStartSlopPx && abs(dx) >= abs(dy) * 0.75f) {
                                hasCapturedDrag = true
                                isDraggingNow = true
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                                animatePillActive(active = true)
                                try {
                                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                } catch (_: Throwable) {
                                }
                            } else {
                                return true
                            }
                        }

                        val signedDelta = if (primaryOnLeft) dx else -dx
                        val newRatio = (startRatio + signedDelta / taskWidthPx)
                            .coerceIn(MIN_SPLIT_RATIO, MAX_SPLIT_RATIO)
                        latestTargetRatio = newRatio

                        val now = SystemClock.uptimeMillis()
                        if (now - lastDispatchedMs >= DISPATCH_INTERVAL_MS &&
                            abs(newRatio - lastDispatchedRatio) >= MIN_RATIO_DELTA
                        ) {
                            lastDispatchedMs = now
                            lastDispatchedRatio = newRatio
                            updateActiveRatio(activity, newRatio, persist = false)
                            dispatchSplitRatio(split, newRatio, jumpCut = true)
                        }
                        return true
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        if (hasCapturedDrag) {
                            val finalRatio = latestTargetRatio.coerceIn(MIN_SPLIT_RATIO, MAX_SPLIT_RATIO)
                            updateActiveRatio(activity, finalRatio, persist = true)
                            dispatchSplitRatio(split, finalRatio, jumpCut = false)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                try {
                                    v.performHapticFeedback(HapticFeedbackConstants.GESTURE_END)
                                } catch (_: Throwable) {
                                }
                            }
                        } else {
                            v.performClick()
                        }
                        hasCapturedDrag = false
                        isDraggingNow = false
                        animatePillActive(active = false)
                        return true
                    }
                }
                return false
            }
        }

        handleContainer.setOnTouchListener(touchListener)
    }
}
