package com.messenger.prime

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.LinearLayout
import androidx.fragment.app.FragmentActivity
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

data class PluginEventContext(
    val hook: String = "manual",
    val args: String = "",
    val command: String = "",
    val chatAddress: String = "",
    val chatName: String = "",
    val sender: String = "",
    val messageText: String = "",
    val messageId: String = "",
    val screen: String = "",
    val extraJson: String = ""
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("hook", hook)
        put("args", args)
        put("command", command)
        put("chatAddress", chatAddress)
        put("chatName", chatName)
        put("sender", sender)
        put("messageText", messageText)
        put("messageId", messageId)
        put("screen", screen)
        put("extraJson", extraJson)
    }

    fun toMap(): Map<String, String> = mapOf(
        "hook" to hook,
        "args" to args,
        "command" to command,
        "chatAddress" to chatAddress,
        "chatName" to chatName,
        "sender" to sender,
        "messageText" to messageText,
        "messageId" to messageId,
        "screen" to screen,
        "extraJson" to extraJson
    )
}

data class PluginExecutionResult(
    val success: Boolean,
    val output: String = "",
    val error: String = "",
    val logs: List<String> = emptyList(),
    val durationMs: Long = 0L,
    val replyText: String? = null,
    val insertText: String? = null,
    val modifiedText: String? = null,
    val cancelAction: Boolean = false
)

