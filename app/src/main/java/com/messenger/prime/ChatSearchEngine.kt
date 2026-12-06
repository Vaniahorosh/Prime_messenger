package com.messenger.prime

import android.content.Context
import android.text.Html
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

object ChatSearchEngine {

    enum class SenderFilter {
        ALL,
        OUTGOING,
        INCOMING
    }

    enum class ContentTypeFilter {
        ALL,
        MEDIA,
        FILES,
        VOICE_VIDEO_NOTE,
        MUSIC,
        LINKS,
        REACTIONS,
        PINNED
    }

    enum class KeyMomentCategory {
        ALL,
        PINNED,
        LINKS,
        IMPORTANT,
        REACTIONS,
        MEDIA
    }

    data class ChatSearchFilter(
        val query: String = "",
        val dateFromMs: Long? = null,
        val dateToMs: Long? = null,
        val senderFilter: SenderFilter = SenderFilter.ALL,
        val typeFilter: ContentTypeFilter = ContentTypeFilter.ALL
    ) {
        fun hasActiveFilter(): Boolean {
            return query.isNotBlank()
                    || dateFromMs != null
                    || dateToMs != null
                    || senderFilter != SenderFilter.ALL
                    || typeFilter != ContentTypeFilter.ALL
        }
    }

    data class SearchMatch(
        val position: Int,
        val message: ChatMessage,
        val highlightToken: String?
    )

    data class KeyMomentItem(
        val messageId: String,
        val category: KeyMomentCategory,
        val categoryLabel: String,
        val title: String,
        val snippet: String,
        val senderLabel: String,
        val timestamp: Long,
        val formattedTime: String,
        val formattedDate: String,
        val isOutgoing: Boolean,
        val isPinned: Boolean,
        val reactionsSummary: String,
        val mediaPreviewPath: String?,
        val highlightQuery: String?,
        val priorityScore: Int
    )

    private val URL_REGEX = Pattern.compile(
        "(?:https?://|www\\.)[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+",
        Pattern.CASE_INSENSITIVE
    )
    private val EXPLICIT_DATE_REGEX = Pattern.compile(
        "\\b(?:\\d{1,2}[./-]\\d{1,2}(?:[./-]\\d{2,4})?|\\d{4}-\\d{2}-\\d{2}|\\d{1,2}:\\d{2})\\b"
    )
    private val HTML_TAG_REGEX = Pattern.compile("<[^>]+>")

    private val IMPORTANT_KEYWORDS = listOf(
        "сегодня", "завтра", "послезавтра", "встреч", "созвон", "дедлайн", "важно",
        "напомн", "парол", "код", "адрес", "билет", "заказ", "договор", "оплат",
        "перевод", "итого", "план", "номер", "карта", "приход", "приед", "успеть",
        "список", "нужно", "сделать"
    )

    private data class ParsedQuery(
        val phrases: List<String>,
        val tokens: List<String>,
        val firstHighlight: String?,
        val inlineDateStartMs: Long?,
        val inlineDateEndMs: Long?
    )

    @JvmStatic
    fun normalizeForSearch(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim()
            .lowercase(Locale.forLanguageTag("ru"))
            .replace('ё', 'е')
            .replace("\\s+".toRegex(), " ")
    }

    @JvmStatic
    fun extractReadableText(msg: ChatMessage?): String {
        if (msg == null) return ""
        val raw = msg.cleanText.orEmpty()
        if (raw.isEmpty()) return ""
        if (raw.startsWith("VIDEO_NOTE:") || raw.startsWith("vn_")) return "Видеосообщение"
        if (raw.startsWith("VOICE:") || raw.startsWith("voice_")) return "Голосовое сообщение"
        if (raw.startsWith("STICKER:")) return ""

        var cleaned = raw
        val checklist = NotesHelper.parseChecklist(cleaned)
        if (checklist != null) {
            val parts = ArrayList<String>()
            if (!checklist.title.isNullOrBlank()) parts.add(checklist.title)
            for (item in checklist.items) {
                if (item.text.isNotBlank()) parts.add(item.text)
            }
            return parts.joinToString(" ").replace("\\s+".toRegex(), " ").trim()
        }
        if (msg.isRichFormatted || (cleaned.contains("<") && cleaned.contains(">"))) {
            cleaned = try {
                Html.fromHtml(cleaned, Html.FROM_HTML_MODE_COMPACT)?.toString()
                    ?: HTML_TAG_REGEX.matcher(cleaned).replaceAll(" ")
            } catch (_: Throwable) {
                HTML_TAG_REGEX.matcher(cleaned).replaceAll(" ")
            }
        }
        return cleaned.replace('\u00A0', ' ')
            .replace("\\s+".toRegex(), " ")
            .trim()
    }

