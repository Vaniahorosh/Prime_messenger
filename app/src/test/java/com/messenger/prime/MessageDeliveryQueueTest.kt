package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Test

class MessageDeliveryQueueTest {

    @Test
    fun filterAndCompact_dropsExpiredEntries() {
        val now = 1_000_000_000L
        val items = listOf(
            MessageDeliveryQueue.PendingPacket("AA:BB", "old", "hello", now - 8L * 24L * 60L * 60L * 1000L),
            MessageDeliveryQueue.PendingPacket("AA:BB", "fresh", "world", now - 1000L)
        )
        val result = MessageDeliveryQueue.filterAndCompact(items, now)
        assertEquals(1, result.size)
        assertEquals("fresh", result.first().msgId)
    }

    @Test
    fun filterAndCompact_keepsNewestWhenOverLimit() {
        val now = 1_000_000L
        val items = (1..5).map { idx ->
            MessageDeliveryQueue.PendingPacket("AA:BB", "m$idx", "p$idx", now - (10 - idx) * 100L)
        }
        val result = MessageDeliveryQueue.filterAndCompact(items, now, maxItems = 3)
        assertEquals(listOf("m3", "m4", "m5"), result.map { it.msgId })
    }
}
