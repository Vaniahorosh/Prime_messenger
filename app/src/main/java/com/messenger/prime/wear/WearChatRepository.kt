package com.messenger.prime.wear

import android.content.Context
import com.messenger.prime.AvatarManager
import com.messenger.prime.BluetoothConnectionManager
import com.messenger.prime.BluetoothSocketHolder
import com.messenger.prime.ChatHistoryManager
import com.messenger.prime.ChatListNotifier
import com.messenger.prime.ChatMessage
import com.messenger.prime.MessageStatus
import com.messenger.prime.PrimeCompanionServer
import com.messenger.prime.events.ChatEvent
import org.json.JSONArray
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class WearChatSummary(
    val id: String,
    val name: String,
    val lastMessage: String,
    val time: String,
    val timestamp: Long,
    val unreadCount: Int,
    val isConnected: Boolean,
    val isPinned: Boolean
)

data class WearChatMessage(
    val id: String,
    val text: String,
    val time: String,
    val isOutgoing: Boolean,
    val timestamp: Long,
    val isRead: Boolean
)

sealed class WearSendResult {
    data object Sent : WearSendResult()
    data object NotConnected : WearSendResult()
    data object Failed : WearSendResult()
}

/**
 * Lightweight bridge between the Wear OS Compose UI and Prime's existing
 * local storage (ChatHistoryManager) and Bluetooth/Desktop transports.
 */
object WearChatRepository {

    fun isLoggedIn(context: Context): Boolean {
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        return sp.getBoolean("is_logged_in", false)
    }