    @JvmStatic
    fun searchMessages(
        context: Context?,
        targetUsername: String?,
        deviceAddress: String?,
        messages: List<ChatMessage>?,
        filter: ChatSearchFilter
    ): List<SearchMatch> {
        if (messages.isNullOrEmpty() || !filter.hasActiveFilter()) return emptyList()

        val pinnedIds = loadPinnedIdSet(context, targetUsername, deviceAddress)
        val parsed = parseSmartQuery(filter.query)

        val matches = ArrayList<SearchMatch>()
        for (i in messages.indices) {
            val msg = messages[i]
            if (!matchesSender(msg, filter.senderFilter)) continue
            if (!matchesType(msg, filter.typeFilter, pinnedIds)) continue

            val effectiveFrom = filter.dateFromMs ?: parsed.inlineDateStartMs
            val effectiveTo = filter.dateToMs ?: parsed.inlineDateEndMs
            if (effectiveFrom != null && msg.timestamp < effectiveFrom) continue
            if (effectiveTo != null && msg.timestamp > effectiveTo) continue

            if (parsed.phrases.isNotEmpty() || parsed.tokens.isNotEmpty()) {
                val searchable = buildSearchableText(msg)
                var allMatched = true
                for (phrase in parsed.phrases) {
                    if (!searchable.contains(phrase)) {
                        allMatched = false
                        break
                    }
                }
                if (allMatched) {
                    for (token in parsed.tokens) {
                        val isInlineDateToken = parsed.inlineDateStartMs != null && isDateLiteralToken(token)
                        if (!isInlineDateToken && !searchable.contains(token)) {
                            allMatched = false
                            break
                        }
                    }
                }
                if (!allMatched) continue
            }

            matches.add(SearchMatch(i, msg, parsed.firstHighlight))
        }
        return matches
    }

    @JvmStatic
    @JvmOverloads
    fun extractKeyMoments(
        context: Context?,
        targetUsername: String?,
        deviceAddress: String?,
        messages: List<ChatMessage>?,
        categoryFilter: KeyMomentCategory = KeyMomentCategory.ALL,
        query: String = "",
        dateFromMs: Long? = null,
        dateToMs: Long? = null
    ): List<KeyMomentItem> {
        if (messages.isNullOrEmpty()) return emptyList()

        val pinnedIds = loadPinnedIdSet(context, targetUsername, deviceAddress)
        val parsed = parseSmartQuery(query)
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFormat = SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("ru"))
        val peerDisplayName = if (!targetUsername.isNullOrBlank()) targetUsername else "Собеседник"

