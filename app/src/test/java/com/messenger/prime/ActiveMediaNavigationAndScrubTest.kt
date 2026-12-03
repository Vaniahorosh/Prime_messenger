package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveMediaNavigationAndScrubTest {

    private fun sampleChats(): List<ChatModel> = listOf(
        ChatModel(id = "notes_chat_item", name = "Заметки", lastMessage = "", time = "", avatarUri = null),
        ChatModel(id = "ai_prime_chat", name = "AI Prime Chat", lastMessage = "", time = "", avatarUri = null),
        ChatModel(id = "AA:BB:CC:DD:EE:01", name = "Alice", lastMessage = "Hi", time = "12:00", avatarUri = null),
        ChatModel(id = "AA:BB:CC:DD:EE:02", name = "Device_Bob", lastMessage = "Yo", time = "12:05", avatarUri = null)
    )

    @Test
    fun resolveDestination_routesNotesVariantsToNotes() {
        val byFlag = ActiveMediaNavigationHelper.resolveDestination(
            source = ActiveMediaSource(chatName = "Something", deviceAddress = "", isNotes = true, messageId = "m1"),
            chats = sampleChats(),
            displayNameLookup = { _, name -> name },
            boundMacLookup = { null }
        )
        assertEquals(ActiveMediaNavigationTarget.Notes("m1"), byFlag)

        val byId = ActiveMediaNavigationHelper.resolveDestination(
            source = ActiveMediaSource(chatName = "", deviceAddress = "notes_chat_item", isNotes = false, messageId = "m2"),
            chats = sampleChats(),
            displayNameLookup = { _, name -> name },
            boundMacLookup = { null }
        )
        assertEquals(ActiveMediaNavigationTarget.Notes("m2"), byId)

        val byAlias = ActiveMediaNavigationHelper.resolveDestination(
            source = ActiveMediaSource(chatName = "Заметки (Избранное)", deviceAddress = "", isNotes = false, messageId = null),
            chats = sampleChats(),
            displayNameLookup = { _, name -> name },
            boundMacLookup = { null }
        )
        assertEquals(ActiveMediaNavigationTarget.Notes(null), byAlias)
    }

    @Test
    fun resolveDestination_routesAiVariantsToAiChat() {
        val byId = ActiveMediaNavigationHelper.resolveDestination(
            source = ActiveMediaSource(chatName = "", deviceAddress = "ai_prime_chat"),
            chats = sampleChats(),
            displayNameLookup = { _, name -> name },
            boundMacLookup = { null }
        )
        assertTrue(byId is ActiveMediaNavigationTarget.AiChat)

        val byListName = ActiveMediaNavigationHelper.resolveDestination(
            source = ActiveMediaSource(chatName = "AI Prime Chat", deviceAddress = ""),
            chats = sampleChats(),
            displayNameLookup = { _, name -> name },
            boundMacLookup = { null }
        )
        assertTrue(byListName is ActiveMediaNavigationTarget.AiChat)
    }

    @Test
    fun resolveDestination_matchesPeerByMacOrNameOrAliasOrBinding() {
        val byNameOnly = ActiveMediaNavigationHelper.resolveDestination(
            source = ActiveMediaSource(chatName = "Alice", deviceAddress = "", messageId = "msg_10"),
            chats = sampleChats(),
            displayNameLookup = { _, name -> name },
            boundMacLookup = { null }
        )
        assertEquals(
            ActiveMediaNavigationTarget.PeerChat("Alice", "AA:BB:CC:DD:EE:01", "msg_10"),
            byNameOnly
        )

        val byDisplayAlias = ActiveMediaNavigationHelper.resolveDestination(
            source = ActiveMediaSource(chatName = "Боб (работа)", deviceAddress = "", messageId = "msg_11"),
            chats = sampleChats(),
            displayNameLookup = { id, name -> if (id == "AA:BB:CC:DD:EE:02") "Боб (работа)" else name },
            boundMacLookup = { null }
        )
        assertEquals(
            ActiveMediaNavigationTarget.PeerChat("Device_Bob", "AA:BB:CC:DD:EE:02", "msg_11"),
            byDisplayAlias
        )

        val byBoundMac = ActiveMediaNavigationHelper.resolveDestination(
            source = ActiveMediaSource(chatName = "Bob", deviceAddress = "", messageId = "msg_12"),
            chats = sampleChats(),
            displayNameLookup = { _, name -> name },
            boundMacLookup = { if (it == "Bob") "AA:BB:CC:DD:EE:02" else null }
        )
        assertEquals(
            ActiveMediaNavigationTarget.PeerChat("Device_Bob", "AA:BB:CC:DD:EE:02", "msg_12"),
            byBoundMac
        )
    }

    @Test
    fun resolveDestination_fallsBackToMusicDialogWhenSourceEmpty() {
        val target = ActiveMediaNavigationHelper.resolveDestination(
            source = ActiveMediaSource(chatName = "", deviceAddress = ""),
            chats = sampleChats(),
            displayNameLookup = { _, name -> name },
            boundMacLookup = { null }
        )
        assertTrue(target is ActiveMediaNavigationTarget.MusicDialogFallback)
    }

    @Test
    fun scrubTimingHelper_computes200msBucketsAndSafeFallbacks() {
        assertEquals(0L, VideoScrubTimingHelper.bucketStartMs(-50L))
        assertEquals(0L, VideoScrubTimingHelper.bucketStartMs(199L))
        assertEquals(200L, VideoScrubTimingHelper.bucketStartMs(200L))
        assertEquals(1400L, VideoScrubTimingHelper.bucketStartMs(1530L))
        assertEquals("/vid.mp4_1400", VideoScrubTimingHelper.cacheKey("/vid.mp4", 1400L))

        val nearZeroFallbacks = VideoScrubTimingHelper.candidateFallbackKeys("/vid.mp4", 150L, radiusBuckets = 2)
        assertEquals(listOf("/vid.mp4_200", "/vid.mp4_400"), nearZeroFallbacks)

        val middleFallbacks = VideoScrubTimingHelper.candidateFallbackKeys("/vid.mp4", 1050L, radiusBuckets = 2)
        assertEquals(
            listOf("/vid.mp4_1200", "/vid.mp4_800", "/vid.mp4_1400", "/vid.mp4_600"),
            middleFallbacks
        )
    }
}
