package com.messenger.prime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.animation.PathInterpolator
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import kotlin.math.abs

/**
 * Prime Native Predictive Back Gesture & Touch Controller.
 * Implements native Android 13+ Predictive Back gestures, integrated touch swipe-to-dismiss,
 * and a symmetric inverse Enter Transition (Zoom-In from depth).
 */
object PrimePredictiveBack {

    @JvmStatic
    fun isBottomSheetOrDialog(activity: android.app.Activity): Boolean {
        val name = activity.javaClass.simpleName
        if (name == "MediaPicker" || name == "AttachmentPicker" || 
            name == "AudioPlayerBottomSheet" ||
            name.contains("Sheet") || name.contains("Dialog") || 
            name.contains("Scan") || name.contains("Discovery")) {
            return true
        }
        
        val typedArray = activity.theme.obtainStyledAttributes(
            intArrayOf(android.R.attr.windowIsFloating, android.R.attr.windowIsTranslucent)
        )
        val isFloating = typedArray.getBoolean(0, false)
        typedArray.recycle()

        if (activity.intent.getBooleanExtra("IS_BOTTOM_SHEET", false)) return true
        
        return isFloating
    }

    @Volatile
    @JvmStatic
    var isGestureLocked: Boolean = false

    private val emphasizedInterpolator = PathInterpolator(0.2f, 0.0f, 0.0f, 1.0f)
    private val enterEaseInterpolator = PathInterpolator(0.18f, 0.90f, 0.22f, 1.0f)
    private val cancelReleaseInterpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
    private val finishInterpolator = PathInterpolator(0.18f, 0.90f, 0.25f, 1.0f)

    private val activeEnterAnimators = java.util.WeakHashMap<ComponentActivity, Animator>()

    enum class SwipeCloseStrategy {
        NONE_DISABLED,
        ROOT_OR_NO_PREVIOUS,
        SYSTEM_OR_MODAL,
        EMBEDDED_SPLIT,
        XML_SIDE_CLOSE,
        TRANSLUCENT_SWIPE
    }

    @JvmStatic
    internal fun resolveSwipeCloseStrategy(
        isTaskRoot: Boolean,
        hasPreviousActivity: Boolean,
        areAnimationsDisabled: Boolean,
        isEmbedded: Boolean,
        isTabletOrMultiPane: Boolean,
        isFloatingModal: Boolean,
        isBottomSheetOrDialog: Boolean,
        canUseTranslucentOverlay: Boolean
    ): SwipeCloseStrategy {
        if (areAnimationsDisabled) return SwipeCloseStrategy.NONE_DISABLED
        if (isFloatingModal || isBottomSheetOrDialog) return SwipeCloseStrategy.SYSTEM_OR_MODAL
        if (isEmbedded) return SwipeCloseStrategy.EMBEDDED_SPLIT
        if (isTaskRoot || !hasPreviousActivity) return SwipeCloseStrategy.ROOT_OR_NO_PREVIOUS
        if (isTabletOrMultiPane || !canUseTranslucentOverlay) return SwipeCloseStrategy.XML_SIDE_CLOSE
        return SwipeCloseStrategy.TRANSLUCENT_SWIPE
    }

    private fun isMultiPaneLayout(activity: android.app.Activity): Boolean {
        return PrimeTransitions.isEmbedded(activity) || PrimeTransitions.isTabletOrMultiPane(activity)
    }

