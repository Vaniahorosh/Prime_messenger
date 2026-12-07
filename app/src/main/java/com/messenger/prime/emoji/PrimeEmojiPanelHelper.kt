package com.messenger.prime.emoji

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.messenger.prime.PrimeNotification
import com.messenger.prime.R
import com.messenger.prime.setBlurAutoUpdateSafe

internal data class EmojiPanelBounds(
    val minHeightPx: Int,
    val maxHeightPx: Int
)

internal data class EmojiPanelDragResult(
    val targetPanelHeightPx: Int,
    val isCollapsing: Boolean,
    val collapseProgress: Float,
    val isAtBottomCloseZone: Boolean
)

internal object EmojiPanelResizeMath {
    const val DEFAULT_MAX_HEIGHT_RATIO = 0.65f
    const val DEFAULT_MIN_DP = 180f
    const val HARD_FLOOR_DP = 120f
    const val HEADER_CLEARANCE_DP = 12f
    const val BOTTOM_CLOSE_TOLERANCE_DP = 16f
    const val MIN_COLLAPSE_TRAVEL_DP = 24f

    fun computePanelHeightBounds(
        rootHeightPx: Int,
        topBoundaryPx: Int,
        bottomMarginPx: Int,
        otherBottomHeightPx: Int,
        density: Float,
        maxHeightRatio: Float = DEFAULT_MAX_HEIGHT_RATIO,
        defaultMinDp: Float = DEFAULT_MIN_DP,
        hardFloorDp: Float = HARD_FLOOR_DP
    ): EmojiPanelBounds {
        val safeDensity = density.coerceAtLeast(0.5f)
        val hardFloorPx = (hardFloorDp * safeDensity).toInt().coerceAtLeast(1)
        val geometryMaxPx = rootHeightPx - bottomMarginPx - otherBottomHeightPx - topBoundaryPx
        val ratioMaxPx = (rootHeightPx * maxHeightRatio).toInt()
        val maxHeightPx = minOf(geometryMaxPx, ratioMaxPx).coerceAtLeast(hardFloorPx)
        val desiredMinPx = (defaultMinDp * safeDensity).toInt().coerceAtLeast(1)
        val minHeightPx = minOf(desiredMinPx, maxHeightPx)
        return EmojiPanelBounds(minHeightPx = minHeightPx, maxHeightPx = maxHeightPx)
    }

    fun evaluateDragMove(
        rawY: Float,
        dragStartRawY: Float,
        dragStartHeightPx: Int,
        bounds: EmojiPanelBounds,
        bottomCloseThresholdRawY: Float,
        density: Float
    ): EmojiPanelDragResult {
        val safeDensity = density.coerceAtLeast(0.5f)
        val minH = bounds.minHeightPx
        val maxH = bounds.maxHeightPx.coerceAtLeast(minH)
        val requestedHeight = dragStartHeightPx - (rawY - dragStartRawY)

        if (requestedHeight >= minH.toFloat()) {
            val clampedH = requestedHeight.coerceIn(minH.toFloat(), maxH.toFloat()).toInt()
            return EmojiPanelDragResult(
                targetPanelHeightPx = clampedH,
                isCollapsing = false,
                collapseProgress = 0f,
                isAtBottomCloseZone = false
            )
        }

        val minHHandleRawY = dragStartRawY + (dragStartHeightPx - minH)
        val minTravelPx = MIN_COLLAPSE_TRAVEL_DP * safeDensity
        val effectiveCloseThreshold = maxOf(bottomCloseThresholdRawY, minHHandleRawY + minTravelPx)
        val travelToBottom = (effectiveCloseThreshold - minHHandleRawY).coerceAtLeast(minTravelPx)
        val collapseProgress = ((rawY - minHHandleRawY) / travelToBottom).coerceIn(0f, 1f)
        val isAtBottom = rawY >= effectiveCloseThreshold

        return EmojiPanelDragResult(
            targetPanelHeightPx = minH,
            isCollapsing = true,
            collapseProgress = collapseProgress,
            isAtBottomCloseZone = isAtBottom
        )
    }
}

