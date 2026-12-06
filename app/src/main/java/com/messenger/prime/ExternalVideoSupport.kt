package com.messenger.prime

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URI
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.TimeUnit

object ExternalVideoSupport {

    enum class VideoPlatform(val title: String) {
        DIRECT_STREAM("Видео"),
        YOUTUBE("YouTube"),
        TIKTOK("TikTok"),
        TWITCH("Twitch"),
        RUTUBE("RuTube"),
        VK_VIDEO("VK Видео"),
        VIMEO("Vimeo"),
        DAILYMOTION("Dailymotion"),
        COUB("Coub"),
        KICK("Kick"),
        GENERIC_WEB("Веб-плеер")
    }

    data class ParsedExternalVideo(
        val platform: VideoPlatform,
        val originalUrl: String,
        val videoId: String? = null,
        val channelName: String? = null,
        val ownerId: String? = null,
        val startSeconds: Long = 0L,
        val displayName: String = platform.title
    )

    data class ResolvedExternalVideo(
        val parsed: ParsedExternalVideo,
        val directStreamUrl: String? = null,
        val embedUrl: String? = null,
        val embedHtml: String? = null,
        val baseUrl: String? = null,
        val title: String? = null,
        val thumbnailUrl: String? = null
    )

    private val DIRECT_VIDEO_EXTENSIONS = setOf(
        "mp4", "m3u8", "mpd", "webm", "mkv", "mov", "3gp", "m4v", "ts", "flv"
    )

    private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{6,20}$")
    private val ALPHANUM_ID_REGEX = Regex("^[A-Za-z0-9_-]{4,64}$")
    private val NUMERIC_ID_REGEX = Regex("^\\d{4,25}$")
    private val VK_VIDEO_REGEX = Regex("video(-?\\d+)_(\\d+)")
    private val TWITCH_RESERVED_PATHS = setOf(
        "", "directory", "downloads", "jobs", "p", "settings", "subscriptions",
        "inventory", "wallet", "search", "turbo", "login", "signup", "videos", "clips"
    )
    private val KICK_RESERVED_PATHS = setOf(
        "", "browse", "categories", "following", "subscriptions", "search",
        "login", "register", "terms-of-service", "privacy-policy", "dmca"
    )

    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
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
    fun isHttpUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val lower = rawUrl.trim().lowercase(Locale.US)
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    @JvmStatic
    fun isDirectVideoStreamUrl(rawUrl: String?): Boolean {
        val url = normalizeUrl(rawUrl) ?: return false
        return try {
            val uri = URI(url)
            val path = (uri.path ?: "").lowercase(Locale.US)
            val ext = path.substringAfterLast('/', "").substringAfterLast('.', "")
            if (ext in DIRECT_VIDEO_EXTENSIONS) return true
            val query = (uri.rawQuery ?: "").lowercase(Locale.US)
            query.contains(".m3u8") || query.contains(".mp4") || query.contains(".mpd")
        } catch (_: Exception) {
            false
        }
    }

    @JvmStatic
    fun isAutoPlayableVideoUrl(rawUrl: String?): Boolean {
        val parsed = parseVideoUrl(rawUrl) ?: return false
        return parsed.platform != VideoPlatform.GENERIC_WEB
    }

    @JvmStatic
    fun platformDisplayName(rawUrl: String?): String {
        return parseVideoUrl(rawUrl)?.displayName ?: VideoPlatform.GENERIC_WEB.title
    }

    @JvmStatic
    fun parseVideoUrl(rawUrl: String?): ParsedExternalVideo? {
        val url = normalizeUrl(rawUrl) ?: return null
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return null
        }
        val host = (uri.host ?: "").lowercase(Locale.US).removePrefix("www.").removePrefix("m.")
        val path = uri.path ?: ""
        val segments = path.split('/').filter { it.isNotEmpty() }
        val queryMap = parseQueryParams(uri.rawQuery)

