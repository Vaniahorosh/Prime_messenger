package com.messenger.prime

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

object NotesHelper {

    const val NOTES_CANONICAL_NAME = "Заметки"
    const val NOTES_DEVICE_ID = "notes_chat_item"

    enum class NotesFilter(val label: String) {
        ALL("Все"),
        TASKS("Задачи"),
        TEXT("Тексты"),
        LINKS("Ссылки"),
        MEDIA("Медиа"),
        AUDIO("Аудио"),
        FILES("Файлы"),
        PINNED("Закрепы")
    }

    data class ChecklistStyle(
        val marker: String = MARKER_CHECKBOX,
        val colorHex: String? = null,
        val showProgress: Boolean = true,
        val strikeDone: Boolean = true
    ) {
        val isDefault: Boolean
            get() = marker == MARKER_CHECKBOX && colorHex.isNullOrBlank() && showProgress && strikeDone

        companion object {
            const val MARKER_CHECKBOX = "checkbox"
            const val MARKER_CIRCLE = "circle"
            const val MARKER_NUMBERED = "numbered"
            const val MARKER_BULLET = "bullet"

            @JvmStatic
            fun normalizeMarker(value: String?): String {
                return when (value?.lowercase(Locale.ROOT)) {
                    MARKER_CIRCLE -> MARKER_CIRCLE
                    MARKER_NUMBERED -> MARKER_NUMBERED
                    MARKER_BULLET -> MARKER_BULLET
                    else -> MARKER_CHECKBOX
                }
            }

            @JvmStatic
            fun normalizeColorHex(hex: String?): String? {
                val clean = hex?.trim()?.takeIf { it.isNotEmpty() } ?: return null
                return if (Regex("^#[0-9A-Fa-f]{6,8}$").matches(clean)) clean.uppercase(Locale.ROOT) else null
            }
        }
    }

    data class ChecklistLine(
        val rawLineIndex: Int,
        val checked: Boolean,
        val text: String,
        val rawLine: String
    )

    data class ParsedChecklist(
        val title: String?,
        val items: List<ChecklistLine>,
        val style: ChecklistStyle = ChecklistStyle()
    ) {
        val doneCount: Int get() = items.count { it.checked }
        val totalCount: Int get() = items.size
    }

    data class ChecklistProgress(
        val done: Int,
        val total: Int
    )

    data class HashtagSpanRange(
        val start: Int,
        val end: Int,
        val tag: String
    )

    private val CHECKBOX_LINE_PATTERN = Pattern.compile(
        "^\\s*(?:[-*]\\s*)?(?:\\[([ xX✓✔])]\\s*|([☐☑✓✔])\\s+)(.*)$"
    )
    private val COLOR_PREFIX_PATTERN = Pattern.compile("^\\[COLOR:#[0-9A-Fa-f]{6,8}]")
    private val LIST_STYLE_PREFIX_PATTERN = Pattern.compile("^\\[LIST_STYLE:([^]]*)]")
    private val HTML_TAG_PATTERN = Pattern.compile("<[^>]+>")
    private val URL_PATTERN = Pattern.compile(
        "(?:https?://|www\\.)[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+",
        Pattern.CASE_INSENSITIVE
    )
    private val HASHTAG_PATTERN = Pattern.compile(
        "(?<![\\p{L}\\p{N}_/#&])#([\\p{L}\\p{N}_]{1,40})"
    )

    @JvmStatic
    fun isNotesTarget(value: String?): Boolean {
        if (value == null) return false
        val clean = value.trim()
        return clean.equals(NOTES_CANONICAL_NAME, ignoreCase = true)
                || clean.equals(NOTES_DEVICE_ID, ignoreCase = true)
                || clean.equals("Заметки (Избранное)", ignoreCase = true)
                || clean.equals("Notes", ignoreCase = true)
                || clean.equals("Избранное", ignoreCase = true)
    }

    @JvmStatic
    fun stripFormattingTags(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var text = raw.trim()
        val colorMatcher = COLOR_PREFIX_PATTERN.matcher(text)
        if (colorMatcher.find()) {
            text = text.substring(colorMatcher.end()).trimStart()
        }
        val styleMatcher = LIST_STYLE_PREFIX_PATTERN.matcher(text)
        if (styleMatcher.find()) {
            text = text.substring(styleMatcher.end()).trimStart()
        }
        val isRich = text.startsWith("[RICH]")
        if (isRich) {
            text = text.removePrefix("[RICH]").trimStart()
        }
        if (isRich || (text.contains("<") && text.contains(">"))) {
            text = HTML_TAG_PATTERN.matcher(text).replaceAll(" ")
            text = text
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
        }
        return text.replace('\u00A0', ' ')
            .replace(Regex("[ \\t\\x0B\\f\\r]+"), " ")
            .trim()
    }

