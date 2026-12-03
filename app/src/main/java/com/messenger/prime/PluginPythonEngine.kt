package com.messenger.prime

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

/**
 * Real lightweight Python 3 core interpreter implemented in pure Kotlin.
 * Supports variables, numbers, strings, f-strings, lists, dicts, tuples, slicing,
 * control flow (if/elif/else, while, for, break, continue, try/except),
 * functions (def/return, lambda), builtins, and modules (prime, json, math, re, random, time).
 */
object PluginPythonEngine {

    class PyException(message: String, val line: Int = 0) : RuntimeException(
        if (line > 0) "Line $line: $message" else message
    )

    private class ReturnSignal(val value: Any?) : RuntimeException(null, null, false, false)
    private class BreakSignal : RuntimeException(null, null, false, false)
    private class ContinueSignal : RuntimeException(null, null, false, false)

    private enum class TokType {
        INT, FLOAT, STRING, FSTRING, IDENT, KEYWORD, OP, NEWLINE, INDENT, DEDENT, EOF
    }

    private data class Tok(val type: TokType, val text: String, val line: Int)

    private val KEYWORDS = setOf(
        "False", "True", "None", "and", "or", "not", "in", "is",
        "if", "elif", "else", "while", "for", "def", "return",
        "break", "continue", "pass", "try", "except", "import", "from", "as", "lambda", "raise", "global"
    )

    fun execute(
        code: String,
        bridge: PrimePluginBridge? = null,
        event: PluginEventContext = PluginEventContext()
    ): Pair<Any?, List<String>> {
        val tokens = tokenize(code)
        val stmts = Parser(tokens).parseProgram()
        val prints = mutableListOf<String>()
        val interp = Interpreter(bridge, prints)
        val rootEnv = interp.globalEnv

        // Standard bindings
        rootEnv.define("args", event.args)
        if (event.hook != "manual") {
            rootEnv.define("ctx", event.toMap().toMutableMap<Any?, Any?>())
        }

        var lastResult: Any? = null
        for (stmt in stmts) {
            lastResult = interp.execStmt(stmt, rootEnv)
        }

        // Dispatch hook function if event hook is active and corresponding function exists
        val hookCandidates = when (event.hook) {
            PluginHook.ON_COMMAND -> listOf("on_command", "onCommand")
            PluginHook.ON_MESSAGE -> listOf("on_message", "onMessage")
            PluginHook.ON_OUTGOING_MESSAGE -> listOf("on_outgoing_message", "onOutgoingMessage")
            PluginHook.ON_CHAT_OPEN -> listOf("on_chat_open", "onChatOpen")
            PluginHook.ON_PEER_CONNECTED -> listOf("on_peer_connected", "onPeerConnected")
            PluginHook.ON_APP_FOREGROUND -> listOf("on_app_foreground", "onAppForeground")
            PluginHook.ON_SCREEN_OPEN -> listOf("on_screen_open", "onScreenOpen")
            PluginHook.ON_MEDIA_PLAY -> listOf("on_media_play", "onMediaPlay")
            PluginHook.ON_THEME_CHANGED -> listOf("on_theme_changed", "onThemeChanged")
            PluginHook.ON_SEARCH -> listOf("on_search", "onSearch")
            PluginHook.ON_FILE_OPEN -> listOf("on_file_open", "onFileOpen")
            PluginHook.ON_LOAD -> listOf("on_load", "onLoad")
            else -> listOf("main", "on_execute", "onExecute")
        }

        for (fnName in hookCandidates) {
            val fn = rootEnv.getOrNull(fnName)
            if (fn is PyCallable) {
                val callArgs: List<Any?> = when {
                    fnName == "main" || fnName == "on_execute" || fnName == "onExecute" -> {
                        if (fn.arity() == 0) emptyList() else listOf(event.args)
                    }
                    else -> listOf(event.toMap().toMutableMap<Any?, Any?>())
                }
                lastResult = fn.call(interp, callArgs, 0)
                break
            }
        }

        return lastResult to prints
    }

    fun formatValue(v: Any?): String = when (v) {
        null -> "None"
        is Boolean -> if (v) "True" else "False"
        is List<*> -> "[${v.joinToString(", ") { formatValue(it) }}]"
        is PyTuple -> "(${v.items.joinToString(", ") { formatValue(it) }})"
        is Map<*, *> -> "{${v.entries.joinToString(", ") { "${formatValue(it.key)}: ${formatValue(it.value)}" }}}"
        else -> v.toString()
    }

    // --- Lexer ---

    private fun tokenize(src: String): List<Tok> {
        val out = mutableListOf<Tok>()
        val indentStack = ArrayDeque<Int>().apply { addLast(0) }
        val lines = src.replace("\r\n", "\n").replace("\r", "\n").split('\n')
        var parenDepth = 0
        var iLine = 0

        while (iLine < lines.size) {
            val rawLine = lines[iLine]
            val lineNum = iLine + 1
            var pos = 0

            // Count leading spaces/tabs only when not inside ()[]{}
            if (parenDepth == 0) {
                var indent = 0
                while (pos < rawLine.length && (rawLine[pos] == ' ' || rawLine[pos] == '\t')) {
                    indent += if (rawLine[pos] == '\t') 4 else 1
                    pos++
                }
                // Blank or comment-only line
                if (pos >= rawLine.length || rawLine[pos] == '#') {
                    iLine++
                    continue
                }
                val curIndent = indentStack.last()
                if (indent > curIndent) {
                    indentStack.addLast(indent)
                    out.add(Tok(TokType.INDENT, "", lineNum))
                } else if (indent < curIndent) {
                    while (indentStack.size > 1 && indentStack.last() > indent) {
                        indentStack.removeLast()
                        out.add(Tok(TokType.DEDENT, "", lineNum))
                    }
                    if (indentStack.last() != indent) {
                        throw PyException("IndentationError", lineNum)
                    }
                }
            }

            while (pos < rawLine.length) {
                val c = rawLine[pos]
                if (c == ' ' || c == '\t') {
                    pos++
                    continue
                }
                if (c == '#') {
                    break
                }

                // Prefix strings f"...", r"...", b"..."
                if ((c == 'f' || c == 'F' || c == 'r' || c == 'R') &&
                    pos + 1 < rawLine.length && (rawLine[pos + 1] == '"' || rawLine[pos + 1] == '\'')
                ) {
                    val isF = c == 'f' || c == 'F'
                    val isR = c == 'r' || c == 'R'
                    pos++
                    val (strVal, nextPos, nextLine) = readStringLiteral(lines, iLine, pos, isR)
                    iLine = nextLine
                    pos = nextPos
                    out.add(Tok(if (isF) TokType.FSTRING else TokType.STRING, strVal, lineNum))
                    if (iLine + 1 != lineNum) break
                    continue
                }

                if (c == '"' || c == '\'') {
                    val (strVal, nextPos, nextLine) = readStringLiteral(lines, iLine, pos, false)
                    iLine = nextLine
                    pos = nextPos
                    out.add(Tok(TokType.STRING, strVal, lineNum))
                    if (iLine + 1 != lineNum) break
                    continue
                }

                if (c.isDigit() || (c == '.' && pos + 1 < rawLine.length && rawLine[pos + 1].isDigit())) {
                    val start = pos
                    var isFloat = false
                    if (c == '0' && pos + 1 < rawLine.length && (rawLine[pos + 1] == 'x' || rawLine[pos + 1] == 'X')) {
                        pos += 2
                        while (pos < rawLine.length && (rawLine[pos].isDigit() || rawLine[pos] in 'a'..'f' || rawLine[pos] in 'A'..'F' || rawLine[pos] == '_')) pos++
                        val hexStr = rawLine.substring(start + 2, pos).replace("_", "")
                        out.add(Tok(TokType.INT, hexStr.toLong(16).toString(), lineNum))
                        continue
                    }
                    while (pos < rawLine.length && (rawLine[pos].isDigit() || rawLine[pos] == '_')) pos++
                    if (pos < rawLine.length && rawLine[pos] == '.') {
                        isFloat = true
                        pos++
                        while (pos < rawLine.length && (rawLine[pos].isDigit() || rawLine[pos] == '_')) pos++
                    }
                    if (pos < rawLine.length && (rawLine[pos] == 'e' || rawLine[pos] == 'E')) {
                        isFloat = true
                        pos++
                        if (pos < rawLine.length && (rawLine[pos] == '+' || rawLine[pos] == '-')) pos++
                        while (pos < rawLine.length && rawLine[pos].isDigit()) pos++
                    }
                    val numStr = rawLine.substring(start, pos).replace("_", "")
                    out.add(Tok(if (isFloat) TokType.FLOAT else TokType.INT, numStr, lineNum))
                    continue
                }

                if (c.isLetter() || c == '_') {
                    val start = pos
                    while (pos < rawLine.length && (rawLine[pos].isLetterOrDigit() || rawLine[pos] == '_')) pos++
                    val word = rawLine.substring(start, pos)
                    out.add(Tok(if (word in KEYWORDS) TokType.KEYWORD else TokType.IDENT, word, lineNum))
                    continue
                }

                // Multi-char operators
                val two = if (pos + 1 < rawLine.length) rawLine.substring(pos, pos + 2) else ""
                if (two in setOf("**", "//", "==", "!=", "<=", ">=", "+=", "-=", "*=", "/=", "%=", "->")) {
                    out.add(Tok(TokType.OP, two, lineNum))
                    pos += 2
                    continue
                }

                if (c == '(' || c == '[' || c == '{') parenDepth++
                if (c == ')' || c == ']' || c == '}') parenDepth = (parenDepth - 1).coerceAtLeast(0)
                out.add(Tok(TokType.OP, c.toString(), lineNum))
                pos++
            }

            if (parenDepth == 0 && out.isNotEmpty() && out.last().type != TokType.NEWLINE && out.last().type != TokType.INDENT) {
                out.add(Tok(TokType.NEWLINE, "\n", lineNum))
            }
            iLine++
        }

        if (out.isNotEmpty() && out.last().type != TokType.NEWLINE && out.last().type != TokType.DEDENT) {
            out.add(Tok(TokType.NEWLINE, "\n", lines.size))
        }
        while (indentStack.size > 1) {
            indentStack.removeLast()
            out.add(Tok(TokType.DEDENT, "", lines.size))
        }
        out.add(Tok(TokType.EOF, "", lines.size))
        return out
    }

