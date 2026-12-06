package com.messenger.prime

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.gson.JsonParser
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream

object PluginPermission {
    const val UI = "ui"
    const val NETWORK = "network"
    const val CHATS_READ = "chats_read"
    const val CHATS_WRITE = "chats_write"
    const val FILES = "files"
    const val DEVICE = "device"
    const val SHELL = "shell"

    val ALL = listOf(UI, NETWORK, CHATS_READ, CHATS_WRITE, FILES, DEVICE, SHELL)

    fun defaultPermissions(): MutableSet<String> = mutableSetOf(
        UI, NETWORK, CHATS_READ, CHATS_WRITE, FILES, DEVICE
    )

    fun normalize(raw: String): String? = when (raw.trim().lowercase(Locale.US)) {
        "ui", "dialogs", "theme", "navigation" -> UI
        "net", "network", "http", "internet" -> NETWORK
        "chats", "chats_read", "read_chats", "messages_read" -> CHATS_READ
        "chats_write", "write_chats", "send", "send_messages" -> CHATS_WRITE
        "file", "files", "storage", "io" -> FILES
        "device", "system", "hardware" -> DEVICE
        "shell", "exec", "sh", "cmd" -> SHELL
        else -> null
    }
}

object PluginHook {
    const val ON_LOAD = "onLoad"
    const val ON_APP_FOREGROUND = "onAppForeground"
    const val ON_SCREEN_OPEN = "onScreenOpen"
    const val ON_COMMAND = "onCommand"
    const val ON_MESSAGE = "onMessage"
    const val ON_OUTGOING_MESSAGE = "onOutgoingMessage"
    const val ON_CHAT_OPEN = "onChatOpen"
    const val ON_PEER_CONNECTED = "onPeerConnected"
    const val ON_MEDIA_PLAY = "onMediaPlay"
    const val ON_THEME_CHANGED = "onThemeChanged"
    const val ON_SEARCH = "onSearch"
    const val ON_FILE_OPEN = "onFileOpen"

    fun normalize(raw: String): String? = when (raw.trim().lowercase(Locale.US)) {
        "onload", "load", "start", "onstart" -> ON_LOAD
        "onappforeground", "appforeground", "foreground", "onresume" -> ON_APP_FOREGROUND
        "onscreenopen", "screenopen", "screen", "onactivity" -> ON_SCREEN_OPEN
        "oncommand", "command", "cmd" -> ON_COMMAND
        "onmessage", "message", "incoming", "onmessagereceived" -> ON_MESSAGE
        "onoutgoingmessage", "outgoing", "beforesend", "onmessagesend" -> ON_OUTGOING_MESSAGE
        "onchatopen", "chatopen", "openchat" -> ON_CHAT_OPEN
        "onpeerconnected", "peerconnected", "bluetoothconnected" -> ON_PEER_CONNECTED
        "onmediaplay", "mediaplay", "music", "ontrack" -> ON_MEDIA_PLAY
        "onthemechanged", "themechanged", "theme", "accent" -> ON_THEME_CHANGED
        "onsearch", "search" -> ON_SEARCH
        "onfileopen", "fileopen" -> ON_FILE_OPEN
        else -> null
    }
}

data class PluginItem(
    val id: String = UUID.randomUUID().toString(),
    var name: String,
    var fileType: String = "JS",
    var filePath: String = "",
    var codeContent: String = "",
    var isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    var displayName: String = "",
    var version: String = "1.0",
    var author: String = "",
    var description: String = "",
    var commands: MutableList<String> = mutableListOf(),
    var hooks: MutableList<String> = mutableListOf(),
    var permissions: MutableSet<String> = PluginPermission.defaultPermissions(),
    var entryClass: String = "",
    var bundleDir: String = "",
    var lastRunAt: Long = 0L,
    var lastDurationMs: Long = 0L,
    var lastOutput: String = "",
    var lastError: String = ""
) {
    fun effectiveTitle(): String = displayName.ifBlank { name }

    fun isBinaryRuntime(): Boolean {
        val t = fileType.uppercase(Locale.US)
        return t == "DEX" || t == "JAR" || t == "APK"
    }

    fun shortBadgeLabel(): String = when (fileType.uppercase(Locale.US)) {
        "JS", "JAVASCRIPT" -> "JS"
        "LUA" -> "LUA"
        "PYTHON", "PY" -> "PY"
        "JAVA", "BEANSHELL", "BSH" -> "JAVA"
        "KOTLIN", "KT" -> "KT"
        "DEX" -> "DEX"
        "JAR" -> "JAR"
        "APK" -> "APK"
        "HTML", "HTM" -> "HTML"
        "SHELL", "SH", "BASH" -> "SH"
        "JSON" -> "JSON"
        else -> fileType.take(4).uppercase(Locale.US)
    }

    fun engineDisplayLabel(): String = when (fileType.uppercase(Locale.US)) {
        "JS", "JAVASCRIPT" -> "JavaScript V8"
        "LUA" -> "Lua 5.2 VM"
        "PYTHON", "PY" -> "Python"
        "JAVA", "BEANSHELL", "BSH" -> "Java / BeanShell"
        "KOTLIN", "KT" -> "Kotlin (source)"
        "DEX" -> "Android DEX"
        "JAR" -> "Android JAR"
        "APK" -> "Android APK"
        "HTML", "HTM" -> "HTML5 Mini-App"
        "SHELL", "SH", "BASH" -> "Shell"
        "JSON" -> "JSON Rules"
        else -> fileType
    }
}

object PluginManifestParser {