    @JvmStatic
    fun parseChecklist(rawText: String?): ParsedChecklist? {
        if (rawText.isNullOrBlank()) return null
        val extracted = extractStyleAndBody(rawText)
        val clean = extracted.second
        if (clean.startsWith("[RICH]") || rawText.trimStart().startsWith("[RICH]")) return null

        val lines = clean.split("\n")
        val items = ArrayList<ChecklistLine>()
        val titleParts = ArrayList<String>()

        for (i in lines.indices) {
            val line = lines[i]
            val m = CHECKBOX_LINE_PATTERN.matcher(line)
            if (m.matches()) {
                val bracketMark = m.group(1)
                val unicodeMark = m.group(2)
                val content = m.group(3)?.trim().orEmpty()
                val checked = when {
                    bracketMark != null -> !bracketMark.equals(" ", ignoreCase = true)
                    unicodeMark != null -> unicodeMark == "☑" || unicodeMark == "✓" || unicodeMark == "✔"
                    else -> false
                }
                items.add(ChecklistLine(i, checked, content, line))
            } else if (items.isEmpty() && line.trim().isNotEmpty()) {
                titleParts.add(line.trim())
            }
        }

        if (items.isEmpty()) return null
        val title = if (titleParts.isNotEmpty()) titleParts.joinToString("\n") else null
        return ParsedChecklist(title, items, extracted.first)
    }

    @JvmStatic
    fun isChecklistText(rawText: String?): Boolean {
        return parseChecklist(rawText) != null
    }

    @JvmStatic
    fun getChecklistProgress(rawText: String?): ChecklistProgress? {
        val parsed = parseChecklist(rawText) ?: return null
        return ChecklistProgress(parsed.doneCount, parsed.totalCount)
    }

    @JvmStatic
    fun toggleChecklistItem(rawText: String?, rawLineIndex: Int): String? {
        if (rawText == null) return null
        var prefix = ""
        var body = rawText
        val colorMatcher = COLOR_PREFIX_PATTERN.matcher(body)
        if (colorMatcher.find()) {
            prefix += body.substring(0, colorMatcher.end())
            body = body.substring(colorMatcher.end())
        }
        val styleMatcher = LIST_STYLE_PREFIX_PATTERN.matcher(body)
        if (styleMatcher.find()) {
            prefix += body.substring(0, styleMatcher.end())
            body = body.substring(styleMatcher.end())
        }

        val lines = body.split("\n").toMutableList()
        if (rawLineIndex < 0 || rawLineIndex >= lines.size) return rawText
        val line = lines[rawLineIndex]
        val m = CHECKBOX_LINE_PATTERN.matcher(line)
        if (!m.matches()) return rawText

        val bracketMark = m.group(1)
        val unicodeMark = m.group(2)
        val content = m.group(3)?.trim().orEmpty()
        val wasChecked = when {
            bracketMark != null -> !bracketMark.equals(" ", ignoreCase = true)
            unicodeMark != null -> unicodeMark == "☑" || unicodeMark == "✓" || unicodeMark == "✔"
            else -> false
        }
        val nextChecked = !wasChecked
        lines[rawLineIndex] = if (nextChecked) "[x] $content" else "[ ] $content"
        return prefix + lines.joinToString("\n")
    }

    @JvmOverloads
    @JvmStatic
    fun buildChecklistText(
        title: String?,
        rawItems: List<String>,
        style: ChecklistStyle = ChecklistStyle()
    ): String {
        val sb = StringBuilder()
        if (!style.isDefault) {
            sb.append(encodeStyleTag(style))
        }
        val cleanTitle = title?.trim().orEmpty()
        if (cleanTitle.isNotEmpty()) {
            sb.append(cleanTitle).append("\n")
        }
        val validItems = rawItems.map { it.trim() }.filter { it.isNotEmpty() }
        for (idx in validItems.indices) {
            if (idx > 0) sb.append("\n")
            val item = validItems[idx]
            val m = CHECKBOX_LINE_PATTERN.matcher(item)
            if (m.matches()) {
                sb.append(item)
            } else {
                sb.append("[ ] ").append(item)
            }
        }
        return sb.toString()
    }

