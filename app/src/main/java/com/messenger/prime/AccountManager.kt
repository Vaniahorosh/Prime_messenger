package com.messenger.prime

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import org.json.JSONArray
import java.io.File
import java.util.Locale
import java.util.UUID

data class UserAccount(
    val id: String,
    val email: String,
    val username: String,
    val displayName: String,
    val avatarUri: String?,
    val coverUri: String?,
    val isActive: Boolean
)

object AccountManager {

    const val PREFS_NAME = "PrimeLocalDB"
    const val ACTION_ACCOUNT_SWITCHED = "com.messenger.prime.ACCOUNT_SWITCHED"

    private const val KEY_SAVED_ACCOUNT_IDS = "saved_accounts_ids"
    private const val KEY_MIGRATED_ACCOUNTS_V1 = "accounts_migrated_v1"

    private val IGNORED_EXACT_KEYS = setOf(
        "current_user", "current_user_name", "my_name", "my_local_name",
        "my_email", "my_username", "my_avatar", "my_local_avatar", "my_avatar_uri",
        "my_avatar_history", "my_profile_cover", "app_theme", "navigation_style",
        "nav_buttons_order", "ban_reason", "ban_unit", "cached_storage_summary",
        "ai_model_name", "ai_system_prompt", "search_engine", "selected_wallpaper",
        "app_language", "saved_accounts_ids", "accent_type", "accent_custom_color",
        "nav_show_labels", "teto_sound_enabled", "teto_custom_icons_enabled"
    )

    private val IGNORED_PREFIXES = listOf(
        "contact_", "device_", "rec_", "persisted_chats", "my_avatar_history",
        "settings_", "nav_", "ban_", "cleaned_chats_", "ai_", "chat_", "pinned_",
        "muted_", "draft_", "wallpaper_", "plugin_", "update_"
    )

    private val IGNORED_SUFFIXES = listOf(
        "_name", "_email", "_username", "_avatar", "_avatarUri", "_cover",
        "_history", "_draft", "_muted", "_pinned", "_wallpaper"
    )

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun normalizeEmail(email: String?): String =
        email?.trim()?.lowercase(Locale.US).orEmpty()

    fun normalizeUsername(username: String?): String =
        username?.trim()?.removePrefix("@")?.trim().orEmpty()

    private fun isLikelyLegacyAccountKey(key: String, sp: SharedPreferences): Boolean {
        if (key.isBlank() || key in IGNORED_EXACT_KEYS) return false
        if (IGNORED_PREFIXES.any { key.startsWith(it) }) return false
        if (IGNORED_SUFFIXES.any { key.endsWith(it) }) return false
        val raw = sp.all[key] as? String ?: return false
        if (raw.isEmpty()) return false
        return sp.contains("${key}_name")
    }

