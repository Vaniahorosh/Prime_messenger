package com.messenger.prime

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Path as AndroidPath
import android.util.AttributeSet
import android.view.animation.LinearInterpolator
import android.widget.ProgressBar
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Custom Loading View that replaces standard ProgressBar.
 * Supports both spinning/water filling morphing shapes AND border frame progress mode.
 */
class PrimeWaterLoadingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.progressBarStyleHorizontal
) : ProgressBar(context, attrs, defStyleAttr) {

    var isBorderProgressMode: Boolean = false
        set(value) {
            field = value
            if (value && !isIndeterminate) {
                animator?.cancel()
                animator = null
            } else if (visibility == VISIBLE) {
                startAnimation()
            }
            invalidate()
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
    private val touchSlop = android.view.ViewConfiguration.get(context).scaledTouchSlop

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

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = Color.parseColor("#154B87")
    }

    private val waterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#42A5F5")
    }

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * resources.displayMetrics.density
        color = Color.parseColor("#40FFFFFF")
    }

    private val activeProgressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f * resources.displayMetrics.density
        color = Color.parseColor("#00E676")
        strokeCap = Paint.Cap.ROUND
    }

    private val thumbHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#00E676")
    }

    private val reusableNativePath = AndroidPath()
    private val waterPath = AndroidPath()
    private val pathMeasure = PathMeasure()
    private val segmentPath = AndroidPath()

    private val sampleCount = 240
    private val sampleX = FloatArray(sampleCount + 1)
    private val sampleY = FloatArray(sampleCount + 1)
    private var cachedPathW = 0f
    private var cachedPathH = 0f
    private var cachedPathShape = ""
    private var cachedPathLength = 0f
    private val tempPos = FloatArray(2)

    private var morphProgress = 0f
    private var rotationDegrees = 0f
    private var waveOffset = 0f

    private var animator: ValueAnimator? = null

    // Shapes
    private val shapes = listOf(
        RoundedPolygon.star(numVerticesPerRadius = 4, innerRadius = 0.35f, rounding = CornerRounding(0.25f)),
        RoundedPolygon.star(numVerticesPerRadius = 8, innerRadius = 0.75f, rounding = CornerRounding(0.35f)),
        RoundedPolygon.star(numVerticesPerRadius = 5, innerRadius = 0.50f, rounding = CornerRounding(0.3f)),
        RoundedPolygon.star(numVerticesPerRadius = 6, innerRadius = 0.82f, rounding = CornerRounding(0.4f)),
        RoundedPolygon.star(numVerticesPerRadius = 3, innerRadius = 0.5f, rounding = CornerRounding(0.3f)),
        RoundedPolygon.star(numVerticesPerRadius = 4, innerRadius = 0.8f, rounding = CornerRounding(0.2f))
    )

    private var currentShapeIndex = 0
    private var nextShapeIndex = 1
    private var activeMorph = Morph(shapes[0], shapes[1])

    init {
        progressDrawable = null
    }

    fun setIndicatorColor(color: Int) {
        strokePaint.color = color
        activeProgressPaint.color = color
        thumbPaint.color = color
        invalidate()
    }

    fun setWaterColor(color: Int) {
        waterPaint.color = color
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

    private fun startAnimation() {
        if (isBorderProgressMode && !isIndeterminate) {
            animator?.cancel()
            animator = null
            return
        }
        if (animator?.isStarted == true) return
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 10000
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                if (!isBorderProgressMode) {
                    morphProgress += 0.015f
                    if (morphProgress >= 1f) {
                        morphProgress = 0f
                        currentShapeIndex = nextShapeIndex
                        nextShapeIndex = Random.nextInt(shapes.size)
                        while (nextShapeIndex == currentShapeIndex) {
                            nextShapeIndex = Random.nextInt(shapes.size)
                        }
                        activeMorph = Morph(shapes[currentShapeIndex], shapes[nextShapeIndex])
                    }

                    rotationDegrees += 1.5f
                    waveOffset += 0.05f
                }
                invalidate()
            }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (visibility == VISIBLE) {
            startAnimation()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
        animator = null
    }

    override fun onVisibilityChanged(changedView: android.view.View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) {
            startAnimation()
        } else {
            animator?.cancel()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredSize = (48 * resources.displayMetrics.density).toInt()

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
        val density = resources.displayMetrics.density
        val strokeInset = 5.5f * density
        val radius = (min(w, h) / 2f) - strokeInset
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
        val density = resources.displayMetrics.density

        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                scrubDownX = event.x
                scrubDownY = event.y
                isUserScrubbing = false
                val distFromCenter = kotlin.math.hypot((event.x - cx).toDouble(), (event.y - cy).toDouble()).toFloat()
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
                    val moved = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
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

        // Track frame
        canvas.drawPath(reusableNativePath, trackPaint)

        // Active perimeter progress
        pathMeasure.setPath(reusableNativePath, false)
        val fillPercent = if (max > 0) (progress.toFloat() / max.toFloat()).coerceIn(0f, 1f) else 0f

        segmentPath.rewind()
        pathMeasure.getSegment(0f, cachedPathLength * fillPercent, segmentPath, true)
        canvas.drawPath(segmentPath, activeProgressPaint)

        // Show draggable perimeter handle on the shape's contour while paused or scrubbing
        if (isScrubbingEnabled || isUserScrubbing) {
            val density = resources.displayMetrics.density
            pathMeasure.getPosTan(cachedPathLength * fillPercent, tempPos, null)
            val dotRadius = if (isUserScrubbing) 5.5f * density else 4.2f * density
            canvas.drawCircle(tempPos[0], tempPos[1], dotRadius + 1.2f * density, thumbHaloPaint)
            canvas.drawCircle(tempPos[0], tempPos[1], dotRadius, thumbPaint)
        }
    }

    @Synchronized
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        if (isBorderProgressMode) {
            drawBorderProgress(canvas, w, h)
            return
        }

        val radius = min(w, h) * 0.45f

        reusableNativePath.rewind()
        val cubics = activeMorph.asCubics(morphProgress)
        var isFirst = true
        cubics.forEach { cubic ->
            if (isFirst) {
                reusableNativePath.moveTo(cubic.anchor0X * radius, cubic.anchor0Y * radius)
                isFirst = false
            }
            reusableNativePath.cubicTo(
                cubic.control0X * radius, cubic.control0Y * radius,
                cubic.control1X * radius, cubic.control1Y * radius,
                cubic.anchor1X * radius, cubic.anchor1Y * radius
            )
        }
        reusableNativePath.close()

        canvas.save()
        canvas.translate(w / 2f, h / 2f)
        canvas.rotate(rotationDegrees)

        canvas.drawPath(reusableNativePath, strokePaint)
        canvas.clipPath(reusableNativePath)

        val fillPercentage = if (isIndeterminate) {
            0.5f + 0.1f * sin(waveOffset * 3f)
        } else {
            if (max > 0) progress.toFloat() / max.toFloat() else 0f
        }

        val waterY = radius - (radius * 2 * fillPercentage)

        waterPath.rewind()
        waterPath.moveTo(-radius * 1.5f, waterY)

        val waveAmplitude = radius * 0.15f
        val waveFrequency = 1.5f / radius
        var x = -radius * 1.5f
        while (x <= radius * 1.5f) {
            val y = waterY + waveAmplitude * sin((x + waveOffset * radius * 0.5f) * waveFrequency)
            waterPath.lineTo(x, y)
            x += 10f
        }
        waterPath.lineTo(radius * 1.5f, radius * 1.5f)
        waterPath.lineTo(-radius * 1.5f, radius * 1.5f)
        waterPath.close()

        canvas.rotate(-rotationDegrees)
        canvas.drawPath(waterPath, waterPaint)

        canvas.restore()
    }
}