    @JvmStatic
    fun formatChecklistSummary(rawText: String?): String {
        val parsed = parseChecklist(rawText) ?: return stripFormattingTags(rawText)
        val progress = "${parsed.doneCount}/${parsed.totalCount}"
        val head = parsed.title?.takeIf { it.isNotBlank() }
            ?: parsed.items.firstOrNull { !it.checked && it.text.isNotBlank() }?.text
            ?: parsed.items.firstOrNull { it.text.isNotBlank() }?.text
        return if (!head.isNullOrBlank()) {
            "Список ($progress): $head"
        } else {
            "Список задач ($progress)"
        }
    }

    @JvmStatic
    fun extractHashtags(rawText: String?): List<String> {
        val clean = stripFormattingTags(rawText)
        if (clean.isEmpty()) return emptyList()
        val urlRanges = findUrlRanges(clean)
        val result = LinkedHashSet<String>()
        val matcher = HASHTAG_PATTERN.matcher(clean)
        while (matcher.find()) {
            val start = matcher.start()
            val end = matcher.end()
            if (urlRanges.any { start >= it.first && end <= it.second }) continue
            val tag = "#" + matcher.group(1).orEmpty()
            if (tag.length > 1) {
                result.add(tag)
            }
        }
        return result.toList()
    }

    @JvmStatic
    fun findHashtagRanges(text: CharSequence?): List<HashtagSpanRange> {
        if (text.isNullOrEmpty()) return emptyList()
        val str = text.toString()
        val urlRanges = findUrlRanges(str)
        val ranges = ArrayList<HashtagSpanRange>()
        val matcher = HASHTAG_PATTERN.matcher(str)
        while (matcher.find()) {
            val start = matcher.start()
            val end = matcher.end()
            if (urlRanges.any { start >= it.first && end <= it.second }) continue
            val token = "#" + matcher.group(1).orEmpty()
            ranges.add(HashtagSpanRange(start, end, token))
        }
        return ranges
    }

    @JvmStatic
    fun formatNotePreview(msg: ChatMessage?): String {
        if (msg == null) return ""
        if (msg.isSticker || msg.messageType == ChatMessage.MessageType.STICKER) return "Стикер"
        val raw = msg.text.orEmpty().trim()
        if (msg.isVideoNote || raw.startsWith("VIDEO_NOTE:") || raw.startsWith("vn_")) return "Видеосообщение"
        if (msg.messageType == ChatMessage.MessageType.VOICE || raw.startsWith("VOICE:") || raw.startsWith("voice_")) {
            return "Голосовая заметка"
        }
        if (msg.messageType == ChatMessage.MessageType.MUSIC) {
            val title = msg.trackTitle
            val artist = msg.artistName
            return if (!title.isNullOrBlank()) {
                if (!artist.isNullOrBlank()) "$artist — $title" else title
            } else {
                "Аудиозапись"
            }
        }
        val checklist = parseChecklist(raw)
        if (checklist != null) {
            return formatChecklistSummary(raw)
        }
        val clean = stripFormattingTags(raw)
        if (clean.isNotEmpty() && !isDefaultMediaPlaceholder(clean)) {
            return clean
        }
        if (msg.isMultiMedia) {
            val items = msg.mediaItems
            val allVideo = items.all { it.isVideo }
            val allPhoto = items.none { it.isVideo }
            return when {
                allVideo -> "Видео (${items.size})"
                allPhoto -> "Фото (${items.size})"
                else -> "Медиа (${items.size})"
            }
        }
        return when (msg.messageType) {
            ChatMessage.MessageType.IMAGE -> "Фотография"
            ChatMessage.MessageType.VIDEO -> "Видеозапись"
            ChatMessage.MessageType.FILE -> msg.fileName?.takeIf { it.isNotBlank() } ?: "Файл"
            else -> ChatMessage.getSummaryDescription(msg)
        }
    }

