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

        // Smooth eased curve (no sharp plateau cutoff): starts around ~72% (185/255)
        // at the very screen edge and feathers seamlessly to 0 at the inner edge.
        val stop1 = (solidEdgeHeightPx / h.toFloat()).coerceIn(0.12f, 0.55f)
        val tail = (1f - stop1).coerceAtLeast(0.01f)
        val stops = floatArrayOf(
            0f,
            stop1 * 0.55f,
            stop1,
            stop1 + tail * 0.25f,
            stop1 + tail * 0.50f,
            stop1 + tail * 0.75f,
            1f
        )
        val alphas = intArrayOf(185, 174, 146, 98, 52, 18, 0)

        maskPaint.shader = if (edge == Edge.TOP) {
            LinearGradient(
                0f,
                0f,
                0f,
                h.toFloat(),
                IntArray(alphas.size) { i -> Color.argb(alphas[i], 0, 0, 0) },
                stops,
                Shader.TileMode.CLAMP
            )
        } else {
            val count = stops.size
            LinearGradient(
                0f,
                0f,
                0f,
                h.toFloat(),
                IntArray(count) { i -> Color.argb(alphas[count - 1 - i], 0, 0, 0) },
                FloatArray(count) { i -> 1f - stops[count - 1 - i] },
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
