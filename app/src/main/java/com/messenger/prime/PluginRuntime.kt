package com.messenger.prime

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

data class PluginCommandInfo(
    val command: String,
    val pluginId: String,
    val pluginTitle: String,
    val description: String,
    val engineLabel: String
)

data class PluginBannerSpec(
    val pluginId: String,
    val pluginTitle: String,
    val title: String,
    val content: String,
    val position: String = "bottom"
)

object PluginRuntime {

    private val runtimeExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val recentPluginSentSignatures = ConcurrentHashMap<String, Long>()
    private val activeBanners = ConcurrentHashMap<String, PluginBannerSpec>()

    @Volatile
    private var appStartedDispatched = false

    private const val TAG_BANNER_TOP = "prime_plugin_banner_host_top"
    private const val TAG_BANNER_BOTTOM = "prime_plugin_banner_host_bottom"

    fun markPluginSentMessage(addressOrName: String, text: String) {
        val now = System.currentTimeMillis()
        recentPluginSentSignatures["${addressOrName.lowercase(Locale.US)}::${text.trim()}"] = now
        val it = recentPluginSentSignatures.entries.iterator()
        while (it.hasNext()) {
            if (now - it.next().value > 15_000L) it.remove()
        }
    }

    private fun wasRecentlySentByPlugin(addressOrName: String, text: String): Boolean {
        val ts = recentPluginSentSignatures["${addressOrName.lowercase(Locale.US)}::${text.trim()}"] ?: return false
        return System.currentTimeMillis() - ts < 10_000L
    }

    @JvmStatic
    fun onAppStart(context: Context) {
        if (appStartedDispatched) return
        appStartedDispatched = true
        dispatchHook(context.applicationContext, PluginHook.ON_LOAD, PluginEventContext(hook = PluginHook.ON_LOAD))
    }

    @JvmStatic
    fun dispatchAppForeground(context: Context) {
        val screenName = PrimeApplication.getCurrentActivity()?.javaClass?.simpleName ?: ""
        dispatchHook(
            context.applicationContext,
            PluginHook.ON_APP_FOREGROUND,
            PluginEventContext(
                hook = PluginHook.ON_APP_FOREGROUND,
                args = screenName,
                screen = screenName
            )
        )
    }

    @JvmStatic
    fun dispatchScreenOpen(activity: Activity, screenName: String) {
        if (screenName.isBlank()) return
        dispatchHook(
            activity,
            PluginHook.ON_SCREEN_OPEN,
            PluginEventContext(
                hook = PluginHook.ON_SCREEN_OPEN,
                args = screenName,
                screen = screenName
            )
        )
    }

    @JvmStatic
    fun dispatchMediaPlay(context: Context, title: String, artist: String, path: String) {
        val extra = JSONObject().apply {
            put("title", title)
            put("artist", artist)
            put("path", path)
        }.toString()
        dispatchHook(
            context.applicationContext,
            PluginHook.ON_MEDIA_PLAY,
            PluginEventContext(
                hook = PluginHook.ON_MEDIA_PLAY,
                args = "$artist - $title".trim(' ', '-'),
                extraJson = extra
            )
        )
    }

    @JvmStatic
    fun dispatchThemeChanged(context: Context, themeName: String, accentHex: String) {
        val extra = JSONObject().apply {
            put("themeName", themeName)
            put("accentHex", accentHex)
        }.toString()
        dispatchHook(
            context.applicationContext,
            PluginHook.ON_THEME_CHANGED,
            PluginEventContext(
                hook = PluginHook.ON_THEME_CHANGED,
                args = "$themeName $accentHex".trim(),
                extraJson = extra
            )
        )
    }

    @JvmStatic
    fun dispatchSearch(context: Context, query: String, screenName: String) {
        val q = query.trim()
        if (q.isBlank()) return
        dispatchHook(
            context,
            PluginHook.ON_SEARCH,
            PluginEventContext(
                hook = PluginHook.ON_SEARCH,
                args = q,
                screen = screenName
            )
        )
    }