        val items = ArrayList<KeyMomentItem>()
        for (msg in messages) {
            if (msg.messageId.isNullOrBlank()) continue
            if (msg.isSticker || msg.messageType == ChatMessage.MessageType.STICKER) continue

            val effectiveFrom = dateFromMs ?: parsed.inlineDateStartMs
            val effectiveTo = dateToMs ?: parsed.inlineDateEndMs
            if (effectiveFrom != null && msg.timestamp < effectiveFrom) continue
            if (effectiveTo != null && msg.timestamp > effectiveTo) continue

            val isPinned = pinnedIds.contains(msg.messageId)
            val cleanText = extractReadableText(msg)
            val firstUrl = extractFirstUrl(cleanText)
            val hasReactions = msg.reactionsMap.isNotEmpty() || !msg.reaction.isNullOrBlank()
            val isMediaOrFile = isMediaOrFileMessage(msg)
            val importantReason = detectImportantTextReason(msg, cleanText)

            val matchedCategories = linkedSetOf<KeyMomentCategory>()
            if (isPinned) matchedCategories.add(KeyMomentCategory.PINNED)
            if (firstUrl != null) matchedCategories.add(KeyMomentCategory.LINKS)
            if (importantReason != null) matchedCategories.add(KeyMomentCategory.IMPORTANT)
            if (hasReactions) matchedCategories.add(KeyMomentCategory.REACTIONS)
            if (isMediaOrFile) matchedCategories.add(KeyMomentCategory.MEDIA)

            if (matchedCategories.isEmpty()) continue
            if (categoryFilter != KeyMomentCategory.ALL && categoryFilter !in matchedCategories) continue

            if (parsed.phrases.isNotEmpty() || parsed.tokens.isNotEmpty()) {
                val searchable = buildSearchableText(msg)
                var textOk = true
                for (phrase in parsed.phrases) {
                    if (!searchable.contains(phrase)) {
                        textOk = false
                        break
                    }
                }
                if (textOk) {
                    for (token in parsed.tokens) {
                        val isInlineDateToken = parsed.inlineDateStartMs != null && isDateLiteralToken(token)
                        if (!isInlineDateToken && !searchable.contains(token)) {
                            textOk = false
                            break
                        }
                    }
                }
                if (!textOk) continue
            }

            val primaryCategory = when {
                categoryFilter != KeyMomentCategory.ALL -> categoryFilter
                isPinned -> KeyMomentCategory.PINNED
                firstUrl != null -> KeyMomentCategory.LINKS
                importantReason != null -> KeyMomentCategory.IMPORTANT
                hasReactions -> KeyMomentCategory.REACTIONS
                else -> KeyMomentCategory.MEDIA
            }

            val reactionsSummary = buildReactionsSummary(msg)
            val categoryLabel = when (primaryCategory) {
                KeyMomentCategory.PINNED -> "Закреплено"
                KeyMomentCategory.LINKS -> extractHostOrLabel(firstUrl)
                KeyMomentCategory.IMPORTANT -> importantReason ?: "Важное"
                KeyMomentCategory.REACTIONS -> if (reactionsSummary.isNotEmpty()) "Реакция · $reactionsSummary" else "Реакция"
                KeyMomentCategory.MEDIA -> describeMediaLabel(msg)
                KeyMomentCategory.ALL -> "Ключевой момент"
            }

            val title = buildMomentTitle(msg, primaryCategory, cleanText, firstUrl)
            val snippet = buildMomentSnippet(msg, primaryCategory, cleanText, firstUrl, reactionsSummary)
            val senderLabel = if (msg.isOutgoing) "Вы" else (msg.senderLogin?.takeIf { it.isNotBlank() } ?: peerDisplayName)
            val previewPath = resolvePreviewImagePath(msg)
            val highlight = parsed.firstHighlight ?: firstUrl

            var score = 0
            if (isPinned) score += 40
            if (firstUrl != null) score += 20
            if (importantReason != null) score += 15
            if (hasReactions) score += 10

            val formattedTime = msg.time?.takeIf { it.isNotBlank() } ?: timeFormat.format(Date(msg.timestamp))
            val formattedDate = formatShortRussianDate(msg.timestamp, dateFormat)

            items.add(
                KeyMomentItem(
                    messageId = msg.messageId,
                    category = primaryCategory,
                    categoryLabel = categoryLabel,
                    title = title,
                    snippet = snippet,
                    senderLabel = senderLabel,
                    timestamp = msg.timestamp,
                    formattedTime = formattedTime,
                    formattedDate = formattedDate,
                    isOutgoing = msg.isOutgoing,
                    isPinned = isPinned,
                    reactionsSummary = reactionsSummary,
                    mediaPreviewPath = previewPath,
                    highlightQuery = highlight,
                    priorityScore = score
                )
            )
        }

