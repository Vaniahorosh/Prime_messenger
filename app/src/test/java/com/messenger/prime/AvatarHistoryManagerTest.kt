package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AvatarHistoryManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun deduplicateAvatarPaths_preservesFirstOccurrenceAndTrims() {
        val input = listOf(
            "  /tmp/a.jpg  ",
            "",
            "/tmp/b.jpg",
            "/tmp/a.jpg",
            "   ",
            "/tmp/c.gif"
        )
        val result = AvatarHistoryManager.deduplicateAvatarPaths(input) { a, b -> a == b }
        assertEquals(listOf("/tmp/a.jpg", "/tmp/b.jpg", "/tmp/c.gif"), result)
    }

    @Test
    fun resolveNextActiveAfterRemoval_keepsCurrentActiveWhenDifferentItemRemoved() {
        val remaining = listOf("a.jpg", "c.jpg")
        val next = AvatarHistoryManager.resolveNextActiveAfterRemoval(
            remaining = remaining,
            removedIndex = 1,
            wasRemovedActive = false,
            currentActive = "c.jpg"
        ) { a, b -> a == b }
        assertEquals("c.jpg", next)
    }

    @Test
    fun resolveNextActiveAfterRemoval_selectsNeighborWhenActiveRemoved() {
        val remaining = listOf("a.jpg", "c.jpg")
        val nextMiddle = AvatarHistoryManager.resolveNextActiveAfterRemoval(
            remaining = remaining,
            removedIndex = 1,
            wasRemovedActive = true,
            currentActive = "b.jpg"
        ) { a, b -> a == b }
        assertEquals("c.jpg", nextMiddle)

        val nextAtEnd = AvatarHistoryManager.resolveNextActiveAfterRemoval(
            remaining = remaining,
            removedIndex = 2,
            wasRemovedActive = true,
            currentActive = "d.jpg"
        ) { a, b -> a == b }
        assertEquals("c.jpg", nextAtEnd)
    }

    @Test
    fun resolveNextActiveAfterRemoval_returnsNullWhenEmpty() {
        val next = AvatarHistoryManager.resolveNextActiveAfterRemoval(
            remaining = emptyList(),
            removedIndex = 0,
            wasRemovedActive = true,
            currentActive = "a.jpg"
        ) { a, b -> a == b }
        assertNull(next)
    }

    @Test
    fun filesHaveIdenticalBytes_detectsEqualAndDifferentFiles() {
        val f1: File = tempFolder.newFile("avatar1.jpg")
        val f2: File = tempFolder.newFile("avatar2.jpg")
        val f3: File = tempFolder.newFile("avatar3.jpg")

        val payloadA = ByteArray(24_000) { (it % 251).toByte() }
        val payloadB = payloadA.clone().also { it[23_999] = (it[23_999] + 1).toByte() }

        f1.writeBytes(payloadA)
        f2.writeBytes(payloadA)
        f3.writeBytes(payloadB)

        assertTrue(AvatarHistoryManager.filesHaveIdenticalBytes(f1, f2))
        assertFalse(AvatarHistoryManager.filesHaveIdenticalBytes(f1, f3))
    }

    @Test
    fun sanitizeAvatarKeyForFilename_andSha256Prefix_produceSafeDeterministicOutput() {
        val sanitized = AvatarHistoryManager.sanitizeAvatarKeyForFilename("AA:BB:CC:11/22 User!")
        assertFalse(sanitized.contains(":"))
        assertFalse(sanitized.contains("/"))
        assertFalse(sanitized.contains(" "))

        val h1 = AvatarHistoryManager.sha256PrefixHex("avatar-v1".toByteArray(), 16)
        val h2 = AvatarHistoryManager.sha256PrefixHex("avatar-v2".toByteArray(), 16)
        assertEquals(16, h1.length)
        assertEquals(16, h2.length)
        assertNotEquals(h1, h2)
    }
}
