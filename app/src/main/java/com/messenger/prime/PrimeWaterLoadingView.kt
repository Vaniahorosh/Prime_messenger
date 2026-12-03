package com.messenger.prime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Path as AndroidPath
import android.util.AttributeSet
import android.view.ViewConfiguration
import android.view.animation.PathInterpolator
import android.widget.ProgressBar
import androidx.core.graphics.ColorUtils
import androidx.graphics.shapes.Morph
import com.messenger.prime.shapes.M3EShapes
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Material 3 Expressive Loading & Video-Note Contour Progress View.
 *
 * Two operating modes:
 * 1. Standard mode (`isBorderProgressMode = false`):
 *    M3E LoadingIndicator — rotating filled shapes smoothly morphing across M3E geometries
 *    (with an optional thin circular determinate track when `0 < progress < max` and `!isIndeterminate`).
 * 2. Border progress mode (`isBorderProgressMode = true`):
 *    M3E Circular/Contour Wavy Progress Indicator for video notes ("кружки") supporting both
 *    circle and custom M3E shapes from [VideoNoteShapeHelper], animated contour wave while
 *    playing/recording, M3E 4dp track gap, and exact perimeter touch scrubbing when paused.
 */
class PrimeWaterLoadingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.progressBarStyleHorizontal
) : ProgressBar(context, attrs, defStyleAttr) {

    var isBorderProgressMode: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                lastFrameTimeNanos = 0L
                invalidate()
            }
        }

    /**
     * Enables the M3E wavy contour animation along the video-note perimeter (e.g. while playing or recording).
     * Automatically morphs smoothly down to 0dp (flat contour) when false or while user is scrubbing.
     */
    var isBorderWaveActive: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                lastFrameTimeNanos = 0L
                invalidate()
            }
        }

    var isScrubbingEnabled: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                if (!value && isUserScrubbing) {
                    isUserScrubbing = false
                    onScrubStateChangeListener?.invoke(false)
                }
                invalidate()
            }
        }

    var onProgressChangeListener: ((Int) -> Unit)? = null
    var onScrubStateChangeListener: ((Boolean) -> Unit)? = null

    private var isUserScrubbing = false
    private var scrubDownX = 0f
    private var scrubDownY = 0f
    private var canScrubFromTouch = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    fun isScrubbing(): Boolean = isUserScrubbing

    var staticShapeType: String = "circle"
        set(value) {
            if (field != value) {
                field = value
                cachedPathW = 0f
                cachedPathH = 0f
                invalidate()
            }
        }

    private val density = resources.displayMetrics.density

    // M3E LoadingIndicator paints
    private val m3eShapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ColorAccentManager.getCurrentAccentColor(context)
    }

    private val m3eDeterminateTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * density
        strokeCap = Paint.Cap.ROUND
        color = ColorUtils.setAlphaComponent(m3eShapePaint.color, 52)
    }

    private val m3eDeterminateActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * density
        strokeCap = Paint.Cap.ROUND
        color = m3eShapePaint.color
    }

    // Border / Video-Note contour paints
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#47FFFFFF")
    }

    private val activeProgressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.8f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = ColorAccentManager.getCurrentAccentColor(context)
    }

    private val thumbHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ColorAccentManager.getCurrentAccentColor(context)
    }

    private val reusableNativePath = AndroidPath()
    private val pathMeasure = PathMeasure()
    private val segmentPath = AndroidPath()
    private val arcRect = RectF()

    private val sampleCount = 240
    private val sampleX = FloatArray(sampleCount + 1)
    private val sampleY = FloatArray(sampleCount + 1)
    private var cachedPathW = 0f
    private var cachedPathH = 0f
    private var cachedPathShape = ""
    private var cachedPathLength = 0f
    private val tempPos = FloatArray(2)
    private val tempTan = FloatArray(2)

    // M3E LoadingIndicator animation state
    private val shapes = M3EShapes.loadingIndicatorPolygons
    private var currentShapeIndex = 0
    private var nextShapeIndex = 1
    private var activeMorph = Morph(shapes[0], shapes[1])
    private var morphRawProgress = 0f
    private var rotationDegrees = 0f
    private var lastFrameTimeNanos = 0L
    private val morphInterpolator = PathInterpolator(0.2f, 0f, 0f, 1f)

    // M3E Contour Wave state for border progress mode
    private val maxBorderWaveAmplitudePx = 2.3f * density
    private val borderTrackGapPx = 4.0f * density
    private var currentBorderAmplitudePx = 0f
    private var borderWavePhasePx = 0f

    init {
        progressDrawable = null
    }

    fun setIndicatorColor(color: Int) {
        m3eShapePaint.color = color
        m3eDeterminateActivePaint.color = color
        m3eDeterminateTrackPaint.color = ColorUtils.setAlphaComponent(color, 52)
        activeProgressPaint.color = color
        thumbPaint.color = color
        invalidate()
    }

    /**
     * Kept for backwards API compatibility with existing callers.
     */
    fun setWaterColor(color: Int) {
        m3eDeterminateTrackPaint.color = ColorUtils.setAlphaComponent(color, 52)
        invalidate()
    }

    @Synchronized
    override fun setProgress(progress: Int) {
        super.setProgress(progress)
        if (progress > 0 && progress < max && !isBorderProgressMode) {
            isIndeterminate = false
        }
        invalidate()
    }

    @Synchronized
    override fun setProgress(progress: Int, animate: Boolean) {
        super.setProgress(progress, animate)
        if (progress > 0 && progress < max && !isBorderProgressMode) {
            isIndeterminate = false
        }
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        lastFrameTimeNanos = 0L
        if (visibility == VISIBLE) {
            postInvalidateOnAnimation()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        lastFrameTimeNanos = 0L
    }

    override fun onVisibilityChanged(changedView: android.view.View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        lastFrameTimeNanos = 0L
        if (visibility == VISIBLE) {
            postInvalidateOnAnimation()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredSize = (48 * density).toInt()

        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val widthSize = MeasureSpec.getSize(widthMeasureSpec)
        val heightMode = MeasureSpec.getMode(heightMeasureSpec)
        val heightSize = MeasureSpec.getSize(heightMeasureSpec)

        val width = when (widthMode) {
            MeasureSpec.EXACTLY -> widthSize
            MeasureSpec.AT_MOST -> min(desiredSize, widthSize)
            else -> desiredSize
        }

        val height = when (heightMode) {
            MeasureSpec.EXACTLY -> heightSize
            MeasureSpec.AT_MOST -> min(desiredSize, heightSize)
            else -> desiredSize
        }

        val finalHeight = if (height < desiredSize / 2) desiredSize else height
        val finalWidth = if (width < desiredSize / 2) desiredSize else width

        setMeasuredDimension(finalWidth, finalHeight)
    }

    private fun ensureBorderPath(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        if (w == cachedPathW && h == cachedPathH && staticShapeType == cachedPathShape && cachedPathLength > 0f) {
            return
        }
        // Leave enough margin for outward contour wave peaks + stroke half-width
        val strokeInset = 6.5f * density
        val radius = max(1f, (min(w, h) / 2f) - strokeInset)
        reusableNativePath.rewind()

        val shapePath = VideoNoteShapeHelper.getShapePath(staticShapeType, w, h, strokeInset)
        if (shapePath != null) {
            reusableNativePath.set(shapePath)
        } else {
            val cornerRadiusPx = try {
                val percent = staticShapeType.trim().toInt()
                (radius * (percent / 50f)).coerceIn(0f, radius)
            } catch (_: Exception) {
                when (staticShapeType) {
                    "square" -> 0f
                    "star" -> radius * 0.7f
                    "prime" -> radius * 0.4f
                    else -> radius
                }
            }
            val cx = w / 2f
            val cy = h / 2f
            val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            reusableNativePath.addRoundRect(rect, cornerRadiusPx, cornerRadiusPx, AndroidPath.Direction.CW)
        }

        pathMeasure.setPath(reusableNativePath, false)
        val length = pathMeasure.length
        cachedPathLength = length
        cachedPathW = w
        cachedPathH = h
        cachedPathShape = staticShapeType

        if (length > 0f) {
            for (i in 0..sampleCount) {
                pathMeasure.getPosTan(length * (i.toFloat() / sampleCount.toFloat()), tempPos, null)
                sampleX[i] = tempPos[0]
                sampleY[i] = tempPos[1]
            }
        }
    }

    /**
     * Projects touch point (x, y) onto the exact sampled perimeter of the active shape.
     * Returns (fraction along shape perimeter 0f..1f, squared distance to perimeter in px^2).
     */
    private fun projectTouchToShapeFraction(touchX: Float, touchY: Float): Pair<Float, Float> {
        if (cachedPathLength <= 0f) return 0f to Float.MAX_VALUE
        var bestDistSq = Float.MAX_VALUE
        var bestFraction = 0f
        for (i in 0 until sampleCount) {
            val ax = sampleX[i]
            val ay = sampleY[i]
            val bx = sampleX[i + 1]
            val by = sampleY[i + 1]
            val abx = bx - ax
            val aby = by - ay
            val lenSq = abx * abx + aby * aby
            val t = if (lenSq > 1e-4f) {
                (((touchX - ax) * abx + (touchY - ay) * aby) / lenSq).coerceIn(0f, 1f)
            } else {
                0f
            }
            val px = ax + abx * t
            val py = ay + aby * t
            val dx = touchX - px
            val dy = touchY - py
            val dSq = dx * dx + dy * dy
            if (dSq < bestDistSq) {
                bestDistSq = dSq
                bestFraction = ((i + t) / sampleCount.toFloat()).coerceIn(0f, 1f)
            }
        }
        return bestFraction to bestDistSq
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        if (!isScrubbingEnabled || !isBorderProgressMode) return super.onTouchEvent(event)

        val w = width.toFloat()
        val h = height.toFloat()
        ensureBorderPath(w, h)
        val cx = w / 2f
        val cy = h / 2f
        val minDim = min(w, h).coerceAtLeast(1f)

        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                scrubDownX = event.x
                scrubDownY = event.y
                isUserScrubbing = false
                val distFromCenter = hypot((event.x - cx).toDouble(), (event.y - cy).toDouble()).toFloat()
                val (_, distSq) = projectTouchToShapeFraction(event.x, event.y)
                val bandPx = 44f * density
                canScrubFromTouch = distSq <= (bandPx * bandPx) || distFromCenter >= (minDim * 0.22f)
                if (canScrubFromTouch) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                return true
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                if (!canScrubFromTouch) return true
                val dx = event.x - scrubDownX
                val dy = event.y - scrubDownY
                if (!isUserScrubbing) {
                    val moved = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                    if (moved >= touchSlop) {
                        isUserScrubbing = true
                        onScrubStateChangeListener?.invoke(true)
                    } else {
                        return true
                    }
                }
                parent?.requestDisallowInterceptTouchEvent(true)

                val (rawFraction, _) = projectTouchToShapeFraction(event.x, event.y)
                val curFraction = if (max > 0) progress.toFloat() / max.toFloat() else 0f
                val clampedFraction = if (curFraction > 0.7f && rawFraction < 0.3f) {
                    1f
                } else if (curFraction < 0.3f && rawFraction > 0.7f) {
                    0f
                } else {
                    rawFraction
                }

                val newProgress = (clampedFraction * max).toInt().coerceIn(0, max)
                if (newProgress != progress) {
                    progress = newProgress
                    onProgressChangeListener?.invoke(newProgress)
                    invalidate()
                }
                return true
            }
            android.view.MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (isUserScrubbing) {
                    isUserScrubbing = false
                    onScrubStateChangeListener?.invoke(false)
                    invalidate()
                } else {
                    performClick()
                }
                canScrubFromTouch = false
                return true
            }
            android.view.MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                canScrubFromTouch = false
                if (isUserScrubbing) {
                    isUserScrubbing = false
                    onScrubStateChangeListener?.invoke(false)
                    invalidate()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    private fun drawBorderProgress(canvas: Canvas, w: Float, h: Float) {
        ensureBorderPath(w, h)
        if (cachedPathLength <= 0f) return

        val fillPercent = if (max > 0) (progress.toFloat() / max.toFloat()).coerceIn(0f, 1f) else 0f
        val activeLen = cachedPathLength * fillPercent

        val shouldAnimateWave = isBorderWaveActive && !isUserScrubbing && fillPercent > 0.004f && visibility == VISIBLE
        val targetAmplitude = if (shouldAnimateWave) maxBorderWaveAmplitudePx else 0f
        val isAnimating = shouldAnimateWave || abs(currentBorderAmplitudePx - targetAmplitude) > 0.05f

        val now = System.nanoTime()
        val dtSec = if (lastFrameTimeNanos > 0L && isAnimating) {
            ((now - lastFrameTimeNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        } else {
            0.016f
        }
        lastFrameTimeNanos = if (isAnimating) now else 0L

        currentBorderAmplitudePx += (targetAmplitude - currentBorderAmplitudePx) * (14f * dtSec).coerceIn(0.08f, 0.5f)
        if (shouldAnimateWave) {
            val wavelength = computeContourWavelength(cachedPathLength, density)
            borderWavePhasePx = (borderWavePhasePx + (22f * density) * dtSec) % wavelength
        }
        if (isAnimating && visibility == VISIBLE) {
            postInvalidateOnAnimation()
        } else {
            currentBorderAmplitudePx = targetAmplitude
        }

        pathMeasure.setPath(reusableNativePath, false)

        // 1. Inactive contour track (preserving M3E 4dp gap on both ends of active segment)
        if (activeLen <= 0.5f * density) {
            canvas.drawPath(reusableNativePath, trackPaint)
        } else if (activeLen < cachedPathLength - borderTrackGapPx * 2.4f) {
            val inactiveStart = activeLen + borderTrackGapPx
            val inactiveEnd = cachedPathLength - borderTrackGapPx
            if (inactiveEnd > inactiveStart + 1f) {
                segmentPath.rewind()
                pathMeasure.getSegment(inactiveStart, inactiveEnd, segmentPath, true)
                canvas.drawPath(segmentPath, trackPaint)
            }
        }

        // 2. Active contour progress (flat or animated M3E perimeter wave)
        if (activeLen > 0.5f * density) {
            val rampProgress = when {
                fillPercent < 0.05f -> (fillPercent / 0.05f).coerceIn(0f, 1f)
                fillPercent > 0.96f -> ((1f - fillPercent) / 0.04f).coerceIn(0f, 1f)
                else -> 1f
            }
            val effAmp = currentBorderAmplitudePx * rampProgress

            if (effAmp < 0.1f) {
                segmentPath.rewind()
                pathMeasure.getSegment(0f, activeLen, segmentPath, true)
                canvas.drawPath(segmentPath, activeProgressPaint)
            } else {
                drawWavyContourSegment(canvas, activeLen, effAmp)
            }
        }

        // 3. Draggable handle dot on perimeter while paused or scrubbing
        if (isScrubbingEnabled || isUserScrubbing) {
            pathMeasure.getPosTan(activeLen, tempPos, null)
            val dotRadius = if (isUserScrubbing) 5.5f * density else 4.2f * density
            canvas.drawCircle(tempPos[0], tempPos[1], dotRadius + 1.2f * density, thumbHaloPaint)
            canvas.drawCircle(tempPos[0], tempPos[1], dotRadius, thumbPaint)
        }
    }

    private fun drawWavyContourSegment(canvas: Canvas, activeLen: Float, effAmp: Float) {
        val wavelength = computeContourWavelength(cachedPathLength, density)
        val fadeDistance = min(14f * density, activeLen * 0.3f).coerceAtLeast(1f)
        val stepPx = max(2f, 2.0f * density)

        segmentPath.rewind()
        var s = 0f
        var started = false
        while (s <= activeLen) {
            pathMeasure.getPosTan(s, tempPos, tempTan)
            // For CW contour in screen coordinates (Y-down), outward normal is (tanY, -tanX)
            val nx = tempTan[1]
            val ny = -tempTan[0]
            val d1 = min(1f, s / fadeDistance)
            val d2 = min(1f, (activeLen - s) / fadeDistance)
            val damping = min(d1, d2).coerceIn(0f, 1f)
            val wave = sin((2.0 * PI * (s - borderWavePhasePx) / wavelength)).toFloat()
            val offset = effAmp * damping * wave
            val px = tempPos[0] + nx * offset
            val py = tempPos[1] + ny * offset

            if (!started) {
                segmentPath.moveTo(px, py)
                started = true
            } else {
                segmentPath.lineTo(px, py)
            }

            if (s == activeLen) break
            s += stepPx
            if (s > activeLen) s = activeLen
        }
        canvas.drawPath(segmentPath, activeProgressPaint)
    }

    private fun drawM3ELoadingIndicator(canvas: Canvas, w: Float, h: Float) {
        val now = System.nanoTime()
        val dtSec = if (lastFrameTimeNanos > 0L) {
            ((now - lastFrameTimeNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        } else {
            0.016f
        }
        lastFrameTimeNanos = now

        // ~650ms per M3E morph step + smooth continuous rotation
        morphRawProgress += dtSec * 1.55f
        if (morphRawProgress >= 1f) {
            morphRawProgress %= 1f
            currentShapeIndex = nextShapeIndex
            nextShapeIndex = (nextShapeIndex + 1) % shapes.size
            activeMorph = Morph(shapes[currentShapeIndex], shapes[nextShapeIndex])
        }
        val easedMorph = morphInterpolator.getInterpolation(morphRawProgress.coerceIn(0f, 1f))
        rotationDegrees = (rotationDegrees + dtSec * 115f) % 360f

        if (visibility == VISIBLE) {
            postInvalidateOnAnimation()
        }

        val showDeterminateRing = !isIndeterminate && max > 0
        val minDim = min(w, h)
        val shapeRadius = minDim * (if (showDeterminateRing) 0.31f else 0.42f)

        reusableNativePath.rewind()
        val cubics = activeMorph.asCubics(easedMorph)
        var isFirst = true
        cubics.forEach { cubic ->
            if (isFirst) {
                reusableNativePath.moveTo(cubic.anchor0X * shapeRadius, cubic.anchor0Y * shapeRadius)
                isFirst = false
            }
            reusableNativePath.cubicTo(
                cubic.control0X * shapeRadius, cubic.control0Y * shapeRadius,
                cubic.control1X * shapeRadius, cubic.control1Y * shapeRadius,
                cubic.anchor1X * shapeRadius, cubic.anchor1Y * shapeRadius
            )
        }
        reusableNativePath.close()

        val cx = w / 2f
        val cy = h / 2f

        if (showDeterminateRing) {
            val ringRadius = (minDim / 2f) - 2.2f * density
            arcRect.set(cx - ringRadius, cy - ringRadius, cx + ringRadius, cy + ringRadius)
            canvas.drawOval(arcRect, m3eDeterminateTrackPaint)
            val sweep = 360f * (progress.toFloat() / max.toFloat()).coerceIn(0f, 1f)
            if (sweep > 0.5f) {
                canvas.drawArc(arcRect, -90f, sweep, false, m3eDeterminateActivePaint)
            }
        }

        canvas.save()
        canvas.translate(cx, cy)
        // Combine steady rotation with subtle M3E morph-step quarter turn
        canvas.rotate(rotationDegrees + easedMorph * 45f)
        canvas.drawPath(reusableNativePath, m3eShapePaint)
        canvas.restore()
    }

    @Synchronized
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        if (isBorderProgressMode) {
            drawBorderProgress(canvas, w, h)
        } else {
            drawM3ELoadingIndicator(canvas, w, h)
        }
    }

    companion object {
        @JvmStatic
        fun computeContourWavelength(perimeterPx: Float, density: Float): Float {
            if (perimeterPx <= 0f) return 32f * max(1f, density)
            val targetPx = 32f * max(1f, density)
            val waves = max(8, (perimeterPx / targetPx).roundToInt())
            return perimeterPx / waves.toFloat()
        }
    }
}