        if (isDirectVideoStreamUrl(url)) {
            return ParsedExternalVideo(
                platform = VideoPlatform.DIRECT_STREAM,
                originalUrl = url,
                displayName = VideoPlatform.DIRECT_STREAM.title
            )
        }

        // YouTube
        if (host == "youtu.be") {
            val id = segments.firstOrNull()?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
            if (id != null) {
                return ParsedExternalVideo(
                    platform = VideoPlatform.YOUTUBE,
                    originalUrl = url,
                    videoId = id,
                    startSeconds = parseStartTimeSeconds(queryMap["t"] ?: queryMap["start"])
                )
            }
        }
        if (host == "youtube.com" || host == "music.youtube.com" || host == "youtube-nocookie.com") {
            val startSec = parseStartTimeSeconds(queryMap["t"] ?: queryMap["start"])
            val watchId = queryMap["v"]?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
            if (watchId != null) {
                return ParsedExternalVideo(
                    platform = VideoPlatform.YOUTUBE,
                    originalUrl = url,
                    videoId = watchId,
                    startSeconds = startSec
                )
            }
            if (segments.size >= 2 && segments[0] in setOf("shorts", "live", "embed", "v")) {
                val id = segments[1].takeIf { YOUTUBE_ID_REGEX.matches(it) }
                if (id != null) {
                    return ParsedExternalVideo(
                        platform = VideoPlatform.YOUTUBE,
                        originalUrl = url,
                        videoId = id,
                        startSeconds = startSec
                    )
                }
            }
        }

        // TikTok
        if (host == "vm.tiktok.com" || host == "vt.tiktok.com" || host == "tiktok.com") {
            val videoIdx = segments.indexOf("video")
            if (videoIdx >= 0 && videoIdx + 1 < segments.size) {
                val id = segments[videoIdx + 1].takeIf { NUMERIC_ID_REGEX.matches(it) }
                if (id != null) {
                    return ParsedExternalVideo(
                        platform = VideoPlatform.TIKTOK,
                        originalUrl = url,
                        videoId = id
                    )
                }
            }
            if (segments.size >= 3 && segments[0] == "embed" && segments[1] == "v2") {
                val id = segments[2].takeIf { NUMERIC_ID_REGEX.matches(it) }
                if (id != null) {
                    return ParsedExternalVideo(
                        platform = VideoPlatform.TIKTOK,
                        originalUrl = url,
                        videoId = id
                    )
                }
            }
            if (segments.size >= 2 && segments[0] == "v") {
                val id = segments[1].takeIf { NUMERIC_ID_REGEX.matches(it) }
                if (id != null) {
                    return ParsedExternalVideo(
                        platform = VideoPlatform.TIKTOK,
                        originalUrl = url,
                        videoId = id
                    )
                }
            }
            if (host == "vm.tiktok.com" || host == "vt.tiktok.com" || (segments.size >= 2 && segments[0] == "t")) {
                if (segments.isNotEmpty()) {
                    return ParsedExternalVideo(
                        platform = VideoPlatform.TIKTOK,
                        originalUrl = url,
                        videoId = null
                    )
                }
            }
        }

        // Twitch
        if (host == "clips.twitch.tv") {
            val slug = segments.firstOrNull()?.takeIf { ALPHANUM_ID_REGEX.matches(it) }
            if (slug != null) {
                return ParsedExternalVideo(
                    platform = VideoPlatform.TWITCH,
                    originalUrl = url,
                    videoId = slug
                )
            }
        }
        if (host == "twitch.tv" || host == "go.twitch.tv") {
            if (segments.size >= 2 && segments[0] == "videos") {
                val vodId = segments[1].removePrefix("v").takeIf { NUMERIC_ID_REGEX.matches(it) }
                if (vodId != null) {
                    return ParsedExternalVideo(
                        platform = VideoPlatform.TWITCH,
                        originalUrl = url,
                        videoId = vodId
                    )
                }
            }
            if (segments.size >= 3 && segments[1] == "clip") {
                val slug = segments[2].takeIf { ALPHANUM_ID_REGEX.matches(it) }
                if (slug != null) {
                    return ParsedExternalVideo(
                        platform = VideoPlatform.TWITCH,
                        originalUrl = url,
                        videoId = slug,
                        channelName = segments[0]
                    )
                }
            }
            if (segments.size == 1) {
                val channel = segments[0].lowercase(Locale.US)
                if (channel !in TWITCH_RESERVED_PATHS && ALPHANUM_ID_REGEX.matches(channel)) {
                    return ParsedExternalVideo(
                        platform = VideoPlatform.TWITCH,
                        originalUrl = url,
                        channelName = segments[0]
                    )
                }
            }
        }