    fun parseFromCode(fileName: String, fileType: String, code: String): ParsedManifest {
        val result = ParsedManifest()
        if (code.isBlank()) return result

        if (fileType.equals("JSON", ignoreCase = true)) {
            try {
                val elem = JsonParser.parseString(code)
                if (!elem.isJsonObject) return result
                val obj = elem.asJsonObject
                fun str(key: String): String =
                    obj.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()

                str("name").takeIf { it.isNotBlank() }?.let { result.displayName = it }
                str("version").takeIf { it.isNotBlank() }?.let { result.version = it }
                str("author").takeIf { it.isNotBlank() }?.let { result.author = it }
                str("description").takeIf { it.isNotBlank() }?.let { result.description = it }
                str("entryClass").takeIf { it.isNotBlank() }?.let { result.entryClass = it }

                val cmdsElem = obj.get("commands")
                if (cmdsElem != null) {
                    if (cmdsElem.isJsonArray) {
                        for (item in cmdsElem.asJsonArray) {
                            val cmd = if (item.isJsonObject) {
                                item.asJsonObject.get("name")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                            } else if (item.isJsonPrimitive) {
                                item.asString
                            } else ""
                            addNormalizedCommand(result.commands, cmd)
                        }
                    } else if (cmdsElem.isJsonObject) {
                        for (k in cmdsElem.asJsonObject.keySet()) {
                            addNormalizedCommand(result.commands, k)
                        }
                    }
                }
                obj.get("hooks")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { item ->
                    if (item.isJsonPrimitive) {
                        PluginHook.normalize(item.asString)?.let { h ->
                            if (!result.hooks.contains(h)) result.hooks.add(h)
                        }
                    }
                }
                val rulesArr = obj.get("rules")?.takeIf { it.isJsonArray }?.asJsonArray
                if (rulesArr != null && rulesArr.size() > 0 && !result.hooks.contains(PluginHook.ON_MESSAGE)) {
                    result.hooks.add(PluginHook.ON_MESSAGE)
                }
                obj.get("permissions")?.takeIf { it.isJsonArray }?.asJsonArray?.let { arr ->
                    val explicit = mutableSetOf<String>()
                    for (item in arr) {
                        if (item.isJsonPrimitive) {
                            PluginPermission.normalize(item.asString)?.let { explicit.add(it) }
                        }
                    }
                    result.permissions = explicit
                }
                return result
            } catch (_: Exception) {}
        }

        // Parse header annotations in first ~120 lines:
        // Supports // @tag value, # @tag value, -- @tag value, * @tag value, <!-- @tag value -->
        val tagRegex = Regex("""(?:^|\s)(?://|#|--|\*|<!--)?\s*@([a-zA-Z_]+)\s+([^\r\n*]+?)(?:\s*-->)?\s*$""")
        val lines = code.lineSequence().take(120)
        for (line in lines) {
            val match = tagRegex.find(line) ?: continue
            val tag = match.groupValues[1].lowercase(Locale.US)
            val value = match.groupValues[2].trim()
            if (value.isBlank()) continue

            when (tag) {
                "name", "title" -> result.displayName = value
                "version", "ver" -> result.version = value
                "author", "by" -> result.author = value
                "description", "desc" -> result.description = value
                "entry", "entryclass", "main" -> result.entryClass = value
                "command", "commands", "cmd" -> {
                    value.split(',', ' ').forEach { token ->
                        addNormalizedCommand(result.commands, token)
                    }
                }
                "hook", "hooks", "on" -> {
                    value.split(',', ' ').forEach { token ->
                        PluginHook.normalize(token)?.let { h ->
                            if (!result.hooks.contains(h)) result.hooks.add(h)
                        }
                    }
                }
                "permission", "permissions", "perm" -> {
                    val parsedPerms = result.permissions ?: mutableSetOf()
                    value.split(',', ' ').forEach { token ->
                        PluginPermission.normalize(token)?.let { parsedPerms.add(it) }
                    }
                    result.permissions = parsedPerms
                }
            }
        }

        // Auto-detect implicit hooks if functions exist in JS / Lua / Python / Java
        if (result.commands.isNotEmpty() && !result.hooks.contains(PluginHook.ON_COMMAND)) {
            result.hooks.add(PluginHook.ON_COMMAND)
        }
        val autoHookMarkers = mapOf(
            PluginHook.ON_LOAD to Regex("""\b(?:function\s+onLoad|def\s+on_load|def\s+onLoad|onLoad\s*\()"""),
            PluginHook.ON_APP_FOREGROUND to Regex("""\b(?:function\s+onAppForeground|def\s+on_app_foreground|def\s+onAppForeground|onAppForeground\s*\()"""),
            PluginHook.ON_SCREEN_OPEN to Regex("""\b(?:function\s+onScreenOpen|def\s+on_screen_open|def\s+onScreenOpen|onScreenOpen\s*\()"""),
            PluginHook.ON_COMMAND to Regex("""\b(?:function\s+onCommand|def\s+on_command|def\s+onCommand|onCommand\s*\()"""),
            PluginHook.ON_MESSAGE to Regex("""\b(?:function\s+onMessage|def\s+on_message|def\s+onMessage|onMessage\s*\()"""),
            PluginHook.ON_OUTGOING_MESSAGE to Regex("""\b(?:function\s+onOutgoingMessage|def\s+on_outgoing_message|def\s+onOutgoingMessage|onOutgoingMessage\s*\()"""),
            PluginHook.ON_CHAT_OPEN to Regex("""\b(?:function\s+onChatOpen|def\s+on_chat_open|def\s+onChatOpen|onChatOpen\s*\()"""),
            PluginHook.ON_PEER_CONNECTED to Regex("""\b(?:function\s+onPeerConnected|def\s+on_peer_connected|def\s+onPeerConnected|onPeerConnected\s*\()"""),
            PluginHook.ON_MEDIA_PLAY to Regex("""\b(?:function\s+onMediaPlay|def\s+on_media_play|def\s+onMediaPlay|onMediaPlay\s*\()"""),
            PluginHook.ON_THEME_CHANGED to Regex("""\b(?:function\s+onThemeChanged|def\s+on_theme_changed|def\s+onThemeChanged|onThemeChanged\s*\()"""),
            PluginHook.ON_SEARCH to Regex("""\b(?:function\s+onSearch|def\s+on_search|def\s+onSearch|onSearch\s*\()"""),
            PluginHook.ON_FILE_OPEN to Regex("""\b(?:function\s+onFileOpen|def\s+on_file_open|def\s+onFileOpen|onFileOpen\s*\()""")
        )
        for ((hook, rx) in autoHookMarkers) {
            if (rx.containsMatchIn(code) && !result.hooks.contains(hook)) {
                result.hooks.add(hook)
            }
        }

        if (result.displayName.isBlank()) {
            result.displayName = fileName.substringBeforeLast('.').ifBlank { fileName }
        }
        return result
    }