open class PrimePluginBridge(
    private val context: Context,
    private val plugin: PluginItem,
    val event: PluginEventContext = PluginEventContext()
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val collectedLogs = mutableListOf<String>()

    @Volatile var replyText: String? = null
        private set
    @Volatile var insertText: String? = null
        private set
    @Volatile var modifiedText: String? = null
        private set
    @Volatile var cancelAction: Boolean = false
        private set
    @Volatile var explicitResult: String? = null
        private set

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    fun getCollectedLogs(): List<String> = synchronized(collectedLogs) { collectedLogs.toList() }

    private fun recordLog(level: String, message: String) {
        synchronized(collectedLogs) {
            collectedLogs.add("[$level] $message")
        }
        PluginLogBuffer.append(plugin.id, level, message)
        android.util.Log.d("PrimePlugin", "[${plugin.effectiveTitle()}] [$level] $message")
    }

    private fun checkPermission(perm: String, actionName: String): Boolean {
        if (plugin.permissions.contains(perm)) return true
        recordLog("DENIED", "Нет разрешения '$perm' для $actionName")
        return false
    }

    private fun resolveActiveActivity(): Activity? {
        return (context as? Activity)?.takeIf { !it.isFinishing && !it.isDestroyed }
            ?: PrimeApplication.getCurrentActivity()
    }

    // --- Logging & Result ---

    @JavascriptInterface
    fun log(message: String) {
        recordLog("LOG", message)
    }

    @JavascriptInterface
    fun info(message: String) {
        recordLog("INFO", message)
    }

    @JavascriptInterface
    fun warn(message: String) {
        recordLog("WARN", message)
    }

    @JavascriptInterface
    fun error(message: String) {
        recordLog("ERR", message)
    }

    @JavascriptInterface
    fun setResult(value: String) {
        explicitResult = value
    }

    @JavascriptInterface
    fun setReplyText(text: String) {
        replyText = text
    }

    @JavascriptInterface
    fun setInsertText(text: String) {
        insertText = text
    }

    @JavascriptInterface
    fun setModifiedText(text: String) {
        modifiedText = text
    }

    @JavascriptInterface
    fun setCancelAction(cancel: Boolean) {
        cancelAction = cancel
    }

    @JavascriptInterface
    fun getEventJson(): String = event.toJsonObject().toString()

    // --- UI & Feedback ---

    @JavascriptInterface
    fun toast(message: String) {
        if (!checkPermission(PluginPermission.UI, "toast")) return
        recordLog("UI", message)
        mainHandler.post {
            PrimeNotification.show(
                context,
                "${plugin.effectiveTitle()}: $message"
            )
        }
    }

    @JavascriptInterface
    fun notify(title: String, message: String) {
        if (!checkPermission(PluginPermission.UI, "notify")) return
        recordLog("NOTIFY", "$title — $message")
        mainHandler.post {
            PrimeNotification.show(context, "$title: $message")
        }
    }

    @JavascriptInterface
    fun showDialog(title: String, message: String) {
        if (!checkPermission(PluginPermission.UI, "showDialog")) return
        mainHandler.post {
            val act = resolveActiveActivity()
            if (act != null) {
                PrimeBlurDialog.show(
                    activity = act,
                    title = title,
                    message = message,
                    positiveText = "Понятно",
                    negativeText = null
                )
            } else {
                PrimeNotification.show(context, "$title: $message")
            }
        }
    }

    @JavascriptInterface
    fun showHtml(title: String, htmlBody: String) {
        if (!checkPermission(PluginPermission.UI, "showHtml")) return
        mainHandler.post {
            val act = resolveActiveActivity() ?: return@post
            try {
                val layout = LinearLayout(act).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
                val webView = WebView(act).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        (380 * resources.displayMetrics.density).toInt()
                    )
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    @Suppress("DEPRECATION")
                    settings.allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    settings.allowUniversalAccessFromFileURLs = false
                    addJavascriptInterface(this@PrimePluginBridge, "Prime")
                    addJavascriptInterface(this@PrimePluginBridge, "Android")
                    val themedHtml = injectPrimeThemeCss(act, htmlBody)
                    loadDataWithBaseURL("file:///android_asset/", themedHtml, "text/html", "UTF-8", null)
                }
                layout.addView(webView)
                PrimeBlurDialog.show(
                    activity = act,
                    title = title.ifBlank { plugin.effectiveTitle() },
                    customView = layout,
                    positiveText = act.getString(R.string.settings_close),
                    negativeText = null
                )
            } catch (e: Exception) {
                recordLog("ERR", "showHtml: ${e.message}")
            }
        }
    }

    @JavascriptInterface
    fun copyToClipboard(text: String) {
        if (!checkPermission(PluginPermission.UI, "copyToClipboard")) return
        mainHandler.post {
            try {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                val clip = android.content.ClipData.newPlainText("Plugin Output", text)
                clipboard?.setPrimaryClip(clip)
                PrimeNotification.show(context, PrimeLocaleManager.getString(context, R.string.plugin_copied_format, text.take(48)))
            } catch (_: Exception) {}
        }
    }

    @JavascriptInterface
    fun vibrate(durationMs: Long) {
        if (!checkPermission(PluginPermission.DEVICE, "vibrate")) return
        try {
            val ms = durationMs.coerceIn(10L, 1500L)
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(android.os.VibrationEffect.createOneShot(ms, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(ms)
            }
        } catch (_: Exception) {}
    }

    @JavascriptInterface
    fun playSound() {
        if (!checkPermission(PluginPermission.DEVICE, "playSound")) return
        try {
            val ringtoneUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
            android.media.RingtoneManager.getRingtone(context, ringtoneUri)?.play()
        } catch (_: Exception) {}
    }

    // --- Navigation ---

    @JavascriptInterface
    fun openSettings() {
        if (!checkPermission(PluginPermission.UI, "openSettings")) return
        context.startActivity(Intent(context, SettingsActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    @JavascriptInterface
    fun openSearch() {
        if (!checkPermission(PluginPermission.UI, "openSearch")) return
        context.startActivity(Intent(context, SearchHubActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    @JavascriptInterface
    fun openMediaPlayer() {
        if (!checkPermission(PluginPermission.UI, "openMediaPlayer")) return
        context.startActivity(Intent(context, MediaPlayerActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    @JavascriptInterface
    fun openWallpaperEditor() {
        if (!checkPermission(PluginPermission.UI, "openWallpaperEditor")) return
        context.startActivity(Intent(context, WallpaperEditorActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    @JavascriptInterface
    fun openProfile() {
        if (!checkPermission(PluginPermission.UI, "openProfile")) return
        context.startActivity(Intent(context, PersonInformationActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    @JavascriptInterface
    fun openOverlay() {
        if (!checkPermission(PluginPermission.UI, "openOverlay")) return
        try {
            PrimeOverlayService.toggleOverlayService(context)
        } catch (_: Exception) {}
    }

    @JavascriptInterface
    fun openChat(addressOrName: String) {
        if (!checkPermission(PluginPermission.UI, "openChat")) return
        try {
            val name = ChatHistoryManager.getDisplayNameForAddress(context, addressOrName)
            val intent = Intent(context, ChatPersonActivity::class.java).apply {
                putExtra("device_address", addressOrName)
                putExtra("device_name", name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    @JavascriptInterface
    fun openUrl(urlStr: String) {
        if (!checkPermission(PluginPermission.UI, "openUrl")) return
        mainHandler.post {
            try {
                val act = resolveActiveActivity() as? FragmentActivity
                if (act != null) {
                    com.messenger.prime.browser.AppBrowserManager.openUrl(act, urlStr)
                } else {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(urlStr)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            } catch (_: Exception) {}
        }
    }

    @JavascriptInterface
    fun getCurrentScreen(): String {
        return resolveActiveActivity()?.javaClass?.simpleName ?: ""
    }

    @JavascriptInterface
    fun openAiChat() {
        if (!checkPermission(PluginPermission.UI, "openAiChat")) return
        context.startActivity(Intent(context, AiChatActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    @JavascriptInterface
    fun openPluginsSettings() {
        if (!checkPermission(PluginPermission.UI, "openPluginsSettings")) return
        context.startActivity(Intent(context, SettingsPluginsActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    @JavascriptInterface
    fun openDownloads() {
        if (!checkPermission(PluginPermission.UI, "openDownloads")) return
        val intent = Intent(context, SearchHubActivity::class.java).apply {
            putExtra("EXTRA_INITIAL_TAB", "files")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    @JavascriptInterface
    fun openScreen(screenName: String) {
        if (!checkPermission(PluginPermission.UI, "openScreen")) return
        when (screenName.trim().lowercase(Locale.US)) {
            "chats", "chatlist", "main" -> context.startActivity(Intent(context, ChatListActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            "search", "hub" -> openSearch()
            "downloads", "files" -> openDownloads()
            "settings" -> openSettings()
            "plugins" -> openPluginsSettings()
            "appearance" -> context.startActivity(Intent(context, SettingsAppearanceActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            "account" -> context.startActivity(Intent(context, SettingsAccountActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            "chat_settings" -> context.startActivity(Intent(context, SettingsChatActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            "storage" -> context.startActivity(Intent(context, SettingsStorageActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            "browser_settings", "browser" -> context.startActivity(Intent(context, SettingsBrowserActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            "language" -> context.startActivity(Intent(context, SettingsLanguageActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            "about" -> context.startActivity(Intent(context, SettingsAboutActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            "media", "player" -> openMediaPlayer()
            "wallpaper" -> openWallpaperEditor()
            "ai" -> openAiChat()
            "profile" -> openProfile()
            "rich_editor" -> context.startActivity(Intent(context, RichEditorActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            else -> recordLog("WARN", "Неизвестный экран: $screenName")
        }
    }

    @JavascriptInterface
    fun runPlugin(nameOrId: String, args: String = ""): String {
        val target = nameOrId.trim()
        if (target.isBlank()) return ""
        if (target == plugin.id || target.equals(plugin.name, true) || target.equals(plugin.displayName, true)) {
            recordLog("WARN", "Запрещён рекурсивный запуск самого себя: $target")
            return ""
        }
        return PluginManager.runPlugin(context, target, args)
    }

    @JavascriptInterface
    fun getCurrentTrackJson(): String {
        val track = PrimeMusicManager.getCurrentTrack() ?: return "{}"
        return JSONObject().apply {
            put("id", track.id)
            put("title", track.title)
            put("artist", track.artist)
            put("path", track.path)
            put("durationMs", track.durationMs)
            put("durationStr", track.durationStr)
            put("isPlaying", PrimeMusicManager.isPlaying())
        }.toString()
    }

    @JavascriptInterface
    fun playTrack(queryOrPath: String): Boolean {
        if (!checkPermission(PluginPermission.DEVICE, "playTrack")) return false
        val q = queryOrPath.trim()
        if (q.isBlank()) {
            if (PrimeMusicManager.getCurrentTrack() == null) return false
            if (!PrimeMusicManager.isPlaying()) {
                mainHandler.post { PrimeMusicManager.togglePlayPause(context) }
            }
            return true
        }
        if (q.startsWith("content://") || q.startsWith("http://") || q.startsWith("https://") || File(q).exists()) {
            val title = q.substringAfterLast('/').substringBeforeLast('.').ifBlank { "Track" }
            val track = TrackItem(
                id = UUID.randomUUID().toString(),
                title = title,
                artist = "Prime",
                path = q,
                durationMs = 0L
            )
            mainHandler.post { PrimeMusicManager.playTrack(context, track) }
            return true
        }
        val audioMatch = DownloadsManager.getDownloadsForCurrentUser(context).firstOrNull { item ->
            val lower = item.fileName.lowercase(Locale.US)
            val isAudio = item.mimeType.startsWith("audio/") ||
                lower.endsWith(".mp3") || lower.endsWith(".m4a") || lower.endsWith(".ogg") ||
                lower.endsWith(".wav") || lower.endsWith(".flac")
            isAudio && (item.fileName.contains(q, ignoreCase = true) || item.filePath.contains(q, ignoreCase = true))
        } ?: return false
        val track = TrackItem(
            id = audioMatch.id,
            title = audioMatch.fileName.substringBeforeLast('.'),
            artist = audioMatch.sourceName.ifBlank { "Prime" },
            path = audioMatch.filePath,
            durationMs = 0L,
            fileSize = audioMatch.fileSize
        )
        mainHandler.post { PrimeMusicManager.playTrack(context, track) }
        return true
    }

    @JavascriptInterface
    fun pauseMusic() {
        if (!checkPermission(PluginPermission.DEVICE, "pauseMusic")) return
        if (PrimeMusicManager.isPlaying()) {
            mainHandler.post { PrimeMusicManager.togglePlayPause(context) }
        }
    }

    @JavascriptInterface
    fun attachBanner(title: String, htmlOrText: String, position: String = "bottom") {
        if (!checkPermission(PluginPermission.UI, "attachBanner")) return
        PluginRuntime.setPluginBanner(
            pluginId = plugin.id,
            pluginTitle = plugin.effectiveTitle(),
            title = title,
            content = htmlOrText,
            position = position
        )
        recordLog("UI", "Глобальный виджет закреплён ($position)")
    }

    @JavascriptInterface
    fun removeBanner() {
        if (!checkPermission(PluginPermission.UI, "removeBanner")) return
        PluginRuntime.clearPluginBanner(plugin.id)
        recordLog("UI", "Глобальный виджет скрыт")
    }

    // --- Theme & Appearance ---

    @JavascriptInterface
    fun getThemeJson(): String {
        val isDark = SettingsSupport.isDarkThemeActive(context)
        val accent = ColorAccentManager.getCurrentAccentColor(context)
        val accentHex = String.format(Locale.US, "#%06X", 0xFFFFFF and accent)
        return JSONObject().apply {
            put("isDark", isDark)
            put("accentHex", accentHex)
            put("themeName", WinterThemeManager.getEffectiveTheme(context))
            put("isTeto", ColorAccentManager.isTetoTheme(context))
        }.toString()
    }

    @JavascriptInterface
    fun setAccentColor(hexColor: String) {
        if (!checkPermission(PluginPermission.UI, "setAccentColor")) return
        mainHandler.post {
            try {
                val colorInt = Color.parseColor(hexColor)
                ColorAccentManager.setAccentCustom(context, colorInt)
                recordLog("UI", "Акцент изменён на $hexColor")
            } catch (_: Exception) {}
        }
    }

    @JavascriptInterface
    fun changeTheme(isDark: Boolean) {
        if (!checkPermission(PluginPermission.UI, "changeTheme")) return
        mainHandler.post {
            try {
                val newTheme = if (isDark) "dark" else "light"
                context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                    .edit().putString("app_theme", newTheme).apply()
                val mode = if (isDark) androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
                else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(mode)
                WinterThemeManager.refreshAllAttachedOverlays()
                context.sendBroadcast(Intent("com.messenger.prime.THEME_CHANGED").setPackage(context.packageName))
            } catch (_: Exception) {}
        }
    }

    // --- Chats & Messages ---

    @JavascriptInterface
    fun getCurrentUser(): String {
        return ChatHistoryManager.getCurrentUser(context)
    }

    @JavascriptInterface
    fun getChatsJson(): String {
        if (!checkPermission(PluginPermission.CHATS_READ, "getChatsJson")) return "[]"
        return try {
            ChatHistoryManager.getPersistedChatsJson(context)
        } catch (_: Exception) {
            "[]"
        }
    }

    @JavascriptInterface
    fun getMessagesJson(chatIdOrName: String, limit: Int): String {
        if (!checkPermission(PluginPermission.CHATS_READ, "getMessagesJson")) return "[]"
        return try {
            val all = ChatHistoryManager.loadMessages(context, chatIdOrName)
            val safeLimit = limit.coerceIn(1, 200)
            val slice = if (all.size > safeLimit) all.subList(all.size - safeLimit, all.size) else all
            val arr = JSONArray()
            for (m in slice) {
                arr.put(JSONObject().apply {
                    put("id", m.messageId ?: "")
                    put("sender", m.senderLogin ?: "")
                    put("text", m.text ?: "")
                    put("time", m.time ?: "")
                    put("timestamp", m.timestamp)
                    put("outgoing", m.isOutgoing)
                    put("type", m.messageType?.name ?: "TEXT")
                })
            }
            arr.toString()
        } catch (_: Exception) {
            "[]"
        }
    }

    @JavascriptInterface
    fun sendMessage(addressOrName: String, text: String): Boolean {
        if (!checkPermission(PluginPermission.CHATS_WRITE, "sendMessage")) return false
        if (addressOrName.isBlank() || text.isBlank()) return false
        return try {
            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            val senderLogin = ChatHistoryManager.getCurrentUser(context)
            val msgId = "${senderLogin}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().substring(0, 8)}"
            val msg = ChatMessage(text, timeStr, senderLogin, true, null, System.currentTimeMillis(), null, msgId)
            val connected = try {
                BluetoothConnectionManager.getInstance().isConnected(addressOrName) ||
                    BluetoothSocketHolder.isConnectedWith(addressOrName, addressOrName)
            } catch (_: Exception) {
                false
            }
            msg.messageStatus = if (connected) MessageStatus.SENT else MessageStatus.SENDING
            PluginRuntime.markPluginSentMessage(addressOrName, text)
            ChatHistoryManager.saveMessage(context, addressOrName, msg)
            ChatListNotifier.notifyChanged()
            val payload = "$msgId:::$text".toByteArray(Charsets.UTF_8)
            val sentHolder = BluetoothSocketHolder.sendPacket(addressOrName, addressOrName, 0x01.toByte(), payload)
            if (!sentHolder) {
                BluetoothConnectionManager.getInstance().sendPacket(addressOrName, 0x01.toByte(), payload)
            }
            recordLog("CHAT", "Отправлено в $addressOrName: ${text.take(40)}")
            true
        } catch (e: Exception) {
            recordLog("ERR", "sendMessage: ${e.message}")
            false
        }
    }

    @JavascriptInterface
    fun clearChat(address: String) {
        if (!checkPermission(PluginPermission.CHATS_WRITE, "clearChat")) return
        try {
            ChatHistoryManager.deleteHistory(context, address)
            toast(PrimeLocaleManager.getString(context, R.string.plugin_chat_cleared))
        } catch (_: Exception) {}
    }

    @JavascriptInterface
    fun deleteChat(address: String) {
        if (!checkPermission(PluginPermission.CHATS_WRITE, "deleteChat")) return
        try {
            val displayName = ChatHistoryManager.getDisplayNameForAddress(context, address)
            val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val currentUser = sp.getString("current_user", "") ?: ""
            val myName = AvatarManager.getMyDisplayName(context)
            val payload = "DELETE_CHAT:login=$currentUser;name=$myName".toByteArray(Charsets.UTF_8)
            val sent = BluetoothSocketHolder.sendPacket(address, displayName, 8.toByte(), payload)
            if (!sent) {
                BluetoothConnectionManager.getInstance().sendPacket(address, 8.toByte(), payload)
            }
            if (address.equals("PrimeDesktop", ignoreCase = true) || AvatarManager.isDesktopContact(context, displayName, address)) {
                PrimeCompanionServer.broadcastPacket(8.toByte(), payload)
            }
            Thread {
                try { Thread.sleep(200) } catch (_: Exception) {}
                BluetoothConnectionManager.getInstance().blockMacAddress(address, 0, "Chat deleted via plugin")
                PrimeBluetoothService.cancelReconnect(context, address)
                PrimeBluetoothService.cancelReconnect(context, displayName)
                BluetoothConnectionManager.getInstance().disconnect(address)
                BluetoothSocketHolder.removeConnection(address, displayName)
                DeviceBindingManager.unbindDeviceSecurely(context, displayName, address)
                AvatarManager.clearContactAvatar(context, displayName, displayName, address)
                ChatHistoryManager.deleteHistoryCompletely(context, displayName, address)
                PrimeNotification.cancelNotificationForUser(context, displayName, address)
                val intent = Intent("com.messenger.prime.CHAT_DELETED").apply {
                    `package` = context.packageName
                    putExtra("EXTRA_ADDRESS", address)
                    putExtra("EXTRA_NAME", displayName)
                }
                context.sendBroadcast(intent)
            }.start()
            toast(PrimeLocaleManager.getString(context, R.string.plugin_chat_deleted))
        } catch (_: Exception) {}
    }

    // --- Persistent Per-Plugin Storage ---

    @JavascriptInterface
    fun storageGet(key: String, defaultValue: String = ""): String {
        return PluginStorage.get(context, plugin.id, key, defaultValue)
    }

    @JavascriptInterface
    fun storageSet(key: String, value: String) {
        PluginStorage.set(context, plugin.id, key, value)
    }

    @JavascriptInterface
    fun storageRemove(key: String) {
        PluginStorage.remove(context, plugin.id, key)
    }

    @JavascriptInterface
    fun storageKeysJson(): String {
        return JSONArray(PluginStorage.keys(context, plugin.id)).toString()
    }

    // --- Network ---

    @JavascriptInterface
    fun httpGet(urlStr: String): String {
        if (!checkPermission(PluginPermission.NETWORK, "httpGet")) return ""
        return try {
            val req = Request.Builder().url(urlStr).get().build()
            httpClient.newCall(req).execute().use { resp ->
                resp.body?.string() ?: ""
            }
        } catch (e: Exception) {
            recordLog("ERR", "httpGet: ${e.message}")
            ""
        }
    }

    @JavascriptInterface
    fun httpPost(urlStr: String, body: String, contentType: String = "application/json"): String {
        if (!checkPermission(PluginPermission.NETWORK, "httpPost")) return ""
        return try {
            val mediaType = contentType.ifBlank { "application/json" }.toMediaTypeOrNull()
            val reqBody = body.toRequestBody(mediaType)
            val req = Request.Builder().url(urlStr).post(reqBody).build()
            httpClient.newCall(req).execute().use { resp ->
                resp.body?.string() ?: ""
            }
        } catch (e: Exception) {
            recordLog("ERR", "httpPost: ${e.message}")
            ""
        }
    }

    @JavascriptInterface
    fun httpRequest(method: String, urlStr: String, body: String = "", headersJson: String = ""): String {
        if (!checkPermission(PluginPermission.NETWORK, "httpRequest")) {
            return JSONObject().put("ok", false).put("status", 403).put("error", "Permission network denied").toString()
        }
        return try {
            val upper = method.trim().uppercase(Locale.US).ifBlank { "GET" }
            val builder = Request.Builder().url(urlStr)
            if (headersJson.isNotBlank()) {
                val hObj = JSONObject(headersJson)
                val keys = hObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    builder.addHeader(k, hObj.optString(k))
                }
            }
            val reqBody = if (upper == "GET" || upper == "HEAD") null else body.toRequestBody("application/json".toMediaTypeOrNull())
            builder.method(upper, reqBody)
            httpClient.newCall(builder.build()).execute().use { resp ->
                JSONObject().apply {
                    put("ok", resp.isSuccessful)
                    put("status", resp.code)
                    put("body", resp.body?.string() ?: "")
                }.toString()
            }
        } catch (e: Exception) {
            JSONObject().apply {
                put("ok", false)
                put("status", 0)
                put("error", e.localizedMessage ?: "Network error")
            }.toString()
        }
    }

    // --- Sandboxed Files ---

    @JavascriptInterface
    fun writeFile(relativePath: String, content: String): Boolean {
        if (!checkPermission(PluginPermission.FILES, "writeFile")) return false
        return try {
            val target = PluginSandbox.resolveSafeFile(context, plugin.id, relativePath) ?: return false
            target.parentFile?.mkdirs()
            target.writeText(content, Charsets.UTF_8)
            true
        } catch (_: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun readFile(relativePath: String): String {
        if (!checkPermission(PluginPermission.FILES, "readFile")) return ""
        return try {
            val target = PluginSandbox.resolveSafeFile(context, plugin.id, relativePath) ?: return ""
            if (target.exists() && target.isFile) target.readText(Charsets.UTF_8) else ""
        } catch (_: Exception) {
            ""
        }
    }

    @JavascriptInterface
    fun deleteFile(relativePath: String): Boolean {
        if (!checkPermission(PluginPermission.FILES, "deleteFile")) return false
        return try {
            val target = PluginSandbox.resolveSafeFile(context, plugin.id, relativePath) ?: return false
            target.delete()
        } catch (_: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun listFilesJson(): String {
        if (!checkPermission(PluginPermission.FILES, "listFilesJson")) return "[]"
        return try {
            val root = PluginSandbox.getSandboxDir(context, plugin.id)
            val rootPath = root.canonicalPath
            val arr = JSONArray()
            root.walkTopDown().filter { it.isFile }.forEach { f ->
                val rel = f.canonicalPath.removePrefix(rootPath).trimStart(File.separatorChar)
                arr.put(rel)
            }
            arr.toString()
        } catch (_: Exception) {
            "[]"
        }
    }

    // --- Device Info & OS ---

    @JavascriptInterface
    fun getDeviceJson(): String {
        if (!checkPermission(PluginPermission.DEVICE, "getDeviceJson")) return "{}"
        return JSONObject().apply {
            put("model", getDeviceModel())
            put("manufacturer", Build.MANUFACTURER ?: "")
            put("android", getAndroidVersion())
            put("sdk", Build.VERSION.SDK_INT)
            put("appVersion", getAppVersion())
            put("battery", getBatteryLevel())
        }.toString()
    }

    @JavascriptInterface
    fun getDeviceModel(): String = Build.MODEL ?: "Unknown"

    @JavascriptInterface
    fun getAndroidVersion(): String = Build.VERSION.RELEASE ?: "Unknown"

    @JavascriptInterface
    fun getAppVersion(): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
    } catch (_: Exception) {
        "1.0"
    }

    @JavascriptInterface
    fun getBatteryLevel(): Int {
        if (!checkPermission(PluginPermission.DEVICE, "getBatteryLevel")) return -1
        return try {
            val batteryStatus = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level != -1 && scale > 0) (level * 100 / scale.toFloat()).toInt() else -1
        } catch (_: Exception) {
            -1
        }
    }

    @JavascriptInterface
    fun shareText(text: String) {
        if (!checkPermission(PluginPermission.UI, "shareText")) return
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(intent, PrimeLocaleManager.getString(context, R.string.plugin_share_chooser))
                    .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            )
        } catch (_: Exception) {}
    }

    // --- Sandboxed Shell ---

    @JavascriptInterface
    fun executeCommand(command: String): String {
        if (!checkPermission(PluginPermission.SHELL, "executeCommand")) {
            return "Разрешение 'shell' не предоставлено"
        }
        return try {
            val sandboxDir = PluginSandbox.getSandboxDir(context, plugin.id)
            val pb = ProcessBuilder("/system/bin/sh", "-c", command)
                .directory(sandboxDir)
                .redirectErrorStream(true)
            val process = pb.start()
            val finished = process.waitFor(8, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return "Превышен таймаут выполнения команды (8 сек)"
            }
            process.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            PrimeLocaleManager.getString(context, R.string.plugin_cmd_error_format, e.localizedMessage ?: "")
        }
    }

    companion object {
        fun injectPrimeThemeCss(context: Context, html: String): String {
            val isDark = SettingsSupport.isDarkThemeActive(context)
            val accent = ColorAccentManager.getCurrentAccentColor(context)
            val accentHex = String.format(Locale.US, "#%06X", 0xFFFFFF and accent)
            val baseHex = if (isDark) "#0F172A" else "#F8FAFC"
            val surfaceHex = if (isDark) "#1E293B" else "#FFFFFF"
            val textHex = if (isDark) "#E2E8F0" else "#0F172A"
            val textSecHex = if (isDark) "#94A3B8" else "#64748B"
            val dividerHex = if (isDark) "#334155" else "#E2E8F0"
            val cssVarBlock = """
                <style>
                  :root {
                    --prime-accent: $accentHex;
                    --prime-base: $baseHex;
                    --prime-surface: $surfaceHex;
                    --prime-text: $textHex;
                    --prime-text-secondary: $textSecHex;
                    --prime-divider: $dividerHex;
                    --prime-is-dark: ${if (isDark) "1" else "0"};
                  }
                </style>
            """.trimIndent()
            return if (html.contains("</head>", ignoreCase = true)) {
                html.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$cssVarBlock\n</head>")
            } else {
                "$cssVarBlock\n$html"
            }
        }
    }
}

class AndroidPluginBridge(context: Context, pluginName: String) : PrimePluginBridge(
    context = context,
    plugin = PluginItem(name = pluginName)
)
