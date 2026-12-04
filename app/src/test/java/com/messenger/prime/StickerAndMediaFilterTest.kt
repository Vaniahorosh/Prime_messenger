package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StickerAndMediaFilterTest {

    @Test
    fun isSticker_detectsStickerByTypeCaptionPackOrPath() {
        val byType = ChatMessage("", "12:00", "u1", false, null, 1L, "/data/img.png", "m1").apply {
            messageType = ChatMessage.MessageType.STICKER
        }
        assertTrue(byType.isSticker)

        val byCaption = ChatMessage("STICKER:p1:Pack", "12:00", "u1", false, null, 2L, "/data/img.jpg", "m2").apply {
            messageType = ChatMessage.MessageType.IMAGE
        }
        assertTrue(byCaption.isSticker)

        val byReceivedPath = ChatMessage("", "12:00", "u1", false, null, 3L, "/files/received_stickers/p1/st_0.png", "m3")
        assertTrue(byReceivedPath.isSticker)

        val byPackMetadata = ChatMessage("", "12:00", "u1", false, null, 4L, "/files/rec_file_123_st.mp4", "m4").apply {
            stickerPackId = "p1"
        }
        assertTrue(byPackMetadata.isSticker)

        val normalPhoto = ChatMessage("Привет", "12:00", "u1", false, null, 5L, "/files/rec_photo_123.jpg", "m5").apply {
            messageType = ChatMessage.MessageType.IMAGE
        }
        assertFalse(normalPhoto.isSticker)
    }

    @Test
    fun formatSummaryText_returnsStickerLabelForStickerCaption() {
        assertEquals("Стикер", ChatMessage.formatSummaryText("STICKER:abc:Cool Pack"))
        assertEquals("Стикер", ChatMessage.formatSummaryText("STICKER:"))
    }

    @Test
    fun setSharedMediaList_excludesStickersAndRemapsStartIndex() {
        val photo1 = ChatMessage("", "12:00", "u1", true, null, 1L, "/files/sent_photo_1.jpg", "1").apply {
            messageType = ChatMessage.MessageType.IMAGE
        }
        val imageSticker = ChatMessage("STICKER:p1:Pack", "12:01", "u1", false, null, 2L, "/files/rec_sticker_2.png", "2").apply {
            messageType = ChatMessage.MessageType.STICKER
            stickerPackId = "p1"
            stickerPackName = "Pack"
        }
        val videoSticker = ChatMessage("STICKER:p1:Pack", "12:02", "u1", false, null, 3L, "/files/rec_file_3_st.mp4", "3").apply {
            messageType = ChatMessage.MessageType.STICKER
            stickerPackId = "p1"
        }
        val video2 = ChatMessage("", "12:03", "u1", false, null, 4L, "/files/rec_video_4.mp4", "4").apply {
            messageType = ChatMessage.MessageType.VIDEO
        }

        MediaPlayerActivity.setSharedMediaList(listOf(photo1, imageSticker, videoSticker, video2), startIndex = 3)

        val filtered = MediaPlayerActivity.sharedMediaList.orEmpty()
        assertEquals(2, filtered.size)
        assertEquals("1", filtered[0].messageId)
        assertEquals("4", filtered[1].messageId)
        assertEquals(1, MediaPlayerActivity.sharedStartIndex)
    }

    @Test
    fun buildMediaGallerySelection_resolvesExactClickedItemForDuplicateOrNullIds() {
        val firstNullId = ChatMessage("", "12:00", "u1", true, null, 1L, "/files/p0.jpg", null).apply {
            messageType = ChatMessage.MessageType.IMAGE
        }
        val albumItem0 = ChatMessage("", "12:01", "u1", false, null, 2L, "/files/album_0.jpg", "album_1").apply {
            messageType = ChatMessage.MessageType.IMAGE
        }
        val albumItem1 = ChatMessage("", "12:01", "u1", false, null, 2L, "/files/album_1.jpg", "album_1").apply {
            messageType = ChatMessage.MessageType.IMAGE
        }
        val secondNullId = ChatMessage("", "12:02", "u1", false, null, 3L, "/files/p3.mp4", null).apply {
            messageType = ChatMessage.MessageType.VIDEO
        }

        val list = listOf(firstNullId, albumItem0, albumItem1, secondNullId)

        val selAlbum0 = MediaPlayerActivity.buildMediaGallerySelection(albumItem0, list, 1)!!
        assertEquals(1, selAlbum0.startIndex)
        assertEquals("/files/album_0.jpg", selAlbum0.mediaMessages[selAlbum0.startIndex].imagePath)

        val selSecondNull = MediaPlayerActivity.buildMediaGallerySelection(secondNullId, list, 3)!!
        assertEquals(3, selSecondNull.startIndex)
        assertEquals("/files/p3.mp4", selSecondNull.mediaMessages[selSecondNull.startIndex].imagePath)
    }
}