    private fun readStringLiteral(
        lines: List<String>,
        startLine: Int,
        startPos: Int,
        isRaw: Boolean
    ): Triple<String, Int, Int> {
        val quote = lines[startLine][startPos]
        val isTriple = startPos + 2 < lines[startLine].length &&
            lines[startLine][startPos + 1] == quote &&
            lines[startLine][startPos + 2] == quote

        if (!isTriple) {
            val line = lines[startLine]
            var pos = startPos + 1
            val sb = StringBuilder()
            while (pos < line.length) {
                val ch = line[pos]
                if (ch == '\\' && !isRaw && pos + 1 < line.length) {
                    pos++
                    when (val esc = line[pos]) {
                        'n' -> sb.append('\n')
                        't' -> sb.append('\t')
                        'r' -> sb.append('\r')
                        '\\' -> sb.append('\\')
                        '\'' -> sb.append('\'')
                        '"' -> sb.append('"')
                        else -> sb.append('\\').append(esc)
                    }
                    pos++
                    continue
                }
                if (ch == quote) {
                    return Triple(sb.toString(), pos + 1, startLine)
                }
                sb.append(ch)
                pos++
            }
            throw PyException("Unterminated string literal", startLine + 1)
        } else {
            var lineIdx = startLine
            var pos = startPos + 3
            val sb = StringBuilder()
            while (lineIdx < lines.size) {
                val line = lines[lineIdx]
                while (pos < line.length) {
                    if (pos + 2 < line.length && line[pos] == quote && line[pos + 1] == quote && line[pos + 2] == quote) {
                        return Triple(sb.toString(), pos + 3, lineIdx)
                    }
                    sb.append(line[pos])
                    pos++
                }
                sb.append('\n')
                lineIdx++
                pos = 0
            }
            throw PyException("Unterminated triple-quoted string", startLine + 1)
        }
    }

    // --- AST ---

    private sealed class Stmt(val line: Int)
    private class ExprStmt(val expr: Expr, line: Int) : Stmt(line)
    private class AssignStmt(val target: Expr, val op: String, val value: Expr, line: Int) : Stmt(line)
    private class UnpackAssignStmt(val names: List<String>, val value: Expr, line: Int) : Stmt(line)
    private class IfStmt(val branches: List<Pair<Expr, List<Stmt>>>, val elseBody: List<Stmt>?, line: Int) : Stmt(line)
    private class WhileStmt(val cond: Expr, val body: List<Stmt>, line: Int) : Stmt(line)
    private class ForStmt(val varNames: List<String>, val iter: Expr, val body: List<Stmt>, line: Int) : Stmt(line)
    private class DefStmt(val name: String, val params: List<Pair<String, Expr?>>, val body: List<Stmt>, line: Int) : Stmt(line)
    private class ReturnStmt(val value: Expr?, line: Int) : Stmt(line)
    private class BreakStmt(line: Int) : Stmt(line)
    private class ContinueStmt(line: Int) : Stmt(line)
    private class PassStmt(line: Int) : Stmt(line)
    private class TryStmt(val tryBody: List<Stmt>, val exceptVar: String?, val exceptBody: List<Stmt>, line: Int) : Stmt(line)
    private class ImportStmt(val moduleName: String, val alias: String?, val items: List<Pair<String, String?>>?, line: Int) : Stmt(line)
    private class RaiseStmt(val value: Expr?, line: Int) : Stmt(line)

    private sealed class Expr(val line: Int)
    private class LiteralExpr(val value: Any?, line: Int) : Expr(line)
    private class FStringExpr(val template: String, line: Int) : Expr(line)
    private class VarExpr(val name: String, line: Int) : Expr(line)
    private class ListExpr(val items: List<Expr>, line: Int) : Expr(line)
    private class TupleExpr(val items: List<Expr>, line: Int) : Expr(line)
    private class DictExpr(val entries: List<Pair<Expr, Expr>>, line: Int) : Expr(line)
    private class UnaryExpr(val op: String, val right: Expr, line: Int) : Expr(line)
    private class BinaryExpr(val left: Expr, val op: String, val right: Expr, line: Int) : Expr(line)
    private class TernaryExpr(val trueExpr: Expr, val cond: Expr, val falseExpr: Expr, line: Int) : Expr(line)
    private class CallExpr(val callee: Expr, val args: List<Pair<String?, Expr>>, line: Int) : Expr(line)
    private class AttrExpr(val obj: Expr, val attr: String, line: Int) : Expr(line)
    private class IndexExpr(val obj: Expr, val index: Expr, line: Int) : Expr(line)
    private class SliceExpr(val obj: Expr, val start: Expr?, val end: Expr?, val step: Expr?, line: Int) : Expr(line)
    private class LambdaExpr(val params: List<String>, val body: Expr, line: Int) : Expr(line)

    // --- Parser ---

    private class Parser(private val tokens: List<Tok>) {
        private var pos = 0

        private fun peek(offset: Int = 0): Tok = tokens.getOrElse(pos + offset) { tokens.last() }
        private fun advance(): Tok = tokens[pos++]
        private fun match(type: TokType, text: String? = null): Boolean {
            val t = peek()
            if (t.type == type && (text == null || t.text == text)) {
                pos++
                return true
            }
            return false
        }
        private fun check(type: TokType, text: String? = null): Boolean {
            val t = peek()
            return t.type == type && (text == null || t.text == text)
        }
        private fun expect(type: TokType, text: String? = null): Tok {
            val t = peek()
            if (t.type == type && (text == null || t.text == text)) {
                pos++
                return t
            }
            throw PyException("SyntaxError: expected ${text ?: type.name}, got '${t.text}'", t.line)
        }

        fun parseProgram(): List<Stmt> {
            val list = mutableListOf<Stmt>()
            while (!check(TokType.EOF)) {
                if (match(TokType.NEWLINE)) continue
                list.add(parseStmt())
            }
            return list
        }

        private fun parseBlock(): List<Stmt> {
            expect(TokType.OP, ":")
            if (!check(TokType.NEWLINE)) {
                // Single-line suite: `if x: return 1`
                val single = parseSimpleStmt()
                match(TokType.NEWLINE)
                return listOf(single)
            }
            expect(TokType.NEWLINE)
            expect(TokType.INDENT)
            val body = mutableListOf<Stmt>()
            while (!check(TokType.DEDENT) && !check(TokType.EOF)) {
                if (match(TokType.NEWLINE)) continue
                body.add(parseStmt())
            }
            match(TokType.DEDENT)
            return body
        }

        private fun parseStmt(): Stmt {
            val t = peek()
            if (t.type == TokType.KEYWORD) {
                when (t.text) {
                    "if" -> return parseIf()
                    "while" -> return parseWhile()
                    "for" -> return parseFor()
                    "def" -> return parseDef()
                    "try" -> return parseTry()
                }
            }
            val stmt = parseSimpleStmt()
            if (!check(TokType.EOF) && !check(TokType.DEDENT)) {
                match(TokType.NEWLINE)
            }
            return stmt
        }

