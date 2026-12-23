package com.messenger.prime.wear

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class LiteMessage(
    val id: String,
    val text: String,
    val time: String,
    val isOutgoing: Boolean,
    val timestamp: Long
)

data class LiteChat(
    val id: String,
    val name: String,
    val lastMessage: String,
    val time: String,
    val unreadCount: Int,
    val isNotes: Boolean = false
)

enum class WearOnlineStatus(
    val id: String,
    val labelRes: Int,
    val colorHex: Long
) {
    ONLINE("online", R.string.wear_status_online, 0xFF22C55E),
    AWAY("away", R.string.wear_status_away, 0xFFF59E0B),
    DND("dnd", R.string.wear_status_dnd, 0xFFEF4444),
    INVISIBLE("invisible", R.string.wear_status_invisible, 0xFF64748B);

    companion object {
        fun fromId(id: String?): WearOnlineStatus =
            entries.firstOrNull { it.id == id } ?: ONLINE
    }
}

data class WearLiteSettings(
    val hapticsEnabled: Boolean = true,
    val showTimestamps: Boolean = true,
    val accentId: String = "teal",
    val displayName: String = "",
    val statusId: String = WearOnlineStatus.ONLINE.id,
    val avatarColorId: String = "teal"
)

/**
 * Lightweight local persistence for Prime Lite on Wear OS.
 * Stores notes, profile details, and phone-mirrored watch settings offline.
 */
object WearLiteStore {
    private const val PREFS_NAME = "prime_wear_lite_prefs"
    private const val KEY_NOTES = "notes_messages"
    private const val KEY_HAPTICS = "pref_haptics"
    private const val KEY_TIMESTAMPS = "pref_timestamps"
    private const val KEY_ACCENT = "pref_accent"
    private const val KEY_DISPLAY_NAME = "profile_display_name"
    private const val KEY_STATUS = "profile_status"
    private const val KEY_AVATAR_COLOR = "profile_avatar_color"
    const val NOTES_CHAT_ID = "prime_notes"

    fun loadSettings(context: Context): WearLiteSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaultName = context.getString(R.string.wear_settings_profile_name)
        return WearLiteSettings(
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            showTimestamps = prefs.getBoolean(KEY_TIMESTAMPS, true),
            accentId = prefs.getString(KEY_ACCENT, "teal") ?: "teal",
            displayName = prefs.getString(KEY_DISPLAY_NAME, defaultName)?.takeIf { it.isNotBlank() } ?: defaultName,
            statusId = prefs.getString(KEY_STATUS, WearOnlineStatus.ONLINE.id) ?: WearOnlineStatus.ONLINE.id,
            avatarColorId = prefs.getString(KEY_AVATAR_COLOR, "teal") ?: "teal"
        )
    }

    fun setHapticsEnabled(context: Context, enabled: Boolean): WearLiteSettings {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_HAPTICS, enabled).apply()
        return loadSettings(context)
    }

    fun setShowTimestamps(context: Context, enabled: Boolean): WearLiteSettings {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_TIMESTAMPS, enabled).apply()
        return loadSettings(context)
    }

    fun setAccentId(context: Context, accentId: String): WearLiteSettings {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACCENT, accentId).apply()
        return loadSettings(context)
    }

    fun setDisplayName(context: Context, name: String): WearLiteSettings {
        val cleaned = name.trim().take(24)
        if (cleaned.isNotEmpty()) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_DISPLAY_NAME, cleaned).apply()
        }
        return loadSettings(context)
    }

    fun setStatus(context: Context, status: WearOnlineStatus): WearLiteSettings {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_STATUS, status.id).apply()
        return loadSettings(context)
    }

    fun setAvatarColorId(context: Context, colorId: String): WearLiteSettings {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_AVATAR_COLOR, colorId).apply()
        return loadSettings(context)
    }

    fun getNotesStorageBytes(context: Context): Int {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_NOTES, "") ?: ""
        return raw.toByteArray(Charsets.UTF_8).size
    }

    fun loadChats(context: Context): List<LiteChat> {
        val notes = loadNotes(context)
        val last = notes.lastOrNull()
        val userNotesCount = notes.count { it.isOutgoing }
        return listOf(
            LiteChat(
                id = NOTES_CHAT_ID,
                name = context.getString(R.string.wear_notes_name),
                lastMessage = last?.text ?: context.getString(R.string.wear_notes_welcome),
                time = last?.time ?: "",
                unreadCount = userNotesCount,
                isNotes = true
            )
        )
    }

    fun loadNotes(context: Context): List<LiteMessage> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_NOTES, null) ?: return defaultNotes(context)
        return try {
            val array = JSONArray(raw)
            val list = ArrayList<LiteMessage>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                list.add(
                    LiteMessage(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        text = obj.optString("text", ""),
                        time = obj.optString("time", ""),
                        isOutgoing = obj.optBoolean("isOutgoing", true),
                        timestamp = obj.optLong("timestamp", 0L)
                    )
                )
            }
            if (list.isEmpty()) defaultNotes(context) else list
        } catch (_: Exception) {
            defaultNotes(context)
        }
    }

    fun addNote(context: Context, text: String): List<LiteMessage> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return loadNotes(context)

        val current = loadNotes(context).toMutableList()
        val now = System.currentTimeMillis()
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
        current.add(
            LiteMessage(
                id = UUID.randomUUID().toString(),
                text = trimmed,
                time = time,
                isOutgoing = true,
                timestamp = now
            )
        )
        saveNotes(context, current)
        return current
    }

    fun clearNotes(context: Context): List<LiteMessage> {
        val fresh = defaultNotes(context)
        saveNotes(context, fresh)
        return fresh
    }

    private fun saveNotes(context: Context, messages: List<LiteMessage>) {
        val array = JSONArray()
        for (msg in messages) {
            array.put(
                JSONObject().apply {
                    put("id", msg.id)
                    put("text", msg.text)
                    put("time", msg.time)
                    put("isOutgoing", msg.isOutgoing)
                    put("timestamp", msg.timestamp)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NOTES, array.toString())
            .apply()
    }

    private fun defaultNotes(context: Context): List<LiteMessage> {
        val now = System.currentTimeMillis()
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
        return listOf(
            LiteMessage(
                id = "welcome",
                text = context.getString(R.string.wear_notes_welcome),
                time = time,
                isOutgoing = false,
                timestamp = now
            )
        )
    }
}
