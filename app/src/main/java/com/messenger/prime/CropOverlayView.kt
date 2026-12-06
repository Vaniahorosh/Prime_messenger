package com.messenger.prime

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.PathInterpolator
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Interactive M3E crop overlay with 8 resize handles (4 corners + 4 edges),
 * animated rule-of-thirds grid, circular avatar mode, and preset/freeform aspect support.
 */
class CropOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private enum class Handle {
        NONE,
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT,
        LEFT, TOP, RIGHT, BOTTOM
    }

    private val density = resources.displayMetrics.density
    private val touchSlopPx = 28f * density
    private val minCropSizePx = 72f * density
    private val cornerArmPx = 22f * density
    private val edgeHandleLenPx = 24f * density
    private val cropCornerRadiusPx = 12f * density

    private val safeBounds = RectF()
    private val cropRect = RectF()
    private val tempRect = RectF()
    private val clipPath = Path()

    private var accentColor: Int = ColorAccentManager.getCurrentAccentColor(context)
    private var isCircularMode: Boolean = false
    private var lockedAspectRatio: Float? = null
    private var allowFreeformUnlock: Boolean = true

    private var activeHandle = Handle.NONE
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private var gridAlpha = 0f
    private var gridAnimator: ValueAnimator? = null
    private var rectAnimator: ValueAnimator? = null
    private val smoothInterpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)

    private var liveDimensionText: String? = null
    private var dimensionMapper: ((RectF) -> String?)? = null

    var onCropChanged: ((RectF, Boolean) -> Unit)? = null
    var onCropGestureEnded: ((RectF) -> Unit)? = null
    var onAutoUnlockToFreeform: (() -> Unit)? = null

    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#A6070A10")
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 0.85f * density
    }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3.5f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val edgePillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CC0E131D")
        style = Paint.Style.FILL
    }
    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 11.5f * density
        textAlign = Paint.Align.CENTER
        fontFeatureSettings = "tnum"
    }
    private val badgeRect = RectF()

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    fun setAccentColor(color: Int) {
        accentColor = color
        invalidate()
    }

    fun setCircularMode(circular: Boolean) {
        if (isCircularMode != circular) {
            isCircularMode = circular
            invalidate()
        }
    }

    fun setLockedAspectRatio(ratio: Float?, allowEdgeUnlock: Boolean = true) {
        lockedAspectRatio = ratio
        allowFreeformUnlock = allowEdgeUnlock
    }

    fun getLockedAspectRatio(): Float? = lockedAspectRatio

    fun setDimensionMapper(mapper: ((RectF) -> String?)?) {
        dimensionMapper = mapper
    }

    fun setSafeBounds(left: Float, top: Float, right: Float, bottom: Float) {
        if (right <= left + minCropSizePx || bottom <= top + minCropSizePx) return
        val hadBounds = safeBounds.width() > 1f && safeBounds.height() > 1f
        safeBounds.set(left, top, right, bottom)
        if (!hadBounds || cropRect.width() < 1f || cropRect.height() < 1f) {
            if (cropRect.width() < 1f || cropRect.height() < 1f) {
                resetToDefaultRect(animate = false)
            }
        } else {
            clampRectToBounds(cropRect)
            invalidate()
        }
    }

    private fun ensureSafeBounds() {
        if (safeBounds.width() <= 1f || safeBounds.height() <= 1f) {
            val padH = 20f * density
            val padTop = 88f * density
            val padBottom = 210f * density
            val w = width.toFloat().coerceAtLeast(minCropSizePx + padH * 2f)
            val h = height.toFloat().coerceAtLeast(minCropSizePx + padTop + padBottom)
            safeBounds.set(padH, padTop, w - padH, h - padBottom)
        }
    }

    fun resetToDefaultRect(animate: Boolean) {
        ensureSafeBounds()
        val ratio = lockedAspectRatio
        val target = computeCenteredRectForRatio(ratio)
        setTargetRect(target, animate)
    }

    fun applyAspectRatio(ratio: Float?, animate: Boolean = true) {
        lockedAspectRatio = ratio
        ensureSafeBounds()
        val target = computeCenteredRectForRatio(ratio)
        setTargetRect(target, animate)
    }

    fun flipOrientation(animate: Boolean = true) {
        if (cropRect.width() <= 1f || cropRect.height() <= 1f) return
        ensureSafeBounds()
        val curW = cropRect.width()
        val curH = cropRect.height()
        val flippedRatio = curH / curW.coerceAtLeast(1f)
        lockedAspectRatio?.let { lockedAspectRatio = 1f / it }
        val target = computeCenteredRectForRatio(flippedRatio)
        setTargetRect(target, animate)
    }

    private fun computeCenteredRectForRatio(ratio: Float?): RectF {
        val availW = (safeBounds.width() * 0.92f).coerceAtLeast(minCropSizePx)
        val availH = (safeBounds.height() * 0.90f).coerceAtLeast(minCropSizePx)
        val w: Float
        val h: Float
        if (ratio == null || ratio <= 0f) {
            w = availW
            h = availH
        } else {
            if (availW / availH > ratio) {
                h = availH
                w = h * ratio
            } else {
                w = availW
                h = w / ratio
            }
        }
        val cx = safeBounds.centerX()
        val cy = safeBounds.centerY()
        val r = RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
        clampRectToBounds(r)
        return r
    }

    fun setTargetRect(target: RectF, animate: Boolean) {
        ensureSafeBounds()
        val clamped = RectF(target)
        clampRectToBounds(clamped)
        rectAnimator?.cancel()
        if (!animate || cropRect.width() < 1f || cropRect.height() < 1f || PrimeTransitions.areAnimationsDisabled(context)) {
            cropRect.set(clamped)
            invalidate()
            onCropChanged?.invoke(RectF(cropRect), false)
            return
        }
        val start = RectF(cropRect)
        rectAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220L
            interpolator = smoothInterpolator
            addUpdateListener { va ->
                val t = va.animatedValue as Float
                cropRect.set(
                    start.left + (clamped.left - start.left) * t,
                    start.top + (clamped.top - start.top) * t,
                    start.right + (clamped.right - start.right) * t,
                    start.bottom + (clamped.bottom - start.bottom) * t
                )
                invalidate()
                onCropChanged?.invoke(RectF(cropRect), false)
            }
            start()
        }
    }

    fun getCropRect(): RectF = RectF(cropRect)

    fun getCropScreenRect(outRect: Rect) {
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        outRect.set(
            (loc[0] + cropRect.left).roundToInt(),
            (loc[1] + cropRect.top).roundToInt(),
            (loc[0] + cropRect.right).roundToInt(),
            (loc[1] + cropRect.bottom).roundToInt()
        )
    }

    fun getNormalizedCropRect(): RectF? {
        if (cropRect.width() < 1f || cropRect.height() < 1f) return null
        ensureSafeBounds()
        val sw = safeBounds.width().coerceAtLeast(1f)
        val sh = safeBounds.height().coerceAtLeast(1f)
        return RectF(
            ((cropRect.left - safeBounds.left) / sw).coerceIn(0f, 1f),
            ((cropRect.top - safeBounds.top) / sh).coerceIn(0f, 1f),
            ((cropRect.right - safeBounds.left) / sw).coerceIn(0f, 1f),
            ((cropRect.bottom - safeBounds.top) / sh).coerceIn(0f, 1f)
        )
    }

    fun restoreNormalizedCropRect(norm: RectF) {
        ensureSafeBounds()
        val sw = safeBounds.width()
        val sh = safeBounds.height()
        val restored = RectF(
            safeBounds.left + norm.left * sw,
            safeBounds.top + norm.top * sh,
            safeBounds.left + norm.right * sw,
            safeBounds.top + norm.bottom * sh
        )
        setTargetRect(restored, animate = false)
    }

    fun resolveScreenRectFromNormalized(norm: RectF, outRect: Rect) {
        ensureSafeBounds()
        val sw = safeBounds.width()
        val sh = safeBounds.height()
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        outRect.set(
            (loc[0] + safeBounds.left + norm.left * sw).roundToInt(),
            (loc[1] + safeBounds.top + norm.top * sh).roundToInt(),
            (loc[0] + safeBounds.left + norm.right * sw).roundToInt(),
            (loc[1] + safeBounds.top + norm.bottom * sh).roundToInt()
        )
    }

    fun pulseGridBriefly() {
        animateGridAlpha(1f)
        removeCallbacks(fadeGridOutRunnable)
        postDelayed(fadeGridOutRunnable, 420L)
    }

    private val fadeGridOutRunnable = Runnable {
        if (activeHandle == Handle.NONE) {
            animateGridAlpha(0f)
            liveDimensionText = null
            invalidate()
        }
    }

    private fun animateGridAlpha(target: Float) {
        if (abs(gridAlpha - target) < 0.02f) return
        gridAnimator?.cancel()
        gridAnimator = ValueAnimator.ofFloat(gridAlpha, target).apply {
            duration = if (target > gridAlpha) 120L else 190L
            interpolator = smoothInterpolator
            addUpdateListener { va ->
                gridAlpha = va.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0 && cropRect.width() < 1f) {
            resetToDefaultRect(animate = false)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (cropRect.width() <= 1f || cropRect.height() <= 1f) return

        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Dark dim scrim outside crop area
        clipPath.reset()
        if (isCircularMode) {
            val r = min(cropRect.width(), cropRect.height()) / 2f
            clipPath.addCircle(cropRect.centerX(), cropRect.centerY(), r, Path.Direction.CW)
        } else {
            clipPath.addRoundRect(cropRect, cropCornerRadiusPx, cropCornerRadiusPx, Path.Direction.CW)
        }

        canvas.save()
        canvas.clipOutPath(clipPath)
        canvas.drawRect(0f, 0f, w, h, scrimPaint)
        canvas.restore()

        // 2. Rule of thirds 3x3 grid (visible smoothly during drag/pan)
        if (gridAlpha > 0.01f && !isCircularMode) {
            gridPaint.alpha = (gridAlpha * 145).toInt().coerceIn(0, 255)
            canvas.save()
            canvas.clipPath(clipPath)
            val cw = cropRect.width() / 3f
            val ch = cropRect.height() / 3f
            canvas.drawLine(cropRect.left + cw, cropRect.top, cropRect.left + cw, cropRect.bottom, gridPaint)
            canvas.drawLine(cropRect.left + cw * 2f, cropRect.top, cropRect.left + cw * 2f, cropRect.bottom, gridPaint)
            canvas.drawLine(cropRect.left, cropRect.top + ch, cropRect.right, cropRect.top + ch, gridPaint)
            canvas.drawLine(cropRect.left, cropRect.top + ch * 2f, cropRect.right, cropRect.top + ch * 2f, gridPaint)
            canvas.restore()
        }

        // 3. Crop border
        if (isCircularMode) {
            val r = min(cropRect.width(), cropRect.height()) / 2f
            canvas.drawCircle(cropRect.centerX(), cropRect.centerY(), r, borderPaint)
        } else {
            canvas.drawRoundRect(cropRect, cropCornerRadiusPx, cropCornerRadiusPx, borderPaint)
        }

        // 4. Four L-shaped corner handles
        val arm = min(cornerArmPx, min(cropRect.width(), cropRect.height()) * 0.28f)
        val inset = 0.5f * density
        val l = cropRect.left + inset
        val t = cropRect.top + inset
        val r = cropRect.right - inset
        val b = cropRect.bottom - inset

        drawCornerHandle(canvas, l, t, 1f, 1f, arm, activeHandle == Handle.TOP_LEFT)
        drawCornerHandle(canvas, r, t, -1f, 1f, arm, activeHandle == Handle.TOP_RIGHT)
        drawCornerHandle(canvas, l, b, 1f, -1f, arm, activeHandle == Handle.BOTTOM_LEFT)
        drawCornerHandle(canvas, r, b, -1f, -1f, arm, activeHandle == Handle.BOTTOM_RIGHT)

        // 5. Four side edge pill handles (subtle, highlight when active)
        if (!isCircularMode) {
            val halfEdge = min(edgeHandleLenPx / 2f, min(cropRect.width(), cropRect.height()) * 0.16f)
            val pillThick = 3.2f * density
            drawEdgePill(canvas, cropRect.centerX() - halfEdge, t - pillThick / 2f, cropRect.centerX() + halfEdge, t + pillThick / 2f, activeHandle == Handle.TOP)
            drawEdgePill(canvas, cropRect.centerX() - halfEdge, b - pillThick / 2f, cropRect.centerX() + halfEdge, b + pillThick / 2f, activeHandle == Handle.BOTTOM)
            drawEdgePill(canvas, l - pillThick / 2f, cropRect.centerY() - halfEdge, l + pillThick / 2f, cropRect.centerY() + halfEdge, activeHandle == Handle.LEFT)
            drawEdgePill(canvas, r - pillThick / 2f, cropRect.centerY() - halfEdge, r + pillThick / 2f, cropRect.centerY() + halfEdge, activeHandle == Handle.RIGHT)
        }

        // 6. Live dimensions pill badge during resize
        val badgeLabel = liveDimensionText
        if (!badgeLabel.isNullOrEmpty() && activeHandle != Handle.NONE) {
            val textW = badgeTextPaint.measureText(badgeLabel)
            val padH = 12f * density
            val bw = textW + padH * 2f
            val bh = 24f * density
            val cx = cropRect.centerX().coerceIn(bw / 2f + 12f * density, width - bw / 2f - 12f * density)
            val by = (cropRect.top - bh - 10f * density).coerceAtLeast(safeBounds.top + 8f * density)
            badgeRect.set(cx - bw / 2f, by, cx + bw / 2f, by + bh)
            canvas.drawRoundRect(badgeRect, bh / 2f, bh / 2f, badgeBgPaint)
            val textY = badgeRect.centerY() - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f
            canvas.drawText(badgeLabel, badgeRect.centerX(), textY, badgeTextPaint)
        }
    }

    private fun drawCornerHandle(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        dirX: Float,
        dirY: Float,
        arm: Float,
        isActive: Boolean
    ) {
        handlePaint.color = if (isActive) accentColor else Color.WHITE
        handlePaint.strokeWidth = if (isActive) 4.5f * density else 3.5f * density
        canvas.drawLine(cx, cy, cx + dirX * arm, cy, handlePaint)
        canvas.drawLine(cx, cy, cx, cy + dirY * arm, handlePaint)
    }

    private fun drawEdgePill(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        isActive: Boolean
    ) {
        edgePillPaint.color = if (isActive) accentColor else Color.parseColor("#E6FFFFFF")
        val rad = 2f * density
        canvas.drawRoundRect(left, top, right, bottom, rad, rad, edgePillPaint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (visibility != VISIBLE) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val hit = hitTestHandle(event.x, event.y)
                if (hit == Handle.NONE) {
                    return false // Pass interior / outside touches through to canvas pan & zoom
                }
                rectAnimator?.cancel()
                removeCallbacks(fadeGridOutRunnable)
                activeHandle = hit
                lastTouchX = event.x
                lastTouchY = event.y
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                animateGridAlpha(1f)
                liveDimensionText = dimensionMapper?.invoke(cropRect)
                invalidate()
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (activeHandle == Handle.NONE) return false
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                lastTouchX = event.x
                lastTouchY = event.y
                applyHandleDrag(activeHandle, dx, dy)
                liveDimensionText = dimensionMapper?.invoke(cropRect)
                invalidate()
                onCropChanged?.invoke(RectF(cropRect), true)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (activeHandle == Handle.NONE) return false
                activeHandle = Handle.NONE
                parent?.requestDisallowInterceptTouchEvent(false)
                postDelayed(fadeGridOutRunnable, 350L)
                invalidate()
                onCropGestureEnded?.invoke(RectF(cropRect))
                return true
            }
        }
        return false
    }

    private fun hitTestHandle(x: Float, y: Float): Handle {
        val tol = touchSlopPx
        if (dist(x, y, cropRect.left, cropRect.top) <= tol) return Handle.TOP_LEFT
        if (dist(x, y, cropRect.right, cropRect.top) <= tol) return Handle.TOP_RIGHT
        if (dist(x, y, cropRect.left, cropRect.bottom) <= tol) return Handle.BOTTOM_LEFT
        if (dist(x, y, cropRect.right, cropRect.bottom) <= tol) return Handle.BOTTOM_RIGHT

        if (x in (cropRect.left - tol)..(cropRect.right + tol)) {
            if (abs(y - cropRect.top) <= tol) return Handle.TOP
            if (abs(y - cropRect.bottom) <= tol) return Handle.BOTTOM
        }
        if (y in (cropRect.top - tol)..(cropRect.bottom + tol)) {
            if (abs(x - cropRect.left) <= tol) return Handle.LEFT
            if (abs(x - cropRect.right) <= tol) return Handle.RIGHT
        }
        return Handle.NONE
    }

    private fun applyHandleDrag(handle: Handle, dx: Float, dy: Float) {
        ensureSafeBounds()
        val isEdge = handle == Handle.LEFT || handle == Handle.TOP || handle == Handle.RIGHT || handle == Handle.BOTTOM
        if (isEdge && lockedAspectRatio != null && allowFreeformUnlock) {
            lockedAspectRatio = null
            onAutoUnlockToFreeform?.invoke()
        }

        val ratio = lockedAspectRatio
        tempRect.set(cropRect)

        if (ratio == null || ratio <= 0f) {
            when (handle) {
                Handle.LEFT -> tempRect.left = min(tempRect.left + dx, tempRect.right - minCropSizePx)
                Handle.RIGHT -> tempRect.right = max(tempRect.right + dx, tempRect.left + minCropSizePx)
                Handle.TOP -> tempRect.top = min(tempRect.top + dy, tempRect.bottom - minCropSizePx)
                Handle.BOTTOM -> tempRect.bottom = max(tempRect.bottom + dy, tempRect.top + minCropSizePx)
                Handle.TOP_LEFT -> {
                    tempRect.left = min(tempRect.left + dx, tempRect.right - minCropSizePx)
                    tempRect.top = min(tempRect.top + dy, tempRect.bottom - minCropSizePx)
                }
                Handle.TOP_RIGHT -> {
                    tempRect.right = max(tempRect.right + dx, tempRect.left + minCropSizePx)
                    tempRect.top = min(tempRect.top + dy, tempRect.bottom - minCropSizePx)
                }
                Handle.BOTTOM_LEFT -> {
                    tempRect.left = min(tempRect.left + dx, tempRect.right - minCropSizePx)
                    tempRect.bottom = max(tempRect.bottom + dy, tempRect.top + minCropSizePx)
                }
                Handle.BOTTOM_RIGHT -> {
                    tempRect.right = max(tempRect.right + dx, tempRect.left + minCropSizePx)
                    tempRect.bottom = max(tempRect.bottom + dy, tempRect.top + minCropSizePx)
                }
                Handle.NONE -> {}
            }
            tempRect.left = tempRect.left.coerceIn(safeBounds.left, tempRect.right - minCropSizePx)
            tempRect.right = tempRect.right.coerceIn(tempRect.left + minCropSizePx, safeBounds.right)
            tempRect.top = tempRect.top.coerceIn(safeBounds.top, tempRect.bottom - minCropSizePx)
            tempRect.bottom = tempRect.bottom.coerceIn(tempRect.top + minCropSizePx, safeBounds.bottom)
            cropRect.set(tempRect)
            return
        }

        // Aspect-locked resize
        val minW = max(minCropSizePx, minCropSizePx * ratio)
        val minH = max(minCropSizePx, minCropSizePx / ratio)
        when (handle) {
            Handle.TOP_LEFT -> {
                val anchorX = cropRect.right
                val anchorY = cropRect.bottom
                val maxW = anchorX - safeBounds.left
                val maxH = anchorY - safeBounds.top
                val candW = (anchorX - (cropRect.left + dx)).coerceIn(minW, maxW)
                val candH = (anchorY - (cropRect.top + dy)).coerceIn(minH, maxH)
                val useW = if (abs(dx) >= abs(dy)) candW else (candH * ratio)
                val finalW = min(useW, min(maxW, maxH * ratio)).coerceAtLeast(minW)
                val finalH = finalW / ratio
                tempRect.set(anchorX - finalW, anchorY - finalH, anchorX, anchorY)
            }
            Handle.TOP_RIGHT -> {
                val anchorX = cropRect.left
                val anchorY = cropRect.bottom
                val maxW = safeBounds.right - anchorX
                val maxH = anchorY - safeBounds.top
                val candW = ((cropRect.right + dx) - anchorX).coerceIn(minW, maxW)
                val candH = (anchorY - (cropRect.top + dy)).coerceIn(minH, maxH)
                val useW = if (abs(dx) >= abs(dy)) candW else (candH * ratio)
                val finalW = min(useW, min(maxW, maxH * ratio)).coerceAtLeast(minW)
                val finalH = finalW / ratio
                tempRect.set(anchorX, anchorY - finalH, anchorX + finalW, anchorY)
            }
            Handle.BOTTOM_LEFT -> {
                val anchorX = cropRect.right
                val anchorY = cropRect.top
                val maxW = anchorX - safeBounds.left
                val maxH = safeBounds.bottom - anchorY
                val candW = (anchorX - (cropRect.left + dx)).coerceIn(minW, maxW)
                val candH = ((cropRect.bottom + dy) - anchorY).coerceAtInCompat(minH, maxH)
                val useW = if (abs(dx) >= abs(dy)) candW else (candH * ratio)
                val finalW = min(useW, min(maxW, maxH * ratio)).coerceAtLeast(minW)
                val finalH = finalW / ratio
                tempRect.set(anchorX - finalW, anchorY, anchorX, anchorY + finalH)
            }
            Handle.BOTTOM_RIGHT -> {
                val anchorX = cropRect.left
                val anchorY = cropRect.top
                val maxW = safeBounds.right - anchorX
                val maxH = safeBounds.bottom - anchorY
                val candW = ((cropRect.right + dx) - anchorX).coerceIn(minW, maxW)
                val candH = ((cropRect.bottom + dy) - anchorY).coerceIn(minH, maxH)
                val useW = if (abs(dx) >= abs(dy)) candW else (candH * ratio)
                val finalW = min(useW, min(maxW, maxH * ratio)).coerceAtLeast(minW)
                val finalH = finalW / ratio
                tempRect.set(anchorX, anchorY, anchorX + finalW, anchorY + finalH)
            }
            Handle.LEFT, Handle.RIGHT -> {
                val delta = if (handle == Handle.LEFT) -dx else dx
                val cx = cropRect.centerX()
                val cy = cropRect.centerY()
                val maxHalfW = min(cx - safeBounds.left, safeBounds.right - cx)
                val maxHalfH = min(cy - safeBounds.top, safeBounds.bottom - cy)
                val newW = (cropRect.width() + delta * 2f).coerceIn(minW, min(maxHalfW * 2f, maxHalfH * 2f * ratio))
                val newH = newW / ratio
                tempRect.set(cx - newW / 2f, cy - newH / 2f, cx + newW / 2f, cy + newH / 2f)
            }
            Handle.TOP, Handle.BOTTOM -> {
                val delta = if (handle == Handle.TOP) -dy else dy
                val cx = cropRect.centerX()
                val cy = cropRect.centerY()
                val maxHalfW = min(cx - safeBounds.left, safeBounds.right - cx)
                val maxHalfH = min(cy - safeBounds.top, safeBounds.bottom - cy)
                val newH = (cropRect.height() + delta * 2f).coerceIn(minH, min(maxHalfH * 2f, maxHalfW * 2f / ratio))
                val newW = newH * ratio
                tempRect.set(cx - newW / 2f, cy - newH / 2f, cx + newW / 2f, cy + newH / 2f)
            }
            Handle.NONE -> {}
        }
        cropRect.set(tempRect)
    }

    private fun Float.coerceAtInCompat(minVal: Float, maxVal: Float): Float {
        return if (maxVal < minVal) minVal else this.coerceIn(minVal, maxVal)
    }

    private fun clampRectToBounds(r: RectF) {
        val bw = safeBounds.width().coerceAtLeast(minCropSizePx)
        val bh = safeBounds.height().coerceAtLeast(minCropSizePx)
        val w = r.width().coerceIn(minCropSizePx, bw)
        val h = r.height().coerceIn(minCropSizePx, bh)
        val l = r.left.coerceIn(safeBounds.left, safeBounds.right - w)
        val t = r.top.coerceIn(safeBounds.top, safeBounds.bottom - h)
        r.set(l, t, l + w, t + h)
    }

    private fun dist(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        return kotlin.math.hypot((x1 - x2).toDouble(), (y1 - y2).toDouble()).toFloat()
    }
}
