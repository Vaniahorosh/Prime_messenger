package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalMusicSupportTest {

    @Test
    fun parseMusicUrl_recognizesMajorMusicPlatformsAndDirectAudio() {
        val spotify = ExternalMusicSupport.parseMusicUrl("https://open.spotify.com/intl-ru/track/4cOdK2wGLETKBW3PvgPWqT?si=123")
        assertNotNull(spotify)
        assertEquals(ExternalMusicSupport.MusicPlatform.SPOTIFY, spotify?.platform)
        assertEquals("4cOdK2wGLETKBW3PvgPWqT", spotify?.trackId)
        assertTrue(spotify?.isSingleTrack == true)

        val spotifyShort = ExternalMusicSupport.parseMusicUrl("https://spotify.link/abcDEF123")
        assertEquals(ExternalMusicSupport.MusicPlatform.SPOTIFY, spotifyShort?.platform)

        val apple = ExternalMusicSupport.parseMusicUrl("https://music.apple.com/us/album/never-gonna-give-you-up/1559523357?i=1559523364")
        assertEquals(ExternalMusicSupport.MusicPlatform.APPLE_MUSIC, apple?.platform)
        assertEquals("1559523364", apple?.trackId)
        assertTrue(apple?.isSingleTrack == true)

        val appleSong = ExternalMusicSupport.parseMusicUrl("https://music.apple.com/ru/song/track-name/1700000001")
        assertEquals(ExternalMusicSupport.MusicPlatform.APPLE_MUSIC, appleSong?.platform)
        assertEquals("1700000001", appleSong?.trackId)

        val deezer = ExternalMusicSupport.parseMusicUrl("https://www.deezer.com/en/track/3135556")
        assertEquals(ExternalMusicSupport.MusicPlatform.DEEZER, deezer?.platform)
        assertEquals("3135556", deezer?.trackId)

        val deezerShort = ExternalMusicSupport.parseMusicUrl("https://deezer.page.link/xyz987")
        assertEquals(ExternalMusicSupport.MusicPlatform.DEEZER, deezerShort?.platform)

        val yandex = ExternalMusicSupport.parseMusicUrl("https://music.yandex.ru/album/12345/track/67890")
        assertEquals(ExternalMusicSupport.MusicPlatform.YANDEX_MUSIC, yandex?.platform)
        assertEquals("67890", yandex?.trackId)

        val vk = ExternalMusicSupport.parseMusicUrl("https://music.vk.com/audio12345_67890")
        assertEquals(ExternalMusicSupport.MusicPlatform.VK_MUSIC, vk?.platform)

        val sc = ExternalMusicSupport.parseMusicUrl("https://soundcloud.com/artist-name/track-title")
        assertEquals(ExternalMusicSupport.MusicPlatform.SOUNDCLOUD, sc?.platform)
        assertTrue(sc?.isSingleTrack == true)

        val bc = ExternalMusicSupport.parseMusicUrl("https://artist.bandcamp.com/track/demo-song")
        assertEquals(ExternalMusicSupport.MusicPlatform.BANDCAMP, bc?.platform)
        assertTrue(bc?.isSingleTrack == true)

        val ytMusic = ExternalMusicSupport.parseMusicUrl("https://music.youtube.com/watch?v=dQw4w9WgXcQ")
        assertEquals(ExternalMusicSupport.MusicPlatform.YOUTUBE_MUSIC, ytMusic?.platform)
        assertEquals("dQw4w9WgXcQ", ytMusic?.trackId)

        val tidal = ExternalMusicSupport.parseMusicUrl("https://listen.tidal.com/track/12345678")
        assertEquals(ExternalMusicSupport.MusicPlatform.TIDAL, tidal?.platform)
        assertEquals("12345678", tidal?.trackId)

        val direct = ExternalMusicSupport.parseMusicUrl("https://cdn.example.com/audio/song.flac?token=1")
        assertEquals(ExternalMusicSupport.MusicPlatform.DIRECT_AUDIO, direct?.platform)
        assertTrue(ExternalMusicSupport.isDirectAudioUrl("https://cdn.example.com/audio/song.mp3"))

        assertNull(ExternalMusicSupport.parseMusicUrl("https://github.com/Vaniahorosh/Prime_messenger"))
        assertNull(ExternalMusicSupport.parseMusicUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
    }

    @Test
    fun parseDeezerTrackJson_extractsMetadataAndPreviewStream() {
        val json = """
            {
              "id": 3135556,
              "title_short": "Harder, Better, Faster, Stronger",
              "duration": 224,
              "preview": "https://cdns-preview-d.dzcdn.net/stream/c-example.mp3",
              "artist": { "name": "Daft Punk" },
              "album": { "cover_big": "https://e-cdns-images.dzcdn.net/images/cover/abc/500x500.jpg" }
            }
        """.trimIndent()

        val parsed = ExternalMusicSupport.parseDeezerTrackJson(json, "https://www.deezer.com/track/3135556")
        assertNotNull(parsed)
        assertEquals(ExternalMusicSupport.MusicPlatform.DEEZER, parsed?.platform)
        assertEquals("Harder, Better, Faster, Stronger", parsed?.title)
        assertEquals("Daft Punk", parsed?.artist)
        assertEquals("https://cdns-preview-d.dzcdn.net/stream/c-example.mp3", parsed?.streamUrl)
        assertEquals("https://e-cdns-images.dzcdn.net/images/cover/abc/500x500.jpg", parsed?.coverUrl)
        assertEquals(30_000L, parsed?.durationMs)
        assertTrue(parsed?.isPreview == true)
        assertTrue(parsed?.isPlayableInPrimePlayer == true)
    }

    @Test
    fun parseItunesLookupJson_extractsTrackPreviewAndUpscaledArtwork() {
        val json = """
            {
              "resultCount": 1,
              "results": [
                {
                  "wrapperType": "track",
                  "trackName": "Midnight City",
                  "artistName": "M83",
                  "artworkUrl100": "https://is1-ssl.mzstatic.com/image/thumb/100x100bb.jpg",
                  "previewUrl": "https://audio-ssl.itunes.apple.com/itunes-assets/example.m4a",
                  "trackTimeMillis": 243000
                }
              ]
            }
        """.trimIndent()

        val parsed = ExternalMusicSupport.parseItunesLookupJson(json, "https://music.apple.com/us/album/id1?i=2")
        assertNotNull(parsed)
        assertEquals(ExternalMusicSupport.MusicPlatform.APPLE_MUSIC, parsed?.platform)
        assertEquals("Midnight City", parsed?.title)
        assertEquals("M83", parsed?.artist)
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/600x600bb.jpg", parsed?.coverUrl)
        assertEquals("https://audio-ssl.itunes.apple.com/itunes-assets/example.m4a", parsed?.streamUrl)
        assertTrue(parsed?.isPreview == true)
    }

    @Test
    fun parseSpotifyEmbedHtml_extractsNextDataEntityAndPreview() {
        val html = """
            <html>
              <body>
                <script id="__NEXT_DATA__" type="application/json">
                  {
                    "props": {
                      "pageProps": {
                        "state": {
                          "data": {
                            "entity": {
                              "name": "Starlight",
                              "artists": [{ "name": "Muse" }],
                              "coverArt": {
                                "sources": [{ "url": "https://i.scdn.co/image/cover123" }]
                              },
                              "audioPreview": {
                                "url": "https://p.scdn.co/mp3-preview/sample123"
                              },
                              "duration": 240000
                            }
                          }
                        }
                      }
                    }
                  }
                </script>
              </body>
            </html>
        """.trimIndent()

        val parsed = ExternalMusicSupport.parseSpotifyEmbedHtml(html, "https://open.spotify.com/track/abc")
        assertNotNull(parsed)
        assertEquals(ExternalMusicSupport.MusicPlatform.SPOTIFY, parsed?.platform)
        assertEquals("Starlight", parsed?.title)
        assertEquals("Muse", parsed?.artist)
        assertEquals("https://i.scdn.co/image/cover123", parsed?.coverUrl)
        assertEquals("https://p.scdn.co/mp3-preview/sample123", parsed?.streamUrl)
        assertTrue(parsed?.isPreview == true)
    }

    @Test
    fun parseBandcampHtml_extractsFullMp3Stream() {
        val html = """
            <html>
              <head>
                <meta property="og:image" content="https://f4.bcbits.com/img/a123_10.jpg" />
              </head>
              <body>
                <script data-tralbum='{"artist":"Synth Artist","trackinfo":[{"title":"Neon Horizon","duration":185.5,"file":{"mp3-128":"https://t4.bcbits.com/stream/sample.mp3"}}]}'></script>
              </body>
            </html>
        """.trimIndent()

        val parsed = ExternalMusicSupport.parseBandcampHtml(html, "https://artist.bandcamp.com/track/neon-horizon")
        assertNotNull(parsed)
        assertEquals(ExternalMusicSupport.MusicPlatform.BANDCAMP, parsed?.platform)
        assertEquals("Neon Horizon", parsed?.title)
        assertEquals("Synth Artist", parsed?.artist)
        assertEquals("https://t4.bcbits.com/stream/sample.mp3", parsed?.streamUrl)
        assertFalse(parsed?.isPreview == true)
        assertEquals(185_500L, parsed?.durationMs)
    }
}
