package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalVideoSupportTest {

    @Test
    fun parseVideoUrl_recognizesYouTubeVariantsAndStartTime() {
        val watch = ExternalVideoSupport.parseVideoUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=1m30s")
        assertNotNull(watch)
        assertEquals(ExternalVideoSupport.VideoPlatform.YOUTUBE, watch?.platform)
        assertEquals("dQw4w9WgXcQ", watch?.videoId)
        assertEquals(90L, watch?.startSeconds)

        val short = ExternalVideoSupport.parseVideoUrl("https://youtu.be/dQw4w9WgXcQ?t=45")
        assertEquals(ExternalVideoSupport.VideoPlatform.YOUTUBE, short?.platform)
        assertEquals("dQw4w9WgXcQ", short?.videoId)
        assertEquals(45L, short?.startSeconds)

        val shorts = ExternalVideoSupport.parseVideoUrl("https://m.youtube.com/shorts/abcDEF12345")
        assertEquals(ExternalVideoSupport.VideoPlatform.YOUTUBE, shorts?.platform)
        assertEquals("abcDEF12345", shorts?.videoId)

        val live = ExternalVideoSupport.parseVideoUrl("https://www.youtube.com/live/xyz98765432")
        assertEquals(ExternalVideoSupport.VideoPlatform.YOUTUBE, live?.platform)
        assertEquals("xyz98765432", live?.videoId)
    }

    @Test
    fun parseVideoUrl_recognizesTikTokAndShortLinks() {
        val full = ExternalVideoSupport.parseVideoUrl("https://www.tiktok.com/@prime_user/video/7351234567890123456")
        assertEquals(ExternalVideoSupport.VideoPlatform.TIKTOK, full?.platform)
        assertEquals("7351234567890123456", full?.videoId)

        val shortVm = ExternalVideoSupport.parseVideoUrl("https://vm.tiktok.com/ZM6abcDEF/")
        assertEquals(ExternalVideoSupport.VideoPlatform.TIKTOK, shortVm?.platform)
        assertNull(shortVm?.videoId)
        assertTrue(ExternalVideoSupport.isAutoPlayableVideoUrl("https://vm.tiktok.com/ZM6abcDEF/"))
    }

    @Test
    fun parseVideoUrl_recognizesTwitchVodClipAndChannel() {
        val vod = ExternalVideoSupport.parseVideoUrl("https://www.twitch.tv/videos/2109876543")
        assertEquals(ExternalVideoSupport.VideoPlatform.TWITCH, vod?.platform)
        assertEquals("2109876543", vod?.videoId)

        val clip = ExternalVideoSupport.parseVideoUrl("https://clips.twitch.tv/AwesomeClipSlug123")
        assertEquals(ExternalVideoSupport.VideoPlatform.TWITCH, clip?.platform)
        assertEquals("AwesomeClipSlug123", clip?.videoId)

        val channel = ExternalVideoSupport.parseVideoUrl("https://www.twitch.tv/prime_streamer")
        assertEquals(ExternalVideoSupport.VideoPlatform.TWITCH, channel?.platform)
        assertEquals("prime_streamer", channel?.channelName)

        assertNull(ExternalVideoSupport.parseVideoUrl("https://www.twitch.tv/directory"))
    }

    @Test
    fun parseVideoUrl_recognizesRutubeVkVimeoAndDirectStreams() {
        val rutube = ExternalVideoSupport.parseVideoUrl("https://rutube.ru/video/1a2b3c4d5e6f7a8b9c0d/")
        assertEquals(ExternalVideoSupport.VideoPlatform.RUTUBE, rutube?.platform)
        assertEquals("1a2b3c4d5e6f7a8b9c0d", rutube?.videoId)

        val vk = ExternalVideoSupport.parseVideoUrl("https://vk.com/video-123456_789012345")
        assertEquals(ExternalVideoSupport.VideoPlatform.VK_VIDEO, vk?.platform)
        assertEquals("-123456", vk?.ownerId)
        assertEquals("789012345", vk?.videoId)

        val vimeo = ExternalVideoSupport.parseVideoUrl("https://vimeo.com/76979871")
        assertEquals(ExternalVideoSupport.VideoPlatform.VIMEO, vimeo?.platform)
        assertEquals("76979871", vimeo?.videoId)

        val hls = ExternalVideoSupport.parseVideoUrl("https://cdn.example.com/live/stream.m3u8?token=abc")
        assertEquals(ExternalVideoSupport.VideoPlatform.DIRECT_STREAM, hls?.platform)
        assertTrue(ExternalVideoSupport.isDirectVideoStreamUrl("https://cdn.example.com/video.mp4"))
        assertTrue(ExternalVideoSupport.isDirectVideoStreamUrl("https://cdn.example.com/manifest.mpd"))
    }

    @Test
    fun isAutoPlayableVideoUrl_returnsFalseForRegularWebsites() {
        assertFalse(ExternalVideoSupport.isAutoPlayableVideoUrl("https://github.com/Vaniahorosh/Prime_messenger"))
        assertFalse(ExternalVideoSupport.isAutoPlayableVideoUrl("https://www.google.com/search?q=prime"))
        assertFalse(ExternalVideoSupport.isAutoPlayableVideoUrl("https://www.youtube.com/results?search_query=music"))
    }
}
