package com.messenger.prime

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

object ExternalMusicSupport {

    enum class MusicPlatform(val displayName: String) {
        DIRECT_AUDIO("Аудио"),
        DEEZER("Deezer"),
        APPLE_MUSIC("Apple Music"),
        SPOTIFY("Spotify"),
        SOUNDCLOUD("SoundCloud"),
        BANDCAMP("Bandcamp"),
        YANDEX_MUSIC("Яндекс Музыка"),
        VK_MUSIC("VK Музыка"),
        YOUTUBE_MUSIC("YouTube Music"),
        TIDAL("Tidal")
    }

    data class ParsedMusicLink(
        val platform: MusicPlatform,
        val originalUrl: String,
        val trackId: String? = null,
        val isSingleTrack: Boolean = true
    )

    data class ResolvedMusicTrack(
        val platform: MusicPlatform,
        val originalUrl: String,
        val title: String,
        val artist: String,
        val coverUrl: String? = null,
        val streamUrl: String? = null,
        val durationMs: Long = 0L,
        val isPreview: Boolean = false
    ) {
        val isPlayableInPrimePlayer: Boolean
            get() = !streamUrl.isNullOrBlank()
    }

    private val DIRECT_AUDIO_EXTENSIONS = setOf(
        "mp3", "m4a", "aac", "ogg", "opus", "flac", "wav", "weba"
    )
    private val NUMERIC_ID_REGEX = Regex("^\\d{4,20}$")
    private val SPOTIFY_ID_REGEX = Regex("^[A-Za-z0-9]{10,32}$")
    private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{6,20}$")

    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    @JvmStatic
    fun normalizeUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim() ?: return null
        if (trimmed.isEmpty()) return null
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> null
        }
    }

    @JvmStatic
    fun isDirectAudioUrl(rawUrl: String?): Boolean {
        val url = normalizeUrl(rawUrl) ?: return false
        return try {
            val uri = URI(url)
            val path = (uri.path ?: "").lowercase(Locale.US)
            val ext = path.substringAfterLast('/', "").substringAfterLast('.', "")
            ext in DIRECT_AUDIO_EXTENSIONS
        } catch (_: Exception) {
            false
        }
    }

    @JvmStatic
    fun isMusicUrl(rawUrl: String?): Boolean = parseMusicUrl(rawUrl) != null

    @JvmStatic
    fun parseMusicUrl(rawUrl: String?): ParsedMusicLink? {
        val url = normalizeUrl(rawUrl) ?: return null
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return null
        }
        val host = (uri.host ?: "").lowercase(Locale.US)
            .removePrefix("www.")
            .removePrefix("m.")
        val path = uri.path.orEmpty()
        val segments = path.split('/').filter { it.isNotEmpty() }
        val queryMap = parseQueryParams(uri.rawQuery)

        if (isDirectAudioUrl(url)) {
            return ParsedMusicLink(
                platform = MusicPlatform.DIRECT_AUDIO,
                originalUrl = url,
                isSingleTrack = true
            )
        }

        // YouTube Music
        if (host == "music.youtube.com") {
            val vid = queryMap["v"]?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
            if (vid != null || segments.firstOrNull() == "playlist" || segments.firstOrNull() == "browse") {
                return ParsedMusicLink(
                    platform = MusicPlatform.YOUTUBE_MUSIC,
                    originalUrl = url,
                    trackId = vid,
                    isSingleTrack = vid != null
                )
            }
        }

        // Spotify (open.spotify.com/track/{id}, /intl-xx/track/{id}, spotify.link)
        if (host == "open.spotify.com") {
            val trackIdx = segments.indexOf("track")
            if (trackIdx >= 0 && trackIdx + 1 < segments.size) {
                val id = segments[trackIdx + 1].takeIf { SPOTIFY_ID_REGEX.matches(it) }
                if (id != null) {
                    return ParsedMusicLink(
                        platform = MusicPlatform.SPOTIFY,
                        originalUrl = url,
                        trackId = id,
                        isSingleTrack = true
                    )
                }
            }
            if (segments.any { it in setOf("album", "playlist", "episode", "artist") }) {
                return ParsedMusicLink(
                    platform = MusicPlatform.SPOTIFY,
                    originalUrl = url,
                    trackId = null,
                    isSingleTrack = false
                )
            }
        }
        if (host == "spotify.link" || host == "spoti.fi") {
            if (segments.isNotEmpty()) {
                return ParsedMusicLink(
                    platform = MusicPlatform.SPOTIFY,
                    originalUrl = url,
                    isSingleTrack = true
                )
            }
        }

        // Apple Music / iTunes
        if (host == "music.apple.com" || host == "itunes.apple.com") {
            val iTrackId = queryMap["i"]?.takeIf { NUMERIC_ID_REGEX.matches(it) }
            if (iTrackId != null) {
                return ParsedMusicLink(
                    platform = MusicPlatform.APPLE_MUSIC,
                    originalUrl = url,
                    trackId = iTrackId,
                    isSingleTrack = true
                )
            }
            val songIdx = segments.indexOf("song")
            if (songIdx >= 0) {
                val songId = segments.lastOrNull()?.takeIf { NUMERIC_ID_REGEX.matches(it) }
                if (songId != null) {
                    return ParsedMusicLink(
                        platform = MusicPlatform.APPLE_MUSIC,
                        originalUrl = url,
                        trackId = songId,
                        isSingleTrack = true
                    )
                }
            }
            if (segments.any { it in setOf("album", "playlist", "music-video", "artist") }) {
                return ParsedMusicLink(
                    platform = MusicPlatform.APPLE_MUSIC,
                    originalUrl = url,
                    trackId = null,
                    isSingleTrack = false
                )
            }
        }

        // Deezer
        if (host == "deezer.com" || host == "link.deezer.com" || host == "deezer.page.link") {
            val trackIdx = segments.indexOf("track")
            if (trackIdx >= 0 && trackIdx + 1 < segments.size) {
                val id = segments[trackIdx + 1].takeIf { NUMERIC_ID_REGEX.matches(it) }
                if (id != null) {
                    return ParsedMusicLink(
                        platform = MusicPlatform.DEEZER,
                        originalUrl = url,
                        trackId = id,
                        isSingleTrack = true
                    )
                }
            }
            if (host == "link.deezer.com" || host == "deezer.page.link" ||
                segments.any { it in setOf("album", "playlist", "artist") }
            ) {
                return ParsedMusicLink(
                    platform = MusicPlatform.DEEZER,
                    originalUrl = url,
                    trackId = null,
                    isSingleTrack = false
                )
            }
        }

        // SoundCloud
        if (host == "soundcloud.com" || host == "on.soundcloud.com") {
            val first = segments.firstOrNull()?.lowercase(Locale.US).orEmpty()
            val reserved = setOf("", "discover", "stream", "search", "charts", "upload", "pro", "pages")
            if (segments.size >= 2 && first !in reserved) {
                val isPlaylist = segments.getOrNull(1) == "sets"
                return ParsedMusicLink(
                    platform = MusicPlatform.SOUNDCLOUD,
                    originalUrl = url,
                    isSingleTrack = !isPlaylist
                )
            }
            if (host == "on.soundcloud.com" && segments.isNotEmpty()) {
                return ParsedMusicLink(
                    platform = MusicPlatform.SOUNDCLOUD,
                    originalUrl = url,
                    isSingleTrack = true
                )
            }
        }

        // Bandcamp
        if (host.endsWith(".bandcamp.com") && segments.size >= 2) {
            if (segments[0] == "track" || segments[0] == "album") {
                return ParsedMusicLink(
                    platform = MusicPlatform.BANDCAMP,
                    originalUrl = url,
                    isSingleTrack = segments[0] == "track"
                )
            }
        }

        // Yandex Music
        if (host == "music.yandex.ru" || host == "music.yandex.com" || host == "music.yandex.by" || host == "music.yandex.kz") {
            val trackIdx = segments.indexOf("track")
            val trackId = if (trackIdx >= 0 && trackIdx + 1 < segments.size) segments[trackIdx + 1] else null
            if (segments.isNotEmpty()) {
                return ParsedMusicLink(
                    platform = MusicPlatform.YANDEX_MUSIC,
                    originalUrl = url,
                    trackId = trackId,
                    isSingleTrack = trackId != null
                )
            }
        }

        // VK Music
        if (host == "music.vk.com" ||
            (host == "vk.com" && (path.startsWith("/audio") || path.startsWith("/music")))
        ) {
            return ParsedMusicLink(
                platform = MusicPlatform.VK_MUSIC,
                originalUrl = url,
                isSingleTrack = path.startsWith("/audio")
            )
        }

        // Tidal
        if (host == "tidal.com" || host == "listen.tidal.com") {
            val trackIdx = segments.indexOf("track")
            val trackId = if (trackIdx >= 0 && trackIdx + 1 < segments.size) segments[trackIdx + 1] else null
            if (segments.isNotEmpty()) {
                return ParsedMusicLink(
                    platform = MusicPlatform.TIDAL,
                    originalUrl = url,
                    trackId = trackId,
                    isSingleTrack = trackId != null
                )
            }
        }

        return null
    }

    @JvmStatic
    fun resolveMusicLink(rawUrl: String): ResolvedMusicTrack? {
        var parsed = parseMusicUrl(rawUrl) ?: return null
        var finalUrl = parsed.originalUrl

        if (parsed.platform == MusicPlatform.DIRECT_AUDIO) {
            val fileName = finalUrl.substringBefore('?').substringAfterLast('/').ifBlank { "Аудиозапись" }
            return ResolvedMusicTrack(
                platform = MusicPlatform.DIRECT_AUDIO,
                originalUrl = finalUrl,
                title = decodeUrlPart(fileName).substringBeforeLast('.').ifBlank { fileName },
                artist = URI(finalUrl).host.orEmpty().removePrefix("www.").ifBlank { "Аудио" },
                streamUrl = finalUrl,
                isPreview = false
            )
        }

        // Follow short links (spotify.link, deezer.page.link, on.soundcloud.com) if needed
        val host = runCatching { URI(finalUrl).host.orEmpty().lowercase(Locale.US) }.getOrDefault("")
        if (host.contains("spotify.link") || host.contains("spoti.fi") ||
            host.contains("deezer.page.link") || host.contains("link.deezer.com") ||
            host.contains("on.soundcloud.com")
        ) {
            val redirected = resolveRedirectUrl(finalUrl)
            if (!redirected.isNullOrBlank()) {
                finalUrl = redirected
                parseMusicUrl(finalUrl)?.let { parsed = it }
            }
        }

        return when (parsed.platform) {
            MusicPlatform.DEEZER -> resolveDeezer(parsed, finalUrl)
            MusicPlatform.APPLE_MUSIC -> resolveAppleMusic(parsed, finalUrl)
            MusicPlatform.SPOTIFY -> resolveSpotify(parsed, finalUrl)
            MusicPlatform.BANDCAMP -> resolveBandcamp(parsed, finalUrl)
            MusicPlatform.SOUNDCLOUD -> resolveSoundCloud(finalUrl)
            MusicPlatform.YOUTUBE_MUSIC -> resolveYouTubeMusic(parsed, finalUrl)
            MusicPlatform.YANDEX_MUSIC,
            MusicPlatform.VK_MUSIC,
            MusicPlatform.TIDAL -> resolveGenericMusicOg(parsed, finalUrl)
            MusicPlatform.DIRECT_AUDIO -> ResolvedMusicTrack(
                platform = MusicPlatform.DIRECT_AUDIO,
                originalUrl = finalUrl,
                title = "Аудиозапись",
                artist = "Аудио",
                streamUrl = finalUrl
            )
        }
    }

    private fun resolveDeezer(parsed: ParsedMusicLink, url: String): ResolvedMusicTrack {
        val trackId = parsed.trackId
        if (!trackId.isNullOrBlank()) {
            try {
                val jsonStr = fetchString("https://api.deezer.com/track/$trackId")
                if (!jsonStr.isNullOrBlank()) {
                    parseDeezerTrackJson(jsonStr, url)?.let { return it }
                }
            } catch (_: Exception) {}
        }
        return resolveGenericMusicOg(parsed, url)
    }

    internal fun parseDeezerTrackJson(jsonStr: String, originalUrl: String): ResolvedMusicTrack? {
        return try {
            val json = parseJsonObject(jsonStr) ?: return null
            if (json.has("error")) return null
            val title = json.str("title_short").ifBlank { json.str("title") }
            if (title.isBlank()) return null
            val artist = json.obj("artist")?.str("name").orEmpty().ifBlank { "Deezer" }
            val album = json.obj("album")
            val cover = album?.str("cover_xl")?.takeIf { it.startsWith("http") }
                ?: album?.str("cover_big")?.takeIf { it.startsWith("http") }
                ?: album?.str("cover_medium")?.takeIf { it.startsWith("http") }
            val preview = json.str("preview").takeIf { it.startsWith("http") }
            val durSec = json.lng("duration", 0L)
            val durMs = if (preview != null) minOf(30_000L, if (durSec > 0L) durSec * 1000L else 30_000L) else durSec * 1000L
            ResolvedMusicTrack(
                platform = MusicPlatform.DEEZER,
                originalUrl = originalUrl,
                title = title,
                artist = artist,
                coverUrl = cover,
                streamUrl = preview,
                durationMs = durMs,
                isPreview = preview != null
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveAppleMusic(parsed: ParsedMusicLink, url: String): ResolvedMusicTrack {
        val trackId = parsed.trackId
        if (!trackId.isNullOrBlank()) {
            try {
                val jsonStr = fetchString("https://itunes.apple.com/lookup?id=$trackId&entity=song")
                if (!jsonStr.isNullOrBlank()) {
                    parseItunesLookupJson(jsonStr, url)?.let { return it }
                }
            } catch (_: Exception) {}
        }
        return resolveGenericMusicOg(parsed, url)
    }

    internal fun parseItunesLookupJson(jsonStr: String, originalUrl: String): ResolvedMusicTrack? {
        return try {
            val root = parseJsonObject(jsonStr) ?: return null
            val results = root.arr("results") ?: return null
            if (results.size() == 0) return null
            var songObj: JsonObject? = null
            for (i in 0 until results.size()) {
                val obj = results[i].asObjOrNull() ?: continue
                if (obj.str("wrapperType") == "track" || obj.has("trackName")) {
                    songObj = obj
                    break
                }
            }
            val item = songObj ?: return null
            val title = item.str("trackName").ifBlank { return null }
            val artist = item.str("artistName").ifBlank { "Apple Music" }
            val rawArt = item.str("artworkUrl100").ifBlank { item.str("artworkUrl60") }
            val cover = rawArt.takeIf { it.startsWith("http") }
                ?.replace("100x100bb", "600x600bb")
                ?.replace("60x60bb", "600x600bb")
            val preview = item.str("previewUrl").takeIf { it.startsWith("http") }
            val rawDur = item.lng("trackTimeMillis", 0L)
            val durMs = if (preview != null) 30_000L else rawDur
            ResolvedMusicTrack(
                platform = MusicPlatform.APPLE_MUSIC,
                originalUrl = originalUrl,
                title = title,
                artist = artist,
                coverUrl = cover,
                streamUrl = preview,
                durationMs = durMs,
                isPreview = preview != null
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveSpotify(parsed: ParsedMusicLink, url: String): ResolvedMusicTrack {
        val trackId = parsed.trackId
        if (!trackId.isNullOrBlank()) {
            try {
                val embedHtml = fetchString("https://open.spotify.com/embed/track/$trackId")
                if (!embedHtml.isNullOrBlank()) {
                    parseSpotifyEmbedHtml(embedHtml, url)?.let { return it }
                }
            } catch (_: Exception) {}
        }
        try {
            val oembedUrl = "https://open.spotify.com/oembed?url=" + URLEncoder.encode(url, "UTF-8")
            val jsonStr = fetchString(oembedUrl)
            if (!jsonStr.isNullOrBlank()) {
                val json = parseJsonObject(jsonStr)
                val title = json?.str("title").orEmpty()
                val thumb = json?.str("thumbnail_url")?.takeIf { it.startsWith("http") }
                if (title.isNotBlank()) {
                    return ResolvedMusicTrack(
                        platform = MusicPlatform.SPOTIFY,
                        originalUrl = url,
                        title = title,
                        artist = json?.str("provider_name").orEmpty().ifBlank { "Spotify" },
                        coverUrl = thumb,
                        streamUrl = null
                    )
                }
            }
        } catch (_: Exception) {}
        return resolveGenericMusicOg(parsed, url)
    }

    internal fun parseSpotifyEmbedHtml(html: String, originalUrl: String): ResolvedMusicTrack? {
        return try {
            val doc = Jsoup.parse(html)
            val nextDataText = doc.selectFirst("script#__NEXT_DATA__")?.data()
            if (!nextDataText.isNullOrBlank()) {
                val root = parseJsonObject(nextDataText) ?: return null
                val entity = root.obj("props")
                    ?.obj("pageProps")
                    ?.obj("state")
                    ?.obj("data")
                    ?.obj("entity")
                if (entity != null) {
                    val title = entity.str("name").ifBlank { entity.str("title") }
                    if (title.isNotBlank()) {
                        val artistsArr = entity.arr("artists")
                        val artistNames = mutableListOf<String>()
                        if (artistsArr != null) {
                            for (i in 0 until artistsArr.size()) {
                                val a = artistsArr[i].asObjOrNull()?.str("name").orEmpty()
                                if (a.isNotBlank()) artistNames.add(a)
                            }
                        }
                        val artist = artistNames.joinToString(", ").ifBlank {
                            entity.str("subtitle").ifBlank { "Spotify" }
                        }
                        val coverSources = entity.obj("coverArt")?.arr("sources")
                        var cover: String? = null
                        if (coverSources != null && coverSources.size() > 0) {
                            cover = coverSources[0].asObjOrNull()?.str("url")?.takeIf { it.startsWith("http") }
                        }
                        val preview = entity.obj("audioPreview")?.str("url")
                            ?.takeIf { it.startsWith("http") }
                        val duration = entity.lng("duration", 0L)
                        return ResolvedMusicTrack(
                            platform = MusicPlatform.SPOTIFY,
                            originalUrl = originalUrl,
                            title = title,
                            artist = artist,
                            coverUrl = cover,
                            streamUrl = preview,
                            durationMs = if (preview != null) minOf(30_000L, if (duration > 0L) duration else 30_000L) else duration,
                            isPreview = preview != null
                        )
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveBandcamp(parsed: ParsedMusicLink, url: String): ResolvedMusicTrack {
        try {
            val html = fetchString(url)
            if (!html.isNullOrBlank()) {
                parseBandcampHtml(html, url)?.let { return it }
            }
        } catch (_: Exception) {}
        return resolveGenericMusicOg(parsed, url)
    }

    internal fun parseBandcampHtml(html: String, originalUrl: String): ResolvedMusicTrack? {
        return try {
            val doc = Jsoup.parse(html, originalUrl)
            val cover = extractOgMeta(doc, "og:image")
            val tralbumAttr = doc.selectFirst("script[data-tralbum]")?.attr("data-tralbum")
            if (!tralbumAttr.isNullOrBlank()) {
                val obj = parseJsonObject(tralbumAttr) ?: return null
                val artist = obj.str("artist").ifBlank { "Bandcamp" }
                val trackInfo = obj.arr("trackinfo")?.let { if (it.size() > 0) it[0].asObjOrNull() else null }
                val title = trackInfo?.str("title")?.takeIf { it.isNotBlank() }
                    ?: obj.obj("current")?.str("title")?.takeIf { it.isNotBlank() }
                    ?: extractOgMeta(doc, "og:title")
                    ?: "Bandcamp"
                val streamUrl = trackInfo?.obj("file")?.str("mp3-128")
                    ?.takeIf { it.startsWith("http") }
                val durSec = trackInfo?.dbl("duration", 0.0) ?: 0.0
                return ResolvedMusicTrack(
                    platform = MusicPlatform.BANDCAMP,
                    originalUrl = originalUrl,
                    title = title,
                    artist = artist,
                    coverUrl = cover,
                    streamUrl = streamUrl,
                    durationMs = (durSec * 1000.0).toLong().coerceAtLeast(0L),
                    isPreview = false
                )
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveSoundCloud(url: String): ResolvedMusicTrack {
        var title = ""
        var artist = ""
        var cover: String? = null
        try {
            val oembedUrl = "https://soundcloud.com/oembed?format=json&url=" + URLEncoder.encode(url, "UTF-8")
            val jsonStr = fetchString(oembedUrl)
            if (!jsonStr.isNullOrBlank()) {
                val json = parseJsonObject(jsonStr)
                if (json != null) {
                    title = json.str("title")
                    artist = json.str("author_name")
                    cover = json.str("thumbnail_url").takeIf { it.startsWith("http") }
                    if (title.contains(" by ") && artist.isNotBlank()) {
                        title = title.substringBeforeLast(" by ").trim()
                    }
                }
            }
        } catch (_: Exception) {}

        val html = try { fetchString(url) } catch (_: Exception) { null }
        var streamUrl: String? = null
        if (!html.isNullOrBlank()) {
            val doc = Jsoup.parse(html, url)
            if (title.isBlank()) title = extractOgMeta(doc, "og:title").orEmpty()
            if (cover.isNullOrBlank()) cover = extractOgMeta(doc, "og:image")
            val ogAudio = extractOgMeta(doc, "og:audio", "og:audio:secure_url", "twitter:player:stream")
            if (!ogAudio.isNullOrBlank() && ogAudio.startsWith("http") && isDirectAudioUrl(ogAudio)) {
                streamUrl = ogAudio
            }
        }

        return ResolvedMusicTrack(
            platform = MusicPlatform.SOUNDCLOUD,
            originalUrl = url,
            title = title.ifBlank { "SoundCloud" },
            artist = artist.ifBlank { "SoundCloud" },
            coverUrl = cover,
            streamUrl = streamUrl,
            isPreview = false
        )
    }

    private fun resolveYouTubeMusic(parsed: ParsedMusicLink, url: String): ResolvedMusicTrack {
        val fallbackCover = parsed.trackId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
        try {
            val oembedUrl = "https://www.youtube.com/oembed?url=" + URLEncoder.encode(url, "UTF-8") + "&format=json"
            val jsonStr = fetchString(oembedUrl)
            if (!jsonStr.isNullOrBlank()) {
                val json = parseJsonObject(jsonStr)
                if (json != null) {
                    val title = json.str("title").ifBlank { "YouTube Music" }
                    val artist = json.str("author_name").ifBlank { "YouTube Music" }
                    val cover = json.str("thumbnail_url").takeIf { it.startsWith("http") } ?: fallbackCover
                    return ResolvedMusicTrack(
                        platform = MusicPlatform.YOUTUBE_MUSIC,
                        originalUrl = url,
                        title = title,
                        artist = artist,
                        coverUrl = cover,
                        streamUrl = null,
                        isPreview = false
                    )
                }
            }
        } catch (_: Exception) {}
        return ResolvedMusicTrack(
            platform = MusicPlatform.YOUTUBE_MUSIC,
            originalUrl = url,
            title = "YouTube Music",
            artist = "Трек YouTube Music",
            coverUrl = fallbackCover,
            streamUrl = null
        )
    }

    private fun resolveGenericMusicOg(parsed: ParsedMusicLink, url: String): ResolvedMusicTrack {
        try {
            val html = fetchString(url)
            if (!html.isNullOrBlank()) {
                val doc = Jsoup.parse(html, url)
                val rawTitle = extractOgMeta(doc, "og:title", "twitter:title")
                    ?: doc.title().takeIf { it.isNotBlank() }
                    ?: parsed.platform.displayName
                val rawDesc = extractOgMeta(doc, "music:musician", "og:description", "twitter:description").orEmpty()
                val cover = extractOgMeta(doc, "og:image", "og:image:secure_url", "twitter:image")
                val audio = extractOgMeta(doc, "og:audio", "og:audio:secure_url")
                    ?.takeIf { it.startsWith("http") && (isDirectAudioUrl(it) || it.contains("audio", ignoreCase = true)) }

                val (title, artist) = splitTitleAndArtist(rawTitle, rawDesc, parsed.platform.displayName)
                return ResolvedMusicTrack(
                    platform = parsed.platform,
                    originalUrl = url,
                    title = title,
                    artist = artist,
                    coverUrl = cover,
                    streamUrl = audio,
                    isPreview = false
                )
            }
        } catch (_: Exception) {}

        return ResolvedMusicTrack(
            platform = parsed.platform,
            originalUrl = url,
            title = parsed.platform.displayName,
            artist = runCatching { URI(url).host.orEmpty().removePrefix("www.") }.getOrDefault(parsed.platform.displayName)
        )
    }

    private fun splitTitleAndArtist(rawTitle: String, rawDesc: String, platformName: String): Pair<String, String> {
        val cleaned = rawTitle
            .replace(" | Spotify", "")
            .replace(" - song by ", " — ")
            .replace(" — Apple Music", "")
            .replace(" | Deezer", "")
            .trim()
        if (cleaned.contains(" — ")) {
            val left = cleaned.substringBefore(" — ").trim()
            val right = cleaned.substringAfter(" — ").trim()
            if (left.isNotEmpty() && right.isNotEmpty()) return left to right
        }
        if (cleaned.contains(" - ")) {
            val left = cleaned.substringBefore(" - ").trim()
            val right = cleaned.substringAfter(" - ").trim()
            if (left.isNotEmpty() && right.isNotEmpty()) return left to right
        }
        val artist = rawDesc.lineSequence().firstOrNull()?.trim()?.take(60).orEmpty().ifBlank { platformName }
        return cleaned.ifBlank { platformName } to artist
    }

    private fun extractOgMeta(doc: Document, vararg keys: String): String? {
        for (key in keys) {
            val el = doc.selectFirst("meta[property='$key'], meta[name='$key']")
            val value = el?.attr("content")?.trim()
            if (!value.isNullOrEmpty()) return value
        }
        return null
    }

    private fun fetchString(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return response.body.string()
        }
    }

    private fun resolveRedirectUrl(url: String): String? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", BROWSER_UA)
                .build()
            httpClient.newCall(request).execute().use { response ->
                response.request.url.toString()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            val idx = pair.indexOf('=')
            if (idx > 0) {
                map[decodeUrlPart(pair.substring(0, idx))] = decodeUrlPart(pair.substring(idx + 1))
            }
        }
        return map
    }

    private fun decodeUrlPart(value: String): String {
        return try {
            URLDecoder.decode(value, "UTF-8")
        } catch (_: Exception) {
            value
        }
    }

    private fun parseJsonObject(jsonStr: String): JsonObject? {
        return try {
            val el = JsonParser.parseString(jsonStr)
            if (el != null && el.isJsonObject) el.asJsonObject else null
        } catch (_: Exception) {
            null
        }
    }

    private fun JsonElement?.asObjOrNull(): JsonObject? {
        return if (this != null && isJsonObject) asJsonObject else null
    }

    private fun JsonObject.obj(key: String): JsonObject? {
        val el = get(key) ?: return null
        return if (el.isJsonObject) el.asJsonObject else null
    }

    private fun JsonObject.arr(key: String): JsonArray? {
        val el = get(key) ?: return null
        return if (el.isJsonArray) el.asJsonArray else null
    }

    private fun JsonObject.str(key: String): String {
        val el = get(key) ?: return ""
        return if (el.isJsonPrimitive && !el.isJsonNull) {
            runCatching { el.asString }.getOrDefault("")
        } else ""
    }

    private fun JsonObject.lng(key: String, fallback: Long = 0L): Long {
        val el = get(key) ?: return fallback
        return if (el.isJsonPrimitive && !el.isJsonNull) {
            runCatching { el.asLong }.getOrDefault(fallback)
        } else fallback
    }

    private fun JsonObject.dbl(key: String, fallback: Double = 0.0): Double {
        val el = get(key) ?: return fallback
        return if (el.isJsonPrimitive && !el.isJsonNull) {
            runCatching { el.asDouble }.getOrDefault(fallback)
        } else fallback
    }
}