    @JvmStatic
    fun dispatchFileOpen(context: Context, fileName: String, filePath: String, mimeType: String) {
        val extra = JSONObject().apply {
            put("fileName", fileName)
            put("filePath", filePath)
            put("mimeType", mimeType)
        }.toString()
        dispatchHook(
            context,
            PluginHook.ON_FILE_OPEN,
            PluginEventContext(
                hook = PluginHook.ON_FILE_OPEN,
                args = fileName.ifBlank { filePath },
                extraJson = extra
            )
        )
    }

    private fun dispatchHook(context: Context, hookName: String, event: PluginEventContext) {
        val targetCtx = context
        runtimeExecutor.execute {
            if (!PluginManager.hasEnabledHook(targetCtx, hookName)) return@execute
            val hooks = PluginManager.getAllPlugins(targetCtx).filter {
                it.isEnabled && it.hooks.contains(hookName)
            }
            for (plugin in hooks) {
                try {
                    PluginExecutor.executeDetailed(targetCtx, plugin, event)
                } catch (_: Exception) {}
            }
        }
    }

    @JvmStatic
    fun getAvailableCommands(context: Context): List<PluginCommandInfo> {
        val enabled = PluginManager.getAllPlugins(context).filter { it.isEnabled }
        val result = mutableListOf<PluginCommandInfo>()
        for (p in enabled) {
            for (cmd in p.commands) {
                result.add(
                    PluginCommandInfo(
                        command = cmd,
                        pluginId = p.id,
                        pluginTitle = p.effectiveTitle(),
                        description = p.description.ifBlank { p.engineDisplayLabel() },
                        engineLabel = p.shortBadgeLabel()
                    )
                )
            }
        }
        return result.sortedBy { it.command }
    }

    @JvmStatic
    fun hasMatchingCommand(context: Context, messageText: String): Boolean {
        val trimmed = messageText.trim()
        if (!trimmed.startsWith("/")) return false
        if (!PluginManager.hasAnyEnabledCommands(context)) return false
        val token = trimmed.substringBefore(' ').lowercase(Locale.US)
        return PluginManager.getAllPlugins(context).any { p ->
            p.isEnabled && p.commands.any { it.equals(token, ignoreCase = true) }
        }
    }

    @JvmStatic
    @JvmOverloads
    fun dispatchCommandAsync(
        context: Context,
        fullText: String,
        chatAddress: String = "",
        chatName: String = "",
        callback: (PluginExecutionResult?) -> Unit
    ) {
        val trimmed = fullText.trim()
        if (!trimmed.startsWith("/")) {
            mainHandler.post { callback(null) }
            return
        }
        val cmdToken = trimmed.substringBefore(' ').lowercase(Locale.US)
        val cmdArgs = trimmed.substringAfter(' ', "").trim()
        val screenName = (context as? Activity)?.javaClass?.simpleName ?: ""

        val uiCtx = context
        runtimeExecutor.execute {
            val plugin = PluginManager.getAllPlugins(uiCtx).firstOrNull { p ->
                p.isEnabled && p.commands.any { it.equals(cmdToken, ignoreCase = true) }
            }
            if (plugin == null) {
                mainHandler.post { callback(null) }
                return@execute
            }

            val event = PluginEventContext(
                hook = PluginHook.ON_COMMAND,
                args = cmdArgs,
                command = cmdToken,
                chatAddress = chatAddress,
                chatName = chatName,
                screen = screenName
            )
            val res = PluginExecutor.executeDetailed(uiCtx, plugin, event)
            mainHandler.post { callback(res) }
        }
    }

    @JvmStatic
    fun hasOutgoingMessageHooks(context: Context): Boolean {
        return PluginManager.getAllPlugins(context).any {
            it.isEnabled && it.hooks.contains(PluginHook.ON_OUTGOING_MESSAGE)
        }
    }

