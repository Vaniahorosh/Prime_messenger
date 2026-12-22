package com.messenger.prime

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Lightweight persistent retry queue for outgoing P2P text packets.
 * Tracks unacknowledged messages by message ID so reconnects can safely re-deliver
 * without losing messages or duplicating already-acknowledged entries.
 */
object MessageDeliveryQueue {

    private const val PREFS_NAME = "PrimeDeliveryQueue"
    private const val KEY_ITEMS = "pending_items"
    private const val MAX_ITEMS = 100
    private const val MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L

    data class PendingPacket(
        val peerKey: String,
        val msgId: String,
        val payload: String,
        val timestampMs: Long
    )

    private fun normalizePeer(peerKey: String?): String {
        return peerKey?.trim()?.uppercase(Locale.ROOT).orEmpty()
    }

    @JvmStatic
    @Synchronized
    fun enqueuePending(
        context: Context,
        peerKey: String,
        msgId: String,
        payload: String,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val normPeer = normalizePeer(peerKey)
        if (normPeer.isEmpty() || msgId.isBlank() || payload.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = loadRawList(prefs, timestampMs).toMutableList()
        current.removeAll { it.peerKey == normPeer && it.msgId == msgId }
        current.add(PendingPacket(normPeer, msgId, payload, timestampMs))
        while (current.size > MAX_ITEMS) {
            current.removeAt(0)
        }
        saveRawList(prefs, current)
    }

    @JvmStatic
    @Synchronized
    fun markAcked(context: Context, peerKey: String, msgId: String): Boolean {
        val normPeer = normalizePeer(peerKey)
        if (normPeer.isEmpty() || msgId.isBlank()) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = loadRawList(prefs, System.currentTimeMillis()).toMutableList()
        val removed = current.removeAll { it.peerKey == normPeer && it.msgId == msgId }
        if (removed) {
            saveRawList(prefs, current)
        }
        return removed
    }

    @JvmStatic
    @Synchronized
    fun getPendingForPeer(
        context: Context,
        peerKey: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<PendingPacket> {
        val normPeer = normalizePeer(peerKey)
        if (normPeer.isEmpty()) return emptyList()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return loadRawList(prefs, nowMs)
            .filter { it.peerKey == normPeer }
            .sortedBy { it.timestampMs }
    }

    @JvmStatic
    @Synchronized
    fun clearPeer(context: Context, peerKey: String) {
        val normPeer = normalizePeer(peerKey)
        if (normPeer.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = loadRawList(prefs, System.currentTimeMillis()).toMutableList()
        if (current.removeAll { it.peerKey == normPeer }) {
            saveRawList(prefs, current)
        }
    }

    internal fun filterAndCompact(
        items: List<PendingPacket>,
        nowMs: Long,
        maxItems: Int = MAX_ITEMS,
        maxAgeMs: Long = MAX_AGE_MS
    ): List<PendingPacket> {
        val valid = items.filter { nowMs - it.timestampMs <= maxAgeMs }
        return if (valid.size > maxItems) valid.takeLast(maxItems) else valid
    }

    private fun loadRawList(prefs: SharedPreferences, nowMs: Long): List<PendingPacket> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val parsed = ArrayList<PendingPacket>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val peer = o.optString("peer", "")
                val id = o.optString("id", "")
                val payload = o.optString("payload", "")
                val ts = o.optLong("ts", 0L)
                if (peer.isNotEmpty() && id.isNotEmpty() && payload.isNotEmpty()) {
                    parsed.add(PendingPacket(peer, id, payload, ts))
                }
            }
            filterAndCompact(parsed, nowMs)
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveRawList(prefs: SharedPreferences, items: List<PendingPacket>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("peer", item.peerKey)
                    put("id", item.msgId)
                    put("payload", item.payload)
                    put("ts", item.timestampMs)
                }
            )
        }
        prefs.edit().putString(KEY_ITEMS, arr.toString()).apply()
    }
}
