package com.messenger.prime

import bsh.Interpreter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue
import org.luaj.vm2.lib.jse.JsePlatform

class PluginSystemTest {

    @Test
    fun manifestParser_parsesJsAndPythonAndLuaHeaderAnnotations() {
        val jsCode = """
            // @name Weather Helper
            // @version 2.1
            // @author Alice
            // @description Fetches weather summary
            // @command /weather, forecast
            // @hook onCommand, onMessage
            // @permissions ui, network
            function onCommand(ctx) { return "ok"; }
        """.trimIndent()

        val jsMeta = PluginManifestParser.parseFromCode("weather.js", "JS", jsCode)
        assertEquals("Weather Helper", jsMeta.displayName)
        assertEquals("2.1", jsMeta.version)
        assertEquals("Alice", jsMeta.author)
        assertEquals(listOf("/weather", "/forecast"), jsMeta.commands)
        assertTrue(jsMeta.hooks.contains(PluginHook.ON_COMMAND))
        assertTrue(jsMeta.hooks.contains(PluginHook.ON_MESSAGE))
        assertEquals(setOf(PluginPermission.UI, PluginPermission.NETWORK), jsMeta.permissions)

        val pyCode = """
            # @name Text Helper
            # @command /upper
            def on_outgoing_message(ctx):
                return ctx.get("messageText", "").upper()
        """.trimIndent()
        val pyMeta = PluginManifestParser.parseFromCode("helper.py", "Python", pyCode)
        assertEquals("Text Helper", pyMeta.displayName)
        assertEquals(listOf("/upper"), pyMeta.commands)
        assertTrue(pyMeta.hooks.contains(PluginHook.ON_COMMAND))
        assertTrue(pyMeta.hooks.contains(PluginHook.ON_OUTGOING_MESSAGE))
    }

    @Test
    fun manifestParser_parsesJsonPluginManifestAndRules() {
        val jsonCode = """
            {
              "name": "Quick Rules",
              "version": "1.2",
              "permissions": ["ui", "chats_read"],
              "commands": {
                "/ping": { "reply": "Pong" }
              },
              "rules": [
                { "trigger": "contains", "pattern": "#status", "notify": "Matched" }
              ]
            }
        """.trimIndent()

        val meta = PluginManifestParser.parseFromCode("rules.json", "JSON", jsonCode)
        assertEquals("Quick Rules", meta.displayName)
        assertEquals("1.2", meta.version)
        assertEquals(listOf("/ping"), meta.commands)
        assertTrue(meta.hooks.contains(PluginHook.ON_MESSAGE))
        assertEquals(setOf(PluginPermission.UI, PluginPermission.CHATS_READ), meta.permissions)
    }

    @Test
    fun manifestParser_parsesAppWideHooksAndPermissions() {
        val jsCode = """
            // @name Global Watcher
            // @hook onAppForeground, onScreenOpen, onMediaPlay, onThemeChanged, onSearch, onFileOpen
            // @permissions ui, device
            function onScreenOpen(ctx) { return ctx.screen; }
        """.trimIndent()

        val meta = PluginManifestParser.parseFromCode("watcher.js", "JS", jsCode)
        assertEquals("Global Watcher", meta.displayName)
        assertTrue(meta.hooks.contains(PluginHook.ON_APP_FOREGROUND))
        assertTrue(meta.hooks.contains(PluginHook.ON_SCREEN_OPEN))
        assertTrue(meta.hooks.contains(PluginHook.ON_MEDIA_PLAY))
        assertTrue(meta.hooks.contains(PluginHook.ON_THEME_CHANGED))
        assertTrue(meta.hooks.contains(PluginHook.ON_SEARCH))
        assertTrue(meta.hooks.contains(PluginHook.ON_FILE_OPEN))
        assertEquals(setOf(PluginPermission.UI, PluginPermission.DEVICE), meta.permissions)

        val autoPy = """
            def on_media_play(ctx):
                return ctx.get("args", "")
            def on_search(ctx):
                return ctx.get("screen", "")
        """.trimIndent()
        val autoMeta = PluginManifestParser.parseFromCode("auto.py", "Python", autoPy)
        assertTrue(autoMeta.hooks.contains(PluginHook.ON_MEDIA_PLAY))
        assertTrue(autoMeta.hooks.contains(PluginHook.ON_SEARCH))
    }