    fun loadChats(context: Context): List<WearChatSummary> {
        return try {
            val json = ChatHistoryManager.getPersistedChatsJson(context)
            val array = JSONArray(json)
            val result = ArrayList<WearChatSummary>(array.length())

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val rawName = obj.optString("name", "").trim()
                val name = rawName.ifEmpty { id }
                if (name.isEmpty()) continue

                val lastMsg = obj.optString("lastMessage", "")
                    .let { ChatMessage.formatSummaryText(it) }
                    .ifEmpty { "" }
                val time = obj.optString("time", "")
                val timestamp = obj.optLong("timestamp", 0L)
                val unreadCount = obj.optInt("unreadCount", 0)
                val isPinned = obj.optBoolean("isPinned", false)
                val targetAddr = id.ifEmpty { name }
                val isConnected = isChatConnected(context, name, targetAddr)

                result.add(
                    WearChatSummary(
                        id = targetAddr,
                        name = name,
                        lastMessage = lastMsg,
                        time = time,
                        timestamp = timestamp,
                        unreadCount = unreadCount,
                        isConnected = isConnected,
                        isPinned = isPinned
                    )
                )
            }

            result.sortedWith(
                compareByDescending<WearChatSummary> { it.isPinned }
                    .thenByDescending { it.timestamp }
            )
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadMessages(context: Context, chat: WearChatSummary, limit: Int = 30): List<WearChatMessage> {
        return try {
            val byName = ChatHistoryManager.loadMessages(context, chat.name)
            val raw = if (byName.isNotEmpty() || chat.id.equals(chat.name, ignoreCase = true)) {
                byName
            } else {
                ChatHistoryManager.loadMessages(context, chat.id)
            }

            val deduped = ChatHistoryManager.deduplicateMessagesList(raw)
            val tail = if (deduped.size > limit) deduped.subList(deduped.size - limit, deduped.size) else deduped

            tail.mapIndexed { idx, msg ->
                WearChatMessage(
                    id = msg.messageId ?: "${msg.timestamp}_$idx",
                    text = ChatMessage.getSummaryDescription(msg).ifEmpty { msg.text ?: "" },
                    time = msg.time ?: "",
                    isOutgoing = msg.isOutgoing,
                    timestamp = msg.timestamp,
                    isRead = msg.messageStatus == MessageStatus.READ
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun isChatConnected(context: Context, chatName: String, deviceAddress: String): Boolean {
        val targetAddr = deviceAddress.ifEmpty { chatName }
        val isDesktopTarget = "PrimeDesktop".equals(targetAddr, ignoreCase = true) ||
            "PrimeDesktop".equals(chatName, ignoreCase = true) ||
            AvatarManager.isDesktopContact(context, chatName, targetAddr)

        val btConnected = BluetoothConnectionManager.getInstance().isConnected(targetAddr) ||
            BluetoothSocketHolder.isConnectedWith(deviceAddress, chatName)
        val desktopConnected = isDesktopTarget && PrimeCompanionServer.hasConnectedClients()

        return btConnected || desktopConnected
    }

    fun markChatRead(context: Context, chat: WearChatSummary) {
        try {
            val isDesktopTarget = "PrimeDesktop".equals(chat.id, ignoreCase = true) ||
                "PrimeDesktop".equals(chat.name, ignoreCase = true) ||
                AvatarManager.isDesktopContact(context, chat.name, chat.id)

            val receiptPayload = "READ_ALL:::MARK_READ".toByteArray(StandardCharsets.UTF_8)
            if (BluetoothConnectionManager.getInstance().isConnected(chat.id)) {
                BluetoothConnectionManager.getInstance().sendPacket(chat.id, 0x0A.toByte(), receiptPayload)
            }
            if (isDesktopTarget && PrimeCompanionServer.hasConnectedClients()) {
                PrimeCompanionServer.broadcastPacket(0x0A.toByte(), receiptPayload)
            }

            ChatHistoryManager.markIncomingMessagesAsRead(context, chat.name, "READ_ALL")
            if (!chat.id.equals(chat.name, ignoreCase = true)) {
                ChatHistoryManager.markIncomingMessagesAsRead(context, chat.id, "READ_ALL")
            }
            ChatHistoryManager.clearUnreadCountInPersistedChats(context, chat.name)
            if (!chat.id.equals(chat.name, ignoreCase = true)) {
                ChatHistoryManager.clearUnreadCountInPersistedChats(context, chat.id)
            }
            ChatListNotifier.emitEvent(ChatEvent.GeneralUpdate)
        } catch (_: Exception) {
        }
    }

    fun sendTextReply(context: Context, chat: WearChatSummary, rawText: String): WearSendResult {
        val text = rawText.trim()
        if (text.isEmpty()) return WearSendResult.Failed

        val targetAddr = chat.id.ifEmpty { chat.name }
        val isDesktopTarget = "PrimeDesktop".equals(targetAddr, ignoreCase = true) ||
            "PrimeDesktop".equals(chat.name, ignoreCase = true) ||
            AvatarManager.isDesktopContact(context, chat.name, targetAddr)

        val btConnected = BluetoothConnectionManager.getInstance().isConnected(targetAddr) ||
            BluetoothSocketHolder.isConnectedWith(chat.id, chat.name)
        val desktopConnected = isDesktopTarget && PrimeCompanionServer.hasConnectedClients()

        if (!btConnected && !desktopConnected) {
            return WearSendResult.NotConnected
        }

        return try {
            val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val currentUser = sp.getString("current_user", "") ?: ""
            val myDisplayName = sp.getString("my_name", null)
                ?.takeIf { it.isNotEmpty() }
                ?: sp.getString("my_local_name", null)?.takeIf { it.isNotEmpty() }
                ?: sp.getString("${currentUser}_name", currentUser)
                ?: currentUser
            val localUser = myDisplayName.ifEmpty { "Пользователь" }

            val timestamp = System.currentTimeMillis()
            val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
            val messageId = "${localUser}_${timestamp}_${UUID.randomUUID().toString().substring(0, 4)}"

            val msg = ChatMessage(text, time, localUser, true, null, timestamp, null, messageId)
            msg.messageStatus = MessageStatus.SENT

            val packetContent = "$messageId:::$text"
            val payload = packetContent.toByteArray(StandardCharsets.UTF_8)

            if (btConnected) {
                BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x01.toByte(), payload)
            }
            if (desktopConnected) {
                PrimeCompanionServer.broadcastPacket(0x01.toByte(), payload)
            }

            ChatHistoryManager.saveMessage(context, chat.name, msg)
            if (!targetAddr.equals(chat.name, ignoreCase = true)) {
                ChatHistoryManager.saveMessage(context, targetAddr, msg)
            }
            updatePersistedChatPreview(context, chat.name, targetAddr, text, time, timestamp)
            ChatListNotifier.emitEvent(ChatEvent.GeneralUpdate)
            WearSendResult.Sent
        } catch (_: Exception) {
            WearSendResult.Failed
        }
    }

    private fun updatePersistedChatPreview(
        context: Context,
        chatName: String,
        deviceAddr: String,
        lastMsg: String,
        timeStr: String,
        timestamp: Long
    ) {
        try {
            val json = ChatHistoryManager.getPersistedChatsJson(context)
            val array = JSONArray(json)
            val newArray = JSONArray()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val user = obj.optString("name", "")
                val id = obj.optString("id", "")
                if ((chatName.isNotEmpty() && user.equals(chatName, ignoreCase = true)) ||
                    (deviceAddr.isNotEmpty() && deviceAddr.equals(id, ignoreCase = true))
                ) {
                    obj.put("lastMessage", lastMsg)
                    obj.put("time", timeStr)
                    obj.put("timestamp", timestamp)
                    obj.put("messageStatus", "SENT")
                    obj.put("unreadCount", 0)
                }
                newArray.put(obj)
            }
            ChatHistoryManager.savePersistedChatsJson(context, newArray.toString())
        } catch (_: Exception) {
        }
    }
}
