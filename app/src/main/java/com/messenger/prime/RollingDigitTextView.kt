package com.messenger.prime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import androidx.interpolator.view.animation.FastOutSlowInInterpolator

/**
 * TextView that animates ONLY individual digits that changed between old and new text,
 * rolling vertically like a timer:
 * - Forward (value increased): old digit exits downward, new digit enters from top to center.
 * - Backward (value decreased): old digit exits upward, new digit enters from bottom to center.
 * Uses token-based alignment so changing a number's digit count (e.g. "9/12 • 23:58" -> "10/12 • 23:58")
 * never shifts or animates subsequent numbers ("12", "23", "58").
 */
class RollingDigitTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatTextView(context, attrs, defStyleAttr) {

    internal data class CharSlot(
        val oldChar: Char?,
        val newChar: Char,
        val changedDigit: Boolean,
        val direction: Int = 1, // +1 = forward (top -> center -> down), -1 = backward (bottom -> center -> up)
        val xOffset: Float = 0f
    )

    private var slots: List<CharSlot> = emptyList()
    private var isRolling = false
    private var rollProgress = 1f
    private var pendingFinalText: String = ""
    private var activeAnimator: ValueAnimator? = null
    private val interpolator = FastOutSlowInInterpolator()

    init {
        fontFeatureSettings = "tnum"
    }

