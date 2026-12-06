package com.messenger.prime

import android.content.ContentUris
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.MediaStore
import android.view.View
import android.widget.ImageView
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object PrimeGifHelper {

    data class GifItem(
        @JvmField val id: String,
        @JvmField val previewUrl: String,
        @JvmField val fullUrl: String,
        @JvmField val previewMirrors: List<String> = emptyList(),
        @JvmField val fullMirrors: List<String> = emptyList()
    )

    private const val TENOR_KEY = "LIVDSRZULELA"
    private const val GIPHY_KEY = "pL1R3p6mThB4O3a4pS05o13xWw1aG6u1"
    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36"

    private val TENOR_CDN_HOSTS = listOf(
        "media.tenor.com",
        "c.tenor.com",
        "media1.tenor.com",
        "media2.tenor.com"
    )

    private val GIPHY_CDN_HOSTS = listOf(
        "i.giphy.com",
        "media0.giphy.com",
        "media1.giphy.com",
        "media2.giphy.com",
        "media3.giphy.com",
        "media4.giphy.com"
    )

    @JvmStatic
    fun buildImageMirrors(rawUrl: String?): List<String> {
        val url = rawUrl?.trim().orEmpty()
        if (url.isEmpty() || url.startsWith("file://") || url.startsWith("content://")) {
            return emptyList()
        }
        val uri = try { Uri.parse(url) } catch (_: Throwable) { return emptyList() }
        val host = uri.host?.lowercase(Locale.ROOT) ?: return emptyList()
        val mirrors = LinkedHashSet<String>()

        if (host == "tenor.com" || host.endsWith(".tenor.com")) {
            for (altHost in TENOR_CDN_HOSTS) {
                if (altHost != host) {
                    val replaced = uri.buildUpon().authority(altHost).build().toString()
                    mirrors.add(replaced)
                }
            }
        } else if (host == "giphy.com" || host.endsWith(".giphy.com")) {
            for (altHost in GIPHY_CDN_HOSTS) {
                if (altHost != host) {
                    val replaced = uri.buildUpon().authority(altHost).build().toString()
                    mirrors.add(replaced)
                }
            }
        }

        // Зеркальные прокси CDN для регионов с ограничениями доступа к Tenor / Giphy
        try {
            val encoded = URLEncoder.encode(url, "UTF-8")
            mirrors.add("https://wsrv.nl/?url=$encoded&n=-1")
        } catch (_: Throwable) {}

        val withoutScheme = url.removePrefix("https://").removePrefix("http://")
        if (withoutScheme.isNotEmpty()) {
            mirrors.add("https://i0.wp.com/$withoutScheme")
        }

        mirrors.remove(url)
        return mirrors.toList()
    }

    @JvmStatic
    fun fetchGifs(context: Context, query: String?): List<GifItem> {
        val cleanQuery = query?.trim().orEmpty()

        val encodedQuery = try {
            URLEncoder.encode(cleanQuery, "UTF-8")
        } catch (_: Throwable) {
            cleanQuery
        }

        val tenorV2Url = if (cleanQuery.isEmpty()) {
            "https://tenor.googleapis.com/v2/featured?key=$TENOR_KEY&limit=30&media_filter=tinygif,gif,nanogif&locale=ru_RU"
        } else {
            "https://tenor.googleapis.com/v2/search?key=$TENOR_KEY&q=$encodedQuery&limit=30&media_filter=tinygif,gif,nanogif&locale=ru_RU"
        }

        val tenorV1Url = if (cleanQuery.isEmpty()) {
            "https://g.tenor.com/v1/trending?key=$TENOR_KEY&limit=30&media_filter=minimal&locale=ru_RU"
        } else {
            "https://g.tenor.com/v1/search?key=$TENOR_KEY&q=$encodedQuery&limit=30&media_filter=minimal&locale=ru_RU"
        }

        val tenorApiAltUrl = if (cleanQuery.isEmpty()) {
            "https://api.tenor.com/v1/trending?key=$TENOR_KEY&limit=30&media_filter=minimal&locale=ru_RU"
        } else {
            "https://api.tenor.com/v1/search?key=$TENOR_KEY&q=$encodedQuery&limit=30&media_filter=minimal&locale=ru_RU"
        }

        val giphyUrl = if (cleanQuery.isEmpty()) {
            "https://api.giphy.com/v1/gifs/trending?api_key=$GIPHY_KEY&limit=25"
        } else {
            "https://api.giphy.com/v1/gifs/search?api_key=$GIPHY_KEY&q=$encodedQuery&limit=25"
        }

        // 1. Прямые запросы к Tenor v2, Tenor v1, Giphy
        fetchAndParseTenor(tenorV2Url)?.takeIf { it.isNotEmpty() }?.let { return it }
        fetchAndParseTenor(tenorV1Url)?.takeIf { it.isNotEmpty() }?.let { return it }
        fetchAndParseTenor(tenorApiAltUrl)?.takeIf { it.isNotEmpty() }?.let { return it }
        fetchAndParseGiphy(giphyUrl)?.takeIf { it.isNotEmpty() }?.let { return it }

        // 2. Зеркала-прокси для РФ и стран с блокировкой/ограничением Tenor & Giphy
        val proxyWrappedUrls = buildList {
            for (target in listOf(tenorV2Url, tenorV1Url, giphyUrl)) {
                val enc = try { URLEncoder.encode(target, "UTF-8") } catch (_: Throwable) { continue }
                add("https://api.codetabs.com/v1/proxy?quest=$enc" to target.contains("giphy"))
                add("https://corsproxy.io/?url=$enc" to target.contains("giphy"))
                add("https://api.allorigins.win/raw?url=$enc" to target.contains("giphy"))
            }
        }
        for ((mirrorUrl, isGiphy) in proxyWrappedUrls) {
            val parsed = if (isGiphy) fetchAndParseGiphy(mirrorUrl) else fetchAndParseTenor(mirrorUrl)
            if (!parsed.isNullOrEmpty()) return parsed
        }

        // 3. Локальные GIF на устройстве
        return scanDeviceForGifs(context)
    }

    private fun fetchAndParseTenor(urlStr: String): List<GifItem>? {
        val json = httpGetString(urlStr) ?: return null
        return parseTenorJson(json)
    }

    private fun fetchAndParseGiphy(urlStr: String): List<GifItem>? {
        val json = httpGetString(urlStr) ?: return null
        return parseGiphyJson(json)
    }

    @JvmStatic
    fun parseTenorJson(jsonStr: String): List<GifItem> {
        val list = ArrayList<GifItem>()
        try {
            val root = JSONObject(jsonStr)
            val results = root.optJSONArray("results") ?: return list
            for (i in 0 until results.length()) {
                val resObj = results.optJSONObject(i) ?: continue
                var previewUrl: String? = null
                var fullUrl: String? = null

                // Tenor v2 format ("media_formats")
                val mediaFormats = resObj.optJSONObject("media_formats")
                if (mediaFormats != null) {
                    val tinyObj = mediaFormats.optJSONObject("tinygif")
                        ?: mediaFormats.optJSONObject("nanogif")
                        ?: mediaFormats.optJSONObject("mediumgif")
                    previewUrl = tinyObj?.optString("url")

                    val gifObj = mediaFormats.optJSONObject("gif")
                        ?: mediaFormats.optJSONObject("mediumgif")
                    fullUrl = gifObj?.optString("url")
                }

                // Tenor v1 format ("media" array)
                if (previewUrl.isNullOrEmpty() && fullUrl.isNullOrEmpty()) {
                    val mediaArr: JSONArray? = resObj.optJSONArray("media")
                    val firstMedia = mediaArr?.optJSONObject(0)
                    if (firstMedia != null) {
                        val tinyObj = firstMedia.optJSONObject("tinygif")
                            ?: firstMedia.optJSONObject("nanogif")
                            ?: firstMedia.optJSONObject("mediumgif")
                        previewUrl = tinyObj?.optString("url")
                        val gifObj = firstMedia.optJSONObject("gif")
                            ?: firstMedia.optJSONObject("mediumgif")
                        fullUrl = gifObj?.optString("url")
                    }
                }

                if (fullUrl.isNullOrEmpty()) fullUrl = previewUrl
                if (previewUrl.isNullOrEmpty()) previewUrl = fullUrl

                if (!previewUrl.isNullOrEmpty() && !fullUrl.isNullOrEmpty()) {
                    list.add(
                        GifItem(
                            id = resObj.optString("id"),
                            previewUrl = previewUrl,
                            fullUrl = fullUrl,
                            previewMirrors = buildImageMirrors(previewUrl),
                            fullMirrors = buildImageMirrors(fullUrl)
                        )
                    )
                }
            }
        } catch (_: Throwable) {}
        return list
    }

    @JvmStatic
    fun parseGiphyJson(jsonStr: String): List<GifItem> {
        val list = ArrayList<GifItem>()
        try {
            val root = JSONObject(jsonStr)
            val results = root.optJSONArray("data") ?: return list
            for (i in 0 until results.length()) {
                val resObj = results.optJSONObject(i) ?: continue
                val imagesObj = resObj.optJSONObject("images") ?: continue
                val fixedObj = imagesObj.optJSONObject("fixed_height")
                    ?: imagesObj.optJSONObject("fixed_width_small")
                    ?: imagesObj.optJSONObject("preview_gif")
                val origObj = imagesObj.optJSONObject("original")
                    ?: imagesObj.optJSONObject("downsized")
                val previewUrl = fixedObj?.optString("url")?.takeIf { it.isNotEmpty() }
                    ?: origObj?.optString("url")?.takeIf { it.isNotEmpty() }
                val fullUrl = origObj?.optString("url")?.takeIf { it.isNotEmpty() } ?: previewUrl
                if (!previewUrl.isNullOrEmpty() && !fullUrl.isNullOrEmpty()) {
                    list.add(
                        GifItem(
                            id = resObj.optString("id"),
                            previewUrl = previewUrl,
                            fullUrl = fullUrl,
                            previewMirrors = buildImageMirrors(previewUrl),
                            fullMirrors = buildImageMirrors(fullUrl)
                        )
                    )
                }
            }
        } catch (_: Throwable) {}
        return list
    }

    @JvmStatic
    fun scanDeviceForGifs(context: Context): List<GifItem> {
        val list = ArrayList<GifItem>()
        try {
            val queryUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DATA,
                MediaStore.Images.Media.DISPLAY_NAME
            )
            val selection = "${MediaStore.Images.Media.MIME_TYPE}=? OR ${MediaStore.Images.Media.DISPLAY_NAME} LIKE '%.gif'"
            val selectionArgs = arrayOf("image/gif")
            val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

            context.contentResolver.query(queryUri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val dataCol = cursor.getColumnIndex(MediaStore.Images.Media.DATA)
                var count = 0
                while (cursor.moveToNext() && count < 50) {
                    val id = cursor.getLong(idCol)
                    val path = if (dataCol != -1) cursor.getString(dataCol) else null
                    val contentUri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    val gifUriStr = if (!path.isNullOrEmpty() && File(path).exists()) {
                        Uri.fromFile(File(path)).toString()
                    } else {
                        contentUri.toString()
                    }
                    list.add(GifItem(id.toString(), gifUriStr, gifUriStr))
                    count++
                }
            }
        } catch (_: Throwable) {}
        return list
    }

    @JvmStatic
    fun loadGifThumbnail(imageView: ImageView, item: GifItem, fallbackIconView: View?) {
        fallbackIconView?.visibility = View.GONE
        if (imageView.getTag(R.id.tag_media_path_key) == item.previewUrl && imageView.drawable != null) {
            fallbackIconView?.visibility = View.GONE
            return
        }
        val prevTag = imageView.getTag(R.id.tag_media_path_key)
        imageView.setTag(R.id.tag_media_path_key, item.previewUrl)

        val ctx = imageView.context
        val placeholderColor = try {
            ContextCompat.getColor(ctx, R.color.prime_search_bg)
        } catch (_: Throwable) {
            Color.TRANSPARENT
        }
        val placeholderDrawable: Drawable = if (prevTag == item.previewUrl && imageView.drawable != null) {
            imageView.drawable
        } else {
            ColorDrawable(placeholderColor)
        }

        val candidates = ArrayList<String>(4).apply {
            add(item.previewUrl)
            for (m in item.previewMirrors) {
                if (size >= 4) break
                add(m)
            }
        }

        val requestManager = Glide.with(ctx)
        var chain: RequestBuilder<Drawable>? = null
        for (i in candidates.lastIndex downTo 0) {
            val model: Any = toGlideModel(candidates[i])
            var req = requestManager
                .load(model)
                .diskCacheStrategy(DiskCacheStrategy.DATA)
                .centerCrop()
                .timeout(6500)
                .placeholder(placeholderDrawable)
            if (i == candidates.lastIndex) {
                req = req.listener(object : RequestListener<Drawable> {
                    override fun onLoadFailed(
                        e: GlideException?,
                        model: Any?,
                        target: Target<Drawable>,
                        isFirstResource: Boolean
                    ): Boolean {
                        fallbackIconView?.visibility = View.VISIBLE
                        return false
                    }

                    override fun onResourceReady(
                        resource: Drawable,
                        model: Any,
                        target: Target<Drawable>?,
                        dataSource: DataSource,
                        isFirstResource: Boolean
                    ): Boolean {
                        fallbackIconView?.visibility = View.GONE
                        return false
                    }
                })
            } else if (chain != null) {
                req = req.error(chain)
            }
            chain = req
        }
        chain?.into(imageView)
    }

    @JvmStatic
    fun downloadGifBytes(item: GifItem): ByteArray? {
        val candidates = ArrayList<String>().apply {
            add(item.fullUrl)
            addAll(item.fullMirrors)
        }
        for (urlStr in candidates) {
            val bytes = httpGetBytes(urlStr, connectTimeoutMs = 6000, readTimeoutMs = 9000)
            if (bytes != null && bytes.size > 64) {
                return bytes
            }
        }
        return null
    }

    private fun toGlideModel(urlStr: String): Any {
        return if (urlStr.startsWith("http://") || urlStr.startsWith("https://")) {
            GlideUrl(
                urlStr,
                LazyHeaders.Builder()
                    .addHeader("User-Agent", USER_AGENT)
                    .addHeader("Accept", "image/gif,image/webp,image/*,*/*;q=0.8")
                    .build()
            )
        } else {
            urlStr
        }
    }

    private fun httpGetString(urlStr: String): String? {
        val bytes = httpGetBytes(urlStr, connectTimeoutMs = 3500, readTimeoutMs = 4500) ?: return null
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun httpGetBytes(urlStr: String, connectTimeoutMs: Int, readTimeoutMs: Int): ByteArray? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "*/*")
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { input ->
                    val baos = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        baos.write(buf, 0, read)
                    }
                    baos.toByteArray()
                }
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }
}
