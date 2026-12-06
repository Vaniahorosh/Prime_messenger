package com.messenger.prime

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

class DrawingView(context: Context, attrs: AttributeSet) : View(context, attrs) {

    private var drawPath: Path = Path()
    private var drawPaint: Paint = Paint()
    private var canvasBitmap: Bitmap? = null
    private var drawCanvas: Canvas? = null
    private var canvasPaint: Paint = Paint(Paint.DITHER_FLAG)

    private var paintColor = Color.RED
    private var brushSize = 20f
    private var hardness = 1.0f // 0.1 to 1.0
    private var isEraser = false

    private var lastTouchX = 0f
    private var lastTouchY = 0f

    var isDrawingEnabled: Boolean = false

    private var onDrawingStateListener: ((Boolean) -> Unit)? = null
    private var onUndoAvailableListener: ((Boolean) -> Unit)? = null
    private var onRedoAvailableListener: ((Boolean) -> Unit)? = null

    private var lastWidth = 0
    private var lastHeight = 0

    data class Snapshot(
        val paths: List<Path>,
        val paints: List<Paint>,
        val redoPaths: List<Path>,
        val redoPaints: List<Paint>
    )

    // История для Undo / Redo
    private val paths = mutableListOf<Path>()
    private val paints = mutableListOf<Paint>()
    private val redoPaths = mutableListOf<Path>()
    private val redoPaints = mutableListOf<Paint>()

    init {
        setupDrawing()
    }

    private fun setupDrawing() {
        drawPaint.color = paintColor
        drawPaint.isAntiAlias = true
        drawPaint.strokeWidth = brushSize
        drawPaint.style = Paint.Style.STROKE
        drawPaint.strokeJoin = Paint.Join.ROUND
        drawPaint.strokeCap = Paint.Cap.ROUND
        updateHardness()
    }

