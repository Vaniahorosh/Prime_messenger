package com.messenger.prime

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Outline
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.viewpager2.widget.ViewPager2
import eightbitlab.com.blurview.BlurTarget
import eightbitlab.com.blurview.BlurView as EightBitBlurView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Calm, deterministic scroll/pull header motion controller shared by SettingsActivity
 * and PersonInformationActivity.
 *
 * Fixes all alignment & clipping issues when photoCard has a non-centered horizontalBias:
 * - Always centers expanded avatar horizontally with equal side margins (12dp).
 * - Always arcs collapsed droplet horizontally straight into the front camera cutout.
 * - Clips collapse droplet cleanly to a rounded oval so RenderEffect never shows square edges.
 * - Uses a real BlurView 4.0.0 frosted glass capsule targeting photoCard's inner BlurTarget
 *   for the expanded nickname pill.
 * - Uses cached neutral geometry (zero per-frame getLocationOnScreen or measure/layout churn).
 */
class ProfileHeaderMotionController(
    private val context: Context,
    private val nestedScrollView: NestedScrollView,
    private val headerStaticBlock: View,
    private val photoCard: View,
    private val avatarPager: ViewPager2?,
    private val avatarCounter: TextView?,
    private val nameView: TextView,
    private val statusView: View,
    private val leftButtonsColumn: View,
    private val coverViews: List<View>,
    private val sheetBackground: View?,
    private val contentSection: View? = null,
    private val editCoverButton: View? = null,
    private val onExpandedLockChanged: ((Boolean) -> Unit)? = null,
    private val onOpenFullScreenPhoto: (() -> Unit)? = null,
    private val isDisabled: () -> Boolean = { false }
) {
    private enum class DragMode { NONE, VERTICAL_EXPAND, HORIZONTAL_HISTORY }

    private val density = context.resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    // Cached neutral geometry (captured once at scrollY == 0, scale == 1, translation == 0)
    private var topInsetPx = 0
    private var cutoutCenterYInWindow = 0f
    private var baseCardWidth = 0f
    private var baseCardHeight = 0f
    private var baseCardTopInWindow = 0f
    private var baseCardCenterYInWindow = 0f
    private var baseCardCenterXInParent = 0f
    private var baseParentWidth = 0f
    private var baseLeftColCenterXInParent = 0f
    private var baseLeftColWidth = 0f
    private var baseLeftColTopInParent = 0f
    private var baseCardCenterYInParent = 0f
    private var baseNameTopInParent = 0f
    private var baseNameHeight = 0f
    private var baseStatusTopInParent = 0f
    private var baseStatusHeight = 0f
    private var baseContentTopInScroll = 0f
    private var buttonNeutralCentersY = FloatArray(0)
    private var geometryReady = false

    private var basePhotoCardTranslationZ = photoCard.translationZ
    private var baseNameTranslationZ = nameView.translationZ
    private var baseStatusTranslationZ = statusView.translationZ
    private var baseLeftColElevation = leftButtonsColumn.elevation
    private var baseLeftColTranslationZ = leftButtonsColumn.translationZ
    private var baseHeaderTranslationZ = headerStaticBlock.translationZ
    private var basePhotoOutlineProvider: ViewOutlineProvider? = photoCard.outlineProvider
    private var basePhotoClipToOutline = photoCard.clipToOutline
    private var avatarFrameLayout: AvatarFrameLayout? = null
    private var lastAppliedBlurRadius = 0f
    private var currentClipRadiusPx = 0f
    private var isCustomOutlineActive = false

    // Normalized channels (mutually exclusive: expand > 0 disables collapse)
    private var collapseProgress = 0f
    private var expandProgress = 0f
    private var isExpandedLocked = false
    private var currentScrollY = 0

    // Touch state machine (multi-touch safe)
    private var dragMode = DragMode.NONE
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var downRawX = 0f
    private var downRawY = 0f
    private var startExpandProgress = 0f
    private var velocityTracker: VelocityTracker? = null
    private var openPhotoHapticFired = false
    private var didCancelChildren = false

    // Local BlurTarget wrapping ONLY the avatar photo view inside photoCard (never counter/capsule)
    private var avatarBlurTarget: BlurTarget? = null
    private var wrappedAvatarView: View? = null

    // Rounded dynamic outline for crisp circular droplet (collapse) and rounded card (expand)
    private val dynamicOutlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            if (view.width <= 0 || view.height <= 0) return
            val maxR = min(view.width, view.height) * 0.5f
            outline.setRoundRect(0, 0, view.width, view.height, currentClipRadiusPx.coerceIn(0f, maxR))
        }
    }

    // Soft dark optical droplet scrim (full-bleed rectangle so it respects ANY avatar frame shape without hard circle cut!)
    private val dropletOverlay = View(context).apply {
        isClickable = false
        isFocusable = false
        alpha = 0f
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = 175f * density
            colors = intArrayOf(
                Color.argb(225, 6, 9, 14),
                Color.argb(215, 11, 15, 23),
                Color.argb(245, 5, 7, 11)
            )
        }
    }

    // Real BlurView 4.0.0 frosted capsule mounted inside headerStaticBlock (in front of avatar)
    private val capsuleNameText = TextView(context).apply {
        setTextColor(if (isDark) Color.WHITE else Color.parseColor("#0F172A"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.CENTER
    }

    private val capsuleStatusText = TextView(context).apply {
        setTextColor(if (isDark) Color.argb(225, 241, 245, 249) else Color.argb(210, 30, 41, 59))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.CENTER
    }

    private val capsuleContent = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(
            (22f * density).toInt(),
            (8f * density).toInt(),
            (22f * density).toInt(),
            (8f * density).toInt()
        )
        addView(capsuleNameText)
        addView(capsuleStatusText)
    }

    private val capsuleBorderDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 26f * density
        setColor(
            if (isDark) Color.argb(110, 15, 23, 42)
            else Color.argb(150, 255, 255, 255)
        )
        setStroke(
            maxOf(1, (0.75f * density).toInt()),
            if (isDark) Color.argb(72, 255, 255, 255)
            else Color.argb(46, 15, 23, 42)
        )
    }

    private val expandedCapsule = EightBitBlurView(context).apply {
        isClickable = false
        isFocusable = false
        alpha = 0f
        visibility = View.GONE
        elevation = 28f * density
        translationZ = 28f * density
        background = capsuleBorderDrawable
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
        addView(
            capsuleContent,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
    }

    private var cachedCapsuleWidth = 0
    private var cachedCapsuleHeight = 0

    // Calm critically-damped spring (no jittery overshoot)
    private val expandValueHolder = FloatValueHolder(0f)
    private val expandSpring = SpringAnimation(expandValueHolder).apply {
        spring = SpringForce(0f).apply {
            stiffness = 280f
            dampingRatio = 0.88f
        }
        minimumVisibleChange = 0.002f
        addUpdateListener { _, value, _ ->
            expandProgress = value.coerceIn(0f, 1.04f)
            applyState()
        }
        addEndListener { _, canceled, value, _ ->
            if (!canceled) {
                expandProgress = value.coerceIn(0f, 1f)
                val locked = expandProgress >= 0.96f
                if (locked != isExpandedLocked) {
                    isExpandedLocked = locked
                    onExpandedLockChanged?.invoke(locked)
                }
                applyState()
            }
        }
    }

    private val layoutChangeListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        if (collapseProgress <= 0.001f && expandProgress <= 0.001f && nestedScrollView.scrollY == 0) {
            captureNeutralGeometry()
        }
    }

    private var isAttached = false

    fun attach() {
        if (isAttached) return
        isAttached = true

        // Disable clipping up the immediate parent chain so expanded avatar never clips top/right edges
        (photoCard.parent as? ViewGroup)?.apply {
            clipChildren = false
            clipToPadding = false
        }
        (headerStaticBlock as? ViewGroup)?.apply {
            clipChildren = false
            clipToPadding = false
        }
        (headerStaticBlock.parent as? ViewGroup)?.apply {
            clipChildren = false
            clipToPadding = false
        }
        nestedScrollView.clipChildren = false
        nestedScrollView.clipToPadding = false

        // Keep buttons statically behind photoCard (zero per-frame elevation churn)
        leftButtonsColumn.elevation = 0f
        leftButtonsColumn.translationZ = 2f
        photoCard.translationZ = maxOf(basePhotoCardTranslationZ, 14f * density)

        wrapAvatarInBlurTarget()

        // Mount frosted droplet sheen inside photoCard (above avatar photo, below counter)
        (photoCard as? ViewGroup)?.let { cardGroup ->
            if (dropletOverlay.parent == null) {
                val insertIdx = if (avatarBlurTarget != null) {
                    (cardGroup.indexOfChild(avatarBlurTarget) + 1).coerceAtMost(cardGroup.childCount)
                } else {
                    cardGroup.childCount
                }
                cardGroup.addView(
                    dropletOverlay,
                    insertIdx,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
        }

        // Mount frosted nickname capsule in headerStaticBlock (front of expanded photoCard)
        (headerStaticBlock as? ViewGroup)?.let { headerGroup ->
            if (expandedCapsule.parent == null) {
                headerGroup.addView(
                    expandedCapsule,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
            }
        }

        // Bind BlurView 4.0.0 capsule directly to avatarBlurTarget for genuine live photo blur
        avatarBlurTarget?.let { target ->
            val tint = if (isDark) Color.argb(120, 15, 23, 42) else Color.argb(155, 248, 250, 252)
            expandedCapsule.setupBlurTarget(
                blurTarget = target,
                blurRadius = 20f,
                tintColor = tint,
                scaleFactor = 4f,
                applyNoise = true
            )
            expandedCapsule.setBlurAutoUpdate(false)
        }

        syncCapsuleText()
        photoCard.addOnLayoutChangeListener(layoutChangeListener)

        nestedScrollView.post {
            if (!isAttached) return@post
            updateWindowInsets(ViewCompat.getRootWindowInsets(nestedScrollView))
            captureNeutralGeometry()
            currentScrollY = nestedScrollView.scrollY
            collapseProgress = computeCollapseProgress(currentScrollY)
            applyState()
        }
    }

    private fun wrapAvatarInBlurTarget() {
        val cardGroup = photoCard as? ViewGroup ?: return
        if (avatarBlurTarget != null) return

        // Find the avatar frame child (skip tvAvatarCounter)
        val avatarChild = (0 until cardGroup.childCount)
            .map { cardGroup.getChildAt(it) }
            .firstOrNull { it !== avatarCounter && it !== dropletOverlay }
            ?: return

        val idx = cardGroup.indexOfChild(avatarChild)
        val lp = avatarChild.layoutParams
        cardGroup.removeView(avatarChild)

        val target = BlurTarget(context).apply {
            layoutParams = lp
            clipChildren = false
            clipToPadding = false
        }
        target.addView(
            avatarChild,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        cardGroup.addView(target, idx)
        avatarBlurTarget = target
        wrappedAvatarView = avatarChild
        avatarFrameLayout = avatarChild as? AvatarFrameLayout
    }

    private fun unwrapAvatarBlurTarget() {
        val cardGroup = photoCard as? ViewGroup ?: return
        val target = avatarBlurTarget ?: return
        val child = wrappedAvatarView ?: return
        val idx = cardGroup.indexOfChild(target)
        val lp = target.layoutParams
        target.removeView(child)
        cardGroup.removeView(target)
        if (idx >= 0) {
            cardGroup.addView(child, idx, lp)
        } else {
            cardGroup.addView(child, lp)
        }
        avatarBlurTarget = null
        wrappedAvatarView = null
    }

    fun detach() {
        isAttached = false
        expandSpring.cancel()
        releaseVelocityTracker()
        photoCard.removeOnLayoutChangeListener(layoutChangeListener)
        expandedCapsule.setBlurAutoUpdate(false)
        (dropletOverlay.parent as? ViewGroup)?.removeView(dropletOverlay)
        (expandedCapsule.parent as? ViewGroup)?.removeView(expandedCapsule)
        unwrapAvatarBlurTarget()
        clearPhotoRenderEffect()
        restorePhotoOutline()
        resetViews()
    }

    fun onScrollChanged(scrollY: Int) {
        currentScrollY = scrollY
        if (!isAttached || isDisabled() || PrimeTransitions.areAnimationsDisabled(context)) return
        if (!geometryReady && scrollY == 0) {
            captureNeutralGeometry()
        }
        if (isExpandedLocked || dragMode == DragMode.VERTICAL_EXPAND) {
            if (scrollY != 0) nestedScrollView.scrollTo(0, 0)
            return
        }
        if (expandProgress > 0.01f && scrollY > 0) {
            snapExpandTo(0f)
        }
        collapseProgress = computeCollapseProgress(scrollY)
        applyState()
    }

    fun updateWindowInsets(insets: WindowInsetsCompat?) {
        if (insets == null) return
        val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
        topInsetPx = maxOf(systemBars.top, cutout.top)

        val rect = insets.displayCutout?.boundingRects?.firstOrNull()
        if (rect != null && rect.width() > 0 && rect.height() > 0) {
            cutoutCenterYInWindow = rect.exactCenterY()
        } else {
            cutoutCenterYInWindow = (topInsetPx * 0.50f).coerceAtLeast(18f * density)
        }
    }

    fun syncCapsuleText() {
        val nameText = nameView.text?.toString().orEmpty()
        capsuleNameText.text = nameText
        val statusText = when (statusView) {
            is TextView -> statusView.text?.toString().orEmpty()
            is ViewGroup -> findFirstTextView(statusView)?.text?.toString().orEmpty()
            else -> ""
        }
        capsuleStatusText.text = statusText
        capsuleStatusText.visibility = if (statusText.isBlank()) View.GONE else View.VISIBLE

        val maxW = (context.resources.displayMetrics.widthPixels - (64f * density).toInt()).coerceAtLeast((160f * density).toInt())
        capsuleNameText.maxWidth = (maxW - (44f * density).toInt()).coerceAtLeast((120f * density).toInt())
        expandedCapsule.measure(
            View.MeasureSpec.makeMeasureSpec(maxW, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        cachedCapsuleWidth = expandedCapsule.measuredWidth
        cachedCapsuleHeight = expandedCapsule.measuredHeight
    }

    fun handleBackPressed(): Boolean {
        if (isExpandedLocked || expandProgress > 0.08f) {
            collapseExpandedMode()
            return true
        }
        return false
    }

    fun isInExpandedMode(): Boolean = isExpandedLocked || expandProgress > 0.05f

    /**
     * Returns true only when the header is strictly in its neutral default position
     * (scroll at top, not collapsed, not expanded, and no active drag or spring animation).
     */
    fun isAtDefaultState(): Boolean {
        return !isExpandedLocked &&
            !expandSpring.isRunning &&
            expandProgress <= 0.005f &&
            collapseProgress <= 0.005f &&
            nestedScrollView.scrollY <= 1 &&
            dragMode == DragMode.NONE
    }

    fun collapseExpandedMode() {
        dragMode = DragMode.NONE
        isExpandedLocked = false
        onExpandedLockChanged?.invoke(false)
        snapExpandTo(0f)
    }

    fun resetIfDisabled() {
        if (isDisabled()) {
            expandSpring.cancel()
            collapseProgress = 0f
            expandProgress = 0f
            isExpandedLocked = false
            expandedCapsule.setBlurAutoUpdate(false)
            clearPhotoRenderEffect()
            restorePhotoOutline()
            resetViews()
        }
    }

    private fun captureNeutralGeometry() {
        if (photoCard.width <= 0 || photoCard.height <= 0) return
        if (nestedScrollView.scrollY != 0) return

        val prevTx = photoCard.translationX
        val prevTy = photoCard.translationY
        val prevSx = photoCard.scaleX
        val prevSy = photoCard.scaleY

        photoCard.translationX = 0f
        photoCard.translationY = 0f
        photoCard.scaleX = 1f
        photoCard.scaleY = 1f

        val loc = IntArray(2)
        photoCard.getLocationInWindow(loc)
        baseCardWidth = photoCard.width.toFloat()
        baseCardHeight = photoCard.height.toFloat()
        baseCardTopInWindow = loc[1].toFloat()
        baseCardCenterYInWindow = loc[1] + baseCardHeight * 0.5f
        baseCardCenterXInParent = photoCard.left + baseCardWidth * 0.5f
        baseCardCenterYInParent = photoCard.top + baseCardHeight * 0.5f
        baseParentWidth = (photoCard.parent as? View)?.width?.toFloat()
            ?: context.resources.displayMetrics.widthPixels.toFloat()

        baseLeftColWidth = leftButtonsColumn.width.toFloat()
        baseLeftColCenterXInParent = leftButtonsColumn.left + baseLeftColWidth * 0.5f
        baseLeftColTopInParent = leftButtonsColumn.top.toFloat()

        baseNameTopInParent = nameView.top.toFloat()
        baseNameHeight = nameView.height.toFloat().coerceAtLeast(24f * density)
        baseStatusTopInParent = statusView.top.toFloat()
        baseStatusHeight = statusView.height.toFloat().coerceAtLeast(18f * density)
        baseContentTopInScroll = contentSection?.top?.toFloat() ?: 0f

        if (leftButtonsColumn is ViewGroup) {
            val count = leftButtonsColumn.childCount
            if (buttonNeutralCentersY.size != count) {
                buttonNeutralCentersY = FloatArray(count)
            }
            for (i in 0 until count) {
                val child = leftButtonsColumn.getChildAt(i)
                buttonNeutralCentersY[i] = baseLeftColTopInParent + child.top + child.height * 0.5f
            }
        }

        photoCard.translationX = prevTx
        photoCard.translationY = prevTy
        photoCard.scaleX = prevSx
        photoCard.scaleY = prevSy

        geometryReady = true
    }

    private fun computeCollapseProgress(scrollY: Int): Float {
        val range = (220f * density).coerceAtLeast(1f)
        return (scrollY / range).coerceIn(0f, 1f)
    }

    /**
     * Call from Activity.dispatchTouchEvent(ev) so pull-to-expand, pull-up-to-close,
     * and pull-further-down-to-open-viewer work effortlessly everywhere (even on top of
     * photoCard / ViewPager2 / capsule) without fighting child touch interception.
     *
     * Returns true when this controller consumed the event (Activity should return true).
     */
    fun onDispatchTouchEvent(event: MotionEvent, dispatchCancel: (MotionEvent) -> Unit): Boolean {
        if (!isAttached || isDisabled() || PrimeTransitions.areAnimationsDisabled(context)) {
            return false
        }

        val atTop = nestedScrollView.scrollY <= 2
        if (!atTop && !isExpandedLocked && expandProgress <= 0.01f && dragMode == DragMode.NONE) {
            return false
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                downRawX = event.rawX
                downRawY = event.rawY
                startExpandProgress = expandProgress
                dragMode = DragMode.NONE
                openPhotoHapticFired = false
                didCancelChildren = false
                expandSpring.cancel()
                resetVelocityTracker()
                velocityTracker?.addMovement(event)
                return false
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                return dragMode == DragMode.VERTICAL_EXPAND
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val upIndex = event.actionIndex
                if (event.getPointerId(upIndex) == activePointerId) {
                    val newIndex = if (upIndex == 0) 1 else 0
                    if (newIndex < event.pointerCount) {
                        activePointerId = event.getPointerId(newIndex)
                        downRawX = event.rawX
                        downRawY = event.rawY
                        startExpandProgress = expandProgress
                    }
                }
                return dragMode == DragMode.VERTICAL_EXPAND
            }

            MotionEvent.ACTION_MOVE -> {
                val ptrIdx = event.findPointerIndex(activePointerId)
                if (ptrIdx < 0) return false
                velocityTracker?.addMovement(event)

                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY

                if (dragMode == DragMode.NONE) {
                    val minSlop = (touchSlop * 0.85f).coerceAtLeast(6f * density)
                    if (abs(dx) < minSlop && abs(dy) < minSlop) {
                        return false
                    }
                    if (abs(dx) > abs(dy) * 1.10f) {
                        // Horizontal swipe goes directly to ViewPager2 avatar history
                        dragMode = DragMode.HORIZONTAL_HISTORY
                        return false
                    }
                    val pullingDownAtTop = atTop && dy > minSlop && !isExpandedLocked
                    val draggingInExpanded = isExpandedLocked && abs(dy) > minSlop
                    if (pullingDownAtTop || draggingInExpanded) {
                        dragMode = DragMode.VERTICAL_EXPAND
                        downRawY = event.rawY
                        startExpandProgress = expandProgress
                        if (!didCancelChildren) {
                            didCancelChildren = true
                            val cancelEv = MotionEvent.obtain(event)
                            cancelEv.action = MotionEvent.ACTION_CANCEL
                            dispatchCancel(cancelEv)
                            cancelEv.recycle()
                        }
                    } else {
                        return false
                    }
                }

                if (dragMode == DragMode.VERTICAL_EXPAND) {
                    val pullRange = if (isExpandedLocked) 165f * density else 195f * density
                    val delta = (event.rawY - downRawY) / pullRange.coerceAtLeast(1f)
                    val raw = startExpandProgress + delta
                    expandProgress = when {
                        raw < 0f -> 0f
                        raw > 1f -> 1f + (raw - 1f) * 0.32f
                        else -> raw
                    }
                    if (isExpandedLocked && expandProgress >= 1.12f && !openPhotoHapticFired) {
                        openPhotoHapticFired = true
                        try {
                            photoCard.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                        } catch (_: Throwable) {}
                    } else if (expandProgress < 1.10f) {
                        openPhotoHapticFired = false
                    }
                    applyState()
                    return true
                }
                return false
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val wasExpanding = dragMode == DragMode.VERTICAL_EXPAND
                velocityTracker?.addMovement(event)
                velocityTracker?.computeCurrentVelocity(1000)
                val vy = velocityTracker?.getYVelocity(activePointerId) ?: 0f
                releaseVelocityTracker()
                activePointerId = MotionEvent.INVALID_POINTER_ID
                dragMode = DragMode.NONE
                didCancelChildren = false

                if (wasExpanding) {
                    if (isExpandedLocked && onOpenFullScreenPhoto != null && (expandProgress >= 1.12f || vy > 780f)) {
                        openPhotoHapticFired = false
                        snapExpandTo(1f)
                        onOpenFullScreenPhoto.invoke()
                        return true
                    }
                    openPhotoHapticFired = false
                    val target = if (isExpandedLocked) {
                        if (expandProgress < 0.84f || vy < -320f) 0f else 1f
                    } else {
                        if (expandProgress >= 0.34f || vy > 520f) 1f else 0f
                    }
                    snapExpandTo(target)
                    return true
                }
                if (isExpandedLocked && expandProgress < 0.99f) {
                    snapExpandTo(1f)
                }
                return false
            }
        }
        return false
    }

    private fun snapExpandTo(target: Float) {
        expandValueHolder.value = expandProgress
        expandSpring.animateToFinalPosition(target.coerceIn(0f, 1f))
    }

    private fun applyState() {
        if (!isAttached || isDisabled() || !geometryReady || baseCardWidth <= 0f) return

        val eRaw = expandProgress
        val e = eRaw.coerceIn(0f, 1f)
        if (e > 0.001f) {
            applyExpandState(eRaw, e)
        } else {
            applyCollapseState(collapseProgress.coerceIn(0f, 1f))
        }
    }

    private fun applyCollapseState(c: Float) {
        // Reset expand-only visuals
        avatarFrameLayout?.setExpandToSquareFraction(0f)
        coverViews.forEach {
            it.translationY = 0f
            it.alpha = 1f
        }
        sheetBackground?.translationY = 0f
        contentSection?.translationY = 0f
        headerStaticBlock.translationZ = baseHeaderTranslationZ
        nameView.translationZ = baseNameTranslationZ
        statusView.translationZ = baseStatusTranslationZ
        if (expandedCapsule.visibility != View.GONE) {
            expandedCapsule.setBlurAutoUpdate(false)
            expandedCapsule.alpha = 0f
            capsuleContent.alpha = 0f
            expandedCapsule.visibility = View.GONE
        }

        // Two-stage collapse:
        // Stage 1 (0.00..0.50): buttons/name gather in, avatar forms a round dark-frosted droplet dead-center.
        // Stage 2 (0.46..1.00): formed droplet launches straight upward and melts into the camera cutout.
        val formT = smoothStep((c / 0.50f).coerceIn(0f, 1f))
        val flyLinear = ((c - 0.46f) / 0.54f).coerceIn(0f, 1f)
        val flyT = flyLinear * flyLinear * (3f - 2f * flyLinear)

        // Exact horizontal center correction (compensates non-0.5 horizontalBias on photoCard!)
        val centerCorrectionX = (baseParentWidth * 0.5f) - baseCardCenterXInParent

        // 1. All 4 buttons individually fly straight into the forming droplet's exact (cx, cy) center!
        val holdCompensationY = currentScrollY * 0.42f * formT
        val dropletCenterX = baseCardCenterXInParent + centerCorrectionX * formT
        val dropletCenterY = baseCardCenterYInParent + holdCompensationY

        leftButtonsColumn.translationX = 0f
        leftButtonsColumn.translationY = 0f
        leftButtonsColumn.scaleX = 1f
        leftButtonsColumn.scaleY = 1f
        leftButtonsColumn.alpha = 1f
        leftButtonsColumn.isEnabled = c < 0.25f

        if (leftButtonsColumn is ViewGroup && leftButtonsColumn.childCount > 0) {
            var anyBtnVisible = false
            for (i in 0 until leftButtonsColumn.childCount) {
                val btnChild = leftButtonsColumn.getChildAt(i)
                val stagger = i * 0.028f
                val localT = smoothStep(((c - stagger) / 0.42f).coerceIn(0f, 1f))
                val btnCenterY = buttonNeutralCentersY.getOrNull(i) ?: baseCardCenterYInParent
                val dx = (dropletCenterX - baseLeftColCenterXInParent)
                val dy = (dropletCenterY - btnCenterY)
                val alpha = (1f - ((c - stagger) / 0.36f).coerceIn(0f, 1f))
                btnChild.translationX = dx * localT
                btnChild.translationY = dy * localT
                val s = lerp(1f, 0.30f, localT)
                btnChild.scaleX = s
                btnChild.scaleY = s
                btnChild.alpha = alpha
                btnChild.visibility = if (alpha <= 0.01f) View.INVISIBLE else View.VISIBLE
                if (alpha > 0.01f) anyBtnVisible = true
            }
            leftButtonsColumn.visibility = if (anyBtnVisible) View.VISIBLE else View.INVISIBLE
        } else {
            val btnAlpha = (1f - (c / 0.36f).coerceIn(0f, 1f))
            leftButtonsColumn.translationX = (dropletCenterX - baseLeftColCenterXInParent) * formT
            leftButtonsColumn.alpha = btnAlpha
            leftButtonsColumn.visibility = if (btnAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE
        }

        editCoverButton?.let { btn ->
            val editAlpha = (1f - (c / 0.34f).coerceIn(0f, 1f))
            btn.translationX = 0f
            btn.scaleX = 1f - 0.30f * formT
            btn.scaleY = 1f - 0.30f * formT
            btn.alpha = editAlpha
            btn.visibility = if (editAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE
            btn.isEnabled = c < 0.25f
        }

        // 2. Name & status glide precisely straight into the forming droplet center
        val nameCenterY = baseNameTopInParent + baseNameHeight * 0.5f
        val nameDeltaY = dropletCenterY - nameCenterY
        val nameAlpha = (1f - (c / 0.42f).coerceIn(0f, 1f))
        nameView.translationY = nameDeltaY * formT
        nameView.scaleX = lerp(1f, 0.42f, formT)
        nameView.scaleY = lerp(1f, 0.42f, formT)
        nameView.alpha = nameAlpha
        nameView.visibility = if (nameAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE

        val statusCenterY = baseStatusTopInParent + baseStatusHeight * 0.5f
        val statusDeltaY = dropletCenterY - statusCenterY
        val statusAlpha = (1f - (c / 0.38f).coerceIn(0f, 1f))
        statusView.translationY = statusDeltaY * formT
        statusView.scaleX = lerp(1f, 0.38f, formT)
        statusView.scaleY = lerp(1f, 0.38f, formT)
        statusView.alpha = statusAlpha
        statusView.visibility = if (statusAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE

        // 3. Stage 1 holds avatar gently while preserving ANY avatar frame shape & shrinking into droplet.
        //    Stage 2 shoots the formed droplet straight up dead-center into the camera cutout.
        val currentUnshiftedCenterY = baseCardCenterYInWindow - currentScrollY
        val dyToCutout = cutoutCenterYInWindow - currentUnshiftedCenterY
        val dropletY = lerp(holdCompensationY, dyToCutout, flyT)

        val stretch = sin(flyLinear * PI.toFloat()) * 0.065f
        val dropletScaleX = if (flyLinear <= 0f) {
            lerp(1f, 0.28f, formT)
        } else {
            lerp(0.28f, 0.12f, flyT)
        }
        val dropletScaleY = if (flyLinear <= 0f) {
            lerp(1f, 0.28f, formT)
        } else {
            lerp(0.28f, 0.14f, flyT) + stretch
        }

        photoCard.pivotX = baseCardWidth * 0.5f
        photoCard.pivotY = baseCardHeight * 0.5f
        photoCard.translationX = centerCorrectionX * formT
        photoCard.translationY = dropletY
        photoCard.scaleX = dropletScaleX
        photoCard.scaleY = dropletScaleY
        photoCard.alpha = (1f - ((c - 0.76f) / 0.24f).coerceIn(0f, 1f))
        photoCard.visibility = if (photoCard.alpha <= 0.01f) View.INVISIBLE else View.VISIBLE
        val strictlyDefault = c <= 0.005f && currentScrollY <= 1 && !isExpandedLocked && expandProgress <= 0.005f
        photoCard.isClickable = strictlyDefault
        photoCard.isLongClickable = strictlyDefault

        // Smooth shape-respecting transition: keep custom M3E frame shape at the start,
        // gradually round only once the avatar is already compact (0.34 -> 0.85)
        if (c > 0.34f) {
            val roundT = smoothStep(((c - 0.34f) / 0.51f).coerceIn(0f, 1f))
            applyRoundedOutline(baseCardWidth * 0.5f * roundT)
        } else {
            restorePhotoOutline()
        }
        if (c > 0.04f) {
            applyDropletBlur(c)
            dropletOverlay.alpha = lerp(formT * 0.50f, 0.96f, flyT)
        } else {
            clearPhotoRenderEffect()
            dropletOverlay.alpha = 0f
        }

        // 4. Bottom content smoothly rises to fill the empty space behind the hidden header elements
        val collapseFillPx = (baseCardHeight * 0.52f).coerceIn(84f * density, 132f * density)
        val contentLiftY = -collapseFillPx * smoothStep((c / 0.72f).coerceIn(0f, 1f))
        contentSection?.translationY = contentLiftY
        sheetBackground?.translationY = contentLiftY * 0.55f
    }

    private fun applyExpandState(eRaw: Float, e: Float) {
        val easedE = smoothStep(e)

        // Ensure normal visibility on expand
        photoCard.visibility = View.VISIBLE
        clearPhotoRenderEffect()
        dropletOverlay.alpha = 0f
        headerStaticBlock.translationZ = maxOf(baseHeaderTranslationZ, 24f * density)

        // 1. All 4 buttons slide calmly outward to the sides with subtle stagger
        val sideExitDist = (baseLeftColWidth.coerceAtLeast(92f * density) + 32f * density)
        val btnAlpha = (1f - e * 2.1f).coerceIn(0f, 1f)
        leftButtonsColumn.translationX = -sideExitDist * easedE
        leftButtonsColumn.translationY = 0f
        leftButtonsColumn.scaleX = 1f - 0.08f * easedE
        leftButtonsColumn.scaleY = 1f - 0.08f * easedE
        leftButtonsColumn.alpha = btnAlpha
        leftButtonsColumn.visibility = if (btnAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE
        leftButtonsColumn.isEnabled = e < 0.25f
        resetButtonChildren()

        editCoverButton?.let { btn ->
            val editAlpha = (1f - e * 2.2f).coerceIn(0f, 1f)
            btn.translationX = 64f * density * easedE
            btn.scaleX = 1f - 0.08f * easedE
            btn.scaleY = 1f - 0.08f * easedE
            btn.alpha = editAlpha
            btn.visibility = if (editAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE
            btn.isEnabled = e < 0.25f
        }

        // 2. Cover/banner glides smoothly upward; never pull lower content up in expand mode.
        val coverHideDist = 140f * density
        coverViews.forEach { cv ->
            cv.translationY = -coverHideDist * easedE
            cv.alpha = (1f - e * 1.5f).coerceIn(0f, 1f)
        }
        sheetBackground?.translationY = 0f

        // 3. Center expanded avatar horizontally with EQUAL 12dp side margins!
        val screenW = (nestedScrollView.width.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels).toFloat()
        val screenH = (nestedScrollView.height.takeIf { it > 0 } ?: context.resources.displayMetrics.heightPixels).toFloat()
        val sideMargin = 12f * density
        val maxExpandedSize = min(screenW - sideMargin * 2f, screenH * 0.44f)
        val targetScale = (maxExpandedSize / baseCardWidth).coerceAtLeast(1.0f)
        val rubber = (eRaw - 1f).coerceAtLeast(0f) * 0.16f
        val currentScale = lerp(1f, targetScale, easedE) + rubber

        val centerCorrectionX = (baseParentWidth * 0.5f) - baseCardCenterXInParent
        val desiredTopInWindow = topInsetPx + 14f * density
        val topLift = (desiredTopInWindow - baseCardTopInWindow)

        photoCard.pivotX = baseCardWidth * 0.5f
        photoCard.pivotY = 0f
        photoCard.translationX = centerCorrectionX * easedE
        photoCard.translationY = topLift * easedE
        photoCard.scaleX = currentScale
        photoCard.scaleY = currentScale
        photoCard.alpha = 1f
        // Disable avatar click/long-click whenever expanded so avatar actions only open from default state
        photoCard.isClickable = false
        photoCard.isLongClickable = false

        // Smoothly bloom any custom M3E avatar frame shape into the default rounded square (28dp)
        avatarFrameLayout?.setExpandToSquareFraction(easedE)
        applyRoundedOutline((28f * density) / currentScale)

        // Keep avatar counter crisp inside expanded gallery mode
        avatarCounter?.let { counter ->
            if (e > 0.35f) {
                counter.alpha = ((e - 0.35f) / 0.45f).coerceIn(0f, 1f)
                counter.translationY = 0f
            }
        }

        // Only push lower content down when the expanded avatar would actually overlap it
        // (e.g. PersonInformationActivity tabs bar right under the shorter 96dp header).
        val parentLeft = (photoCard.parent as? View)?.left?.toFloat() ?: 0f
        val parentTop = (photoCard.parent as? View)?.top?.toFloat() ?: 0f
        val expandedBottomInHeader = parentTop + photoCard.top + topLift * easedE + (baseCardHeight * currentScale)
        val expandedBottomInScroll = headerStaticBlock.top + expandedBottomInHeader
        val contentTopInScroll = contentSection?.top?.toFloat() ?: 0f
        contentSection?.translationY = if (contentTopInScroll > 0f) {
            (expandedBottomInScroll + 12f * density - contentTopInScroll).coerceAtLeast(0f)
        } else {
            0f
        }

        // 4. Visible smooth glide of Name & Status IN FRONT of the avatar straight INTO the frosted capsule!
        val capsuleHeight = cachedCapsuleHeight.takeIf { it > 0 }?.toFloat() ?: (58f * density)
        val capsuleTargetTopInHeader = expandedBottomInHeader - capsuleHeight - 14f * density
        val capsuleTargetCenterInParent = (capsuleTargetTopInHeader - parentTop) + capsuleHeight * 0.5f

        val textFrontZ = expandedCapsule.elevation + expandedCapsule.translationZ + 2f * density
        nameView.translationZ = maxOf(baseNameTranslationZ, textFrontZ - nameView.elevation)
        statusView.translationZ = maxOf(baseStatusTranslationZ, textFrontZ - statusView.elevation)

        val capsuleAlpha = smoothStep(((e - 0.16f) / 0.42f).coerceIn(0f, 1f))
        if (capsuleAlpha > 0.005f && cachedCapsuleWidth > 0 && cachedCapsuleHeight > 0) {
            if (expandedCapsule.visibility != View.VISIBLE) {
                syncCapsuleText()
                expandedCapsule.visibility = View.VISIBLE
                expandedCapsule.setBlurAutoUpdate(true)
            }
            if (expandedCapsule.width != cachedCapsuleWidth || expandedCapsule.height != cachedCapsuleHeight) {
                expandedCapsule.layout(0, 0, cachedCapsuleWidth, cachedCapsuleHeight)
            }
            val headerW = headerStaticBlock.width.takeIf { it > 0 }?.toFloat() ?: screenW
            val avatarCenterXInHeader = parentLeft + baseCardCenterXInParent + centerCorrectionX * easedE

            expandedCapsule.translationX = (avatarCenterXInHeader - cachedCapsuleWidth * 0.5f)
                .coerceIn(16f * density, (headerW - cachedCapsuleWidth - 16f * density).coerceAtLeast(16f * density))
            expandedCapsule.translationY = capsuleTargetTopInHeader
            val cScale = lerp(0.86f, 1f, capsuleAlpha)
            expandedCapsule.scaleX = cScale
            expandedCapsule.scaleY = cScale
            expandedCapsule.alpha = capsuleAlpha
            expandedCapsule.invalidate()
        } else {
            expandedCapsule.setBlurAutoUpdate(false)
            expandedCapsule.alpha = 0f
            capsuleContent.alpha = 0f
            expandedCapsule.visibility = View.GONE
        }

        val nameOffsetInCapsule = if (capsuleNameText.height > 0 && expandedCapsule.height > 0) {
            (capsuleContent.top + capsuleNameText.top + capsuleNameText.height * 0.5f) - capsuleHeight * 0.5f
        } else {
            -9f * density
        }
        val statusOffsetInCapsule = if (capsuleStatusText.visibility == View.VISIBLE && capsuleStatusText.height > 0 && expandedCapsule.height > 0) {
            (capsuleContent.top + capsuleStatusText.top + capsuleStatusText.height * 0.5f) - capsuleHeight * 0.5f
        } else {
            12f * density
        }

        val nameNeutralCenterY = baseNameTopInParent + baseNameHeight * 0.5f
        val statusNeutralCenterY = baseStatusTopInParent + baseStatusHeight * 0.5f
        val targetNameCenterY = capsuleTargetCenterInParent + nameOffsetInCapsule
        val targetStatusCenterY = capsuleTargetCenterInParent + statusOffsetInCapsule

        val moveT = smoothStep((e / 0.82f).coerceIn(0f, 1f))
        // Clean handoff once the real text has settled onto the frosted capsule (zero ghosting)
        val handoffT = smoothStep(((e - 0.56f) / 0.28f).coerceIn(0f, 1f))
        val textCrossfade = 1f - handoffT
        capsuleContent.alpha = handoffT

        nameView.translationY = (targetNameCenterY - nameNeutralCenterY) * moveT
        nameView.scaleX = lerp(1f, 0.71f, moveT)
        nameView.scaleY = lerp(1f, 0.71f, moveT)
        nameView.alpha = textCrossfade
        nameView.visibility = if (textCrossfade <= 0.01f) View.INVISIBLE else View.VISIBLE

        statusView.translationY = (targetStatusCenterY - statusNeutralCenterY) * moveT
        statusView.scaleX = lerp(1f, 0.86f, moveT)
        statusView.scaleY = lerp(1f, 0.86f, moveT)
        statusView.alpha = textCrossfade
        statusView.visibility = if (textCrossfade <= 0.01f) View.INVISIBLE else View.VISIBLE
    }

    private fun applyRoundedOutline(radiusPx: Float) {
        currentClipRadiusPx = radiusPx
        if (!isCustomOutlineActive) {
            photoCard.outlineProvider = dynamicOutlineProvider
            photoCard.clipToOutline = true
            isCustomOutlineActive = true
        }
        photoCard.invalidateOutline()
    }

    private fun restorePhotoOutline() {
        if (isCustomOutlineActive) {
            photoCard.outlineProvider = basePhotoOutlineProvider
            photoCard.clipToOutline = basePhotoClipToOutline
            isCustomOutlineActive = false
            photoCard.invalidateOutline()
        }
    }

    private fun applyDropletBlur(collapse: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val targetView = avatarBlurTarget ?: photoCard
        val radius = if (collapse <= 0.12f) {
            0f
        } else {
            smoothStep(((collapse - 0.12f) / 0.80f).coerceIn(0f, 1f)) * (14f * density)
        }
        if (abs(radius - lastAppliedBlurRadius) < 0.75f) return
        lastAppliedBlurRadius = radius
        if (radius <= 0.5f) {
            targetView.setRenderEffect(null)
        } else {
            targetView.setRenderEffect(
                RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
            )
        }
    }

    private fun clearPhotoRenderEffect() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lastAppliedBlurRadius != 0f) {
            avatarBlurTarget?.setRenderEffect(null)
            photoCard.setRenderEffect(null)
            lastAppliedBlurRadius = 0f
        }
    }

    private fun resetButtonChildren() {
        if (leftButtonsColumn is ViewGroup) {
            for (i in 0 until leftButtonsColumn.childCount) {
                leftButtonsColumn.getChildAt(i).apply {
                    translationX = 0f
                    translationY = 0f
                    scaleX = 1f
                    scaleY = 1f
                    alpha = 1f
                    visibility = View.VISIBLE
                }
            }
        }
    }

    private fun resetViews() {
        resetButtonChildren()
        leftButtonsColumn.apply {
            visibility = View.VISIBLE
            translationX = 0f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
            isEnabled = true
            elevation = baseLeftColElevation
            translationZ = baseLeftColTranslationZ
        }
        editCoverButton?.apply {
            visibility = View.VISIBLE
            translationX = 0f
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
            isEnabled = true
        }
        nameView.apply {
            visibility = View.VISIBLE
            translationY = 0f
            translationZ = baseNameTranslationZ
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
        statusView.apply {
            visibility = View.VISIBLE
            translationY = 0f
            translationZ = baseStatusTranslationZ
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
        photoCard.apply {
            visibility = View.VISIBLE
            pivotX = width * 0.5f
            pivotY = height * 0.5f
            translationX = 0f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
            isClickable = true
            isLongClickable = true
            translationZ = basePhotoCardTranslationZ
        }
        avatarFrameLayout?.setExpandToSquareFraction(0f)
        coverViews.forEach {
            it.translationY = 0f
            it.alpha = 1f
        }
        sheetBackground?.translationY = 0f
        contentSection?.translationY = 0f
        headerStaticBlock.translationZ = baseHeaderTranslationZ
        dropletOverlay.alpha = 0f
        expandedCapsule.setBlurAutoUpdate(false)
        expandedCapsule.alpha = 0f
        capsuleContent.alpha = 0f
        expandedCapsule.visibility = View.GONE
    }

    private fun findFirstTextView(group: ViewGroup): TextView? {
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child is TextView) return child
            if (child is ViewGroup) {
                findFirstTextView(child)?.let { return it }
            }
        }
        return null
    }

    private fun resetVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = VelocityTracker.obtain()
    }

    private fun releaseVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smoothStep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
}
