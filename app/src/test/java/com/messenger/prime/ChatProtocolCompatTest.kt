package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatProtocolCompatTest {

    @Test
    fun parseFeatures_normalizesWhitespaceAndCase() {
        val features = ChatProtocolCompat.parseFeatures(" VN, multi , Grid,REPLY_ATT , ")
        assertEquals(setOf("vn", "multi", "grid", "reply_att"), features)
        assertTrue(ChatProtocolCompat.parseFeatures(null).isEmpty())
        assertTrue(ChatProtocolCompat.parseFeatures("   ").isEmpty())
    }

    @Test
    fun capabilities_supportLegacyPeersBelow64And65Gracefully() {
        // Older Android client (< 64) without feature advertisement
        assertFalse(ChatProtocolCompat.supportsVideoNotes(63, isDesktop = false, remoteFeatures = emptySet()))
        assertFalse(ChatProtocolCompat.supportsAttachmentReply(63, isDesktop = false, remoteFeatures = emptySet()))
        assertFalse(ChatProtocolCompat.supportsAdaptiveGridLayout(63, isDesktop = false, remoteFeatures = emptySet()))

        // Android client v64 supports video notes & multi, not attachment-reply or adaptive grid
        assertTrue(ChatProtocolCompat.supportsVideoNotes(64, isDesktop = false, remoteFeatures = setOf("vn")))
        assertFalse(ChatProtocolCompat.supportsAttachmentReply(64, isDesktop = false, remoteFeatures = setOf("vn")))
        assertFalse(ChatProtocolCompat.supportsAdaptiveGridLayout(64, isDesktop = false, remoteFeatures = setOf("vn")))

        // Android client v65+ and PrimeDesktop support full capabilities
        val fullFeatures = ChatProtocolCompat.parseFeatures(ChatProtocolCompat.HANDSHAKE_FEATURES)
        assertTrue(ChatProtocolCompat.supportsVideoNotes(65, isDesktop = false, remoteFeatures = fullFeatures))
        assertTrue(ChatProtocolCompat.supportsAttachmentReply(65, isDesktop = false, remoteFeatures = fullFeatures))
        assertTrue(ChatProtocolCompat.supportsAdaptiveGridLayout(65, isDesktop = false, remoteFeatures = fullFeatures))

        assertTrue(ChatProtocolCompat.supportsVideoNotes(-1, isDesktop = true, remoteFeatures = emptySet()))
        assertTrue(ChatProtocolCompat.supportsAttachmentReply(60, isDesktop = true, remoteFeatures = emptySet()))
        assertTrue(ChatProtocolCompat.supportsAdaptiveGridLayout(60, isDesktop = true, remoteFeatures = emptySet()))
    }

    @Test
    fun sanitizeReplyAttachmentIndex_omitsAttachmentTagForLegacyRecipients() {
        val rawIndex = 2
        val legacyIndex = ChatProtocolCompat.sanitizeReplyAttachmentIndex(rawIndex, supportsAttachmentReply = false)
        assertEquals(-1, legacyIndex)
        val legacySuffix = MultiMediaLayoutHelper.buildReplyWireSuffix("m1", "Alice", "Фото", legacyIndex)
        assertFalse(legacySuffix.contains(":::REPLY_ATT:::"))

        val modernIndex = ChatProtocolCompat.sanitizeReplyAttachmentIndex(rawIndex, supportsAttachmentReply = true)
        assertEquals(2, modernIndex)
        val modernSuffix = MultiMediaLayoutHelper.buildReplyWireSuffix("m1", "Alice", "Фото", modernIndex)
        assertTrue(modernSuffix.contains(":::REPLY_ATT:::2"))
    }

    @Test
    fun contourWavelength_closesIntegerNumberOfWavesAroundPerimeter() {
        val perimeter = 628.3185f // r = 100px circle
        val wavelength = PrimeWaterLoadingView.computeContourWavelength(perimeter, density = 3f)
        val waveCount = perimeter / wavelength
        assertTrue("Expected >= 8 waves around contour, got $waveCount", waveCount >= 8f)
        assertEquals(Math.round(waveCount).toFloat(), waveCount, 0.001f)
    }
}
