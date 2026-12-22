package com.messenger.prime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Lightweight hardware-accelerated splash animation for Prime Messenger.
 * Renders the 4 canonical logo strokes from ic_prime_statusbar.xml (viewport 486x544)
 * using reusable PathMeasure segments, staggered M3E dot pops, and a clean wordmark reveal.
 * Zero allocations in onDraw, zero shadow layers, single ValueAnimator timeline.
 */
class PrimeSplashView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private companion object {
        const val VIEWPORT_W = 486f
        const val VIEWPORT_H = 544f
        const val STROKE_WIDTH_VP = 41.5f
        const val DOT_RADIUS_VP = 26f
        const val DOT_Y_VP = 210f
        const val TOTAL_DURATION_MS = 1040L
    }

    // Centerline paths matching ic_prime_statusbar.xml geometry (drawn with round cap & join)
    private val strokeMain = Path().apply {
        moveTo(257f, 33.5f)
        lineTo(116f, 33.5f)
        cubicTo(70f, 33.5f, 31.5f, 71f, 31.5f, 117f)
        lineTo(31.5f, 321f)
        cubicTo(31.5f, 326.5f, 33.5f, 331.5f, 37.5f, 335.5f)
        lineTo(121.5f, 417f)
    }

    private val strokeTopRight = Path().apply {
        moveTo(302f, 33.5f)
        lineTo(371f, 33.5f)
        cubicTo(417f, 33.5f, 455.5f, 71f, 455.5f, 117f)
        lineTo(455.5f, 198f)
    }

    private val strokeBottomRight = Path().apply {
        moveTo(444.5f, 256.5f)
        lineTo(327f, 375f)
    }

    private val strokeTail = Path().apply {
        moveTo(286f, 410f)
        lineTo(190f, 505f)
    }

    // Precomputed PathMeasures & reusable segment buffer (zero GC in onDraw)
    private val pmMain = PathMeasure(strokeMain, false)
    private val lenMain = pmMain.length

    private val pmTopRight = PathMeasure(strokeTopRight, false)
    private val lenTopRight = pmTopRight.length

    private val pmBottomRight = PathMeasure(strokeBottomRight, false)
    private val lenBottomRight = pmBottomRight.length

    private val pmTail = PathMeasure(strokeTail, false)
    private val lenTail = pmTail.length

    private val reusableSegment = Path()

    private val isDarkTheme = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private val density = resources.displayMetrics.density

    // Exact brand icon colors from ic_launcher_foreground.xml & ic_launcher_background.xml
    private val iconTealColor = Color.parseColor("#3CAEA3")
    private val iconNavyColor = Color.parseColor("#0F172A")

    private val mainStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = STROKE_WIDTH_VP
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = iconTealColor
    }

    private val tailStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = STROKE_WIDTH_VP
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = iconTealColor
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = iconTealColor
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isDarkTheme) iconTealColor else iconNavyColor
        textSize = 20f * density
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.01f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    // Animation state (updated on single ValueAnimator tick)
    private var mainProgress = 0f
    private var topRightProgress = 0f
    private var bottomRightProgress = 0f
    private var tailProgress = 0f

    private var dot1Scale = 0f
    private var dot2Scale = 0f
    private var dot3Scale = 0f

    private var logoSettleScale = 1f
    private var textAlpha = 0f
    private var textOffsetY = 12f * density

    // M3E emphasized ease-out curve for crisp deceleration & soft spring pop for dots
    private val emphasizedDecel = PathInterpolator(0.05f, 0.7f, 0.1f, 1.0f)
    private val dotSpring = OvershootInterpolator(2.0f)

    private var masterAnimator: ValueAnimator? = null
    private var onAnimationFinished: (() -> Unit)? = null
    private var animationCompleted = false

    fun setOnAnimationFinishedListener(listener: () -> Unit) {
        onAnimationFinished = listener
        if (animationCompleted || PrimeTransitions.areAnimationsDisabled(context)) {
            post { onAnimationFinished?.invoke() }
        }
    }

    init {
        setBackgroundColor(Color.TRANSPARENT)
        startAnimation()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        masterAnimator?.cancel()
        masterAnimator = null
        onAnimationFinished = null
    }

    private fun startAnimation() {
        if (PrimeTransitions.areAnimationsDisabled(context)) {
            applyFinalState()
            animationCompleted = true
            invalidate()
            return
        }

        masterAnimator?.cancel()
        masterAnimator = ValueAnimator.ofFloat(0f, TOTAL_DURATION_MS.toFloat()).apply {
            duration = TOTAL_DURATION_MS
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float

                // 1. Sequential centerline stroke drawing (0ms .. 560ms)
                mainProgress = emphasizedDecel.getInterpolation(segmentProgress(t, 0f, 380f))
                topRightProgress = emphasizedDecel.getInterpolation(segmentProgress(t, 130f, 300f))
                bottomRightProgress = emphasizedDecel.getInterpolation(segmentProgress(t, 260f, 220f))
                tailProgress = emphasizedDecel.getInterpolation(segmentProgress(t, 360f, 220f))

                // 2. Staggered M3E dot spring pops (400ms .. 730ms)
                dot1Scale = dotSpring.getInterpolation(segmentProgress(t, 400f, 180f)).coerceAtLeast(0f)
                dot2Scale = dotSpring.getInterpolation(segmentProgress(t, 475f, 180f)).coerceAtLeast(0f)
                dot3Scale = dotSpring.getInterpolation(segmentProgress(t, 550f, 180f)).coerceAtLeast(0f)

                // 3. Subtle confident settle pulse (580ms .. 840ms)
                val settleT = segmentProgress(t, 580f, 260f)
                logoSettleScale = 1f + 0.032f * sin(settleT * PI.toFloat())

                // 4. Clean wordmark glide-in (520ms .. 820ms)
                val textT = emphasizedDecel.getInterpolation(segmentProgress(t, 520f, 300f))
                textAlpha = textT
                textOffsetY = (1f - textT) * (12f * density)

                invalidate()
            }
            var cancelled = false
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) {
                        applyFinalState()
                        animationCompleted = true
                        invalidate()
                        onAnimationFinished?.invoke()
                    }
                }
            })
            start()
        }
    }

    private fun segmentProgress(timeMs: Float, startMs: Float, durationMs: Float): Float {
        return ((timeMs - startMs) / durationMs).coerceIn(0f, 1f)
    }

    private fun applyFinalState() {
        mainProgress = 1f
        topRightProgress = 1f
        bottomRightProgress = 1f
        tailProgress = 1f
        dot1Scale = 1f
        dot2Scale = 1f
        dot3Scale = 1f
        logoSettleScale = 1f
        textAlpha = 1f
        textOffsetY = 0f
    }

    private fun drawStrokeSegment(
        canvas: Canvas,
        fullPath: Path,
        pm: PathMeasure,
        totalLength: Float,
        progress: Float,
        paint: Paint
    ) {
        if (progress <= 0.001f) return
        paint.alpha = (progress * 4.5f).coerceIn(0f, 1f).let { (it * 255f).toInt() }
        if (progress >= 0.999f) {
            canvas.drawPath(fullPath, paint)
            return
        }
        reusableSegment.rewind()
        pm.getSegment(0f, totalLength * progress, reusableSegment, true)
        canvas.drawPath(reusableSegment, paint)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val logoCenterY = h * 0.5f - (24f * density)
        val targetWidthPx = min(w, h * (VIEWPORT_W / VIEWPORT_H)) * 0.36f
        val targetHeightPx = targetWidthPx * (VIEWPORT_H / VIEWPORT_W)
        val scale = (targetWidthPx / VIEWPORT_W) * logoSettleScale

        canvas.save()
        canvas.translate(w * 0.5f, logoCenterY)
        canvas.scale(scale, scale)
        canvas.translate(-VIEWPORT_W * 0.5f, -VIEWPORT_H * 0.5f)

        drawStrokeSegment(canvas, strokeMain, pmMain, lenMain, mainProgress, mainStrokePaint)
        drawStrokeSegment(canvas, strokeTopRight, pmTopRight, lenTopRight, topRightProgress, mainStrokePaint)
        drawStrokeSegment(canvas, strokeBottomRight, pmBottomRight, lenBottomRight, bottomRightProgress, mainStrokePaint)
        drawStrokeSegment(canvas, strokeTail, pmTail, lenTail, tailProgress, tailStrokePaint)

        if (dot1Scale > 0.001f) {
            dotPaint.alpha = (dot1Scale * 1.4f).coerceIn(0f, 1f).let { (it * 255f).toInt() }
            canvas.drawCircle(161f, DOT_Y_VP, DOT_RADIUS_VP * dot1Scale, dotPaint)
        }
        if (dot2Scale > 0.001f) {
            dotPaint.alpha = (dot2Scale * 1.4f).coerceIn(0f, 1f).let { (it * 255f).toInt() }
            canvas.drawCircle(243f, DOT_Y_VP, DOT_RADIUS_VP * dot2Scale, dotPaint)
        }
        if (dot3Scale > 0.001f) {
            dotPaint.alpha = (dot3Scale * 1.4f).coerceIn(0f, 1f).let { (it * 255f).toInt() }
            canvas.drawCircle(326f, DOT_Y_VP, DOT_RADIUS_VP * dot3Scale, dotPaint)
        }

        canvas.restore()

        if (textAlpha > 0.001f) {
            textPaint.alpha = (textAlpha * 255f).toInt().coerceIn(0, 255)
            val baseTextY = logoCenterY + (targetHeightPx * 0.5f) + (44f * density) + textOffsetY
            canvas.drawText("всегда будь в прайме", w * 0.5f, baseTextY, textPaint)
        }
    }
}
