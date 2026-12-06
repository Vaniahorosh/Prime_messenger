package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesHelperTest {

    private fun msg(
        id: String = "id_1",
        text: String = "",
        type: ChatMessage.MessageType = ChatMessage.MessageType.TEXT,
        imagePath: String? = null,
        timestamp: Long = 1_710_000_000_000L
    ): ChatMessage {
        return ChatMessage(text, "14:30", "me", true, null, timestamp, imagePath, id).apply {
            messageType = type
        }
    }

    @Test
    fun isNotesTargetMatchesCanonicalAndAliases() {
        assertTrue(NotesHelper.isNotesTarget("Заметки"))
        assertTrue(NotesHelper.isNotesTarget("  заметки  "))
        assertTrue(NotesHelper.isNotesTarget("notes_chat_item"))
        assertTrue(NotesHelper.isNotesTarget("NOTES_CHAT_ITEM"))
        assertTrue(NotesHelper.isNotesTarget("Заметки (Избранное)"))
        assertTrue(NotesHelper.isNotesTarget("Notes"))
        assertTrue(NotesHelper.isNotesTarget("Избранное"))

        assertFalse(NotesHelper.isNotesTarget(null))
        assertFalse(NotesHelper.isNotesTarget(""))
        assertFalse(NotesHelper.isNotesTarget("Анна"))
        assertFalse(NotesHelper.isNotesTarget("notes_other"))
    }

    @Test
    fun parseChecklistSupportsVariousMarkersAndTitle() {
        val raw = """
            Покупки
            [ ] Хлеб
            [x] Молоко
            - [X] Кофе
            ☐ Сыр
            ☑ Масло
            ✓ Чай
        """.trimIndent()

        val parsed = NotesHelper.parseChecklist(raw)
        assertNotNull(parsed)
        assertEquals("Покупки", parsed!!.title)
        assertEquals(6, parsed.totalCount)
        assertEquals(4, parsed.doneCount)
        assertFalse(parsed.items[0].checked)
        assertEquals("Хлеб", parsed.items[0].text)
        assertTrue(parsed.items[1].checked)
        assertEquals("Молоко", parsed.items[1].text)
        assertTrue(parsed.items[2].checked)
        assertFalse(parsed.items[3].checked)
        assertTrue(parsed.items[4].checked)
        assertTrue(parsed.items[5].checked)

        val progress = NotesHelper.getChecklistProgress(raw)
        assertNotNull(progress)
        assertEquals(4, progress!!.done)
        assertEquals(6, progress.total)
        assertTrue(NotesHelper.isChecklistText(raw))
    }

    @Test
    fun parseChecklistIgnoresRichAndPlainText() {
        assertNull(NotesHelper.parseChecklist("Обычная заметка\nБез чекбоксов"))
        assertNull(NotesHelper.parseChecklist("[RICH]<p>[ ] Не чеклист</p>"))
        assertFalse(NotesHelper.isChecklistText("[RICH]<b>Текст</b>"))
    }

    @Test
    fun toggleChecklistItemPreservesPrefixTitleAndHandlesBounds() {
        val raw = "[COLOR:#FFAA00]Список дел\n[ ] Позвонить врачу\n[x] Купить билеты"

        val toggledFirst = NotesHelper.toggleChecklistItem(raw, 1)
        assertEquals("[COLOR:#FFAA00]Список дел\n[x] Позвонить врачу\n[x] Купить билеты", toggledFirst)

        val toggledSecondBack = NotesHelper.toggleChecklistItem(toggledFirst, 2)
        assertEquals("[COLOR:#FFAA00]Список дел\n[x] Позвонить врачу\n[ ] Купить билеты", toggledSecondBack)

        // Out-of-bounds and non-checklist line remain unchanged
        assertEquals(raw, NotesHelper.toggleChecklistItem(raw, 0))
        assertEquals(raw, NotesHelper.toggleChecklistItem(raw, -1))
        assertEquals(raw, NotesHelper.toggleChecklistItem(raw, 99))
    }

    @Test
    fun buildChecklistTextAndFormatSummary() {
        val built = NotesHelper.buildChecklistText("  Релиз  ", listOf("Тесты", "[x] Сборка", "  "))
        assertEquals("Релиз\n[ ] Тесты\n[x] Сборка", built)
        assertEquals("Список (1/2): Релиз", NotesHelper.formatChecklistSummary(built))

        val untitled = NotesHelper.buildChecklistText(null, listOf("Первая задача", "Вторая задача"))
        assertEquals("Список (0/2): Первая задача", NotesHelper.formatChecklistSummary(untitled))
    }

    @Test
    fun checklistStyleRoundTripAndTogglePreservesStyle() {
        val style = NotesHelper.ChecklistStyle(
            marker = NotesHelper.ChecklistStyle.MARKER_NUMBERED,
            colorHex = "#3B82F6",
            showProgress = false,
            strikeDone = false
        )
        val built = NotesHelper.buildChecklistText("Дорожная карта", listOf("Дизайн", "Сборка"), style)
        assertTrue(built.startsWith("[LIST_STYLE:"))

        val parsed = NotesHelper.parseChecklist(built)
        assertNotNull(parsed)
        assertEquals("Дорожная карта", parsed!!.title)
        assertEquals(NotesHelper.ChecklistStyle.MARKER_NUMBERED, parsed.style.marker)
        assertEquals("#3B82F6", parsed.style.colorHex)
        assertFalse(parsed.style.showProgress)
        assertFalse(parsed.style.strikeDone)
        assertEquals(2, parsed.totalCount)
        assertEquals(0, parsed.doneCount)

        val toggled = NotesHelper.toggleChecklistItem(built, 1)
        val parsedAfterToggle = NotesHelper.parseChecklist(toggled)
        assertNotNull(parsedAfterToggle)
        assertEquals(1, parsedAfterToggle!!.doneCount)
        assertTrue(parsedAfterToggle.items[0].checked)
        assertEquals(NotesHelper.ChecklistStyle.MARKER_NUMBERED, parsedAfterToggle.style.marker)
        assertEquals("#3B82F6", parsedAfterToggle.style.colorHex)
        assertFalse(parsedAfterToggle.style.showProgress)
        assertFalse(parsedAfterToggle.style.strikeDone)

        // stripFormattingTags removes [LIST_STYLE:...] cleanly
        val stripped = NotesHelper.stripFormattingTags(built)
        assertFalse(stripped.contains("LIST_STYLE"))
        assertEquals("Список (1/2): Дорожная карта", NotesHelper.formatChecklistSummary(toggled))
    }

    @Test
    fun stripFormattingTagsRemovesColorAndRichHtml() {
        val input = "[COLOR:#336699][RICH]<p>Привет &amp; <b>мир</b> &lt;1&gt;&nbsp;!</p>"
        assertEquals("Привет & мир <1> !", NotesHelper.stripFormattingTags(input))
        assertEquals("Простой текст", NotesHelper.stripFormattingTags("[COLOR:#112233]Простой текст"))
        assertEquals("", NotesHelper.stripFormattingTags("   "))
    }

    @Test
    fun extractHashtagsAndRangesSupportsCyrillicAndSkipsUrlFragments() {
        val text = "План #работа и #Идеи_2026 см. https://example.com/page#anchor и #работа снова"
        val tags = NotesHelper.extractHashtags(text)
        assertEquals(listOf("#работа", "#Идеи_2026"), tags)

        val ranges = NotesHelper.findHashtagRanges(text)
        assertEquals(3, ranges.size)
        assertEquals("#работа", ranges[0].tag)
        assertEquals("#работа", text.substring(ranges[0].start, ranges[0].end))
        assertEquals("#Идеи_2026", ranges[1].tag)
        assertEquals("#Идеи_2026", text.substring(ranges[1].start, ranges[1].end))
        assertEquals("#работа", ranges[2].tag)
    }

    @Test
    fun formatNotePreviewCoversAllMessageKinds() {
        assertEquals("Список (1/2): Задачи", NotesHelper.formatNotePreview(msg(text = "Задачи\n[x] А\n[ ] Б")))
        assertEquals("Важная мысль", NotesHelper.formatNotePreview(msg(text = "[RICH]<p>Важная <i>мысль</i></p>")))
        assertEquals("Голосовая заметка", NotesHelper.formatNotePreview(msg(type = ChatMessage.MessageType.VOICE, text = "VOICE:1.ogg")))
        assertEquals("Видеосообщение", NotesHelper.formatNotePreview(msg(text = "VIDEO_NOTE:v.mp4")))
        assertEquals("Стикер", NotesHelper.formatNotePreview(msg(type = ChatMessage.MessageType.STICKER, text = "STICKER:1")))

        val track = msg(type = ChatMessage.MessageType.MUSIC).apply {
            trackTitle = "Track"
            artistName = "Artist"
        }
        assertEquals("Artist — Track", NotesHelper.formatNotePreview(track))

        val multiPhoto = msg(type = ChatMessage.MessageType.IMAGE).apply {
            setMediaItems(
                listOf(
                    ChatMessage.MediaItem("/a.jpg", false, "00:00"),
                    ChatMessage.MediaItem("/b.jpg", false, "00:00")
                )
            )
        }
        assertEquals("Фото (2)", NotesHelper.formatNotePreview(multiPhoto))

        val fileMsg = msg(type = ChatMessage.MessageType.FILE, text = "Файл").apply {
            fileName = "report.pdf"
        }
        assertEquals("report.pdf", NotesHelper.formatNotePreview(fileMsg))
    }

    @Test
    fun matchesFilterCoversAllCategories() {
        val taskMsg = msg(id = "task", text = "[ ] Купить молоко")
        val textMsg = msg(id = "txt", text = "Заметка о проекте #план")
        val linkMsg = msg(id = "lnk", text = "Статья https://developer.android.com/jetpack")
        val photoMsg = msg(id = "img", type = ChatMessage.MessageType.IMAGE, imagePath = "/tmp/a.jpg")
        val voiceMsg = msg(id = "aud", type = ChatMessage.MessageType.VOICE, text = "VOICE:a.ogg")
        val fileMsg = msg(id = "fil", type = ChatMessage.MessageType.FILE).apply { fileName = "spec.pdf" }
        val pinnedIds = setOf("txt", "fil")

        assertTrue(NotesHelper.matchesFilter(taskMsg, NotesHelper.NotesFilter.ALL, pinnedIds))
        assertTrue(NotesHelper.matchesFilter(taskMsg, NotesHelper.NotesFilter.TASKS, pinnedIds))
        assertFalse(NotesHelper.matchesFilter(textMsg, NotesHelper.NotesFilter.TASKS, pinnedIds))

        assertTrue(NotesHelper.matchesFilter(textMsg, NotesHelper.NotesFilter.TEXT, pinnedIds))
        assertFalse(NotesHelper.matchesFilter(photoMsg, NotesHelper.NotesFilter.TEXT, pinnedIds))

        assertTrue(NotesHelper.matchesFilter(linkMsg, NotesHelper.NotesFilter.LINKS, pinnedIds))
        assertFalse(NotesHelper.matchesFilter(textMsg, NotesHelper.NotesFilter.LINKS, pinnedIds))

        assertTrue(NotesHelper.matchesFilter(photoMsg, NotesHelper.NotesFilter.MEDIA, pinnedIds))
        assertTrue(NotesHelper.matchesFilter(voiceMsg, NotesHelper.NotesFilter.AUDIO, pinnedIds))
        assertTrue(NotesHelper.matchesFilter(fileMsg, NotesHelper.NotesFilter.FILES, pinnedIds))

        assertTrue(NotesHelper.matchesFilter(textMsg, NotesHelper.NotesFilter.PINNED, pinnedIds))
        assertTrue(NotesHelper.matchesFilter(fileMsg, NotesHelper.NotesFilter.PINNED, pinnedIds))
        assertFalse(NotesHelper.matchesFilter(taskMsg, NotesHelper.NotesFilter.PINNED, pinnedIds))
    }

    @Test
    fun buildExportDocumentFormatsMarkdownWithChecklistsAndReplies() {
        val note1 = msg(id = "n1", text = "Список\n[x] Сделано\n[ ] В работе", timestamp = 1_710_000_000_000L)
        val note2 = msg(id = "n2", text = "[RICH]<p>Идея для <b>релиза</b></p>", timestamp = 1_710_000_060_000L).apply {
            setReplyToMessageId("n1")
            setReplyToText("[ ] В работе")
        }
        val doc = NotesHelper.buildExportDocument(listOf(note1, note2))
        assertTrue(doc.contains("# Заметки — Prime Messenger"))
        assertTrue(doc.contains("Всего записей: 2"))
        assertTrue(doc.contains("  - [x] Сделано"))
        assertTrue(doc.contains("  - [ ] В работе"))
        assertTrue(doc.contains("(ответ на: «[ ] В работе») Идея для релиза"))
    }

    @Test
    fun chatMessageFormatSummaryTextUsesNotesHelper() {
        assertEquals("Список (1/2): План", ChatMessage.formatSummaryText("План\n[x] 1\n[ ] 2"))
        assertEquals("Жирный текст", ChatMessage.formatSummaryText("[RICH]<b>Жирный</b> текст"))
    }
}
