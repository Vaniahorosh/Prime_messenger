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
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Official Material 3 Expressive Wavy Progress Indicator / Slider for Voice Messages.
 *
 * Specifications:
 *  - Active track: 4dp stroke; smooth 3dp amplitude, 40dp wavelength sine wave when playing
 *    with endpoint amplitude ramp/damping; morphs smoothly to flat 0dp when paused or scrubbing.
 *  - Handle: M3E vertical pill (4dp wide x 20dp tall, morphing to 2.5dp x 24dp when scrubbing)
 *    with a 4dp gap on both sides separating the handle from active and inactive tracks.
 *  - Unplayed track: 4dp straight rounded track with a 4dp end stop indicator dot.
 */
class VoiceMessageItemView @JvmOverloads constructor(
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
    private val idleHandleHeightPx = 20.0f * density
    private val pressedHandleHeightPx = 24.0f * density

    private val paintActive = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = trackThicknessPx
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val paintInactive = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = trackThicknessPx
        strokeCap = Paint.Cap.ROUND
    }

    private val paintStopDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#80FFFFFF")
        style = Paint.Style.FILL
    }

    private val paintThumb = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val activePath = Path()
    private val inactivePath = Path()
    private val thumbRect = RectF()

    private var progress: Float = 0f
    private var cachedActiveColor: Int = ColorAccentManager.getCurrentAccentColor(context)
    private var cachedStopDotColor: Int = Color.parseColor("#80FFFFFF")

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
    private var isUserScrubbing: Boolean = false

    var isScrubbingEnabled: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                if (!value && isUserScrubbing) {
                    isUserScrubbing = false
                    onScrubStateChangeListener?.invoke(false)
                }
                lastFrameTimeNanos = 0L
                invalidate()
            }
        }

    var onSeekListener: ((Float) -> Unit)? = null
    var onScrubProgressListener: ((Float) -> Unit)? = null
    var onScrubStateChangeListener: ((Boolean) -> Unit)? = null

    init {
        paintActive.color = cachedActiveColor
        paintThumb.color = cachedActiveColor
    }

    fun isScrubbing(): Boolean = isUserScrubbing

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        paintActive.color = cachedActiveColor
        paintThumb.color = cachedActiveColor
    }

    fun setBubbleTheme(isOutgoing: Boolean, isDark: Boolean, accentColor: Int, onAccentColor: Int) {
        if (isOutgoing) {
            cachedActiveColor = onAccentColor
            paintInactive.color = ColorUtils.setAlphaComponent(onAccentColor, 82)
            cachedStopDotColor = ColorUtils.setAlphaComponent(onAccentColor, 150)
        } else {
            cachedActiveColor = accentColor
            if (isDark) {
                paintInactive.color = Color.parseColor("#47FFFFFF")
                cachedStopDotColor = Color.parseColor("#8CFFFFFF")
            } else {
                paintInactive.color = Color.parseColor("#2E0F172A")
                cachedStopDotColor = Color.parseColor("#660F172A")
            }
        }
        paintActive.color = cachedActiveColor
        paintThumb.color = cachedActiveColor
        paintStopDot.color = cachedStopDotColor
        invalidate()
    }

    fun setWaveform(amps: List<Int>?) {
        if (isAttachedToWindow) {
            invalidate()
        }
    }

    @JvmOverloads
    fun setProgress(prog: Float, fromUser: Boolean = false) {
        if (isUserScrubbing && !fromUser) return
        val clamped = prog.coerceIn(0f, 1f)
        if (abs(progress - clamped) > 0.0005f || clamped == 0f || clamped == 1f) {
            progress = clamped
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val usableWidth = width - paddingLeft - paddingRight
        val usableHeight = height - paddingTop - paddingBottom
        if (usableWidth <= 0 || usableHeight <= 0) return

        val now = System.nanoTime()
        val shouldAnimateWave = isPlaying && !isUserScrubbing
        val targetAmplitude = if (shouldAnimateWave) maxWaveAmplitudePx else 0f
        val targetScrubMorph = if (isUserScrubbing) 1f else 0f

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

        val centerY = paddingTop + usableHeight / 2f
        val horizontalInset = maxOf(idleHandleWidthPx / 2f, stopDotRadiusPx) + 2f * density
        val startX = paddingLeft + horizontalInset
        val endX = width - paddingRight - horizontalInset
        val trackWidth = endX - startX
        if (trackWidth <= 0f) return

        val clampedProgress = progress.coerceIn(0f, 1f)
        val handleX = startX + trackWidth * clampedProgress
        val showHandle = isUserScrubbing || isScrubbingEnabled || isPlaying || clampedProgress > 0.005f

        val handleW = idleHandleWidthPx + (pressedHandleWidthPx - idleHandleWidthPx) * scrubMorphFraction
        val handleH = (idleHandleHeightPx + (pressedHandleHeightPx - idleHandleHeightPx) * scrubMorphFraction)
            .coerceAtMost(usableHeight.toFloat())
        val handleHalfW = handleW / 2f

        val activeEndX = if (showHandle) (handleX - handleHalfW - trackGapPx) else handleX
        val inactiveStartX = if (showHandle) (handleX + handleHalfW + trackGapPx) else handleX

        // 1. Inactive Track Line + 4dp End Stop Indicator
        if (inactiveStartX < endX - 0.5f * density) {
            inactivePath.reset()
            inactivePath.moveTo(inactiveStartX, centerY)
            inactivePath.lineTo(endX, centerY)
            canvas.drawPath(inactivePath, paintInactive)
        }
        paintStopDot.color = cachedStopDotColor
        if (!showHandle || endX - (handleX + handleHalfW) > stopDotRadiusPx * 1.5f) {
            canvas.drawCircle(endX, centerY, stopDotRadiusPx, paintStopDot)
        }

        // 2. Active M3E Wavy Segment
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
        if (showHandle) {
            paintThumb.color = cachedActiveColor
            thumbRect.set(
                handleX - handleHalfW,
                centerY - handleH / 2f,
                handleX + handleHalfW,
                centerY + handleH / 2f
            )
            canvas.drawRoundRect(thumbRect, handleHalfW, handleHalfW, paintThumb)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isScrubbingEnabled || (onSeekListener == null && onScrubProgressListener == null && onScrubStateChangeListener == null)) {
            return super.onTouchEvent(event)
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                isUserScrubbing = true
                lastFrameTimeNanos = 0L
                onScrubStateChangeListener?.invoke(true)
                handleTouchProgress(event.x, isCommit = false)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                handleTouchProgress(event.x, isCommit = false)
                return true
            }
            MotionEvent.ACTION_UP -> {
                handleTouchProgress(event.x, isCommit = true)
                isUserScrubbing = false
                lastFrameTimeNanos = 0L
                parent?.requestDisallowInterceptTouchEvent(false)
                onScrubStateChangeListener?.invoke(false)
                invalidate()
                performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isUserScrubbing = false
                lastFrameTimeNanos = 0L
                parent?.requestDisallowInterceptTouchEvent(false)
                onScrubStateChangeListener?.invoke(false)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleTouchProgress(eventX: Float, isCommit: Boolean) {
        val usableWidth = width - paddingLeft - paddingRight
        if (usableWidth > 0) {
            val horizontalInset = maxOf(idleHandleWidthPx / 2f, stopDotRadiusPx) + 2f * density
            val startX = paddingLeft + horizontalInset
            val endX = width - paddingRight - horizontalInset
            val activeWidth = endX - startX
            if (activeWidth > 0f) {
                val tapX = (eventX - startX).coerceIn(0f, activeWidth)
                val tapProgress = (tapX / activeWidth).coerceIn(0f, 1f)
                setProgress(tapProgress, fromUser = true)
                if (isCommit) {
                    onSeekListener?.invoke(tapProgress)
                } else {
                    onScrubProgressListener?.invoke(tapProgress)
                }
            }
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