        private fun parseSimpleStmt(): Stmt {
            val t = peek()
            if (t.type == TokType.KEYWORD) {
                when (t.text) {
                    "return" -> {
                        advance()
                        val expr = if (check(TokType.NEWLINE) || check(TokType.EOF) || check(TokType.DEDENT)) null else parseExpr()
                        return ReturnStmt(expr, t.line)
                    }
                    "break" -> { advance(); return BreakStmt(t.line) }
                    "continue" -> { advance(); return ContinueStmt(t.line) }
                    "pass" -> { advance(); return PassStmt(t.line) }
                    "global" -> {
                        advance()
                        while (!check(TokType.NEWLINE) && !check(TokType.EOF)) advance()
                        return PassStmt(t.line)
                    }
                    "raise" -> {
                        advance()
                        val expr = if (check(TokType.NEWLINE) || check(TokType.EOF)) null else parseExpr()
                        return RaiseStmt(expr, t.line)
                    }
                    "import" -> return parseImport()
                    "from" -> return parseFromImport()
                }
            }

            // Check tuple unpacking `a, b = expr`
            if (t.type == TokType.IDENT && peek(1).type == TokType.OP && peek(1).text == ",") {
                val save = pos
                val names = mutableListOf<String>()
                var ok = true
                while (true) {
                    if (peek().type != TokType.IDENT) { ok = false; break }
                    names.add(advance().text)
                    if (match(TokType.OP, ",")) continue
                    break
                }
                if (ok && match(TokType.OP, "=")) {
                    val valExpr = parseExpr()
                    return UnpackAssignStmt(names, valExpr, t.line)
                }
                pos = save
            }

            val expr = parseExpr()
            val next = peek()
            if (next.type == TokType.OP && next.text in setOf("=", "+=", "-=", "*=", "/=", "%=")) {
                val op = advance().text
                val rhs = parseExpr()
                return AssignStmt(expr, op, rhs, t.line)
            }
            return ExprStmt(expr, t.line)
        }

        private fun parseIf(): Stmt {
            val line = expect(TokType.KEYWORD, "if").line
            val branches = mutableListOf<Pair<Expr, List<Stmt>>>()
            val cond = parseExpr()
            val body = parseBlock()
            branches.add(cond to body)
            while (match(TokType.KEYWORD, "elif")) {
                val c = parseExpr()
                val b = parseBlock()
                branches.add(c to b)
            }
            val elseBody = if (match(TokType.KEYWORD, "else")) parseBlock() else null
            return IfStmt(branches, elseBody, line)
        }

        private fun parseWhile(): Stmt {
            val line = expect(TokType.KEYWORD, "while").line
            val cond = parseExpr()
            val body = parseBlock()
            return WhileStmt(cond, body, line)
        }

        private fun parseFor(): Stmt {
            val line = expect(TokType.KEYWORD, "for").line
            val vars = mutableListOf<String>()
            vars.add(expect(TokType.IDENT).text)
            while (match(TokType.OP, ",")) {
                vars.add(expect(TokType.IDENT).text)
            }
            expect(TokType.KEYWORD, "in")
            val iter = parseExpr()
            val body = parseBlock()
            return ForStmt(vars, iter, body, line)
        }

        private fun parseDef(): Stmt {
            val line = expect(TokType.KEYWORD, "def").line
            val name = expect(TokType.IDENT).text
            expect(TokType.OP, "(")
            val params = mutableListOf<Pair<String, Expr?>>()
            if (!check(TokType.OP, ")")) {
                while (true) {
                    val pName = expect(TokType.IDENT).text
                    val defVal = if (match(TokType.OP, "=")) parseExpr() else null
                    params.add(pName to defVal)
                    if (!match(TokType.OP, ",")) break
                }
            }
            expect(TokType.OP, ")")
            val body = parseBlock()
            return DefStmt(name, params, body, line)
        }

        private fun parseTry(): Stmt {
            val line = expect(TokType.KEYWORD, "try").line
            val tryBody = parseBlock()
            expect(TokType.KEYWORD, "except")
            var exceptVar: String? = null
            if (!check(TokType.OP, ":")) {
                // optional Exception [as e]
                parseExpr()
                if (match(TokType.KEYWORD, "as")) {
                    exceptVar = expect(TokType.IDENT).text
                }
            }
            val exceptBody = parseBlock()
            return TryStmt(tryBody, exceptVar, exceptBody, line)
        }

        private fun parseImport(): Stmt {
            val line = expect(TokType.KEYWORD, "import").line
            val mod = expect(TokType.IDENT).text
            val alias = if (match(TokType.KEYWORD, "as")) expect(TokType.IDENT).text else null
            return ImportStmt(mod, alias, null, line)
        }

        private fun parseFromImport(): Stmt {
            val line = expect(TokType.KEYWORD, "from").line
            val mod = expect(TokType.IDENT).text
            expect(TokType.KEYWORD, "import")
            val items = mutableListOf<Pair<String, String?>>()
            while (true) {
                val item = expect(TokType.IDENT).text
                val alias = if (match(TokType.KEYWORD, "as")) expect(TokType.IDENT).text else null
                items.add(item to alias)
                if (!match(TokType.OP, ",")) break
            }
            return ImportStmt(mod, null, items, line)
        }

        // Expressions
        private fun parseExpr(): Expr {
            if (check(TokType.KEYWORD, "lambda")) {
                val line = advance().line
                val params = mutableListOf<String>()
                if (!check(TokType.OP, ":")) {
                    while (true) {
                        params.add(expect(TokType.IDENT).text)
                        if (!match(TokType.OP, ",")) break
                    }
                }
                expect(TokType.OP, ":")
                return LambdaExpr(params, parseExpr(), line)
            }
            val expr = parseOr()
            if (match(TokType.KEYWORD, "if")) {
                val line = expr.line
                val cond = parseOr()
                expect(TokType.KEYWORD, "else")
                val falseExpr = parseExpr()
                return TernaryExpr(expr, cond, falseExpr, line)
            }
            return expr
        }

        private fun parseOr(): Expr {
            var left = parseAnd()
            while (match(TokType.KEYWORD, "or")) {
                left = BinaryExpr(left, "or", parseAnd(), left.line)
            }
            return left
        }

        private fun parseAnd(): Expr {
            var left = parseNot()
            while (match(TokType.KEYWORD, "and")) {
                left = BinaryExpr(left, "and", parseNot(), left.line)
            }
            return left
        }

        private fun parseNot(): Expr {
            if (match(TokType.KEYWORD, "not")) {
                val line = peek(-1).line
                return UnaryExpr("not", parseNot(), line)
            }
            return parseComparison()
        }

        private fun parseComparison(): Expr {
            var left = parseAddSub()
            while (true) {
                val t = peek()
                val op = when {
                    t.type == TokType.OP && t.text in setOf("==", "!=", "<", "<=", ">", ">=") -> { advance(); t.text }
                    t.type == TokType.KEYWORD && t.text == "in" -> { advance(); "in" }
                    t.type == TokType.KEYWORD && t.text == "not" && peek(1).type == TokType.KEYWORD && peek(1).text == "in" -> {
                        advance(); advance(); "not in"
                    }
                    t.type == TokType.KEYWORD && t.text == "is" -> {
                        advance()
                        if (match(TokType.KEYWORD, "not")) "is not" else "is"
                    }
                    else -> break
                }
                left = BinaryExpr(left, op, parseAddSub(), left.line)
            }
            return left
        }

        private fun parseAddSub(): Expr {
            var left = parseMulDiv()
            while (peek().type == TokType.OP && (peek().text == "+" || peek().text == "-")) {
                val op = advance().text
                left = BinaryExpr(left, op, parseMulDiv(), left.line)
            }
            return left
        }

        private fun parseMulDiv(): Expr {
            var left = parseUnary()
            while (peek().type == TokType.OP && peek().text in setOf("*", "/", "//", "%")) {
                val op = advance().text
                left = BinaryExpr(left, op, parseUnary(), left.line)
            }
            return left
        }

        private fun parseUnary(): Expr {
            val t = peek()
            if (t.type == TokType.OP && (t.text == "-" || t.text == "+")) {
                advance()
                return UnaryExpr(t.text, parseUnary(), t.line)
            }
            return parsePower()
        }

        private fun parsePower(): Expr {
            val left = parsePostfix()
            if (match(TokType.OP, "**")) {
                return BinaryExpr(left, "**", parseUnary(), left.line)
            }
            return left
        }

        private fun parsePostfix(): Expr {
            var expr = parsePrimary()
            while (true) {
                when {
                    match(TokType.OP, "(") -> {
                        val args = mutableListOf<Pair<String?, Expr>>()
                        if (!check(TokType.OP, ")")) {
                            while (true) {
                                if (peek().type == TokType.IDENT && peek(1).type == TokType.OP && peek(1).text == "=") {
                                    val kw = advance().text
                                    advance()
                                    args.add(kw to parseExpr())
                                } else {
                                    args.add(null to parseExpr())
                                }
                                if (!match(TokType.OP, ",")) break
                                if (check(TokType.OP, ")")) break
                            }
                        }
                        expect(TokType.OP, ")")
                        expr = CallExpr(expr, args, expr.line)
                    }
                    match(TokType.OP, ".") -> {
                        val attr = expect(TokType.IDENT).text
                        expr = AttrExpr(expr, attr, expr.line)
                    }
                    match(TokType.OP, "[") -> {
                        var start: Expr? = null
                        if (!check(TokType.OP, ":")) {
                            start = parseExpr()
                        }
                        if (match(TokType.OP, ":")) {
                            val end = if (!check(TokType.OP, ":") && !check(TokType.OP, "]")) parseExpr() else null
                            val step = if (match(TokType.OP, ":")) {
                                if (!check(TokType.OP, "]")) parseExpr() else null
                            } else null
                            expect(TokType.OP, "]")
                            expr = SliceExpr(expr, start, end, step, expr.line)
                        } else {
                            expect(TokType.OP, "]")
                            expr = IndexExpr(expr, start!!, expr.line)
                        }
                    }
                    else -> break
                }
            }
            return expr
        }

