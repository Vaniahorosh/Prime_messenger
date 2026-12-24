package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiMediaGridAndReplyTest {

    @Test
    fun computeGridLayout_producesValidNonOverlappingBoundsFor2To10Items() {
        val totalWidth = 792
        val gap = 8
        val density = 3f
        val topR = 42f
        val botR = 30f
        val seamR = 9f

        for (count in 2..10) {
            val outTiles = Array(10) { MultiMediaLayoutHelper.TileLayout() }
            val aspects = FloatArray(count) { idx ->
                when (idx % 3) {
                    0 -> 1.6f
                    1 -> 0.75f
                    else -> 1.0f
                }
            }
            val totalH = MultiMediaLayoutHelper.computeGridLayout(
                count, aspects, totalWidth, gap, density, topR, botR, seamR, outTiles
            )
            assertTrue("Total height should be positive for count=$count", totalH > 0)

            for (i in 0 until count) {
                val a = outTiles[i]
                assertTrue("Tile $i width > 0 for count=$count", a.width() > 0)
                assertTrue("Tile $i height > 0 for count=$count", a.height() > 0)
                assertTrue("Tile $i within X bounds", a.left >= 0 && a.right <= totalWidth)
                assertTrue("Tile $i within Y bounds", a.top >= 0 && a.bottom <= totalH)

                for (j in i + 1 until count) {
                    val b = outTiles[j]
                    val overlaps = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
                    assertFalse("Tiles $i and $j must not overlap for count=$count", overlaps)
                }
            }
        }
    }

    @Test
    fun computeGridLayout_adaptsTileWidthToItemAspectRatios() {
        val totalWidth = 600
        val outTiles = Array(10) { MultiMediaLayoutHelper.TileLayout() }
        // Same row of 2: wide item (1.8) + portrait item (0.6)
        MultiMediaLayoutHelper.computeGridLayout(
            2, floatArrayOf(1.8f, 0.6f), totalWidth, 6, 2f, 24f, 24f, 6f, outTiles
        )
        assertTrue("Wide tile must be wider than portrait tile", outTiles[0].width() > outTiles[1].width())

        // 3-item layout with portrait first item places tile 0 on left full-height column
        val totalH3 = MultiMediaLayoutHelper.computeGridLayout(
            3, floatArrayOf(0.65f, 1.2f, 1.2f), totalWidth, 6, 2f, 24f, 24f, 6f, outTiles
        )
        assertEquals(0, outTiles[0].left)
        assertEquals(totalH3, outTiles[0].bottom)
        assertTrue(outTiles[1].left > outTiles[0].right)
        assertTrue(outTiles[2].top > outTiles[1].bottom)
    }

    @Test
    fun resolveMultiLayoutStyle_allowsUnlimitedGridAndPreservesExplicitChoices() {
        assertEquals(MultiMediaLayoutHelper.STYLE_GRID, MultiMediaLayoutHelper.resolveMultiLayoutStyle("grid", 2))
        assertEquals(MultiMediaLayoutHelper.STYLE_GRID, MultiMediaLayoutHelper.resolveMultiLayoutStyle("grid", 10))
        assertEquals(MultiMediaLayoutHelper.STYLE_GRID, MultiMediaLayoutHelper.resolveMultiLayoutStyle("grid", 11))
        assertEquals(MultiMediaLayoutHelper.STYLE_GRID, MultiMediaLayoutHelper.resolveMultiLayoutStyle("grid", 25))
        assertEquals(MultiMediaLayoutHelper.STYLE_COLLAGE, MultiMediaLayoutHelper.resolveMultiLayoutStyle("collage", 4))
        // Legacy fallback when explicit style is null
        assertEquals(MultiMediaLayoutHelper.STYLE_GRID, MultiMediaLayoutHelper.resolveMultiLayoutStyle(null, 2))
        assertEquals(MultiMediaLayoutHelper.STYLE_COLLAGE, MultiMediaLayoutHelper.resolveMultiLayoutStyle(null, 3))
    }

    @Test
    fun replyWireRoundTrip_preservesReplyFieldsAndAttachmentIndex() {
        val suffixWithAtt = MultiMediaLayoutHelper.buildReplyWireSuffix("msg_1", "Alice", "Фото 3 из 5 · Закат", 2)
        assertTrue(suffixWithAtt.startsWith(":::REPLY:::"))
        val payloadOnly = suffixWithAtt.removePrefix(":::REPLY:::")
        val parsed = MultiMediaLayoutHelper.parseReplyWirePayload(payloadOnly)
        assertEquals("msg_1", parsed.replyToId)
        assertEquals("Alice", parsed.replyToSender)
        assertEquals("Фото 3 из 5 · Закат", parsed.replyToText)
        assertEquals(2, parsed.replyToAttachmentIndex)

        val multiHeader = "msg_99:::MULTI:4:::Привет:::SIZES:0|100|00:00|jpg:::LAYOUT:::grid$suffixWithAtt:::HEADER_END:::"
        val fromHeader = MultiMediaLayoutHelper.parseReplyFromHeader(multiHeader)
        assertEquals("msg_1", fromHeader.replyToId)
        assertEquals("Alice", fromHeader.replyToSender)
        assertEquals("Фото 3 из 5 · Закат", fromHeader.replyToText)
        assertEquals(2, fromHeader.replyToAttachmentIndex)
        assertEquals("grid", MultiMediaLayoutHelper.extractTagValue(multiHeader, ":::LAYOUT:::"))
    }

    @Test
    fun chatMessage_multiStyleAndMediaSummaryWorkCorrectly() {
        val msg = ChatMessage("Поездка", "12:30", "Bob", true, null, 100L, null, "m100")
        msg.mediaItems = listOf(
            ChatMessage.MediaItem("/p1.jpg", false, ""),
            ChatMessage.MediaItem("/v2.mp4", true, "00:12"),
            ChatMessage.MediaItem("/p3.jpg", false, "")
        )
        msg.multiMediaStyle = ChatMessage.MULTI_STYLE_GRID
        assertTrue(msg.isGridMediaLayout)
        assertEquals("Видео 2 из 3 · Поездка", msg.getMediaItemSummary(1))
        assertEquals("Фото 1 из 3 · Поездка", msg.getMediaItemSummary(0))

        msg.multiMediaStyle = ChatMessage.MULTI_STYLE_COLLAGE
        assertFalse(msg.isGridMediaLayout)
    }

    @Test
    fun attachmentSelectionHelpers_filterAndComputeRemainingInOrder() {
        val selected = MultiMediaLayoutHelper.filterIndicesInOrder(5, listOf(3, 1, 9, -1, 1))
        assertEquals(listOf(1, 3), selected.toList())

        val remainingPartial = MultiMediaLayoutHelper.computeRemainingIndices(5, setOf(1, 3))
        assertEquals(listOf(0, 2, 4), remainingPartial.toList())

        val remainingNone = MultiMediaLayoutHelper.computeRemainingIndices(3, setOf(0, 1, 2))
        assertEquals(emptyList<Int>(), remainingNone.toList())
    }
}