    @JvmOverloads
    fun setRollingText(newText: CharSequence?, animate: Boolean = true) {
        val next = newText?.toString().orEmpty()
        val prev = (if (isRolling) pendingFinalText else text?.toString()).orEmpty()

        if (next == prev && !isRolling) return

        if (!animate ||
            prev.isEmpty() ||
            next.isEmpty() ||
            width <= 0 ||
            height <= 0 ||
            PrimeTransitions.areAnimationsDisabled(context)
        ) {
            cancelRoll()
            super.setText(next)
            return
        }

        val diffSlots = computeDigitDiffSlots(prev, next)
        val anyDigitChanged = diffSlots.any { it.changedDigit }
        if (!anyDigitChanged) {
            cancelRoll()
            super.setText(next)
            return
        }

        val p = paint
        val measuredSlots = ArrayList<CharSlot>(diffSlots.size)
        var x = 0f
        for (slot in diffSlots) {
            measuredSlots.add(slot.copy(xOffset = x))
            x += p.measureText(slot.newChar.toString())
        }

        activeAnimator?.cancel()
        slots = measuredSlots
        pendingFinalText = next
        isRolling = true
        rollProgress = 0f

        val prevMeasuredW = paint.measureText(prev)
        if (kotlin.math.abs(x - prevMeasuredW) > 1f) {
            super.setText(next)
        }

        activeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220L
            interpolator = this@RollingDigitTextView.interpolator
            addUpdateListener { anim ->
                rollProgress = anim.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (isRolling) {
                        isRolling = false
                        rollProgress = 1f
                        slots = emptyList()
                        super@RollingDigitTextView.setText(pendingFinalText)
                        invalidate()
                    }
                }

                override fun onAnimationCancel(animation: Animator) {
                    isRolling = false
                    slots = emptyList()
                }
            })
            start()
        }
    }

    private fun cancelRoll() {
        activeAnimator?.cancel()
        activeAnimator = null
        isRolling = false
        rollProgress = 1f
        slots = emptyList()
    }

    override fun onDraw(canvas: Canvas) {
        if (!isRolling || slots.isEmpty()) {
            super.onDraw(canvas)
            return
        }

        val p = paint
        val baseColor = currentTextColor
        val baseAlpha = (baseColor ushr 24) and 0xFF
        val startX = compoundPaddingLeft.toFloat()
        val baselineY = baseline.toFloat()
        val travel = (p.textSize * 0.85f).coerceAtLeast(10f)

        canvas.save()
        canvas.clipRect(
            compoundPaddingLeft,
            0,
            width - compoundPaddingRight,
            height
        )

        for (slot in slots) {
            val drawX = startX + slot.xOffset
            if (!slot.changedDigit) {
                p.color = baseColor
                canvas.drawText(slot.newChar.toString(), drawX, baselineY, p)
            } else {
                val dir = slot.direction.toFloat()
                // dir == +1 (forward): old goes down (+travel), new enters from top (-travel -> 0)
                // dir == -1 (backward): old goes up (-travel), new enters from bottom (+travel -> 0)
                slot.oldChar?.let { oldC ->
                    val oldAlpha = ((1f - rollProgress) * baseAlpha).toInt().coerceIn(0, 255)
                    p.color = (baseColor and 0x00FFFFFF) or (oldAlpha shl 24)
                    val oldY = baselineY + (dir * travel * rollProgress)
                    canvas.drawText(oldC.toString(), drawX, oldY, p)
                }
                val newAlpha = (rollProgress * baseAlpha).toInt().coerceIn(0, 255)
                p.color = (baseColor and 0x00FFFFFF) or (newAlpha shl 24)
                val newY = baselineY - (dir * travel * (1f - rollProgress))
                canvas.drawText(slot.newChar.toString(), drawX, newY, p)
            }
        }
        p.color = baseColor
        canvas.restore()
    }

    override fun onDetachedFromWindow() {
        cancelRoll()
        super.onDetachedFromWindow()
    }

    internal companion object {
        private data class Token(val text: String, val isNumber: Boolean)

        private fun tokenize(input: String): List<Token> {
            if (input.isEmpty()) return emptyList()
            val out = ArrayList<Token>()
            var i = 0
            while (i < input.length) {
                val isNum = input[i].isDigit()
                var j = i + 1
                while (j < input.length && input[j].isDigit() == isNum) {
                    j++
                }
                out.add(Token(input.substring(i, j), isNum))
                i = j
            }
            return out
        }

        private fun parseClockSecondsOrNull(tokens: List<Token>): Long? {
            if (tokens.size != 3 && tokens.size != 5) return null
            for (idx in tokens.indices) {
                if (idx % 2 == 0 && !tokens[idx].isNumber) return null
                if (idx % 2 == 1 && tokens[idx].text != ":") return null
            }
            return try {
                if (tokens.size == 3) {
                    tokens[0].text.toLong() * 60L + tokens[2].text.toLong()
                } else {
                    tokens[0].text.toLong() * 3600L + tokens[2].text.toLong() * 60L + tokens[4].text.toLong()
                }
            } catch (_: NumberFormatException) {
                null
            }
        }

        /**
         * Tokenizes both strings so each number token is compared independently,
         * aligns digits within each changed number token from right to left,
         * and determines forward (+1) vs backward (-1) roll direction.
         */
        fun computeDigitDiffSlots(prev: String, next: String): List<CharSlot> {
            val prevTokens = tokenize(prev)
            val nextTokens = tokenize(next)
            val result = ArrayList<CharSlot>(next.length)

            if (prevTokens.size == nextTokens.size) {
                val prevClock = parseClockSecondsOrNull(prevTokens)
                val nextClock = parseClockSecondsOrNull(nextTokens)
                val clockDir = if (prevClock != null && nextClock != null && prevClock != nextClock) {
                    if (nextClock > prevClock) 1 else -1
                } else {
                    null
                }

                for (tIdx in nextTokens.indices) {
                    val nt = nextTokens[tIdx]
                    val pt = prevTokens[tIdx]
                    if (!nt.isNumber || !pt.isNumber) {
                        for (c in nt.text) {
                            result.add(CharSlot(oldChar = c, newChar = c, changedDigit = false))
                        }
                    } else if (nt.text == pt.text) {
                        for (c in nt.text) {
                            result.add(CharSlot(oldChar = c, newChar = c, changedDigit = false))
                        }
                    } else {
                        val pVal = pt.text.toLongOrNull()
                        val nVal = nt.text.toLongOrNull()
                        val dir = clockDir ?: if (pVal != null && nVal != null) {
                            if (nVal >= pVal) 1 else -1
                        } else {
                            1
                        }
                        val nLen = nt.text.length
                        val pLen = pt.text.length
                        for (i in 0 until nLen) {
                            val fromRight = nLen - 1 - i
                            val pIdx = pLen - 1 - fromRight
                            val nc = nt.text[i]
                            val oc = if (pIdx in 0 until pLen) pt.text[pIdx] else null
                            val changed = oc != nc
                            result.add(CharSlot(oldChar = oc, newChar = nc, changedDigit = changed, direction = dir))
                        }
                    }
                }
                return result
            }

            // Fallback if token structure itself changed
            val fallbackDir = if (next.length >= prev.length) 1 else -1
            for (i in next.indices) {
                val nc = next[i]
                val oc = if (i < prev.length) prev[i] else null
                val changed = oc != null && nc != oc && (nc.isDigit() || oc.isDigit())
                result.add(CharSlot(oldChar = oc, newChar = nc, changedDigit = changed, direction = fallbackDir))
            }
            return result
        }
    }
}
