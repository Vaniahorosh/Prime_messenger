package com.messenger.prime

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale

object AvatarHistoryManager {

    private const val MAX_AVATAR_HISTORY_SIZE = 25
    private const val MAX_CONTENT_COMPARE_BYTES = 10L * 1024L * 1024L

    internal fun filesHaveIdenticalBytes(f1: File, f2: File): Boolean {
        if (f1.absolutePath == f2.absolutePath) return true
        val len = f1.length()
        if (len <= 0L || len != f2.length() || len > MAX_CONTENT_COMPARE_BYTES) return false
        try {
            val buf1 = ByteArray(8192)
            val buf2 = ByteArray(8192)
            FileInputStream(f1).use { s1 ->
                FileInputStream(f2).use { s2 ->
                    while (true) {
                        val r1 = s1.read(buf1)
                        val r2 = s2.read(buf2)
                        if (r1 != r2) return false
                        if (r1 <= 0) return true
                        for (i in 0 until r1) {
                            if (buf1[i] != buf2[i]) return false
                        }
                    }
                }
            }
        } catch (_: Exception) {
            return false
        }
    }

    @JvmStatic
    fun isSameAvatarPath(path1: String?, path2: String?): Boolean {
        if (path1.isNullOrBlank() || path2.isNullOrBlank()) return false
        val t1 = path1.trim()
        val t2 = path2.trim()
        if (t1 == t2) return true
        val (_, f1) = parseAvatarModelAndFile(t1)
        val (_, f2) = parseAvatarModelAndFile(t2)
        if (f1 != null && f2 != null) {
            val p1 = try { f1.canonicalPath } catch (_: Exception) { f1.absolutePath }
            val p2 = try { f2.canonicalPath } catch (_: Exception) { f2.absolutePath }
            if (p1 == p2) return true
            if (f1.exists() && f2.exists() && f1.length() == f2.length() && f1.length() > 0L) {
                return filesHaveIdenticalBytes(f1, f2)
            }
        }
        return false
    }