        // RuTube
        if (host == "rutube.ru") {
            if (segments.size >= 2 && (segments[0] == "video" || segments[0] == "shorts")) {
                val candidate = if (segments[1] == "private" && segments.size >= 3) segments[2] else segments[1]
                val id = candidate.takeIf { ALPHANUM_ID_REGEX.matches(it) }
                if (id != null) {
                    return ParsedExternalVideo(
                        platform = VideoPlatform.RUTUBE,
                        originalUrl = url,
                        videoId = id
                    )
                }
            }
            if (segments.size >= 3 && segments[0] == "play" && segments[1] == "embed") {
                val id = segments[2].takeIf { ALPHANUM_ID_REGEX.matches(it) }
                if (id != null) {
                    return ParsedExternalVideo(
                        platform = VideoPlatform.RUTUBE,
                        originalUrl = url,
                        videoId = id
                    )
                }
            }
        }

        // VK Video
        if (host == "vk.com" || host == "vkvideo.ru" || host == "vk.ru") {
            val zParam = queryMap["z"].orEmpty()
            val match = VK_VIDEO_REGEX.find(path) ?: VK_VIDEO_REGEX.find(zParam)
            if (match != null) {
                return ParsedExternalVideo(
                    platform = VideoPlatform.VK_VIDEO,
                    originalUrl = url,
                    ownerId = match.groupValues[1],
                    videoId = match.groupValues[2]
                )
            }
            if (path.contains("video_ext.php") && queryMap["oid"] != null && queryMap["id"] != null) {
                return ParsedExternalVideo(
                    platform = VideoPlatform.VK_VIDEO,
                    originalUrl = url,
                    ownerId = queryMap["oid"],
                    videoId = queryMap["id"]
                )
            }
        }

        // Vimeo
        if (host == "vimeo.com" || host == "player.vimeo.com") {
            val rawId = if (segments.size >= 2 && segments[0] == "video") segments[1] else segments.lastOrNull()
            val id = rawId?.takeIf { NUMERIC_ID_REGEX.matches(it) }
            if (id != null) {
                return ParsedExternalVideo(
                    platform = VideoPlatform.VIMEO,
                    originalUrl = url,
                    videoId = id
                )
            }
        }

        // Dailymotion
        if (host == "dailymotion.com" || host == "dai.ly") {
            val rawId = if (host == "dai.ly") {
                segments.firstOrNull()
            } else if (segments.size >= 2 && segments[0] == "video") {
                segments[1]
            } else {
                null
            }
            val id = rawId?.substringBefore('_')?.takeIf { ALPHANUM_ID_REGEX.matches(it) }
            if (id != null) {
                return ParsedExternalVideo(
                    platform = VideoPlatform.DAILYMOTION,
                    originalUrl = url,
                    videoId = id
                )
            }
        }

        // Coub
        if (host == "coub.com" && segments.size >= 2 && (segments[0] == "view" || segments[0] == "embed")) {
            val id = segments[1].takeIf { ALPHANUM_ID_REGEX.matches(it) }
            if (id != null) {
                return ParsedExternalVideo(
                    platform = VideoPlatform.COUB,
                    originalUrl = url,
                    videoId = id
                )
            }
        }

