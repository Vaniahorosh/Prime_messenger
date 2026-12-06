package com.messenger.prime

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.ColorUtils
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * M3E-styled video filmstrip timeline with dual trim handles and interactive playhead scrubber.
 */
class VideoTimelineTrimmerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface OnTimelineListener {
        fun onTrimChanged(startMs: Long, endMs: Long, fromUser: Boolean, isStartHandle: Boolean)
        fun onTrimFinished(startMs: Long, endMs: Long)
        fun onScrubStart()
        fun onScrubTo(positionMs: Long)
        fun onScrubEnd(positionMs: Long)
    }

    var listener: OnTimelineListener? = null

    private val density = resources.displayMetrics.density
    private val handleVisibleWidthPx = 16f * density
    private val touchSlopPx = 24f * density
    private val cornerRadiusPx = 14f * density
    private val verticalTrackPadPx = 4f * density

    private var accentColor: Int = ColorAccentManager.getCurrentAccentColor(context)
    private var onAccentColor: Int = if (ColorUtils.calculateLuminance(accentColor) > 0.45) Color.parseColor("#0F172A") else Color.WHITE

    private var durationMs: Long = 0L
    private var trimStartMs: Long = 0L
    private var trimEndMs: Long = 0L
    private var playheadMs: Long = 0L
    private val minClipDurationMs: Long = 500L

    private val thumbnails = ArrayList<Bitmap?>()
    private var thumbsAlpha = 0f
    private var thumbFadeAnimator: ValueAnimator? = null
    private var loaderExecutor: ExecutorService? = null
    private val loadGeneration = AtomicInteger(0)

    private enum class DragTarget { NONE, LEFT_HANDLE, RIGHT_HANDLE, PLAYHEAD }
    private var dragTarget = DragTarget.NONE
    private var lastTouchX = 0f

    private var leftHandleScale = 1f
    private var rightHandleScale = 1f
    private var playheadScale = 1f

    private val trackRect = RectF()
    private val activeRect = RectF()
    private val leftHandleRect = RectF()
    private val rightHandleRect = RectF()
    private val playheadRect = RectF()
    private val clipPath = Path()
    private val thumbSrcRect = Rect()
    private val thumbDstRect = RectF()

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#182030")
        style = Paint.Style.FILL
    }
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B3070A10")
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
    }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val gripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        strokeCap = Paint.Cap.ROUND
    }
    private val playheadShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#88000000")
        style = Paint.Style.FILL
    }
    private val playheadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    fun setAccentColor(color: Int) {
        accentColor = color
        onAccentColor = if (ColorUtils.calculateLuminance(color) > 0.45) Color.parseColor("#0F172A") else Color.WHITE
        invalidate()
    }

    fun setVideoSource(uri: Uri, videoDurationMs: Long) {
        durationMs = max(100L, videoDurationMs)
        trimStartMs = 0L
        trimEndMs = durationMs
        playheadMs = 0L
        invalidate()
        loadThumbnailsAsync(uri, durationMs)
    }

    fun setTrimRange(startMs: Long, endMs: Long) {
        if (durationMs <= 0L) return
        val minSpan = min(minClipDurationMs, durationMs)
        val clampedStart = startMs.coerceIn(0L, max(0L, durationMs - minSpan))
        val clampedEnd = endMs.coerceIn(clampedStart + minSpan, durationMs)
        trimStartMs = clampedStart
        trimEndMs = clampedEnd
        if (playheadMs < trimStartMs) playheadMs = trimStartMs
        if (playheadMs > trimEndMs) playheadMs = trimEndMs
        invalidate()
    }

    fun setPlayheadPosition(positionMs: Long) {
        if (dragTarget == DragTarget.PLAYHEAD) return
        if (durationMs <= 0L) return
        playheadMs = positionMs.coerceIn(0L, durationMs)
        invalidate()
    }

    fun getTrimStartMs(): Long = trimStartMs
    fun getTrimEndMs(): Long = trimEndMs

    private fun loadThumbnailsAsync(uri: Uri, durMs: Long) {
        val gen = loadGeneration.incrementAndGet()
        clearThumbnails()
        if (loaderExecutor == null || loaderExecutor?.isShutdown == true) {
            loaderExecutor = Executors.newSingleThreadExecutor()
        }
        loaderExecutor?.execute {
            if (gen != loadGeneration.get()) return@execute
            val frameCount = 10
            val extracted = ArrayList<Bitmap?>(frameCount)
            var retriever: MediaMetadataRetriever? = null
            try {
                retriever = MediaMetadataRetriever()
                if ("file".equals(uri.scheme, ignoreCase = true) && uri.path != null && File(uri.path!!).exists()) {
                    retriever.setDataSource(uri.path)
                } else {
                    retriever.setDataSource(context, uri)
                }
                val thumbH = (56 * density).toInt().coerceIn(64, 160)
                for (i in 0 until frameCount) {
                    if (gen != loadGeneration.get()) break
                    val timeUs = ((durMs * (i + 0.5)) / frameCount).toLong() * 1000L
                    val raw = try {
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } catch (_: Throwable) {
                        null
                    }
                    if (raw != null) {
                        val ratio = raw.width.toFloat() / raw.height.coerceAtLeast(1).toFloat()
                        val targetW = (thumbH * ratio).toInt().coerceIn(48, 240)
                        val scaled = Bitmap.createScaledBitmap(raw, targetW, thumbH, true)
                        if (scaled != raw && !raw.isRecycled) {
                            try { raw.recycle() } catch (_: Throwable) {}
                        }
                        extracted.add(scaled)
                    } else {
                        extracted.add(null)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                try { retriever?.release() } catch (_: Throwable) {}
            }

            if (gen != loadGeneration.get()) {
                extracted.forEach { bmp ->
                    if (bmp != null && !bmp.isRecycled) try { bmp.recycle() } catch (_: Throwable) {}
                }
                return@execute
            }

            post {
                if (gen != loadGeneration.get()) {
                    extracted.forEach { bmp ->
                        if (bmp != null && !bmp.isRecycled) try { bmp.recycle() } catch (_: Throwable) {}
                    }
                    return@post
                }
                thumbnails.clear()
                thumbnails.addAll(extracted)
                thumbsAlpha = 0f
                thumbFadeAnimator?.cancel()
                thumbFadeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 220L
                    interpolator = FastOutSlowInInterpolator()
                    addUpdateListener { anim ->
                        thumbsAlpha = anim.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
            }
        }
    }

    private fun clearThumbnails() {
        thumbFadeAnimator?.cancel()
        thumbnails.forEach { bmp ->
            if (bmp != null && !bmp.isRecycled) {
                try { bmp.recycle() } catch (_: Throwable) {}
            }
        }
        thumbnails.clear()
        thumbsAlpha = 0f
    }

    fun release() {
        loadGeneration.incrementAndGet()
        clearThumbnails()
    }

    override fun onDetachedFromWindow() {
        release()
        loaderExecutor?.shutdownNow()
        loaderExecutor = null
        super.onDetachedFromWindow()
    }

    private fun contentLeft(): Float = paddingLeft + handleVisibleWidthPx
    private fun contentRight(): Float = width - paddingRight - handleVisibleWidthPx
    private fun contentWidth(): Float = max(1f, contentRight() - contentLeft())

    private fun msToX(ms: Long): Float {
        if (durationMs <= 0L) return contentLeft()
        val frac = (ms.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        return contentLeft() + frac * contentWidth()
    }

    private fun xToMs(x: Float): Long {
        if (durationMs <= 0L) return 0L
        val frac = ((x - contentLeft()) / contentWidth()).coerceIn(0f, 1f)
        return (frac * durationMs).toLong()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        val left = contentLeft()
        val right = contentRight()
        val top = paddingTop + verticalTrackPadPx
        val bottom = height - paddingBottom - verticalTrackPadPx
        if (right <= left || bottom <= top) return

        trackRect.set(left, top, right, bottom)
        clipPath.reset()
        clipPath.addRoundRect(trackRect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW)

        canvas.save()
        canvas.clipPath(clipPath)

        // Base dark track
        canvas.drawRect(trackRect, bgPaint)

        // Filmstrip thumbnails
        if (thumbnails.isNotEmpty() && thumbsAlpha > 0f) {
            thumbPaint.alpha = (thumbsAlpha * 255).toInt().coerceIn(0, 255)
            val slotW = trackRect.width() / thumbnails.size.toFloat()
            for (i in thumbnails.indices) {
                val bmp = thumbnails[i] ?: continue
                if (bmp.isRecycled) continue
                val dstL = trackRect.left + i * slotW
                val dstR = dstL + slotW + 1f
                thumbDstRect.set(dstL, trackRect.top, dstR, trackRect.bottom)
                // Center crop source bitmap into slot
                val slotRatio = thumbDstRect.width() / thumbDstRect.height().coerceAtLeast(1f)
                val bmpRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                if (bmpRatio > slotRatio) {
                    val cropW = (bmp.height * slotRatio).toInt().coerceIn(1, bmp.width)
                    val offset = (bmp.width - cropW) / 2
                    thumbSrcRect.set(offset, 0, offset + cropW, bmp.height)
                } else {
                    val cropH = (bmp.width / slotRatio).toInt().coerceIn(1, bmp.height)
                    val offset = (bmp.height - cropH) / 2
                    thumbSrcRect.set(0, offset, bmp.width, offset + cropH)
                }
                canvas.drawBitmap(bmp, thumbSrcRect, thumbDstRect, thumbPaint)
            }
        }

        val startX = msToX(trimStartMs)
        val endX = msToX(trimEndMs)

        // Dimmed regions outside active selection
        if (startX > trackRect.left) {
            canvas.drawRect(trackRect.left, trackRect.top, startX, trackRect.bottom, dimPaint)
        }
        if (endX < trackRect.right) {
            canvas.drawRect(endX, trackRect.top, trackRect.right, trackRect.bottom, dimPaint)
        }

        canvas.restore()

        // Active frame border
        borderPaint.color = accentColor
        activeRect.set(startX, trackRect.top, endX, trackRect.bottom)
        canvas.drawRoundRect(activeRect, 6f * density, 6f * density, borderPaint)

        // Left & Right M3E pill handles
        handlePaint.color = accentColor
        gripPaint.color = onAccentColor

        val lhHalfW = (handleVisibleWidthPx * leftHandleScale) / 2f
        val lhCenterX = startX - lhHalfW + 1.5f * density
        leftHandleRect.set(
            lhCenterX - lhHalfW,
            trackRect.top - 1f * density,
            lhCenterX + lhHalfW,
            trackRect.bottom + 1f * density
        )
        canvas.drawRoundRect(leftHandleRect, 8f * density, 8f * density, handlePaint)
        val gripH = trackRect.height() * 0.38f
        val gripW = 2.2f * density
        canvas.drawRoundRect(
            leftHandleRect.centerX() - gripW / 2f,
            leftHandleRect.centerY() - gripH / 2f,
            leftHandleRect.centerX() + gripW / 2f,
            leftHandleRect.centerY() + gripH / 2f,
            gripW / 2f,
            gripW / 2f,
            gripPaint
        )

        val rhHalfW = (handleVisibleWidthPx * rightHandleScale) / 2f
        val rhCenterX = endX + rhHalfW - 1.5f * density
        rightHandleRect.set(
            rhCenterX - rhHalfW,
            trackRect.top - 1f * density,
            rhCenterX + rhHalfW,
            trackRect.bottom + 1f * density
        )
        canvas.drawRoundRect(rightHandleRect, 8f * density, 8f * density, handlePaint)
        canvas.drawRoundRect(
            rightHandleRect.centerX() - gripW / 2f,
            rightHandleRect.centerY() - gripH / 2f,
            rightHandleRect.centerX() + gripW / 2f,
            rightHandleRect.centerY() + gripH / 2f,
            gripW / 2f,
            gripW / 2f,
            gripPaint
        )

        // Playhead scrubber
        val playX = msToX(playheadMs).coerceIn(startX, endX)
        val phHalfW = (2.2f * density) * playheadScale
        val phTop = trackRect.top - verticalTrackPadPx * 0.8f
        val phBottom = trackRect.bottom + verticalTrackPadPx * 0.8f
        playheadRect.set(playX - phHalfW - 1.2f * density, phTop - 1f * density, playX + phHalfW + 1.2f * density, phBottom + 1f * density)
        canvas.drawRoundRect(playheadRect, 4f * density, 4f * density, playheadShadowPaint)

        playheadRect.set(playX - phHalfW, phTop, playX + phHalfW, phBottom)
        canvas.drawRoundRect(playheadRect, 4f * density, 4f * density, playheadPaint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (durationMs <= 0L) return false
        val x = event.x
        val startX = msToX(trimStartMs)
        val endX = msToX(trimEndMs)
        val playX = msToX(playheadMs).coerceIn(startX, endX)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastTouchX = x

                val distLeft = abs(x - (startX - handleVisibleWidthPx * 0.5f))
                val distRight = abs(x - (endX + handleVisibleWidthPx * 0.5f))
                val distPlay = abs(x - playX)

                dragTarget = when {
                    distLeft <= touchSlopPx && distLeft <= distRight -> DragTarget.LEFT_HANDLE
                    distRight <= touchSlopPx -> DragTarget.RIGHT_HANDLE
                    distPlay <= touchSlopPx || (x >= startX && x <= endX) -> DragTarget.PLAYHEAD
                    else -> DragTarget.PLAYHEAD
                }

                when (dragTarget) {
                    DragTarget.LEFT_HANDLE -> {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        animateScale(isLeft = true, target = 1.18f)
                    }
                    DragTarget.RIGHT_HANDLE -> {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        animateScale(isLeft = false, target = 1.18f)
                    }
                    DragTarget.PLAYHEAD -> {
                        animatePlayheadScale(1.35f)
                        listener?.onScrubStart()
                        val newPos = xToMs(x).coerceIn(trimStartMs, trimEndMs)
                        playheadMs = newPos
                        listener?.onScrubTo(newPos)
                        invalidate()
                    }
                    else -> {}
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val minSpan = min(minClipDurationMs, durationMs)
                when (dragTarget) {
                    DragTarget.LEFT_HANDLE -> {
                        val targetMs = xToMs(x + handleVisibleWidthPx * 0.5f)
                            .coerceIn(0L, max(0L, trimEndMs - minSpan))
                        if (targetMs != trimStartMs) {
                            trimStartMs = targetMs
                            if (playheadMs < trimStartMs) playheadMs = trimStartMs
                            listener?.onTrimChanged(trimStartMs, trimEndMs, fromUser = true, isStartHandle = true)
                            invalidate()
                        }
                    }
                    DragTarget.RIGHT_HANDLE -> {
                        val targetMs = xToMs(x - handleVisibleWidthPx * 0.5f)
                            .coerceIn(min(durationMs, trimStartMs + minSpan), durationMs)
                        if (targetMs != trimEndMs) {
                            trimEndMs = targetMs
                            if (playheadMs > trimEndMs) playheadMs = trimEndMs
                            listener?.onTrimChanged(trimStartMs, trimEndMs, fromUser = true, isStartHandle = false)
                            invalidate()
                        }
                    }
                    DragTarget.PLAYHEAD -> {
                        val newPos = xToMs(x).coerceIn(trimStartMs, trimEndMs)
                        if (newPos != playheadMs) {
                            playheadMs = newPos
                            listener?.onScrubTo(newPos)
                            invalidate()
                        }
                    }
                    DragTarget.NONE -> {}
                }
                lastTouchX = x
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                when (dragTarget) {
                    DragTarget.LEFT_HANDLE -> {
                        animateScale(isLeft = true, target = 1f)
                        listener?.onTrimFinished(trimStartMs, trimEndMs)
                    }
                    DragTarget.RIGHT_HANDLE -> {
                        animateScale(isLeft = false, target = 1f)
                        listener?.onTrimFinished(trimStartMs, trimEndMs)
                    }
                    DragTarget.PLAYHEAD -> {
                        animatePlayheadScale(1f)
                        listener?.onScrubEnd(playheadMs)
                    }
                    DragTarget.NONE -> {}
                }
                dragTarget = DragTarget.NONE
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun animateScale(isLeft: Boolean, target: Float) {
        val start = if (isLeft) leftHandleScale else rightHandleScale
        ValueAnimator.ofFloat(start, target).apply {
            duration = 140L
            interpolator = FastOutSlowInInterpolator()
            addUpdateListener {
                val v = it.animatedValue as Float
                if (isLeft) leftHandleScale = v else rightHandleScale = v
                invalidate()
            }
            start()
        }
    }

    private fun animatePlayheadScale(target: Float) {
        ValueAnimator.ofFloat(playheadScale, target).apply {
            duration = 120L
            interpolator = FastOutSlowInInterpolator()
            addUpdateListener {
                playheadScale = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }
}