    fun applyManifestJson(manifestJson: String, target: ParsedManifest) {
        try {
            val elem = JsonParser.parseString(manifestJson)
            if (!elem.isJsonObject) return
            val obj = elem.asJsonObject
            fun str(key: String): String =
                obj.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()

            str("name").takeIf { it.isNotBlank() }?.let { target.displayName = it }
            str("version").takeIf { it.isNotBlank() }?.let { target.version = it }
            str("author").takeIf { it.isNotBlank() }?.let { target.author = it }
            str("description").takeIf { it.isNotBlank() }?.let { target.description = it }
            str("entryClass").takeIf { it.isNotBlank() }?.let { target.entryClass = it }
            str("entry").takeIf { it.isNotBlank() }?.let { target.entryFile = it }
            obj.get("commands")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { item ->
                if (item.isJsonPrimitive) addNormalizedCommand(target.commands, item.asString)
            }
            obj.get("hooks")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { item ->
                if (item.isJsonPrimitive) {
                    PluginHook.normalize(item.asString)?.let { h ->
                        if (!target.hooks.contains(h)) target.hooks.add(h)
                    }
                }
            }
            obj.get("permissions")?.takeIf { it.isJsonArray }?.asJsonArray?.let { arr ->
                val perms = mutableSetOf<String>()
                for (item in arr) {
                    if (item.isJsonPrimitive) {
                        PluginPermission.normalize(item.asString)?.let { perms.add(it) }
                    }
                }
                target.permissions = perms
            }
        } catch (_: Exception) {}
    }

    private fun addNormalizedCommand(target: MutableList<String>, raw: String) {
        val clean = raw.trim().lowercase(Locale.US)
        if (clean.isBlank()) return
        val cmd = if (clean.startsWith("/")) clean else "/$clean"
        if (cmd.length > 1 && !target.contains(cmd)) {
            target.add(cmd)
        }
    }

    data class ParsedManifest(
        var displayName: String = "",
        var version: String = "1.0",
        var author: String = "",
        var description: String = "",
        var entryClass: String = "",
        var entryFile: String = "",
        val commands: MutableList<String> = mutableListOf(),
        val hooks: MutableList<String> = mutableListOf(),
        var permissions: MutableSet<String>? = null
    )
}

object PluginStorage {
    private const val STORAGE_DIR = "plugins/storage"
    private val lock = Any()

    private fun fileFor(context: Context, pluginId: String): File {
        val dir = File(context.filesDir, STORAGE_DIR)
        if (!dir.exists()) dir.mkdirs()
        val safeId = pluginId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(dir, "$safeId.json")
    }

    private fun readMap(context: Context, pluginId: String): JSONObject {
        val file = fileFor(context, pluginId)
        if (!file.exists()) return JSONObject()
        return try {
            val txt = file.readText(Charsets.UTF_8)
            if (txt.isBlank()) JSONObject() else JSONObject(txt)
        } catch (_: Exception) {
            JSONObject()
        }
    }

    fun get(context: Context, pluginId: String, key: String, defaultValue: String = ""): String {
        synchronized(lock) {
            val obj = readMap(context, pluginId)
            return if (obj.has(key) && !obj.isNull(key)) obj.optString(key, defaultValue) else defaultValue
        }
    }

    fun set(context: Context, pluginId: String, key: String, value: String) {
        synchronized(lock) {
            val obj = readMap(context, pluginId)
            obj.put(key, value)
            fileFor(context, pluginId).writeText(obj.toString(), Charsets.UTF_8)
        }
    }

    fun remove(context: Context, pluginId: String, key: String) {
        synchronized(lock) {
            val obj = readMap(context, pluginId)
            obj.remove(key)
            fileFor(context, pluginId).writeText(obj.toString(), Charsets.UTF_8)
        }
    }

    fun keys(context: Context, pluginId: String): List<String> {
        synchronized(lock) {
            val obj = readMap(context, pluginId)
            val list = mutableListOf<String>()
            val it = obj.keys()
            while (it.hasNext()) list.add(it.next())
            return list
        }
    }

    fun clearPluginData(context: Context, pluginId: String) {
        synchronized(lock) {
            try { fileFor(context, pluginId).delete() } catch (_: Exception) {}
        }
    }
}

object PluginSandbox {
    private const val SANDBOX_ROOT = "plugins/sandbox"

