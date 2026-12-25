package com.messenger.prime

import android.app.Activity
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import eightbitlab.com.blurview.BlurTarget
import eightbitlab.com.blurview.BlurView

/**
 * Installs permanent fixed-intensity gradient blurs behind the status bar
 * and system navigation bar across activities (phones and tablets alike), ignoring the
 * user's blur-intensity setting in Settings.
 *
 * Mirrors ChatPersonActivity's layering pattern everywhere a BlurTarget sits directly inside
 * a ConstraintLayout, FrameLayout, or CoordinatorLayout: the gradient fog containers are
 * inserted immediately after the BlurTarget at elevation 0 so floating headers, toolbars,
 * chips, input bars, FABs, and bottom navigation remain crisp and unoccluded on top.
 *
 * SettingsActivity and SettingsAccountActivity manage their own top chrome/banner blur,
 * so only the bottom navigation bar blur is injected there.
 */
object SystemBarBlurHelper {

    private const val TAG_TOP_CONTAINER = "prime_sysbar_top_blur_container"
    private const val TAG_BOTTOM_CONTAINER = "prime_sysbar_bottom_blur_container"
    private const val TAG_BLUR_VIEW = "prime_sysbar_blur_view"

    private fun isExcluded(activity: Activity): Boolean {
        if (activity is SplashActivity ||
            activity is TvNoticeActivity ||
            activity is com.messenger.prime.wear.WearPrimeActivity ||
            activity is MediaPlayerActivity ||
            activity is PhotoEditorActivity ||
            activity is WallpaperEditorActivity ||
            activity is RichEditorActivity ||
            activity is ChatKeyMomentsActivity
        ) {
            return true
        }
        if (PrimePredictiveBack.isBottomSheetOrDialog(activity) ||
            PrimeTransitions.isTabletFloatingModal(activity)
        ) {
            return true
        }
        return false
    }

    private fun resolveChromeSafeParent(blurTarget: BlurTarget?): ViewGroup? {
        val parent = blurTarget?.parent as? ViewGroup ?: return null
        return if (parent is ConstraintLayout ||
            parent is FrameLayout ||
            parent is CoordinatorLayout
        ) {
            parent
        } else {
            null
        }
    }

