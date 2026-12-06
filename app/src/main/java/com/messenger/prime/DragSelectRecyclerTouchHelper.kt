package com.messenger.prime

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Google Photos style long-press + drag selection helper for RecyclerView grids and lists.
 * Long-pressing an item starts drag-selection: dragging across items selects or deselects
 * the contiguous range between anchor and current position, restoring items when dragging
 * back, with smooth edge auto-scrolling.
 */
class DragSelectRecyclerTouchHelper(
    context: Context,
    private val recyclerView: RecyclerView,
    private val callback: Callback
) : RecyclerView.OnItemTouchListener {

    interface Callback {
        fun getItemCount(): Int
        fun isSelected(position: Int): Boolean
        fun setSelected(position: Int, selected: Boolean): Boolean
        fun onSelectionFinished() {}
    }

    private val density = context.resources.displayMetrics.density
    private val autoScrollHotspotPx = 52f * density
    private val maxScrollStepPx = 15f * density

    private var active = false
    private var anchorPosition = RecyclerView.NO_POSITION
    private var lastMovedPosition = RecyclerView.NO_POSITION
    private var prevMin = RecyclerView.NO_POSITION
    private var prevMax = RecyclerView.NO_POSITION
    private var targetSelect = true
    private var initialStates: BooleanArray? = null

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var autoScrollVelocity = 0

    private val autoScrollRunnable = object : Runnable {
        override fun run() {
            if (!active || autoScrollVelocity == 0) return
            recyclerView.scrollBy(0, autoScrollVelocity)
            updateSelectionAt(lastTouchX, lastTouchY)
            recyclerView.postOnAnimation(this)
        }
    }

    fun isDragging(): Boolean = active

    fun startDragSelection(position: Int) {
        val count = callback.getItemCount()
        if (position < 0 || position >= count) return

        val snapshot = BooleanArray(count) { idx -> callback.isSelected(idx) }
        initialStates = snapshot
        targetSelect = !snapshot[position]

        if (!callback.setSelected(position, targetSelect)) {
            initialStates = null
            return
        }

        active = true
        anchorPosition = position
        lastMovedPosition = position
        prevMin = position
        prevMax = position
        autoScrollVelocity = 0

        recyclerView.parent?.requestDisallowInterceptTouchEvent(true)
        recyclerView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
        lastTouchX = e.x
        lastTouchY = e.y

        if (active) {
            rv.parent?.requestDisallowInterceptTouchEvent(true)
            when (e.actionMasked) {
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> stopDragSelection()
            }
            return true
        }
        return false
    }

    override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {
        if (!active) return
        lastTouchX = e.x
        lastTouchY = e.y

        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                rv.parent?.requestDisallowInterceptTouchEvent(true)
                updateAutoScroll(e.y)
                updateSelectionAt(e.x, e.y)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                stopDragSelection()
            }
        }
    }

    override fun onRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        if (disallowIntercept && active) {
            stopDragSelection()
        }
    }

    private fun stopDragSelection() {
        if (!active) return
        active = false
        autoScrollVelocity = 0
        recyclerView.removeCallbacks(autoScrollRunnable)
        recyclerView.parent?.requestDisallowInterceptTouchEvent(false)
        anchorPosition = RecyclerView.NO_POSITION
        lastMovedPosition = RecyclerView.NO_POSITION
        prevMin = RecyclerView.NO_POSITION
        prevMax = RecyclerView.NO_POSITION
        initialStates = null
        callback.onSelectionFinished()
    }

    private fun updateAutoScroll(y: Float) {
        val h = recyclerView.height.toFloat()
        if (h <= 0f) return
        val newVelocity = when {
            y < autoScrollHotspotPx -> {
                val ratio = ((autoScrollHotspotPx - y) / autoScrollHotspotPx).coerceIn(0f, 1f)
                -(maxScrollStepPx * ratio).roundToInt().coerceAtLeast(2)
            }
            y > h - autoScrollHotspotPx -> {
                val ratio = ((y - (h - autoScrollHotspotPx)) / autoScrollHotspotPx).coerceIn(0f, 1f)
                (maxScrollStepPx * ratio).roundToInt().coerceAtLeast(2)
            }
            else -> 0
        }

        if (newVelocity != 0 && autoScrollVelocity == 0) {
            autoScrollVelocity = newVelocity
            recyclerView.removeCallbacks(autoScrollRunnable)
            recyclerView.postOnAnimation(autoScrollRunnable)
        } else {
            autoScrollVelocity = newVelocity
            if (newVelocity == 0) {
                recyclerView.removeCallbacks(autoScrollRunnable)
            }
        }
    }

    private fun updateSelectionAt(x: Float, y: Float) {
        val currentPos = findPositionUnder(x, y)
        if (currentPos == RecyclerView.NO_POSITION || currentPos == lastMovedPosition) return
        val anchor = anchorPosition
        val snapshot = initialStates ?: return
        if (anchor == RecyclerView.NO_POSITION) return

        lastMovedPosition = currentPos
        val newMin = min(anchor, currentPos)
        val newMax = max(anchor, currentPos)

        // Restore items that moved outside the active drag range
        if (prevMin != RecyclerView.NO_POSITION && prevMax != RecyclerView.NO_POSITION) {
            for (p in prevMin..prevMax) {
                if (p < newMin || p > newMax) {
                    if (p in snapshot.indices && callback.isSelected(p) != snapshot[p]) {
                        callback.setSelected(p, snapshot[p])
                    }
                }
            }
        }

        // Apply target selection state to the active drag range
        val step = if (currentPos >= anchor) 1 else -1
        var p = anchor
        while (true) {
            if (p in snapshot.indices && callback.isSelected(p) != targetSelect) {
                if (!callback.setSelected(p, targetSelect)) {
                    break
                }
            }
            if (p == currentPos) break
            p += step
        }

        prevMin = newMin
        prevMax = newMax
        recyclerView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    private fun findPositionUnder(x: Float, y: Float): Int {
        val clampedX = x.coerceIn(1f, (recyclerView.width - 1).toFloat().coerceAtLeast(1f))
        val clampedY = y.coerceIn(1f, (recyclerView.height - 1).toFloat().coerceAtLeast(1f))

        val direct = recyclerView.findChildViewUnder(clampedX, clampedY)
        if (direct != null) {
            val pos = recyclerView.getChildAdapterPosition(direct)
            if (pos != RecyclerView.NO_POSITION) return pos
        }

        var bestChild: View? = null
        var bestScore = Float.MAX_VALUE
        for (i in 0 until recyclerView.childCount) {
            val child = recyclerView.getChildAt(i) ?: continue
            val dy = when {
                clampedY < child.top -> (child.top - clampedY)
                clampedY > child.bottom -> (clampedY - child.bottom)
                else -> 0f
            }
            val dx = when {
                clampedX < child.left -> (child.left - clampedX)
                clampedX > child.right -> (clampedX - child.right)
                else -> 0f
            }
            val score = dy * 4f + dx
            if (score < bestScore) {
                bestScore = score
                bestChild = child
            }
        }
        return bestChild?.let { recyclerView.getChildAdapterPosition(it) } ?: RecyclerView.NO_POSITION
    }
}
