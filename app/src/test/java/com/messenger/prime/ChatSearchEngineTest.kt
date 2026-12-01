package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ChatSearchEngineTest {

    private fun textMsg(
        id: String,
        text: String,
        isOutgoing: Boolean = true,
        timestamp: Long = System.currentTimeMillis(),
        sender: String = if (isOutgoing) "me" else "anna"
    ): ChatMessage {
        return ChatMessage(text, "12:00", sender, isOutgoing, null, timestamp, null, id)
    }

    @Test
    fun searchNormalizesYoAndSupportsMultiWordAndQuotedPhrases() {
        val now = System.currentTimeMillis()
        val m1 = textMsg("m1", "Приём документов перенесён на понедельник", timestamp = now - 5000)
        val m2 = textMsg("m2", "Назначена встреча завтра утром в офисе", timestamp = now - 4000)
        val m3 = textMsg("m3", "Завтра утром иду на встречу в парк", timestamp = now - 3000)

        val messages = listOf(m1, m2, m3)

        val yoMatches = ChatSearchEngine.searchMessages(
            null,
            "anna",
            null,
            messages,
            ChatSearchEngine.ChatSearchFilter(query = "прием перенесен")
        )
        assertEquals(1, yoMatches.size)
        assertEquals("m1", yoMatches[0].message.messageId)

        val phraseMatches = ChatSearchEngine.searchMessages(
            null,
            "anna",
            null,
            messages,
            ChatSearchEngine.ChatSearchFilter(query = "встреча \"завтра утром\"")
        )
        assertEquals(1, phraseMatches.size)
        assertEquals("m2", phraseMatches[0].message.messageId)
    }

    @Test
    fun searchStripsRichHtmlAndRespectsSenderAndTypeFilters() {
        val now = System.currentTimeMillis()
        val richMsg = textMsg("m_rich", "<b>Важный</b> <i>план</i>", isOutgoing = false, timestamp = now - 3000)
        val linkMsg = textMsg("m_link", "Посмотри макет https://prime.local/ui", isOutgoing = true, timestamp = now - 2000)
        val musicMsg = textMsg("m_music", "", isOutgoing = false, timestamp = now - 1000).apply {
            messageType = ChatMessage.MessageType.MUSIC
            artistName = "Kino"
            trackTitle = "Gruppa Krovi"
        }

        val messages = listOf(richMsg, linkMsg, musicMsg)

        val htmlTagAttempt = ChatSearchEngine.searchMessages(
            null,
            "anna",
            null,
            messages,
            ChatSearchEngine.ChatSearchFilter(query = "<b>")
        )
        assertTrue(htmlTagAttempt.isEmpty())

        val richWordMatch = ChatSearchEngine.searchMessages(
            null,
            "anna",
            null,
            messages,
            ChatSearchEngine.ChatSearchFilter(
                query = "важный план",
                senderFilter = ChatSearchEngine.SenderFilter.INCOMING
            )
        )
        assertEquals(1, richWordMatch.size)
        assertEquals("m_rich", richWordMatch[0].message.messageId)

        val linkMatches = ChatSearchEngine.searchMessages(
            null,
            "anna",
            null,
            messages,
            ChatSearchEngine.ChatSearchFilter(
                senderFilter = ChatSearchEngine.SenderFilter.OUTGOING,
                typeFilter = ChatSearchEngine.ContentTypeFilter.LINKS
            )
        )
        assertEquals(1, linkMatches.size)
        assertEquals("m_link", linkMatches[0].message.messageId)

        val musicMatches = ChatSearchEngine.searchMessages(
            null,
            "anna",
            null,
            messages,
            ChatSearchEngine.ChatSearchFilter(
                query = "gruppa",
                typeFilter = ChatSearchEngine.ContentTypeFilter.MUSIC
            )
        )
        assertEquals(1, musicMatches.size)
        assertEquals("m_music", musicMatches[0].message.messageId)
    }

    @Test
    fun searchFiltersByDateBoundsAndInlineDateKeywords() {
        val today = Calendar.getInstance()
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }

        val mYesterday = textMsg("m_yest", "Вчерашний отчёт готов", timestamp = yesterday.timeInMillis)
        val mToday = textMsg("m_today", "Сегодня созвон в 18:00", timestamp = today.timeInMillis)
        val messages = listOf(mYesterday, mToday)

        val bounds = ChatSearchEngine.dayBoundsForTimestamp(yesterday.timeInMillis)
        val byDateRange = ChatSearchEngine.searchMessages(
            null,
            "anna",
            null,
            messages,
            ChatSearchEngine.ChatSearchFilter(
                dateFromMs = bounds.first,
                dateToMs = bounds.second
            )
        )
        assertEquals(1, byDateRange.size)
        assertEquals("m_yest", byDateRange[0].message.messageId)

        val byInlineYesterday = ChatSearchEngine.searchMessages(
            null,
            "anna",
            null,
            messages,
            ChatSearchEngine.ChatSearchFilter(query = "вчера")
        )
        assertEquals(1, byInlineYesterday.size)
        assertEquals("m_yest", byInlineYesterday[0].message.messageId)
    }

    @Test
    fun extractKeyMomentsFindsImportantLinksReactionsMediaAndSkipsStickers() {
        val now = System.currentTimeMillis()
        val linkMsg = textMsg("m1", "Спецификация https://example.com/spec", timestamp = now - 5000)
        val planMsg = textMsg("m2", "Созвон завтра в 15:30 по релизу", timestamp = now - 4000)
        val reactedMsg = textMsg("m3", "Отлично, договорились", timestamp = now - 3000).apply {
            setReactionForUser("me", "👍")
        }
        val stickerMsg = textMsg("m4", "STICKER:pack:01", timestamp = now - 2000).apply {
            messageType = ChatMessage.MessageType.STICKER
        }
        val fileMsg = textMsg("m5", "", timestamp = now - 1000).apply {
            messageType = ChatMessage.MessageType.FILE
            fileName = "release_notes.pdf"
            fileSize = 2048L
        }

        val allMoments = ChatSearchEngine.extractKeyMoments(
            null,
            "anna",
            null,
            listOf(linkMsg, planMsg, reactedMsg, stickerMsg, fileMsg)
        )
        val ids = allMoments.map { it.messageId }
        assertEquals(listOf("m5", "m3", "m2", "m1"), ids)
        assertFalse(ids.contains("m4"))

        val linksOnly = ChatSearchEngine.extractKeyMoments(
            null,
            "anna",
            null,
            listOf(linkMsg, planMsg, reactedMsg, stickerMsg, fileMsg),
            categoryFilter = ChatSearchEngine.KeyMomentCategory.LINKS
        )
        assertEquals(1, linksOnly.size)
        assertEquals("m1", linksOnly[0].messageId)
        assertEquals("example.com", linksOnly[0].categoryLabel)
    }

    @Test
    fun handshakePayloadPreservesCleanStartFlag() {
        val parsedClean = AccountManager.parseProfilePayload("HANDSHAKE:login=alice;name=Alice;ver=42;clean=1")
        assertTrue(parsedClean.isCleanStart)

        val parsedNormal = AccountManager.parseProfilePayload("HANDSHAKE:login=alice;name=Alice;ver=42")
        assertFalse(parsedNormal.isCleanStart)
    }
}