class PrimeEmojiPanelHelper @JvmOverloads constructor(
    private val activity: ComponentActivity,
    private val panelContainer: View,
    private val composeView: ComposeView,
    private val btnEmojiToggle: ImageButton,
    private val etMessage: EditText,
    private val onSendSticker: (filePath: String, packId: String, packName: String) -> Unit,
    private val onPickStickerImage: (packId: String) -> Unit,
    private val onSendGif: ((gifItem: com.messenger.prime.PrimeGifHelper.GifItem) -> Unit)? = null,
    private val onPickGifFromGallery: (() -> Unit)? = null
) {
    interface PanelAnimationHost {
        fun isAnimationsDisabled(): Boolean
        fun getSystemBarsBottomInset(): Int
        fun getBottomMarginPx(): Int
        fun setBottomMarginPx(marginPx: Int)
        fun onPanelOpenAnimationStart(deltaPx: Int)
        fun onPanelOpenAnimationProgress(deltaPx: Int, progress: Float)
        fun onPanelOpenAnimationEnd()
        fun onPanelCloseAnimationStart(panelSpacePx: Int)
        fun onPanelCloseAnimationProgress(panelSpacePx: Int, progress: Float)
        fun onPanelCloseAnimationEnd()
        fun onPanelCloseAnimationCancelled()
        fun onPanelResized(newPanelHeightPx: Int, isFinished: Boolean)
        fun onHandoffToKeyboardCompleted(currentImeBottom: Int, removedPanelSpacePx: Int)
    }

    var animationHost: PanelAnimationHost? = null

    var isPanelOpen: Boolean = false
        private set

    var onPanelStateChanged: ((isOpen: Boolean) -> Unit)? = null

    private var isConnectionAvailable: Boolean = false
    private var isNetworkConnected: Boolean = true

    val isAvailable: Boolean
        get() = isConnectionAvailable && isNetworkConnected

    private val imm: InputMethodManager =
        activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    private val connectivityManager: ConnectivityManager =
        activity.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private val interpolator = androidx.core.view.animation.PathInterpolatorCompat.create(0.05f, 0.7f, 0.1f, 1.0f)
    private var currentAnimator: ValueAnimator? = null
    private var preDrawCleanup: (() -> Unit)? = null

    private val defaultHeightPx: Int by lazy {
        (320 * activity.resources.displayMetrics.density).toInt()
    }

    var currentPanelHeightPx: Int = 0
        private set
    private var exactPanelHeightPx: Float = 0f

    var lastImeHeightPx: Int = 0
        private set
    var isImeVisible: Boolean = false
        private set

    var isHandoffToKeyboardPending: Boolean = false
        private set

    private var isClosingWithoutKeyboard: Boolean = false
    private var isPredictiveBackStarted: Boolean = false
    private var predictiveBackProgress: Float = 0f

    private var isResizeDragging: Boolean = false
    private var preDragPanelHeightPx: Int = 0
    private var dragStartRawY: Float = 0f
    private var dragStartHeightPx: Int = 0
    private var dragBounds: EmojiPanelBounds? = null
    private var dragBottomCloseThresholdRawY: Float = 0f
    private var isInteractiveCollapsing: Boolean = false
    private var interactiveCollapsePanelSpacePx: Int = 0
    private var interactiveCollapseProgress: Float = 0f
    private var isFingerAtBottomCloseZone: Boolean = false
    private var hasTriggeredBottomHaptic: Boolean = false

    fun isBackInterceptable(): Boolean {
        return isPanelOpen || isHandoffToKeyboardPending
    }

    private val handoffTimeoutRunnable = Runnable {
        if (isHandoffToKeyboardPending) {
            val liveIme = getLiveImeBottomPx()
            if (liveIme > 0) {
                completeHandoffToKeyboard(liveIme)
                return@Runnable
            }
            isHandoffToKeyboardPending = false
            // IME did not appear (e.g. hardware keyboard) — close cleanly
            if (panelContainer.visibility == View.VISIBLE) {
                startSmoothCloseWithoutKeyboard()
            } else {
                onPanelStateChanged?.invoke(false)
            }
        }
    }

    private var isComposeInitialized: Boolean = false

    init {
        currentPanelHeightPx = EmojiStickerSettings.getPanelHeightPx(activity, defaultHeightPx)
        exactPanelHeightPx = currentPanelHeightPx.toFloat()
        setupToggleButton()
        setupMessageInput()
        setupNetworkMonitoring()
        updateToggleState(isAvailable)
    }

    private fun ensureComposeViewSetup() {
        if (isComposeInitialized) return
        isComposeInitialized = true
        setupComposeView()
    }

    fun getPanelTopMarginPx(): Int {
        return (panelContainer.layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin ?: 0
    }

    /**
     * Height currently occupied by the emoji panel (including its top margin) inside bottomContainer.
     * Returns 0 while closing without keyboard, during interactive bottom collapse, or during predictive back
     * so message list padding transitions cleanly.
     */
    fun getOccupyingHeightWithMargin(): Int {
        if ((isPanelOpen || isHandoffToKeyboardPending) && !isClosingWithoutKeyboard && !isPredictiveBackStarted && !isInteractiveCollapsing && panelContainer.visibility == View.VISIBLE) {
            val lpH = panelContainer.layoutParams?.height ?: 0
            val h = when {
                panelContainer.height > 0 -> panelContainer.height
                lpH > 0 -> lpH
                currentPanelHeightPx > 0 -> currentPanelHeightPx
                else -> defaultHeightPx
            }
            return h + getPanelTopMarginPx()
        }
        return 0
    }

    internal fun getPanelHeightBounds(): EmojiPanelBounds {
        val density = activity.resources.displayMetrics.density
        val bottomContainer = panelContainer.parent as? View
        val rootView = bottomContainer?.parent as? View
        val rootHeight = rootView?.height?.takeIf { it > 0 }
            ?: activity.resources.displayMetrics.heightPixels

        val rootInsets = ViewCompat.getRootWindowInsets(panelContainer)
        val statusTop = rootInsets?.getInsets(WindowInsetsCompat.Type.statusBars())?.top ?: 0
        val headerView = rootView?.findViewById<View>(R.id.layoutHeader)
        val bannersView = rootView?.findViewById<View>(R.id.layoutTopBannersStack)

        var topObstacleBottom = if (headerView != null && headerView.bottom > 0) {
            headerView.bottom
        } else {
            statusTop + (60f * density).toInt()
        }
        if (bannersView != null && bannersView.visibility == View.VISIBLE && bannersView.bottom > 0) {
            topObstacleBottom = maxOf(topObstacleBottom, bannersView.bottom)
        }
        val topBoundary = topObstacleBottom + (EmojiPanelResizeMath.HEADER_CLEARANCE_DP * density).toInt()

        val bottomMargin = (bottomContainer?.layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin
            ?: (animationHost?.getSystemBarsBottomInset() ?: 0)
        val otherBottomHeight = computeOtherBottomContainerHeightPx(bottomContainer, density)

        return EmojiPanelResizeMath.computePanelHeightBounds(
            rootHeightPx = rootHeight,
            topBoundaryPx = topBoundary,
            bottomMarginPx = bottomMargin,
            otherBottomHeightPx = otherBottomHeight,
            density = density
        )
    }

    private fun computeOtherBottomContainerHeightPx(bottomContainer: View?, density: Float): Int {
        val topMargin = getPanelTopMarginPx()
        if (bottomContainer !is ViewGroup) {
            return (56f * density).toInt() + topMargin
        }
        if (panelContainer.visibility == View.VISIBLE && panelContainer.height > 0 && bottomContainer.height > 0) {
            return (bottomContainer.height - panelContainer.height).coerceAtLeast(topMargin)
        }
        var sum = 0
        for (i in 0 until bottomContainer.childCount) {
            val child = bottomContainer.getChildAt(i)
            if (child === panelContainer || child.visibility != View.VISIBLE) continue
            val h = child.height.takeIf { it > 0 } ?: child.measuredHeight
            val lp = child.layoutParams as? ViewGroup.MarginLayoutParams
            val vMargins = (lp?.topMargin ?: 0) + (lp?.bottomMargin ?: 0)
            if (h > 0) {
                sum += h + vMargins
            }
        }
        if (sum <= 0) {
            sum = (56f * density).toInt()
        }
        return sum + topMargin
    }

    fun clampOpenPanelToBounds() {
        if (!isPanelOpen || isClosingWithoutKeyboard || isInteractiveCollapsing || isResizeDragging) return
        val bounds = getPanelHeightBounds()
        val currentH = currentPanelHeightPx.takeIf { it > 0 } ?: panelContainer.height
        if (currentH <= 0) return
        val clampedH = currentH.coerceIn(bounds.minHeightPx, bounds.maxHeightPx)
        if (clampedH != currentH) {
            applyResizedPanelHeight(clampedH, isFinished = true)
        }
    }

    fun onImeInsetsChanged(imeHeight: Int) {
        isImeVisible = imeHeight > 0
        if (imeHeight > 0) {
            lastImeHeightPx = imeHeight
            val sbBottom = animationHost?.getSystemBarsBottomInset() ?: 0
            val targetH = imeHeight - sbBottom
            if (targetH > 100) {
                val bounds = getPanelHeightBounds()
                val clampedH = targetH.coerceIn(bounds.minHeightPx, bounds.maxHeightPx)
                currentPanelHeightPx = clampedH
                exactPanelHeightPx = clampedH.toFloat()
                EmojiStickerSettings.setPanelHeightPx(activity, clampedH)
            }
        }
    }

    /**
     * Called when IME finishes opening (or immediately if no WindowInsetsAnimation ran)
     * during an emoji-panel -> keyboard handoff.
     */
    fun completeHandoffToKeyboard(currentImeBottom: Int) {
        if (!isHandoffToKeyboardPending) return
        panelContainer.removeCallbacks(handoffTimeoutRunnable)
        isHandoffToKeyboardPending = false
        isPanelOpen = false
        isClosingWithoutKeyboard = false
        resetInteractiveDragState()
        onPanelStateChanged?.invoke(false)
        cancelActiveAnimator()
        btnEmojiToggle.setImageResource(R.drawable.ic_emoji)

        val removedSpace = ((panelContainer.height.takeIf { it > 0 }
            ?: panelContainer.layoutParams?.height?.takeIf { it > 0 }
            ?: currentPanelHeightPx) + getPanelTopMarginPx())

        panelContainer.visibility = View.GONE
        panelContainer.alpha = 1f
        panelContainer.translationY = 0f
        setBlurAutoUpdateSafe(panelContainer, false)

        val lp = panelContainer.layoutParams
        if (lp != null) {
            lp.height = if (currentPanelHeightPx > 0) currentPanelHeightPx else defaultHeightPx
            panelContainer.layoutParams = lp
        }

        animationHost?.onHandoffToKeyboardCompleted(currentImeBottom, removedSpace)
    }

    private fun cancelActiveAnimator() {
        preDrawCleanup?.invoke()
        preDrawCleanup = null
        currentAnimator?.cancel()
        currentAnimator = null
    }

    fun deleteLastChar() {
        val selectionStart = etMessage.selectionStart
        val selectionEnd = etMessage.selectionEnd
        if (selectionStart != selectionEnd) {
            val min = minOf(selectionStart, selectionEnd)
            val max = maxOf(selectionStart, selectionEnd)
            etMessage.text?.delete(min, max)
        } else if (selectionStart > 0) {
            val text = etMessage.text ?: return
            val count = if (selectionStart >= 2 && Character.isSurrogatePair(text[selectionStart - 2], text[selectionStart - 1])) {
                2
            } else {
                1
            }
            text.delete(selectionStart - count, selectionStart)
        }
    }

    private fun setupComposeView() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            PrimeEmojiStickerPanel(
                onEmojiSelected = { emoji ->
                    insertEmojiAtCursor(emoji)
                },
                onStickerSelected = { stickerPath, packId, packName ->
                    onSendSticker(stickerPath, packId, packName)
                },
                onAddStickerRequested = { packId ->
                    onPickStickerImage(packId)
                },
                onGifSelected = { gifItem ->
                    onSendGif?.invoke(gifItem)
                },
                onPickGifFromGallery = {
                    onPickGifFromGallery?.invoke()
                },
                onCloseRequested = {
                    closePanel()
                },
                onResizeDragStart = { rawY ->
                    onResizeDragStart(rawY)
                },
                onResizeDragMove = { rawY ->
                    onResizeDragMove(rawY)
                },
                onResizeDragEnd = {
                    onResizeDragEnd()
                },
                onDeleteBackwardRequested = {
                    deleteLastChar()
                }
            )
        }
    }

    fun setConnectionAvailable(available: Boolean) {
        isConnectionAvailable = available
        activity.runOnUiThread {
            updateToggleState(isAvailable)
            if (!isAvailable && isPanelOpen) {
                closePanel(false)
            }
        }
    }

    fun onResizeDragStart(rawY: Float) {
        if (!isPanelOpen || isClosingWithoutKeyboard || isHandoffToKeyboardPending) return
        cancelActiveAnimator()
        isPredictiveBackStarted = false
        predictiveBackProgress = 0f

        val density = activity.resources.displayMetrics.density
        val bounds = getPanelHeightBounds()
        val liveH = (panelContainer.height.takeIf { it > 0 }
            ?: currentPanelHeightPx.takeIf { it > 0 }
            ?: defaultHeightPx).coerceIn(bounds.minHeightPx, bounds.maxHeightPx)

        isResizeDragging = true
        preDragPanelHeightPx = liveH
        dragStartRawY = rawY
        dragStartHeightPx = liveH
        dragBounds = bounds

        val panelLoc = IntArray(2)
        panelContainer.getLocationOnScreen(panelLoc)
        val visualPanelH = panelContainer.height.takeIf { it > 0 } ?: liveH
        val panelBottomScreenY = (panelLoc[1] + visualPanelH).toFloat()
        dragBottomCloseThresholdRawY = panelBottomScreenY - (EmojiPanelResizeMath.BOTTOM_CLOSE_TOLERANCE_DP * density)

        isInteractiveCollapsing = false
        interactiveCollapsePanelSpacePx = 0
        interactiveCollapseProgress = 0f
        isFingerAtBottomCloseZone = false
        hasTriggeredBottomHaptic = false
    }

    fun onResizeDragMove(rawY: Float) {
        if (!isResizeDragging || !isPanelOpen || isClosingWithoutKeyboard) return
        val bounds = dragBounds ?: getPanelHeightBounds().also { dragBounds = it }
        val density = activity.resources.displayMetrics.density
        val result = EmojiPanelResizeMath.evaluateDragMove(
            rawY = rawY,
            dragStartRawY = dragStartRawY,
            dragStartHeightPx = dragStartHeightPx,
            bounds = bounds,
            bottomCloseThresholdRawY = dragBottomCloseThresholdRawY,
            density = density
        )

        if (!result.isCollapsing) {
            if (isInteractiveCollapsing) {
                exitInteractiveCollapseToResize()
            }
            isFingerAtBottomCloseZone = false
            applyResizedPanelHeight(result.targetPanelHeightPx, isFinished = false)
            return
        }

        if (currentPanelHeightPx != result.targetPanelHeightPx || panelContainer.layoutParams?.height != result.targetPanelHeightPx) {
            applyResizedPanelHeight(result.targetPanelHeightPx, isFinished = false)
            if (panelContainer.height > result.targetPanelHeightPx && !result.isAtBottomCloseZone) {
                return
            }
        }

        val host = animationHost
        if (!isInteractiveCollapsing) {
            isInteractiveCollapsing = true
            val actualPanelH = panelContainer.height.takeIf { it > 0 } ?: result.targetPanelHeightPx
            interactiveCollapsePanelSpacePx = actualPanelH + getPanelTopMarginPx()
            interactiveCollapseProgress = 0f
            host?.onPanelCloseAnimationStart(interactiveCollapsePanelSpacePx)
        }

        interactiveCollapseProgress = result.collapseProgress
        host?.onPanelCloseAnimationProgress(interactiveCollapsePanelSpacePx, result.collapseProgress)

        if (result.isAtBottomCloseZone && !isFingerAtBottomCloseZone) {
            isFingerAtBottomCloseZone = true
            if (!hasTriggeredBottomHaptic && EmojiStickerSettings.isHapticEnabled(activity)) {
                hasTriggeredBottomHaptic = true
                panelContainer.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        } else if (!result.isAtBottomCloseZone && isFingerAtBottomCloseZone) {
            isFingerAtBottomCloseZone = false
        }
    }

    fun onResizeDragEnd() {
        if (!isResizeDragging) return
        isResizeDragging = false

        if (!isInteractiveCollapsing) {
            val finalH = currentPanelHeightPx
            if (finalH > 0) {
                EmojiStickerSettings.setPanelHeightPx(activity, finalH)
                animationHost?.onPanelResized(finalH, true)
            }
            return
        }

        if (isFingerAtBottomCloseZone) {
            val restoredPrefH = preDragPanelHeightPx.takeIf { it > 0 } ?: currentPanelHeightPx
            currentPanelHeightPx = restoredPrefH
            exactPanelHeightPx = restoredPrefH.toFloat()
            completeInteractiveBottomClose()
        } else {
            val minH = (dragBounds?.minHeightPx ?: currentPanelHeightPx).coerceAtLeast(1)
            currentPanelHeightPx = minH
            exactPanelHeightPx = minH.toFloat()
            EmojiStickerSettings.setPanelHeightPx(activity, minH)
            animateCancelInteractiveCollapse()
        }
    }

    private fun applyResizedPanelHeight(newHeightPx: Int, isFinished: Boolean) {
        exactPanelHeightPx = newHeightPx.toFloat()
        val lp = panelContainer.layoutParams
        val changed = newHeightPx != currentPanelHeightPx || (lp != null && lp.height != newHeightPx)
        if (changed) {
            currentPanelHeightPx = newHeightPx
            if (lp != null) {
                lp.height = newHeightPx
                panelContainer.layoutParams = lp
            }
            animationHost?.onPanelResized(newHeightPx, isFinished)
        } else if (isFinished) {
            animationHost?.onPanelResized(newHeightPx, true)
        }
    }

    private fun exitInteractiveCollapseToResize() {
        cancelActiveAnimator()
        isInteractiveCollapsing = false
        interactiveCollapseProgress = 0f
        interactiveCollapsePanelSpacePx = 0
        isFingerAtBottomCloseZone = false
        animationHost?.onPanelCloseAnimationCancelled()
    }

    private fun resetInteractiveDragState() {
        isResizeDragging = false
        isInteractiveCollapsing = false
        interactiveCollapseProgress = 0f
        interactiveCollapsePanelSpacePx = 0
        isFingerAtBottomCloseZone = false
        hasTriggeredBottomHaptic = false
        dragBounds = null
    }

    private fun completeInteractiveBottomClose() {
        panelContainer.removeCallbacks(handoffTimeoutRunnable)
        cancelActiveAnimator()

        isPanelOpen = false
        isHandoffToKeyboardPending = false
        isPredictiveBackStarted = false
        predictiveBackProgress = 0f
        onPanelStateChanged?.invoke(false)
        btnEmojiToggle.setImageResource(R.drawable.ic_emoji)

        val host = animationHost
        val startProgress = interactiveCollapseProgress.coerceIn(0f, 1f)
        val panelSpace = interactiveCollapsePanelSpacePx

        if (host == null || host.isAnimationsDisabled() || startProgress >= 0.99f || panelSpace <= 0) {
            finishCloseWithoutKeyboard()
            return
        }

        isClosingWithoutKeyboard = true
        isInteractiveCollapsing = false
        val anim = ValueAnimator.ofFloat(startProgress, 1f).apply {
            duration = (140L * (1f - startProgress)).toLong().coerceAtLeast(70L)
            interpolator = FastOutSlowInInterpolator()
            var cancelled = false
            addUpdateListener { va ->
                val p = (va.animatedValue as Float).coerceIn(0f, 1f)
                interactiveCollapseProgress = p
                host.onPanelCloseAnimationProgress(panelSpace, p)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) {
                        currentAnimator = null
                        finishCloseWithoutKeyboard()
                    }
                }
            })
        }
        currentAnimator = anim
        anim.start()
    }

    private fun animateCancelInteractiveCollapse() {
        val host = animationHost
        val startProgress = interactiveCollapseProgress.coerceIn(0f, 1f)
        val panelSpace = interactiveCollapsePanelSpacePx

        cancelActiveAnimator()
        if (host == null || host.isAnimationsDisabled() || startProgress <= 0.001f || panelSpace <= 0) {
            resetInteractiveDragState()
            host?.onPanelCloseAnimationCancelled()
            return
        }

        val anim = ValueAnimator.ofFloat(startProgress, 0f).apply {
            duration = (190L * startProgress).toLong().coerceAtLeast(90L)
            interpolator = FastOutSlowInInterpolator()
            var cancelled = false
            addUpdateListener { va ->
                val p = (va.animatedValue as Float).coerceIn(0f, 1f)
                interactiveCollapseProgress = p
                host.onPanelCloseAnimationProgress(panelSpace, p)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) {
                        currentAnimator = null
                        resetInteractiveDragState()
                        host.onPanelCloseAnimationCancelled()
                    }
                }
            })
        }
        currentAnimator = anim
        anim.start()
    }

    private fun setupToggleButton() {
        btnEmojiToggle.setOnClickListener {
            if (!isAvailable) {
                PrimeNotification.show(activity, "Эмодзи и стикеры недоступны без подключения к собеседнику")
                return@setOnClickListener
            }
            togglePanel()
        }
    }

    private fun setupMessageInput() {
        etMessage.setOnClickListener {
            if (isPanelOpen) {
                closePanel(showKeyboard = true)
            }
        }
        etMessage.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus && isPanelOpen) {
                closePanel(showKeyboard = true)
            }
        }
    }

    private fun setupNetworkMonitoring() {
        val currentNet = connectivityManager.activeNetwork
        val caps = connectivityManager.getNetworkCapabilities(currentNet)
        isNetworkConnected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                activity.runOnUiThread {
                    isNetworkConnected = true
                    updateToggleState(isAvailable)
                }
            }

            override fun onLost(network: Network) {
                activity.runOnUiThread {
                    isNetworkConnected = false
                    updateToggleState(false)
                    if (isPanelOpen) {
                        closePanel()
                    }
                }
            }
        }

        try {
            connectivityManager.registerNetworkCallback(request, networkCallback!!)
        } catch (_: Exception) {}
    }

    private fun updateToggleState(available: Boolean) {
        btnEmojiToggle.isEnabled = available
        btnEmojiToggle.isClickable = true
        btnEmojiToggle.animate()
            .alpha(if (available) 1.0f else 0.38f)
            .setDuration(160)
            .start()
    }

    fun togglePanel() {
        if (isPanelOpen) {
            closePanel(showKeyboard = true)
        } else {
            openPanel()
        }
    }

    private fun getLiveImeBottomPx(): Int {
        val rootInsets = ViewCompat.getRootWindowInsets(panelContainer)
        if (rootInsets != null) {
            return rootInsets.getInsets(WindowInsetsCompat.Type.ime()).bottom
        }
        return if (isImeVisible) lastImeHeightPx else 0
    }

    fun openPanel() {
        if (!isAvailable) {
            PrimeNotification.show(activity, "Эмодзи и стикеры недоступны без подключения к собеседнику")
            return
        }
        ensureComposeViewSetup()

        panelContainer.removeCallbacks(handoffTimeoutRunnable)
        cancelActiveAnimator()
        isHandoffToKeyboardPending = false
        isClosingWithoutKeyboard = false
        isPredictiveBackStarted = false
        predictiveBackProgress = 0f
        resetInteractiveDragState()

        val bounds = getPanelHeightBounds()
        val liveImeBottom = getLiveImeBottomPx()
        val wasKeyboardOpen = liveImeBottom > 0 || isImeVisible
        val effectiveIme = if (liveImeBottom > 0) liveImeBottom else lastImeHeightPx

        val targetHeight = (if (currentPanelHeightPx > 0) currentPanelHeightPx else (if (effectiveIme > 0) effectiveIme else defaultHeightPx))
            .coerceIn(bounds.minHeightPx, bounds.maxHeightPx)
        currentPanelHeightPx = targetHeight
        exactPanelHeightPx = targetHeight.toFloat()

        val panelTopMargin = getPanelTopMarginPx()
        val targetPanelSpace = targetHeight + panelTopMargin

        isPanelOpen = true
        onPanelStateChanged?.invoke(true)
        btnEmojiToggle.setImageResource(R.drawable.ic_keyboard)

        if (wasKeyboardOpen && effectiveIme > 0) {
            val host = animationHost
            val sbBottom = host?.getSystemBarsBottomInset() ?: 0
            val preTotalBottom = effectiveIme.coerceAtLeast(host?.getBottomMarginPx() ?: sbBottom)

            val lp = panelContainer.layoutParams
            if (lp != null) {
                lp.height = targetHeight
                panelContainer.layoutParams = lp
            }
            panelContainer.visibility = View.VISIBLE
            panelContainer.alpha = 1.0f
            panelContainer.translationY = 0f
            setBlurAutoUpdateSafe(panelContainer, true)

            // Adjust bottomMargin immediately so IME + panel NEVER double-stack
            val initialBottomMargin = maxOf(sbBottom, effectiveIme - targetPanelSpace)
            host?.setBottomMarginPx(initialBottomMargin)

            val postTotalBottom = initialBottomMargin + targetPanelSpace
            val extraDelta = postTotalBottom - preTotalBottom

            if (extraDelta > 2 && host != null && !host.isAnimationsDisabled()) {
                host.onPanelOpenAnimationStart(extraDelta)
                val observer = panelContainer.doOnPreDraw {
                    preDrawCleanup = null
                    host.onPanelOpenAnimationProgress(extraDelta, 0f)
                    val anim = ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = 175
                        interpolator = this@PrimeEmojiPanelHelper.interpolator
                        var cancelled = false
                        addUpdateListener { va ->
                            host.onPanelOpenAnimationProgress(extraDelta, va.animatedFraction)
                        }
                        addListener(object : AnimatorListenerAdapter() {
                            override fun onAnimationCancel(animation: Animator) {
                                cancelled = true
                            }

                            override fun onAnimationEnd(animation: Animator) {
                                if (!cancelled) {
                                    currentAnimator = null
                                    host.onPanelOpenAnimationEnd()
                                }
                            }
                        })
                    }
                    currentAnimator = anim
                    anim.start()
                }
                preDrawCleanup = { observer.removeListener() }
            }

            imm.hideSoftInputFromWindow(etMessage.windowToken, 0)
            etMessage.clearFocus()
        } else {
            // Smooth open from closed state (pure GPU translationY + message list sync)
            imm.hideSoftInputFromWindow(etMessage.windowToken, 0)
            etMessage.clearFocus()

            val startPanelSpace = if (panelContainer.visibility == View.VISIBLE) {
                (panelContainer.height.takeIf { it > 0 } ?: targetHeight) + panelTopMargin
            } else {
                0
            }
            val delta = (targetPanelSpace - startPanelSpace).coerceAtLeast(0)
            val host = animationHost

            if (delta > 0 && host != null && !host.isAnimationsDisabled()) {
                host.onPanelOpenAnimationStart(delta)
            }

            val lp = panelContainer.layoutParams
            if (lp != null) {
                lp.height = targetHeight
                panelContainer.layoutParams = lp
            }
            panelContainer.visibility = View.VISIBLE
            setBlurAutoUpdateSafe(panelContainer, true)

            if (delta > 0 && host != null && !host.isAnimationsDisabled()) {
                val observer = panelContainer.doOnPreDraw {
                    preDrawCleanup = null
                    panelContainer.translationY = 0f

                    host.onPanelOpenAnimationProgress(delta, 0f)
                    val anim = ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = 200
                        interpolator = FastOutSlowInInterpolator()
                        var cancelled = false
                        addUpdateListener { va ->
                            val p = va.animatedFraction
                            host.onPanelOpenAnimationProgress(delta, p)
                        }
                        addListener(object : AnimatorListenerAdapter() {
                            override fun onAnimationCancel(animation: Animator) {
                                cancelled = true
                            }

                            override fun onAnimationEnd(animation: Animator) {
                                if (!cancelled) {
                                    currentAnimator = null
                                    panelContainer.translationY = 0f
                                    host.onPanelOpenAnimationEnd()
                                }
                            }
                        })
                    }
                    currentAnimator = anim
                    anim.start()
                }
                preDrawCleanup = { observer.removeListener() }
            } else {
                panelContainer.translationY = 0f
                host?.onPanelOpenAnimationEnd()
            }
        }
    }

    fun closePanel(showKeyboard: Boolean = false) {
        if (!isPanelOpen && !isHandoffToKeyboardPending && panelContainer.visibility == View.GONE && !isClosingWithoutKeyboard) return

        panelContainer.removeCallbacks(handoffTimeoutRunnable)
        cancelActiveAnimator()

        isPanelOpen = false
        onPanelStateChanged?.invoke(false)
        btnEmojiToggle.setImageResource(R.drawable.ic_emoji)

        if (showKeyboard) {
            if (isInteractiveCollapsing) {
                resetInteractiveDragState()
                animationHost?.onPanelCloseAnimationCancelled()
            } else {
                resetInteractiveDragState()
            }
            isClosingWithoutKeyboard = false
            isPredictiveBackStarted = false
            predictiveBackProgress = 0f
            isHandoffToKeyboardPending = true
            etMessage.requestFocus()
            imm.showSoftInput(etMessage, InputMethodManager.SHOW_IMPLICIT)
            panelContainer.postDelayed(handoffTimeoutRunnable, 550)
        } else {
            isHandoffToKeyboardPending = false
            startSmoothCloseWithoutKeyboard()
        }
    }

    private fun startSmoothCloseWithoutKeyboard() {
        val host = animationHost
        val currentH = panelContainer.height.takeIf { it > 0 }
            ?: panelContainer.layoutParams?.height?.takeIf { it > 0 }
            ?: currentPanelHeightPx.takeIf { it > 0 }
            ?: defaultHeightPx
        val panelSpace = if (isInteractiveCollapsing && interactiveCollapsePanelSpacePx > 0) {
            interactiveCollapsePanelSpacePx
        } else {
            currentH + getPanelTopMarginPx()
        }

        if (host == null || host.isAnimationsDisabled() || panelSpace <= 0 || panelContainer.visibility != View.VISIBLE) {
            finishCloseWithoutKeyboard()
            return
        }

        isClosingWithoutKeyboard = true
        val wasStartedAlready = isPredictiveBackStarted || isInteractiveCollapsing
        val startProgress = when {
            isInteractiveCollapsing -> interactiveCollapseProgress.coerceIn(0f, 0.98f)
            isPredictiveBackStarted -> predictiveBackProgress.coerceIn(0f, 0.98f)
            else -> 0f
        }
        if (!wasStartedAlready) {
            host.onPanelCloseAnimationStart(panelSpace)
        }
        isPredictiveBackStarted = false
        isInteractiveCollapsing = false
        isResizeDragging = false
        isFingerAtBottomCloseZone = false
        predictiveBackProgress = startProgress

        fun startCloseAnimator() {
            panelContainer.translationY = 0f
            host.onPanelCloseAnimationProgress(panelSpace, startProgress)
            val anim = ValueAnimator.ofFloat(startProgress, 1f).apply {
                duration = (200L * (1f - startProgress)).toLong().coerceAtLeast(110L)
                interpolator = FastOutSlowInInterpolator()
                var cancelled = false
                addUpdateListener { va ->
                    val p = (va.animatedValue as Float).coerceIn(0f, 1f)
                    predictiveBackProgress = p
                    panelContainer.translationY = 0f
                    host.onPanelCloseAnimationProgress(panelSpace, p)
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationCancel(animation: Animator) {
                        cancelled = true
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        if (!cancelled) {
                            currentAnimator = null
                            panelContainer.translationY = 0f
                            finishCloseWithoutKeyboard()
                        }
                    }
                })
            }
            currentAnimator = anim
            anim.start()
        }

        if (wasStartedAlready || panelContainer.isLaidOut) {
            startCloseAnimator()
        } else {
            val observer = panelContainer.doOnPreDraw {
                preDrawCleanup = null
                startCloseAnimator()
            }
            preDrawCleanup = { observer.removeListener() }
        }
    }

    private fun finishCloseWithoutKeyboard() {
        isClosingWithoutKeyboard = false
        isPredictiveBackStarted = false
        predictiveBackProgress = 0f
        resetInteractiveDragState()
        panelContainer.visibility = View.GONE
        panelContainer.alpha = 1f
        panelContainer.translationY = 0f
        setBlurAutoUpdateSafe(panelContainer, false)
        val lp = panelContainer.layoutParams
        if (lp != null) {
            lp.height = if (currentPanelHeightPx > 0) currentPanelHeightPx else defaultHeightPx
            panelContainer.layoutParams = lp
        }
        animationHost?.onPanelCloseAnimationEnd()
    }

    fun handleOnBackStarted() {
        if (!isPanelOpen || isClosingWithoutKeyboard || isInteractiveCollapsing) return
        val height = (panelContainer.height.takeIf { it > 0 } ?: currentPanelHeightPx) + getPanelTopMarginPx()
        val host = animationHost
        if (host != null && height > 0) {
            isPredictiveBackStarted = true
            predictiveBackProgress = 0f
            cancelActiveAnimator()
            panelContainer.translationY = 0f
            host.onPanelCloseAnimationStart(height)
            host.onPanelCloseAnimationProgress(height, 0f)
        }
    }

    fun handleOnBackProgressed(progress: Float) {
        if (!isPanelOpen || isClosingWithoutKeyboard || isInteractiveCollapsing) return
        val height = (panelContainer.height.takeIf { it > 0 } ?: currentPanelHeightPx) + getPanelTopMarginPx()
        val host = animationHost ?: return
        if (height <= 0) return

        if (!isPredictiveBackStarted) {
            isPredictiveBackStarted = true
            predictiveBackProgress = 0f
            cancelActiveAnimator()
            panelContainer.translationY = 0f
            host.onPanelCloseAnimationStart(height)
        }

        // Match Android system IME predictive back damped travel (~58% max preview displacement)
        val clamped = progress.coerceIn(0f, 1f)
        val eased = FastOutSlowInInterpolator().getInterpolation(clamped)
        val dampedProgress = (eased * 0.58f).coerceIn(0f, 0.58f)
        predictiveBackProgress = dampedProgress
        panelContainer.translationY = 0f
        host.onPanelCloseAnimationProgress(height, dampedProgress)
    }

    fun handleOnBackCancelled() {
        if (!isPanelOpen || isClosingWithoutKeyboard || !isPredictiveBackStarted) return
        val height = (panelContainer.height.takeIf { it > 0 } ?: currentPanelHeightPx) + getPanelTopMarginPx()
        val startProgress = predictiveBackProgress.coerceIn(0f, 1f)
        val host = animationHost

        cancelActiveAnimator()
        if (host == null || host.isAnimationsDisabled() || startProgress <= 0.001f || height <= 0) {
            isPredictiveBackStarted = false
            predictiveBackProgress = 0f
            panelContainer.translationY = 0f
            host?.onPanelCloseAnimationCancelled()
            return
        }

        val anim = ValueAnimator.ofFloat(startProgress, 0f).apply {
            duration = (190L * startProgress).toLong().coerceAtLeast(100L)
            interpolator = FastOutSlowInInterpolator()
            var cancelled = false
            addUpdateListener { va ->
                val p = (va.animatedValue as Float).coerceIn(0f, 1f)
                predictiveBackProgress = p
                panelContainer.translationY = 0f
                host.onPanelCloseAnimationProgress(height, p)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) {
                        currentAnimator = null
                        isPredictiveBackStarted = false
                        predictiveBackProgress = 0f
                        panelContainer.translationY = 0f
                        host.onPanelCloseAnimationCancelled()
                    }
                }
            })
        }
        currentAnimator = anim
        anim.start()
    }

    private fun insertEmojiAtCursor(emoji: String) {
        val start = etMessage.selectionStart.coerceAtLeast(0)
        val end = etMessage.selectionEnd.coerceAtLeast(0)
        val min = minOf(start, end)
        val max = maxOf(start, end)

        etMessage.text?.replace(min, max, emoji)
        etMessage.setSelection(min + emoji.length)
    }

    fun onDestroy() {
        try {
            panelContainer.removeCallbacks(handoffTimeoutRunnable)
            cancelActiveAnimator()
            networkCallback?.let { connectivityManager.unregisterNetworkCallback(it) }
        } catch (_: Exception) {}
    }
}