    @JvmStatic
    fun matchesFilter(
        msg: ChatMessage?,
        filter: NotesFilter,
        pinnedIds: Set<String>
    ): Boolean {
        if (msg == null) return false
        if (filter == NotesFilter.ALL) return true
        val raw = msg.text.orEmpty().trim()
        val clean = stripFormattingTags(raw)
        val isSticker = msg.isSticker || msg.messageType == ChatMessage.MessageType.STICKER
        val isVideoNote = msg.isVideoNote || raw.startsWith("VIDEO_NOTE:") || raw.startsWith("vn_")

        return when (filter) {
            NotesFilter.TASKS -> !isSticker && parseChecklist(raw) != null
            NotesFilter.TEXT -> !isSticker && !isVideoNote &&
                    msg.messageType == ChatMessage.MessageType.TEXT &&
                    !msg.isMultiMedia &&
                    msg.imagePath.isNullOrBlank() &&
                    clean.isNotEmpty()
            NotesFilter.LINKS -> !isSticker && URL_PATTERN.matcher(clean).find()
            NotesFilter.MEDIA -> !isSticker && (
                    msg.isMultiMedia ||
                    isVideoNote ||
                    msg.messageType == ChatMessage.MessageType.IMAGE ||
                    msg.messageType == ChatMessage.MessageType.VIDEO
            )
            NotesFilter.AUDIO -> msg.messageType == ChatMessage.MessageType.VOICE ||
                    msg.messageType == ChatMessage.MessageType.MUSIC ||
                    raw.startsWith("VOICE:") || raw.startsWith("voice_")
            NotesFilter.FILES -> msg.messageType == ChatMessage.MessageType.FILE
            NotesFilter.PINNED -> !msg.messageId.isNullOrBlank() && pinnedIds.contains(msg.messageId)
            else -> true
        }
    }

    @JvmStatic
    fun buildExportDocument(messages: List<ChatMessage>): String {
        val sb = StringBuilder()
        val ruLocale = Locale.forLanguageTag("ru")
        val exportDateFmt = SimpleDateFormat("d MMMM yyyy, HH:mm", ruLocale)
        val dayFmt = SimpleDateFormat("d MMMM yyyy", ruLocale)
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

        sb.append("# Заметки — Prime Messenger\n")
        sb.append("Экспортировано: ").append(exportDateFmt.format(Date())).append("\n")
        sb.append("Всего записей: ").append(messages.size).append("\n")

        var lastDay: String? = null
        for (msg in messages) {
            val day = dayFmt.format(Date(msg.timestamp))
            if (day != lastDay) {
                lastDay = day
                sb.append("\n## ").append(day).append("\n\n")
            }

            val time = msg.time?.takeIf { it.isNotBlank() } ?: timeFmt.format(Date(msg.timestamp))
            sb.append("- **[").append(time).append("]** ")

            if (msg.isReply && !msg.replyToText.isNullOrBlank()) {
                sb.append("(ответ на: «").append(stripFormattingTags(msg.replyToText).take(60)).append("») ")
            }

            val raw = msg.text.orEmpty().trim()
            val checklist = parseChecklist(raw)
            when {
                checklist != null -> {
                    if (!checklist.title.isNullOrBlank()) {
                        sb.append(checklist.title).append("\n")
                    } else {
                        sb.append("Список задач (").append(checklist.doneCount).append("/").append(checklist.totalCount).append(")\n")
                    }
                    for (item in checklist.items) {
                        sb.append("  - [").append(if (item.checked) "x" else " ").append("] ").append(item.text).append("\n")
                    }
                }
                msg.isSticker || msg.messageType == ChatMessage.MessageType.STICKER -> {
                    sb.append("[Стикер]\n")
                }
                msg.isVideoNote || raw.startsWith("VIDEO_NOTE:") -> {
                    sb.append("[Видеосообщение]\n")
                }
                msg.messageType == ChatMessage.MessageType.VOICE || raw.startsWith("VOICE:") -> {
                    val dur = msg.audioDuration?.takeIf { it.isNotBlank() } ?: ""
                    sb.append("[Голосовая заметка").append(if (dur.isNotEmpty()) " $dur" else "").append("]\n")
                }
                msg.messageType == ChatMessage.MessageType.MUSIC -> {
                    val title = msg.trackTitle?.takeIf { it.isNotBlank() } ?: msg.fileName ?: "Аудио"
                    val artist = msg.artistName?.takeIf { it.isNotBlank() }
                    sb.append("[Аудио: ").append(if (artist != null) "$artist — $title" else title).append("]\n")
                }
                msg.isMultiMedia -> {
                    val clean = stripFormattingTags(raw)
                    sb.append("[Медиа: ").append(msg.mediaItems.size).append("]")
                    if (clean.isNotEmpty() && !isDefaultMediaPlaceholder(clean)) {
                        sb.append(" ").append(clean)
                    }
                    sb.append("\n")
                }
                msg.messageType == ChatMessage.MessageType.IMAGE -> {
                    val clean = stripFormattingTags(raw)
                    sb.append("[Фото]")
                    if (clean.isNotEmpty() && !isDefaultMediaPlaceholder(clean)) {
                        sb.append(" ").append(clean)
                    }
                    sb.append("\n")
                }
                msg.messageType == ChatMessage.MessageType.VIDEO -> {
                    val clean = stripFormattingTags(raw)
                    sb.append("[Видео]")
                    if (clean.isNotEmpty() && !isDefaultMediaPlaceholder(clean)) {
                        sb.append(" ").append(clean)
                    }
                    sb.append("\n")
                }
                msg.messageType == ChatMessage.MessageType.FILE -> {
                    val name = msg.fileName?.takeIf { it.isNotBlank() } ?: "Файл"
                    val clean = stripFormattingTags(raw)
                    sb.append("[Файл: ").append(name).append("]")
                    if (clean.isNotEmpty() && !isDefaultMediaPlaceholder(clean)) {
                        sb.append(" ").append(clean)
                    }
                    sb.append("\n")
                }
                else -> {
                    val clean = stripFormattingTags(raw)
                    sb.append(clean.ifEmpty { "(пустая заметка)" }).append("\n")
                }
            }
        }
        return sb.toString()
    }