    fun getSandboxDir(context: Context, pluginId: String): File {
        val safeId = pluginId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val dir = File(context.filesDir, "$SANDBOX_ROOT/$safeId")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun resolveSafeFile(context: Context, pluginId: String, relativePath: String): File? {
        val root = getSandboxDir(context, pluginId)
        val cleanRel = relativePath.trim().trimStart('/', '\\')
        if (cleanRel.isBlank()) return null
        val target = File(root, cleanRel)
        return try {
            val rootCanon = root.canonicalPath + File.separator
            val targetCanon = target.canonicalPath
            if (targetCanon.startsWith(rootCanon)) target else null
        } catch (_: Exception) {
            null
        }
    }

    fun deleteSandbox(context: Context, pluginId: String) {
        try {
            getSandboxDir(context, pluginId).deleteRecursively()
        } catch (_: Exception) {}
    }
}

object PluginLogBuffer {
    private const val MAX_LOGS_PER_PLUGIN = 50
    private val logs = ConcurrentHashMap<String, ArrayDeque<String>>()

    fun append(pluginId: String, level: String, message: String) {
        val queue = logs.getOrPut(pluginId) { ArrayDeque() }
        synchronized(queue) {
            val time = java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(java.util.Date())
            if (queue.size >= MAX_LOGS_PER_PLUGIN) {
                queue.removeFirst()
            }
            queue.addLast("[$time] [$level] $message")
        }
    }

    fun getLogs(pluginId: String): List<String> {
        val queue = logs[pluginId] ?: return emptyList()
        synchronized(queue) {
            return queue.toList()
        }
    }

    fun clear(pluginId: String) {
        logs.remove(pluginId)
    }
}

object PluginManager {

    private const val PLUGINS_DIR = "plugins"
    private const val METADATA_FILE = "plugins_metadata.json"
    const val ACTION_PLUGINS_CHANGED = "com.messenger.prime.PLUGINS_CHANGED"

    @Volatile
    private var cachedPlugins: List<PluginItem>? = null

    @Volatile
    private var enabledHooksCache: Set<String> = emptySet()

    @Volatile
    private var hasEnabledCommandsCache: Boolean = false

    private fun updateIndexCaches(list: List<PluginItem>) {
        val hooks = HashSet<String>()
        var hasCmds = false
        for (item in list) {
            if (item.isEnabled) {
                hooks.addAll(item.hooks)
                if (item.commands.isNotEmpty()) hasCmds = true
            }
        }
        enabledHooksCache = hooks
        hasEnabledCommandsCache = hasCmds
    }

    fun hasEnabledHook(context: Context, hookName: String): Boolean {
        if (cachedPlugins == null) {
            getAllPlugins(context)
        }
        return hookName in enabledHooksCache
    }

    fun hasAnyEnabledCommands(context: Context): Boolean {
        if (cachedPlugins == null) {
            getAllPlugins(context)
        }
        return hasEnabledCommandsCache
    }

    private fun snapshotPlugins(list: List<PluginItem>): MutableList<PluginItem> {
        return list.mapTo(ArrayList(list.size)) { item ->
            item.copy(
                commands = item.commands.toMutableList(),
                hooks = item.hooks.toMutableList(),
                permissions = item.permissions.toMutableSet()
            )
        }
    }

    private val SUPPORTED_EXTENSIONS = setOf(
        "js", "mjs", "lua", "py", "java", "bsh", "kt", "dex", "jar", "apk", "html", "htm", "sh", "json", "zip", "primeplugin"
    )

    fun isPluginFileName(fileName: String?): Boolean {
        if (fileName.isNullOrBlank()) return false
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return ext in SUPPORTED_EXTENSIONS
    }

    fun detectFileTypeFromName(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase(Locale.US)) {
            "js", "mjs" -> "JS"
            "lua" -> "Lua"
            "py" -> "Python"
            "java" -> "Java"
            "bsh" -> "BeanShell"
            "kt" -> "Kotlin"
            "dex" -> "DEX"
            "jar" -> "JAR"
            "apk" -> "APK"
            "html", "htm" -> "HTML"
            "sh" -> "Shell"
            "json" -> "JSON"
            else -> "File"
        }
    }

    fun defaultExtensionForType(fileType: String): String {
        return when (fileType.uppercase(Locale.US)) {
            "JS", "JAVASCRIPT" -> "js"
            "LUA" -> "lua"
            "PYTHON", "PY" -> "py"
            "JAVA" -> "java"
            "BEANSHELL", "BSH" -> "bsh"
            "KOTLIN", "KT" -> "kt"
            "DEX" -> "dex"
            "JAR" -> "jar"
            "APK" -> "apk"
            "HTML", "HTM" -> "html"
            "SHELL", "SH", "BASH" -> "sh"
            "JSON" -> "json"
            else -> "txt"
        }
    }