        private fun parsePrimary(): Expr {
            val t = peek()
            return when (t.type) {
                TokType.INT -> { advance(); LiteralExpr(t.text.toLong(), t.line) }
                TokType.FLOAT -> { advance(); LiteralExpr(t.text.toDouble(), t.line) }
                TokType.STRING -> { advance(); LiteralExpr(t.text, t.line) }
                TokType.FSTRING -> { advance(); FStringExpr(t.text, t.line) }
                TokType.KEYWORD -> when (t.text) {
                    "True" -> { advance(); LiteralExpr(true, t.line) }
                    "False" -> { advance(); LiteralExpr(false, t.line) }
                    "None" -> { advance(); LiteralExpr(null, t.line) }
                    else -> throw PyException("Unexpected keyword '${t.text}'", t.line)
                }
                TokType.IDENT -> { advance(); VarExpr(t.text, t.line) }
                TokType.OP -> when (t.text) {
                    "(" -> {
                        advance()
                        if (match(TokType.OP, ")")) return TupleExpr(emptyList(), t.line)
                        val first = parseExpr()
                        if (match(TokType.OP, ",")) {
                            val items = mutableListOf(first)
                            if (!check(TokType.OP, ")")) {
                                while (true) {
                                    items.add(parseExpr())
                                    if (!match(TokType.OP, ",")) break
                                    if (check(TokType.OP, ")")) break
                                }
                            }
                            expect(TokType.OP, ")")
                            TupleExpr(items, t.line)
                        } else {
                            expect(TokType.OP, ")")
                            first
                        }
                    }
                    "[" -> {
                        advance()
                        val items = mutableListOf<Expr>()
                        if (!check(TokType.OP, "]")) {
                            while (true) {
                                items.add(parseExpr())
                                if (!match(TokType.OP, ",")) break
                                if (check(TokType.OP, "]")) break
                            }
                        }
                        expect(TokType.OP, "]")
                        ListExpr(items, t.line)
                    }
                    "{" -> {
                        advance()
                        val entries = mutableListOf<Pair<Expr, Expr>>()
                        if (!check(TokType.OP, "}")) {
                            while (true) {
                                val k = parseExpr()
                                expect(TokType.OP, ":")
                                val v = parseExpr()
                                entries.add(k to v)
                                if (!match(TokType.OP, ",")) break
                                if (check(TokType.OP, "}")) break
                            }
                        }
                        expect(TokType.OP, "}")
                        DictExpr(entries, t.line)
                    }
                    else -> throw PyException("Unexpected token '${t.text}'", t.line)
                }
                else -> throw PyException("Unexpected token '${t.text}'", t.line)
            }
        }
    }

    // --- Runtime ---

    private class Env(val parent: Env? = null) {
        private val vars = HashMap<String, Any?>()

        fun define(name: String, value: Any?) {
            vars[name] = value
        }

        fun assign(name: String, value: Any?) {
            vars[name] = value
        }

        fun get(name: String, line: Int): Any? {
            if (vars.containsKey(name)) return vars[name]
            if (parent != null) return parent.get(name, line)
            throw PyException("NameError: name '$name' is not defined", line)
        }

        fun getOrNull(name: String): Any? {
            if (vars.containsKey(name)) return vars[name]
            return parent?.getOrNull(name)
        }

        fun has(name: String): Boolean = vars.containsKey(name) || (parent?.has(name) == true)
    }

    private interface PyCallable {
        fun arity(): Int
        fun call(interp: Interpreter, args: List<Any?>, line: Int): Any?
    }

    private class PyFunction(
        private val params: List<Pair<String, Expr?>>,
        private val body: List<Stmt>,
        private val closure: Env
    ) : PyCallable {
        override fun arity(): Int = params.size
        override fun call(interp: Interpreter, args: List<Any?>, line: Int): Any? {
            val local = Env(closure)
            for (i in params.indices) {
                val (pName, defExpr) = params[i]
                val v = if (i < args.size) args[i] else if (defExpr != null) interp.evalExpr(defExpr, closure) else null
                local.define(pName, v)
            }
            return try {
                for (s in body) interp.execStmt(s, local)
                null
            } catch (ret: ReturnSignal) {
                ret.value
            }
        }
    }

    private class NativeFn(private val arityCount: Int = -1, val fn: (List<Any?>) -> Any?) : PyCallable {
        override fun arity(): Int = arityCount
        override fun call(interp: Interpreter, args: List<Any?>, line: Int): Any? = fn(args)
    }

    private class PyTuple(val items: List<Any?>)

