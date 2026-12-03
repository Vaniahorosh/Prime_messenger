package com.messenger.prime

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Material 3 Expressive Linear Wavy Progress Indicator.
 *
 * Follows M3E specifications:
 *  - Track & active stroke thickness: 4dp, rounded caps
 *  - Animated sine wave on active segment: 3dp max amplitude, 40dp wavelength,
 *    with smooth endpoint damping & ramp at 0% / 100%
 *  - 4dp gap between active wavy segment and flat inactive track
 *  - 4dp end stop indicator dot at the right end of the inactive track
 */
class WavyLinearProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density

    private val trackThicknessPx = 4.0f * density
    private val maxWaveAmplitudePx = 3.0f * density
    private val wavelengthPx = 40.0f * density
    private val trackGapPx = 4.0f * density
    private val stopDotRadiusPx = 2.0f * density

    var max: Int = 100
        set(value) {
            field = value.coerceAtLeast(1)
            targetFraction = (progress.toFloat() / field.toFloat()).coerceIn(0f, 1f)
            invalidate()
        }

    var progress: Int = 0
        set(value) {
            val clamped = value.coerceIn(0, max)
            field = clamped
            targetFraction = (clamped.toFloat() / max.toFloat()).coerceIn(0f, 1f)
            lastFrameTimeNanos = 0L
            invalidate()
        }

    var isIndeterminate: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                lastFrameTimeNanos = 0L
                invalidate()
            }
        }

    var isWaveActive: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                lastFrameTimeNanos = 0L
                invalidate()
            }
        }

    var progressTintList: ColorStateList? = null
        set(value) {
            field = value
            if (value != null) {
                customActiveColor = value.defaultColor
                customInactiveColor = ColorUtils.setAlphaComponent(value.defaultColor, 56)
                customStopDotColor = ColorUtils.setAlphaComponent(value.defaultColor, 140)
            }
            invalidate()
        }

    private var customActiveColor: Int? = null
    private var customInactiveColor: Int? = null
    private var customStopDotColor: Int? = null

    private var targetFraction: Float = 0f
    private var displayedFraction: Float = 0f
    private var currentAmplitude: Float = 0f
    private var wavePhase: Float = 0f
    private var indeterminateOffset: Float = 0f
    private var lastFrameTimeNanos: Long = 0L

    private val paintActive = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = trackThicknessPx
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val paintInactive = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = trackThicknessPx
        strokeCap = Paint.Cap.ROUND
    }

    private val paintStopDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val activePath = Path()
    private val inactivePath = Path()

    init {
        if (attrs != null) {
            val androidNs = "http://schemas.android.com/apk/res/android"
            max = attrs.getAttributeIntValue(androidNs, "max", 100).coerceAtLeast(1)
            progress = attrs.getAttributeIntValue(androidNs, "progress", 0).coerceIn(0, max)
            isIndeterminate = attrs.getAttributeBooleanValue(androidNs, "indeterminate", false)
            displayedFraction = targetFraction
        }
    }

    fun setProgress(value: Int, animate: Boolean) {
        val clamped = value.coerceIn(0, max)
        progress = clamped
        if (!animate) {
            displayedFraction = targetFraction
            invalidate()
        }
    }

    fun setIndicatorColor(color: Int) {
        customActiveColor = color
        customInactiveColor = ColorUtils.setAlphaComponent(color, 56)
        customStopDotColor = ColorUtils.setAlphaComponent(color, 140)
        invalidate()
    }

    fun setTrackColor(color: Int) {
        customInactiveColor = color
        invalidate()
    }

    fun setColors(activeColor: Int, inactiveTrackColor: Int, stopDotColor: Int = ColorUtils.setAlphaComponent(activeColor, 140)) {
        customActiveColor = activeColor
        customInactiveColor = inactiveTrackColor
        customStopDotColor = stopDotColor
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val minHeight = (12 * density).toInt()
        val w = resolveSize((180 * density).toInt(), widthMeasureSpec)
        val h = resolveSize(minHeight, heightMeasureSpec)
        setMeasuredDimension(w, max(minHeight, h))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        lastFrameTimeNanos = 0L
        if (visibility == VISIBLE) {
            postInvalidateOnAnimation()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val usableW = width - paddingLeft - paddingRight
        val usableH = height - paddingTop - paddingBottom
        if (usableW <= 0 || usableH <= 0) return

        val now = System.nanoTime()
        val hasProgress = isIndeterminate || (displayedFraction > 0.005f && displayedFraction < 0.995f)
        val shouldAnimateWave = isWaveActive && hasProgress && visibility == VISIBLE
        val targetAmp = if (shouldAnimateWave) maxWaveAmplitudePx else 0f

        val isAnimating = shouldAnimateWave ||
            abs(displayedFraction - targetFraction) > 0.001f ||
            abs(currentAmplitude - targetAmp) > 0.05f

        val dtSec = if (lastFrameTimeNanos > 0L && isAnimating) {
            ((now - lastFrameTimeNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        } else {
            0.016f
        }
        lastFrameTimeNanos = if (isAnimating) now else 0L

        if (!isIndeterminate) {
            displayedFraction += (targetFraction - displayedFraction) * (16f * dtSec).coerceIn(0.12f, 0.65f)
            if (abs(displayedFraction - targetFraction) < 0.001f) {
                displayedFraction = targetFraction
            }
        } else {
            indeterminateOffset = (indeterminateOffset + 0.65f * dtSec) % 1f
        }

        currentAmplitude += (targetAmp - currentAmplitude) * (14f * dtSec).coerceIn(0.08f, 0.5f)
        if (shouldAnimateWave) {
            wavePhase = (wavePhase + (24f * density) * dtSec) % wavelengthPx
        }

        if (isAnimating && visibility == VISIBLE) {
            postInvalidateOnAnimation()
        } else {
            currentAmplitude = targetAmp
        }

        val activeColor = customActiveColor ?: ColorAccentManager.getCurrentAccentColor(context)
        val inactiveColor = customInactiveColor ?: ColorUtils.setAlphaComponent(activeColor, 56)
        val stopDotColor = customStopDotColor ?: ColorUtils.setAlphaComponent(activeColor, 140)

        paintActive.color = activeColor
        paintInactive.color = inactiveColor
        paintStopDot.color = stopDotColor

        val centerY = paddingTop + usableH / 2f
        val horizontalInset = trackThicknessPx / 2f + 1f * density
        val startX = paddingLeft + horizontalInset
        val endX = width - paddingRight - horizontalInset
        val trackWidth = endX - startX
        if (trackWidth <= 0f) return

        if (isIndeterminate) {
            drawIndeterminate(canvas, startX, endX, centerY, trackWidth)
            return
        }

        val clampedProgress = displayedFraction.coerceIn(0f, 1f)
        val progressEndX = startX + trackWidth * clampedProgress

        // 1. Inactive flat track + M3E 4dp end stop dot
        val inactiveStartX = if (clampedProgress > 0.005f) {
            progressEndX + trackGapPx
        } else {
            startX
        }
        if (inactiveStartX < endX - 0.5f * density) {
            inactivePath.reset()
            inactivePath.moveTo(inactiveStartX, centerY)
            inactivePath.lineTo(endX, centerY)
            canvas.drawPath(inactivePath, paintInactive)
        }
        if (clampedProgress < 0.995f && (endX - progressEndX) > stopDotRadiusPx * 1.4f) {
            canvas.drawCircle(endX, centerY, stopDotRadiusPx, paintStopDot)
        }

        // 2. Active M3E wavy segment
        val activeLen = progressEndX - startX
        if (activeLen > 0.5f * density) {
            val rampProgress = when {
                clampedProgress < 0.06f -> (clampedProgress / 0.06f).coerceIn(0f, 1f)
                clampedProgress > 0.96f -> ((1f - clampedProgress) / 0.04f).coerceIn(0f, 1f)
                else -> 1f
            }
            val effAmp = (currentAmplitude * rampProgress).coerceAtMost(max(0f, (usableH - trackThicknessPx) / 2f))
            drawWavySegment(canvas, startX, progressEndX, centerY, effAmp)
        }
    }

    private fun drawIndeterminate(canvas: Canvas, startX: Float, endX: Float, centerY: Float, trackWidth: Float) {
        val segLen = trackWidth * 0.42f
        val head = startX - segLen + (trackWidth + segLen) * indeterminateOffset
        val segStart = max(startX, head)
        val segEnd = min(endX, head + segLen)

        // Left inactive track
        if (segStart - trackGapPx > startX + 0.5f * density) {
            inactivePath.reset()
            inactivePath.moveTo(startX, centerY)
            inactivePath.lineTo(segStart - trackGapPx, centerY)
            canvas.drawPath(inactivePath, paintInactive)
        }
        // Right inactive track
        if (segEnd + trackGapPx < endX - 0.5f * density) {
            inactivePath.reset()
            inactivePath.moveTo(segEnd + trackGapPx, centerY)
            inactivePath.lineTo(endX, centerY)
            canvas.drawPath(inactivePath, paintInactive)
        }

        if (segEnd - segStart > 1f * density) {
            drawWavySegment(canvas, segStart, segEnd, centerY, currentAmplitude)
        }
    }

    private fun drawWavySegment(canvas: Canvas, segStartX: Float, segEndX: Float, centerY: Float, effAmp: Float) {
        activePath.reset()
        val len = segEndX - segStartX
        if (effAmp < 0.1f || len < 4f * density) {
            activePath.moveTo(segStartX, centerY)
            activePath.lineTo(segEndX, centerY)
            canvas.drawPath(activePath, paintActive)
            return
        }

        val fadeDistance = min(10f * density, len * 0.35f).coerceAtLeast(1f)
        val stepX = 1.5f * density
        var currX = segStartX
        while (currX <= segEndX) {
            val d1 = min(1f, (currX - segStartX) / fadeDistance)
            val d2 = min(1f, (segEndX - currX) / fadeDistance)
            val damping = min(d1, d2).coerceIn(0f, 1f)
            val sineVal = sin((2.0 * PI * (currX - wavePhase) / wavelengthPx)).toFloat()
            val currY = centerY + (effAmp * damping * sineVal)
            if (currX == segStartX) {
                activePath.moveTo(currX, currY)
            } else {
                activePath.lineTo(currX, currY)
            }
            if (currX == segEndX) break
            currX += stepX
            if (currX > segEndX) currX = segEndX
        }
        canvas.drawPath(activePath, paintActive)
    }
}