    fun detectTypeFromContent(content: String): Pair<String, String> {
        val trimmed = content.trim()
        val headerMatch = Regex("""@lang\s+([a-zA-Z0-9]+)""", RegexOption.IGNORE_CASE).find(trimmed.take(500))
        if (headerMatch != null) {
            val lang = headerMatch.groupValues[1].lowercase(Locale.US)
            return when (lang) {
                "js", "javascript" -> "JS" to "js"
                "lua" -> "Lua" to "lua"
                "py", "python" -> "Python" to "py"
                "java" -> "Java" to "java"
                "bsh", "beanshell" -> "BeanShell" to "bsh"
                "html" -> "HTML" to "html"
                "sh", "shell", "bash" -> "Shell" to "sh"
                "json" -> "JSON" to "json"
                else -> "JS" to "js"
            }
        }
        return when {
            trimmed.startsWith("<!DOCTYPE", ignoreCase = true) ||
                trimmed.startsWith("<html", ignoreCase = true) -> "HTML" to "html"
            trimmed.startsWith("{") && trimmed.endsWith("}") -> "JSON" to "json"
            trimmed.startsWith("#!/bin/sh") || trimmed.startsWith("#!/system/bin/sh") || trimmed.startsWith("#!/usr/bin/env bash") -> "Shell" to "sh"
            Regex("""(?:^|\n)\s*(?:def\s+\w+\s*\(|import\s+(?:prime|json|math|re)|# @)""").containsMatchIn(trimmed) &&
                !trimmed.contains("function(") && !trimmed.contains("const ") && !trimmed.contains("let ") -> "Python" to "py"
            Regex("""(?:^|\n)\s*(?:local\s+\w+|function\s+\w+\s*\(.*?\)\s*\n|-- @|prime\.\w+)""").containsMatchIn(trimmed) &&
                !trimmed.contains(";") && trimmed.contains("end") -> "Lua" to "lua"
            Regex("""(?:^|\n)\s*(?:package\s+[\w.]+;|public\s+class\s+|import\s+android\.|System\.out\.println)""").containsMatchIn(trimmed) -> "Java" to "java"
            else -> "JS" to "js"
        }
    }

