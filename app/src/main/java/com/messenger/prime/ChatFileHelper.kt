package com.messenger.prime

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object ChatFileHelper {

    private const val TAG = "ChatFileHelper"
    private const val PREFS_PUBLIC_DOWNLOADS = "PrimePublicDownloads"

    enum class FileCategory {
        APK,
        ARCHIVE,
        DOCUMENT,
        AUDIO,
        VIDEO,
        IMAGE,
        CODE,
        GENERIC
    }

    data class FileDescriptor(
        val category: FileCategory,
        val extensionBadge: String,
        val roleLabel: String,
        val mimeType: String
    )

    private val ioExecutor = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "PrimeChatFileIO").apply { isDaemon = true }
    }
    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }
    private val savedPublicCache = ConcurrentHashMap<String, Boolean>()

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    @JvmStatic
    fun extractExtension(fileName: String?, filePath: String? = null): String {
        val fromName = extractExtSingle(fileName)
        if (fromName.isNotEmpty()) return fromName
        return extractExtSingle(filePath)
    }

    private fun extractExtSingle(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val clean = raw.trim()
            .substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('/')
            .substringAfterLast('\\')
        val dot = clean.lastIndexOf('.')
        if (dot <= 0 || dot >= clean.length - 1) return ""
        return clean.substring(dot + 1).lowercase(Locale.ROOT)
    }

    @JvmStatic
    fun isApkFile(fileName: String?, filePath: String? = null): Boolean {
        val ext = extractExtension(fileName, filePath)
        return ext == "apk"
    }

    @JvmStatic
    fun isRemoteUrl(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val lower = path.trim().lowercase(Locale.ROOT)
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    @JvmStatic
    fun describeFile(fileName: String?, filePath: String? = null): FileDescriptor {
        val ext = extractExtension(fileName, filePath)
        val badge = ext.uppercase(Locale.ROOT).take(5).ifEmpty { "FILE" }
        val mime = resolveMimeType(fileName, filePath)

        return when (ext) {
            "apk" -> FileDescriptor(FileCategory.APK, "APK", "Установить APK", mime)
            "aab" -> FileDescriptor(FileCategory.APK, "AAB", "Пакет Android", mime)
            "zip", "rar", "7z", "tar", "gz", "bz2", "xz" ->
                FileDescriptor(FileCategory.ARCHIVE, badge, "Архив", mime)
            "pdf" -> FileDescriptor(FileCategory.DOCUMENT, "PDF", "Документ PDF", mime)
            "doc", "docx", "odt", "rtf" ->
                FileDescriptor(FileCategory.DOCUMENT, badge, "Документ", mime)
            "xls", "xlsx", "ods", "csv" ->
                FileDescriptor(FileCategory.DOCUMENT, badge, "Таблица", mime)
            "ppt", "pptx", "odp" ->
                FileDescriptor(FileCategory.DOCUMENT, badge, "Презентация", mime)
            "txt", "md", "log" ->
                FileDescriptor(FileCategory.DOCUMENT, badge, "Текст", mime)
            "epub", "fb2", "djvu" ->
                FileDescriptor(FileCategory.DOCUMENT, badge, "Книга", mime)
            "json", "xml", "html", "htm", "js", "mjs", "ts", "kt", "java", "py", "lua", "sh", "yaml", "yml" ->
                FileDescriptor(FileCategory.CODE, badge, "Файл данных", mime)
            "mp3", "m4a", "aac", "wav", "ogg", "flac", "opus", "wma" ->
                FileDescriptor(FileCategory.AUDIO, badge, "Аудиофайл", mime)
            "mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v" ->
                FileDescriptor(FileCategory.VIDEO, badge, "Видеофайл", mime)
            "jpg", "jpeg", "png", "webp", "gif", "svg", "heic", "bmp" ->
                FileDescriptor(FileCategory.IMAGE, badge, "Изображение", mime)
            else -> FileDescriptor(FileCategory.GENERIC, badge, "Файл", mime)
        }
    }

    @JvmStatic
    fun resolveMimeType(fileName: String?, filePath: String? = null): String {
        val ext = extractExtension(fileName, filePath)
        if (ext.isEmpty()) return "*/*"
        return when (ext) {
            "apk" -> "application/vnd.android.package-archive"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            "rar" -> "application/vnd.rar"
            "7z" -> "application/x-7z-compressed"
            "tar" -> "application/x-tar"
            "gz" -> "application/gzip"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "csv" -> "text/csv"
            "txt", "log", "md" -> "text/plain"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "html", "htm" -> "text/html"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "aac" -> "audio/aac"
            "ogg", "opus" -> "audio/ogg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "3gp" -> "video/3gpp"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "svg" -> "image/svg+xml"
            else -> runCatching { MimeTypeMap.getSingleton()?.getMimeTypeFromExtension(ext) }
                .getOrNull() ?: "*/*"
        }
    }

    @JvmStatic
    fun formatFileSizeTabular(bytes: Long): String {
        if (bytes <= 0L) return "0 Б"
        if (bytes < 1024L) return "$bytes Б"
        if (bytes < 1024L * 1024L) {
            return String.format(Locale.getDefault(), "%.1f КБ", bytes / 1024.0)
        }
        if (bytes < 1024L * 1024L * 1024L) {
            return String.format(Locale.getDefault(), "%.1f МБ", bytes / (1024.0 * 1024.0))
        }
        return String.format(Locale.getDefault(), "%.2f ГБ", bytes / (1024.0 * 1024.0 * 1024.0))
    }

    @JvmStatic
    fun resolveLocalFile(context: Context?, path: String?): File? {
        if (path.isNullOrBlank()) return null
        var clean = path.trim()
        if (clean.startsWith("file://")) {
            clean = Uri.parse(clean).path ?: clean
        }
        if (isRemoteUrl(clean) || clean.startsWith("content://")) return null

        val direct = File(clean)
        if (direct.exists() && direct.isFile) return direct
        if (context != null) {
            val inFiles = File(context.filesDir, clean)
            if (inFiles.exists() && inFiles.isFile) return inFiles
            val inCache = File(context.cacheDir, clean)
            if (inCache.exists() && inCache.isFile) return inCache
            context.getExternalFilesDir(null)?.let { extDir ->
                val inExt = File(extDir, clean)
                if (inExt.exists() && inExt.isFile) return inExt
            }
        }
        return null
    }

    @JvmStatic
    fun isFileLocallyAvailable(context: Context?, path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val clean = path.trim()
        if (isRemoteUrl(clean)) return false
        if (clean.startsWith("content://")) {
            if (context == null) return true
            return try {
                context.contentResolver.openInputStream(Uri.parse(clean))?.use { true } ?: false
            } catch (_: Exception) {
                false
            }
        }
        return resolveLocalFile(context, clean) != null
    }

    private fun buildPublicDownloadKey(localPath: String?, fileName: String?): String {
        val safeName = sanitizeFileName(fileName ?: File(localPath.orEmpty()).name)
        return "${localPath.orEmpty().trim()}|$safeName"
    }

    @JvmStatic
    fun isSavedInPublicDownloads(context: Context, localPath: String?, fileName: String?): Boolean {
        val key = buildPublicDownloadKey(localPath, fileName)
        savedPublicCache[key]?.let { return it }

        val sp = context.getSharedPreferences(PREFS_PUBLIC_DOWNLOADS, Context.MODE_PRIVATE)
        val recordedUriOrPath = sp.getString(key, null) ?: return false
        val exists = try {
            if (recordedUriOrPath.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(recordedUriOrPath))?.use { true } ?: false
            } else {
                val f = File(recordedUriOrPath)
                f.exists() && f.isFile
            }
        } catch (_: Exception) {
            false
        }
        if (!exists) {
            sp.edit().remove(key).apply()
        }
        savedPublicCache[key] = exists
        return exists
    }

    @JvmStatic
    fun saveFileToPublicDownloads(
        context: Context,
        sourcePath: String?,
        displayFileName: String?,
        onSuccess: ((String) -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        if (sourcePath.isNullOrBlank()) {
            onError?.invoke("Путь к файлу не указан")
            return
        }
        val appCtx = context.applicationContext
        ioExecutor.execute {
            try {
                val cleanSource = sourcePath.trim()
                val localFile = resolveLocalFile(appCtx, cleanSource)
                val targetName = sanitizeFileName(
                    displayFileName?.takeIf { it.isNotBlank() }
                        ?: localFile?.name
                        ?: Uri.parse(cleanSource).lastPathSegment
                        ?: "file_${System.currentTimeMillis()}"
                )
                val mime = resolveMimeType(targetName, cleanSource)
                val inputStream: InputStream = when {
                    localFile != null -> FileInputStream(localFile)
                    cleanSource.startsWith("content://") ->
                        appCtx.contentResolver.openInputStream(Uri.parse(cleanSource))
                            ?: throw IllegalStateException("Не удалось открыть исходный файл")
                    else -> throw IllegalStateException("Файл не найден на устройстве")
                }

                val savedLocation: String
                val savedSize: Long
                inputStream.use { input ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val values = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, targetName)
                            put(MediaStore.Downloads.MIME_TYPE, mime)
                            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Prime")
                            put(MediaStore.Downloads.IS_PENDING, 1)
                        }
                        val resolver = appCtx.contentResolver
                        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                            ?: throw IllegalStateException("Не удалось создать запись в Загрузках")
                        var copied = 0L
                        try {
                            resolver.openOutputStream(uri)?.use { output ->
                                copied = input.copyTo(output, bufferSize = 16 * 1024)
                                output.flush()
                            } ?: throw IllegalStateException("Не удалось записать файл в Загрузки")
                            values.clear()
                            values.put(MediaStore.Downloads.IS_PENDING, 0)
                            resolver.update(uri, values, null, null)
                        } catch (e: Exception) {
                            try {
                                resolver.delete(uri, null, null)
                            } catch (_: Exception) {}
                            throw e
                        }
                        savedLocation = uri.toString()
                        savedSize = copied
                    } else {
                        @Suppress("DEPRECATION")
                        val dir = File(
                            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                            "Prime"
                        )
                        if (!dir.exists()) dir.mkdirs()
                        var dest = File(dir, targetName)
                        if (dest.exists()) {
                            val base = dest.nameWithoutExtension
                            val ext = dest.extension
                            val suffix = System.currentTimeMillis().toString().takeLast(4)
                            dest = File(dir, if (ext.isNotEmpty()) "${base}_$suffix.$ext" else "${base}_$suffix")
                        }
                        var copied = 0L
                        FileOutputStream(dest).use { output ->
                            copied = input.copyTo(output, bufferSize = 16 * 1024)
                            output.flush()
                        }
                        savedLocation = dest.absolutePath
                        savedSize = copied
                    }
                }

                val key = buildPublicDownloadKey(cleanSource, displayFileName ?: targetName)
                appCtx.getSharedPreferences(PREFS_PUBLIC_DOWNLOADS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(key, savedLocation)
                    .apply()
                savedPublicCache[key] = true

                if (localFile != null) {
                    DownloadsManager.addDownload(
                        context = appCtx,
                        fileName = targetName,
                        filePath = localFile.absolutePath,
                        fileSize = if (savedSize > 0L) savedSize else localFile.length(),
                        mimeType = mime,
                        sourceType = if (isApkFile(targetName)) DownloadSourceType.UPDATE else DownloadSourceType.CHAT,
                        sourceName = "Загрузки Prime"
                    )
                }

                mainHandler.post { onSuccess?.invoke(targetName) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save file to Downloads/Prime", e)
                mainHandler.post {
                    onError?.invoke(e.localizedMessage ?: "Не удалось сохранить файл")
                }
            }
        }
    }

    @JvmStatic
    fun downloadRemoteFileToLocal(
        context: Context,
        url: String,
        displayFileName: String?,
        onProgress: (Int) -> Unit,
        onComplete: (File) -> Unit,
        onError: (String) -> Unit,
        isCancelled: () -> Boolean
    ) {
        val appCtx = context.applicationContext
        ioExecutor.execute {
            val safeName = sanitizeFileName(
                displayFileName?.takeIf { it.isNotBlank() }
                    ?: url.substringBefore('?').substringAfterLast('/').takeIf { it.isNotBlank() }
                    ?: "file_${System.currentTimeMillis()}"
            )
            val destFile = File(appCtx.filesDir, "rec_file_${System.currentTimeMillis()}_$safeName")
            try {
                val request = Request.Builder().url(url).build()
                downloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code}")
                    }
                    val body = response.body
                    val total = body.contentLength()
                    var downloaded = 0L
                    var lastReportedPct = -1

                    body.byteStream().use { input ->
                        FileOutputStream(destFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                if (isCancelled()) {
                                    destFile.delete()
                                    return@execute
                                }
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (total > 0L) {
                                    val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 99)
                                    if (pct != lastReportedPct) {
                                        lastReportedPct = pct
                                        mainHandler.post { onProgress(pct) }
                                    }
                                }
                            }
                            output.flush()
                        }
                    }
                }

                if (isCancelled()) {
                    destFile.delete()
                    return@execute
                }

                DownloadsManager.addDownload(
                    context = appCtx,
                    fileName = safeName,
                    filePath = destFile.absolutePath,
                    fileSize = destFile.length(),
                    mimeType = resolveMimeType(safeName, destFile.absolutePath),
                    sourceType = if (isApkFile(safeName)) DownloadSourceType.UPDATE else DownloadSourceType.CHAT,
                    sourceName = "Файлы чата"
                )
                mainHandler.post { onComplete(destFile) }
            } catch (e: Exception) {
                if (destFile.exists()) destFile.delete()
                Log.e(TAG, "Failed to download remote file: $url", e)
                mainHandler.post {
                    onError(e.localizedMessage ?: "Ошибка загрузки файла")
                }
            }
        }
    }

    @JvmStatic
    fun openOrInstallChatFile(context: Context?, filePath: String?, fallbackFileName: String?) {
        if (context == null || filePath.isNullOrBlank()) return
        val act = findActivity(context)
        try {
            if (act is ChatPersonActivity) {
                act.setOpeningSubActivity(true)
            }

            val cleanPath = filePath.trim()
            val uri: Uri
            val resolvedFileName: String

            if (cleanPath.startsWith("content://")) {
                uri = Uri.parse(cleanPath)
                resolvedFileName = fallbackFileName?.takeIf { it.isNotBlank() }
                    ?: uri.lastPathSegment
                    ?: ""
            } else {
                val file = resolveLocalFile(context, cleanPath)
                if (file == null || !file.exists()) {
                    if (act != null) {
                        PrimeNotification.show(act, "Файл не найден на устройстве")
                    }
                    return
                }
                resolvedFileName = fallbackFileName?.takeIf { it.isNotBlank() } ?: file.name
                uri = try {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                } catch (_: IllegalArgumentException) {
                    val safeName = sanitizeFileName(resolvedFileName)
                    val cacheCopy = File(context.cacheDir, "open_${System.currentTimeMillis()}_$safeName")
                    FileInputStream(file).use { input ->
                        FileOutputStream(cacheCopy).use { output ->
                            input.copyTo(output, bufferSize = 8192)
                            output.flush()
                        }
                    }
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cacheCopy)
                }
            }

            var mime = if (cleanPath.startsWith("content://")) {
                context.contentResolver.getType(uri).orEmpty()
            } else {
                ""
            }
            if (mime.isBlank() || mime == "*/*") {
                mime = resolveMimeType(resolvedFileName, cleanPath)
            }

            if (isApkFile(resolvedFileName, cleanPath) ||
                mime.equals("application/vnd.android.package-archive", ignoreCase = true)
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !context.packageManager.canRequestPackageInstalls()
                ) {
                    if (act != null) {
                        PrimeBlurDialog.show(
                            activity = act,
                            title = act.getString(R.string.hub_apk_perm_dialog_title),
                            message = act.getString(R.string.hub_apk_perm_dialog_desc),
                            positiveText = act.getString(R.string.settings_title),
                            negativeText = act.getString(R.string.action_cancel),
                            iconRes = R.drawable.ic_apk,
                            onPositive = {
                                try {
                                    val settingsIntent = Intent(
                                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:${act.packageName}")
                                    )
                                    act.startActivity(settingsIntent)
                                } catch (_: Exception) {
                                    try {
                                        act.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                                    } catch (_: Exception) {}
                                }
                            }
                        )
                    } else {
                        PrimeNotification.show(context, "Разрешите установку из неизвестных источников")
                    }
                    return
                }
                launchViewer(context, act, uri, "application/vnd.android.package-archive", resolvedFileName)
                return
            }

            launchViewer(context, act, uri, mime, resolvedFileName)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open chat file", e)
            if (act != null) {
                PrimeNotification.show(act, "Ошибка при открытии файла")
            }
        }
    }

    private fun launchViewer(
        context: Context,
        act: Activity?,
        uri: Uri,
        mime: String,
        fileLabel: String
    ) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri(fileLabel, uri)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            val chooserTarget = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newRawUri(fileLabel, uri)
            }
            val chooser = Intent.createChooser(chooserTarget, "Открыть файл").apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            try {
                context.startActivity(chooser)
            } catch (_: Exception) {
                if (act != null) {
                    PrimeNotification.show(act, "Нет приложения для открытия файла")
                }
            }
        }
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        return cleaned.ifEmpty { "file_${System.currentTimeMillis()}" }
    }

    private fun findActivity(context: Context?): Activity? {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }
}
