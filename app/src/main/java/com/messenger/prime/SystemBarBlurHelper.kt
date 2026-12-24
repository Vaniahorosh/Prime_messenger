package com.messenger.prime

import android.app.Activity
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import eightbitlab.com.blurview.BlurTarget
import eightbitlab.com.blurview.BlurView

/**
 * Installs permanent fixed-intensity (60% -> ~5%) gradient blurs behind the status bar
 * and system navigation bar across activities (phones and tablets alike), ignoring the
 * user's blur-intensity setting in Settings.
 *
 * SettingsActivity manages its own scroll-revealed top bar (triggered when the sheet
 * passes under the status bar), so only the bottom navigation bar blur is injected there.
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
            activity is RichEditorActivity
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

    @JvmStatic
    fun attachIfNeeded(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed || isExcluded(activity)) return
        val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content) ?: return

        val installTop = activity !is SettingsActivity
        val installBottom = true

        val isChatPerson = activity is ChatPersonActivity
        val chatRoot = if (isChatPerson) {
            activity.findViewById<ViewGroup>(R.id.chatRoot)
        } else {
            null
        }
        val targetParent = chatRoot ?: contentRoot

        contentRoot.post {
            if (activity.isFinishing || activity.isDestroyed) return@post
            val density = activity.resources.displayMetrics.density
            val blurTarget = findBlurTarget(contentRoot)

            val topContainer = if (installTop) {
                ensureEdgeOverlay(
                    activity = activity,
                    targetParent = targetParent,
                    tag = TAG_TOP_CONTAINER,
                    edge = TopBlurGradientLayout.Edge.TOP,
                    gravity = Gravity.TOP,
                    blurTarget = blurTarget,
                    behindChrome = chatRoot != null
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
                    behindChrome = chatRoot != null
                )
            } else {
                null
            }

            fun applyInsets(insets: WindowInsetsCompat?) {
                val systemBars = insets?.getInsets(WindowInsetsCompat.Type.systemBars())
                val cutout = insets?.getInsets(WindowInsetsCompat.Type.displayCutout())

                // Smart status bar height (0 when hidden/immersive)
                val topInset = maxOf(systemBars?.top ?: 0, cutout?.top ?: 0)
                topContainer?.let { container ->
                    updateEdgeOverlayMetrics(
                        container = container,
                        solidInsetPx = topInset,
                        fadeTailPx = (60f * density).toInt()
                    )
                }

                // Smart navigation bar height for gesture / 2-button / 3-button / hidden modes.
                // Intentionally ignores IME insets so the bar doesn't float above the keyboard.
                val navInset = systemBars?.bottom ?: 0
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

            applyInsets(ViewCompat.getRootWindowInsets(contentRoot))
            contentRoot.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                if (!activity.isFinishing && !activity.isDestroyed) {
                    if (chatRoot == null) {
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
            if (!behindChrome) existing.bringToFront()
            return existing
        }

        val container = TopBlurGradientLayout(activity).apply {
            this.tag = tag
            setEdge(edge)
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            elevation = if (behindChrome) {
                2f * activity.resources.displayMetrics.density
            } else {
                100f * activity.resources.displayMetrics.density
            }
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

        if (targetParent is androidx.constraintlayout.widget.ConstraintLayout) {
            val lp = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams(0, 0).apply {
                startToStart = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
                if (gravity == Gravity.TOP) {
                    topToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
                } else {
                    bottomToBottom = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
                }
            }
            val insertIndex = if (behindChrome && targetParent.childCount > 0) 1 else targetParent.childCount
            targetParent.addView(container, insertIndex, lp)
        } else {
            targetParent.addView(
                container,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    gravity
                )
            )
        }

        if (childView is BlurView && blurTarget != null) {
            childView.setupSystemBarFixedBlur(
                blurTarget = blurTarget,
                blurRadius = 25f,
                scaleFactor = 8f,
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
        }
        setBlurAutoUpdateSafe(blurView, true)
    }
}
