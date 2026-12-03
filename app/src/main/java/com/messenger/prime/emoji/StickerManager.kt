package com.messenger.prime.emoji

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.UUID

data class StickerPack(
    val id: String,
    val name: String,
    val author: String = "Вы",
    val isBuiltIn: Boolean = false,
    val coverPath: String? = null,
    val stickerPaths: MutableList<String> = mutableListOf()
)

data class StickerPackTransferItem(
    val fileName: String,
    val size: Int,
    val isVideo: Boolean = false
)

data class StickerPackTransferHeader(
    val id: String,
    val name: String,
    val author: String,
    val coverFileName: String? = null,
    val items: List<StickerPackTransferItem> = emptyList()
)

object StickerManager {

    const val ACTION_STICKER_PACK_RECEIVED = "com.messenger.prime.STICKER_PACK_RECEIVED"
    const val EXTRA_PACK_ID = "EXTRA_PACK_ID"

    private const val META_FILE = "stickers_meta.json"
    private const val RECEIVED_META_FILE = "received_stickers_meta.json"
    private const val RECENTS_FILE = "recent_stickers.json"
    private const val MAX_TRANSFER_PAYLOAD_BYTES = 20 * 1024 * 1024

    private val gson = Gson()

    @JvmStatic
    fun getStickerPacks(context: Context): List<StickerPack> {
        val rootDir = getStickersDir(context)
        val metaFile = File(rootDir, META_FILE)

        try {
            val starterDir = File(rootDir, "prime_starter_pack")
            if (starterDir.exists()) {
                starterDir.deleteRecursively()
            }
        } catch (_: Exception) {}

        if (!metaFile.exists()) {
            return emptyList()
        }

        return try {
            val json = metaFile.readText()
            val type = object : TypeToken<List<StickerPack>>() {}.type
            val packs: List<StickerPack> = gson.fromJson(json, type) ?: emptyList()
            val filtered = packs.filter { it.id != "prime_starter_pack" && it.name != "Prime Classic" }
            if (filtered.size != packs.size) {
                savePacks(context, filtered)
            }
            filtered
        } catch (_: Exception) {
            emptyList()
        }
    }