    private fun isWindowThemeTranslucent(activity: android.app.Activity): Boolean {
        return try {
            val ta = activity.theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowIsTranslucent))
            val translucent = ta.getBoolean(0, false)
            ta.recycle()
            translucent
        } catch (_: Throwable) {
            false
        }
    }

    private fun ensureWindowTranslucent(activity: android.app.Activity): Boolean {
        if (isMultiPaneLayout(activity)) return false
        val decor = activity.window?.decorView
        val currentBg = decor?.background
        val bgIsTransparent = currentBg is ColorDrawable && currentBg.color == Color.TRANSPARENT
        if (decor?.getTag(R.id.tag_predictive_back_controller) != null && isWindowThemeTranslucent(activity)) {
            if (!bgIsTransparent) {
                activity.window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            }
            return true
        }
        if (decor?.getTag(R.id.tag_opaque_enforced) == "translucent_ok") {
            if (!bgIsTransparent) {
                activity.window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            }
            return true
        }
        activity.window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        activity.window.setFormat(PixelFormat.TRANSLUCENT)
        val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                activity.setTranslucent(true) || isWindowThemeTranslucent(activity)
            } catch (_: Throwable) {
                isWindowThemeTranslucent(activity)
            }
        } else {
            isWindowThemeTranslucent(activity)
        }
        if (ok) {
            decor?.setTag(R.id.tag_opaque_enforced, "translucent_ok")
        }
        return ok
    }

    @JvmStatic
    fun isFinishingWithSwipe(activity: android.app.Activity): Boolean {
        return activity.window?.decorView?.getTag(R.id.tag_predictive_back_finishing) == true
    }

    @JvmStatic
    fun isFinishingWithXmlSideClose(activity: android.app.Activity): Boolean {
        return activity.window?.decorView?.getTag(R.id.tag_predictive_back_finishing) == "xml_side_close"
    }

    @JvmStatic
    @JvmOverloads
    fun attach(
        activity: ComponentActivity,
        playEnterTransition: Boolean = false,
        targetView: View? = null,
        deferTranslucency: Boolean = false,
        onBackCompleted: (() -> Unit)? = null
    ) {
        if (activity is MediaPlayerActivity) {
            return
        }
        val isMultiPane = isMultiPaneLayout(activity)
        val hasPrevious = !activity.isTaskRoot && PrimeApplication.getPreviousActivity(activity) != null
        val useLightweight = PrimeTransitions.shouldUseLightweightTransitions(activity)
        if (!isMultiPane && !useLightweight && hasPrevious && !deferTranslucency) {
            ensureWindowTranslucent(activity)
        } else if (isMultiPane) {
            PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(activity)
        }

        if (playEnterTransition && !useLightweight && hasPrevious) {
            playEnterTransition(activity, targetView)
        }

        // Pre-warm translucency after horizontal nav_slide entrance completes on capable phones
        // so subsequent finger swipe or back-arrow exit never sees a surface-conversion blink.
        if (deferTranslucency && !isMultiPane && !useLightweight && hasPrevious) {
            activity.window?.decorView?.postDelayed({
                if (!activity.isDestroyed && !activity.isFinishing && !isMultiPaneLayout(activity) &&
                    !PrimeTransitions.shouldUseLightweightTransitions(activity)
                ) {
                    ensureWindowTranslucent(activity)
                }
            }, 420L)
        }

        val decor = activity.window?.decorView
        if (decor?.getTag(R.id.tag_predictive_back_controller) !is GestureController) {
            val controller = GestureController(activity, targetView, onBackCompleted)
            decor?.setTag(R.id.tag_predictive_back_controller, controller)
        }
    }

    /**
     * Triggers the exact swipe-to-dismiss closing animation programmatically (e.g. from Back Arrows or Hub close).
     * Automatically adapts to phone single-pane, tablet multi-pane, ActivityEmbedding splits,
     * weak devices (opaque XML transitions), RTL layout direction, and disabled animations.
     */
    @JvmStatic
    fun finishWithSwipeAnimation(activity: ComponentActivity) {
        if (activity.isFinishing || activity.isDestroyed) return

        val isMultiPane = isMultiPaneLayout(activity)
        val useLightweight = PrimeTransitions.shouldUseLightweightTransitions(activity)
        val canTranslucent = if (!isMultiPane && !useLightweight &&
            !PrimeTransitions.areAnimationsDisabled(activity) &&
            !activity.isTaskRoot && PrimeApplication.getPreviousActivity(activity) != null
        ) {
            ensureWindowTranslucent(activity)
        } else {
            false
        }

        val strategy = resolveSwipeCloseStrategy(
            isTaskRoot = activity.isTaskRoot,
            hasPreviousActivity = PrimeApplication.getPreviousActivity(activity) != null,
            areAnimationsDisabled = PrimeTransitions.areAnimationsDisabled(activity),
            isEmbedded = PrimeTransitions.isEmbedded(activity),
            isTabletOrMultiPane = PrimeTransitions.isTabletOrMultiPane(activity),
            isFloatingModal = PrimeTransitions.isTabletFloatingModal(activity),
            isBottomSheetOrDialog = isBottomSheetOrDialog(activity),
            canUseTranslucentOverlay = canTranslucent
        )

        when (strategy) {
            SwipeCloseStrategy.NONE_DISABLED -> {
                activity.finish()
                PrimeTransitions.applyExplicitCloseXmlTransition(activity, 0, 0)
            }
            SwipeCloseStrategy.SYSTEM_OR_MODAL -> {
                PrimeTransitions.finishWithTransition(activity)
            }
            SwipeCloseStrategy.EMBEDDED_SPLIT -> {
                activity.finish()
                PrimeTransitions.applyCloseTransition(activity)
            }
            SwipeCloseStrategy.ROOT_OR_NO_PREVIOUS -> {
                activity.finish()
                PrimeTransitions.applyCloseTransition(activity)
            }
            SwipeCloseStrategy.XML_SIDE_CLOSE -> {
                activity.window?.decorView?.setTag(R.id.tag_predictive_back_finishing, "xml_side_close")
                PrimeTransitions.applyExplicitCloseXmlTransition(
                    activity,
                    R.anim.prime_close_enter,
                    R.anim.prime_close_exit
                )
                activity.finish()
                PrimeTransitions.applyExplicitCloseXmlTransition(
                    activity,
                    R.anim.prime_close_enter,
                    R.anim.prime_close_exit
                )
            }
            SwipeCloseStrategy.TRANSLUCENT_SWIPE -> {
                val controller = activity.window?.decorView
                    ?.getTag(R.id.tag_predictive_back_controller) as? GestureController
                if (controller != null) {
                    controller.executeFinishAnimation()
                } else {
                    runStandaloneSwipeExit(activity)
                }
            }
        }
    }

    private fun runStandaloneSwipeExit(activity: ComponentActivity) {
        val decor = activity.window?.decorView
        if (decor?.getTag(R.id.tag_predictive_back_finishing) == true) return
        val contentGroup = activity.findViewById<ViewGroup>(android.R.id.content)
        val rootContent = WinterThemeManager.findRealRootContent(contentGroup)
            ?: contentGroup
            ?: decor
            ?: run {
                activity.finish()
                PrimeTransitions.applyExplicitCloseXmlTransition(
                    activity,
                    R.anim.prime_close_enter,
                    R.anim.prime_close_exit
                )
                return
            }

        executeSwipeExitAnimator(
            activity = activity,
            rootContent = rootContent,
            fromGesture = false,
            isLeftEdge = rootContent.layoutDirection != View.LAYOUT_DIRECTION_RTL,
            initialCornerRadiusPx = 0f,
            originalOutlineProvider = rootContent.outlineProvider,
            originalClipToOutline = rootContent.clipToOutline,
            existingPreviousRoot = null,
            existingDimOverlay = null,
            onCompleted = {
                activity.finish()
                if (!isBottomSheetOrDialog(activity)) {
                    PrimeTransitions.applyExplicitCloseXmlTransition(activity, 0, 0)
                }
            }
        )
    }

    private fun executeSwipeExitAnimator(
        activity: ComponentActivity,
        rootContent: View,
        fromGesture: Boolean,
        isLeftEdge: Boolean,
        initialCornerRadiusPx: Float,
        originalOutlineProvider: ViewOutlineProvider?,
        originalClipToOutline: Boolean,
        existingPreviousRoot: View?,
        existingDimOverlay: View?,
        onCompleted: () -> Unit
    ) {
        val decor = activity.window?.decorView
        if (decor?.getTag(R.id.tag_predictive_back_finishing) == true) return
        decor?.setTag(R.id.tag_predictive_back_finishing, true)

        activeEnterAnimators.remove(activity)?.cancel()

        val density = activity.resources.displayMetrics.density
        val currentScreenWidth = rootContent.width.takeIf { it > 0 }?.toFloat()
            ?: activity.resources.displayMetrics.widthPixels.toFloat()

        val contentGroup = activity.findViewById<ViewGroup>(android.R.id.content)
        contentGroup?.findViewById<View>(R.id.winter_snow_overlay)
            ?.takeIf { it.parent === contentGroup }
            ?.alpha = 0f
        contentGroup?.findViewById<View>(R.id.winter_new_year_overlay)
            ?.takeIf { it.parent === contentGroup }
            ?.alpha = 0f

        var previousRootContent = existingPreviousRoot
        var dimOverlayView = existingDimOverlay
        var cornerRadiusPx = initialCornerRadiusPx

        if (!fromGesture) {
            ensureWindowTranslucent(activity)
            rootContent.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            rootContent.pivotX = rootContent.width / 2f
            rootContent.pivotY = rootContent.height / 2f
            rootContent.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx)
                }
            }
            rootContent.clipToOutline = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                rootContent.outlineAmbientShadowColor = 0x40000000
                rootContent.outlineSpotShadowColor = 0x60000000
            }

            val prevActivity = PrimeApplication.getPreviousActivity(activity)
            if (prevActivity != null && !prevActivity.isDestroyed && !prevActivity.isFinishing) {
                val prevRoot = prevActivity.findViewById<ViewGroup>(android.R.id.content)
                if (prevRoot != null) {
                    previousRootContent = prevRoot
                    prevRoot.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    dimOverlayView = View(prevActivity).apply {
                        setBackgroundColor(Color.BLACK)
                        alpha = 0.24f
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                    prevRoot.addView(dimOverlayView)
                    prevRoot.pivotX = prevRoot.width / 2f
                    prevRoot.pivotY = prevRoot.height / 2f
                    prevRoot.scaleX = 0.95f
                    prevRoot.scaleY = 0.95f
                }
            }
        }

        val startScale = rootContent.scaleX
        val startTransX = rootContent.translationX
        val startTransZ = rootContent.translationZ
        val prevStartScale = previousRootContent?.scaleX ?: 0.95f
        val dimStartAlpha = dimOverlayView?.alpha ?: 0.24f

        val shiftDirection = if (isLeftEdge) 1f else -1f
        val targetScale = if (fromGesture) (startScale - 0.04f).coerceAtLeast(0.88f) else 0.94f
        val targetTransX = if (fromGesture) {
            startTransX + shiftDirection * maxOf(currentScreenWidth * 0.56f, 96f * density)
        } else {
            shiftDirection * (currentScreenWidth * 0.88f)
        }
        val targetCornerRadiusPx = maxOf(initialCornerRadiusPx, 24f * density)
        val maxElevationPx = 12f * density

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (fromGesture) 220L else 260L
            interpolator = if (fromGesture) finishInterpolator else emphasizedInterpolator
        }

        animator.addUpdateListener { anim ->
            val frac = anim.animatedFraction.coerceIn(0f, 1f)
            val newScale = startScale + ((targetScale - startScale) * frac)
            rootContent.scaleX = newScale
            rootContent.scaleY = newScale
            rootContent.translationX = startTransX + ((targetTransX - startTransX) * frac)

            if (!fromGesture) {
                val cornerFrac = (frac / 0.35f).coerceIn(0f, 1f)
                val nextCorner = initialCornerRadiusPx + ((targetCornerRadiusPx - initialCornerRadiusPx) * cornerFrac)
                if (abs(nextCorner - cornerRadiusPx) >= 0.5f) {
                    cornerRadiusPx = nextCorner
                    rootContent.invalidateOutline()
                }
                rootContent.translationZ = startTransZ + ((maxElevationPx - startTransZ) * cornerFrac)
                val fadeFrac = ((frac - 0.36f) / 0.64f).coerceIn(0f, 1f)
                rootContent.alpha = 1f - fadeFrac
            } else {
                val cornerFrac = (frac / 0.5f).coerceIn(0f, 1f)
                val nextCorner = initialCornerRadiusPx + ((targetCornerRadiusPx - initialCornerRadiusPx) * cornerFrac)
                if (abs(nextCorner - cornerRadiusPx) >= 0.5f) {
                    cornerRadiusPx = nextCorner
                    rootContent.invalidateOutline()
                }
                rootContent.alpha = 1f - frac
            }

            previousRootContent?.let { prev ->
                val pScale = prevStartScale + ((1f - prevStartScale) * frac)
                prev.scaleX = pScale
                prev.scaleY = pScale
            }
            dimOverlayView?.alpha = dimStartAlpha * (1f - frac)
        }

        fun restorePrev() {
            previousRootContent?.let { prev ->
                prev.scaleX = 1.0f
                prev.scaleY = 1.0f
                prev.alpha = 1.0f
                prev.pivotX = prev.width / 2f
                prev.pivotY = prev.height / 2f
                prev.post {
                    prev.setLayerType(View.LAYER_TYPE_NONE, null)
                }
                dimOverlayView?.let { dim ->
                    (prev as? ViewGroup)?.removeView(dim)
                }
            }
            previousRootContent = null
            dimOverlayView = null
        }

        var destroyedEarly = false
        val observer = object : androidx.lifecycle.LifecycleEventObserver {
            override fun onStateChanged(
                source: androidx.lifecycle.LifecycleOwner,
                event: androidx.lifecycle.Lifecycle.Event
            ) {
                if (event == androidx.lifecycle.Lifecycle.Event.ON_DESTROY) {
                    destroyedEarly = true
                    animator.cancel()
                    restorePrev()
                    rootContent.outlineProvider = originalOutlineProvider
                    rootContent.clipToOutline = originalClipToOutline
                    source.lifecycle.removeObserver(this)
                }
            }
        }
        activity.lifecycle.addObserver(observer)

        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                activity.lifecycle.removeObserver(observer)
                if (destroyedEarly) return
                rootContent.alpha = 0f
                rootContent.visibility = View.INVISIBLE
                restorePrev()
                if (!activity.isFinishing && !activity.isDestroyed) {
                    onCompleted()
                }
            }

            override fun onAnimationCancel(animation: Animator) {
                activity.lifecycle.removeObserver(observer)
                restorePrev()
            }
        })
        animator.start()
    }

    @JvmStatic
    fun playEnterTransition(activity: ComponentActivity, targetView: View? = null) {
        if (activity.isTaskRoot || PrimeApplication.getPreviousActivity(activity) == null) return
        if (PrimeTransitions.shouldUseLightweightTransitions(activity)) return

        val isMultiPane = isMultiPaneLayout(activity)
        if (!isMultiPane) {
            ensureWindowTranslucent(activity)
        } else {
            // Embedded splits and fullscreen tablet screens already have crisp window/embedding transitions
            return
        }

        if (activity is MediaPlayerActivity && activity.intent.hasExtra("EXTRA_RECT")) return

        val decorView = activity.window.decorView
        decorView.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (decorView.viewTreeObserver.isAlive) {
                    decorView.viewTreeObserver.removeOnPreDrawListener(this)
                }
                if (activity.isDestroyed || activity.isFinishing) return true

                val isMultiPane = isMultiPaneLayout(activity)
                if (!isMultiPane) {
                    ensureWindowTranslucent(activity)
                }

                val contentGroup = activity.findViewById<ViewGroup>(android.R.id.content)
                val winterOverlay = contentGroup?.findViewById<View>(R.id.winter_snow_overlay)
                    ?.takeIf { it.parent === contentGroup }
                val newYearOverlay = contentGroup?.findViewById<View>(R.id.winter_new_year_overlay)
                    ?.takeIf { it.parent === contentGroup }
                winterOverlay?.alpha = 0f
                newYearOverlay?.alpha = 0f
                val rootContent = targetView
                    ?: WinterThemeManager.findRealRootContent(contentGroup)
                    ?: contentGroup
                    ?: decorView

                val density = activity.resources.displayMetrics.density
                val screenWidth = activity.resources.displayMetrics.widthPixels.toFloat()

                val originalOutlineProvider = rootContent.outlineProvider
                val originalClipToOutline = rootContent.clipToOutline

                var previousRootContent: View? = null
                var dimOverlayView: View? = null
                val prevActivity = PrimeApplication.getPreviousActivity(activity)

                var enterCornerRadiusPx = 24f * density
                if (isMultiPane) {
                    rootContent.alpha = 0f
                    rootContent.translationY = 8f * density
                } else {
                    val maxElevationPx = 12f * density

                    rootContent.outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, enterCornerRadiusPx)
                        }
                    }
                    rootContent.clipToOutline = true
                    rootContent.scaleX = 0.97f
                    rootContent.scaleY = 0.97f
                    rootContent.alpha = 1.0f
                    rootContent.translationX = screenWidth

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        rootContent.outlineAmbientShadowColor = 0x40000000
                        rootContent.outlineSpotShadowColor = 0x60000000
                    }
                    rootContent.translationZ = maxElevationPx
                    rootContent.setLayerType(View.LAYER_TYPE_HARDWARE, null)

                    if (prevActivity != null && !prevActivity.isDestroyed && !prevActivity.isFinishing) {
                        val prevRoot = prevActivity.findViewById<ViewGroup>(android.R.id.content)
                        if (prevRoot != null) {
                            previousRootContent = prevRoot
                            prevRoot.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                            prevRoot.pivotX = prevRoot.width / 2f
                            prevRoot.pivotY = prevRoot.height / 2f

                            dimOverlayView = View(prevActivity).apply {
                                setBackgroundColor(Color.BLACK)
                                alpha = 0f
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                            if (dimOverlayView?.parent == null) {
                                prevRoot.addView(dimOverlayView)
                            }
                        }
                    }
                }

                val animator = ValueAnimator.ofFloat(0f, 1f)
                animator.duration = 260
                animator.interpolator = enterEaseInterpolator

                if (isMultiPane) {
                    val startY = 8f * density
                    animator.addUpdateListener { anim ->
                        val frac = anim.animatedFraction.coerceIn(0f, 1f)
                        rootContent.alpha = (frac / 0.5f).coerceIn(0f, 1f)
                        rootContent.translationY = startY * (1f - frac)
                    }
                } else {
                    val startScale = 0.97f
                    val startZ = 12f * density
                    val startX = screenWidth
                    val startCorner = 24f * density

                    animator.addUpdateListener { anim ->
                        val frac = anim.animatedFraction.coerceIn(0f, 1f)

                        val newScale = startScale + ((1f - startScale) * frac)
                        rootContent.scaleX = newScale
                        rootContent.scaleY = newScale

                        rootContent.translationZ = startZ * (1f - frac)
                        rootContent.translationX = startX * (1f - frac)

                        // Smoothly flatten rounded corners into the final square screen (no hard end pop).
                        val cornerEase = ((frac - 0.55f) / 0.45f).coerceIn(0f, 1f)
                        val nextCorner = startCorner * (1f - cornerEase)
                        if (abs(nextCorner - enterCornerRadiusPx) >= 0.5f) {
                            enterCornerRadiusPx = nextCorner
                            rootContent.invalidateOutline()
                        }

                        previousRootContent?.let { prev ->
                            val pScale = 1.0f - (0.05f * frac)
                            prev.scaleX = pScale
                            prev.scaleY = pScale
                        }
                        dimOverlayView?.alpha = 0.24f * frac
                    }
                }

                val observer = object : androidx.lifecycle.LifecycleEventObserver {
                    override fun onStateChanged(source: androidx.lifecycle.LifecycleOwner, event: androidx.lifecycle.Lifecycle.Event) {
                        if (event == androidx.lifecycle.Lifecycle.Event.ON_DESTROY) {
                            animator.cancel()
                            source.lifecycle.removeObserver(this)
                        }
                    }
                }
                activity.lifecycle.addObserver(observer)

                var cleanedUp = false
                fun cleanup() {
                    if (cleanedUp) return
                    cleanedUp = true
                    activeEnterAnimators.remove(activity)
                    activity.lifecycle.removeObserver(observer)

                    rootContent.scaleX = 1.0f
                    rootContent.scaleY = 1.0f
                    rootContent.translationX = 0f
                    rootContent.translationY = 0f
                    rootContent.translationZ = 0f
                    rootContent.alpha = 1.0f
                    winterOverlay?.alpha = 1.0f
                    newYearOverlay?.alpha = 1.0f
                    rootContent.outlineProvider = originalOutlineProvider
                    rootContent.clipToOutline = originalClipToOutline
                    rootContent.setLayerType(View.LAYER_TYPE_NONE, null)

                    previousRootContent?.let { prev ->
                        prev.scaleX = 1.0f
                        prev.scaleY = 1.0f
                        prev.alpha = 1.0f
                        prev.setLayerType(View.LAYER_TYPE_NONE, null)
                        dimOverlayView?.let { dim ->
                            (prev as? ViewGroup)?.removeView(dim)
                        }
                    }
                    previousRootContent = null
                    dimOverlayView = null
                }

                animator.addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        cleanup()
                    }

                    override fun onAnimationCancel(animation: Animator) {
                        cleanup()
                    }
                })

                activeEnterAnimators.remove(activity)?.cancel()
                activeEnterAnimators[activity] = animator
                animator.start()
                return true
            }
        })
    }

    private class GestureController(
        val activity: ComponentActivity,
        private val targetView: View?,
        val onBackCompleted: (() -> Unit)?
    ) {
        private val rootContent: View
            get() {
                val contentGroup = activity.findViewById<ViewGroup>(android.R.id.content)
                return targetView
                    ?: WinterThemeManager.findRealRootContent(contentGroup)
                    ?: contentGroup
                    ?: activity.window.decorView
            }

        private val density: Float
            get() = activity.resources.displayMetrics.density

        private val screenWidth: Float
            get() = rootContent.width.takeIf { it > 0 }?.toFloat()
                ?: activity.resources.displayMetrics.widthPixels.toFloat()

        private val maxCornerRadiusPx: Float
            get() = 32f * density

        private val maxShiftPx: Float
            get() = 24f * density

        var isExecutingBack = false
        var hasStartedBackGesture = false
        var currentCornerRadiusPx: Float = 0f
        var originalOutlineProvider: ViewOutlineProvider? = null
        var originalClipToOutline: Boolean = false

        var previousRootContent: View? = null
        var dimOverlayView: View? = null
        var currentSwipeEdge: Int = BackEventCompat.EDGE_LEFT

        // Touch gesture tracking
        var isSwiping = false
        var isSwipeAllowed = false
        var startX = 0f
        var startY = 0f
        var velocityTracker: VelocityTracker? = null
        val touchSlop = ViewConfiguration.get(activity).scaledTouchSlop

        private fun shouldInterceptBackCallback(): Boolean {
            return !isMultiPaneLayout() &&
                !PrimeTransitions.shouldUseLightweightTransitions(activity) &&
                !activity.isTaskRoot &&
                PrimeApplication.getPreviousActivity(activity) != null
        }

        init {
            // 1. Native Predictive Back Callback
            val backCallback = object : OnBackPressedCallback(shouldInterceptBackCallback()) {
                override fun handleOnBackStarted(backEvent: BackEventCompat) {
                    if (!shouldInterceptBackCallback()) {
                        isEnabled = false
                        activity.onBackPressedDispatcher.onBackPressed()
                        isEnabled = shouldInterceptBackCallback()
                        return
                    }
                    startBackGesture(backEvent.swipeEdge)
                }

                override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                    if (!isEnabled || isExecutingBack || isMultiPaneLayout() || hasActiveBottomSheet(rootContent)) return
                    if (!hasStartedBackGesture) {
                        startBackGesture(backEvent.swipeEdge)
                    }
                    applyProgress(backEvent.progress, currentSwipeEdge == BackEventCompat.EDGE_LEFT, backEvent.touchY)
                }

                override fun handleOnBackPressed() {
                    if (!isEnabled) return
                    executeFinishAnimation()
                }

                override fun handleOnBackCancelled() {
                    if (!isEnabled) return
                    executeCancelAnimation()
                }
            }
            activity.onBackPressedDispatcher.addCallback(activity, backCallback)

            // Dynamically evaluate callback state on resume and configuration change (fold/unfold/resize)
            activity.lifecycle.addObserver(androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    backCallback.isEnabled = shouldInterceptBackCallback()
                }
            })
            val configCallback = object : android.content.ComponentCallbacks {
                override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
                    backCallback.isEnabled = shouldInterceptBackCallback()
                }
                @Deprecated("Deprecated in Java")
                override fun onLowMemory() = Unit
            }
            activity.registerComponentCallbacks(configCallback)
            activity.lifecycle.addObserver(androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_DESTROY) {
                    try { activity.unregisterComponentCallbacks(configCallback) } catch (_: Exception) {}
                }
            })

            // 2. Custom Touch Interceptor for Swipe-to-Dismiss
            val originalWindowCallback = activity.window.callback
            activity.window.callback = object : Window.Callback by originalWindowCallback {
                override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                    if (isGestureLocked || activity.isTaskRoot || PrimeApplication.getPreviousActivity(activity) == null ||
                        PrimeTransitions.shouldUseLightweightTransitions(activity)
                    ) {
                        return originalWindowCallback.dispatchTouchEvent(event)
                    }
                    
                    if (isExecutingBack || isMultiPaneLayout() || hasActiveBottomSheet(rootContent) ||
                        (activity is ChatPersonActivity && activity.hasActiveBackIntercept())
                    ) {
                        return originalWindowCallback.dispatchTouchEvent(event)
                    }

                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = event.rawX
                            startY = event.rawY
                            isSwiping = false
                            
                            // Check immediately if we touched an interactive element
                            // Passing dx=0 because we don't know the direction yet, but we want to fail fast for SeekBars/Sliders
                            isSwipeAllowed = !hasHorizontalConflict(rootContent, startX.toInt(), startY.toInt(), 0f, startX, screenWidth, density, activity)
                            
                            if (isSwipeAllowed) {
                                velocityTracker = VelocityTracker.obtain()
                                velocityTracker?.addMovement(event)
                            }
                            // Allow children to receive the touch event
                            return originalWindowCallback.dispatchTouchEvent(event)
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (!isSwipeAllowed) {
                                return originalWindowCallback.dispatchTouchEvent(event)
                            }

                            velocityTracker?.addMovement(event)
                            val dx = event.rawX - startX
                            val dy = event.rawY - startY

                            if (!isSwiping) {
                                // If vertical scroll is dominating, cancel swipe ability
                                if (abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                                    isSwipeAllowed = false
                                    return originalWindowCallback.dispatchTouchEvent(event)
                                }

                                val isMovingRight = dx > touchSlop
                                val isMovingLeft = dx < -touchSlop
                                // Strict horizontal check
                                val isHorizontal = abs(dx) > abs(dy) * 1.5f

                                if ((isMovingRight || isMovingLeft) && isHorizontal) {
                                    // Deep hit-test again now with direction (dx) for ScrollViews and Swipe-to-Reply
                                    if (!hasHorizontalConflict(rootContent, startX.toInt(), startY.toInt(), dx, startX, screenWidth, density, activity)) {
                                        isSwiping = true
                                        val edge = if (isMovingRight) BackEventCompat.EDGE_LEFT else BackEventCompat.EDGE_RIGHT
                                        startBackGesture(edge)

                                        // Cancel touch sequence for child views
                                        val cancelEvent = MotionEvent.obtain(event)
                                        cancelEvent.action = MotionEvent.ACTION_CANCEL
                                        originalWindowCallback.dispatchTouchEvent(cancelEvent)
                                        cancelEvent.recycle()
                                    } else {
                                        isSwipeAllowed = false // Abort trying to swipe for this gesture
                                    }
                                }
                            }

                            if (isSwiping) {
                                val isLeft = currentSwipeEdge == BackEventCompat.EDGE_LEFT
                                val progress = (abs(event.rawX - startX) / screenWidth).coerceIn(0f, 1f)

                                // Apply identical progress mapping to native predictive back
                                applyProgress(progress, isLeft, event.rawY)
                                return true // Consume
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (isSwiping) {
                                velocityTracker?.addMovement(event)
                                velocityTracker?.computeCurrentVelocity(1000)
                                val vx = velocityTracker?.xVelocity ?: 0f
                                val isLeft = currentSwipeEdge == BackEventCompat.EDGE_LEFT

                                val progress = (abs(event.rawX - startX) / screenWidth).coerceIn(0f, 1f)

                                val velocityCondition = if (isLeft) vx > 500f else vx < -500f

                                if (progress > 0.35f || velocityCondition) {
                                    executeFinishAnimation()
                                } else {
                                    executeCancelAnimation()
                                }

                                velocityTracker?.recycle()
                                velocityTracker = null
                                isSwiping = false
                                return true
                            }
                            velocityTracker?.recycle()
                            velocityTracker = null
                        }
                    }
                    return originalWindowCallback.dispatchTouchEvent(event)
                }
            }
        }

        /**
         * Recursively hit-tests the View hierarchy to check if a conflicting horizontally scrollable
         * or interactive element is present under the finger.
         */
        private fun hasHorizontalConflict(
            v: View, x: Int, y: Int, dx: Float, startX: Float, screenWidth: Float, density: Float, activity: ComponentActivity
        ): Boolean {
            if (v.visibility != View.VISIBLE) return false

            val location = IntArray(2)
            v.getLocationOnScreen(location)
            val left = location[0]
            val top = location[1]
            val right = left + v.width
            val bottom = top + v.height

            // Target is outside this view
            if (x < left || x > right || y < top || y > bottom) return false

            // Check children recursively first (top-down in Z-order conceptually)
            if (v is ViewGroup) {
                for (i in v.childCount - 1 downTo 0) {
                    val child = v.getChildAt(i)
                    if (hasHorizontalConflict(child, x, y, dx, startX, screenWidth, density, activity)) {
                        return true
                    }
                }
            }

            // Protect Multi-Selection in ChatPersonActivity
            if (activity.javaClass.simpleName == "ChatPersonActivity") {
                try {
                    val field = activity.javaClass.getDeclaredField("isMultiSelectionActive")
                    field.isAccessible = true
                    if (field.getBoolean(activity)) {
                        val edgeWidthPx = 40f * density
                        if (startX > edgeWidthPx && startX < screenWidth - edgeWidthPx) {
                            return true
                        }
                    }
                } catch (_: Exception) {}
            }

            // Check if current view is a globally conflicting input type (Slider, SeekBar, Emoji panel, Search bar, etc.)
            if (v is android.widget.SeekBar || v is android.widget.ProgressBar || v is VoiceMessageItemView) {
                return true
            }
            val className = v.javaClass.simpleName
            val idName = try { v.resources.getResourceEntryName(v.id) } catch (_: Exception) { "" }
            
            if (idName.contains("Voice") || idName.contains("Mic") || idName.contains("Record") || idName.contains("btnVoiceVideoNote") ||
                idName == "blurEmojiPanel" || idName == "composeEmojiPanel" || idName == "layoutInChatSearchBar" ||
                className.contains("SeekBar") || className.contains("Slider") || className.contains("Switch") || className.contains("ProgressBar")) {
                return true
            }

            // Protect RecyclerView's ItemTouchHelper (Swipe-to-Reply / Swipe-to-Delete)
            if (className.contains("RecyclerView") || className.contains("ChatMessageView")) {
                val edgeWidthPx = 40f * density
                val isEdgeSwipe = startX <= edgeWidthPx || startX >= screenWidth - edgeWidthPx
                
                // If it's a left swipe (dx < 0) from the center, we assume it's Swipe-to-Reply
                if (dx < 0 && !isEdgeSwipe) {
                    return true
                }
            }

            // Check if current view can scroll horizontally in the swiping direction.
            // If dx > 0 (swipe right), check if view can scroll LEFT (-1)
            // If dx < 0 (swipe left), check if view can scroll RIGHT (1)
            val direction = if (dx > 0) -1 else 1
            if (dx != 0f && v.canScrollHorizontally(direction)) {
                return true
            }

            return false
        }

        private fun hasActiveBottomSheet(root: View): Boolean {
            if (root is ViewGroup) {
                for (i in 0 until root.childCount) {
                    val child = root.getChildAt(i)
                    if (child.visibility == View.VISIBLE) {
                        val lp = child.layoutParams
                        if (lp is androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) {
                            if (lp.behavior is com.google.android.material.bottomsheet.BottomSheetBehavior<*>) {
                                val behavior = lp.behavior as com.google.android.material.bottomsheet.BottomSheetBehavior<*>
                                if (behavior.state != com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN && 
                                    behavior.state != com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_COLLAPSED) {
                                    return true
                                }
                            }
                        }
                        val className = child.javaClass.simpleName
                        if (className.contains("BottomSheet") || className.contains("PopupLayout")) return true
                        if (hasActiveBottomSheet(child)) return true
                    }
                }
            }
            return false
        }

        private fun isMultiPaneLayout(): Boolean {
            return isMultiPaneLayout(activity)
        }

        private fun startBackGesture(edge: Int) {
            if (isExecutingBack || isMultiPaneLayout() || hasActiveBottomSheet(rootContent)) return
            hasStartedBackGesture = true
            currentSwipeEdge = edge
            activeEnterAnimators.remove(activity)?.cancel()
            val contentGroup = activity.findViewById<ViewGroup>(android.R.id.content)
            contentGroup?.findViewById<View>(R.id.winter_snow_overlay)
                ?.takeIf { it.parent === contentGroup }
                ?.alpha = 0f
            contentGroup?.findViewById<View>(R.id.winter_new_year_overlay)
                ?.takeIf { it.parent === contentGroup }
                ?.alpha = 0f

            // Keep the current window background transparent and surface format translucent
            // so the previous activity stays visible behind rootContent (never null decorView background).
            ensureWindowTranslucent(activity)

            rootContent.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            originalOutlineProvider = rootContent.outlineProvider
            originalClipToOutline = rootContent.clipToOutline

            rootContent.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, currentCornerRadiusPx)
                }
            }
            rootContent.clipToOutline = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                rootContent.outlineAmbientShadowColor = 0x40000000
                rootContent.outlineSpotShadowColor = 0x60000000
            }

            val prevActivity = PrimeApplication.getPreviousActivity(activity)
            if (prevActivity != null && !prevActivity.isDestroyed && !prevActivity.isFinishing) {
                val prevRoot = prevActivity.findViewById<ViewGroup>(android.R.id.content)
                if (prevRoot != null) {
                    previousRootContent = prevRoot
                    prevRoot.setLayerType(View.LAYER_TYPE_HARDWARE, null)

                    if (dimOverlayView == null) {
                        dimOverlayView = View(prevActivity).apply {
                            setBackgroundColor(Color.BLACK)
                            alpha = 0.24f
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    }
                    if (dimOverlayView?.parent == null) {
                        prevRoot.addView(dimOverlayView)
                    }

                    prevRoot.scaleX = 0.95f
                    prevRoot.scaleY = 0.95f
                    prevRoot.pivotX = prevRoot.width / 2f
                    prevRoot.pivotY = prevRoot.height / 2f
                }
            }
        }

        private fun applyProgress(rawProgress: Float, isLeftEdge: Boolean, touchY: Float) {
            // Track the finger 1:1 without aggressive non-linear jump near progress = 0.
            val progress = rawProgress.coerceIn(0f, 1f)

            val scale = 1.0f - (progress * 0.12f)
            rootContent.scaleX = scale
            rootContent.scaleY = scale

            val pivotX = if (isLeftEdge) rootContent.width.toFloat() else 0f
            val targetPivotY = if (touchY.isNaN()) (rootContent.height / 2f) else touchY
            val currentPivotY = (rootContent.height / 2f) * 0.5f + targetPivotY * 0.5f
            
            rootContent.pivotX = pivotX
            rootContent.pivotY = currentPivotY

            val shiftDirection = if (isLeftEdge) 1f else -1f
            rootContent.translationX = shiftDirection * (progress * maxShiftPx)

            val nextCorner = progress * maxCornerRadiusPx
            if (abs(nextCorner - currentCornerRadiusPx) >= 0.5f) {
                currentCornerRadiusPx = nextCorner
                rootContent.invalidateOutline()
            }
            rootContent.translationZ = progress * (12f * activity.resources.displayMetrics.density)

            previousRootContent?.let { prev ->
                val prevScale = 0.95f + (progress * 0.05f)
                prev.scaleX = prevScale
                prev.scaleY = prevScale
                dimOverlayView?.alpha = 0.24f * (1f - progress)
            }
        }

        fun executeFinishAnimation() {
            if (isExecutingBack || isMultiPaneLayout() || hasActiveBottomSheet(rootContent) ||
                PrimeTransitions.areAnimationsDisabled(activity)
            ) {
                if (!isExecutingBack) {
                    hasStartedBackGesture = false
                    onBackCompleted?.invoke() ?: run {
                        if (isMultiPaneLayout() && !PrimeTransitions.isEmbedded(activity) &&
                            !PrimeTransitions.areAnimationsDisabled(activity)
                        ) {
                            activity.window?.decorView?.setTag(R.id.tag_predictive_back_finishing, "xml_side_close")
                            PrimeTransitions.applyExplicitCloseXmlTransition(
                                activity,
                                R.anim.prime_close_enter,
                                R.anim.prime_close_exit
                            )
                            activity.finish()
                            PrimeTransitions.applyExplicitCloseXmlTransition(
                                activity,
                                R.anim.prime_close_enter,
                                R.anim.prime_close_exit
                            )
                        } else {
                            activity.finish()
                            PrimeTransitions.applyCloseTransition(activity)
                        }
                    }
                }
                return
            }

            if (!hasStartedBackGesture) {
                // Triggered from a Back Arrow or non-gestural back tap: verify translucent swipe is supported
                if (!ensureWindowTranslucent(activity)) {
                    hasStartedBackGesture = false
                    onBackCompleted?.invoke() ?: run {
                        activity.window?.decorView?.setTag(R.id.tag_predictive_back_finishing, "xml_side_close")
                        PrimeTransitions.applyExplicitCloseXmlTransition(
                            activity,
                            R.anim.prime_close_enter,
                            R.anim.prime_close_exit
                        )
                        activity.finish()
                        PrimeTransitions.applyExplicitCloseXmlTransition(
                            activity,
                            R.anim.prime_close_enter,
                            R.anim.prime_close_exit
                        )
                    }
                    return
                }
            }

            isExecutingBack = true
            val wasFromGesture = hasStartedBackGesture
            hasStartedBackGesture = false
            val defaultLeftEdge = rootContent.layoutDirection != View.LAYOUT_DIRECTION_RTL
            val isLeftEdge = if (wasFromGesture) currentSwipeEdge == BackEventCompat.EDGE_LEFT else defaultLeftEdge

            executeSwipeExitAnimator(
                activity = activity,
                rootContent = rootContent,
                fromGesture = wasFromGesture,
                isLeftEdge = isLeftEdge,
                initialCornerRadiusPx = currentCornerRadiusPx,
                originalOutlineProvider = originalOutlineProvider,
                originalClipToOutline = originalClipToOutline,
                existingPreviousRoot = previousRootContent,
                existingDimOverlay = dimOverlayView,
                onCompleted = {
                    previousRootContent = null
                    dimOverlayView = null
                    if (onBackCompleted != null) {
                        onBackCompleted.invoke()
                    } else {
                        activity.finish()
                        if (!isBottomSheetOrDialog(activity)) {
                            PrimeTransitions.applyExplicitCloseXmlTransition(activity, 0, 0)
                        }
                    }
                    rootContent.postDelayed({ isExecutingBack = false }, 100)
                }
            )
        }

        private fun executeCancelAnimation() {
            if (isExecutingBack || isMultiPaneLayout() || hasActiveBottomSheet(rootContent)) return
            hasStartedBackGesture = false

            val animator = ValueAnimator.ofFloat(0f, 1f)
            animator.duration = 240
            animator.interpolator = cancelReleaseInterpolator

            val startScale = rootContent.scaleX
            val startTransX = rootContent.translationX
            val startTransZ = rootContent.translationZ
            val startCorners = currentCornerRadiusPx

            val prevStartScale = previousRootContent?.scaleX ?: 1.0f
            val dimStartAlpha = dimOverlayView?.alpha ?: 0.0f

            animator.addUpdateListener { anim ->
                val frac = anim.animatedFraction.coerceIn(0f, 1f)
                val oneMinus = (1f - frac).coerceIn(0f, 1f)

                rootContent.scaleX = startScale + ((1f - startScale) * frac)
                rootContent.scaleY = startScale + ((1f - startScale) * frac)
                rootContent.translationX = startTransX * oneMinus
                rootContent.translationZ = startTransZ * oneMinus

                val nextCorner = startCorners * oneMinus
                if (abs(nextCorner - currentCornerRadiusPx) >= 0.5f) {
                    currentCornerRadiusPx = nextCorner
                    rootContent.invalidateOutline()
                }

                previousRootContent?.let { prev ->
                    val pScale = prevStartScale + ((1f - prevStartScale) * frac)
                    prev.scaleX = pScale
                    prev.scaleY = pScale
                }
                dimOverlayView?.alpha = dimStartAlpha * oneMinus
            }

            animator.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    resetViewProperties()
                    resetPreviousViewProperties()
                }
            })
            animator.start()
        }

        private fun resetViewProperties() {
            rootContent.scaleX = 1.0f
            rootContent.scaleY = 1.0f
            rootContent.translationX = 0f
            rootContent.translationZ = 0f
            rootContent.alpha = 1.0f
            rootContent.pivotX = rootContent.width / 2f
            rootContent.pivotY = rootContent.height / 2f
            currentCornerRadiusPx = 0f
            rootContent.outlineProvider = originalOutlineProvider
            rootContent.clipToOutline = originalClipToOutline
            val contentGroup = activity.findViewById<ViewGroup>(android.R.id.content)
            contentGroup?.findViewById<View>(R.id.winter_snow_overlay)
                ?.takeIf { it.parent === contentGroup }
                ?.alpha = 1.0f
            contentGroup?.findViewById<View>(R.id.winter_new_year_overlay)
                ?.takeIf { it.parent === contentGroup }
                ?.alpha = 1.0f
            rootContent.post {
                rootContent.setLayerType(View.LAYER_TYPE_NONE, null)
            }
        }

        private fun resetPreviousViewProperties() {
            previousRootContent?.let { prev ->
                prev.scaleX = 1.0f
                prev.scaleY = 1.0f
                prev.alpha = 1.0f
                prev.pivotX = prev.width / 2f
                prev.pivotY = prev.height / 2f
                prev.post {
                    prev.setLayerType(View.LAYER_TYPE_NONE, null)
                }
                dimOverlayView?.let { dim ->
                    (prev as? ViewGroup)?.removeView(dim)
                }
            }
            previousRootContent = null
            dimOverlayView = null
        }
    }
}