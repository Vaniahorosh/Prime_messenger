package com.messenger.prime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Material 3 Expressive Wavy SeekBar / Slider.
 *
 * Follows Material 3 Expressive specifications:
 *  - Active track: 4dp stroke; smooth 3dp amplitude, 40dp wavelength sine wave when playing
 *    with endpoint amplitude ramp/damping, morphing to 0dp (flat line) when paused or scrubbing.
 *  - Handle: M3E vertical pill (4dp wide x 24dp tall idle, compressing to 2.5dp x 28dp when scrubbing)
 *    with a 4dp gap on both sides separating the handle from active and inactive tracks.
 *  - Inactive track: 4dp flat rounded track with a 4dp end stop indicator dot.
 */
class WavySeekBar @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density

    private val trackThicknessPx = 4.0f * density
    private val maxWaveAmplitudePx = 3.0f * density
    private val wavelengthPx = 40.0f * density
    private val trackGapPx = 4.0f * density
    private val stopDotRadiusPx = 2.0f * density
    private val idleHandleWidthPx = 4.0f * density
    private val pressedHandleWidthPx = 2.5f * density
    private val idleHandleHeightPx = 24.0f * density
    private val pressedHandleHeightPx = 28.0f * density

    private var customActiveColor: Int? = null
    private var customInactiveColor: Int = Color.parseColor("#47FFFFFF")
    private var customStopDotColor: Int = Color.parseColor("#80FFFFFF")

    private val paintActive = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = trackThicknessPx
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val paintInactive = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = customInactiveColor
        style = Paint.Style.STROKE
        strokeWidth = trackThicknessPx
        strokeCap = Paint.Cap.ROUND
    }

    private val paintStopDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = customStopDotColor
        style = Paint.Style.FILL
    }

    private val paintThumb = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val activePath = Path()
    private val inactivePath = Path()
    private val thumbRect = RectF()

    private var progress: Float = 0f

    var isScrubbing: Boolean = false
        private set

    var isPlaying: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                lastFrameTimeNanos = 0L
                invalidate()
            }
        }

    private var wavePhase: Float = 0f
    private var currentAmplitude: Float = 0f
    private var scrubMorphFraction: Float = 0f
    private var lastFrameTimeNanos: Long = 0L

    var onSeekListener: ((Float) -> Unit)? = null
    var onScrubProgressListener: ((Float) -> Unit)? = null
    var onScrubStateChangeListener: ((Boolean) -> Unit)? = null

    fun setColors(activeColor: Int, inactiveTrackColor: Int, stopDotColor: Int = inactiveTrackColor) {
        customActiveColor = activeColor
        customInactiveColor = inactiveTrackColor
        customStopDotColor = stopDotColor
        invalidate()
    }

    fun setProgress(prog: Float) {
        if (!isScrubbing) {
            val clamped = prog.coerceIn(0f, 1f)
            if (abs(progress - clamped) > 0.0005f || clamped == 0f || clamped == 1f) {
                progress = clamped
                invalidate()
            }
        }
    }

    fun forceProgress(prog: Float) {
        progress = prog.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val minHeight = (40 * density).toInt()
        val h = resolveSize(minHeight, heightMeasureSpec)
        val w = resolveSize((200 * density).toInt(), widthMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val usableWidth = width - paddingLeft - paddingRight
        val usableHeight = height - paddingTop - paddingBottom
        if (usableWidth <= 0 || usableHeight <= 0) return

        val now = System.nanoTime()
        val shouldAnimateWave = isPlaying && !isScrubbing
        val targetAmplitude = if (shouldAnimateWave) maxWaveAmplitudePx else 0f
        val targetScrubMorph = if (isScrubbing) 1f else 0f

        val isAnimating = shouldAnimateWave ||
            abs(currentAmplitude - targetAmplitude) > 0.05f ||
            abs(scrubMorphFraction - targetScrubMorph) > 0.01f

        val dtSec = if (lastFrameTimeNanos > 0L && isAnimating) {
            ((now - lastFrameTimeNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        } else {
            0.016f
        }
        lastFrameTimeNanos = if (isAnimating) now else 0L

        currentAmplitude += (targetAmplitude - currentAmplitude) * (14f * dtSec).coerceIn(0.08f, 0.5f)
        scrubMorphFraction += (targetScrubMorph - scrubMorphFraction) * (18f * dtSec).coerceIn(0.1f, 0.6f)

        if (shouldAnimateWave) {
            wavePhase = (wavePhase + (22f * density) * dtSec) % wavelengthPx
        }

        if (isAnimating) {
            postInvalidateOnAnimation()
        } else {
            currentAmplitude = targetAmplitude
            scrubMorphFraction = targetScrubMorph
        }

        val activeColor = customActiveColor ?: ColorAccentManager.getCurrentAccentColor(context)
        paintActive.color = activeColor
        paintThumb.color = activeColor
        paintInactive.color = customInactiveColor
        paintStopDot.color = customStopDotColor

        val centerY = paddingTop + usableHeight / 2f
        val horizontalInset = maxOf(idleHandleWidthPx / 2f, stopDotRadiusPx) + 2f * density
        val startX = paddingLeft + horizontalInset
        val endX = width - paddingRight - horizontalInset
        val trackWidth = endX - startX
        if (trackWidth <= 0f) return

        val clampedProgress = progress.coerceIn(0f, 1f)
        val handleX = startX + trackWidth * clampedProgress

        val handleW = idleHandleWidthPx + (pressedHandleWidthPx - idleHandleWidthPx) * scrubMorphFraction
        val handleH = (idleHandleHeightPx + (pressedHandleHeightPx - idleHandleHeightPx) * scrubMorphFraction)
            .coerceAtMost(usableHeight.toFloat())
        val handleHalfW = handleW / 2f

        // 1. Inactive Track Line (with M3E gap after pill handle) + 4dp Stop Indicator
        val inactiveStartX = handleX + handleHalfW + trackGapPx
        if (inactiveStartX < endX - 0.5f * density) {
            inactivePath.reset()
            inactivePath.moveTo(inactiveStartX, centerY)
            inactivePath.lineTo(endX, centerY)
            canvas.drawPath(inactivePath, paintInactive)
        }
        if (endX - (handleX + handleHalfW) > stopDotRadiusPx * 1.5f) {
            canvas.drawCircle(endX, centerY, stopDotRadiusPx, paintStopDot)
        }

        // 2. Active M3E Wavy Segment (with M3E gap before pill handle)
        val activeEndX = handleX - handleHalfW - trackGapPx
        val playedLength = activeEndX - startX
        if (playedLength > 0.5f * density) {
            activePath.reset()
            val rampProgress = when {
                clampedProgress < 0.08f -> (clampedProgress / 0.08f).coerceIn(0f, 1f)
                clampedProgress > 0.96f -> ((1f - clampedProgress) / 0.04f).coerceIn(0f, 1f)
                else -> 1f
            }
            val effectiveAmplitude = currentAmplitude * rampProgress
            val fadeDistance = min(12f * density, playedLength * 0.35f).coerceAtLeast(1f)

            if (effectiveAmplitude < 0.1f) {
                activePath.moveTo(startX, centerY)
                activePath.lineTo(activeEndX, centerY)
            } else {
                val stepX = 1.5f * density
                var currX = startX
                while (currX <= activeEndX) {
                    val d1 = min(1f, (currX - startX) / fadeDistance)
                    val d2 = min(1f, (activeEndX - currX) / fadeDistance)
                    val damping = min(d1, d2).coerceIn(0f, 1f)

                    val sineVal = sin((2.0 * PI * (currX - wavePhase) / wavelengthPx)).toFloat()
                    val currY = centerY + (effectiveAmplitude * damping * sineVal)

                    if (currX == startX) {
                        activePath.moveTo(currX, currY)
                    } else {
                        activePath.lineTo(currX, currY)
                    }

                    if (currX == activeEndX) break
                    currX += stepX
                    if (currX > activeEndX) currX = activeEndX
                }
            }
            canvas.drawPath(activePath, paintActive)
        }

        // 3. M3E Vertical Pill Handle ("таблетка")
        thumbRect.set(
            handleX - handleHalfW,
            centerY - handleH / 2f,
            handleX + handleHalfW,
            centerY + handleH / 2f
        )
        canvas.drawRoundRect(thumbRect, handleHalfW, handleHalfW, paintThumb)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val horizontalInset = maxOf(idleHandleWidthPx / 2f, stopDotRadiusPx) + 2f * density
        val startX = paddingLeft + horizontalInset
        val endX = width - paddingRight - horizontalInset
        val trackWidth = endX - startX

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isScrubbing = true
                parent?.requestDisallowInterceptTouchEvent(true)
                onScrubStateChangeListener?.invoke(true)
                if (trackWidth > 0f) {
                    val tapX = (event.x - startX).coerceIn(0f, trackWidth)
                    val newProgress = (tapX / trackWidth).coerceIn(0f, 1f)
                    progress = newProgress
                    invalidate()
                    onScrubProgressListener?.invoke(newProgress)
                    onSeekListener?.invoke(newProgress)
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (trackWidth > 0f) {
                    val tapX = (event.x - startX).coerceIn(0f, trackWidth)
                    val newProgress = (tapX / trackWidth).coerceIn(0f, 1f)
                    progress = newProgress
                    invalidate()
                    onScrubProgressListener?.invoke(newProgress)
                    onSeekListener?.invoke(newProgress)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isScrubbing = false
                parent?.requestDisallowInterceptTouchEvent(false)
                onScrubStateChangeListener?.invoke(false)
                invalidate()
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