    @Synchronized
    fun getAllPlugins(context: Context): MutableList<PluginItem> {
        cachedPlugins?.let { return snapshotPlugins(it) }

        val dir = File(context.filesDir, PLUGINS_DIR)
        if (!dir.exists()) dir.mkdirs()

        val list = mutableListOf<PluginItem>()
        val metaFile = File(dir, METADATA_FILE)
        if (metaFile.exists()) {
            try {
                val jsonStr = metaFile.readText(Charsets.UTF_8)
                if (jsonStr.isNotBlank()) {
                    val jsonArr = JSONArray(jsonStr)
                    for (i in 0 until jsonArr.length()) {
                        val obj = jsonArr.getJSONObject(i)
                        val id = obj.optString("id", UUID.randomUUID().toString())
                        val name = obj.optString("name", "Plugin")
                        val fileType = obj.optString("fileType", detectFileTypeFromName(name))
                        val filePath = obj.optString("filePath", "")
                        val isBinary = fileType.uppercase(Locale.US) in setOf("DEX", "JAR", "APK")

                        var codeContent = if (isBinary) "" else obj.optString("codeContent", "")
                        if (!isBinary && codeContent.isBlank() && filePath.isNotBlank()) {
                            try {
                                val f = File(filePath)
                                if (f.exists()) codeContent = f.readText(Charsets.UTF_8)
                            } catch (_: Exception) {}
                        }

                        val isEnabled = obj.optBoolean("isEnabled", true)
                        val createdAt = obj.optLong("createdAt", System.currentTimeMillis())

                        val commands = mutableListOf<String>()
                        obj.optJSONArray("commands")?.let { arr ->
                            for (c in 0 until arr.length()) {
                                arr.optString(c).takeIf { it.isNotBlank() }?.let { commands.add(it) }
                            }
                        }

                        val hooks = mutableListOf<String>()
                        obj.optJSONArray("hooks")?.let { arr ->
                            for (h in 0 until arr.length()) {
                                arr.optString(h).takeIf { it.isNotBlank() }?.let { hooks.add(it) }
                            }
                        }

                        val permissions = if (obj.has("permissions")) {
                            val set = mutableSetOf<String>()
                            val arr = obj.optJSONArray("permissions")
                            if (arr != null) {
                                for (p in 0 until arr.length()) {
                                    PluginPermission.normalize(arr.optString(p))?.let { set.add(it) }
                                }
                            }
                            set
                        } else {
                            PluginPermission.defaultPermissions()
                        }

                        val parsedFallback = if (!isBinary && !obj.has("displayName")) {
                            PluginManifestParser.parseFromCode(name, fileType, codeContent)
                        } else null

                        val displayName = obj.optString("displayName", parsedFallback?.displayName ?: "").ifBlank {
                            name.substringBeforeLast('.')
                        }

                        list.add(
                            PluginItem(
                                id = id,
                                name = name,
                                fileType = fileType,
                                filePath = filePath,
                                codeContent = codeContent,
                                isEnabled = isEnabled,
                                createdAt = createdAt,
                                displayName = displayName,
                                version = obj.optString("version", parsedFallback?.version ?: "1.0"),
                                author = obj.optString("author", parsedFallback?.author ?: ""),
                                description = obj.optString("description", parsedFallback?.description ?: ""),
                                commands = if (commands.isNotEmpty() || obj.has("commands")) commands else (parsedFallback?.commands ?: mutableListOf()),
                                hooks = if (hooks.isNotEmpty() || obj.has("hooks")) hooks else (parsedFallback?.hooks ?: mutableListOf()),
                                permissions = permissions,
                                entryClass = obj.optString("entryClass", parsedFallback?.entryClass ?: ""),
                                bundleDir = obj.optString("bundleDir", ""),
                                lastRunAt = obj.optLong("lastRunAt", 0L),
                                lastDurationMs = obj.optLong("lastDurationMs", 0L),
                                lastOutput = obj.optString("lastOutput", ""),
                                lastError = obj.optString("lastError", "")
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Physical file scan fallback
        val files = dir.listFiles() ?: arrayOf()
        for (file in files) {
            if (file.name == METADATA_FILE || file.isDirectory) continue
            val exists = list.any { it.filePath == file.absolutePath || file.name.endsWith("_${it.name}") }
            if (!exists) {
                try {
                    val rawName = file.name.substringAfter("_")
                    val ext = detectFileTypeFromName(rawName)
                    val isBin = ext in setOf("DEX", "JAR", "APK")
                    val code = if (isBin) "" else file.readText(Charsets.UTF_8)
                    val parsed = if (isBin) PluginManifestParser.ParsedManifest(displayName = rawName.substringBeforeLast('.'))
                    else PluginManifestParser.parseFromCode(rawName, ext, code)

                    list.add(
                        PluginItem(
                            id = UUID.randomUUID().toString(),
                            name = rawName,
                            fileType = ext,
                            filePath = file.absolutePath,
                            codeContent = code,
                            isEnabled = true,
                            displayName = parsed.displayName,
                            version = parsed.version,
                            author = parsed.author,
                            description = parsed.description,
                            commands = parsed.commands,
                            hooks = parsed.hooks,
                            permissions = parsed.permissions ?: PluginPermission.defaultPermissions(),
                            entryClass = parsed.entryClass
                        )
                    )
                } catch (_: Exception) {}
            }
        }

        list.sortByDescending { it.createdAt }
        cachedPlugins = snapshotPlugins(list)
        updateIndexCaches(list)
        return list
    }

    @Synchronized
    fun savePlugin(context: Context, plugin: PluginItem) {
        if (!plugin.isBinaryRuntime() && plugin.filePath.isNotBlank()) {
            try {
                val f = File(plugin.filePath)
                if (f.parentFile?.exists() == true) {
                    f.writeText(plugin.codeContent, Charsets.UTF_8)
                }
            } catch (_: Exception) {}
        }
        val list = getAllPlugins(context)
        val index = list.indexOfFirst { it.id == plugin.id }
        if (index >= 0) {
            list[index] = plugin
        } else {
            list.add(0, plugin)
        }
        saveAllPlugins(context, list)
    }

    @Synchronized
    fun updateExecutionStats(
        context: Context,
        pluginId: String,
        durationMs: Long,
        output: String,
        error: String
    ) {
        val list = getAllPlugins(context)
        val item = list.find { it.id == pluginId } ?: return
        item.lastRunAt = System.currentTimeMillis()
        item.lastDurationMs = durationMs
        item.lastOutput = output.take(4000)
        item.lastError = error.take(2000)
        saveAllPluginsInternal(context, list, broadcast = false)
    }

    @Synchronized
    fun deletePlugin(context: Context, id: String) {
        val list = getAllPlugins(context)
        val item = list.find { it.id == id }
        if (item != null) {
            if (item.filePath.isNotBlank()) {
                try { File(item.filePath).delete() } catch (_: Exception) {}
            }
            if (item.bundleDir.isNotBlank()) {
                try { File(item.bundleDir).deleteRecursively() } catch (_: Exception) {}
            }
            PluginStorage.clearPluginData(context, id)
            PluginSandbox.deleteSandbox(context, id)
            PluginLogBuffer.clear(id)
            list.removeAll { it.id == id }
            saveAllPlugins(context, list)
        }
    }

    @Synchronized
    fun togglePlugin(context: Context, id: String, isEnabled: Boolean) {
        val list = getAllPlugins(context)
        val item = list.find { it.id == id }
        if (item != null) {
            item.isEnabled = isEnabled
            saveAllPlugins(context, list)
        }
    }

    @Synchronized
    fun updatePluginPermissions(context: Context, id: String, permissions: Set<String>) {
        val list = getAllPlugins(context)
        val item = list.find { it.id == id }
        if (item != null) {
            item.permissions = permissions.toMutableSet()
            saveAllPlugins(context, list)
        }
    }

    @Synchronized
    fun enableAllPlugins(context: Context) {
        val list = getAllPlugins(context)
        list.forEach { it.isEnabled = true }
        saveAllPlugins(context, list)
    }

    @Synchronized
    fun disableAllPlugins(context: Context) {
        val list = getAllPlugins(context)
        list.forEach { it.isEnabled = false }
        saveAllPlugins(context, list)
    }

    @Synchronized
    fun duplicatePlugin(context: Context, plugin: PluginItem): PluginItem {
        val newName = "Copy_${plugin.name}"
        return createPluginFromCode(context, newName, plugin.codeContent, plugin.fileType)
    }

    @Synchronized
    fun createPluginFromCode(
        context: Context,
        name: String,
        code: String,
        fileType: String = "JS"
    ): PluginItem {
        val dir = File(context.filesDir, PLUGINS_DIR)
        if (!dir.exists()) dir.mkdirs()

        val id = UUID.randomUUID().toString()
        val extSuffix = defaultExtensionForType(fileType)
        val safeName = sanitizeFileName(name)
        val cleanName = if (safeName.contains('.')) safeName else "$safeName.$extSuffix"
        val codeFile = File(dir, "${id}_$cleanName")
        codeFile.writeText(code, Charsets.UTF_8)

        val parsed = PluginManifestParser.parseFromCode(cleanName, fileType, code)

        val plugin = PluginItem(
            id = id,
            name = cleanName,
            fileType = fileType,
            filePath = codeFile.absolutePath,
            codeContent = code,
            isEnabled = true,
            displayName = parsed.displayName,
            version = parsed.version,
            author = parsed.author,
            description = parsed.description,
            commands = parsed.commands,
            hooks = parsed.hooks,
            permissions = parsed.permissions ?: PluginPermission.defaultPermissions(),
            entryClass = parsed.entryClass
        )
        savePlugin(context, plugin)
        return plugin
    }

    @Synchronized
    fun importPluginFromText(
        context: Context,
        rawText: String,
        suggestedName: String? = null,
        explicitType: String? = null
    ): PluginItem? {
        val content = rawText.trim()
        if (content.isBlank()) return null

        val (detectedType, detectedExt) = if (!explicitType.isNullOrBlank()) {
            explicitType to defaultExtensionForType(explicitType)
        } else {
            detectTypeFromContent(content)
        }
        val parsed = PluginManifestParser.parseFromCode("plugin.$detectedExt", detectedType, content)
        val baseName = suggestedName?.trim()?.takeIf { it.isNotBlank() }
            ?: parsed.displayName.takeIf { it.isNotBlank() && it != "plugin" }
            ?: "Plugin_${System.currentTimeMillis() / 1000}"
        val cleanName = sanitizeFileName(baseName).let {
            if (it.contains('.')) it else "$it.$detectedExt"
        }
        return createPluginFromCode(context, cleanName, content, detectedType)
    }

    @Synchronized
    fun importPluginFile(context: Context, uri: Uri, fileName: String?): PluginItem? {
        val dir = File(context.filesDir, PLUGINS_DIR)
        if (!dir.exists()) dir.mkdirs()

        val rawName = sanitizeFileName(
            fileName?.ifBlank { "plugin_${System.currentTimeMillis()}" } ?: "plugin_${System.currentTimeMillis()}"
        )
        val lowerExt = rawName.substringAfterLast('.', "").lowercase(Locale.US)

        try {
            if (lowerExt == "zip" || lowerExt == "primeplugin") {
                return importPluginBundle(context, uri, rawName)
            }

            if (lowerExt == "dex" || lowerExt == "jar" || lowerExt == "apk") {
                val id = UUID.randomUUID().toString()
                val destFile = File(dir, "${id}_$rawName")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { out -> input.copyTo(out) }
                } ?: return null
                val fileType = detectFileTypeFromName(rawName)
                val plugin = PluginItem(
                    id = id,
                    name = rawName,
                    fileType = fileType,
                    filePath = destFile.absolutePath,
                    codeContent = "",
                    isEnabled = true,
                    displayName = rawName.substringBeforeLast('.'),
                    version = "1.0",
                    description = "Android $fileType plugin",
                    hooks = mutableListOf(PluginHook.ON_LOAD, PluginHook.ON_COMMAND),
                    permissions = PluginPermission.defaultPermissions()
                )
                savePlugin(context, plugin)
                return plugin
            }

            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                input.copyTo(buffer)
                buffer.toByteArray()
            } ?: return null

            val content = bytes.toString(Charsets.UTF_8)
            val fileType = if (rawName.contains('.')) detectFileTypeFromName(rawName) else detectTypeFromContent(content).first
            return createPluginFromCode(context, rawName, content, fileType)
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    private fun importPluginBundle(context: Context, uri: Uri, archiveName: String): PluginItem? {
        val id = UUID.randomUUID().toString()
        val bundlesRoot = File(context.filesDir, "$PLUGINS_DIR/bundles")
        if (!bundlesRoot.exists()) bundlesRoot.mkdirs()
        val bundleDir = File(bundlesRoot, id)
        bundleDir.mkdirs()

        val rootCanon = bundleDir.canonicalPath + File.separator
        context.contentResolver.openInputStream(uri)?.use { rawIn ->
            ZipInputStream(rawIn).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val outFile = File(bundleDir, entry.name)
                        if (outFile.canonicalPath.startsWith(rootCanon)) {
                            outFile.parentFile?.mkdirs()
                            outFile.outputStream().use { out -> zip.copyTo(out) }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: run {
            bundleDir.deleteRecursively()
            return null
        }

        val manifestFile = File(bundleDir, "manifest.json").takeIf { it.exists() }
            ?: bundleDir.walkTopDown().firstOrNull { it.isFile && it.name.equals("manifest.json", ignoreCase = true) }

        val parsed = PluginManifestParser.ParsedManifest(
            displayName = archiveName.substringBeforeLast('.')
        )
        if (manifestFile != null) {
            PluginManifestParser.applyManifestJson(manifestFile.readText(Charsets.UTF_8), parsed)
        }

        val candidateNames = listOfNotNull(
            parsed.entryFile.takeIf { it.isNotBlank() },
            "main.js", "index.js", "main.lua", "main.py", "main.bsh", "main.java", "index.html", "classes.dex", "plugin.jar", "rules.json"
        )
        var entryFile: File? = null
        for (c in candidateNames) {
            val found = File(bundleDir, c).takeIf { it.exists() && it.isFile }
                ?: bundleDir.walkTopDown().firstOrNull { it.isFile && it.name.equals(c, ignoreCase = true) }
            if (found != null) {
                entryFile = found
                break
            }
        }
        if (entryFile == null) {
            entryFile = bundleDir.walkTopDown().firstOrNull {
                it.isFile && !it.name.equals("manifest.json", ignoreCase = true) && isPluginFileName(it.name)
            }
        }
        if (entryFile == null) {
            bundleDir.deleteRecursively()
            return null
        }

        val entryType = detectFileTypeFromName(entryFile.name)
        val isBin = entryType in setOf("DEX", "JAR", "APK")
        val code = if (isBin) "" else entryFile.readText(Charsets.UTF_8)
        if (!isBin) {
            val codeMeta = PluginManifestParser.parseFromCode(entryFile.name, entryType, code)
            if (parsed.displayName == archiveName.substringBeforeLast('.') && codeMeta.displayName.isNotBlank()) {
                parsed.displayName = codeMeta.displayName
            }
            if (parsed.author.isBlank()) parsed.author = codeMeta.author
            if (parsed.description.isBlank()) parsed.description = codeMeta.description
            if (parsed.entryClass.isBlank()) parsed.entryClass = codeMeta.entryClass
            codeMeta.commands.forEach { if (!parsed.commands.contains(it)) parsed.commands.add(it) }
            codeMeta.hooks.forEach { if (!parsed.hooks.contains(it)) parsed.hooks.add(it) }
            if (parsed.permissions == null) parsed.permissions = codeMeta.permissions
        }

        val plugin = PluginItem(
            id = id,
            name = entryFile.name,
            fileType = entryType,
            filePath = entryFile.absolutePath,
            codeContent = code,
            isEnabled = true,
            displayName = parsed.displayName,
            version = parsed.version,
            author = parsed.author,
            description = parsed.description,
            commands = parsed.commands,
            hooks = parsed.hooks,
            permissions = parsed.permissions ?: PluginPermission.defaultPermissions(),
            entryClass = parsed.entryClass,
            bundleDir = bundleDir.absolutePath
        )
        savePlugin(context, plugin)
        return plugin
    }

    fun exportPluginToCacheFile(context: Context, plugin: PluginItem): File? {
        return try {
            val exportDir = File(context.cacheDir, "plugin_exports")
            if (!exportDir.exists()) exportDir.mkdirs()
            val outFile = File(exportDir, sanitizeFileName(plugin.name))
            val src = plugin.filePath.takeIf { it.isNotBlank() }?.let { File(it) }
            if (src != null && src.exists()) {
                src.copyTo(outFile, overwrite = true)
            } else {
                outFile.writeText(plugin.codeContent, Charsets.UTF_8)
            }
            outFile
        } catch (_: Exception) {
            null
        }
    }

    private fun sanitizeFileName(name: String): String {
        return name.trim()
            .replace(Regex("[/\\\\:*?\"<>|]"), "_")
            .ifBlank { "plugin_${System.currentTimeMillis()}.js" }
    }

    @Synchronized
    private fun saveAllPlugins(context: Context, list: List<PluginItem>) {
        saveAllPluginsInternal(context, list, broadcast = true)
    }

    @Synchronized
    private fun saveAllPluginsInternal(context: Context, list: List<PluginItem>, broadcast: Boolean) {
        val dir = File(context.filesDir, PLUGINS_DIR)
        if (!dir.exists()) dir.mkdirs()

        val jsonArr = JSONArray()
        for (item in list) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("fileType", item.fileType)
                put("filePath", item.filePath)
                if (!item.isBinaryRuntime()) {
                    put("codeContent", item.codeContent)
                }
                put("isEnabled", item.isEnabled)
                put("createdAt", item.createdAt)
                put("displayName", item.displayName)
                put("version", item.version)
                put("author", item.author)
                put("description", item.description)
                put("commands", JSONArray(item.commands))
                put("hooks", JSONArray(item.hooks))
                put("permissions", JSONArray(item.permissions.toList()))
                put("entryClass", item.entryClass)
                put("bundleDir", item.bundleDir)
                put("lastRunAt", item.lastRunAt)
                put("lastDurationMs", item.lastDurationMs)
                put("lastOutput", item.lastOutput)
                put("lastError", item.lastError)
            }
            jsonArr.put(obj)
        }

        val metaFile = File(dir, METADATA_FILE)
        metaFile.writeText(jsonArr.toString(), Charsets.UTF_8)
        cachedPlugins = snapshotPlugins(list)
        updateIndexCaches(list)

        if (broadcast) {
            context.sendBroadcast(Intent(ACTION_PLUGINS_CHANGED).setPackage(context.packageName))
        }
    }

    fun getPluginsSummaryForAi(context: Context): String {
        val enabled = getAllPlugins(context).filter { it.isEnabled }
        if (enabled.isEmpty()) {
            return PrimeLocaleManager.getString(context, R.string.plugin_ai_no_active)
        }
        val sb = StringBuilder(PrimeLocaleManager.getString(context, R.string.plugin_ai_summary_header, enabled.size))
        enabled.forEachIndexed { idx, p ->
            var content = p.codeContent
            if (!p.isBinaryRuntime() && content.isBlank() && p.filePath.isNotBlank()) {
                try {
                    val f = File(p.filePath)
                    if (f.exists()) content = f.readText(Charsets.UTF_8)
                } catch (_: Exception) {}
            }
            sb.append(PrimeLocaleManager.getString(context, R.string.plugin_ai_section_start, idx + 1, p.effectiveTitle(), p.fileType))
            if (p.commands.isNotEmpty()) {
                sb.append("Команды: ${p.commands.joinToString(", ")}\n")
            }
            if (content.isNotBlank()) {
                sb.append(content.take(4000))
                sb.append(PrimeLocaleManager.getString(context, R.string.plugin_ai_section_end, p.name))
            } else {
                sb.append(PrimeLocaleManager.getString(context, R.string.plugin_ai_section_empty))
            }
        }
        return sb.toString()
    }

    fun runPlugin(context: Context, nameOrId: String, inputArgs: String = ""): String {
        val list = getAllPlugins(context)
        val plugin = list.find {
            it.id == nameOrId ||
                it.name.equals(nameOrId, ignoreCase = true) ||
                it.displayName.equals(nameOrId, ignoreCase = true) ||
                it.name.contains(nameOrId, ignoreCase = true)
        } ?: return PrimeLocaleManager.getString(context, R.string.plugin_not_found_format, nameOrId)

        return PluginExecutor.executePlugin(context, plugin, inputArgs)
    }
}
