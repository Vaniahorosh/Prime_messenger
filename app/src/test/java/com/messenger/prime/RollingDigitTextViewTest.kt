package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Test

class RollingDigitTextViewTest {

    @Test
    fun nineToTenDoesNotAnimateOtherNumbersOrTime() {
        val slots = RollingDigitTextView.computeDigitDiffSlots("9/12 • 23:58", "10/12 • 23:58")
        val changedIndices = slots.mapIndexedNotNull { idx, slot -> if (slot.changedDigit) idx else null }
        assertEquals(listOf(0, 1), changedIndices)
        assertEquals(1, slots[0].direction)
    }

    @Test
    fun twelveToThirteenAnimatesOnlyUnitsDigit() {
        val slots = RollingDigitTextView.computeDigitDiffSlots("12/20 • 23:58", "13/20 • 23:58")
        val changedIndices = slots.mapIndexedNotNull { idx, slot -> if (slot.changedDigit) idx else null }
        assertEquals(listOf(1), changedIndices)
        assertEquals(1, slots[1].direction)
    }

    @Test
    fun mediaCounterNineToTenDoesNotAnimateTotal() {
        val slots = RollingDigitTextView.computeDigitDiffSlots("9 из 12", "10 из 12")
        val changedIndices = slots.mapIndexedNotNull { idx, slot -> if (slot.changedDigit) idx else null }
        assertEquals(listOf(0, 1), changedIndices)
    }

    @Test
    fun timeForwardAndBackwardAnimatesOnlyChangedDigitWithDirection() {
        val fwd = RollingDigitTextView.computeDigitDiffSlots("0:13", "0:14")
        assertEquals(listOf(3), fwd.mapIndexedNotNull { i, s -> if (s.changedDigit) i else null })
        assertEquals(1, fwd[3].direction)

        val bwd = RollingDigitTextView.computeDigitDiffSlots("0:14", "0:13")
        assertEquals(listOf(3), bwd.mapIndexedNotNull { i, s -> if (s.changedDigit) i else null })
        assertEquals(-1, bwd[3].direction)

        val minuteWrap = RollingDigitTextView.computeDigitDiffSlots("1:00", "0:59")
        assertEquals(listOf(0, 2, 3), minuteWrap.mapIndexedNotNull { i, s -> if (s.changedDigit) i else null })
        assertEquals(-1, minuteWrap[2].direction)
        assertEquals(-1, minuteWrap[3].direction)
    }
}