    @Synchronized
    fun ensureMigrated(sp: SharedPreferences): List<String> {
        val ids = linkedSetOf<String>()
        val rawJson = sp.getString(KEY_SAVED_ACCOUNT_IDS, null)
        if (!rawJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(rawJson)
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i, "").trim()
                    if (id.isNotEmpty() && sp.contains(id)) {
                        ids.add(id)
                    }
                }
            } catch (_: Exception) {}
        }

        val currentUser = sp.getString("current_user", "").orEmpty().trim()
        if (currentUser.isNotEmpty() && sp.contains(currentUser)) {
            ids.add(currentUser)
        }

        val migratedAlready = sp.getBoolean(KEY_MIGRATED_ACCOUNTS_V1, false)
        val editor = sp.edit()
        var dirty = false

        if (!migratedAlready) {
            for (key in sp.all.keys) {
                if (isLikelyLegacyAccountKey(key, sp)) {
                    ids.add(key)
                }
            }
            editor.putBoolean(KEY_MIGRATED_ACCOUNTS_V1, true)
            dirty = true
        }

        for (id in ids) {
            val existingUsername = sp.getString("${id}_username", null)
            if (existingUsername.isNullOrBlank() &&
                !id.startsWith("prime_") &&
                ValidationUtils.isValidUsernameFormat(id) &&
                !ValidationUtils.isRestricted(id)
            ) {
                editor.putString("${id}_username", id)
                dirty = true
            }
            val existingEmail = sp.getString("${id}_email", null)
            if (existingEmail.isNullOrBlank() && ValidationUtils.isValidEmailFormat(id)) {
                editor.putString("${id}_email", normalizeEmail(id))
                dirty = true
            }
        }

        val orderedList = ids.toList()
        val serialized = JSONArray().apply { orderedList.forEach { put(it) } }.toString()
        if (serialized != rawJson) {
            editor.putString(KEY_SAVED_ACCOUNT_IDS, serialized)
            dirty = true
        }
        if (dirty) {
            editor.apply()
        }
        return orderedList
    }

    @JvmStatic
    fun getSavedAccounts(context: Context): List<UserAccount> =
        getSavedAccounts(prefs(context))

    fun getSavedAccounts(sp: SharedPreferences): List<UserAccount> {
        val ids = ensureMigrated(sp)
        val currentUser = sp.getString("current_user", "").orEmpty().trim()
        val isLoggedIn = sp.getBoolean("is_logged_in", false)
        return ids.map { id -> buildUserAccount(sp, id, isLoggedIn && id == currentUser) }
    }

    private fun buildUserAccount(sp: SharedPreferences, id: String, isActive: Boolean): UserAccount {
        val email = normalizeEmail(sp.getString("${id}_email", null))
        val username = normalizeUsername(
            sp.getString("${id}_username", null)
                ?: if (!id.startsWith("prime_") && ValidationUtils.isValidUsernameFormat(id)) id else ""
        )
        val fallbackName = username.ifBlank { email.substringBefore("@").ifBlank { id } }
        val displayName = sp.getString("${id}_name", null)?.takeIf { it.isNotBlank() } ?: fallbackName
        val avatar = sp.getString("${id}_avatar", null)?.takeIf { it.isNotBlank() }
            ?: sp.getString("${id}_avatarUri", null)?.takeIf { it.isNotBlank() }
        val cover = sp.getString("${id}_cover", null)?.takeIf { it.isNotBlank() }
        return UserAccount(
            id = id,
            email = email,
            username = username,
            displayName = displayName,
            avatarUri = avatar,
            coverUri = cover,
            isActive = isActive
        )
    }

    @JvmStatic
    fun getCurrentAccountId(context: Context): String =
        prefs(context).getString("current_user", "").orEmpty().trim()

    @JvmStatic
    fun getActiveAccount(context: Context): UserAccount? {
        val sp = prefs(context)
        if (!sp.getBoolean("is_logged_in", false)) return null
        val currentUser = sp.getString("current_user", "").orEmpty().trim()
        if (currentUser.isEmpty() || !sp.contains(currentUser)) return null
        ensureMigrated(sp)
        return buildUserAccount(sp, currentUser, true)
    }

    @JvmStatic
    fun findAccountByEmail(context: Context, email: String): UserAccount? =
        findAccountByEmail(prefs(context), email)

    fun findAccountByEmail(sp: SharedPreferences, email: String): UserAccount? {
        val norm = normalizeEmail(email)
        if (norm.isEmpty()) return null
        return getSavedAccounts(sp).firstOrNull { it.email.equals(norm, ignoreCase = true) }
    }

    @JvmStatic
    fun findAccountByEmailOrLegacy(context: Context, input: String): UserAccount? =
        findAccountByEmailOrLegacy(prefs(context), input)

    fun findAccountByEmailOrLegacy(sp: SharedPreferences, input: String): UserAccount? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        findAccountByEmail(sp, trimmed)?.let { return it }
        return getSavedAccounts(sp).firstOrNull { account ->
            account.email.isBlank() && account.id.equals(trimmed, ignoreCase = false)
        }
    }

    @JvmStatic
    fun findAccountByUsername(context: Context, username: String): UserAccount? =
        findAccountByUsername(prefs(context), username)

    fun findAccountByUsername(sp: SharedPreferences, username: String): UserAccount? {
        val clean = normalizeUsername(username)
        if (clean.isEmpty()) return null
        return getSavedAccounts(sp).firstOrNull { it.username.equals(clean, ignoreCase = true) }
    }

    @JvmStatic
    fun isEmailTaken(sp: SharedPreferences, email: String, excludeAccountId: String? = null): Boolean {
        val norm = normalizeEmail(email)
        if (norm.isEmpty()) return false
        return getSavedAccounts(sp).any { account ->
            account.id != excludeAccountId && account.email.equals(norm, ignoreCase = true)
        }
    }

    @JvmStatic
    fun isUsernameTaken(sp: SharedPreferences, username: String, excludeAccountId: String? = null): Boolean {
        val clean = normalizeUsername(username)
        if (clean.isEmpty()) return false
        return getSavedAccounts(sp).any { account ->
            account.id != excludeAccountId && account.username.equals(clean, ignoreCase = true)
        }
    }

    @JvmStatic
    fun verifyPassword(context: Context, accountId: String, password: String): Boolean {
        val sp = prefs(context)
        val saved = sp.getString(accountId, null) ?: return false
        return saved == password
    }

    @JvmStatic
    fun createAccount(
        context: Context,
        email: String,
        username: String,
        displayName: String,
        password: String,
        avatarUri: String? = null
    ): UserAccount {
        val sp = prefs(context)
        val normEmail = normalizeEmail(email)
        val cleanUsername = normalizeUsername(username)
        val cleanName = displayName.trim()
        val accountId = "prime_" + UUID.randomUUID().toString().replace("-", "").take(12)

        val currentIds = ensureMigrated(sp).toMutableList()
        if (!currentIds.contains(accountId)) {
            currentIds.add(accountId)
        }
        val idsJson = JSONArray().apply { currentIds.forEach { put(it) } }.toString()

        sp.edit().apply {
            putString(KEY_SAVED_ACCOUNT_IDS, idsJson)
            putString(accountId, password)
            putString("${accountId}_email", normEmail)
            putString("${accountId}_username", cleanUsername)
            putString("${accountId}_name", cleanName)
            if (!avatarUri.isNullOrBlank()) {
                putString("${accountId}_avatar", avatarUri)
                putString("${accountId}_avatarUri", avatarUri)
            }
            apply()
        }

        switchActiveAccount(context, accountId, notifyBroadcasts = true)
        return buildUserAccount(sp, accountId, true)
    }

    @JvmStatic
    fun updateAccountCredentials(
        context: Context,
        accountId: String,
        newEmail: String,
        newUsername: String,
        newDisplayName: String,
        newPassword: String
    ): Boolean {
        val sp = prefs(context)
        if (accountId.isBlank() || !sp.contains(accountId)) return false
        val normEmail = normalizeEmail(newEmail)
        val cleanUsername = normalizeUsername(newUsername)
        val cleanName = newDisplayName.trim()

        val currentIds = ensureMigrated(sp).toMutableList()
        if (!currentIds.contains(accountId)) {
            currentIds.add(accountId)
        }
        val idsJson = JSONArray().apply { currentIds.forEach { put(it) } }.toString()

        val isActive = sp.getBoolean("is_logged_in", false) &&
            sp.getString("current_user", "").orEmpty() == accountId

        sp.edit().apply {
            putString(KEY_SAVED_ACCOUNT_IDS, idsJson)
            putString(accountId, newPassword)
            putString("${accountId}_email", normEmail)
            putString("${accountId}_username", cleanUsername)
            putString("${accountId}_name", cleanName)
            if (isActive) {
                putString("my_name", cleanName)
                putString("my_local_name", cleanName)
                putString("current_user_name", cleanName)
                putString("my_email", normEmail)
                putString("my_username", cleanUsername)
            }
            apply()
        }

        if (isActive) {
            try {
                context.sendBroadcast(Intent("com.messenger.prime.NAME_CHANGED").setPackage(context.packageName))
                context.sendBroadcast(Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(context.packageName))
                context.sendBroadcast(Intent("com.messenger.prime.CHAT_METADATA_UPDATED").setPackage(context.packageName))
            } catch (_: Exception) {}
        }
        return true
    }

    @JvmStatic
    @JvmOverloads
    fun switchActiveAccount(
        context: Context,
        accountId: String,
        notifyBroadcasts: Boolean = true
    ): Boolean {
        val sp = prefs(context)
        if (accountId.isBlank() || !sp.contains(accountId)) return false

        val currentIds = ensureMigrated(sp).toMutableList()
        if (!currentIds.contains(accountId)) {
            currentIds.add(accountId)
        }
        val idsJson = JSONArray().apply { currentIds.forEach { put(it) } }.toString()

        val account = buildUserAccount(sp, accountId, true)
        val targetAvatar = resolveAccountAvatar(context, sp, accountId)
        val targetHistoryJson = sp.getString("my_avatar_history_$accountId", null)
        val targetCover = sp.getString("${accountId}_cover", null)?.takeIf { it.isNotBlank() }

        sp.edit().apply {
            putString(KEY_SAVED_ACCOUNT_IDS, idsJson)
            putBoolean("is_logged_in", true)
            putString("current_user", accountId)
            putString("${accountId}_name", account.displayName)
            putString("my_name", account.displayName)
            putString("my_local_name", account.displayName)
            putString("current_user_name", account.displayName)
            putString("my_email", account.email)
            putString("my_username", account.username)

            if (!targetAvatar.isNullOrBlank()) {
                putString("${accountId}_avatar", targetAvatar)
                putString("${accountId}_avatarUri", targetAvatar)
                putString("my_avatar", targetAvatar)
                putString("my_local_avatar", targetAvatar)
                putString("my_avatar_uri", targetAvatar)
            } else {
                remove("my_avatar")
                remove("my_local_avatar")
                remove("my_avatar_uri")
            }

            if (!targetHistoryJson.isNullOrBlank()) {
                putString("my_avatar_history", targetHistoryJson)
            } else if (!targetAvatar.isNullOrBlank()) {
                putString("my_avatar_history", JSONArray().put(targetAvatar).toString())
            } else {
                remove("my_avatar_history")
            }

            if (!targetCover.isNullOrBlank()) {
                putString("my_profile_cover", targetCover)
            } else {
                remove("my_profile_cover")
            }

            apply()
        }

        if (!targetAvatar.isNullOrBlank() && targetHistoryJson.isNullOrBlank()) {
            AvatarHistoryManager.addMyAvatar(context, targetAvatar)
        }

        try {
            ChatHistoryManager.clearMemoryCache()
            AvatarManager.invalidateAvatarFileCache()
            sanitizeLocalUserProfile(context)
        } catch (_: Exception) {}

        if (notifyBroadcasts) {
            try {
                context.sendBroadcast(Intent("com.messenger.prime.NAME_CHANGED").setPackage(context.packageName))
                context.sendBroadcast(Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(context.packageName))
                context.sendBroadcast(Intent("com.messenger.prime.COVER_CHANGED").setPackage(context.packageName))
                context.sendBroadcast(Intent("com.messenger.prime.CHAT_METADATA_UPDATED").setPackage(context.packageName))
                context.sendBroadcast(Intent(ACTION_ACCOUNT_SWITCHED).setPackage(context.packageName))
            } catch (_: Exception) {}
        }
        return true
    }

    private fun resolveAccountAvatar(context: Context, sp: SharedPreferences, accountId: String): String? {
        val direct = listOfNotNull(
            sp.getString("${accountId}_avatar", null),
            sp.getString("${accountId}_avatarUri", null)
        ).firstOrNull { candidate ->
            if (candidate.isBlank()) return@firstOrNull false
            val (_, file) = parseAvatarModelAndFile(candidate)
            file == null || file.exists()
        }
        if (!direct.isNullOrBlank()) return direct

        val historyJson = sp.getString("my_avatar_history_$accountId", null)
        if (!historyJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(historyJson)
                for (i in 0 until arr.length()) {
                    val path = arr.optString(i, "")
                    if (path.isNotBlank()) {
                        val (_, file) = parseAvatarModelAndFile(path)
                        if (file == null || (file.exists() && file.length() > 0)) {
                            return path
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        val gif = File(context.filesDir, "avatar_$accountId.gif")
        if (gif.exists() && gif.length() > 0) return android.net.Uri.fromFile(gif).toString()
        val jpg = File(context.filesDir, "avatar_$accountId.jpg")
        if (jpg.exists() && jpg.length() > 0) return android.net.Uri.fromFile(jpg).toString()
        return null
    }

    @JvmStatic
    fun registerExistingAccount(context: Context, accountId: String) {
        if (accountId.isBlank()) return
        val sp = prefs(context)
        val currentIds = ensureMigrated(sp).toMutableList()
        if (!currentIds.contains(accountId) && sp.contains(accountId)) {
            currentIds.add(accountId)
            val idsJson = JSONArray().apply { currentIds.forEach { put(it) } }.toString()
            sp.edit().putString(KEY_SAVED_ACCOUNT_IDS, idsJson).apply()
        }
    }

    @JvmStatic
    fun signOutCurrentSession(context: Context) {
        val sp = prefs(context)
        sp.edit()
            .putBoolean("is_logged_in", false)
            .remove("current_user")
            .remove("current_user_name")
            .remove("my_name")
            .remove("my_local_name")
            .remove("my_email")
            .remove("my_username")
            .remove("my_avatar")
            .remove("my_local_avatar")
            .remove("my_avatar_uri")
            .remove("my_avatar_history")
            .remove("my_profile_cover")
            .apply()
        try {
            ChatHistoryManager.clearMemoryCache()
            AvatarManager.invalidateAvatarFileCache()
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun removeAccount(context: Context, accountId: String): String? {
        val sp = prefs(context)
        val wasActive = sp.getString("current_user", "").orEmpty() == accountId
        val ids = ensureMigrated(sp).toMutableList()
        ids.removeAll { it == accountId }
        val idsJson = JSONArray().apply { ids.forEach { put(it) } }.toString()

        sp.edit().apply {
            putString(KEY_SAVED_ACCOUNT_IDS, idsJson)
            remove(accountId)
            remove("${accountId}_name")
            remove("${accountId}_email")
            remove("${accountId}_username")
            remove("${accountId}_avatar")
            remove("${accountId}_avatarUri")
            remove("${accountId}_cover")
            remove("my_avatar_history_$accountId")
            apply()
        }

        try {
            listOf(
                File(context.filesDir, "avatar_$accountId.gif"),
                File(context.filesDir, "avatar_$accountId.jpg")
            ).forEach { f ->
                if (f.exists()) f.delete()
            }
            AvatarManager.invalidateAvatarFileCache()
        } catch (_: Exception) {}

        if (wasActive) {
            val nextId = ids.firstOrNull()
            if (nextId != null) {
                switchActiveAccount(context, nextId, notifyBroadcasts = true)
                return nextId
            } else {
                signOutCurrentSession(context)
                return null
            }
        }
        return sp.getString("current_user", null)
    }

    @JvmStatic
    fun getMyUsername(context: Context): String {
        val sp = prefs(context)
        val currentUser = sp.getString("current_user", "").orEmpty()
        if (currentUser.isBlank()) return ""
        val saved = sp.getString("${currentUser}_username", null)
            ?: sp.getString("my_username", null)
        if (!saved.isNullOrBlank()) return normalizeUsername(saved)
        return if (!currentUser.startsWith("prime_") && ValidationUtils.isValidUsernameFormat(currentUser)) {
            currentUser
        } else {
            ""
        }
    }

    @JvmStatic
    fun getMyEmail(context: Context): String {
        val sp = prefs(context)
        val currentUser = sp.getString("current_user", "").orEmpty()
        if (currentUser.isBlank()) return ""
        return normalizeEmail(
            sp.getString("${currentUser}_email", null)
                ?: sp.getString("my_email", null)
        )
    }
}