    @Test
    fun pluginManager_detectsSupportedFilesAndTypes() {
        assertTrue(PluginManager.isPluginFileName("bot.lua"))
        assertTrue(PluginManager.isPluginFileName("tool.py"))
        assertTrue(PluginManager.isPluginFileName("classes.dex"))
        assertTrue(PluginManager.isPluginFileName("bundle.primeplugin"))
        assertFalse(PluginManager.isPluginFileName("photo.png"))

        assertEquals("Python", PluginManager.detectTypeFromContent("def main():\n    return 1").first)
        assertEquals("JSON", PluginManager.detectTypeFromContent("{\"name\": \"a\"}").first)
        assertEquals("HTML", PluginManager.detectTypeFromContent("<!DOCTYPE html><html></html>").first)
    }

    @Test
    fun pythonEngine_dispatchesAppWideScreenAndSearchHooks() {
        val code = """
            def on_screen_open(ctx):
                return f"screen:{ctx.get('screen', '')}"
            def on_search(ctx):
                return f"search:{ctx.get('args', '')}@{ctx.get('screen', '')}"
        """.trimIndent()

        val (screenRes, _) = PluginPythonEngine.execute(
            code,
            bridge = null,
            event = PluginEventContext(hook = PluginHook.ON_SCREEN_OPEN, screen = "SearchHubActivity")
        )
        assertEquals("screen:SearchHubActivity", screenRes)

        val (searchRes, _) = PluginPythonEngine.execute(
            code,
            bridge = null,
            event = PluginEventContext(hook = PluginHook.ON_SEARCH, args = "prime", screen = "ChatListActivity")
        )
        assertEquals("search:prime@ChatListActivity", searchRes)
    }

    @Test
    fun pythonEngine_executesFunctionsFStringsJsonMathAndHooks() {
        val code = """
            import json
            import math

            def on_command(ctx):
                nums = [1, 2, 3, 4]
                sq = int(math.sqrt(16))
                payload = json.dumps({"sum": sum(nums), "sq": sq, "arg": ctx.get("args", "")})
                print(f"ok:{sq}")
                return payload
        """.trimIndent()

        val event = PluginEventContext(
            hook = PluginHook.ON_COMMAND,
            command = "/test",
            args = "hello"
        )
        val (result, prints) = PluginPythonEngine.execute(code, bridge = null, event = event)
        assertEquals(listOf("ok:4"), prints)
        assertNotNull(result)
        val resultStr = result.toString()
        assertTrue(resultStr.contains("\"sum\":10") || resultStr.contains("\"sum\": 10"))
        assertTrue(resultStr.contains("\"sq\":4") || resultStr.contains("\"sq\": 4"))
        assertTrue(resultStr.contains("hello"))
    }

    @Test
    fun pythonEngine_handlesLoopsExceptionsAndStepLimit() {
        val loopCode = """
            total = 0
            for i in range(1, 6):
                total += i
            try:
                x = 1 / 0
            except:
                total += 100
            total
        """.trimIndent()
        val (res, _) = PluginPythonEngine.execute(loopCode)
        assertEquals(115L, res)

        var caughtLimit = false
        try {
            PluginPythonEngine.execute("while True:\n    pass")
        } catch (e: PluginPythonEngine.PyException) {
            caughtLimit = e.message?.contains("step limit", ignoreCase = true) == true
        }
        assertTrue(caughtLimit)
    }

    @Test
    fun luaEngine_executesFunctionsAndCommandHook() {
        val globals = JsePlatform.standardGlobals()
        val luaCode = """
            function onCommand(ctx)
              local name = (ctx and ctx.args) or "world"
              return "hello " .. string.upper(name)
            end
        """.trimIndent()

        globals.load(luaCode, "test.lua").call()
        val fn = globals.get("onCommand")
        assertTrue(fn.isfunction())

        val ctxTable = LuaTable().apply {
            set("command", LuaValue.valueOf("/greet"))
            set("args", LuaValue.valueOf("prime"))
        }
        val ret = fn.call(ctxTable)
        assertEquals("hello PRIME", ret.tojstring())
    }

    @Test
    fun beanShellEngine_executesJavaClassAndMethod() {
        val interp = Interpreter()
        val javaCode = """
            public class DemoPlugin {
                public String run(String arg) {
                    return "bsh:" + arg.toUpperCase();
                }
            }
            new DemoPlugin().run("prime");
        """.trimIndent()

        val result = interp.eval(javaCode)
        assertEquals("bsh:PRIME", result?.toString())
    }
}