    @JvmStatic
    fun getReceivedPacks(context: Context): List<StickerPack> {
        val metaFile = File(getReceivedStickersDir(context), RECEIVED_META_FILE)
        if (!metaFile.exists()) return emptyList()
        return try {
            val json = metaFile.readText()
            val type = object : TypeToken<List<StickerPack>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    @JvmStatic
    fun getReceivedPackById(context: Context, packId: String?): StickerPack? {
        if (packId.isNullOrEmpty()) return null
        return getReceivedPacks(context).find { it.id == packId }
    }

    @JvmStatic
    fun isPackInstalledByUser(context: Context, packId: String?): Boolean {
        if (packId.isNullOrEmpty()) return false
        return getStickerPacks(context).any { it.id == packId }
    }

    @JvmStatic
    fun saveReceivedPack(context: Context, pack: StickerPack) {
        synchronized(this) {
            val current = getReceivedPacks(context).toMutableList()
            val idx = current.indexOfFirst { it.id == pack.id }
            if (idx >= 0) {
                current[idx] = pack
            } else {
                current.add(0, pack)
            }
            saveReceivedPacks(context, current)
        }
    }

    @JvmStatic
    fun installReceivedPackToUserPacks(context: Context, packId: String): StickerPack? {
        val received = getReceivedPackById(context, packId) ?: return null
        val existing = getPackById(context, packId)
        if (existing != null) return existing

        val destDir = File(getStickersDir(context), packId).apply { mkdirs() }
        val copiedPaths = mutableListOf<String>()
        var copiedCoverPath: String? = null

        for (srcPath in received.stickerPaths) {
            val srcFile = File(srcPath)
            if (!srcFile.exists()) continue
            val destFile = File(destDir, srcFile.name)
            try {
                srcFile.copyTo(destFile, overwrite = true)
                copiedPaths.add(destFile.absolutePath)
                if (srcPath == received.coverPath) {
                    copiedCoverPath = destFile.absolutePath
                }
            } catch (_: Exception) {}
        }

        if (copiedPaths.isEmpty()) return null
        val newPack = StickerPack(
            id = received.id,
            name = received.name.ifBlank { "Стикерпак" },
            author = received.author.ifBlank { "Собеседник" },
            isBuiltIn = false,
            coverPath = copiedCoverPath ?: copiedPaths.firstOrNull(),
            stickerPaths = copiedPaths
        )
        synchronized(this) {
            val userPacks = getStickerPacks(context).toMutableList()
            userPacks.removeAll { it.id == newPack.id }
            userPacks.add(newPack)
            savePacks(context, userPacks)
        }
        return newPack
    }

    @JvmStatic
    fun resolvePackForViewer(
        context: Context,
        packId: String?,
        packName: String?,
        fallbackPaths: List<String>? = null
    ): StickerPack? {
        val userPacks = getStickerPacks(context)
        val fromUser = if (!packId.isNullOrEmpty()) {
            userPacks.find { it.id == packId }
        } else if (!packName.isNullOrEmpty()) {
            userPacks.find { it.name == packName }
        } else {
            null
        }
        if (fromUser != null && fromUser.stickerPaths.any { File(it).exists() }) {
            return fromUser
        }

        val receivedPacks = getReceivedPacks(context)
        val fromReceived = if (!packId.isNullOrEmpty()) {
            receivedPacks.find { it.id == packId }
        } else if (!packName.isNullOrEmpty()) {
            receivedPacks.find { it.name == packName }
        } else {
            null
        }

        val validFallback = (fallbackPaths ?: emptyList())
            .filter { it.isNotBlank() && File(it).exists() }
            .distinct()

        if (fromReceived != null) {
            val merged = (fromReceived.stickerPaths.filter { File(it).exists() } + validFallback).distinct().toMutableList()
            if (merged.isNotEmpty()) {
                return fromReceived.copy(stickerPaths = merged)
            }
            return fromReceived
        }

        if (validFallback.isNotEmpty()) {
            return StickerPack(
                id = packId?.ifBlank { null } ?: "chat_pack_${packName ?: "unknown"}",
                name = packName?.ifBlank { null } ?: "Стикерпак",
                author = "Собеседник",
                isBuiltIn = false,
                coverPath = validFallback.firstOrNull(),
                stickerPaths = validFallback.toMutableList()
            )
        }

        return fromUser
    }

    @JvmStatic
    fun getPackSignature(pack: StickerPack): String {
        val validCount = pack.stickerPaths.count { File(it).exists() }
        return "${pack.id}|${pack.name}|${pack.author}|$validCount|${pack.coverPath ?: ""}"
    }

    @JvmStatic
    fun buildStickerPackPayload(context: Context, packId: String): ByteArray? {
        val pack = getPackById(context, packId) ?: getReceivedPackById(context, packId) ?: return null
        val items = mutableListOf<StickerPackTransferItem>()
        val fileBytesList = mutableListOf<ByteArray>()
        var totalSize = 0
        var coverFileName: String? = null

        for ((idx, path) in pack.stickerPaths.withIndex()) {
            val file = File(path)
            if (!file.exists() || !file.isFile) continue
            val len = file.length()
            if (len <= 0 || len > 5 * 1024 * 1024) continue
            if (totalSize + len > MAX_TRANSFER_PAYLOAD_BYTES) break

            val bytes = try { file.readBytes() } catch (_: Exception) { null } ?: continue
            val ext = file.extension.lowercase().ifBlank { "png" }
            val safeName = "st_${idx}_${file.nameWithoutExtension.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.$ext"
            val isVid = ext == "mp4" || ext == "webm"
            if (path == pack.coverPath) {
                coverFileName = safeName
            }
            items.add(StickerPackTransferItem(fileName = safeName, size = bytes.size, isVideo = isVid))
            fileBytesList.add(bytes)
            totalSize += bytes.size
        }

        if (items.isEmpty()) return null

        val header = StickerPackTransferHeader(
            id = pack.id,
            name = pack.name,
            author = pack.author,
            coverFileName = coverFileName ?: items.firstOrNull()?.fileName,
            items = items
        )
        val headerBytes = gson.toJson(header).toByteArray(StandardCharsets.UTF_8)
        val out = ByteArrayOutputStream(4 + headerBytes.size + totalSize)
        out.write(ByteBuffer.allocate(4).putInt(headerBytes.size).array())
        out.write(headerBytes)
        for (fb in fileBytesList) {
            out.write(fb)
        }
        return out.toByteArray()
    }

    @JvmStatic
    fun parseAndSaveStickerPackPayload(context: Context, payload: ByteArray?): StickerPack? {
        if (payload == null || payload.size < 8) return null
        return try {
            val headerLen = ByteBuffer.wrap(payload, 0, 4).int
            if (headerLen <= 0 || 4 + headerLen > payload.size) return null

            val headerJson = String(payload, 4, headerLen, StandardCharsets.UTF_8)
            val header = gson.fromJson(headerJson, StickerPackTransferHeader::class.java) ?: return null
            if (header.id.isBlank()) return null

            val packDir = File(getReceivedStickersDir(context), header.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")).apply { mkdirs() }
            val savedPaths = mutableListOf<String>()
            var resolvedCoverPath: String? = null
            var offset = 4 + headerLen

            for (item in header.items) {
                if (item.size <= 0 || offset + item.size > payload.size) break
                val safeFileName = File(item.fileName).name.ifBlank { "sticker_${savedPaths.size}.png" }
                val destFile = File(packDir, safeFileName)
                FileOutputStream(destFile).use { fos ->
                    fos.write(payload, offset, item.size)
                }
                offset += item.size
                savedPaths.add(destFile.absolutePath)
                if (safeFileName == header.coverFileName) {
                    resolvedCoverPath = destFile.absolutePath
                }
            }

            if (savedPaths.isEmpty()) return null
            val receivedPack = StickerPack(
                id = header.id,
                name = header.name.ifBlank { "Стикерпак" },
                author = header.author.ifBlank { "Собеседник" },
                isBuiltIn = false,
                coverPath = resolvedCoverPath ?: savedPaths.firstOrNull(),
                stickerPaths = savedPaths
            )
            saveReceivedPack(context, receivedPack)

            context.sendBroadcast(Intent(ACTION_STICKER_PACK_RECEIVED).apply {
                setPackage(context.packageName)
                putExtra(EXTRA_PACK_ID, receivedPack.id)
            })
            receivedPack
        } catch (_: Exception) {
            null
        }
    }

    fun createPack(context: Context, name: String, author: String = "Вы"): StickerPack {
        val trimmedName = name.trim().ifEmpty { "Стикерпак" }
        val trimmedAuthor = author.trim().ifEmpty { "Вы" }
        val id = UUID.randomUUID().toString()
        val newPack = StickerPack(
            id = id,
            name = trimmedName,
            author = trimmedAuthor,
            isBuiltIn = false,
            stickerPaths = mutableListOf()
        )
        val current = getStickerPacks(context).toMutableList()
        current.add(newPack)
        savePacks(context, current)
        return newPack
    }

    fun updatePackDetails(context: Context, packId: String, newName: String, newAuthor: String): Boolean {
        val trimmedName = newName.trim().ifEmpty { return false }
        val trimmedAuthor = newAuthor.trim().ifEmpty { "Вы" }
        val current = getStickerPacks(context).toMutableList()
        val index = current.indexOfFirst { it.id == packId }
        if (index != -1) {
            val old = current[index]
            current[index] = old.copy(name = trimmedName, author = trimmedAuthor)
            savePacks(context, current)
            return true
        }
        return false
    }

    fun addStickerToPack(context: Context, packId: String, uri: Uri): String? {
        val count = addMultipleStickersToPack(context, packId, listOf(uri))
        return if (count > 0) {
            getPackById(context, packId)?.stickerPaths?.lastOrNull()
        } else {
            null
        }
    }

    fun addMultipleStickersToPack(context: Context, packId: String, uris: List<Uri>): Int {
        var addedCount = 0
        val packDir = File(getStickersDir(context), packId).apply { mkdirs() }
        val newPaths = mutableListOf<String>()

        for (uri in uris) {
            try {
                val mime = context.contentResolver.getType(uri)?.lowercase() ?: ""
                val isVideo = mime.startsWith("video/") ||
                    uri.toString().lowercase().endsWith(".mp4") ||
                    uri.toString().lowercase().endsWith(".webm")

                if (isVideo) {
                    val added = processVideoSticker(context, uri, packDir)
                    if (added != null) {
                        newPaths.add(added)
                        addedCount++
                    }
                } else {
                    val added = processImageSticker(context, uri, packDir, addedCount)
                    if (added != null) {
                        newPaths.add(added)
                        addedCount++
                    }
                }
            } catch (_: Exception) {}
        }

        if (newPaths.isNotEmpty()) {
            val current = getStickerPacks(context).toMutableList()
            val pack = current.find { it.id == packId }
            if (pack != null) {
                pack.stickerPaths.addAll(newPaths)
                savePacks(context, current)
            }
        }
        return addedCount
    }

    private fun processImageSticker(context: Context, uri: Uri, packDir: File, index: Int): String? {
        val stickerFile = File(packDir, "sticker_${System.currentTimeMillis()}_$index.png")
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            val rawBitmap = BitmapFactory.decodeStream(inputStream) ?: return null

            val maxDim = 512
            val w = rawBitmap.width
            val h = rawBitmap.height
            val scale = (maxDim.toFloat() / maxOf(w, h)).coerceAtMost(1.0f)
            val targetW = (w * scale).toInt().coerceAtLeast(1)
            val targetH = (h * scale).toInt().coerceAtLeast(1)

            val scaledBitmap = if (w != targetW || h != targetH) {
                Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true)
            } else {
                rawBitmap
            }

            FileOutputStream(stickerFile).use { fos ->
                scaledBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            StickerBitmapCache.put(stickerFile.absolutePath, scaledBitmap)
            return stickerFile.absolutePath
        }
        return null
    }

    private fun processVideoSticker(context: Context, uri: Uri, packDir: File): String? {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val durationMs = durationStr?.toLongOrNull() ?: 0L

            if (durationMs > 6000L) {
                return null
            }

            val stickerFile = File(packDir, "sticker_vid_${System.currentTimeMillis()}.mp4")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(stickerFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    var totalBytes = 0L
                    val maxBytes = 4 * 1024 * 1024

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        totalBytes += bytesRead
                        if (totalBytes > maxBytes) {
                            stickerFile.delete()
                            return null
                        }
                        output.write(buffer, 0, bytesRead)
                    }
                }
            }

            val firstFrame = retriever.getFrameAtTime(0)
            if (firstFrame != null) {
                StickerBitmapCache.put(stickerFile.absolutePath, firstFrame)
            }
            return stickerFile.absolutePath
        } catch (_: Exception) {
            return null
        } finally {
            try { retriever.release() } catch (_: Throwable) {}
        }
    }

    fun renamePack(context: Context, packId: String, newName: String): Boolean {
        val trimmed = newName.trim().ifEmpty { return false }
        val current = getStickerPacks(context).toMutableList()
        val index = current.indexOfFirst { it.id == packId }
        if (index != -1) {
            val old = current[index]
            current[index] = old.copy(name = trimmed)
            savePacks(context, current)
            return true
        }
        return false
    }

    @JvmStatic
    fun getPackById(context: Context, packId: String): StickerPack? {
        return getStickerPacks(context).find { it.id == packId }
    }

    fun deleteSticker(context: Context, packId: String, path: String) {
        val current = getStickerPacks(context).toMutableList()
        val pack = current.find { it.id == packId }
        if (pack != null) {
            pack.stickerPaths.remove(path)
            try {
                File(path).delete()
            } catch (_: Exception) {}
            savePacks(context, current)
        }
    }

    fun deletePack(context: Context, packId: String) {
        val current = getStickerPacks(context).toMutableList()
        val pack = current.find { it.id == packId }
        if (pack != null) {
            current.remove(pack)
            try {
                File(getStickersDir(context), packId).deleteRecursively()
            } catch (_: Exception) {}
            savePacks(context, current)
        }
    }

    fun setPackCover(context: Context, packId: String, coverPath: String?): Boolean {
        val current = getStickerPacks(context).toMutableList()
        val index = current.indexOfFirst { it.id == packId }
        if (index != -1) {
            val old = current[index]
            current[index] = old.copy(coverPath = coverPath)
            savePacks(context, current)
            return true
        }
        return false
    }

    fun reorderPacks(context: Context, fromIndex: Int, toIndex: Int): Boolean {
        val current = getStickerPacks(context).toMutableList()
        if (fromIndex in current.indices && toIndex in current.indices && fromIndex != toIndex) {
            val item = current.removeAt(fromIndex)
            current.add(toIndex, item)
            savePacks(context, current)
            return true
        }
        return false
    }

    fun reorderStickersInPack(context: Context, packId: String, fromIndex: Int, toIndex: Int): Boolean {
        val current = getStickerPacks(context).toMutableList()
        val pack = current.find { it.id == packId } ?: return false
        if (fromIndex in pack.stickerPaths.indices && toIndex in pack.stickerPaths.indices && fromIndex != toIndex) {
            val item = pack.stickerPaths.removeAt(fromIndex)
            pack.stickerPaths.add(toIndex, item)
            savePacks(context, current)
            return true
        }
        return false
    }

    fun getRecentStickers(context: Context): List<String> {
        return try {
            val file = File(getStickersDir(context), RECENTS_FILE)
            if (!file.exists()) return emptyList()
            val type = object : TypeToken<List<String>>() {}.type
            val list: List<String> = gson.fromJson(file.readText(), type) ?: emptyList()
            list.filter { File(it).exists() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addRecentSticker(context: Context, path: String) {
        try {
            if (!File(path).exists()) return
            val recents = getRecentStickers(context).toMutableList()
            recents.remove(path)
            recents.add(0, path)
            val trimmed = recents.take(24)
            val file = File(getStickersDir(context), RECENTS_FILE)
            file.writeText(gson.toJson(trimmed))
        } catch (_: Exception) {}
    }

    fun clearRecentStickers(context: Context) {
        try {
            val file = File(getStickersDir(context), RECENTS_FILE)
            if (file.exists()) file.delete()
        } catch (_: Exception) {}
    }

    private fun savePacks(context: Context, packs: List<StickerPack>) {
        try {
            val rootDir = getStickersDir(context)
            val metaFile = File(rootDir, META_FILE)
            metaFile.writeText(gson.toJson(packs))
        } catch (_: Exception) {}
    }

    private fun saveReceivedPacks(context: Context, packs: List<StickerPack>) {
        try {
            val metaFile = File(getReceivedStickersDir(context), RECEIVED_META_FILE)
            metaFile.writeText(gson.toJson(packs))
        } catch (_: Exception) {}
    }

    private fun getStickersDir(context: Context): File {
        return File(context.filesDir, "stickers").apply { mkdirs() }
    }

    private fun getReceivedStickersDir(context: Context): File {
        return File(context.filesDir, "received_stickers").apply { mkdirs() }
    }
}
