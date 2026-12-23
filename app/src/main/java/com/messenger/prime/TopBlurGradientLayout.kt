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
 * Masks its children (e.g. a status-bar or navigation-bar BlurView) with a smooth vertical gradient:
 * 60% opacity across the system bar area, fading smoothly down/up so ~5% blur remains at the far edge.
 */
class TopBlurGradientLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    enum class Edge { TOP, BOTTOM }

    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }

    private var edge: Edge = Edge.TOP
    private var solidEdgeHeightPx: Float = 0f
    private var cachedWidth: Int = -1
    private var cachedHeight: Int = -1
    private var cachedSolidEdge: Float = -1f
    private var cachedEdge: Edge? = null

    fun setEdge(edge: Edge) {
        if (this.edge != edge) {
            this.edge = edge
            cachedEdge = null
            invalidate()
        }
    }

    /**
     * Sets the height (typically the status bar or system navigation bar inset) that should remain
     * at 60% peak blur intensity before fading smoothly to ~5% at the far edge.
     */
    fun setSolidTopHeight(px: Int) {
        setSolidEdgeHeight(px)
    }

    fun setSolidEdgeHeight(px: Int) {
        val clamped = px.coerceAtLeast(0).toFloat()
        if (clamped != solidEdgeHeightPx) {
            solidEdgeHeightPx = clamped
            cachedHeight = -1
            invalidate()
        }
    }

    private fun ensureMaskShader(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        if (cachedWidth == w &&
            cachedHeight == h &&
            cachedSolidEdge == solidEdgeHeightPx &&
            cachedEdge == edge
        ) {
            return
        }
        cachedWidth = w
        cachedHeight = h
        cachedSolidEdge = solidEdgeHeightPx
        cachedEdge = edge

        val solidStop = (solidEdgeHeightPx / h.toFloat()).coerceIn(0.20f, 0.78f)
        val midStop = solidStop + (1f - solidStop) * 0.45f
        val lateStop = solidStop + (1f - solidStop) * 0.78f

        // Peak blur intensity ~84% (215/255) for clear visibility, tapering smoothly to ~7% (18/255).
        val peakAlpha = 215
        val midAlpha = 148
        val lateAlpha = 64
        val tailAlpha = 18

        maskPaint.shader = if (edge == Edge.TOP) {
            LinearGradient(
                0f,
                0f,
                0f,
                h.toFloat(),
                intArrayOf(
                    Color.argb(peakAlpha, 0, 0, 0),
                    Color.argb(peakAlpha, 0, 0, 0),
                    Color.argb(midAlpha, 0, 0, 0),
                    Color.argb(lateAlpha, 0, 0, 0),
                    Color.argb(tailAlpha, 0, 0, 0)
                ),
                floatArrayOf(0f, solidStop, midStop, lateStop, 1f),
                Shader.TileMode.CLAMP
            )
        } else {
            val bSolid = 1f - solidStop
            val bMid = 1f - midStop
            val bLate = 1f - lateStop
            LinearGradient(
                0f,
                0f,
                0f,
                h.toFloat(),
                intArrayOf(
                    Color.argb(tailAlpha, 0, 0, 0),
                    Color.argb(lateAlpha, 0, 0, 0),
                    Color.argb(midAlpha, 0, 0, 0),
                    Color.argb(peakAlpha, 0, 0, 0),
                    Color.argb(peakAlpha, 0, 0, 0)
                ),
                floatArrayOf(0f, bLate, bMid, bSolid, 1f),
                Shader.TileMode.CLAMP
            )
        }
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
