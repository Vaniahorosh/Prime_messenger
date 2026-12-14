package com.messenger.prime

import android.content.Context
import android.content.Intent

object ArchiveManager {
    private const val PREFS_NAME = "PrimeLocalDB"
    const val ACTION_ARCHIVE_CHANGED = "com.messenger.prime.ARCHIVE_CHANGED"

    private const val KEY_ARCHIVE_ENABLED = "archive_enabled"
    private const val KEY_ARCHIVED_IDS = "archived_chat_ids_v1"
    private const val KEY_ARCHIVED_PINNED_IDS = "archive_pinned_ids_v1"
    private const val KEY_ARCHIVED_PIN_ORDER_PREFIX = "archive_pin_order_"

    // Archive customization keys
    private const val KEY_CUSTOM_TITLE = "archive_custom_title"
    private const val KEY_CUSTOM_SUBTITLE = "archive_custom_subtitle"
    private const val KEY_CUSTOM_ICON = "archive_custom_icon" // "archive" | "book" | "lock" | "star" | "hide"
    private const val KEY_CUSTOM_ACCENT = "archive_custom_accent" // "default" | "indigo" | "emerald" | "amber" | "rose" | "mono"
    private const val KEY_SHOW_HEADER_ICON = "archive_show_header_icon"
    private const val KEY_HIDE_PREVIEWS = "archive_hide_previews"
    private const val KEY_HIDE_AVATARS = "archive_hide_avatars"
    private const val KEY_COMPACT_MODE = "archive_compact_mode"
    private const val KEY_SHOW_COUNT = "archive_show_count"
    private const val KEY_SORT_ORDER = "archive_sort_order" // "recent" | "name" | "unread"
    private const val KEY_PINNED_FIRST = "archive_pinned_first"
    private const val KEY_KEEP_ON_NEW_MESSAGE = "archive_keep_on_new_message"
    private const val KEY_AUTO_MUTE = "archive_auto_mute"
    private const val KEY_SWIPE_ACTION = "archive_swipe_action" // "unarchive" | "pin" | "none"