    @JvmStatic
    fun attachIfNeeded(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed || isExcluded(activity)) return
        val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content) ?: return

        val installTop = activity !is SettingsActivity && activity !is SettingsAccountActivity
        val installBottom = true

        contentRoot.post {
            if (activity.isFinishing || activity.isDestroyed) return@post
            val density = activity.resources.displayMetrics.density
            val blurTarget = findBlurTarget(contentRoot)

            // Prefer inserting right after the activity's BlurTarget so fog sits behind all chrome
            // (headers, toolbars, chips, input bars, FABs, nav bars, popups) just like in ChatPersonActivity.
            val chatRoot = if (activity is ChatPersonActivity) {
                activity.findViewById<ViewGroup>(R.id.chatRoot)
            } else {
                null
            }
            val chromeSafeParent = chatRoot ?: resolveChromeSafeParent(blurTarget)
            val behindChrome = chromeSafeParent != null && blurTarget != null
            val targetParent = chromeSafeParent ?: contentRoot

            val topContainer = if (installTop) {
                ensureEdgeOverlay(
                    activity = activity,
                    targetParent = targetParent,
                    tag = TAG_TOP_CONTAINER,
                    edge = TopBlurGradientLayout.Edge.TOP,
                    gravity = Gravity.TOP,
                    blurTarget = blurTarget,
                    behindChrome = behindChrome
                )
            } else {
                null
            }

            val bottomContainer = if (installBottom) {
                ensureEdgeOverlay(
                    activity = activity,
                    targetParent = targetParent,
                    tag = TAG_BOTTOM_CONTAINER,
                    edge = TopBlurGradientLayout.Edge.BOTTOM,
                    gravity = Gravity.BOTTOM,
                    blurTarget = blurTarget,
                    behindChrome = behindChrome
                )
            } else {
                null
            }

            var lastTopInset = -1
            var lastNavInset = -1

            fun applyInsets(insets: WindowInsetsCompat?) {
                val systemBars = insets?.getInsets(WindowInsetsCompat.Type.systemBars())
                val cutout = insets?.getInsets(WindowInsetsCompat.Type.displayCutout())

                // Smart status bar height (0 when hidden/immersive)
                val topInset = maxOf(systemBars?.top ?: 0, cutout?.top ?: 0)
                if (topInset != lastTopInset) {
                    lastTopInset = topInset
                    topContainer?.let { container ->
                        updateEdgeOverlayMetrics(
                            container = container,
                            solidInsetPx = topInset,
                            fadeTailPx = (60f * density).toInt()
                        )
                    }
                }

                // Smart navigation bar height for gesture / 2-button / 3-button / hidden modes.
                // Intentionally ignores IME insets so the bar doesn't float above the keyboard.
                val navInset = systemBars?.bottom ?: 0
                if (navInset != lastNavInset) {
                    lastNavInset = navInset
                    val isGestureNav = navInset in 1 until (36f * density).toInt()
                    val bottomFadeTailPx = if (isGestureNav) {
                        (44f * density).toInt()
                    } else {
                        (52f * density).toInt()
                    }
                    bottomContainer?.let { container ->
                        updateEdgeOverlayMetrics(
                            container = container,
                            solidInsetPx = navInset,
                            fadeTailPx = bottomFadeTailPx
                        )
                    }
                }
            }

            applyInsets(ViewCompat.getRootWindowInsets(contentRoot))
            contentRoot.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                if (!activity.isFinishing && !activity.isDestroyed) {
                    if (!behindChrome) {
                        topContainer?.bringToFront()
                        bottomContainer?.bringToFront()
                    }
                    applyInsets(ViewCompat.getRootWindowInsets(contentRoot))
                }
            }
        }
    }

    @JvmStatic
    fun setPaused(activity: Activity, paused: Boolean) {
        val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        listOf(TAG_TOP_CONTAINER, TAG_BOTTOM_CONTAINER).forEach { tag ->
            val container = contentRoot.findViewWithTag<View>(tag) ?: return@forEach
            val blurView = container.findViewWithTag<BlurView>(TAG_BLUR_VIEW) ?: return@forEach
            if (paused) {
                setBlurAutoUpdateSafe(blurView, false)
            } else if (container.visibility == View.VISIBLE) {
                setBlurAutoUpdateSafe(blurView, true)
            }
        }
    }

    private fun ensureEdgeOverlay(
        activity: Activity,
        targetParent: ViewGroup,
        tag: String,
        edge: TopBlurGradientLayout.Edge,
        gravity: Int,
        blurTarget: BlurTarget?,
        behindChrome: Boolean
    ): TopBlurGradientLayout {
        val existing = targetParent.findViewWithTag<TopBlurGradientLayout>(tag)
        if (existing != null) {
            existing.setEdge(edge)
            if (!behindChrome) {
                existing.bringToFront()
            } else {
                existing.elevation = 0f
                existing.translationZ = 0f
            }
            return existing
        }

        val container = TopBlurGradientLayout(activity).apply {
            this.tag = tag
            setEdge(edge)
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            elevation = if (behindChrome) {
                0f
            } else {
                100f * activity.resources.displayMetrics.density
            }
            translationZ = 0f
            visibility = View.GONE
        }

        val childView: View = if (blurTarget != null) {
            BlurView(activity).apply {
                this.tag = TAG_BLUR_VIEW
                isClickable = false
                isFocusable = false
            }
        } else {
            val isDark = SettingsSupport.isDarkThemeActive(activity)
            View(activity).apply {
                setBackgroundColor(
                    if (isDark) Color.argb(190, 18, 18, 22) else Color.argb(200, 248, 248, 250)
                )
            }
        }

        container.addView(
            childView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val insertIndex = if (behindChrome && blurTarget != null) {
            val targetIdx = targetParent.indexOfChild(blurTarget)
            if (targetIdx >= 0) (targetIdx + 1).coerceAtMost(targetParent.childCount) else 0
        } else {
            targetParent.childCount
        }

        when (targetParent) {
            is ConstraintLayout -> {
                val lp = ConstraintLayout.LayoutParams(0, 0).apply {
                    startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                    endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                    if (gravity == Gravity.TOP) {
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                    } else {
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                }
                targetParent.addView(container, insertIndex, lp)
            }
            is CoordinatorLayout -> {
                val lp = CoordinatorLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0
                ).apply {
                    this.gravity = gravity
                }
                targetParent.addView(container, insertIndex, lp)
            }
            else -> {
                targetParent.addView(
                    container,
                    insertIndex,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        0,
                        gravity
                    )
                )
            }
        }

        if (childView is BlurView && blurTarget != null) {
            childView.setupSystemBarFixedBlur(
                blurTarget = blurTarget,
                blurRadius = 25f,
                scaleFactor = 12f,
                frameClearDrawable = activity.window.decorView.background
            )
        }

        return container
    }

    private fun updateEdgeOverlayMetrics(
        container: TopBlurGradientLayout,
        solidInsetPx: Int,
        fadeTailPx: Int
    ) {
        val blurView = container.findViewWithTag<BlurView>(TAG_BLUR_VIEW)
        if (solidInsetPx <= 0) {
            if (container.visibility != View.GONE) {
                container.visibility = View.GONE
                setBlurAutoUpdateSafe(blurView, false)
            }
            return
        }

        val targetHeight = solidInsetPx + fadeTailPx
        container.setSolidEdgeHeight(solidInsetPx)
        val lp = container.layoutParams
        if (lp != null && lp.height != targetHeight) {
            lp.height = targetHeight
            container.layoutParams = lp
        }
        if (container.visibility != View.VISIBLE) {
            container.visibility = View.VISIBLE
            setBlurAutoUpdateSafe(blurView, true)
        }
    }
}
