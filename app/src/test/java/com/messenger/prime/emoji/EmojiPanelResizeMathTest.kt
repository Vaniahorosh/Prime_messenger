package com.messenger.prime.emoji

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiPanelResizeMathTest {

    @Test
    fun computePanelHeightBounds_capsByRatioOnTallScreen() {
        val density = 3f
        val rootHeight = 2400 // 800dp
        val bounds = EmojiPanelResizeMath.computePanelHeightBounds(
            rootHeightPx = rootHeight,
            topBoundaryPx = (112f * density).toInt(),
            bottomMarginPx = (24f * density).toInt(),
            otherBottomHeightPx = (64f * density).toInt(),
            density = density
        )

        assertEquals((180f * density).toInt(), bounds.minHeightPx)
        assertEquals((rootHeight * 0.65f).toInt(), bounds.maxHeightPx)
        assertTrue(bounds.minHeightPx <= bounds.maxHeightPx)
    }

    @Test
    fun computePanelHeightBounds_respectsHeaderAndBannersClearance() {
        val density = 3f
        val rootHeight = 1800 // 600dp
        val topBoundary = (240f * density).toInt() // header + pinned/music banner + gap
        val bottomMargin = (48f * density).toInt() // 3-button nav bar
        val otherBottom = (120f * density).toInt() // input + reply bar + margin

        val bounds = EmojiPanelResizeMath.computePanelHeightBounds(
            rootHeightPx = rootHeight,
            topBoundaryPx = topBoundary,
            bottomMarginPx = bottomMargin,
            otherBottomHeightPx = otherBottom,
            density = density
        )

        val expectedGeometryMax = rootHeight - bottomMargin - otherBottom - topBoundary
        assertEquals(expectedGeometryMax, bounds.maxHeightPx)
        assertTrue(bounds.maxHeightPx < (rootHeight * 0.65f).toInt())
        assertTrue(bounds.minHeightPx <= bounds.maxHeightPx)
    }

    @Test
    fun computePanelHeightBounds_keepsMinLessOrEqualMaxInCompactLandscape() {
        val density = 3f
        val bounds = EmojiPanelResizeMath.computePanelHeightBounds(
            rootHeightPx = 960, // 320dp landscape
            topBoundaryPx = (100f * density).toInt(),
            bottomMarginPx = (16f * density).toInt(),
            otherBottomHeightPx = (64f * density).toInt(),
            density = density
        )

        assertTrue(bounds.minHeightPx <= bounds.maxHeightPx)
        assertTrue(bounds.maxHeightPx >= (120f * density).toInt())
    }

    @Test
    fun evaluateDragMove_clampsExpansionAtMaxHeight() {
        val density = 3f
        val bounds = EmojiPanelBounds(minHeightPx = 540, maxHeightPx = 1560)
        val startRawY = 1400f
        val startHeight = 960

        val result = EmojiPanelResizeMath.evaluateDragMove(
            rawY = 200f, // huge upward drag
            dragStartRawY = startRawY,
            dragStartHeightPx = startHeight,
            bounds = bounds,
            bottomCloseThresholdRawY = 2280f,
            density = density
        )

        assertEquals(1560, result.targetPanelHeightPx)
        assertFalse(result.isCollapsing)
        assertFalse(result.isAtBottomCloseZone)
    }

    @Test
    fun evaluateDragMove_doesNotCloseWhenPulledBelowMinBeforeReachingBottom() {
        val density = 3f
        val bounds = EmojiPanelBounds(minHeightPx = 540, maxHeightPx = 1560)
        val startRawY = 1400f
        val startHeight = 960
        // minH handle position is 1400 + (960 - 540) = 1820; bottom close threshold is 2280
        val midCollapseRawY = 2050f

        val result = EmojiPanelResizeMath.evaluateDragMove(
            rawY = midCollapseRawY,
            dragStartRawY = startRawY,
            dragStartHeightPx = startHeight,
            bounds = bounds,
            bottomCloseThresholdRawY = 2280f,
            density = density
        )

        assertEquals(540, result.targetPanelHeightPx)
        assertTrue(result.isCollapsing)
        assertTrue(result.collapseProgress in 0.45f..0.55f)
        assertFalse(result.isAtBottomCloseZone)
    }

    @Test
    fun evaluateDragMove_closesOnlyWhenFingerReachesVeryBottomAndRecoversIfDraggedBackUp() {
        val density = 3f
        val bounds = EmojiPanelBounds(minHeightPx = 540, maxHeightPx = 1560)
        val startRawY = 1400f
        val startHeight = 960
        val bottomThreshold = 2280f

        val atBottom = EmojiPanelResizeMath.evaluateDragMove(
            rawY = 2285f,
            dragStartRawY = startRawY,
            dragStartHeightPx = startHeight,
            bounds = bounds,
            bottomCloseThresholdRawY = bottomThreshold,
            density = density
        )
        assertTrue(atBottom.isCollapsing)
        assertEquals(1f, atBottom.collapseProgress, 0.0001f)
        assertTrue(atBottom.isAtBottomCloseZone)

        val pulledBackJustAboveBottom = EmojiPanelResizeMath.evaluateDragMove(
            rawY = 2220f,
            dragStartRawY = startRawY,
            dragStartHeightPx = startHeight,
            bounds = bounds,
            bottomCloseThresholdRawY = bottomThreshold,
            density = density
        )
        assertTrue(pulledBackJustAboveBottom.isCollapsing)
        assertFalse(pulledBackJustAboveBottom.isAtBottomCloseZone)

        val pulledBackAboveMin = EmojiPanelResizeMath.evaluateDragMove(
            rawY = 1700f,
            dragStartRawY = startRawY,
            dragStartHeightPx = startHeight,
            bounds = bounds,
            bottomCloseThresholdRawY = bottomThreshold,
            density = density
        )
        assertFalse(pulledBackAboveMin.isCollapsing)
        assertFalse(pulledBackAboveMin.isAtBottomCloseZone)
        assertEquals(660, pulledBackAboveMin.targetPanelHeightPx)
    }
}