        items.sortWith(
            compareByDescending<KeyMomentItem> {
                if (categoryFilter == KeyMomentCategory.ALL && it.isPinned) 1 else 0
            }.thenByDescending { it.timestamp }
        )
        return items
    }

    @JvmStatic
    fun dayBoundsForTimestamp(timestampMs: Long): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestampMs
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val end = cal.timeInMillis
        return start to end
    }

    @JvmStatic
    fun formatDateBadge(timestampMs: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val sameDay = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
        if (sameDay) return "Сегодня"

        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (yesterday.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            yesterday.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
        ) {
            return "Вчера"
        }

        val pattern = if (now.get(Calendar.YEAR) == target.get(Calendar.YEAR)) "d MMM" else "d MMM yyyy"
        return SimpleDateFormat(pattern, Locale.forLanguageTag("ru")).format(Date(timestampMs))
    }

    private fun formatShortRussianDate(timestampMs: Long, fallbackFmt: SimpleDateFormat): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timestampMs }
        if (now.get(Calendar.YEAR) == target.get(Calendar.YEAR)) {
            if (now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)) return "Сегодня"
            val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
            if (yesterday.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                yesterday.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
            ) {
                return "Вчера"
            }
            return SimpleDateFormat("d MMM", Locale.forLanguageTag("ru")).format(Date(timestampMs))
        }
        return fallbackFmt.format(Date(timestampMs))
    }

    private fun parseSmartQuery(rawQuery: String): ParsedQuery {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            return ParsedQuery(emptyList(), emptyList(), null, null, null)
        }

        val phrases = ArrayList<String>()
        val remainder = StringBuilder()
        var idx = 0
        while (idx < trimmed.length) {
            if (trimmed[idx] == '"') {
                val endQuote = trimmed.indexOf('"', idx + 1)
                if (endQuote > idx + 1) {
                    val phrase = normalizeForSearch(trimmed.substring(idx + 1, endQuote))
                    if (phrase.isNotEmpty()) phrases.add(phrase)
                    idx = endQuote + 1
                    continue
                }
            }
            remainder.append(trimmed[idx])
            idx++
        }

        val rawTokens = normalizeForSearch(remainder.toString())
            .split(" ")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        var inlineStart: Long? = null
        var inlineEnd: Long? = null
        for (token in rawTokens) {
            val parsedDay = tryParseDateToken(token)
            if (parsedDay != null) {
                inlineStart = parsedDay.first
                inlineEnd = parsedDay.second
                break
            }
        }

        val firstHighlight = phrases.firstOrNull()
            ?: rawTokens.firstOrNull { !isDateLiteralToken(it) }
            ?: rawTokens.firstOrNull()

        return ParsedQuery(phrases, rawTokens, firstHighlight, inlineStart, inlineEnd)
    }

    private fun isDateLiteralToken(token: String): Boolean {
        return tryParseDateToken(token) != null
    }

    private fun tryParseDateToken(token: String): Pair<Long, Long>? {
        if (token == "сегодня") {
            return dayBoundsForTimestamp(System.currentTimeMillis())
        }
        if (token == "вчера") {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
            return dayBoundsForTimestamp(cal.timeInMillis)
        }
        val formats = listOf("dd.MM.yyyy", "yyyy-MM-dd", "dd/MM/yyyy", "dd-MM-yyyy")
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val date = sdf.parse(token)
                if (date != null) return dayBoundsForTimestamp(date.time)
            } catch (_: Exception) {}
        }
        if (token.matches(Regex("\\d{1,2}\\.\\d{1,2}"))) {
            val parts = token.split(".")
            val day = parts[0].toIntOrNull()
            val month = parts[1].toIntOrNull()
            if (day != null && month != null && day in 1..31 && month in 1..12) {
                val cal = Calendar.getInstance()
                cal.set(Calendar.MONTH, month - 1)
                cal.set(Calendar.DAY_OF_MONTH, day)
                return dayBoundsForTimestamp(cal.timeInMillis)
            }
        }
        return null
    }

    private fun matchesSender(msg: ChatMessage, filter: SenderFilter): Boolean {
        return when (filter) {
            SenderFilter.ALL -> true
            SenderFilter.OUTGOING -> msg.isOutgoing
            SenderFilter.INCOMING -> !msg.isOutgoing
        }
    }

    private fun matchesType(
        msg: ChatMessage,
        filter: ContentTypeFilter,
        pinnedIds: Set<String>
    ): Boolean {
        return when (filter) {
            ContentTypeFilter.ALL -> true
            ContentTypeFilter.MEDIA -> {
                val t = msg.messageType
                !msg.isVideoNote && !msg.isSticker && (
                    msg.isMultiMedia ||
                        t == ChatMessage.MessageType.IMAGE ||
                        t == ChatMessage.MessageType.VIDEO
                    )
            }
            ContentTypeFilter.FILES -> msg.messageType == ChatMessage.MessageType.FILE
            ContentTypeFilter.VOICE_VIDEO_NOTE -> {
                msg.messageType == ChatMessage.MessageType.VOICE || msg.isVideoNote
            }
            ContentTypeFilter.MUSIC -> msg.messageType == ChatMessage.MessageType.MUSIC
            ContentTypeFilter.LINKS -> extractFirstUrl(extractReadableText(msg)) != null
            ContentTypeFilter.REACTIONS -> msg.reactionsMap.isNotEmpty() || !msg.reaction.isNullOrBlank()
            ContentTypeFilter.PINNED -> !msg.messageId.isNullOrBlank() && pinnedIds.contains(msg.messageId)
        }
    }

    private fun buildSearchableText(msg: ChatMessage): String {
        val sb = StringBuilder()
        val cleanText = extractReadableText(msg)
        if (cleanText.isNotEmpty()) sb.append(cleanText).append(' ')
        if (!msg.fileName.isNullOrBlank()) sb.append(msg.fileName).append(' ')
        if (!msg.trackTitle.isNullOrBlank()) sb.append(msg.trackTitle).append(' ')
        if (!msg.artistName.isNullOrBlank()) sb.append(msg.artistName).append(' ')
        if (!msg.replyToText.isNullOrBlank()) sb.append(msg.replyToText).append(' ')
        if (!msg.replyToSender.isNullOrBlank()) sb.append(msg.replyToSender).append(' ')
        if (!msg.senderLogin.isNullOrBlank()) sb.append(msg.senderLogin).append(' ')
        if (!msg.stickerPackName.isNullOrBlank()) sb.append(msg.stickerPackName).append(' ')
        if (msg.timestamp > 0L) {
            sb.append(SimpleDateFormat("dd.MM.yyyy d MMMM yyyy", Locale.forLanguageTag("ru")).format(Date(msg.timestamp))).append(' ')
        }
        return normalizeForSearch(sb.toString())
    }

    private fun loadPinnedIdSet(
        context: Context?,
        targetUsername: String?,
        deviceAddress: String?
    ): Set<String> {
        if (context == null) return emptySet()
        val pinned = ChatHistoryManager.getPinnedMessages(context, targetUsername, deviceAddress)
        if (pinned.isNullOrEmpty()) return emptySet()
        return pinned.mapNotNull { it.id }.toSet()
    }

    private fun extractFirstUrl(text: String): String? {
        if (text.isEmpty()) return null
        val matcher = URL_REGEX.matcher(text)
        return if (matcher.find()) matcher.group() else null
    }

    private fun extractHostOrLabel(url: String?): String {
        if (url.isNullOrBlank()) return "Ссылка"
        val clean = url.removePrefix("https://").removePrefix("http://").removePrefix("www.")
        val slash = clean.indexOf('/')
        val host = if (slash > 0) clean.substring(0, slash) else clean
        return if (host.length in 3..28) host else "Ссылка"
    }

    private fun detectImportantTextReason(msg: ChatMessage, cleanText: String): String? {
        if (cleanText.isBlank()) return null
        if (EXPLICIT_DATE_REGEX.matcher(cleanText).find()) return "Дата или время"
        val lower = normalizeForSearch(cleanText)
        for (kw in IMPORTANT_KEYWORDS) {
            if (lower.contains(kw)) return "Договорённость"
        }
        if (cleanText.contains("?") && cleanText.length >= 12) return "Вопрос"
        if (msg.isRichFormatted) return "Форматированная заметка"
        if (cleanText.length >= 140) return "Подробное сообщение"
        return null
    }

    private fun isMediaOrFileMessage(msg: ChatMessage): Boolean {
        val t = msg.messageType
        return msg.isMultiMedia
                || msg.isVideoNote
                || t == ChatMessage.MessageType.IMAGE
                || t == ChatMessage.MessageType.VIDEO
                || t == ChatMessage.MessageType.FILE
                || t == ChatMessage.MessageType.VOICE
                || t == ChatMessage.MessageType.MUSIC
    }

    private fun describeMediaLabel(msg: ChatMessage): String {
        if (msg.isVideoNote) return "Видеосообщение"
        if (msg.isMultiMedia) {
            val count = msg.mediaItems?.size ?: 0
            return if (count > 1) "Медиагруппа · $count" else "Медиа"
        }
        return when (msg.messageType) {
            ChatMessage.MessageType.IMAGE -> "Фото"
            ChatMessage.MessageType.VIDEO -> "Видео"
            ChatMessage.MessageType.FILE -> "Файл"
            ChatMessage.MessageType.VOICE -> {
                val dur = msg.audioDuration?.takeIf { it.isNotBlank() }
                if (dur != null) "Голосовое · $dur" else "Голосовое"
            }
            ChatMessage.MessageType.MUSIC -> "Музыка"
            else -> "Медиа"
        }
    }

    private fun buildReactionsSummary(msg: ChatMessage): String {
        val map = msg.reactionsMap
        if (map.isNotEmpty()) {
            val values = map.values.filter { !it.isNullOrBlank() }
            if (values.isNotEmpty()) {
                val distinct = values.distinct().take(3).joinToString(" ")
                return if (values.size > 1) "$distinct · ${values.size}" else distinct
            }
        }
        return msg.reaction?.takeIf { it.isNotBlank() } ?: ""
    }

    private fun buildMomentTitle(
        msg: ChatMessage,
        category: KeyMomentCategory,
        cleanText: String,
        firstUrl: String?
    ): String {
        if (NotesHelper.isChecklistText(msg.text)) {
            return NotesHelper.formatChecklistSummary(msg.text)
        }
        if (category == KeyMomentCategory.MEDIA) {
            if (!msg.fileName.isNullOrBlank()) return msg.fileName
            if (msg.messageType == ChatMessage.MessageType.MUSIC && !msg.trackTitle.isNullOrBlank()) {
                return if (!msg.artistName.isNullOrBlank()) "${msg.artistName} — ${msg.trackTitle}" else msg.trackTitle
            }
        }
        if (category == KeyMomentCategory.LINKS && firstUrl != null) {
            val withoutUrl = cleanText.replace(firstUrl, "").trim()
            return if (withoutUrl.isNotEmpty()) withoutUrl else firstUrl
        }
        if (cleanText.isNotBlank()) return cleanText
        if (!msg.fileName.isNullOrBlank()) return msg.fileName
        if (msg.messageType == ChatMessage.MessageType.MUSIC && !msg.trackTitle.isNullOrBlank()) {
            return if (!msg.artistName.isNullOrBlank()) "${msg.artistName} — ${msg.trackTitle}" else msg.trackTitle
        }
        return describeMediaLabel(msg)
    }

    private fun buildMomentSnippet(
        msg: ChatMessage,
        category: KeyMomentCategory,
        cleanText: String,
        firstUrl: String?,
        reactionsSummary: String
    ): String {
        return when (category) {
            KeyMomentCategory.LINKS -> firstUrl ?: cleanText
            KeyMomentCategory.MEDIA -> {
                if (cleanText.isNotBlank() && cleanText != describeMediaLabel(msg)) {
                    cleanText
                } else if (!msg.fileName.isNullOrBlank() && msg.fileSize > 0L) {
                    formatReadableFileSize(msg.fileSize)
                } else {
                    describeMediaLabel(msg)
                }
            }
            KeyMomentCategory.REACTIONS -> {
                if (cleanText.isNotBlank()) cleanText
                else if (reactionsSummary.isNotEmpty()) "Реакция: $reactionsSummary"
                else describeMediaLabel(msg)
            }
            else -> if (cleanText.isNotBlank()) cleanText else describeMediaLabel(msg)
        }
    }

    private fun resolvePreviewImagePath(msg: ChatMessage): String? {
        if (msg.isMultiMedia) {
            val first = msg.mediaItems?.firstOrNull { !it.path.isNullOrBlank() }
            if (first != null) return first.path
        }
        val path = msg.imagePath
        if (!path.isNullOrBlank() && !path.startsWith("MULTI:") &&
            (msg.messageType == ChatMessage.MessageType.IMAGE || msg.messageType == ChatMessage.MessageType.VIDEO || msg.isVideoNote)
        ) {
            return path
        }
        return null
    }

    private fun formatReadableFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes Б"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f КБ", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f МБ", mb)
    }
}
