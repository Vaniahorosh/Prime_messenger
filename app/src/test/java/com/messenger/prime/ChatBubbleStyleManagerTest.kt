package com.messenger.prime

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatBubbleStyleManagerTest {

    @Test
    fun clampHelpers_enforceBounds() {
        assertEquals(0, ChatBubbleStyleManager.clampRadiusPercent(-10))
        assertEquals(50, ChatBubbleStyleManager.clampRadiusPercent(50))
        assertEquals(100, ChatBubbleStyleManager.clampRadiusPercent(180))

        assertEquals(ChatBubbleStyleManager.MIN_TEXT_SIZE_SP, ChatBubbleStyleManager.clampTextSizeSp(8))
        assertEquals(16, ChatBubbleStyleManager.clampTextSizeSp(16))
        assertEquals(ChatBubbleStyleManager.MAX_TEXT_SIZE_SP, ChatBubbleStyleManager.clampTextSizeSp(28))

        assertEquals(ChatBubbleStyleManager.MIN_GLASS_OPACITY, ChatBubbleStyleManager.clampGlassOpacity(10))
        assertEquals(78, ChatBubbleStyleManager.clampGlassOpacity(78))
        assertEquals(ChatBubbleStyleManager.MAX_GLASS_OPACITY, ChatBubbleStyleManager.clampGlassOpacity(100))
    }

    @Test
    fun computeGroupPosition_handlesWindowDayAndNonGroupableBreaks() {
        val window = ChatBubbleStyleManager.GROUP_WINDOW_MS

        assertEquals(
            ChatBubbleStyleManager.GroupPosition.SINGLE,
            ChatBubbleStyleManager.computeGroupPosition(
                groupingEnabled = false,
                selfGroupable = true,
                samePrevSender = true,
                prevSameDay = true,
                prevGapMs = 1000L,
                prevGroupable = true,
                sameNextSender = true,
                nextSameDay = true,
                nextGapMs = 1000L,
                nextGroupable = true
            )
        )

        assertEquals(
            ChatBubbleStyleManager.GroupPosition.SINGLE,
            ChatBubbleStyleManager.computeGroupPosition(
                groupingEnabled = true,
                selfGroupable = false,
                samePrevSender = true,
                prevSameDay = true,
                prevGapMs = 1000L,
                prevGroupable = true,
                sameNextSender = true,
                nextSameDay = true,
                nextGapMs = 1000L,
                nextGroupable = true
            )
        )

        assertEquals(
            ChatBubbleStyleManager.GroupPosition.FIRST,
            ChatBubbleStyleManager.computeGroupPosition(
                groupingEnabled = true,
                selfGroupable = true,
                samePrevSender = true,
                prevSameDay = false,
                prevGapMs = 1000L,
                prevGroupable = true,
                sameNextSender = true,
                nextSameDay = true,
                nextGapMs = window,
                nextGroupable = true
            )
        )

        assertEquals(
            ChatBubbleStyleManager.GroupPosition.MIDDLE,
            ChatBubbleStyleManager.computeGroupPosition(
                groupingEnabled = true,
                selfGroupable = true,
                samePrevSender = true,
                prevSameDay = true,
                prevGapMs = window,
                prevGroupable = true,
                sameNextSender = true,
                nextSameDay = true,
                nextGapMs = 5000L,
                nextGroupable = true
            )
        )

        assertEquals(
            ChatBubbleStyleManager.GroupPosition.LAST,
            ChatBubbleStyleManager.computeGroupPosition(
                groupingEnabled = true,
                selfGroupable = true,
                samePrevSender = true,
                prevSameDay = true,
                prevGapMs = 2500L,
                prevGroupable = true,
                sameNextSender = true,
                nextSameDay = true,
                nextGapMs = window + 1L,
                nextGroupable = true
            )
        )

        assertEquals(
            ChatBubbleStyleManager.GroupPosition.SINGLE,
            ChatBubbleStyleManager.computeGroupPosition(
                groupingEnabled = true,
                selfGroupable = true,
                samePrevSender = true,
                prevSameDay = true,
                prevGapMs = -1L,
                prevGroupable = true,
                sameNextSender = true,
                nextSameDay = true,
                nextGapMs = 1000L,
                nextGroupable = false
            )
        )
    }

    @Test
    fun computeCornerRadiiPx_outgoingAndIncomingModes() {
        val base = 24f
        val tail = 4f
        val inner = ChatBubbleStyleManager.computeInnerRadiusPx(base, tail, density = 1f)
        assertEquals(6f, inner, 0.01f)

        // Outgoing FIRST with GROUP tails -> top-right is base, bottom-right is inner
        val outFirst = ChatBubbleStyleManager.computeCornerRadiiPx(
            baseRadiusPx = base,
            tailRadiusPx = tail,
            innerRadiusPx = inner,
            isOutgoing = true,
            groupPos = ChatBubbleStyleManager.GroupPosition.FIRST,
            tailMode = ChatBubbleStyleManager.BubbleTailMode.GROUP
        )
        assertArrayEquals(floatArrayOf(base, base, base, base, inner, inner, base, base), outFirst, 0.01f)

        // Outgoing MIDDLE with GROUP tails -> both right corners are inner
        val outMiddle = ChatBubbleStyleManager.computeCornerRadiiPx(
            baseRadiusPx = base,
            tailRadiusPx = tail,
            innerRadiusPx = inner,
            isOutgoing = true,
            groupPos = ChatBubbleStyleManager.GroupPosition.MIDDLE,
            tailMode = ChatBubbleStyleManager.BubbleTailMode.GROUP
        )
        assertArrayEquals(floatArrayOf(base, base, inner, inner, inner, inner, base, base), outMiddle, 0.01f)

        // Outgoing LAST with GROUP tails -> top-right is inner, bottom-right is tail
        val outLast = ChatBubbleStyleManager.computeCornerRadiiPx(
            baseRadiusPx = base,
            tailRadiusPx = tail,
            innerRadiusPx = inner,
            isOutgoing = true,
            groupPos = ChatBubbleStyleManager.GroupPosition.LAST,
            tailMode = ChatBubbleStyleManager.BubbleTailMode.GROUP
        )
        assertArrayEquals(floatArrayOf(base, base, inner, inner, tail, tail, base, base), outLast, 0.01f)

        // Incoming SINGLE with ALL tails -> bottom-left is tail
        val inSingleAll = ChatBubbleStyleManager.computeCornerRadiiPx(
            baseRadiusPx = base,
            tailRadiusPx = tail,
            innerRadiusPx = inner,
            isOutgoing = false,
            groupPos = ChatBubbleStyleManager.GroupPosition.SINGLE,
            tailMode = ChatBubbleStyleManager.BubbleTailMode.ALL
        )
        assertArrayEquals(floatArrayOf(base, base, base, base, base, base, tail, tail), inSingleAll, 0.01f)

        // Incoming SINGLE with NONE tails -> all base
        val inSingleNone = ChatBubbleStyleManager.computeCornerRadiiPx(
            baseRadiusPx = base,
            tailRadiusPx = tail,
            innerRadiusPx = inner,
            isOutgoing = false,
            groupPos = ChatBubbleStyleManager.GroupPosition.SINGLE,
            tailMode = ChatBubbleStyleManager.BubbleTailMode.NONE
        )
        assertArrayEquals(floatArrayOf(base, base, base, base, base, base, base, base), inSingleNone, 0.01f)
    }

    @Test
    fun paddingAndDensityCalculations_matchSpec() {
        assertArrayEquals(intArrayOf(10, 8), ChatBubbleStyleManager.computeBubblePaddingDp(ChatBubbleStyleManager.BubbleDensity.COMPACT))
        assertArrayEquals(intArrayOf(12, 10), ChatBubbleStyleManager.computeBubblePaddingDp(ChatBubbleStyleManager.BubbleDensity.NORMAL))
        assertArrayEquals(intArrayOf(14, 12), ChatBubbleStyleManager.computeBubblePaddingDp(ChatBubbleStyleManager.BubbleDensity.SPACIOUS))

        assertArrayEquals(
            intArrayOf(4, 4),
            ChatBubbleStyleManager.computeRowVerticalPaddingDp(
                ChatBubbleStyleManager.BubbleDensity.NORMAL,
                ChatBubbleStyleManager.GroupPosition.SINGLE
            )
        )
        assertArrayEquals(
            intArrayOf(1, 1),
            ChatBubbleStyleManager.computeRowVerticalPaddingDp(
                ChatBubbleStyleManager.BubbleDensity.NORMAL,
                ChatBubbleStyleManager.GroupPosition.MIDDLE
            )
        )
        assertArrayEquals(
            intArrayOf(2, 6),
            ChatBubbleStyleManager.computeRowVerticalPaddingDp(
                ChatBubbleStyleManager.BubbleDensity.SPACIOUS,
                ChatBubbleStyleManager.GroupPosition.LAST
            )
        )
    }

    @Test
    fun colorHelpers_andConfigDefaults_workDeterministically() {
        assertTrue(ChatBubbleStyleManager.isLightColor(0xFFFFFFFF.toInt()))
        assertFalse(ChatBubbleStyleManager.isLightColor(0xFF0F172A.toInt()))

        assertEquals(0xFF000000.toInt(), ChatBubbleStyleManager.blendColors(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), -0.5f))
        assertEquals(0xFFFFFFFF.toInt(), ChatBubbleStyleManager.blendColors(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 1.5f))
        val mid = ChatBubbleStyleManager.blendColors(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0.5f)
        val r = (mid ushr 16) and 0xFF
        assertTrue(r in 127..128)

        val defConfig = ChatBubbleStyleManager.BubbleStyleConfig()
        assertTrue(defConfig.isDefault())
        assertFalse(defConfig.copy(style = ChatBubbleStyleManager.BubbleStyle.GLASS).isDefault())

        assertEquals(ChatBubbleStyleManager.BubbleStyle.CLASSIC, ChatBubbleStyleManager.BubbleStyle.fromKey("unknown"))
        assertEquals(ChatBubbleStyleManager.BubbleStyle.GLASS, ChatBubbleStyleManager.BubbleStyle.fromKey("GLASS"))
        assertEquals(ChatBubbleStyleManager.BubbleTailMode.GROUP, ChatBubbleStyleManager.BubbleTailMode.fromKey(null))
        assertEquals(ChatBubbleStyleManager.BubbleDensity.SPACIOUS, ChatBubbleStyleManager.BubbleDensity.fromKey("spacious"))
        assertEquals(ChatBubbleStyleManager.IncomingBubbleTint.TRANSLUCENT, ChatBubbleStyleManager.IncomingBubbleTint.fromKey("translucent"))
    }
}