    private class Interpreter(
        private val bridge: PrimePluginBridge?,
        private val prints: MutableList<String>
    ) {
        val globalEnv = Env()
        private var steps = 0
        private val maxSteps = 250_000

        init {
            registerBuiltins()
        }

        private fun step(line: Int) {
            steps++
            if (steps > maxSteps) {
                throw PyException("Execution step limit exceeded ($maxSteps)", line)
            }
        }

        private fun registerBuiltins() {
            globalEnv.define("print", NativeFn { args ->
                val line = args.joinToString(" ") { pyStr(it) }
                prints.add(line)
                bridge?.log(line)
                null
            })
            globalEnv.define("len", NativeFn(1) { args ->
                when (val v = args.firstOrNull()) {
                    is String -> v.length.toLong()
                    is List<*> -> v.size.toLong()
                    is PyTuple -> v.items.size.toLong()
                    is Map<*, *> -> v.size.toLong()
                    else -> throw PyException("TypeError: object has no len()")
                }
            })
            globalEnv.define("str", NativeFn(1) { args -> pyStr(args.firstOrNull()) })
            globalEnv.define("int", NativeFn(1) { args ->
                when (val v = args.firstOrNull()) {
                    is Long -> v
                    is Double -> v.toLong()
                    is Boolean -> if (v) 1L else 0L
                    is String -> v.trim().toLongOrNull() ?: throw PyException("ValueError: invalid int '$v'")
                    else -> 0L
                }
            })
            globalEnv.define("float", NativeFn(1) { args ->
                when (val v = args.firstOrNull()) {
                    is Double -> v
                    is Long -> v.toDouble()
                    is Boolean -> if (v) 1.0 else 0.0
                    is String -> v.trim().toDoubleOrNull() ?: throw PyException("ValueError: invalid float '$v'")
                    else -> 0.0
                }
            })
            globalEnv.define("bool", NativeFn(1) { args -> isTruthy(args.firstOrNull()) })
            globalEnv.define("list", NativeFn { args ->
                val v = args.firstOrNull() ?: return@NativeFn mutableListOf<Any?>()
                toIterable(v, 0).toMutableList()
            })
            globalEnv.define("dict", NativeFn { mutableMapOf<Any?, Any?>() })
            globalEnv.define("range", NativeFn { args ->
                val start: Long
                val end: Long
                val step: Long
                when (args.size) {
                    1 -> { start = 0L; end = toLong(args[0], 0); step = 1L }
                    2 -> { start = toLong(args[0], 0); end = toLong(args[1], 0); step = 1L }
                    else -> { start = toLong(args[0], 0); end = toLong(args[1], 0); step = toLong(args[2], 0) }
                }
                if (step == 0L) throw PyException("ValueError: range() arg 3 must not be zero")
                val res = mutableListOf<Any?>()
                var cur = start
                if (step > 0) {
                    while (cur < end && res.size < 50_000) { res.add(cur); cur += step }
                } else {
                    while (cur > end && res.size < 50_000) { res.add(cur); cur += step }
                }
                res
            })
            globalEnv.define("enumerate", NativeFn { args ->
                val items = toIterable(args.firstOrNull(), 0)
                val offset = if (args.size > 1) toLong(args[1], 0) else 0L
                items.mapIndexed { idx, v -> PyTuple(listOf(idx.toLong() + offset, v)) }.toMutableList()
            })
            globalEnv.define("zip", NativeFn { args ->
                val lists = args.map { toIterable(it, 0) }
                val minLen = lists.minOfOrNull { it.size } ?: 0
                (0 until minLen).map { i -> PyTuple(lists.map { it[i] }) }.toMutableList()
            })
            globalEnv.define("abs", NativeFn(1) { args ->
                when (val v = args.firstOrNull()) {
                    is Long -> kotlin.math.abs(v)
                    is Double -> kotlin.math.abs(v)
                    else -> 0L
                }
            })
            globalEnv.define("min", NativeFn { args ->
                val items = if (args.size == 1 && args[0] is List<*>) (args[0] as List<*>) else args
                items.minWithOrNull { a, b -> comparePy(a, b, 0) }
            })
            globalEnv.define("max", NativeFn { args ->
                val items = if (args.size == 1 && args[0] is List<*>) (args[0] as List<*>) else args
                items.maxWithOrNull { a, b -> comparePy(a, b, 0) }
            })
            globalEnv.define("sum", NativeFn(1) { args ->
                val items = toIterable(args.firstOrNull(), 0)
                var hasFloat = false
                var dSum = 0.0
                var lSum = 0L
                for (it in items) {
                    if (it is Double) { hasFloat = true; dSum += it }
                    else { val l = toLong(it, 0); lSum += l; dSum += l }
                }
                if (hasFloat) dSum else lSum
            })
            globalEnv.define("round", NativeFn { args ->
                val num = toDouble(args.firstOrNull(), 0)
                val digits = if (args.size > 1) toLong(args[1], 0).toInt() else 0
                if (digits <= 0) round(num).toLong() else {
                    val factor = 10.0.pow(digits)
                    round(num * factor) / factor
                }
            })
            globalEnv.define("sorted", NativeFn { args ->
                val items = toIterable(args.firstOrNull(), 0).toMutableList()
                items.sortWith { a, b -> comparePy(a, b, 0) }
                items
            })
            globalEnv.define("reversed", NativeFn(1) { args ->
                toIterable(args.firstOrNull(), 0).reversed().toMutableList()
            })
            globalEnv.define("any", NativeFn(1) { args -> toIterable(args.firstOrNull(), 0).any { isTruthy(it) } })
            globalEnv.define("all", NativeFn(1) { args -> toIterable(args.firstOrNull(), 0).all { isTruthy(it) } })
            globalEnv.define("ord", NativeFn(1) { args -> (args.firstOrNull() as? String)?.firstOrNull()?.code?.toLong() ?: 0L })
            globalEnv.define("chr", NativeFn(1) { args -> toLong(args.firstOrNull(), 0).toInt().toChar().toString() })
            globalEnv.define("globals", NativeFn(0) { mutableMapOf<Any?, Any?>().apply {
                // exposes presence checks like `"ctx" in globals()`
                listOf("args", "ctx", "prime").forEach { k -> if (globalEnv.has(k)) put(k, globalEnv.getOrNull(k)) }
            }})
            globalEnv.define("type", NativeFn(1) { args ->
                when (args.firstOrNull()) {
                    null -> "NoneType"
                    is Long -> "int"
                    is Double -> "float"
                    is Boolean -> "bool"
                    is String -> "str"
                    is List<*> -> "list"
                    is Map<*, *> -> "dict"
                    is PyTuple -> "tuple"
                    else -> "object"
                }
            })

            // Pre-bind `prime` globally as well
            globalEnv.define("prime", createPrimeModule())
        }

        private fun resolveModule(name: String, line: Int): Map<String, Any?> {
            return when (name) {
                "prime" -> createPrimeModule()
                "json" -> mapOf(
                    "loads" to NativeFn(1) { args -> jsonToPy(pyStr(args.firstOrNull())) },
                    "dumps" to NativeFn(1) { args -> gson.toJson(pyToJson(args.firstOrNull())) }
                )
                "math" -> mapOf(
                    "pi" to Math.PI,
                    "e" to Math.E,
                    "sqrt" to NativeFn(1) { a -> sqrt(toDouble(a[0], line)) },
                    "sin" to NativeFn(1) { a -> sin(toDouble(a[0], line)) },
                    "cos" to NativeFn(1) { a -> cos(toDouble(a[0], line)) },
                    "tan" to NativeFn(1) { a -> tan(toDouble(a[0], line)) },
                    "floor" to NativeFn(1) { a -> floor(toDouble(a[0], line)).toLong() },
                    "ceil" to NativeFn(1) { a -> ceil(toDouble(a[0], line)).toLong() },
                    "pow" to NativeFn(2) { a -> toDouble(a[0], line).pow(toDouble(a[1], line)) },
                    "log" to NativeFn(1) { a -> ln(toDouble(a[0], line)) },
                    "fabs" to NativeFn(1) { a -> kotlin.math.abs(toDouble(a[0], line)) }
                )
                "random" -> mapOf(
                    "random" to NativeFn(0) { Random.nextDouble() },
                    "randint" to NativeFn(2) { a -> Random.nextLong(toLong(a[0], line), toLong(a[1], line) + 1) },
                    "choice" to NativeFn(1) { a ->
                        val items = toIterable(a[0], line)
                        if (items.isEmpty()) throw PyException("IndexError: cannot choose from empty sequence", line)
                        items[Random.nextInt(items.size)]
                    }
                )
                "time" -> mapOf(
                    "time" to NativeFn(0) { System.currentTimeMillis() / 1000.0 },
                    "sleep" to NativeFn(1) { a ->
                        val ms = (toDouble(a[0], line) * 1000).toLong().coerceIn(0L, 4000L)
                        Thread.sleep(ms)
                        null
                    }
                )
                "re" -> mapOf(
                    "search" to NativeFn(2) { a -> Regex(pyStr(a[0])).find(pyStr(a[1]))?.value },
                    "findall" to NativeFn(2) { a -> Regex(pyStr(a[0])).findAll(pyStr(a[1])).map { it.value }.toMutableList() },
                    "sub" to NativeFn(3) { a -> Regex(pyStr(a[0])).replace(pyStr(a[2]), pyStr(a[1])) }
                )
                else -> throw PyException("ModuleNotFoundError: No module named '$name'", line)
            }
        }

        private fun createPrimeModule(): Map<String, Any?> = mapOf(
            "log" to NativeFn(1) { a -> bridge?.log(pyStr(a[0])); null },
            "toast" to NativeFn(1) { a -> bridge?.toast(pyStr(a[0])); null },
            "notify" to NativeFn(2) { a -> bridge?.notify(pyStr(a[0]), pyStr(a[1])); null },
            "show_dialog" to NativeFn(2) { a -> bridge?.showDialog(pyStr(a[0]), pyStr(a[1])); null },
            "showDialog" to NativeFn(2) { a -> bridge?.showDialog(pyStr(a[0]), pyStr(a[1])); null },
            "show_html" to NativeFn(2) { a -> bridge?.showHtml(pyStr(a[0]), pyStr(a[1])); null },
            "copy" to NativeFn(1) { a -> bridge?.copyToClipboard(pyStr(a[0])); null },
            "vibrate" to NativeFn(1) { a -> bridge?.vibrate(toLong(a[0], 0)); null },
            "play_sound" to NativeFn(0) { bridge?.playSound(); null },
            "open_settings" to NativeFn(0) { bridge?.openSettings(); null },
            "open_search" to NativeFn(0) { bridge?.openSearch(); null },
            "open_player" to NativeFn(0) { bridge?.openMediaPlayer(); null },
            "open_wallpaper" to NativeFn(0) { bridge?.openWallpaperEditor(); null },
            "open_profile" to NativeFn(0) { bridge?.openProfile(); null },
            "open_chat" to NativeFn(1) { a -> bridge?.openChat(pyStr(a[0])); null },
            "open_url" to NativeFn(1) { a -> bridge?.openUrl(pyStr(a[0])); null },
            "get_screen" to NativeFn(0) { bridge?.getCurrentScreen() ?: "" },
            "getCurrentScreen" to NativeFn(0) { bridge?.getCurrentScreen() ?: "" },
            "open_ai" to NativeFn(0) { bridge?.openAiChat(); null },
            "open_plugins" to NativeFn(0) { bridge?.openPluginsSettings(); null },
            "open_downloads" to NativeFn(0) { bridge?.openDownloads(); null },
            "open_screen" to NativeFn(1) { a -> bridge?.openScreen(pyStr(a[0])); null },
            "openScreen" to NativeFn(1) { a -> bridge?.openScreen(pyStr(a[0])); null },
            "run_plugin" to NativeFn { a ->
                val arg = if (a.size > 1) pyStr(a[1]) else ""
                bridge?.runPlugin(pyStr(a[0]), arg) ?: ""
            },
            "get_track" to NativeFn(0) { jsonToPy(bridge?.getCurrentTrackJson() ?: "{}") },
            "play_track" to NativeFn { a ->
                val q = if (a.isNotEmpty()) pyStr(a[0]) else ""
                bridge?.playTrack(q) ?: false
            },
            "pause_music" to NativeFn(0) { bridge?.pauseMusic(); null },
            "attach_banner" to NativeFn { a ->
                val pos = if (a.size > 2) pyStr(a[2]) else "bottom"
                bridge?.attachBanner(pyStr(a[0]), pyStr(a[1]), pos)
                null
            },
            "remove_banner" to NativeFn(0) { bridge?.removeBanner(); null },
            "get_user" to NativeFn(0) { bridge?.getCurrentUser() ?: "" },
            "getCurrentUser" to NativeFn(0) { bridge?.getCurrentUser() ?: "" },
            "get_chats" to NativeFn(0) { jsonToPy(bridge?.getChatsJson() ?: "[]") },
            "get_messages" to NativeFn { a ->
                val lim = if (a.size > 1) toLong(a[1], 0).toInt() else 30
                jsonToPy(bridge?.getMessagesJson(pyStr(a[0]), lim) ?: "[]")
            },
            "send_message" to NativeFn(2) { a -> bridge?.sendMessage(pyStr(a[0]), pyStr(a[1])) ?: false },
            "sendMessage" to NativeFn(2) { a -> bridge?.sendMessage(pyStr(a[0]), pyStr(a[1])) ?: false },
            "set_reply_text" to NativeFn(1) { a -> bridge?.setReplyText(pyStr(a[0])); null },
            "setReplyText" to NativeFn(1) { a -> bridge?.setReplyText(pyStr(a[0])); null },
            "set_insert_text" to NativeFn(1) { a -> bridge?.setInsertText(pyStr(a[0])); null },
            "setInsertText" to NativeFn(1) { a -> bridge?.setInsertText(pyStr(a[0])); null },
            "set_modified_text" to NativeFn(1) { a -> bridge?.setModifiedText(pyStr(a[0])); null },
            "set_cancel" to NativeFn(1) { a -> bridge?.setCancelAction(isTruthy(a[0])); null },
            "http_get" to NativeFn(1) { a -> bridge?.httpGet(pyStr(a[0])) ?: "" },
            "httpGet" to NativeFn(1) { a -> bridge?.httpGet(pyStr(a[0])) ?: "" },
            "http_post" to NativeFn { a ->
                val ct = if (a.size > 2) pyStr(a[2]) else "application/json"
                bridge?.httpPost(pyStr(a[0]), pyStr(a[1]), ct) ?: ""
            },
            "storage_get" to NativeFn { a -> bridge?.storageGet(pyStr(a[0]), if (a.size > 1) pyStr(a[1]) else "") ?: "" },
            "storage_set" to NativeFn(2) { a -> bridge?.storageSet(pyStr(a[0]), pyStr(a[1])); null },
            "storage_remove" to NativeFn(1) { a -> bridge?.storageRemove(pyStr(a[0])); null },
            "write_file" to NativeFn(2) { a -> bridge?.writeFile(pyStr(a[0]), pyStr(a[1])) ?: false },
            "read_file" to NativeFn(1) { a -> bridge?.readFile(pyStr(a[0])) ?: "" },
            "get_device" to NativeFn(0) { jsonToPy(bridge?.getDeviceJson() ?: "{}") },
            "get_theme" to NativeFn(0) { jsonToPy(bridge?.getThemeJson() ?: "{}") },
            "set_accent" to NativeFn(1) { a -> bridge?.setAccentColor(pyStr(a[0])); null },
            "change_theme" to NativeFn(1) { a -> bridge?.changeTheme(isTruthy(a[0])); null },
            "exec" to NativeFn(1) { a -> bridge?.executeCommand(pyStr(a[0])) ?: "" }
        )

        fun execStmt(stmt: Stmt, env: Env): Any? {
            step(stmt.line)
            return when (stmt) {
                is ExprStmt -> evalExpr(stmt.expr, env)
                is PassStmt -> null
                is BreakStmt -> throw BreakSignal()
                is ContinueStmt -> throw ContinueSignal()
                is ReturnStmt -> throw ReturnSignal(stmt.value?.let { evalExpr(it, env) })
                is RaiseStmt -> throw PyException(pyStr(stmt.value?.let { evalExpr(it, env) } ?: "Error"), stmt.line)
                is AssignStmt -> {
                    val rhs = evalExpr(stmt.value, env)
                    when (val target = stmt.target) {
                        is VarExpr -> {
                            val newVal = if (stmt.op == "=") rhs else {
                                val cur = env.get(target.name, stmt.line)
                                applyBinary(stmt.op.dropLast(1), cur, rhs, stmt.line)
                            }
                            env.assign(target.name, newVal)
                            newVal
                        }
                        is IndexExpr -> {
                            val obj = evalExpr(target.obj, env)
                            val idx = evalExpr(target.index, env)
                            when (obj) {
                                is MutableList<*> -> {
                                    @Suppress("UNCHECKED_CAST")
                                    val list = obj as MutableList<Any?>
                                    val rawIdx = toLong(idx, stmt.line).toInt()
                                    val i = if (rawIdx < 0) list.size + rawIdx else rawIdx
                                    if (i !in list.indices) throw PyException("IndexError", stmt.line)
                                    val newVal = if (stmt.op == "=") rhs else applyBinary(stmt.op.dropLast(1), list[i], rhs, stmt.line)
                                    list[i] = newVal
                                    newVal
                                }
                                is MutableMap<*, *> -> {
                                    @Suppress("UNCHECKED_CAST")
                                    val map = obj as MutableMap<Any?, Any?>
                                    val newVal = if (stmt.op == "=") rhs else applyBinary(stmt.op.dropLast(1), map[idx], rhs, stmt.line)
                                    map[idx] = newVal
                                    newVal
                                }
                                else -> throw PyException("TypeError: object does not support item assignment", stmt.line)
                            }
                        }
                        else -> throw PyException("SyntaxError: invalid assignment target", stmt.line)
                    }
                }
                is UnpackAssignStmt -> {
                    val seq = toIterable(evalExpr(stmt.value, env), stmt.line)
                    if (seq.size != stmt.names.size) {
                        throw PyException("ValueError: cannot unpack ${seq.size} values into ${stmt.names.size}", stmt.line)
                    }
                    stmt.names.forEachIndexed { idx, name -> env.assign(name, seq[idx]) }
                    null
                }
                is IfStmt -> {
                    for ((cond, body) in stmt.branches) {
                        if (isTruthy(evalExpr(cond, env))) {
                            var res: Any? = null
                            for (s in body) res = execStmt(s, env)
                            return res
                        }
                    }
                    stmt.elseBody?.let { eb ->
                        var res: Any? = null
                        for (s in eb) res = execStmt(s, env)
                        return res
                    }
                    null
                }
                is WhileStmt -> {
                    while (isTruthy(evalExpr(stmt.cond, env))) {
                        step(stmt.line)
                        try {
                            for (s in stmt.body) execStmt(s, env)
                        } catch (_: ContinueSignal) {
                            continue
                        } catch (_: BreakSignal) {
                            break
                        }
                    }
                    null
                }
                is ForStmt -> {
                    val items = toIterable(evalExpr(stmt.iter, env), stmt.line)
                    for (item in items) {
                        step(stmt.line)
                        if (stmt.varNames.size == 1) {
                            env.assign(stmt.varNames[0], item)
                        } else {
                            val sub = toIterable(item, stmt.line)
                            stmt.varNames.forEachIndexed { i, n ->
                                env.assign(n, sub.getOrNull(i))
                            }
                        }
                        try {
                            for (s in stmt.body) execStmt(s, env)
                        } catch (_: ContinueSignal) {
                            continue
                        } catch (_: BreakSignal) {
                            break
                        }
                    }
                    null
                }
                is DefStmt -> {
                    env.define(stmt.name, PyFunction(stmt.params, stmt.body, env))
                    null
                }
                is TryStmt -> {
                    try {
                        var res: Any? = null
                        for (s in stmt.tryBody) res = execStmt(s, env)
                        res
                    } catch (ret: ReturnSignal) {
                        throw ret
                    } catch (brk: BreakSignal) {
                        throw brk
                    } catch (cnt: ContinueSignal) {
                        throw cnt
                    } catch (e: Exception) {
                        if (stmt.exceptVar != null) {
                            env.assign(stmt.exceptVar, e.message ?: "Error")
                        }
                        var res: Any? = null
                        for (s in stmt.exceptBody) res = execStmt(s, env)
                        res
                    }
                }
                is ImportStmt -> {
                    val mod = resolveModule(stmt.moduleName, stmt.line)
                    if (stmt.items == null) {
                        env.define(stmt.alias ?: stmt.moduleName, mod)
                    } else {
                        for ((itemName, alias) in stmt.items) {
                            if (!mod.containsKey(itemName)) {
                                throw PyException("ImportError: cannot import name '$itemName' from '${stmt.moduleName}'", stmt.line)
                            }
                            env.define(alias ?: itemName, mod[itemName])
                        }
                    }
                    null
                }
            }
        }

        fun evalExpr(expr: Expr, env: Env): Any? {
            step(expr.line)
            return when (expr) {
                is LiteralExpr -> expr.value
                is FStringExpr -> evalFString(expr.template, env, expr.line)
                is VarExpr -> env.get(expr.name, expr.line)
                is ListExpr -> expr.items.map { evalExpr(it, env) }.toMutableList()
                is TupleExpr -> PyTuple(expr.items.map { evalExpr(it, env) })
                is DictExpr -> {
                    val map = LinkedHashMap<Any?, Any?>()
                    for ((k, v) in expr.entries) map[evalExpr(k, env)] = evalExpr(v, env)
                    map
                }
                is LambdaExpr -> PyFunction(expr.params.map { it to null }, listOf(ReturnStmt(expr.body, expr.line)), env)
                is UnaryExpr -> {
                    val r = evalExpr(expr.right, env)
                    when (expr.op) {
                        "not" -> !isTruthy(r)
                        "-" -> when (r) {
                            is Long -> -r
                            is Double -> -r
                            else -> throw PyException("TypeError: bad operand for unary -", expr.line)
                        }
                        "+" -> r
                        else -> r
                    }
                }
                is TernaryExpr -> {
                    if (isTruthy(evalExpr(expr.cond, env))) evalExpr(expr.trueExpr, env)
                    else evalExpr(expr.falseExpr, env)
                }
                is BinaryExpr -> {
                    when (expr.op) {
                        "and" -> {
                            val l = evalExpr(expr.left, env)
                            if (!isTruthy(l)) l else evalExpr(expr.right, env)
                        }
                        "or" -> {
                            val l = evalExpr(expr.left, env)
                            if (isTruthy(l)) l else evalExpr(expr.right, env)
                        }
                        else -> applyBinary(expr.op, evalExpr(expr.left, env), evalExpr(expr.right, env), expr.line)
                    }
                }
                is IndexExpr -> {
                    val obj = evalExpr(expr.obj, env)
                    val idx = evalExpr(expr.index, env)
                    when (obj) {
                        is String -> {
                            val raw = toLong(idx, expr.line).toInt()
                            val i = if (raw < 0) obj.length + raw else raw
                            if (i !in obj.indices) throw PyException("IndexError: string index out of range", expr.line)
                            obj[i].toString()
                        }
                        is List<*> -> {
                            val raw = toLong(idx, expr.line).toInt()
                            val i = if (raw < 0) obj.size + raw else raw
                            if (i !in obj.indices) throw PyException("IndexError: list index out of range", expr.line)
                            obj[i]
                        }
                        is PyTuple -> {
                            val raw = toLong(idx, expr.line).toInt()
                            val i = if (raw < 0) obj.items.size + raw else raw
                            if (i !in obj.items.indices) throw PyException("IndexError: tuple index out of range", expr.line)
                            obj.items[i]
                        }
                        is Map<*, *> -> obj[idx]
                        else -> throw PyException("TypeError: object is not subscriptable", expr.line)
                    }
                }
                is SliceExpr -> {
                    val obj = evalExpr(expr.obj, env)
                    val s = expr.start?.let { toLong(evalExpr(it, env), expr.line).toInt() }
                    val e = expr.end?.let { toLong(evalExpr(it, env), expr.line).toInt() }
                    val st = expr.step?.let { toLong(evalExpr(it, env), expr.line).toInt() } ?: 1
                    if (st == 0) throw PyException("ValueError: slice step cannot be zero", expr.line)
                    when (obj) {
                        is String -> sliceList(obj.map { it.toString() }, s, e, st).joinToString("")
                        is List<*> -> sliceList(obj, s, e, st).toMutableList()
                        is PyTuple -> PyTuple(sliceList(obj.items, s, e, st))
                        else -> throw PyException("TypeError: object is not sliceable", expr.line)
                    }
                }
                is AttrExpr -> {
                    val obj = evalExpr(expr.obj, env)
                    resolveAttribute(obj, expr.attr, expr.line)
                }
                is CallExpr -> {
                    val callee = evalExpr(expr.callee, env)
                    val evaluatedArgs = expr.args.map { it.second }.map { evalExpr(it, env) }
                    if (callee is PyCallable) {
                        callee.call(this, evaluatedArgs, expr.line)
                    } else {
                        throw PyException("TypeError: object is not callable", expr.line)
                    }
                }
            }
        }

        private fun evalFString(template: String, env: Env, line: Int): String {
            val sb = StringBuilder()
            var i = 0
            while (i < template.length) {
                val c = template[i]
                if (c == '{') {
                    if (i + 1 < template.length && template[i + 1] == '{') {
                        sb.append('{'); i += 2; continue
                    }
                    var depth = 1
                    var j = i + 1
                    while (j < template.length && depth > 0) {
                        if (template[j] == '{') depth++
                        else if (template[j] == '}') depth--
                        j++
                    }
                    val innerExprSrc = template.substring(i + 1, (j - 1).coerceAtLeast(i + 1)).trim()
                    val subTokens = tokenize(innerExprSrc)
                    val subStmts = Parser(subTokens).parseProgram()
                    val value = if (subStmts.isNotEmpty() && subStmts.first() is ExprStmt) {
                        evalExpr((subStmts.first() as ExprStmt).expr, env)
                    } else ""
                    sb.append(pyStr(value))
                    i = j
                } else if (c == '}' && i + 1 < template.length && template[i + 1] == '}') {
                    sb.append('}'); i += 2
                } else {
                    sb.append(c); i++
                }
            }
            return sb.toString()
        }

        private fun resolveAttribute(obj: Any?, attr: String, line: Int): Any? {
            if (obj is Map<*, *>) {
                if (obj.containsKey(attr)) return obj[attr]
                @Suppress("UNCHECKED_CAST")
                val map = obj as MutableMap<Any?, Any?>
                return when (attr) {
                    "get" -> NativeFn { a -> map[a[0]] ?: a.getOrNull(1) }
                    "keys" -> NativeFn(0) { map.keys.toMutableList() }
                    "values" -> NativeFn(0) { map.values.toMutableList() }
                    "items" -> NativeFn(0) { map.entries.map { PyTuple(listOf(it.key, it.value)) }.toMutableList() }
                    "pop" -> NativeFn { a -> if (map.containsKey(a[0])) map.remove(a[0]) else a.getOrNull(1) }
                    "clear" -> NativeFn(0) { map.clear(); null }
                    "update" -> NativeFn(1) { a -> (a[0] as? Map<*, *>)?.let { map.putAll(it) }; null }
                    else -> throw PyException("AttributeError: 'dict' has no attribute '$attr'", line)
                }
            }
            if (obj is String) {
                return when (attr) {
                    "strip" -> NativeFn { a -> if (a.isEmpty()) obj.trim() else obj.trim(*pyStr(a[0]).toCharArray()) }
                    "lstrip" -> NativeFn(0) { obj.trimStart() }
                    "rstrip" -> NativeFn(0) { obj.trimEnd() }
                    "lower" -> NativeFn(0) { obj.lowercase(Locale.getDefault()) }
                    "upper" -> NativeFn(0) { obj.uppercase(Locale.getDefault()) }
                    "title" -> NativeFn(0) { obj.split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.titlecase(Locale.getDefault()) } } }
                    "split" -> NativeFn { a ->
                        if (a.isEmpty()) obj.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.toMutableList()
                        else obj.split(pyStr(a[0])).toMutableList()
                    }
                    "join" -> NativeFn(1) { a -> toIterable(a[0], line).joinToString(obj) { pyStr(it) } }
                    "replace" -> NativeFn(2) { a -> obj.replace(pyStr(a[0]), pyStr(a[1])) }
                    "startswith" -> NativeFn(1) { a -> obj.startsWith(pyStr(a[0])) }
                    "endswith" -> NativeFn(1) { a -> obj.endsWith(pyStr(a[0])) }
                    "find" -> NativeFn(1) { a -> obj.indexOf(pyStr(a[0])).toLong() }
                    "count" -> NativeFn(1) { a ->
                        val needle = pyStr(a[0])
                        if (needle.isEmpty()) (obj.length + 1).toLong()
                        else ((obj.length - obj.replace(needle, "").length) / needle.length).toLong()
                    }
                    "isdigit" -> NativeFn(0) { obj.isNotEmpty() && obj.all { it.isDigit() } }
                    "isalpha" -> NativeFn(0) { obj.isNotEmpty() && obj.all { it.isLetter() } }
                    else -> throw PyException("AttributeError: 'str' has no attribute '$attr'", line)
                }
            }
            if (obj is MutableList<*>) {
                @Suppress("UNCHECKED_CAST")
                val list = obj as MutableList<Any?>
                return when (attr) {
                    "append" -> NativeFn(1) { a -> list.add(a[0]); null }
                    "extend" -> NativeFn(1) { a -> list.addAll(toIterable(a[0], line)); null }
                    "pop" -> NativeFn { a ->
                        val idx = if (a.isEmpty()) list.lastIndex else toLong(a[0], line).toInt().let { if (it < 0) list.size + it else it }
                        if (idx !in list.indices) throw PyException("IndexError", line)
                        list.removeAt(idx)
                    }
                    "insert" -> NativeFn(2) { a ->
                        val idx = toLong(a[0], line).toInt().coerceIn(0, list.size)
                        list.add(idx, a[1])
                        null
                    }
                    "remove" -> NativeFn(1) { a -> list.remove(a[0]); null }
                    "clear" -> NativeFn(0) { list.clear(); null }
                    "sort" -> NativeFn(0) { list.sortWith { a, b -> comparePy(a, b, line) }; null }
                    "reverse" -> NativeFn(0) { list.reverse(); null }
                    "index" -> NativeFn(1) { a -> list.indexOf(a[0]).toLong() }
                    "count" -> NativeFn(1) { a -> list.count { it == a[0] }.toLong() }
                    else -> throw PyException("AttributeError: 'list' has no attribute '$attr'", line)
                }
            }
            throw PyException("AttributeError: object has no attribute '$attr'", line)
        }

        private fun <T> sliceList(items: List<T>, start: Int?, end: Int?, step: Int): List<T> {
            val len = items.size
            val out = mutableListOf<T>()
            if (step > 0) {
                val s = (start?.let { if (it < 0) len + it else it } ?: 0).coerceIn(0, len)
                val e = (end?.let { if (it < 0) len + it else it } ?: len).coerceIn(0, len)
                var i = s
                while (i < e) { out.add(items[i]); i += step }
            } else {
                val s = (start?.let { if (it < 0) len + it else it } ?: (len - 1)).coerceIn(-1, len - 1)
                val e = (end?.let { if (it < 0) len + it else it } ?: (-len - 1))
                var i = s
                while (i > e && i >= 0) {
                    if (i < len) out.add(items[i])
                    i += step
                }
            }
            return out
        }

        private fun applyBinary(op: String, l: Any?, r: Any?, line: Int): Any? {
            return when (op) {
                "+" -> when {
                    l is String && r is String -> l + r
                    l is MutableList<*> && r is List<*> -> (l + r).toMutableList()
                    l is Double || r is Double -> toDouble(l, line) + toDouble(r, line)
                    l is Long && r is Long -> l + r
                    else -> throw PyException("TypeError: unsupported +", line)
                }
                "-" -> if (l is Double || r is Double) toDouble(l, line) - toDouble(r, line) else toLong(l, line) - toLong(r, line)
                "*" -> when {
                    l is String && r is Long -> l.repeat(r.toInt().coerceIn(0, 10000))
                    r is String && l is Long -> r.repeat(l.toInt().coerceIn(0, 10000))
                    l is Double || r is Double -> toDouble(l, line) * toDouble(r, line)
                    else -> toLong(l, line) * toLong(r, line)
                }
                "/" -> {
                    val den = toDouble(r, line)
                    if (den == 0.0) throw PyException("ZeroDivisionError", line)
                    toDouble(l, line) / den
                }
                "//" -> {
                    val den = toLong(r, line)
                    if (den == 0L) throw PyException("ZeroDivisionError", line)
                    Math.floorDiv(toLong(l, line), den)
                }
                "%" -> {
                    if (l is Double || r is Double) {
                        val den = toDouble(r, line)
                        if (den == 0.0) throw PyException("ZeroDivisionError", line)
                        toDouble(l, line) % den
                    } else {
                        val den = toLong(r, line)
                        if (den == 0L) throw PyException("ZeroDivisionError", line)
                        Math.floorMod(toLong(l, line), den)
                    }
                }
                "**" -> {
                    if (l is Double || r is Double) toDouble(l, line).pow(toDouble(r, line))
                    else toDouble(l, line).pow(toDouble(r, line)).let { if (toLong(r, line) >= 0) it.toLong() else it }
                }
                "==" -> pyEquals(l, r)
                "!=" -> !pyEquals(l, r)
                "is" -> l === r || (l == null && r == null)
                "is not" -> l !== r && !(l == null && r == null)
                "<" -> comparePy(l, r, line) < 0
                "<=" -> comparePy(l, r, line) <= 0
                ">" -> comparePy(l, r, line) > 0
                ">=" -> comparePy(l, r, line) >= 0
                "in" -> containsPy(r, l, line)
                "not in" -> !containsPy(r, l, line)
                else -> throw PyException("Unsupported operator '$op'", line)
            }
        }

        private fun pyEquals(a: Any?, b: Any?): Boolean {
            if (a == null && b == null) return true
            if (a == null || b == null) return false
            if ((a is Long || a is Double) && (b is Long || b is Double)) {
                return (a as Number).toDouble() == (b as Number).toDouble()
            }
            return a == b
        }

        private fun comparePy(a: Any?, b: Any?, line: Int): Int {
            return when {
                a is String && b is String -> a.compareTo(b)
                (a is Long || a is Double) && (b is Long || b is Double) ->
                    (a as Number).toDouble().compareTo((b as Number).toDouble())
                else -> throw PyException("TypeError: '<' not supported between instances", line)
            }
        }

        private fun containsPy(container: Any?, item: Any?, line: Int): Boolean {
            return when (container) {
                is String -> container.contains(pyStr(item))
                is List<*> -> container.any { pyEquals(it, item) }
                is PyTuple -> container.items.any { pyEquals(it, item) }
                is Map<*, *> -> container.containsKey(item)
                else -> throw PyException("TypeError: argument is not iterable", line)
            }
        }

        private fun isTruthy(v: Any?): Boolean = when (v) {
            null -> false
            is Boolean -> v
            is Long -> v != 0L
            is Double -> v != 0.0
            is String -> v.isNotEmpty()
            is Collection<*> -> v.isNotEmpty()
            is Map<*, *> -> v.isNotEmpty()
            is PyTuple -> v.items.isNotEmpty()
            else -> true
        }

        private fun toLong(v: Any?, line: Int): Long = when (v) {
            is Long -> v
            is Int -> v.toLong()
            is Double -> v.toLong()
            is Boolean -> if (v) 1L else 0L
            else -> throw PyException("TypeError: expected int", line)
        }

        private fun toDouble(v: Any?, line: Int): Double = when (v) {
            is Double -> v
            is Long -> v.toDouble()
            is Int -> v.toDouble()
            is Boolean -> if (v) 1.0 else 0.0
            else -> throw PyException("TypeError: expected number", line)
        }

        private fun toIterable(v: Any?, line: Int): List<Any?> = when (v) {
            is List<*> -> v
            is PyTuple -> v.items
            is String -> v.map { it.toString() }
            is Map<*, *> -> v.keys.toList()
            else -> throw PyException("TypeError: object is not iterable", line)
        }

        private val gson = Gson()

        private fun jsonToPy(jsonStr: String): Any? {
            val s = jsonStr.trim()
            if (s.isBlank()) return null
            return try {
                unwrapJsonValue(JsonParser.parseString(s))
            } catch (_: Exception) {
                null
            }
        }

        private fun jsonObjToMap(obj: JsonObject): MutableMap<Any?, Any?> {
            val map = LinkedHashMap<Any?, Any?>()
            for ((k, v) in obj.entrySet()) {
                map[k] = unwrapJsonValue(v)
            }
            return map
        }

        private fun jsonArrToList(arr: JsonArray): MutableList<Any?> {
            val list = mutableListOf<Any?>()
            for (elem in arr) {
                list.add(unwrapJsonValue(elem))
            }
            return list
        }

        private fun unwrapJsonValue(v: JsonElement?): Any? = when {
            v == null || v.isJsonNull -> null
            v.isJsonObject -> jsonObjToMap(v.asJsonObject)
            v.isJsonArray -> jsonArrToList(v.asJsonArray)
            v.isJsonPrimitive -> {
                val p = v.asJsonPrimitive
                when {
                    p.isBoolean -> p.asBoolean
                    p.isNumber -> {
                        val str = p.asString
                        if (str.contains('.') || str.contains('e') || str.contains('E')) p.asDouble else p.asLong
                    }
                    else -> p.asString
                }
            }
            else -> null
        }

        private fun pyToJson(v: Any?): JsonElement = when (v) {
            null -> JsonNull.INSTANCE
            is Boolean -> JsonPrimitive(v)
            is Number -> JsonPrimitive(v)
            is String -> JsonPrimitive(v)
            is Map<*, *> -> JsonObject().apply { v.forEach { (k, valItem) -> add(pyStr(k), pyToJson(valItem)) } }
            is List<*> -> JsonArray().apply { v.forEach { add(pyToJson(it)) } }
            is PyTuple -> JsonArray().apply { v.items.forEach { add(pyToJson(it)) } }
            else -> JsonPrimitive(v.toString())
        }

        fun pyStr(v: Any?): String = when (v) {
            null -> "None"
            is Boolean -> if (v) "True" else "False"
            is List<*> -> "[${v.joinToString(", ") { pyStr(it) }}]"
            is PyTuple -> "(${v.items.joinToString(", ") { pyStr(it) }})"
            is Map<*, *> -> "{${v.entries.joinToString(", ") { "${pyStr(it.key)}: ${pyStr(it.value)}" }}}"
            else -> v.toString()
        }
    }
}