    internal fun deduplicateAvatarPaths(
        paths: List<String>,
        equality: (String, String) -> Boolean = ::isSameAvatarPath
    ): List<String> {
        val result = mutableListOf<String>()
        for (raw in paths) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            if (result.none { equality(it, trimmed) }) {
                result.add(trimmed)
            }
        }
        return result
    }

    internal fun resolveNextActiveAfterRemoval(
        remaining: List<String>,
        removedIndex: Int,
        wasRemovedActive: Boolean,
        currentActive: String?,
        equality: (String, String) -> Boolean = ::isSameAvatarPath
    ): String? {
        if (remaining.isEmpty()) return null
        if (!wasRemovedActive && !currentActive.isNullOrBlank()) {
            val stillPresent = remaining.firstOrNull { equality(it, currentActive) }
            if (stillPresent != null) return stillPresent
        }
        val safeIndex = if (removedIndex >= 0) removedIndex.coerceAtMost(remaining.lastIndex) else 0
        return remaining[safeIndex]
    }

    internal fun sanitizeAvatarKeyForFilename(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return cleaned.take(48).ifBlank { "contact" }
    }

    internal fun sha256PrefixHex(bytes: ByteArray, chars: Int = 16): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) {
                sb.append(String.format(Locale.US, "%02x", b))
            }
            sb.toString().take(chars.coerceIn(4, 64))
        } catch (_: Exception) {
            bytes.contentHashCode().toUInt().toString(16)
        }
    }

    private fun isValidAvatarEntry(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val (_, file) = parseAvatarModelAndFile(path.trim())
        return file == null || (file.exists() && file.length() > 0L)
    }

    private fun isGenericOrProtectedContactKey(context: Context, addressOrName: String): Boolean {
        if (addressOrName.isBlank()) return true
        val sharedPrefs = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = sharedPrefs.getString("current_user", "") ?: ""
        val myName = sharedPrefs.getString("${currentUser}_name", currentUser) ?: ""
        val myUsername = sharedPrefs.getString("${currentUser}_username", "") ?: ""
        val clean = addressOrName.trim()
        val isGeneric = clean.equals("Собеседник", ignoreCase = true) ||
            clean.equals("Prime Собеседник", ignoreCase = true) ||
            clean.equals("Пользователь", ignoreCase = true) ||
            clean.equals("Prime User", ignoreCase = true) ||
            clean.equals("Контакт", ignoreCase = true) ||
            clean.equals("Заметки", ignoreCase = true) ||
            clean.equals("null", ignoreCase = true)
        val isLocal = (currentUser.isNotEmpty() && clean.equals(currentUser, ignoreCase = true)) ||
            (myName.isNotEmpty() && clean.equals(myName, ignoreCase = true)) ||
            (myUsername.isNotEmpty() && clean.removePrefix("@").equals(myUsername, ignoreCase = true))
        return isGeneric || isLocal
    }

    private fun isFileReferencedByOtherAccounts(context: Context, currentUser: String, file: File): Boolean {
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val canonicalTarget = try { file.canonicalPath } catch (_: Exception) { file.absolutePath }
        val accountIds: List<String> = try {
            AccountManager.ensureMigrated(sp)
        } catch (_: Exception) {
            emptyList()
        }
        for (accountId in accountIds) {
            if (accountId == currentUser) continue
            val direct = listOfNotNull(
                sp.getString("${accountId}_avatar", null),
                sp.getString("${accountId}_avatarUri", null)
            )
            for (uri in direct) {
                val (_, otherFile) = parseAvatarModelAndFile(uri)
                val otherPath = otherFile?.let { try { it.canonicalPath } catch (_: Exception) { it.absolutePath } }
                if (otherPath == canonicalTarget) return true
            }
            val otherJson = sp.getString("my_avatar_history_$accountId", null)
            if (!otherJson.isNullOrBlank()) {
                try {
                    val arr = JSONArray(otherJson)
                    for (i in 0 until arr.length()) {
                        val (_, otherFile) = parseAvatarModelAndFile(arr.optString(i, ""))
                        val otherPath = otherFile?.let { try { it.canonicalPath } catch (_: Exception) { it.absolutePath } }
                        if (otherPath == canonicalTarget) return true
                    }
                } catch (_: Exception) {}
            }
        }
        return false
    }

    @JvmStatic
    fun getActiveMyAvatarUri(context: Context): String? {
        val sharedPrefs = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = sharedPrefs.getString("current_user", "") ?: ""
        val candidates = if (currentUser.isNotEmpty()) {
            listOfNotNull(
                sharedPrefs.getString("${currentUser}_avatar", null),
                sharedPrefs.getString("${currentUser}_avatarUri", null),
                sharedPrefs.getString("my_avatar", null),
                sharedPrefs.getString("my_local_avatar", null),
                sharedPrefs.getString("my_avatar_uri", null)
            )
        } else {
            listOfNotNull(
                sharedPrefs.getString("my_avatar", null),
                sharedPrefs.getString("my_local_avatar", null),
                sharedPrefs.getString("my_avatar_uri", null)
            )
        }
        return candidates.firstOrNull { isValidAvatarEntry(it) }?.trim()
    }

    @JvmStatic
    @JvmOverloads
    fun getActiveMyAvatarIndex(
        context: Context,
        history: List<String> = getMyAvatarHistory(context)
    ): Int {
        if (history.isEmpty()) return -1
        val activeUri = getActiveMyAvatarUri(context) ?: return 0
        val idx = history.indexOfFirst { isSameAvatarPath(it, activeUri) }
        return if (idx >= 0) idx else 0
    }

    @JvmStatic
    fun getMyAvatarHistory(context: Context): List<String> {
        val sharedPrefs = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = sharedPrefs.getString("current_user", "") ?: ""
        val historyKey = if (currentUser.isNotEmpty()) "my_avatar_history_$currentUser" else "my_avatar_history"

        var json = sharedPrefs.getString(historyKey, null)
        if (json == null && currentUser.isEmpty()) {
            json = sharedPrefs.getString("my_avatar_history", "[]")
        }
        if (json == null) json = "[]"

        val list = mutableListOf<String>()
        var historyChanged = false
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val path = array.optString(i, "").trim()
                if (path.isNotBlank()) {
                    if (isValidAvatarEntry(path)) {
                        if (list.none { isSameAvatarPath(it, path) }) {
                            list.add(path)
                        } else {
                            historyChanged = true
                        }
                    } else {
                        historyChanged = true
                    }
                }
            }
        } catch (_: Exception) {}

        val activeCandidate = getActiveMyAvatarUri(context)
        if (!activeCandidate.isNullOrBlank() && list.none { isSameAvatarPath(it, activeCandidate) }) {
            list.add(0, activeCandidate)
            historyChanged = true
        }

        if (list.isEmpty() && currentUser.isNotEmpty()) {
            val legacyFiles = listOf(
                File(context.filesDir, "avatar_$currentUser.gif"),
                File(context.filesDir, "avatar_$currentUser.jpg")
            )
            val existingLegacy = legacyFiles.firstOrNull { it.exists() && it.length() > 0L }
            if (existingLegacy != null) {
                list.add(Uri.fromFile(existingLegacy).toString())
                historyChanged = true
            }
        }

        if (historyChanged) {
            saveMyAvatarHistory(context, list, preferredActiveUri = activeCandidate, deleteFilesIfEmpty = false)
        }
        return list
    }

    @JvmStatic
    @JvmOverloads
    fun saveMyAvatarHistory(
        context: Context,
        history: List<String>,
        preferredActiveUri: String? = null,
        deleteFilesIfEmpty: Boolean = false
    ) {
        val sharedPrefs = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = sharedPrefs.getString("current_user", "") ?: ""
        val historyKey = if (currentUser.isNotEmpty()) "my_avatar_history_$currentUser" else "my_avatar_history"

        val validDeduplicated = deduplicateAvatarPaths(history.filter { isValidAvatarEntry(it) })
        val limitedHistory = if (validDeduplicated.size > MAX_AVATAR_HISTORY_SIZE) {
            val pruned = validDeduplicated.drop(MAX_AVATAR_HISTORY_SIZE)
            pruned.forEach { uriStr ->
                val (_, file) = parseAvatarModelAndFile(uriStr)
                if (file != null &&
                    file.exists() &&
                    file.parentFile == context.filesDir &&
                    !file.name.contains("default") &&
                    !isFileReferencedByOtherAccounts(context, currentUser, file)
                ) {
                    try { file.delete() } catch (_: Exception) {}
                }
            }
            validDeduplicated.take(MAX_AVATAR_HISTORY_SIZE)
        } else {
            validDeduplicated
        }

        val array = JSONArray()
        limitedHistory.forEach { array.put(it) }

        val editor = sharedPrefs.edit()
            .putString(historyKey, array.toString())
            .putString("my_avatar_history", array.toString())

        if (limitedHistory.isNotEmpty()) {
            val existingActive = getActiveMyAvatarUri(context)
            val resolvedActive = when {
                !preferredActiveUri.isNullOrBlank() && limitedHistory.any { isSameAvatarPath(it, preferredActiveUri) } ->
                    limitedHistory.first { isSameAvatarPath(it, preferredActiveUri) }
                !existingActive.isNullOrBlank() && limitedHistory.any { isSameAvatarPath(it, existingActive) } ->
                    limitedHistory.first { isSameAvatarPath(it, existingActive) }
                else -> limitedHistory.first()
            }
            editor.putString("my_avatar", resolvedActive)
                .putString("my_local_avatar", resolvedActive)
                .putString("my_avatar_uri", resolvedActive)
            if (currentUser.isNotEmpty()) {
                editor.putString("${currentUser}_avatar", resolvedActive)
                    .putString("${currentUser}_avatarUri", resolvedActive)
            }
            editor.apply()
            AvatarManager.invalidateAvatarFileCache()
        } else {
            editor.remove("my_avatar")
                .remove("my_local_avatar")
                .remove("my_avatar_uri")
                .remove("my_avatar_history")
            if (currentUser.isNotEmpty()) {
                editor.remove("${currentUser}_avatar")
                    .remove("${currentUser}_avatarUri")
                    .remove("my_avatar_history_$currentUser")
            }
            editor.apply()
            if (deleteFilesIfEmpty) {
                AvatarManager.clearMyAvatar(context)
            } else {
                AvatarManager.invalidateAvatarFileCache()
            }
        }
    }

    @JvmStatic
    fun addMyAvatar(context: Context, newAvatarUri: String) {
        val trimmed = newAvatarUri.trim()
        if (trimmed.isEmpty() || !isValidAvatarEntry(trimmed)) return
        val current = getMyAvatarHistory(context).toMutableList()
        current.removeAll { isSameAvatarPath(it, trimmed) }
        current.add(0, trimmed)
        saveMyAvatarHistory(context, current, preferredActiveUri = trimmed, deleteFilesIfEmpty = false)
    }

    @JvmStatic
    fun setActiveMyAvatar(context: Context, activeUri: String) {
        val trimmed = activeUri.trim()
        if (trimmed.isEmpty() || !isValidAvatarEntry(trimmed)) return
        val current = getMyAvatarHistory(context).toMutableList()
        if (current.none { isSameAvatarPath(it, trimmed) }) {
            current.add(0, trimmed)
            saveMyAvatarHistory(context, current, preferredActiveUri = trimmed, deleteFilesIfEmpty = false)
            return
        }

        val sharedPrefs = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = sharedPrefs.getString("current_user", "") ?: ""
        val canonicalEntry = current.first { isSameAvatarPath(it, trimmed) }
        val editor = sharedPrefs.edit()
            .putString("my_avatar", canonicalEntry)
            .putString("my_local_avatar", canonicalEntry)
            .putString("my_avatar_uri", canonicalEntry)
        if (currentUser.isNotEmpty()) {
            editor.putString("${currentUser}_avatar", canonicalEntry)
                .putString("${currentUser}_avatarUri", canonicalEntry)
        }
        editor.apply()
        AvatarManager.invalidateAvatarFileCache()
    }

    @JvmStatic
    @JvmOverloads
    fun removeMyAvatar(context: Context, targetUri: String, deleteFile: Boolean = true): String? {
        val current = getMyAvatarHistory(context).toMutableList()
        val removedIndex = current.indexOfFirst { isSameAvatarPath(it, targetUri) }
        val activeBefore = getActiveMyAvatarUri(context)
        val wasRemovedActive = activeBefore.isNullOrBlank() || isSameAvatarPath(activeBefore, targetUri)

        current.removeAll { isSameAvatarPath(it, targetUri) }

        if (deleteFile) {
            val sharedPrefs = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val currentUser = sharedPrefs.getString("current_user", "") ?: ""
            val (_, file) = parseAvatarModelAndFile(targetUri)
            if (file != null &&
                file.exists() &&
                !file.name.contains("default") &&
                !isFileReferencedByOtherAccounts(context, currentUser, file)
            ) {
                try { file.delete() } catch (_: Exception) {}
            }
        }

        val nextActive = resolveNextActiveAfterRemoval(
            remaining = current,
            removedIndex = removedIndex,
            wasRemovedActive = wasRemovedActive,
            currentActive = activeBefore
        )
        saveMyAvatarHistory(
            context = context,
            history = current,
            preferredActiveUri = nextActive,
            deleteFilesIfEmpty = deleteFile
        )
        return nextActive
    }

    @JvmStatic
    fun saveReceivedContactAvatar(
        context: Context,
        targetKeys: List<String>,
        payload: ByteArray,
        isGif: Boolean
    ): String? {
        if (payload.isEmpty()) return null
        val validKeys = targetKeys
            .map { it.trim() }
            .filter { it.isNotEmpty() && !isGenericOrProtectedContactKey(context, it) }
            .distinct()
        if (validKeys.isEmpty()) return null

        val ext = if (isGif) ".gif" else ".jpg"
        val hashHex = sha256PrefixHex(payload, 16)
        val primarySafe = sanitizeAvatarKeyForFilename(validKeys.first())
        val histFileName = "rec_avatar_hist_${primarySafe}_${hashHex}$ext"
        val existingHistFile = File(context.filesDir, histFileName)
        val histFile = if (existingHistFile.exists() && existingHistFile.length() == payload.size.toLong()) {
            existingHistFile
        } else {
            ChatHistoryManager.saveBytesToAtomicFile(context, histFileName, payload) ?: return null
        }

        // Also keep legacy canonical rec_avatar_<key>.<ext> up to date for notifications & fallback readers
        for (key in validKeys) {
            ChatHistoryManager.saveBytesToAtomicFile(context, "rec_avatar_${key}$ext", payload)
        }

        val histUri = Uri.fromFile(histFile).toString()
        for (key in validKeys) {
            AvatarManager.saveContactPreferenceSafely(context, key, "contact_avatar", histUri)
            addContactAvatar(context, key, histUri)
        }
        AvatarManager.invalidateAvatarFileCache()
        return histUri
    }

    @JvmStatic
    fun getContactAvatarHistory(context: Context, addressOrName: String): List<String> {
        if (isGenericOrProtectedContactKey(context, addressOrName)) return emptyList()
        val sharedPrefs = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = sharedPrefs.getString("current_user", "") ?: ""

        val cleanKey = addressOrName.trim()
        val historyKey = if (currentUser.isNotEmpty()) {
            "contact_avatar_history_${currentUser}_$cleanKey"
        } else {
            "contact_avatar_history_$cleanKey"
        }
        var json = sharedPrefs.getString(historyKey, null)
        if (json == null && currentUser.isEmpty()) {
            json = sharedPrefs.getString("contact_avatar_history_$cleanKey", "[]")
        }
        if (json == null) json = "[]"

        val list = mutableListOf<String>()
        var historyChanged = false
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val path = array.optString(i, "").trim()
                if (path.isNotBlank()) {
                    if (isValidAvatarEntry(path)) {
                        if (list.none { isSameAvatarPath(it, path) }) {
                            list.add(path)
                        } else {
                            historyChanged = true
                        }
                    } else {
                        historyChanged = true
                    }
                }
            }
        } catch (_: Exception) {}

        if (list.isEmpty()) {
            val legacy = if (currentUser.isNotEmpty()) {
                sharedPrefs.getString("contact_avatar_${currentUser}_$cleanKey", null)
                    ?: sharedPrefs.getString("contact_avatar_$cleanKey", null)
            } else {
                sharedPrefs.getString("contact_avatar_$cleanKey", null)
                    ?: sharedPrefs.getString("${cleanKey}_avatar", null)
                    ?: sharedPrefs.getString("${cleanKey}_avatarUri", null)
            }
            if (!legacy.isNullOrBlank() && isValidAvatarEntry(legacy)) {
                list.add(legacy.trim())
                historyChanged = true
            }
        }

        if (list.isEmpty()) {
            val fileCandidates = mutableListOf<File>()
            if (currentUser.isNotEmpty()) {
                fileCandidates.add(File(context.filesDir, "rec_avatar_${currentUser}_$cleanKey.gif"))
                fileCandidates.add(File(context.filesDir, "rec_avatar_${currentUser}_$cleanKey.jpg"))
            }
            fileCandidates.add(File(context.filesDir, "rec_avatar_$cleanKey.gif"))
            fileCandidates.add(File(context.filesDir, "rec_avatar_$cleanKey.jpg"))

            for (f in fileCandidates) {
                if (f.exists() && f.length() > 0L) {
                    list.add(Uri.fromFile(f).toString())
                    historyChanged = true
                    break
                }
            }
        }

        if (historyChanged && list.isNotEmpty()) {
            saveContactAvatarHistory(context, cleanKey, list)
        } else if (historyChanged) {
            sharedPrefs.edit().putString(historyKey, "[]").apply()
        }
        return list
    }

    @JvmStatic
    fun saveContactAvatarHistory(context: Context, addressOrName: String, history: List<String>) {
        if (isGenericOrProtectedContactKey(context, addressOrName)) return
        val sharedPrefs = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = sharedPrefs.getString("current_user", "") ?: ""
        val cleanKey = addressOrName.trim()

        val validDeduplicated = deduplicateAvatarPaths(history.filter { isValidAvatarEntry(it) })
        val limitedHistory = if (validDeduplicated.size > MAX_AVATAR_HISTORY_SIZE) {
            val pruned = validDeduplicated.drop(MAX_AVATAR_HISTORY_SIZE)
            pruned.forEach { uriStr ->
                val (_, file) = parseAvatarModelAndFile(uriStr)
                if (file != null && file.exists() && file.parentFile == context.filesDir && !file.name.contains("default")) {
                    try { file.delete() } catch (_: Exception) {}
                }
            }
            validDeduplicated.take(MAX_AVATAR_HISTORY_SIZE)
        } else {
            validDeduplicated
        }

        val array = JSONArray()
        limitedHistory.forEach { array.put(it) }

        val historyKey = if (currentUser.isNotEmpty()) {
            "contact_avatar_history_${currentUser}_$cleanKey"
        } else {
            "contact_avatar_history_$cleanKey"
        }
        val editor = sharedPrefs.edit().putString(historyKey, array.toString())

        if (limitedHistory.isNotEmpty()) {
            val active = limitedHistory.first()
            if (currentUser.isNotEmpty()) {
                editor.putString("contact_avatar_${currentUser}_$cleanKey", active)
            } else {
                editor.putString("contact_avatar_$cleanKey", active)
                    .putString("${cleanKey}_avatar", active)
            }
            editor.apply()
            AvatarManager.invalidateAvatarFileCache()
        } else {
            editor.apply()
            AvatarManager.clearContactAvatar(context, cleanKey)
        }
    }

    @JvmStatic
    fun addContactAvatar(context: Context, addressOrName: String, newAvatarUri: String) {
        if (isGenericOrProtectedContactKey(context, addressOrName)) return
        val trimmed = newAvatarUri.trim()
        if (trimmed.isEmpty() || !isValidAvatarEntry(trimmed)) return
        val current = getContactAvatarHistory(context, addressOrName).toMutableList()
        current.removeAll { isSameAvatarPath(it, trimmed) }
        current.add(0, trimmed)
        saveContactAvatarHistory(context, addressOrName, current)
    }

    @JvmStatic
    @JvmOverloads
    fun removeContactAvatar(context: Context, addressOrName: String, targetUri: String, deleteFile: Boolean = true): String? {
        if (isGenericOrProtectedContactKey(context, addressOrName)) return null
        val current = getContactAvatarHistory(context, addressOrName).toMutableList()
        current.removeAll { isSameAvatarPath(it, targetUri) }

        if (deleteFile) {
            val (_, file) = parseAvatarModelAndFile(targetUri)
            if (file != null && file.exists()) {
                try { file.delete() } catch (_: Exception) {}
            }
        }
        saveContactAvatarHistory(context, addressOrName, current)
        return current.firstOrNull()
    }
}
