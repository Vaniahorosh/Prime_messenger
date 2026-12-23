package com.messenger.prime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.util.AttributeSet
import android.widget.FrameLayout

/**
 * Masks its children (e.g. a top status-bar BlurView) with a smooth vertical gradient:
 * 100% opaque across the status bar / top region, fading smoothly down so ~5% blur
 * remains at the bottom edge.
 */
class TopBlurGradientLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }

    private var solidTopHeightPx: Float = 0f
    private var cachedWidth: Int = -1
    private var cachedHeight: Int = -1
    private var cachedSolidTop: Float = -1f

    /**
     * Sets the height (typically the status bar / cutout top inset) that should remain
     * at full 100% opacity before fading smoothly down to ~5% at the bottom edge.
     */
    fun setSolidTopHeight(px: Int) {
        val clamped = px.coerceAtLeast(0).toFloat()
        if (clamped != solidTopHeightPx) {
            solidTopHeightPx = clamped
            cachedHeight = -1
            invalidate()
        }
    }

    private fun ensureMaskShader(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        if (cachedWidth == w && cachedHeight == h && cachedSolidTop == solidTopHeightPx) return
        cachedWidth = w
        cachedHeight = h
        cachedSolidTop = solidTopHeightPx

        val solidStop = (solidTopHeightPx / h.toFloat()).coerceIn(0.18f, 0.72f)
        val midStop = solidStop + (1f - solidStop) * 0.45f
        val lateStop = solidStop + (1f - solidStop) * 0.78f

        maskPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            h.toFloat(),
            intArrayOf(
                Color.argb(255, 0, 0, 0),
                Color.argb(255, 0, 0, 0),
                Color.argb(156, 0, 0, 0),
                Color.argb(56, 0, 0, 0),
                Color.argb(13, 0, 0, 0) // ~5% residual blur at bottom edge
            ),
            floatArrayOf(0f, solidStop, midStop, lateStop, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun dispatchDraw(canvas: Canvas) {
        val w = width
        val h = height
        if (w <= 0 || h <= 0) {
            super.dispatchDraw(canvas)
            return
        }
        ensureMaskShader(w, h)
        val saveCount = canvas.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), null)
        super.dispatchDraw(canvas)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), maskPaint)
        canvas.restoreToCount(saveCount)
    }
}
