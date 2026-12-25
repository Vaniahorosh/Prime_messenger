package com.messenger.prime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.util.Property
import android.widget.FrameLayout
import androidx.core.graphics.withClip

/**
 * Container that clips its child views (e.g. avatar photo or initials) directly inside a
 * rotatable Material 3 Expressive shape path while keeping the child content completely stationary.
 */
class AvatarFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    companion object {
        @JvmField
        val FRAME_ROTATION: Property<AvatarFrameLayout, Float> =
            object : Property<AvatarFrameLayout, Float>(Float::class.java, "frameRotation") {
                override fun get(view: AvatarFrameLayout): Float = view.frameRotation

                override fun set(view: AvatarFrameLayout, value: Float) {
                    view.frameRotation = value
                }
            }
    }

    private var frameKey: String = AvatarFrameHelper.DEFAULT_FRAME_KEY
    private var passthrough: Boolean = false
    private var expandToSquareFraction: Float = 0f
    private var collapseCircleFraction: Float = 0f

    // Strict per-shape geometry measured from the actual frame path (view coordinates).
    private var shapeMinRadius = 0f
    private var shapeMaxRadius = 0f
    private var coverScale = 1f

    val shapeCenterX: Float
        get() = width * 0.5f
    val shapeCenterY: Float
        get() = height * 0.5f

    /**
     * Exact live radius (in local view px) of the collapsing circle mask used in [dispatchDraw].
     * Accounts for the active M3E frame silhouette's inscribed/circumscribed radii and stroke width.
     */
    fun getCollapseCircleRadius(fraction: Float = collapseCircleFraction): Float {
        if (width <= 0 || height <= 0) return 0f
        if (passthrough) return minOf(width, height) * 0.5f
        ensurePaths(width, height)
        if (shapeMaxRadius <= 0f) return minOf(width, height) * 0.5f
        val clamped = fraction.coerceIn(0f, 1f)
        return (shapeMaxRadius + (shapeMinRadius - shapeMaxRadius) * clamped).coerceAtLeast(0.5f)
    }

    fun setCollapseCircleFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (collapseCircleFraction == clamped) return
        collapseCircleFraction = clamped
        invalidate()
    }

    var frameRotation: Float = 0f
        set(value) {
            if (field == value) return
            field = value
            if (!passthrough && width > 0 && height > 0 && !basePath.isEmpty) {
                updateRotatedPath(width / 2f, height / 2f)
                invalidate()
            }
        }

    private val bgFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.TRANSPARENT
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.TRANSPARENT
        strokeWidth = 0f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val basePath = Path()
    private val drawPath = Path()
    private val circleClipPath = Path()
    private val rotMatrix = Matrix()

    private var cachedWidth = -1
    private var cachedHeight = -1
    private var cachedKey: String? = null
    private var cachedStrokeWidth = -1f

    init {
        setWillNotDraw(false)
    }

    fun setPassthrough(enabled: Boolean) {
        if (passthrough == enabled) return
        passthrough = enabled
        if (enabled) {
            frameRotation = 0f
        }
        invalidate()
    }

    /**
     * Smoothly transitions any M3E frame shape into a full rounded square (0f = original frame,
     * 1f = fully opened rounded square clipped by the parent photoCard outline).
     * Zero allocations per frame.
     */
    fun setExpandToSquareFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (expandToSquareFraction == clamped) return
        expandToSquareFraction = clamped
        if (!passthrough && width > 0 && height > 0 && !basePath.isEmpty) {
            updateRotatedPath(width / 2f, height / 2f)
        }
        invalidate()
    }

    fun setFrameStyle(
        frameKey: String,
        strokeColor: Int,
        strokeWidthPx: Float,
        fillColor: Int = Color.TRANSPARENT
    ) {
        val resolved = AvatarFrameHelper.resolveOption(frameKey).key
        var changed = false
        if (this.frameKey != resolved) {
            this.frameKey = resolved
            cachedKey = null
            changed = true
        }
        if (strokePaint.color != strokeColor) {
            strokePaint.color = strokeColor
            changed = true
        }
        if (strokePaint.strokeWidth != strokeWidthPx) {
            strokePaint.strokeWidth = strokeWidthPx
            cachedStrokeWidth = -1f
            changed = true
        }
        if (bgFillPaint.color != fillColor) {
            bgFillPaint.color = fillColor
            changed = true
        }
        if (changed) {
            invalidate()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        ensurePaths(w, h)
    }

    private val circleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.TRANSPARENT
        strokeWidth = 0f
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (passthrough || expandToSquareFraction >= 0.999f) {
            super.dispatchDraw(canvas)
            return
        }
        ensurePaths(width, height)
        if (drawPath.isEmpty) {
            super.dispatchDraw(canvas)
            return
        }

        val cx = width * 0.5f
        val cy = height * 0.5f
        val useCircleClip = collapseCircleFraction > 0.001f && shapeMaxRadius > 0f
        val circleRadius = if (useCircleClip) {
            (shapeMaxRadius + (shapeMinRadius - shapeMaxRadius) * collapseCircleFraction).coerceAtLeast(0.5f)
        } else {
            0f
        }

        if (useCircleClip) {
            circleClipPath.rewind()
            circleClipPath.addCircle(cx, cy, circleRadius, Path.Direction.CW)
        }

        canvas.withClip(drawPath) {
            if (useCircleClip) {
                clipPath(circleClipPath)
            }
            if (Color.alpha(bgFillPaint.color) > 0) {
                drawPath(drawPath, bgFillPaint)
            }
            super.dispatchDraw(this)
        }

        val strokeAlphaFactor = (1f - expandToSquareFraction * 1.45f).coerceIn(0f, 1f)
        if (strokePaint.strokeWidth > 0f && Color.alpha(strokePaint.color) > 0 && strokeAlphaFactor > 0.01f) {
            val origAlpha = strokePaint.alpha
            if (useCircleClip) {
                // Smoothly crossfade from the original shape outline to the collapsing circle ring
                // so no petal/corner stroke ever sticks out outside the shrinking circle.
                val shapeStrokeAlpha = (origAlpha * strokeAlphaFactor * (1f - collapseCircleFraction)).toInt()
                if (shapeStrokeAlpha > 2) {
                    canvas.withClip(circleClipPath) {
                        strokePaint.alpha = shapeStrokeAlpha
                        drawPath(drawPath, strokePaint)
                    }
                }
                val ringAlpha = (origAlpha * strokeAlphaFactor * collapseCircleFraction).toInt()
                if (ringAlpha > 2) {
                    circleStrokePaint.color = strokePaint.color
                    circleStrokePaint.strokeWidth = strokePaint.strokeWidth
                    circleStrokePaint.alpha = ringAlpha
                    canvas.drawCircle(cx, cy, circleRadius, circleStrokePaint)
                }
            } else {
                strokePaint.alpha = (origAlpha * strokeAlphaFactor).toInt()
                canvas.drawPath(drawPath, strokePaint)
            }
            strokePaint.alpha = origAlpha
        }
    }

    private fun ensurePaths(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val strokeW = strokePaint.strokeWidth
        if (cachedWidth != w || cachedHeight != h || cachedKey != frameKey || cachedStrokeWidth != strokeW) {
            cachedWidth = w
            cachedHeight = h
            cachedKey = frameKey
            cachedStrokeWidth = strokeW
            AvatarFrameHelper.buildNormalizedPath(
                outPath = basePath,
                frameKey = frameKey,
                cx = w / 2f,
                cy = h / 2f,
                minSide = minOf(w, h).toFloat(),
                strokeW = strokeW
            )
            val radial = AvatarFrameHelper.measureRadialRange(basePath, w / 2f, h / 2f)
            shapeMinRadius = radial[0].coerceAtLeast(1f)
            shapeMaxRadius = radial[1].coerceAtLeast(shapeMinRadius)
            coverScale = ((kotlin.math.hypot(w / 2f, h / 2f) + 0.5f) / shapeMinRadius).coerceAtLeast(1f)
            updateRotatedPath(w / 2f, h / 2f)
        }
    }

    private fun updateRotatedPath(cx: Float, cy: Float) {
        drawPath.rewind()
        if (basePath.isEmpty) return
        val s = 1f + (coverScale - 1f) * expandToSquareFraction
        if (frameRotation == 0f && expandToSquareFraction <= 0.001f) {
            drawPath.addPath(basePath)
        } else {
            rotMatrix.reset()
            rotMatrix.postRotate(frameRotation * (1f - expandToSquareFraction), cx, cy)
            if (s != 1f) {
                rotMatrix.postScale(s, s, cx, cy)
            }
            basePath.transform(rotMatrix, drawPath)
        }
    }
}
