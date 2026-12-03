package com.messenger.prime

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import bsh.Interpreter
import dalvik.system.DexClassLoader
import org.json.JSONArray
import org.json.JSONObject
import org.luaj.vm2.Globals
import org.luaj.vm2.LuaBoolean
import org.luaj.vm2.LuaString
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue
import org.luaj.vm2.Varargs
import org.luaj.vm2.lib.VarArgFunction
import org.luaj.vm2.lib.jse.JsePlatform
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object PluginExecutor {

    private val asyncExecutor = Executors.newCachedThreadPool()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun executePlugin(context: Context, plugin: PluginItem, inputArgs: String = ""): String {
        val event = PluginEventContext(hook = "manual", args = inputArgs)
        val res = executeDetailed(context, plugin, event)
        return if (res.success) {
            res.output.ifBlank {
                PrimeLocaleManager.getString(context, R.string.plugin_executed_toast_format, plugin.effectiveTitle())
            }
        } else {
            PrimeLocaleManager.getString(
                context,
                R.string.plugin_err_exec_format,
                plugin.effectiveTitle(),
                res.error.ifBlank { "Unknown error" }
            )
        }
    }

    fun executeDetailedAsync(
        context: Context,
        plugin: PluginItem,
        event: PluginEventContext = PluginEventContext(),
        onComplete: (PluginExecutionResult) -> Unit
    ) {
        val appCtx = context.applicationContext
        val uiCtx = context
        asyncExecutor.execute {
            val res = executeDetailed(uiCtx, plugin, event)
            mainHandler.post {
                onComplete(res)
            }
            // Keep appCtx referenced cleanly
            appCtx.hashCode()
        }
    }

    fun executeDetailed(
        context: Context,
        plugin: PluginItem,
        event: PluginEventContext = PluginEventContext()
    ): PluginExecutionResult {
        val startMs = System.currentTimeMillis()
        if (!plugin.isEnabled && event.hook == "manual") {
            PluginManager.togglePlugin(context, plugin.id, true)
        }

        val isBinary = plugin.isBinaryRuntime()
        var code = plugin.codeContent
        if (!isBinary && code.isBlank() && plugin.filePath.isNotBlank()) {
            try {
                val f = File(plugin.filePath)
                if (f.exists()) code = f.readText(Charsets.UTF_8)
            } catch (_: Exception) {}
        }

        if (!isBinary && code.isBlank()) {
            val err = PrimeLocaleManager.getString(context, R.string.plugin_err_empty_format, plugin.effectiveTitle())
            return PluginExecutionResult(success = false, error = err)
        }

        val bridge = PrimePluginBridge(context, plugin, event)
        val result = try {
            when (plugin.fileType.uppercase(Locale.US)) {
                "JS", "JAVASCRIPT" -> executeJsPlugin(context, plugin, code, bridge, event)
                "LUA" -> executeLuaPlugin(code, bridge, event)
                "PY", "PYTHON" -> executePythonPlugin(code, bridge, event)
                "JAVA", "BSH", "BEANSHELL" -> executeBeanShellPlugin(context, plugin, code, bridge, event)
                "DEX", "JAR", "APK" -> executeDexPlugin(context, plugin, bridge, event)
                "HTML", "HTM" -> executeHtmlPlugin(plugin, code, bridge)
                "SH", "SHELL", "BASH" -> executeShellPlugin(context, plugin, code, bridge, event)
                "JSON" -> executeJsonPlugin(plugin, code, bridge, event)
                "KT", "KOTLIN" -> PluginExecutionResult(
                    success = false,
                    error = "Исходный файл .kt требует компиляции в .jar или .dex (Android DEX/JAR загружаются напрямую через DexClassLoader)."
                )
                else -> PluginExecutionResult(
                    success = false,
                    error = "Неподдерживаемый тип плагина: ${plugin.fileType}"
                )
            }
        } catch (e: Throwable) {
            PluginExecutionResult(
                success = false,
                error = e.localizedMessage ?: e.javaClass.simpleName,
                logs = bridge.getCollectedLogs()
            )
        }

        val durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        val mergedLogs = (result.logs + bridge.getCollectedLogs()).distinct()
        val finalResult = result.copy(
            logs = mergedLogs,
            durationMs = durationMs,
            replyText = result.replyText ?: bridge.replyText,
            insertText = result.insertText ?: bridge.insertText,
            modifiedText = result.modifiedText ?: bridge.modifiedText,
            cancelAction = result.cancelAction || bridge.cancelAction
        )

        PluginManager.updateExecutionStats(
            context = context.applicationContext,
            pluginId = plugin.id,
            durationMs = durationMs,
            output = finalResult.output,
            error = finalResult.error
        )

        if (event.hook == "manual") {
            mainHandler.post {
                if (finalResult.success) {
                    PrimeNotification.show(
                        context,
                        PrimeLocaleManager.getString(context, R.string.plugin_executed_toast_format, plugin.effectiveTitle())
                    )
                } else {
                    PrimeNotification.show(
                        context,
                        "${plugin.effectiveTitle()}: ${finalResult.error.take(90)}"
                    )
                }
            }
        }

        return finalResult
    }

    // --- 1. JavaScript (Chromium V8 via WebView with Promise + console capture) ---

    private fun executeJsPlugin(
        context: Context,
        plugin: PluginItem,
        code: String,
        bridge: PrimePluginBridge,
        event: PluginEventContext
    ): PluginExecutionResult {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            // Dispatch asynchronously if someone called legacy sync executePlugin on UI thread
            mainHandler.post {
                asyncExecutor.execute {
                    executeJsPlugin(context, plugin, code, bridge, event)
                }
            }
            return PluginExecutionResult(
                success = true,
                output = "JS-плагин '${plugin.effectiveTitle()}' запущен",
                logs = bridge.getCollectedLogs()
            )
        }

        val latch = CountDownLatch(1)
        var jsSuccess = false
        var jsReturnStr = ""
        var jsErrorStr = ""
        val jsLogs = mutableListOf<String>()

        mainHandler.post {
            var webView: WebView? = null
            try {
                webView = WebView(context.applicationContext)
                webView.settings.javaScriptEnabled = true
                webView.settings.allowFileAccess = false
                webView.settings.allowContentAccess = false
                @Suppress("DEPRECATION")
                webView.settings.allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                webView.settings.allowUniversalAccessFromFileURLs = false

                webView.webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(cm: ConsoleMessage?): Boolean {
                        if (cm != null) {
                            val msg = cm.message() ?: ""
                            jsLogs.add("[console.${cm.messageLevel().name.lowercase(Locale.US)}] $msg")
                            bridge.log(msg)
                        }
                        return true
                    }
                }

                val completionCallback = object {
                    @JavascriptInterface
                    fun finish(ok: Boolean, resultText: String?, errText: String?) {
                        jsSuccess = ok
                        jsReturnStr = resultText ?: ""
                        jsErrorStr = errText ?: ""
                        mainHandler.post {
                            try { webView.destroy() } catch (_: Exception) {}
                        }
                        latch.countDown()
                    }
                }

                webView.addJavascriptInterface(bridge, "Prime")
                webView.addJavascriptInterface(bridge, "Android")
                webView.addJavascriptInterface(completionCallback, "__PrimeCompletion")

                val ctxJson = event.toJsonObject().toString()
                val argsQuoted = JSONObject.quote(event.args)
                val hookName = JSONObject.quote(event.hook)

                val wrappedCode = """
                    (function() {
                        const args = $argsQuoted;
                        const __hook = $hookName;
                        ${if (event.hook != "manual") "const ctx = $ctxJson;" else ""}
                        function __serialize(v) {
                            if (v === undefined || v === null) return "";
                            if (typeof v === "object") {
                                try { return JSON.stringify(v); } catch (_) { return String(v); }
                            }
                            return String(v);
                        }
                        try {
                            $code
                            let __hookRes = undefined;
                            if (__hook === "onCommand" && typeof onCommand === "function") {
                                __hookRes = onCommand($ctxJson);
                            } else if (__hook === "onMessage" && typeof onMessage === "function") {
                                __hookRes = onMessage($ctxJson);
                            } else if (__hook === "onOutgoingMessage" && typeof onOutgoingMessage === "function") {
                                __hookRes = onOutgoingMessage($ctxJson);
                            } else if (__hook === "onChatOpen" && typeof onChatOpen === "function") {
                                __hookRes = onChatOpen($ctxJson);
                            } else if (__hook === "onPeerConnected" && typeof onPeerConnected === "function") {
                                __hookRes = onPeerConnected($ctxJson);
                            } else if (__hook === "onAppForeground" && typeof onAppForeground === "function") {
                                __hookRes = onAppForeground($ctxJson);
                            } else if (__hook === "onScreenOpen" && typeof onScreenOpen === "function") {
                                __hookRes = onScreenOpen($ctxJson);
                            } else if (__hook === "onMediaPlay" && typeof onMediaPlay === "function") {
                                __hookRes = onMediaPlay($ctxJson);
                            } else if (__hook === "onThemeChanged" && typeof onThemeChanged === "function") {
                                __hookRes = onThemeChanged($ctxJson);
                            } else if (__hook === "onSearch" && typeof onSearch === "function") {
                                __hookRes = onSearch($ctxJson);
                            } else if (__hook === "onFileOpen" && typeof onFileOpen === "function") {
                                __hookRes = onFileOpen($ctxJson);
                            } else if (__hook === "onLoad" && typeof onLoad === "function") {
                                __hookRes = onLoad($ctxJson);
                            } else if (__hook === "manual" && typeof main === "function") {
                                __hookRes = main(args);
                            }
                            Promise.resolve(__hookRes).then(function(resolved) {
                                __PrimeCompletion.finish(true, __serialize(resolved), "");
                            }).catch(function(err) {
                                __PrimeCompletion.finish(false, "", err && err.message ? err.message : String(err));
                            });
                        } catch (e) {
                            __PrimeCompletion.finish(false, "", (e && e.stack) ? e.stack : String(e));
                        }
                    })();
                """.trimIndent()

                webView.evaluateJavascript(wrappedCode, null)
            } catch (e: Throwable) {
                jsSuccess = false
                jsErrorStr = e.localizedMessage ?: "WebView init error"
                try { webView?.destroy() } catch (_: Exception) {}
                latch.countDown()
            }
        }

        val completed = latch.await(8, TimeUnit.SECONDS)
        if (!completed) {
            return PluginExecutionResult(
                success = false,
                error = "Таймаут выполнения JS (8 сек)",
                logs = jsLogs + bridge.getCollectedLogs()
            )
        }

        if (!jsSuccess) {
            return PluginExecutionResult(
                success = false,
                error = jsErrorStr.ifBlank { "Ошибка выполнения JS" },
                logs = jsLogs + bridge.getCollectedLogs()
            )
        }

        val outText = bridge.explicitResult
            ?: jsReturnStr.takeIf { it.isNotBlank() }
            ?: jsLogs.joinToString("\n").takeIf { it.isNotBlank() }
            ?: PrimeLocaleManager.getString(context, R.string.plugin_js_default_ok)

        return PluginExecutionResult(
            success = true,
            output = outText,
            logs = jsLogs + bridge.getCollectedLogs()
        )
    }

    // --- 2. Lua 5.2 VM (LuaJ) ---

    private fun executeLuaPlugin(
        code: String,
        bridge: PrimePluginBridge,
        event: PluginEventContext
    ): PluginExecutionResult {
        val globals: Globals = JsePlatform.standardGlobals()
        val prints = mutableListOf<String>()

        // Override print to capture output cleanly
        globals.set("print", object : VarArgFunction() {
            override fun invoke(args: Varargs): Varargs {
                val sb = StringBuilder()
                for (i in 1..args.narg()) {
                    if (i > 1) sb.append('\t')
                    sb.append(args.arg(i).tojstring())
                }
                val line = sb.toString()
                prints.add(line)
                bridge.log(line)
                return NONE
            }
        })

        // Restrict unsafe os.exit / raw io
        globals.set("io", LuaValue.NIL)
        val osVal = globals.get("os")
        if (osVal.istable()) {
            osVal.set("exit", LuaValue.NIL)
            osVal.set("execute", LuaValue.NIL)
            osVal.set("remove", LuaValue.NIL)
            osVal.set("rename", LuaValue.NIL)
        }

        val primeTable = createLuaPrimeTable(bridge)
        globals.set("prime", primeTable)
        globals.set("Prime", primeTable)
        globals.set("args", LuaValue.valueOf(event.args))

        val ctxTable = LuaTable().apply {
            event.toMap().forEach { (k, v) -> set(k, LuaValue.valueOf(v)) }
        }
        if (event.hook != "manual") {
            globals.set("ctx", ctxTable)
        }

        val chunk = globals.load(code, "plugin.lua")
        var retVal = chunk.call()

        val hookFnName = when (event.hook) {
            PluginHook.ON_COMMAND -> "onCommand"
            PluginHook.ON_MESSAGE -> "onMessage"
            PluginHook.ON_OUTGOING_MESSAGE -> "onOutgoingMessage"
            PluginHook.ON_CHAT_OPEN -> "onChatOpen"
            PluginHook.ON_PEER_CONNECTED -> "onPeerConnected"
            PluginHook.ON_APP_FOREGROUND -> "onAppForeground"
            PluginHook.ON_SCREEN_OPEN -> "onScreenOpen"
            PluginHook.ON_MEDIA_PLAY -> "onMediaPlay"
            PluginHook.ON_THEME_CHANGED -> "onThemeChanged"
            PluginHook.ON_SEARCH -> "onSearch"
            PluginHook.ON_FILE_OPEN -> "onFileOpen"
            PluginHook.ON_LOAD -> "onLoad"
            else -> "main"
        }
        val hookFn = globals.get(hookFnName)
        if (hookFn.isfunction()) {
            retVal = if (event.hook == "manual") hookFn.call(LuaValue.valueOf(event.args)) else hookFn.call(ctxTable)
        }

        val retStr = if (!retVal.isnil()) retVal.tojstring() else ""
        val out = bridge.explicitResult
            ?: retStr.takeIf { it.isNotBlank() }
            ?: prints.joinToString("\n").takeIf { it.isNotBlank() }
            ?: "Lua-скрипт выполнен"

        return PluginExecutionResult(
            success = true,
            output = out,
            logs = prints + bridge.getCollectedLogs()
        )
    }

    private fun createLuaPrimeTable(bridge: PrimePluginBridge): LuaTable {
        val t = LuaTable()
        fun fn(block: (Varargs) -> LuaValue) = object : VarArgFunction() {
            override fun invoke(args: Varargs): Varargs = block(args)
        }

        t.set("log", fn { a -> bridge.log(a.optjstring(1, "")); LuaValue.NIL })
        t.set("toast", fn { a -> bridge.toast(a.optjstring(1, "")); LuaValue.NIL })
        t.set("notify", fn { a -> bridge.notify(a.optjstring(1, ""), a.optjstring(2, "")); LuaValue.NIL })
        t.set("showDialog", fn { a -> bridge.showDialog(a.optjstring(1, ""), a.optjstring(2, "")); LuaValue.NIL })
        t.set("showHtml", fn { a -> bridge.showHtml(a.optjstring(1, ""), a.optjstring(2, "")); LuaValue.NIL })
        t.set("copy", fn { a -> bridge.copyToClipboard(a.optjstring(1, "")); LuaValue.NIL })
        t.set("copyToClipboard", fn { a -> bridge.copyToClipboard(a.optjstring(1, "")); LuaValue.NIL })
        t.set("vibrate", fn { a -> bridge.vibrate(a.optlong(1, 100L)); LuaValue.NIL })
        t.set("playSound", fn { _ -> bridge.playSound(); LuaValue.NIL })

        t.set("openSettings", fn { _ -> bridge.openSettings(); LuaValue.NIL })
        t.set("openSearch", fn { _ -> bridge.openSearch(); LuaValue.NIL })
        t.set("openMediaPlayer", fn { _ -> bridge.openMediaPlayer(); LuaValue.NIL })
        t.set("openWallpaperEditor", fn { _ -> bridge.openWallpaperEditor(); LuaValue.NIL })
        t.set("openProfile", fn { _ -> bridge.openProfile(); LuaValue.NIL })
        t.set("openChat", fn { a -> bridge.openChat(a.optjstring(1, "")); LuaValue.NIL })
        t.set("openUrl", fn { a -> bridge.openUrl(a.optjstring(1, "")); LuaValue.NIL })
        t.set("getCurrentScreen", fn { _ -> LuaString.valueOf(bridge.getCurrentScreen()) })
        t.set("openAiChat", fn { _ -> bridge.openAiChat(); LuaValue.NIL })
        t.set("openPluginsSettings", fn { _ -> bridge.openPluginsSettings(); LuaValue.NIL })
        t.set("openDownloads", fn { _ -> bridge.openDownloads(); LuaValue.NIL })
        t.set("openScreen", fn { a -> bridge.openScreen(a.optjstring(1, "")); LuaValue.NIL })
        t.set("runPlugin", fn { a -> LuaString.valueOf(bridge.runPlugin(a.optjstring(1, ""), a.optjstring(2, ""))) })
        t.set("getCurrentTrackJson", fn { _ -> LuaString.valueOf(bridge.getCurrentTrackJson()) })
        t.set("playTrack", fn { a -> LuaBoolean.valueOf(bridge.playTrack(a.optjstring(1, ""))) })
        t.set("pauseMusic", fn { _ -> bridge.pauseMusic(); LuaValue.NIL })
        t.set("attachBanner", fn { a -> bridge.attachBanner(a.optjstring(1, ""), a.optjstring(2, ""), a.optjstring(3, "bottom")); LuaValue.NIL })
        t.set("removeBanner", fn { _ -> bridge.removeBanner(); LuaValue.NIL })

        t.set("getCurrentUser", fn { _ -> LuaString.valueOf(bridge.getCurrentUser()) })
        t.set("getChatsJson", fn { _ -> LuaString.valueOf(bridge.getChatsJson()) })
        t.set("getMessagesJson", fn { a -> LuaString.valueOf(bridge.getMessagesJson(a.optjstring(1, ""), a.optint(2, 30))) })
        t.set("sendMessage", fn { a -> LuaBoolean.valueOf(bridge.sendMessage(a.optjstring(1, ""), a.optjstring(2, ""))) })

        t.set("setResult", fn { a -> bridge.setResult(a.optjstring(1, "")); LuaValue.NIL })
        t.set("setReplyText", fn { a -> bridge.setReplyText(a.optjstring(1, "")); LuaValue.NIL })
        t.set("setInsertText", fn { a -> bridge.setInsertText(a.optjstring(1, "")); LuaValue.NIL })
        t.set("setModifiedText", fn { a -> bridge.setModifiedText(a.optjstring(1, "")); LuaValue.NIL })
        t.set("setCancelAction", fn { a -> bridge.setCancelAction(a.optboolean(1, false)); LuaValue.NIL })

        t.set("storageGet", fn { a -> LuaString.valueOf(bridge.storageGet(a.optjstring(1, ""), a.optjstring(2, ""))) })
        t.set("storageSet", fn { a -> bridge.storageSet(a.optjstring(1, ""), a.optjstring(2, "")); LuaValue.NIL })
        t.set("storageRemove", fn { a -> bridge.storageRemove(a.optjstring(1, "")); LuaValue.NIL })

        t.set("httpGet", fn { a -> LuaString.valueOf(bridge.httpGet(a.optjstring(1, ""))) })
        t.set("httpPost", fn { a -> LuaString.valueOf(bridge.httpPost(a.optjstring(1, ""), a.optjstring(2, ""), a.optjstring(3, "application/json"))) })
        t.set("httpRequest", fn { a -> LuaString.valueOf(bridge.httpRequest(a.optjstring(1, "GET"), a.optjstring(2, ""), a.optjstring(3, ""), a.optjstring(4, ""))) })

        t.set("writeFile", fn { a -> LuaBoolean.valueOf(bridge.writeFile(a.optjstring(1, ""), a.optjstring(2, ""))) })
        t.set("readFile", fn { a -> LuaString.valueOf(bridge.readFile(a.optjstring(1, ""))) })
        t.set("getDeviceJson", fn { _ -> LuaString.valueOf(bridge.getDeviceJson()) })
        t.set("getThemeJson", fn { _ -> LuaString.valueOf(bridge.getThemeJson()) })
        t.set("setAccentColor", fn { a -> bridge.setAccentColor(a.optjstring(1, "#4D9FFF")); LuaValue.NIL })
        t.set("changeTheme", fn { a -> bridge.changeTheme(a.optboolean(1, true)); LuaValue.NIL })
        t.set("exec", fn { a -> LuaString.valueOf(bridge.executeCommand(a.optjstring(1, ""))) })
        return t
    }

    // --- 3. Python 3 Core Interpreter ---

    private fun executePythonPlugin(
        code: String,
        bridge: PrimePluginBridge,
        event: PluginEventContext
    ): PluginExecutionResult {
        val (ret, prints) = PluginPythonEngine.execute(code, bridge, event)
        val out = bridge.explicitResult
            ?: ret?.takeIf { it != Unit }?.let { PluginPythonEngine.formatValue(it) }?.takeIf { it.isNotBlank() && it != "None" }
            ?: prints.joinToString("\n").takeIf { it.isNotBlank() }
            ?: "Python-скрипт выполнен"
        return PluginExecutionResult(
            success = true,
            output = out,
            logs = prints + bridge.getCollectedLogs()
        )
    }

    // --- 4. Java / BeanShell Interpreter ---

    private fun executeBeanShellPlugin(
        context: Context,
        plugin: PluginItem,
        code: String,
        bridge: PrimePluginBridge,
        event: PluginEventContext
    ): PluginExecutionResult {
        val outBytes = ByteArrayOutputStream()
        val errBytes = ByteArrayOutputStream()
        val outPs = PrintStream(outBytes, true, Charsets.UTF_8.name())
        val errPs = PrintStream(errBytes, true, Charsets.UTF_8.name())

        val interp = Interpreter()
        interp.setOut(outPs)
        interp.setErr(errPs)
        interp.set("prime", bridge)
        interp.set("Prime", bridge)
        interp.set("context", context.applicationContext)
        interp.set("args", event.args)
        interp.set("ctx", event.toMap())

        // Strip `package ...;` line so standard .java files evaluate directly in BeanShell
        val cleaned = code.replaceFirst(Regex("""^\s*package\s+[\w.]+\s*;"""), "")
        var evalResult = interp.eval(cleaned)

        // If the script defined a public class, instantiate it and call lifecycle method if present
        val classMatch = Regex("""(?:public\s+)?class\s+(\w+)""").find(cleaned)
        if (classMatch != null) {
            val className = classMatch.groupValues[1]
            val methodToCall = when (event.hook) {
                PluginHook.ON_COMMAND -> "onCommand"
                PluginHook.ON_MESSAGE -> "onMessage"
                PluginHook.ON_OUTGOING_MESSAGE -> "onOutgoingMessage"
                PluginHook.ON_CHAT_OPEN -> "onChatOpen"
                PluginHook.ON_PEER_CONNECTED -> "onPeerConnected"
                PluginHook.ON_APP_FOREGROUND -> "onAppForeground"
                PluginHook.ON_SCREEN_OPEN -> "onScreenOpen"
                PluginHook.ON_MEDIA_PLAY -> "onMediaPlay"
                PluginHook.ON_THEME_CHANGED -> "onThemeChanged"
                PluginHook.ON_SEARCH -> "onSearch"
                PluginHook.ON_FILE_OPEN -> "onFileOpen"
                PluginHook.ON_LOAD -> "onLoad"
                else -> "onExecute"
            }
            try {
                val instance = interp.eval("new $className()")
                if (instance != null) {
                    val mBridgeCtx = instance.javaClass.methods.firstOrNull {
                        it.name == methodToCall && it.parameterCount == 2
                    }
                    val mOneArg = instance.javaClass.methods.firstOrNull {
                        it.name == methodToCall && it.parameterCount == 1
                    }
                    val mZeroArg = instance.javaClass.methods.firstOrNull {
                        it.name == methodToCall && it.parameterCount == 0
                    }
                    evalResult = when {
                        mBridgeCtx != null -> mBridgeCtx.invoke(instance, bridge, event.toMap())
                        mOneArg != null -> {
                            val pType = mOneArg.parameterTypes[0]
                            when {
                                pType.isAssignableFrom(PrimePluginBridge::class.java) -> mOneArg.invoke(instance, bridge)
                                pType.isAssignableFrom(Map::class.java) -> mOneArg.invoke(instance, event.toMap())
                                else -> mOneArg.invoke(instance, event.args)
                            }
                        }
                        mZeroArg != null -> mZeroArg.invoke(instance)
                        else -> evalResult
                    }
                }
            } catch (_: Exception) {}
        } else if (event.hook != "manual") {
            val fnName = event.hook
            try {
                val fnRes = interp.eval("if (this.namespace.getMethod(\"$fnName\", new Class[]{ java.util.Map.class }) != null) $fnName(ctx);")
                if (fnRes != null) evalResult = fnRes
            } catch (_: Exception) {}
        }

        val stdOut = outBytes.toString(Charsets.UTF_8.name()).trim()
        val stdErr = errBytes.toString(Charsets.UTF_8.name()).trim()
        val logs = mutableListOf<String>()
        if (stdOut.isNotBlank()) logs.addAll(stdOut.lines())
        if (stdErr.isNotBlank()) logs.addAll(stdErr.lines().map { "[ERR] $it" })

        val outText = bridge.explicitResult
            ?: evalResult?.toString()?.takeIf { it.isNotBlank() && it != "void" }
            ?: stdOut.takeIf { it.isNotBlank() }
            ?: "Java / BeanShell плагин '${plugin.effectiveTitle()}' выполнен"

        return PluginExecutionResult(
            success = stdErr.isBlank() || evalResult != null || stdOut.isNotBlank(),
            output = outText,
            error = if (evalResult == null && stdOut.isBlank()) stdErr else "",
            logs = logs + bridge.getCollectedLogs()
        )
    }

    // --- 5. Compiled Android DEX / JAR / APK (DexClassLoader) ---

    private fun executeDexPlugin(
        context: Context,
        plugin: PluginItem,
        bridge: PrimePluginBridge,
        event: PluginEventContext
    ): PluginExecutionResult {
        val srcFile = File(plugin.filePath)
        if (!srcFile.exists() || srcFile.length() == 0L) {
            return PluginExecutionResult(success = false, error = "DEX/JAR файл не найден")
        }

        val dexCacheDir = File(context.codeCacheDir, "plugins_dex")
        if (!dexCacheDir.exists()) dexCacheDir.mkdirs()
        val safeBinary = File(dexCacheDir, "${plugin.id}_${srcFile.name}")
        if (!safeBinary.exists() || safeBinary.length() != srcFile.length()) {
            srcFile.copyTo(safeBinary, overwrite = true)
        }
        // Required on Android 14+ (W^X enforcement)
        safeBinary.setReadOnly()

        val optDir = File(dexCacheDir, "opt_${plugin.id}")
        if (!optDir.exists()) optDir.mkdirs()

        val loader = DexClassLoader(
            safeBinary.absolutePath,
            optDir.absolutePath,
            null,
            context.classLoader
        )

        val baseSimple = plugin.name.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9_]"), "")
        val candidates = buildList {
            if (plugin.entryClass.isNotBlank()) add(plugin.entryClass.trim())
            add("com.messenger.prime.plugin.$baseSimple")
            add("com.messenger.prime.plugins.$baseSimple")
            add("com.messenger.prime.plugin.PluginMain")
            add("com.messenger.prime.plugins.PluginMain")
            add("PluginMain")
            add("Main")
            if (baseSimple.isNotBlank()) add(baseSimple)
        }.distinct()

        var loadedClass: Class<*>? = null
        for (name in candidates) {
            try {
                loadedClass = loader.loadClass(name)
                break
            } catch (_: ClassNotFoundException) {}
        }

        if (loadedClass == null) {
            return PluginExecutionResult(
                success = false,
                error = "Класс точки входа не найден. Укажите // @entry package.ClassName или manifest.json { \"entryClass\": \"...\" }."
            )
        }

        val instance = loadedClass.getDeclaredConstructor().newInstance()
        val methodName = when (event.hook) {
            PluginHook.ON_COMMAND -> "onCommand"
            PluginHook.ON_MESSAGE -> "onMessage"
            PluginHook.ON_OUTGOING_MESSAGE -> "onOutgoingMessage"
            PluginHook.ON_CHAT_OPEN -> "onChatOpen"
            PluginHook.ON_PEER_CONNECTED -> "onPeerConnected"
            PluginHook.ON_APP_FOREGROUND -> "onAppForeground"
            PluginHook.ON_SCREEN_OPEN -> "onScreenOpen"
            PluginHook.ON_MEDIA_PLAY -> "onMediaPlay"
            PluginHook.ON_THEME_CHANGED -> "onThemeChanged"
            PluginHook.ON_SEARCH -> "onSearch"
            PluginHook.ON_FILE_OPEN -> "onFileOpen"
            PluginHook.ON_LOAD -> "onLoad"
            else -> "onExecute"
        }

        val methods = loadedClass.methods
        val targetMethod = methods.firstOrNull { it.name == methodName }
            ?: methods.firstOrNull { it.name == "onExecute" }
            ?: methods.firstOrNull { it.name == "run" }
            ?: return PluginExecutionResult(
                success = false,
                error = "У класса ${loadedClass.name} не найден метод $methodName / onExecute / run"
            )

        val invokeArgs = Array<Any?>(targetMethod.parameterCount) { idx ->
            val pType = targetMethod.parameterTypes[idx]
            when {
                pType.isAssignableFrom(PrimePluginBridge::class.java) -> bridge
                pType.isAssignableFrom(Context::class.java) -> context.applicationContext
                pType.isAssignableFrom(Map::class.java) -> event.toMap()
                pType.isAssignableFrom(JSONObject::class.java) -> event.toJsonObject()
                pType == String::class.java -> event.args
                else -> null
            }
        }

        val ret = targetMethod.invoke(instance, *invokeArgs)
        val out = bridge.explicitResult
            ?: ret?.toString()?.takeIf { it.isNotBlank() && it != "kotlin.Unit" }
            ?: "DEX/JAR плагин '${loadedClass.simpleName}' выполнен"

        return PluginExecutionResult(
            success = true,
            output = out,
            logs = bridge.getCollectedLogs()
        )
    }

    // --- 6. HTML5 Mini-App ---

    private fun executeHtmlPlugin(
        plugin: PluginItem,
        code: String,
        bridge: PrimePluginBridge
    ): PluginExecutionResult {
        bridge.showHtml(plugin.effectiveTitle(), code)
        return PluginExecutionResult(
            success = true,
            output = PrimeLocaleManager.getString(
                PrimeApplication.appContext ?: return PluginExecutionResult(true, "HTML5"),
                R.string.plugin_html_launched,
                plugin.effectiveTitle()
            ),
            logs = bridge.getCollectedLogs()
        )
    }

    // --- 7. Real Shell Script Execution (Sandbox + ProcessBuilder) ---

    private fun executeShellPlugin(
        context: Context,
        plugin: PluginItem,
        code: String,
        bridge: PrimePluginBridge,
        event: PluginEventContext
    ): PluginExecutionResult {
        if (!plugin.permissions.contains(PluginPermission.SHELL)) {
            return PluginExecutionResult(
                success = false,
                error = "Для запуска .sh скриптов включите разрешение «Оболочка (Shell)» в настройках плагина."
            )
        }
        val sandboxDir = PluginSandbox.getSandboxDir(context, plugin.id)
        val scriptFile = File(sandboxDir, "script.sh")
        scriptFile.writeText(code.replace("\r\n", "\n"), Charsets.UTF_8)

        val pb = ProcessBuilder("/system/bin/sh", scriptFile.absolutePath)
            .directory(sandboxDir)
            .redirectErrorStream(true)
        val env = pb.environment()
        env["PRIME_ARGS"] = event.args
        env["PRIME_HOOK"] = event.hook
        env["PRIME_COMMAND"] = event.command
        env["PRIME_CHAT_ADDRESS"] = event.chatAddress
        env["PRIME_CHAT_NAME"] = event.chatName
        env["PRIME_USER"] = ChatHistoryManager.getCurrentUser(context)

        val process = pb.start()
        val finished = process.waitFor(10, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            return PluginExecutionResult(
                success = false,
                error = "Таймаут выполнения Shell-скрипта (10 сек)"
            )
        }
        val out = process.inputStream.bufferedReader().use { it.readText() }.trim()
        val exitCode = process.exitValue()
        if (out.isNotBlank()) bridge.log(out)

        return PluginExecutionResult(
            success = exitCode == 0,
            output = out.ifBlank { "Exit code: $exitCode" },
            error = if (exitCode != 0) "Exit code $exitCode: $out" else "",
            logs = bridge.getCollectedLogs()
        )
    }

    // --- 8. JSON Declarative Rules & Commands ---

    private fun executeJsonPlugin(
        plugin: PluginItem,
        code: String,
        bridge: PrimePluginBridge,
        event: PluginEventContext
    ): PluginExecutionResult {
        val json = JSONObject(code)
        val outputs = mutableListOf<String>()

        fun applyActionObj(obj: JSONObject) {
            obj.optString("toast").takeIf { it.isNotBlank() }?.let {
                bridge.toast(it); outputs.add(it)
            }
            obj.optString("notify").takeIf { it.isNotBlank() }?.let {
                bridge.notify(plugin.effectiveTitle(), it); outputs.add(it)
            }
            obj.optString("message").takeIf { it.isNotBlank() }?.let {
                bridge.toast(it); outputs.add(it)
            }
            obj.optString("reply").takeIf { it.isNotBlank() }?.let {
                bridge.setReplyText(it); outputs.add(it)
            }
            obj.optString("insert").takeIf { it.isNotBlank() }?.let {
                bridge.setInsertText(it); outputs.add(it)
            }
            val color = obj.optString("accent").ifBlank { obj.optString("color") }
            if (color.isNotBlank()) {
                bridge.setAccentColor(color)
                outputs.add("Акцент: $color")
            }
            when (obj.optString("open").ifBlank { obj.optString("action") }.lowercase(Locale.US)) {
                "settings", "open_settings" -> { bridge.openSettings(); outputs.add("Открыты Настройки") }
                "search", "open_search" -> { bridge.openSearch(); outputs.add("Открыт Поиск") }
                "player", "media_player", "open_media_player" -> { bridge.openMediaPlayer(); outputs.add("Открыт Медиаплеер") }
                "wallpaper", "open_wallpaper" -> { bridge.openWallpaperEditor(); outputs.add("Открыт Редактор обоев") }
                "profile", "open_profile" -> { bridge.openProfile(); outputs.add("Открыт Профиль") }
                "ai", "open_ai" -> { bridge.openAiChat(); outputs.add("Открыт AI-чат") }
                "plugins", "open_plugins" -> { bridge.openPluginsSettings(); outputs.add("Открыты Плагины") }
                "downloads", "open_downloads" -> { bridge.openDownloads(); outputs.add("Открыты Загрузки") }
            }
            obj.optString("banner").takeIf { it.isNotBlank() }?.let { txt ->
                bridge.attachBanner(plugin.effectiveTitle(), txt, obj.optString("bannerPosition", "bottom"))
                outputs.add(txt)
            }
            obj.optString("httpGet").takeIf { it.isNotBlank() }?.let { url ->
                val resp = bridge.httpGet(url)
                if (resp.isNotBlank()) outputs.add(resp.take(300))
            }
        }

        val ruleTargetText = when (event.hook) {
            PluginHook.ON_MESSAGE -> event.messageText
            PluginHook.ON_SCREEN_OPEN -> event.screen.ifBlank { event.args }
            PluginHook.ON_SEARCH -> event.args
            PluginHook.ON_MEDIA_PLAY -> event.args
            PluginHook.ON_THEME_CHANGED -> event.args
            PluginHook.ON_FILE_OPEN -> event.args
            PluginHook.ON_APP_FOREGROUND -> event.screen.ifBlank { "foreground" }
            else -> ""
        }

        if (event.hook == PluginHook.ON_COMMAND && event.command.isNotBlank()) {
            val cmdsObj = json.optJSONObject("commands")
            val cmdCfg = cmdsObj?.optJSONObject(event.command)
                ?: cmdsObj?.optJSONObject(event.command.removePrefix("/"))
            if (cmdCfg != null) {
                applyActionObj(cmdCfg)
            }
        } else if (ruleTargetText.isNotBlank()) {
            val rules: JSONArray? = json.optJSONArray("rules")
            if (rules != null) {
                for (i in 0 until rules.length()) {
                    val rule = rules.optJSONObject(i) ?: continue
                    val ruleHook = rule.optString("hook", "").trim()
                    if (ruleHook.isNotBlank()) {
                        val normalizedRuleHook = PluginHook.normalize(ruleHook)
                        if (normalizedRuleHook != null && normalizedRuleHook != event.hook) continue
                    }
                    val trigger = rule.optString("trigger", "contains").lowercase(Locale.US)
                    val pattern = rule.optString("pattern", "")
                    if (pattern.isBlank()) continue
                    val matched = when (trigger) {
                        "equals" -> ruleTargetText.equals(pattern, ignoreCase = true)
                        "startswith" -> ruleTargetText.startsWith(pattern, ignoreCase = true)
                        "regex" -> Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(ruleTargetText)
                        else -> ruleTargetText.contains(pattern, ignoreCase = true)
                    }
                    if (matched) {
                        applyActionObj(rule)
                        val autoReply = rule.optString("autoReply", rule.optString("reply", ""))
                        if (autoReply.isNotBlank() && event.chatAddress.isNotBlank()) {
                            bridge.sendMessage(event.chatAddress, autoReply)
                        }
                    }
                }
            }
        } else {
            applyActionObj(json)
            json.optJSONArray("actions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { applyActionObj(it) }
                }
            }
            if (outputs.isEmpty()) {
                val cmdsObj = json.optJSONObject("commands")
                if (cmdsObj != null) {
                    val firstKey = cmdsObj.keys().asSequence().firstOrNull()
                    if (firstKey != null) {
                        cmdsObj.optJSONObject(firstKey)?.let { applyActionObj(it) }
                    }
                }
            }
        }

        return PluginExecutionResult(
            success = true,
            output = outputs.joinToString("\n").ifBlank { "JSON-плагин выполнен" },
            logs = bridge.getCollectedLogs()
        )
    }
}
