package com.messenger.prime.emoji

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiDataTest {

    @Test
    fun allCategoriesHaveEmojisExceptCustom() {
        for (category in EmojiCategory.entries) {
            if (category == EmojiCategory.CUSTOM) continue
            val items = EmojiData.getByCategory(category, null)
            assertTrue("Category ${category.name} should not be empty", items.isNotEmpty())
        }
    }

    @Test
    fun expandedSmileysAndFlagsAreSearchable() {
        val melting = EmojiData.search("таю")
        assertTrue(melting.contains("🫠"))

        val flags = EmojiData.getByCategory(EmojiCategory.FLAGS, null)
        assertTrue(flags.size >= 15)
        assertTrue(EmojiData.search("япония").contains("🇯🇵"))
        assertFalse(EmojiData.search("nonexistent_xyz_query_123").isNotEmpty())
    }

    @Test
    fun customEmojiValidationAcceptsOnlySingleEmoji() {
        assertTrue(CustomEmojiManager.isValidSingleEmoji("🫠"))
        assertTrue(CustomEmojiManager.isValidSingleEmoji("❤️‍🔥"))
        assertTrue(CustomEmojiManager.isValidSingleEmoji("🇯🇵"))
        assertTrue(CustomEmojiManager.isValidSingleEmoji("  🔥  "))

        assertFalse(CustomEmojiManager.isValidSingleEmoji(""))
        assertFalse(CustomEmojiManager.isValidSingleEmoji("abc"))
        assertFalse(CustomEmojiManager.isValidSingleEmoji("123"))
        assertFalse(CustomEmojiManager.isValidSingleEmoji("(づ｡◕‿‿◕｡)づ"))
        assertFalse(CustomEmojiManager.isValidSingleEmoji("😀😂"))
    }
}