    private fun extractStyleAndBody(raw: String): Pair<ChecklistStyle, String> {
        var text = raw.trim()
        val colorMatcher = COLOR_PREFIX_PATTERN.matcher(text)
        if (colorMatcher.find()) {
            text = text.substring(colorMatcher.end()).trimStart()
        }
        var style = ChecklistStyle()
        val styleMatcher = LIST_STYLE_PREFIX_PATTERN.matcher(text)
        if (styleMatcher.find()) {
            val payload = styleMatcher.group(1).orEmpty()
            style = decodeStylePayload(payload)
            text = text.substring(styleMatcher.end()).trimStart()
        }
        if (text.startsWith("[RICH]")) {
            text = text.removePrefix("[RICH]").trimStart()
        }
        return style to text
    }

    private fun encodeStyleTag(style: ChecklistStyle): String {
        val parts = ArrayList<String>(4)
        parts.add("marker=${ChecklistStyle.normalizeMarker(style.marker)}")
        ChecklistStyle.normalizeColorHex(style.colorHex)?.let { parts.add("color=$it") }
        parts.add("progress=${if (style.showProgress) "1" else "0"}")
        parts.add("strike=${if (style.strikeDone) "1" else "0"}")
        return "[LIST_STYLE:${parts.joinToString(";")}]"
    }

    private fun decodeStylePayload(payload: String): ChecklistStyle {
        var marker = ChecklistStyle.MARKER_CHECKBOX
        var colorHex: String? = null
        var showProgress = true
        var strikeDone = true
        for (token in payload.split(';')) {
            val idx = token.indexOf('=')
            if (idx <= 0) continue
            val key = token.substring(0, idx).trim().lowercase(Locale.ROOT)
            val value = token.substring(idx + 1).trim()
            when (key) {
                "marker" -> marker = ChecklistStyle.normalizeMarker(value)
                "color" -> colorHex = ChecklistStyle.normalizeColorHex(value)
                "progress" -> showProgress = value != "0" && !value.equals("false", ignoreCase = true)
                "strike" -> strikeDone = value != "0" && !value.equals("false", ignoreCase = true)
            }
        }
        return ChecklistStyle(marker, colorHex, showProgress, strikeDone)
    }

    private fun isDefaultMediaPlaceholder(clean: String): Boolean {
        return clean.equals("Фотография", ignoreCase = true)
                || clean.equals("Фото", ignoreCase = true)
                || clean.equals("Видео", ignoreCase = true)
                || clean.equals("Видеозапись", ignoreCase = true)
                || clean.equals("Файл", ignoreCase = true)
                || clean.equals("Голосовое сообщение", ignoreCase = true)
    }

    private fun findUrlRanges(text: String): List<Pair<Int, Int>> {
        val ranges = ArrayList<Pair<Int, Int>>()
        val m = URL_PATTERN.matcher(text)
        while (m.find()) {
            ranges.add(m.start() to m.end())
        }
        return ranges
    }
}