        // Kick
        if (host == "kick.com" && segments.size == 1) {
            val channel = segments[0].lowercase(Locale.US)
            if (channel !in KICK_RESERVED_PATHS && ALPHANUM_ID_REGEX.matches(channel)) {
                return ParsedExternalVideo(
                    platform = VideoPlatform.KICK,
                    originalUrl = url,
                    channelName = segments[0]
                )
            }
        }

        return null
    }

    @JvmStatic
    fun parseOrGeneric(rawUrl: String?): ParsedExternalVideo? {
        val url = normalizeUrl(rawUrl) ?: return null
        return parseVideoUrl(url) ?: ParsedExternalVideo(
            platform = VideoPlatform.GENERIC_WEB,
            originalUrl = url,
            displayName = VideoPlatform.GENERIC_WEB.title
        )
    }

    fun resolveExternalVideo(rawUrl: String): ResolvedExternalVideo {
        val initialParsed = parseOrGeneric(rawUrl)
            ?: return ResolvedExternalVideo(
                parsed = ParsedExternalVideo(VideoPlatform.GENERIC_WEB, rawUrl),
                embedUrl = rawUrl
            )

        if (initialParsed.platform == VideoPlatform.DIRECT_STREAM) {
            return ResolvedExternalVideo(
                parsed = initialParsed,
                directStreamUrl = initialParsed.originalUrl,
                title = initialParsed.originalUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Видео" }
            )
        }

        var parsed = initialParsed
        var finalUrl = initialParsed.originalUrl
        var title: String? = null
        var thumbnailUrl: String? = null
        var extractedStreamUrl: String? = null

        val shouldFetchHtmlOrRedirect = parsed.platform == VideoPlatform.TIKTOK ||
            parsed.platform == VideoPlatform.GENERIC_WEB ||
            parsed.platform == VideoPlatform.KICK ||
            parsed.platform == VideoPlatform.YOUTUBE

        if (shouldFetchHtmlOrRedirect) {
            try {
                val request = Request.Builder()
                    .url(initialParsed.originalUrl)
                    .header("User-Agent", BROWSER_USER_AGENT)
                    .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    finalUrl = response.request.url.toString()
                    val reparsed = parseVideoUrl(finalUrl)
                    if (reparsed != null && reparsed.platform != VideoPlatform.GENERIC_WEB) {
                        parsed = reparsed
                    }

                    val contentType = response.header("Content-Type").orEmpty().lowercase(Locale.US)
                    if (contentType.startsWith("video/") ||
                        contentType.contains("mpegurl") ||
                        contentType.contains("dash+xml") ||
                        isDirectVideoStreamUrl(finalUrl)
                    ) {
                        return ResolvedExternalVideo(
                            parsed = parsed.copy(platform = VideoPlatform.DIRECT_STREAM, originalUrl = finalUrl),
                            directStreamUrl = finalUrl,
                            title = finalUrl.substringAfterLast('/').substringBefore('?').ifBlank { parsed.displayName }
                        )
                    }

                    if (contentType.contains("text/html")) {
                        val html = response.body.string()
                        if (html.isNotEmpty()) {
                            val doc = Jsoup.parse(html, finalUrl)
                            title = doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
                                ?.takeIf { it.isNotEmpty() }
                                ?: doc.title().trim().takeIf { it.isNotEmpty() }
                            thumbnailUrl = doc.selectFirst("meta[property=og:image]")?.attr("content")?.trim()
                                ?.takeIf { it.isNotEmpty() }

                            val ogVideo = doc.selectFirst("meta[property=og:video:secure_url]")?.attr("content")
                                ?: doc.selectFirst("meta[property=og:video:url]")?.attr("content")
                                ?: doc.selectFirst("meta[property=og:video]")?.attr("content")
                                ?: doc.selectFirst("meta[name=twitter:player:stream]")?.attr("content")
                            if (!ogVideo.isNullOrBlank() && isDirectVideoStreamUrl(ogVideo)) {
                                extractedStreamUrl = ogVideo.trim()
                            }

                            if (extractedStreamUrl == null && parsed.platform == VideoPlatform.GENERIC_WEB) {
                                val videoSrc = doc.selectFirst("video > source[src], video[src]")?.absUrl("src")
                                if (!videoSrc.isNullOrBlank() && isHttpUrl(videoSrc)) {
                                    extractedStreamUrl = videoSrc
                                }
                            }

                            if (extractedStreamUrl == null && parsed.platform == VideoPlatform.TIKTOK) {
                                extractedStreamUrl = extractTikTokStreamFromHtml(html)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Fall back to embed or web page cleanly
            }
        }

        if (!extractedStreamUrl.isNullOrBlank()) {
            return ResolvedExternalVideo(
                parsed = parsed,
                directStreamUrl = extractedStreamUrl,
                title = title ?: parsed.displayName,
                thumbnailUrl = thumbnailUrl
            )
        }

        return when (parsed.platform) {
            VideoPlatform.YOUTUBE -> {
                val vid = parsed.videoId
                if (!vid.isNullOrBlank()) {
                    ResolvedExternalVideo(
                        parsed = parsed,
                        embedHtml = buildYouTubeEmbedHtml(vid, parsed.startSeconds),
                        baseUrl = "https://www.youtube.com/",
                        embedUrl = "https://www.youtube.com/embed/$vid",
                        title = title ?: "YouTube",
                        thumbnailUrl = thumbnailUrl ?: "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
                    )
                } else {
                    ResolvedExternalVideo(parsed = parsed, embedUrl = finalUrl, title = title)
                }
            }
            VideoPlatform.TIKTOK -> {
                val vid = parsed.videoId
                if (!vid.isNullOrBlank()) {
                    val embed = "https://www.tiktok.com/embed/v2/$vid"
                    ResolvedExternalVideo(
                        parsed = parsed,
                        embedHtml = buildSimpleIframeHtml(embed),
                        baseUrl = "https://www.tiktok.com/",
                        embedUrl = embed,
                        title = title ?: "TikTok",
                        thumbnailUrl = thumbnailUrl
                    )
                } else {
                    ResolvedExternalVideo(parsed = parsed, embedUrl = finalUrl, title = title ?: "TikTok", thumbnailUrl = thumbnailUrl)
                }
            }
            VideoPlatform.TWITCH -> {
                val hostParent = "primemessenger.local"
                val src = when {
                    !parsed.channelName.isNullOrBlank() && !parsed.videoId.isNullOrBlank() ->
                        "https://clips.twitch.tv/embed?clip=${parsed.videoId}&parent=$hostParent&autoplay=true&muted=false"
                    !parsed.videoId.isNullOrBlank() && parsed.originalUrl.contains("clips.twitch.tv") ->
                        "https://clips.twitch.tv/embed?clip=${parsed.videoId}&parent=$hostParent&autoplay=true&muted=false"
                    !parsed.videoId.isNullOrBlank() ->
                        "https://player.twitch.tv/?video=${parsed.videoId}&parent=$hostParent&autoplay=true&muted=false"
                    !parsed.channelName.isNullOrBlank() ->
                        "https://player.twitch.tv/?channel=${parsed.channelName}&parent=$hostParent&autoplay=true&muted=false"
                    else -> null
                }
                if (src != null) {
                    ResolvedExternalVideo(
                        parsed = parsed,
                        embedHtml = buildSimpleIframeHtml(src),
                        baseUrl = "https://$hostParent/",
                        embedUrl = src,
                        title = title ?: parsed.channelName ?: "Twitch",
                        thumbnailUrl = thumbnailUrl
                    )
                } else {
                    ResolvedExternalVideo(parsed = parsed, embedUrl = finalUrl, title = "Twitch")
                }
            }
            VideoPlatform.RUTUBE -> {
                val vid = parsed.videoId
                val embed = if (!vid.isNullOrBlank()) "https://rutube.ru/play/embed/$vid" else finalUrl
                ResolvedExternalVideo(
                    parsed = parsed,
                    embedHtml = if (!vid.isNullOrBlank()) buildSimpleIframeHtml(embed) else null,
                    baseUrl = "https://rutube.ru/",
                    embedUrl = embed,
                    title = title ?: "RuTube",
                    thumbnailUrl = thumbnailUrl
                )
            }
            VideoPlatform.VK_VIDEO -> {
                val oid = parsed.ownerId
                val id = parsed.videoId
                val embed = if (!oid.isNullOrBlank() && !id.isNullOrBlank()) {
                    "https://vk.com/video_ext.php?oid=$oid&id=$id&hd=2&autoplay=1"
                } else finalUrl
                ResolvedExternalVideo(
                    parsed = parsed,
                    embedHtml = if (!oid.isNullOrBlank() && !id.isNullOrBlank()) buildSimpleIframeHtml(embed) else null,
                    baseUrl = "https://vk.com/",
                    embedUrl = embed,
                    title = title ?: "VK Видео",
                    thumbnailUrl = thumbnailUrl
                )
            }
            VideoPlatform.VIMEO -> {
                val vid = parsed.videoId
                val embed = if (!vid.isNullOrBlank()) "https://player.vimeo.com/video/$vid?autoplay=1&playsinline=1" else finalUrl
                ResolvedExternalVideo(
                    parsed = parsed,
                    embedHtml = if (!vid.isNullOrBlank()) buildSimpleIframeHtml(embed) else null,
                    baseUrl = "https://player.vimeo.com/",
                    embedUrl = embed,
                    title = title ?: "Vimeo",
                    thumbnailUrl = thumbnailUrl
                )
            }
            VideoPlatform.DAILYMOTION -> {
                val vid = parsed.videoId
                val embed = if (!vid.isNullOrBlank()) "https://www.dailymotion.com/embed/video/$vid?autoplay=1" else finalUrl
                ResolvedExternalVideo(
                    parsed = parsed,
                    embedHtml = if (!vid.isNullOrBlank()) buildSimpleIframeHtml(embed) else null,
                    baseUrl = "https://www.dailymotion.com/",
                    embedUrl = embed,
                    title = title ?: "Dailymotion",
                    thumbnailUrl = thumbnailUrl
                )
            }
            VideoPlatform.COUB -> {
                val vid = parsed.videoId
                val embed = if (!vid.isNullOrBlank()) "https://coub.com/embed/$vid?muted=false&autostart=true&originalSize=false" else finalUrl
                ResolvedExternalVideo(
                    parsed = parsed,
                    embedHtml = if (!vid.isNullOrBlank()) buildSimpleIframeHtml(embed) else null,
                    baseUrl = "https://coub.com/",
                    embedUrl = embed,
                    title = title ?: "Coub",
                    thumbnailUrl = thumbnailUrl
                )
            }
            VideoPlatform.KICK -> {
                val ch = parsed.channelName
                val embed = if (!ch.isNullOrBlank()) "https://player.kick.com/$ch" else finalUrl
                ResolvedExternalVideo(
                    parsed = parsed,
                    embedHtml = if (!ch.isNullOrBlank()) buildSimpleIframeHtml(embed) else null,
                    baseUrl = "https://player.kick.com/",
                    embedUrl = embed,
                    title = title ?: ch ?: "Kick",
                    thumbnailUrl = thumbnailUrl
                )
            }
            VideoPlatform.GENERIC_WEB, VideoPlatform.DIRECT_STREAM -> {
                ResolvedExternalVideo(
                    parsed = parsed,
                    embedUrl = finalUrl,
                    title = title,
                    thumbnailUrl = thumbnailUrl
                )
            }
        }
    }

    private fun extractTikTokStreamFromHtml(html: String): String? {
        return try {
            val rehydrationMarker = "id=\"__UNIVERSAL_DATA_FOR_REHYDRATION__\""
            val idx = html.indexOf(rehydrationMarker)
            if (idx >= 0) {
                val jsonStart = html.indexOf('>', idx) + 1
                val jsonEnd = html.indexOf("</script>", jsonStart)
                if (jsonStart > 0 && jsonEnd > jsonStart) {
                    val jsonStr = html.substring(jsonStart, jsonEnd)
                    val root = JSONObject(jsonStr)
                    val defaultScope = root.optJSONObject("__DEFAULT_SCOPE__")
                    val videoDetail = defaultScope?.optJSONObject("webapp.video-detail")
                    val itemStruct = videoDetail?.optJSONObject("itemInfo")?.optJSONObject("itemStruct")
                    val videoObj = itemStruct?.optJSONObject("video")
                    val playAddr = videoObj?.optString("playAddr")?.takeIf { it.startsWith("http") }
                        ?: videoObj?.optString("downloadAddr")?.takeIf { it.startsWith("http") }
                    if (!playAddr.isNullOrBlank()) return playAddr
                }
            }
            val regex = Regex("\"playAddr\":\"(https?:\\\\u002F\\\\u002F[^\"]+|https?://[^\"]+)\"")
            val match = regex.find(html)
            match?.groupValues?.getOrNull(1)?.replace("\\u002F", "/")
        } catch (_: Exception) {
            null
        }
    }

    @JvmStatic
    fun buildYouTubeEmbedHtml(videoId: String, startSeconds: Long = 0L): String {
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
        val startArg = if (startSeconds > 0L) "start: $startSeconds," else ""
        return """
            <!DOCTYPE html>
            <html>
            <head>
                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                <style>
                    html, body {
                        margin: 0; padding: 0; width: 100%; height: 100%;
                        background: #000000; overflow: hidden;
                    }
                    #player {
                        position: fixed; inset: 0; width: 100%; height: 100%; border: 0;
                    }
                </style>
            </head>
            <body>
                <div id="player"></div>
                <script src="https://www.youtube.com/iframe_api"></script>
                <script>
                    var player;
                    var pollTimer = null;
                    function notifyState() {
                        if (!player || !window.PrimeWebVideo) return;
                        try {
                            var state = player.getPlayerState ? player.getPlayerState() : -1;
                            var playing = (state === 1);
                            var curMs = Math.round((player.getCurrentTime ? player.getCurrentTime() : 0) * 1000);
                            var durMs = Math.round((player.getDuration ? player.getDuration() : 0) * 1000);
                            window.PrimeWebVideo.onPlaybackState(playing, curMs, durMs);
                        } catch (e) {}
                    }
                    function onYouTubeIframeAPIReady() {
                        player = new YT.Player('player', {
                            width: '100%',
                            height: '100%',
                            videoId: '$safeId',
                            playerVars: {
                                autoplay: 1,
                                playsinline: 1,
                                controls: 1,
                                rel: 0,
                                fs: 0,
                                modestbranding: 1,
                                iv_load_policy: 3,
                                $startArg
                                enablejsapi: 1,
                                origin: 'https://www.youtube.com'
                            },
                            events: {
                                onReady: function(e) {
                                    try { e.target.playVideo(); } catch (err) {}
                                    if (window.PrimeWebVideo) window.PrimeWebVideo.onReady(16, 9);
                                    if (!pollTimer) pollTimer = setInterval(notifyState, 300);
                                },
                                onStateChange: function() { notifyState(); },
                                onError: function(e) {
                                    if (window.PrimeWebVideo) window.PrimeWebVideo.onEmbedError(e && e.data ? e.data : -1);
                                }
                            }
                        });
                    }
                    window.__primePlayer = {
                        play: function() { if (player && player.playVideo) player.playVideo(); },
                        pause: function() { if (player && player.pauseVideo) player.pauseVideo(); },
                        toggle: function() {
                            if (!player || !player.getPlayerState) return;
                            if (player.getPlayerState() === 1) player.pauseVideo(); else player.playVideo();
                        },
                        seekToMs: function(ms) { if (player && player.seekTo) player.seekTo(ms / 1000.0, true); },
                        seekBySec: function(sec) {
                            if (player && player.getCurrentTime && player.seekTo) {
                                player.seekTo(Math.max(0, player.getCurrentTime() + sec), true);
                            }
                        },
                        setRate: function(r) { if (player && player.setPlaybackRate) player.setPlaybackRate(r); }
                    };
                </script>
            </body>
            </html>
        """.trimIndent()
    }

    @JvmStatic
    fun buildSimpleIframeHtml(iframeSrc: String): String {
        val escaped = iframeSrc.replace("\"", "&quot;")
        return """
            <!DOCTYPE html>
            <html>
            <head>
                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                <style>
                    html, body {
                        margin: 0; padding: 0; width: 100%; height: 100%;
                        background: #000000; overflow: hidden;
                    }
                    iframe {
                        position: fixed; inset: 0; width: 100%; height: 100%; border: 0;
                    }
                </style>
            </head>
            <body>
                <iframe
                    src="$escaped"
                    allow="autoplay; fullscreen; picture-in-picture; encrypted-media; clipboard-write"
                    allowfullscreen="true"
                    referrerpolicy="strict-origin-when-cross-origin">
                </iframe>
            </body>
            </html>
        """.trimIndent()
    }

    @JvmStatic
    fun buildHtml5VideoHookScript(): String {
        return """
            (function() {
                if (window.__primeHooked) return;
                window.__primeHooked = true;
                function findVideo() {
                    return document.querySelector('video');
                }
                function notify() {
                    var v = findVideo();
                    if (!v || !window.PrimeWebVideo) return;
                    var playing = !v.paused && !v.ended;
                    var curMs = Math.round((v.currentTime || 0) * 1000);
                    var durMs = Math.round((isFinite(v.duration) ? v.duration : 0) * 1000);
                    if (v.videoWidth > 0 && v.videoHeight > 0) {
                        window.PrimeWebVideo.onReady(v.videoWidth, v.videoHeight);
                    }
                    window.PrimeWebVideo.onPlaybackState(playing, curMs, durMs);
                }
                setInterval(notify, 400);
                window.__primePlayer = {
                    play: function() { var v = findVideo(); if (v) v.play(); },
                    pause: function() { var v = findVideo(); if (v) v.pause(); },
                    toggle: function() { var v = findVideo(); if (v) { if (v.paused) v.play(); else v.pause(); } },
                    seekToMs: function(ms) { var v = findVideo(); if (v) v.currentTime = ms / 1000.0; },
                    seekBySec: function(sec) { var v = findVideo(); if (v) v.currentTime = Math.max(0, (v.currentTime || 0) + sec); },
                    setRate: function(r) { var v = findVideo(); if (v) v.playbackRate = r; }
                };
            })();
        """.trimIndent()
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            val eqIdx = pair.indexOf('=')
            if (eqIdx > 0) {
                val key = decodeUrlPart(pair.substring(0, eqIdx))
                val value = decodeUrlPart(pair.substring(eqIdx + 1))
                result[key] = value
            }
        }
        return result
    }

    private fun decodeUrlPart(value: String): String {
        return try {
            URLDecoder.decode(value, "UTF-8")
        } catch (_: Exception) {
            value
        }
    }

    private fun parseStartTimeSeconds(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val trimmed = raw.trim().lowercase(Locale.US).removeSuffix("s")
        trimmed.toLongOrNull()?.let { return it.coerceAtLeast(0L) }
        val h = Regex("(\\d+)h").find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val m = Regex("(\\d+)m").find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val s = Regex("(\\d+)s").find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        return (h * 3600L + m * 60L + s).coerceAtLeast(0L)
    }

    @JvmStatic
    fun isPipEnabled(context: Context): Boolean {
        return context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            .getBoolean("media_player_pip_enabled", true)
    }
}