    @JvmStatic
    fun isArchiveEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ARCHIVE_ENABLED, true)
    }

    @JvmStatic
    fun setArchiveEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ARCHIVE_ENABLED, enabled)
            .apply()
        notifyArchiveChanged(context)
    }

    @JvmStatic
    fun getArchivedIds(context: Context): Set<String> {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = sp.getStringSet(KEY_ARCHIVED_IDS, emptySet()) ?: emptySet()
        return raw.map { normalizeKey(it) }.filter { it.isNotEmpty() }.toSet()
    }

    @JvmStatic
    fun isArchived(context: Context, id: String?, name: String? = null): Boolean {
        if (!isArchiveEnabled(context)) return false
        val archived = getArchivedIds(context)
        if (archived.isEmpty()) return false
        val normId = normalizeKey(id)
        if (normId.isNotEmpty() && archived.contains(normId)) return true
        val normName = normalizeKey(name)
        if (normName.isNotEmpty() && archived.contains(normName)) return true
        if (normId == "notes_chat_item" || normName == "заметки") {
            return archived.contains("notes_chat_item") || archived.contains("заметки")
        }
        if (normId == "ai_prime_chat" || normName == "ai prime chat") {
            return archived.contains("ai_prime_chat") || archived.contains("ai prime chat")
        }
        return false
    }

    @JvmStatic
    fun archiveItems(context: Context, ids: Collection<String>) {
        if (ids.isEmpty()) return
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (sp.getStringSet(KEY_ARCHIVED_IDS, emptySet()) ?: emptySet())
            .map { normalizeKey(it) }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        ids.forEach { raw ->
            val norm = normalizeKey(raw)
            if (norm.isNotEmpty()) updated.add(norm)
        }
        sp.edit().putStringSet(KEY_ARCHIVED_IDS, updated).apply()
        notifyArchiveChanged(context)
    }

    @JvmStatic
    fun unarchiveItems(context: Context, ids: Collection<String>) {
        if (ids.isEmpty()) return
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (sp.getStringSet(KEY_ARCHIVED_IDS, emptySet()) ?: emptySet())
            .map { normalizeKey(it) }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        val updatedPinned = (sp.getStringSet(KEY_ARCHIVED_PINNED_IDS, emptySet()) ?: emptySet())
            .map { normalizeKey(it) }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        ids.forEach { raw ->
            val norm = normalizeKey(raw)
            updated.remove(norm)
            updatedPinned.remove(norm)
            if (norm == "notes_chat_item" || norm == "заметки") {
                updated.remove("notes_chat_item")
                updated.remove("заметки")
                updatedPinned.remove("notes_chat_item")
                updatedPinned.remove("заметки")
            }
            if (norm == "ai_prime_chat" || norm == "ai prime chat") {
                updated.remove("ai_prime_chat")
                updated.remove("ai prime chat")
                updatedPinned.remove("ai_prime_chat")
                updatedPinned.remove("ai prime chat")
            }
        }
        sp.edit()
            .putStringSet(KEY_ARCHIVED_IDS, updated)
            .putStringSet(KEY_ARCHIVED_PINNED_IDS, updatedPinned)
            .apply()
        notifyArchiveChanged(context)
    }

    @JvmStatic
    fun isPinnedInArchive(context: Context, id: String?, name: String? = null): Boolean {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pinned = (sp.getStringSet(KEY_ARCHIVED_PINNED_IDS, emptySet()) ?: emptySet())
            .map { normalizeKey(it) }
            .filter { it.isNotEmpty() }
            .toSet()
        if (pinned.isEmpty()) return false
        val normId = normalizeKey(id)
        if (normId.isNotEmpty() && pinned.contains(normId)) return true
        val normName = normalizeKey(name)
        if (normName.isNotEmpty() && pinned.contains(normName)) return true
        if (normId == "notes_chat_item" || normName == "заметки") {
            return pinned.contains("notes_chat_item") || pinned.contains("заметки")
        }
        if (normId == "ai_prime_chat" || normName == "ai prime chat") {
            return pinned.contains("ai_prime_chat") || pinned.contains("ai prime chat")
        }
        return false
    }

    @JvmStatic
    fun setPinnedInArchive(context: Context, keys: Collection<String>, pinned: Boolean) {
        if (keys.isEmpty()) return
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (sp.getStringSet(KEY_ARCHIVED_PINNED_IDS, emptySet()) ?: emptySet())
            .map { normalizeKey(it) }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        keys.forEach { raw ->
            val norm = normalizeKey(raw)
            if (norm.isEmpty()) return@forEach
            if (pinned) {
                updated.add(norm)
            } else {
                updated.remove(norm)
                if (norm == "notes_chat_item" || norm == "заметки") {
                    updated.remove("notes_chat_item")
                    updated.remove("заметки")
                }
                if (norm == "ai_prime_chat" || norm == "ai prime chat") {
                    updated.remove("ai_prime_chat")
                    updated.remove("ai prime chat")
                }
            }
        }
        sp.edit().putStringSet(KEY_ARCHIVED_PINNED_IDS, updated).apply()
        notifyArchiveChanged(context)
    }

    @JvmStatic
    fun getArchivePinOrder(context: Context, id: String?): Int {
        val norm = normalizeKey(id)
        if (norm.isEmpty()) return Int.MAX_VALUE
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_ARCHIVED_PIN_ORDER_PREFIX + norm, Int.MAX_VALUE)
    }

    @JvmStatic
    fun setArchivePinOrder(context: Context, id: String?, order: Int) {
        val norm = normalizeKey(id)
        if (norm.isEmpty()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_ARCHIVED_PIN_ORDER_PREFIX + norm, order)
            .apply()
    }

    @JvmStatic
    fun getCustomTitle(context: Context): String {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_TITLE, "Архив")
            ?.trim()
        return if (raw.isNullOrEmpty()) "Архив" else raw
    }

    @JvmStatic
    fun setCustomTitle(context: Context, title: String) {
        val clean = title.trim().ifEmpty { "Архив" }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_CUSTOM_TITLE, clean).apply()
        notifyArchiveChanged(context)
    }

    @JvmStatic
    fun getCustomSubtitle(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_SUBTITLE, "")?.trim().orEmpty()

    @JvmStatic
    fun setCustomSubtitle(context: Context, subtitle: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_CUSTOM_SUBTITLE, subtitle.trim()).apply()
    }

    @JvmStatic
    fun getCustomIcon(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_ICON, "archive") ?: "archive"

    @JvmStatic
    fun setCustomIcon(context: Context, iconKey: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_CUSTOM_ICON, iconKey).apply()
    }

    @JvmStatic
    fun getCustomIconDrawableRes(iconKey: String): Int = when (iconKey) {
        "book" -> R.drawable.ic_book
        "lock" -> R.drawable.ic_lock_closed
        "star" -> R.drawable.ic_star
        "hide" -> R.drawable.ic_hide_panel
        else -> R.drawable.ic_archive
    }

    @JvmStatic
    fun getCustomAccent(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_ACCENT, "default") ?: "default"

    @JvmStatic
    fun setCustomAccent(context: Context, accentKey: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_CUSTOM_ACCENT, accentKey).apply()
    }

    @JvmStatic
    fun resolveAccentColor(context: Context): Int {
        return when (getCustomAccent(context)) {
            "indigo" -> 0xFF5C6BC0.toInt()
            "emerald" -> 0xFF10B981.toInt()
            "amber" -> 0xFFF59E0B.toInt()
            "rose" -> 0xFFF43F5E.toInt()
            "mono" -> androidx.core.content.ContextCompat.getColor(context, R.color.prime_text_primary)
            else -> ColorAccentManager.getCurrentAccentColor(context)
        }
    }

    @JvmStatic
    fun isShowHeaderIcon(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_SHOW_HEADER_ICON, true)

    @JvmStatic
    fun setShowHeaderIcon(context: Context, show: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_HEADER_ICON, show).apply()
    }

    @JvmStatic
    fun isHidePreviews(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_HIDE_PREVIEWS, false)

    @JvmStatic
    fun setHidePreviews(context: Context, hide: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_HIDE_PREVIEWS, hide).apply()
    }

    @JvmStatic
    fun isHideAvatars(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_HIDE_AVATARS, false)

    @JvmStatic
    fun setHideAvatars(context: Context, hide: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_HIDE_AVATARS, hide).apply()
    }

    @JvmStatic
    fun isCompactMode(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_COMPACT_MODE, false)

    @JvmStatic
    fun setCompactMode(context: Context, compact: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_COMPACT_MODE, compact).apply()
    }

    @JvmStatic
    fun isShowCount(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_SHOW_COUNT, true)

    @JvmStatic
    fun setShowCount(context: Context, show: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_COUNT, show).apply()
    }

    @JvmStatic
    fun getSortOrder(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SORT_ORDER, "recent") ?: "recent"

    @JvmStatic
    fun setSortOrder(context: Context, order: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SORT_ORDER, order).apply()
    }

    @JvmStatic
    fun isPinnedFirst(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_PINNED_FIRST, true)

    @JvmStatic
    fun setPinnedFirst(context: Context, pinnedFirst: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_PINNED_FIRST, pinnedFirst).apply()
    }

    @JvmStatic
    fun isKeepOnNewMessage(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_KEEP_ON_NEW_MESSAGE, true)

    @JvmStatic
    fun setKeepOnNewMessage(context: Context, keep: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_KEEP_ON_NEW_MESSAGE, keep).apply()
    }

    @JvmStatic
    fun isAutoMute(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_MUTE, true)

    @JvmStatic
    fun setAutoMute(context: Context, mute: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_MUTE, mute).apply()
    }

    @JvmStatic
    fun getSwipeAction(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SWIPE_ACTION, "unarchive") ?: "unarchive"

    @JvmStatic
    fun setSwipeAction(context: Context, action: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SWIPE_ACTION, action).apply()
    }

    @JvmStatic
    fun resetCustomization(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_CUSTOM_TITLE)
            .remove(KEY_CUSTOM_SUBTITLE)
            .remove(KEY_CUSTOM_ICON)
            .remove(KEY_CUSTOM_ACCENT)
            .remove(KEY_SHOW_HEADER_ICON)
            .remove(KEY_HIDE_PREVIEWS)
            .remove(KEY_HIDE_AVATARS)
            .remove(KEY_COMPACT_MODE)
            .remove(KEY_SHOW_COUNT)
            .remove(KEY_SORT_ORDER)
            .remove(KEY_PINNED_FIRST)
            .remove(KEY_KEEP_ON_NEW_MESSAGE)
            .remove(KEY_AUTO_MUTE)
            .remove(KEY_SWIPE_ACTION)
            .apply()
        notifyArchiveChanged(context)
    }

    private const val KEY_CHAT_LEFT_SWIPE_ACTION = "chat_left_swipe_action" // "archive" | "delete" | "pin" | "mute" | "none"
    const val DEFAULT_CHAT_LEFT_SWIPE_ACTION = "delete"

    @JvmStatic
    fun getChatLeftSwipeAction(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CHAT_LEFT_SWIPE_ACTION, DEFAULT_CHAT_LEFT_SWIPE_ACTION)
            ?: DEFAULT_CHAT_LEFT_SWIPE_ACTION

    @JvmStatic
    fun setChatLeftSwipeAction(context: Context, action: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_CHAT_LEFT_SWIPE_ACTION, action).apply()
    }

    @JvmStatic
    fun getChatLeftSwipeLabel(action: String): String = when (action) {
        "archive" -> "В архив"
        "pin" -> "Закрепить / Открепить"
        "mute" -> "Отключить / Включить звук"
        "none" -> "Отключено"
        else -> "Удалить чат"
    }

    @JvmStatic
    fun getChatLeftSwipeDisplayLabel(action: String): String {
        val base = getChatLeftSwipeLabel(action)
        return if (action == DEFAULT_CHAT_LEFT_SWIPE_ACTION) "$base (по умолчанию)" else base
    }

    private fun normalizeKey(raw: String?): String {
        return raw?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
    }

    private fun notifyArchiveChanged(context: Context) {
        try {
            context.sendBroadcast(Intent(ACTION_ARCHIVE_CHANGED).setPackage(context.packageName))
        } catch (_: Exception) {}
    }
}
