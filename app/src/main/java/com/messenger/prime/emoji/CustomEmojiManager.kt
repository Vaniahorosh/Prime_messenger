package com.messenger.prime.emoji

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.text.BreakIterator
import java.util.UUID

data class CustomEmojiItem(
    val id: String,
    val emoji: String,
    val name: String,
    val keywords: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

object CustomEmojiManager {

    private const val DIR_NAME = "custom_emojis"
    private const val META_FILE = "custom_emojis_meta.json"
    private val gson = Gson()

    @JvmStatic
    fun isValidSingleEmoji(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return false

        val iterator = BreakIterator.getCharacterInstance()
        iterator.setText(trimmed)
        val firstStart = iterator.first()
        val firstEnd = iterator.next()
        if (firstEnd == BreakIterator.DONE || firstEnd != trimmed.length) {
            return false
        }

        var hasEmojiCodePoint = false
        var i = firstStart
        while (i < firstEnd) {
            val cp = trimmed.codePointAt(i)
            val charCount = Character.charCount(cp)
            val type = Character.getType(cp)

            // Reject plain letters or digits
            if (Character.isLetterOrDigit(cp)) {
                return false
            }

            val isEmojiRange = (cp in 0x1F000..0x1FAFF) ||
                (cp in 0x2600..0x27BF) ||
                (cp in 0x2300..0x23FF) ||
                (cp in 0x2B00..0x2BFF) ||
                (cp in 0x1F1E6..0x1F1FF) ||
                type == Character.OTHER_SYMBOL.toInt()
            if (isEmojiRange) {
                hasEmojiCodePoint = true
            }
            i += charCount
        }
        return hasEmojiCodePoint
    }

    @JvmStatic
    fun getCustomEmojis(context: Context): List<CustomEmojiItem> {
        val metaFile = File(getDir(context), META_FILE)
        if (!metaFile.exists()) return emptyList()
        return try {
            val json = metaFile.readText()
            val type = object : TypeToken<List<CustomEmojiItem>>() {}.type
            val items: List<CustomEmojiItem> = gson.fromJson(json, type) ?: emptyList()
            items.filter { !it.emoji.isNullOrBlank() && isValidSingleEmoji(it.emoji) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @JvmStatic
    fun addCustomEmoji(
        context: Context,
        emojiInput: String,
        name: String = "",
        keywordsRaw: String = ""
    ): CustomEmojiItem? {
        val trimmedEmoji = emojiInput.trim()
        if (!isValidSingleEmoji(trimmedEmoji)) return null

        val cleanName = name.trim().ifBlank { trimmedEmoji }
        val keywords = parseKeywords(cleanName, keywordsRaw)
        val item = CustomEmojiItem(
            id = "ce_${UUID.randomUUID().toString().take(8)}",
            emoji = trimmedEmoji,
            name = cleanName,
            keywords = keywords
        )
        synchronized(this) {
            val current = getCustomEmojis(context).toMutableList()
            current.removeAll { it.emoji == trimmedEmoji }
            current.add(0, item)
            saveList(context, current)
        }
        return item
    }

    @JvmStatic
    fun deleteCustomEmoji(context: Context, id: String): Boolean {
        synchronized(this) {
            val current = getCustomEmojis(context).toMutableList()
            val target = current.find { it.id == id } ?: return false
            current.remove(target)
            saveList(context, current)
            return true
        }
    }

    @JvmStatic
    fun search(context: Context, query: String): List<CustomEmojiItem> {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return emptyList()
        return getCustomEmojis(context).filter { item ->
            item.emoji == trimmed ||
                item.name.lowercase().contains(trimmed) ||
                item.keywords.any { it.contains(trimmed) }
        }
    }

    private fun parseKeywords(name: String, raw: String): List<String> {
        val fromName = name.lowercase().split(" ", ",", ";").filter { it.isNotBlank() }
        val fromRaw = raw.lowercase().split(",", ";", " ").filter { it.isNotBlank() }
        return (fromName + fromRaw).distinct()
    }

    private fun getDir(context: Context): File {
        return File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }
    }

    private fun saveList(context: Context, items: List<CustomEmojiItem>) {
        try {
            val metaFile = File(getDir(context), META_FILE)
            metaFile.writeText(gson.toJson(items))
        } catch (_: Exception) {}
    }
}