    @JvmStatic
    fun processOutgoingMessageAsync(
        context: Context,
        originalText: String,
        chatAddress: String,
        chatName: String,
        callback: (finalText: String?, cancelled: Boolean) -> Unit
    ) {
        val hooks = PluginManager.getAllPlugins(context).filter {
            it.isEnabled && it.hooks.contains(PluginHook.ON_OUTGOING_MESSAGE)
        }
        if (hooks.isEmpty()) {
            callback(originalText, false)
            return
        }

        val uiCtx = context
        val screenName = (context as? Activity)?.javaClass?.simpleName ?: ""
        runtimeExecutor.execute {
            var currentText = originalText
            var cancelled = false
            for (plugin in hooks) {
                val res = PluginExecutor.executeDetailed(
                    uiCtx,
                    plugin,
                    PluginEventContext(
                        hook = PluginHook.ON_OUTGOING_MESSAGE,
                        args = currentText,
                        chatAddress = chatAddress,
                        chatName = chatName,
                        messageText = currentText,
                        screen = screenName
                    )
                )
                if (res.cancelAction) {
                    cancelled = true
                    break
                }
                val modified = res.modifiedText
                if (!modified.isNullOrBlank()) {
                    currentText = modified
                }
            }
            val finalResult = currentText
            val finalCancel = cancelled
            mainHandler.post { callback(finalResult, finalCancel) }
        }
    }

    @JvmStatic
    fun dispatchIncomingMessage(
        context: Context,
        sender: String,
        chatAddress: String,
        messageText: String,
        messageId: String?
    ) {
        if (messageText.isBlank()) return
        if (wasRecentlySentByPlugin(chatAddress, messageText) || wasRecentlySentByPlugin(sender, messageText)) {
            return
        }
        dispatchHook(
            context.applicationContext,
            PluginHook.ON_MESSAGE,
            PluginEventContext(
                hook = PluginHook.ON_MESSAGE,
                args = messageText,
                chatAddress = chatAddress,
                chatName = sender,
                sender = sender,
                messageText = messageText,
                messageId = messageId ?: ""
            )
        )
    }

    @JvmStatic
    fun dispatchChatOpen(context: Context, chatAddress: String, chatName: String) {
        val screenName = (context as? Activity)?.javaClass?.simpleName ?: "ChatPersonActivity"
        dispatchHook(
            context,
            PluginHook.ON_CHAT_OPEN,
            PluginEventContext(
                hook = PluginHook.ON_CHAT_OPEN,
                chatAddress = chatAddress,
                chatName = chatName,
                screen = screenName
            )
        )
    }

    @JvmStatic
    fun dispatchPeerConnected(context: Context, address: String, name: String) {
        dispatchHook(
            context.applicationContext,
            PluginHook.ON_PEER_CONNECTED,
            PluginEventContext(
                hook = PluginHook.ON_PEER_CONNECTED,
                chatAddress = address,
                chatName = name
            )
        )
    }

    // --- Global Persistent Cross-Screen Overlays ---

    fun setPluginBanner(
        pluginId: String,
        pluginTitle: String,
        title: String,
        content: String,
        position: String = "bottom"
    ) {
        val cleanPos = if (position.trim().equals("top", ignoreCase = true)) "top" else "bottom"
        activeBanners[pluginId] = PluginBannerSpec(
            pluginId = pluginId,
            pluginTitle = pluginTitle,
            title = title.ifBlank { pluginTitle },
            content = content,
            position = cleanPos
        )
        mainHandler.post {
            PrimeApplication.getCurrentActivity()?.let { syncOverlaysForActivity(it) }
        }
    }

    fun clearPluginBanner(pluginId: String) {
        activeBanners.remove(pluginId)
        mainHandler.post {
            PrimeApplication.getCurrentActivity()?.let { syncOverlaysForActivity(it) }
        }
    }

    @JvmStatic
    fun syncOverlaysForActivity(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content) ?: return