    private fun updateHardness() {
        if (hardness < 1.0f) {
            val blurRadius = (brushSize / 2f) * (1.0f - hardness)
            if (blurRadius > 0) {
                drawPaint.maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
                setLayerType(LAYER_TYPE_SOFTWARE, null)
            } else {
                drawPaint.maskFilter = null
                setLayerType(LAYER_TYPE_HARDWARE, null)
            }
        } else {
            drawPaint.maskFilter = null
            setLayerType(LAYER_TYPE_HARDWARE, null)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            lastWidth = w
            lastHeight = h
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            canvasBitmap = bmp
            drawCanvas = Canvas(bmp)
            redrawOnBitmap()
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvasBitmap?.let {
            canvas.drawBitmap(it, 0f, 0f, canvasPaint)
        }
        canvas.drawPath(drawPath, drawPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isDrawingEnabled) return false
        val touchX = event.x
        val touchY = event.y

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                drawPath.reset()
                drawPath.moveTo(touchX, touchY)
                lastTouchX = touchX
                lastTouchY = touchY
                onDrawingStateListener?.invoke(true)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = abs(touchX - lastTouchX)
                val dy = abs(touchY - lastTouchY)
                if (dx >= 4 || dy >= 4) {
                    drawPath.quadTo(lastTouchX, lastTouchY, (touchX + lastTouchX) / 2f, (touchY + lastTouchY) / 2f)
                    lastTouchX = touchX
                    lastTouchY = touchY
                }
            }
            MotionEvent.ACTION_UP -> {
                drawPath.lineTo(touchX, touchY)
                drawCanvas?.drawPath(drawPath, drawPaint)
                paths.add(Path(drawPath))
                paints.add(Paint(drawPaint))
                redoPaths.clear()
                redoPaints.clear()
                drawPath.reset()
                onUndoAvailableListener?.invoke(true)
                onRedoAvailableListener?.invoke(false)
                onDrawingStateListener?.invoke(false)
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> {
                drawPath.reset()
                onDrawingStateListener?.invoke(false)
            }
            else -> return false
        }
        invalidate()
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    fun undo() {
        if (paths.isNotEmpty()) {
            redoPaths.add(paths.removeAt(paths.size - 1))
            redoPaints.add(paints.removeAt(paints.size - 1))
            redrawOnBitmap()
            invalidate()
            onUndoAvailableListener?.invoke(paths.isNotEmpty())
            onRedoAvailableListener?.invoke(redoPaths.isNotEmpty())
        }
    }

    fun redo() {
        if (redoPaths.isNotEmpty()) {
            paths.add(redoPaths.removeAt(redoPaths.size - 1))
            paints.add(redoPaints.removeAt(redoPaints.size - 1))
            redrawOnBitmap()
            invalidate()
            onUndoAvailableListener?.invoke(paths.isNotEmpty())
            onRedoAvailableListener?.invoke(redoPaths.isNotEmpty())
        }
    }

    fun canRedo(): Boolean = redoPaths.isNotEmpty()

    private fun redrawOnBitmap() {
        if (canvasBitmap == null) return
        canvasBitmap?.eraseColor(Color.TRANSPARENT)
        for (i in paths.indices) {
            drawCanvas?.drawPath(paths[i], paints[i])
        }
    }

    fun setBrushColor(newColor: Int) {
        paintColor = newColor
        drawPaint.color = paintColor
        isEraser = false
        drawPaint.xfermode = null
        updateHardness()
    }

    fun setEraser(eraser: Boolean) {
        isEraser = eraser
        if (isEraser) {
            drawPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            setLayerType(LAYER_TYPE_SOFTWARE, null)
        } else {
            drawPaint.xfermode = null
            updateHardness()
        }
    }

    fun setBrushSize(newSize: Float) {
        brushSize = newSize
        drawPaint.strokeWidth = brushSize
        updateHardness()
    }

    fun setHardness(newHardness: Float) {
        hardness = newHardness.coerceIn(0.1f, 1.0f)
        updateHardness()
    }

    fun setOnUndoAvailableListener(listener: (Boolean) -> Unit) {
        onUndoAvailableListener = listener
    }

    fun setOnRedoAvailableListener(listener: (Boolean) -> Unit) {
        onRedoAvailableListener = listener
    }

    fun setOnDrawingStateListener(listener: (Boolean) -> Unit) {
        onDrawingStateListener = listener
    }

    fun getResultBitmap(): Bitmap? {
        val w = if (width > 0) width else (canvasBitmap?.width ?: lastWidth)
        val h = if (height > 0) height else (canvasBitmap?.height ?: lastHeight)
        if (w <= 0 || h <= 0 || paths.isEmpty()) return null
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        for (i in paths.indices) {
            canvas.drawPath(paths[i], paints[i])
        }
        return result
    }

    fun clear() {
        paths.clear()
        paints.clear()
        redoPaths.clear()
        redoPaints.clear()
        drawPath.reset()
        canvasBitmap?.eraseColor(Color.TRANSPARENT)
        invalidate()
        onUndoAvailableListener?.invoke(false)
        onRedoAvailableListener?.invoke(false)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        canvasBitmap?.recycle()
        canvasBitmap = null
        drawCanvas = null
    }

    fun exportSnapshot(): Snapshot? {
        if (paths.isEmpty() && redoPaths.isEmpty()) return null
        return Snapshot(
            paths = paths.map { Path(it) },
            paints = paints.map { Paint(it) },
            redoPaths = redoPaths.map { Path(it) },
            redoPaints = redoPaints.map { Paint(it) }
        )
    }

    fun restoreSnapshot(snapshot: Snapshot?) {
        paths.clear()
        paints.clear()
        redoPaths.clear()
        redoPaints.clear()
        drawPath.reset()
        if (snapshot != null) {
            paths.addAll(snapshot.paths.map { Path(it) })
            paints.addAll(snapshot.paints.map { Paint(it) })
            redoPaths.addAll(snapshot.redoPaths.map { Path(it) })
            redoPaints.addAll(snapshot.redoPaints.map { Paint(it) })
        }
        redrawOnBitmap()
        invalidate()
        onUndoAvailableListener?.invoke(paths.isNotEmpty())
        onRedoAvailableListener?.invoke(redoPaths.isNotEmpty())
    }

    fun hasHistory(): Boolean = paths.isNotEmpty()
}
