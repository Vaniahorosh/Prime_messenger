package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatProtocolCompatTest {

    @Test
    fun parseFeatures_normalizesWhitespaceAndCase() {
        val features = ChatProtocolCompat.parseFeatures(" VN, multi , Grid,REPLY_ATT , edit_att ")
        assertEquals(setOf("vn", "multi", "grid", "reply_att", "edit_att"), features)
        assertTrue(ChatProtocolCompat.parseFeatures(null).isEmpty())
        assertTrue(ChatProtocolCompat.parseFeatures("   ").isEmpty())
    }

    @Test
    fun capabilities_supportLegacyPeersBelow64And65Gracefully() {
        // Older Android client (< 64) without feature advertisement
        assertFalse(ChatProtocolCompat.supportsVideoNotes(63, isDesktop = false, remoteFeatures = emptySet()))
        assertFalse(ChatProtocolCompat.supportsAttachmentReply(63, isDesktop = false, remoteFeatures = emptySet()))
        assertFalse(ChatProtocolCompat.supportsAdaptiveGridLayout(63, isDesktop = false, remoteFeatures = emptySet()))
        assertFalse(ChatProtocolCompat.supportsEditAttachments(65, isDesktop = false, remoteFeatures = emptySet()))

        // Android client v64 supports video notes & multi, not attachment-reply or adaptive grid
        assertTrue(ChatProtocolCompat.supportsVideoNotes(64, isDesktop = false, remoteFeatures = setOf("vn")))
        assertFalse(ChatProtocolCompat.supportsAttachmentReply(64, isDesktop = false, remoteFeatures = setOf("vn")))
        assertFalse(ChatProtocolCompat.supportsAdaptiveGridLayout(64, isDesktop = false, remoteFeatures = setOf("vn")))
        assertFalse(ChatProtocolCompat.supportsEditAttachments(64, isDesktop = false, remoteFeatures = setOf("vn")))

        // Android client v65+ and PrimeDesktop support full capabilities when advertised
        val fullFeatures = ChatProtocolCompat.parseFeatures(ChatProtocolCompat.HANDSHAKE_FEATURES)
        assertTrue(ChatProtocolCompat.supportsVideoNotes(65, isDesktop = false, remoteFeatures = fullFeatures))
        assertTrue(ChatProtocolCompat.supportsAttachmentReply(65, isDesktop = false, remoteFeatures = fullFeatures))
        assertTrue(ChatProtocolCompat.supportsAdaptiveGridLayout(65, isDesktop = false, remoteFeatures = fullFeatures))
        assertTrue(ChatProtocolCompat.supportsEditAttachments(65, isDesktop = false, remoteFeatures = fullFeatures))

        assertTrue(ChatProtocolCompat.supportsVideoNotes(-1, isDesktop = true, remoteFeatures = emptySet()))
        assertTrue(ChatProtocolCompat.supportsAttachmentReply(60, isDesktop = true, remoteFeatures = emptySet()))
        assertTrue(ChatProtocolCompat.supportsAdaptiveGridLayout(60, isDesktop = true, remoteFeatures = emptySet()))
        assertFalse(ChatProtocolCompat.supportsEditAttachments(60, isDesktop = true, remoteFeatures = emptySet()))
        assertTrue(ChatProtocolCompat.supportsEditAttachments(60, isDesktop = true, remoteFeatures = setOf(ChatProtocolCompat.FEATURE_EDIT_ATTACHMENTS)))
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

    @Test
    fun smartMessageType_classifiesAttachmentsAndPlainTextAccurately() {
        assertEquals(
            ChatMessage.MessageType.FILE,
            ChatMessage.detectSmartMessageType("/storage/doc.pdf", "doc.pdf", null, "", null, null)
        )
        assertEquals(
            ChatMessage.MessageType.VIDEO,
            ChatMessage.detectSmartMessageType("/storage/clip.mov", "clip.mov", null, "", null, null)
        )
        assertEquals(
            ChatMessage.MessageType.MUSIC,
            ChatMessage.detectSmartMessageType("/storage/song.mp3", "song.mp3", null, "", null, null)
        )
        assertEquals(
            ChatMessage.MessageType.VOICE,
            ChatMessage.detectSmartMessageType("/data/voices/voice_123.aac", "voice_123.aac", null, "", null, null)
        )
        assertEquals(
            ChatMessage.MessageType.STICKER,
            ChatMessage.detectSmartMessageType("/data/stickers/pack1.webp", "pack1.webp", null, "STICKER:1:Pack", null, null)
        )
        assertEquals(
            ChatMessage.MessageType.FILE,
            ChatMessage.detectSmartMessageType("/data/unknown_blob_without_ext", "blob", null, "", null, null)
        )
        assertEquals(
            ChatMessage.MessageType.VIDEO,
            ChatMessage.detectSmartMessageType("MULTI:/a.mp4|1|00:05;/b.mp4|1|00:10", null, null, "", null, null)
        )

        val plainVnText = ChatMessage("vn_something_ordinary", "12:00", "Alice", false, null, 1L, null, "m_vn")
        assertEquals(ChatMessage.MessageType.TEXT, plainVnText.messageType)
        assertFalse(plainVnText.isVideoNote)
        assertFalse(plainVnText.isVoiceMessage)
    }

    @Test
    fun hasDisplayableMessageText_handlesPlainLiteralWordsAndAttachmentPlaceholders() {
        val plainPhotoWord = ChatMessage("Фото", "12:00", "Alice", true, null, 1L, null, "m1")
        assertTrue(ChatMessage.hasDisplayableText(plainPhotoWord))

        val plainVideoWord = ChatMessage("Видео", "12:01", "Alice", true, null, 2L, null, "m2")
        assertTrue(ChatMessage.hasDisplayableText(plainVideoWord))

        val photoWithPlaceholder = ChatMessage("Фото", "12:02", "Alice", true, null, 3L, "/tmp/a.jpg", "m3")
        photoWithPlaceholder.messageType = ChatMessage.MessageType.IMAGE
        assertFalse(ChatMessage.hasDisplayableText(photoWithPlaceholder))

        val videoWithCaption = ChatMessage("Крутой закат", "12:03", "Alice", true, null, 4L, "/tmp/b.mp4", "m4")
        videoWithCaption.messageType = ChatMessage.MessageType.VIDEO
        assertTrue(ChatMessage.hasDisplayableText(videoWithCaption))
    }

    @Test
    fun videoDimensions_accountForRotationBeforeDetectingHorizontalContent() {
        val landscape = MediaPlayerActivity.computeEffectiveVideoDimensions(1920, 1080, 0)
        assertEquals(Pair(1920, 1080), landscape)
        assertTrue(MediaPlayerActivity.isHorizontalVideoDimensions(landscape!!.first, landscape.second))

        val rotatedPortrait = MediaPlayerActivity.computeEffectiveVideoDimensions(1920, 1080, 90)
        assertEquals(Pair(1080, 1920), rotatedPortrait)
        assertFalse(MediaPlayerActivity.isHorizontalVideoDimensions(rotatedPortrait!!.first, rotatedPortrait.second))

        val square = MediaPlayerActivity.computeEffectiveVideoDimensions(1080, 1080, 0)
        assertEquals(Pair(1080, 1080), square)
        assertFalse(MediaPlayerActivity.isHorizontalVideoDimensions(square!!.first, square.second))
    }
}