        val hasAttachedBefore = contentRoot.getTag(R.id.tag_plugin_banner_attached) == true
        if (activeBanners.isEmpty()) {
            if (hasAttachedBefore) detachOverlaysFromActivity(activity)
            return
        }

        if (hasAttachedBefore) detachOverlaysFromActivity(activity)

        val enabledIds = PluginManager.getAllPlugins(activity)
            .filter { it.isEnabled }
            .map { it.id }
            .toSet()

        val validBanners = activeBanners.values.filter { it.pluginId in enabledIds }
        if (validBanners.isEmpty()) return

        val topBanners = validBanners.filter { it.position == "top" }
        val bottomBanners = validBanners.filter { it.position != "top" }

        val insets = ViewCompat.getRootWindowInsets(contentRoot)
            ?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        val topInset = insets?.top ?: 0
        val bottomInset = insets?.bottom ?: 0
        val density = activity.resources.displayMetrics.density

        if (topBanners.isNotEmpty()) {
            val host = createBannerHostContainer(activity, TAG_BANNER_TOP, Gravity.TOP, topInset, bottomInset, density)
            topBanners.forEach { spec ->
                host.addView(createBannerCardView(activity, spec, density))
            }
            contentRoot.addView(host)
        }

        if (bottomBanners.isNotEmpty()) {
            val host = createBannerHostContainer(activity, TAG_BANNER_BOTTOM, Gravity.BOTTOM, topInset, bottomInset, density)
            bottomBanners.forEach { spec ->
                host.addView(createBannerCardView(activity, spec, density))
            }
            contentRoot.addView(host)
        }
        contentRoot.setTag(R.id.tag_plugin_banner_attached, true)
    }

    @JvmStatic
    fun detachOverlaysFromActivity(activity: Activity) {
        val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (contentRoot.getTag(R.id.tag_plugin_banner_attached) != true) return
        listOf(TAG_BANNER_TOP, TAG_BANNER_BOTTOM).forEach { tag ->
            val existing = contentRoot.findViewWithTag<View>(tag)
            if (existing != null) {
                destroyWebViewsRecursively(existing)
                contentRoot.removeView(existing)
            }
        }
        contentRoot.setTag(R.id.tag_plugin_banner_attached, false)
    }

    private fun destroyWebViewsRecursively(view: View) {
        if (view is WebView) {
            try {
                view.stopLoading()
                view.destroy()
            } catch (_: Exception) {}
            return
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                destroyWebViewsRecursively(view.getChildAt(i))
            }
        }
    }

    private fun createBannerHostContainer(
        activity: Activity,
        tag: String,
        gravity: Int,
        topInset: Int,
        bottomInset: Int,
        density: Float
    ): LinearLayout {
        val pad12 = (12 * density).toInt()
        val pad8 = (8 * density).toInt()
        return LinearLayout(activity).apply {
            this.tag = tag
            orientation = LinearLayout.VERTICAL
            elevation = 12f * density
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                gravity
            ).apply {
                leftMargin = pad12
                rightMargin = pad12
                topMargin = if (gravity == Gravity.TOP) topInset + pad8 else 0
                bottomMargin = if (gravity == Gravity.BOTTOM) bottomInset + (72 * density).toInt() else 0
            }
        }
    }

    private fun createBannerCardView(
        activity: Activity,
        spec: PluginBannerSpec,
        density: Float
    ): View {
        val pad4 = (4 * density).toInt()
        val pad8 = (8 * density).toInt()
        val pad12 = (12 * density).toInt()
        val surfaceBg = ContextCompat.getColor(activity, R.color.prime_surface)
        val dividerColor = ContextCompat.getColor(activity, R.color.prime_divider)
        val textPrimary = ContextCompat.getColor(activity, R.color.prime_text_primary)
        val textSecondary = ContextCompat.getColor(activity, R.color.prime_text_secondary)
        val accentColor = ColorAccentManager.getCurrentAccentColor(activity)

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad12, pad8, pad8, pad8)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 18f * density
                setColor(surfaceBg)
                setStroke((1 * density).toInt(), dividerColor)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = pad8
            }
        }

        val headerRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val dot = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams((8 * density).toInt(), (8 * density).toInt()).apply {
                marginEnd = pad8
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(accentColor)
            }
        }
        headerRow.addView(dot)

        val tvTitle = TextView(activity).apply {
            text = spec.title
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(textPrimary)
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        headerRow.addView(tvTitle)

        val btnClose = ImageButton(activity).apply {
            setImageResource(R.drawable.ic_close)
            imageTintList = ColorStateList.valueOf(textSecondary)
            background = null
            contentDescription = activity.getString(R.string.settings_close)
            val touchSize = (36 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(touchSize, touchSize)
            setPadding(pad8, pad8, pad8, pad8)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setOnClickListener { clearPluginBanner(spec.pluginId) }
        }
        headerRow.addView(btnClose)
        card.addView(headerRow)

        val trimmedContent = spec.content.trim()
        val isHtml = trimmedContent.startsWith("<") &&
            (trimmedContent.contains("</") || trimmedContent.contains("/>"))
        if (isHtml) {
            val pluginObj = PluginManager.getAllPlugins(activity).find { it.id == spec.pluginId }
            val bridge = if (pluginObj != null) {
                PrimePluginBridge(activity, pluginObj, PluginEventContext(hook = "banner", screen = activity.javaClass.simpleName))
            } else null

            val webView = WebView(activity).apply {
                setBackgroundColor(Color.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                @Suppress("DEPRECATION")
                settings.allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                settings.allowUniversalAccessFromFileURLs = false
                if (bridge != null) {
                    addJavascriptInterface(bridge, "Prime")
                    addJavascriptInterface(bridge, "Android")
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    (110 * density).toInt()
                ).apply {
                    topMargin = pad4
                }
                val themed = PrimePluginBridge.injectPrimeThemeCss(activity, trimmedContent)
                loadDataWithBaseURL("file:///android_asset/", themed, "text/html", "UTF-8", null)
            }
            card.addView(webView)
        } else {
            val tvBody = TextView(activity).apply {
                text = trimmedContent
                textSize = 13f
                setTextColor(textSecondary)
                setPadding(0, pad4, pad4, pad4)
            }
            card.addView(tvBody)
        }

        return card
    }

    // --- Global Command & Plugin Palette ---

    @JvmStatic
    @JvmOverloads
    fun showGlobalCommandPalette(
        activity: Activity,
        chatAddress: String = "",
        chatName: String = "",
        onResult: ((PluginExecutionResult) -> Unit)? = null
    ) {
        if (activity.isFinishing || activity.isDestroyed) return

        val enabledPlugins = PluginManager.getAllPlugins(activity).filter { it.isEnabled }
        if (enabledPlugins.isEmpty()) {
            PrimeBlurDialog.show(
                activity = activity,
                title = activity.getString(R.string.settings_plugins_palette_title),
                message = activity.getString(R.string.plugin_ai_no_active),
                positiveText = activity.getString(R.string.settings_plugins_title),
                negativeText = activity.getString(R.string.settings_close),
                iconRes = R.drawable.ic_extension,
                onPositive = {
                    activity.startActivity(Intent(activity, SettingsPluginsActivity::class.java))
                }
            )
            return
        }

        val density = activity.resources.displayMetrics.density
        val pad4 = (4 * density).toInt()
        val pad8 = (8 * density).toInt()
        val pad12 = (12 * density).toInt()
        val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
        val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
        val textPrimary = ContextCompat.getColor(activity, R.color.prime_text_primary)
        val textSecondary = ContextCompat.getColor(activity, R.color.prime_text_secondary)
        val searchBg = ContextCompat.getColor(activity, R.color.prime_search_bg)
        val dividerColor = ContextCompat.getColor(activity, R.color.prime_divider)
        val mediumFont = Typeface.create("sans-serif-medium", Typeface.NORMAL)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, pad4, 0, pad4)
        }

        val etInput = PrimeBlurDialog.createStyledInput(
            context = activity,
            hint = activity.getString(R.string.settings_plugins_inspector_args_hint)
        )
        root.addView(etInput)

        val scroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (300 * density).toInt()
            ).apply {
                topMargin = pad12
            }
        }
        val listContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(listContainer)
        root.addView(scroll)

        data class PaletteEntry(
            val title: String,
            val subtitle: String,
            val badge: String,
            val plugin: PluginItem,
            val command: String? = null
        )

        val allEntries = buildList {
            for (p in enabledPlugins) {
                if (p.commands.isNotEmpty()) {
                    for (cmd in p.commands) {
                        add(
                            PaletteEntry(
                                title = cmd,
                                subtitle = "${p.effectiveTitle()} · ${p.description.ifBlank { p.engineDisplayLabel() }}",
                                badge = p.shortBadgeLabel(),
                                plugin = p,
                                command = cmd
                            )
                        )
                    }
                }
                add(
                    PaletteEntry(
                        title = p.effectiveTitle(),
                        subtitle = p.description.ifBlank { p.engineDisplayLabel() },
                        badge = p.shortBadgeLabel(),
                        plugin = p,
                        command = null
                    )
                )
            }
        }

        var dialogRef: androidx.appcompat.app.AlertDialog? = null

        fun renderList(filterText: String) {
            listContainer.removeAllViews()
            val q = filterText.trim().lowercase(Locale.US)
            val filtered = if (q.isEmpty() || !q.startsWith("/")) {
                allEntries
            } else {
                val cmdFilter = q.substringBefore(' ')
                allEntries.filter {
                    it.title.lowercase(Locale.US).contains(cmdFilter) ||
                        it.subtitle.lowercase(Locale.US).contains(cmdFilter)
                }
            }

            filtered.forEach { entry ->
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = (48 * density).toInt()
                    setPadding(pad12, pad8, pad12, pad8)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 14f * density
                        setColor(searchBg)
                        setStroke((1 * density).toInt(), dividerColor)
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = pad8
                    }
                }

                val tvBadge = TextView(activity).apply {
                    text = entry.badge
                    textSize = 10f
                    typeface = mediumFont
                    setTextColor(onAccent)
                    setPadding(pad8, pad4, pad8, pad4)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 8f * density
                        setColor(accentColor)
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = pad12
                    }
                }
                row.addView(tvBadge)

                val textCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val tvTitle = TextView(activity).apply {
                    text = entry.title
                    textSize = 14f
                    typeface = mediumFont
                    setTextColor(textPrimary)
                    maxLines = 1
                }
                val tvSub = TextView(activity).apply {
                    text = entry.subtitle
                    textSize = 12f
                    setTextColor(textSecondary)
                    maxLines = 1
                }
                textCol.addView(tvTitle)
                textCol.addView(tvSub)
                row.addView(textCol)

                row.setOnClickListener {
                    val rawInput = etInput.text.toString().trim()
                    val argsText = if (entry.command != null && rawInput.startsWith(entry.command, ignoreCase = true)) {
                        rawInput.substringAfter(' ', "").trim()
                    } else {
                        rawInput
                    }
                    try { dialogRef?.dismiss() } catch (_: Exception) {}

                    val event = PluginEventContext(
                        hook = if (entry.command != null) PluginHook.ON_COMMAND else "manual",
                        args = argsText,
                        command = entry.command ?: "",
                        chatAddress = chatAddress,
                        chatName = chatName,
                        screen = activity.javaClass.simpleName
                    )
                    PluginExecutor.executeDetailedAsync(activity, entry.plugin, event) { res ->
                        if (onResult != null) {
                            onResult(res)
                        } else if (!activity.isFinishing && !activity.isDestroyed) {
                            val txt = if (res.success) res.output else res.error
                            if (txt.isNotBlank()) {
                                PrimeNotification.show(activity, txt.take(140))
                            }
                        }
                    }
                }

                listContainer.addView(row)
            }
        }

        renderList("")
        etInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderList(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        dialogRef = PrimeBlurDialog.show(
            activity = activity,
            title = activity.getString(R.string.settings_plugins_palette_title),
            message = null,
            positiveText = activity.getString(R.string.settings_plugins_title),
            negativeText = activity.getString(R.string.settings_close),
            iconRes = R.drawable.ic_extension,
            customView = root,
            onPositive = {
                activity.startActivity(Intent(activity, SettingsPluginsActivity::class.java))
            }
        )
    }

    // --- External File-Open / Share Intent Importer ---

    @JvmStatic
    fun handleIncomingPluginIntent(activity: Activity, intent: Intent?): Boolean {
        if (intent == null) return false
        val action = intent.action ?: return false

        if (action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return false
            val displayName = resolveDisplayName(activity, uri)
            val isPlugin = PluginManager.isPluginFileName(displayName) ||
                activity is SettingsPluginsActivity
            if (!isPlugin) return false

            intent.data = null
            confirmAndImportUri(activity, uri, displayName)
            return true
        }

        if (action == Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            if (streamUri != null) {
                val displayName = resolveDisplayName(activity, streamUri)
                if (PluginManager.isPluginFileName(displayName) || activity is SettingsPluginsActivity) {
                    intent.removeExtra(Intent.EXTRA_STREAM)
                    confirmAndImportUri(activity, streamUri, displayName)
                    return true
                }
            }

            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
            if (sharedText.isNotBlank() && activity is SettingsPluginsActivity) {
                intent.removeExtra(Intent.EXTRA_TEXT)
                val (detectedType, detectedExt) = PluginManager.detectTypeFromContent(sharedText)
                val parsed = PluginManifestParser.parseFromCode("shared.$detectedExt", detectedType, sharedText)
                val title = parsed.displayName.ifBlank { "shared.$detectedExt" }
                PrimeBlurDialog.show(
                    activity = activity,
                    title = activity.getString(R.string.settings_plugins_add_dialog_title),
                    message = "$title ($detectedType)",
                    positiveText = activity.getString(R.string.settings_plugins_install_btn),
                    negativeText = activity.getString(R.string.action_cancel),
                    iconRes = R.drawable.ic_extension,
                    onPositive = {
                        val imported = PluginManager.importPluginFromText(activity, sharedText, "$title.$detectedExt", detectedType)
                        if (imported != null) {
                            PrimeNotification.show(
                                activity,
                                activity.getString(R.string.settings_plugins_imported_format, imported.effectiveTitle())
                            )
                        } else {
                            PrimeNotification.show(activity, activity.getString(R.string.settings_plugins_import_error))
                        }
                    }
                )
                return true
            }
        }

        return false
    }

    private fun confirmAndImportUri(activity: Activity, uri: Uri, displayName: String?) {
        val label = displayName?.ifBlank { uri.lastPathSegment } ?: uri.lastPathSegment ?: "plugin"
        PrimeBlurDialog.show(
            activity = activity,
            title = activity.getString(R.string.settings_plugins_add_dialog_title),
            message = label,
            positiveText = activity.getString(R.string.settings_plugins_install_btn),
            negativeText = activity.getString(R.string.action_cancel),
            iconRes = R.drawable.ic_extension,
            onPositive = {
                val imported = PluginManager.importPluginFile(activity, uri, displayName)
                if (imported != null) {
                    PrimeNotification.show(
                        activity,
                        activity.getString(R.string.settings_plugins_imported_format, imported.effectiveTitle())
                    )
                } else {
                    PrimeNotification.show(activity, activity.getString(R.string.settings_plugins_import_error))
                }
            }
        )
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        } catch (_: Exception) {}
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
