package com.messenger.prime

import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.net.toUri
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.messenger.prime.databinding.ItemChatBinding
import com.messenger.prime.databinding.ItemChatFooterBinding
import java.io.File

class ChatDiffCallback(
    private val oldList: List<ChatModel>,
    private val newList: List<ChatModel>
) : DiffUtil.Callback() {

    override fun getOldListSize(): Int = oldList.size
    override fun getNewListSize(): Int = newList.size

    override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
        val oldItem = oldList[oldItemPosition]
        val newItem = newList[newItemPosition]
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
        val oldItem = oldList[oldItemPosition]
        val newItem = newList[newItemPosition]
        return oldItem == newItem
    }

    override fun getChangePayload(oldItemPosition: Int, newItemPosition: Int): Any? {
        val oldItem = oldList[oldItemPosition]
        val newItem = newList[newItemPosition]
        if (oldItem.id == "__footer__" || newItem.id == "__footer__") return null

        val diffBundle = Bundle()
        if (oldItem.lastMessage != newItem.lastMessage || oldItem.activityState != newItem.activityState || oldItem.isTyping != newItem.isTyping) {
            diffBundle.putString("lastMessage", newItem.lastMessage)
            diffBundle.putString("activityState", newItem.activityState)
            diffBundle.putBoolean("isTyping", newItem.isTyping)
        }
        if (oldItem.time != newItem.time) {
            diffBundle.putString("time", newItem.time)
        }
        if (oldItem.unreadCount != newItem.unreadCount) {
            diffBundle.putInt("unreadCount", newItem.unreadCount)
        }
        if (oldItem.messageStatus != newItem.messageStatus) {
            diffBundle.putString("messageStatus", newItem.messageStatus.name)
        }
        if (oldItem.onlineStatus != newItem.onlineStatus) {
            diffBundle.putString("onlineStatus", newItem.onlineStatus.name)
        }
        if (oldItem.avatarUri != newItem.avatarUri) {
            diffBundle.putString("avatarUri", newItem.avatarUri ?: "")
        }
        if (oldItem.mediaPreviewPath != newItem.mediaPreviewPath) {
            diffBundle.putString("mediaPreviewPath", newItem.mediaPreviewPath ?: "")
        }
        if (oldItem.name != newItem.name) {
            diffBundle.putString("name", newItem.name)
        }
        if (oldItem.isMuted != newItem.isMuted) {
            diffBundle.putBoolean("isMuted", newItem.isMuted)
        }
        if (oldItem.isPinned != newItem.isPinned) {
            diffBundle.putBoolean("isPinned", newItem.isPinned)
        }

        return if (!diffBundle.isEmpty) diffBundle else null
    }
}

class ChatListAdapter(
    private var chatList: List<ChatModel>,
    private val onChatClick: (ChatModel) -> Unit,
    private val onDeleteClick: (ChatModel, Int) -> Unit,
    private val onFindPeerClick: (() -> Unit)? = null,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_CHAT = 0
        private const val TYPE_FOOTER = 1
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val bluetoothCheckCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
        private val mediaFileMetaCache = android.util.LruCache<String, Long>(256)

        private fun isBluetoothAddress(text: String): Boolean {
            if (text.length != 17) return false
            return bluetoothCheckCache.getOrPut(text) { BluetoothAdapter.checkBluetoothAddress(text) }
        }
    }

    private val footerDummy = ChatModel(id = "__footer__", name = "", lastMessage = "", time = "", avatarUri = null)

    var isSearchActive = false
        private set

    var currentSearchQuery = ""
        private set

    var isSelectionMode = false
        private set

    private var isCompactMode = false

    fun setCompactMode(compact: Boolean) {
        if (isCompactMode != compact) {
            isCompactMode = compact
            notifyDataSetChanged()
        }
    }

    var activeChatId: String? = null
        set(value) {
            if (field != value) {
                val oldValue = field
                field = value
                if (oldValue != null) {
                    val oldIdx = chatList.indexOfFirst { it.id.equals(oldValue, ignoreCase = true) || it.name.equals(oldValue, ignoreCase = true) }
                    if (oldIdx != -1) notifyItemChanged(oldIdx)
                }
                if (value != null) {
                    val newIdx = chatList.indexOfFirst { it.id.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                    if (newIdx != -1) notifyItemChanged(newIdx)
                }
            }
        }

    val selectedItems = mutableSetOf<String>()
    var onSelectionChanged: ((Set<String>) -> Unit)? = null

    private fun isSystemChat(chat: ChatModel): Boolean {
        if (chat.id == "ai_prime_chat" || chat.id == "notes_chat_item") return true
        if ("Заметки".equals(chat.name, ignoreCase = true) || "Prime AI".equals(chat.name, ignoreCase = true)) return true
        return false
    }

    fun swapItems(fromPos: Int, toPos: Int) {
        if (fromPos in chatList.indices && toPos in chatList.indices) {
            val mutable = chatList.toMutableList()
            java.util.Collections.swap(mutable, fromPos, toPos)
            chatList = mutable
            notifyItemMoved(fromPos, toPos)
        }
    }

    fun toggleSelection(id: String) {
        if (selectedItems.contains(id)) {
            selectedItems.remove(id)
        } else {
            selectedItems.add(id)
        }
        val exitedSelectionMode = selectedItems.isEmpty()
        if (exitedSelectionMode) {
            isSelectionMode = false
        }
        onSelectionChanged?.invoke(selectedItems)
        if (exitedSelectionMode) {
            notifyItemRangeChanged(0, itemCount)
        } else {
            val pos = chatList.indexOfFirst { it.id == id }
            if (pos != -1) notifyItemChanged(pos)
        }
    }

    fun enterSelectionMode(id: String) {
        isSelectionMode = true
        selectedItems.clear()
        selectedItems.add(id)
        onSelectionChanged?.invoke(selectedItems)
        notifyItemRangeChanged(0, itemCount)
    }

    fun clearSelection() {
        isSelectionMode = false
        selectedItems.clear()
        onSelectionChanged?.invoke(selectedItems)
        notifyItemRangeChanged(0, itemCount)
    }

    private fun getSelectedItemBackground(context: Context): Drawable {
        val accentColor = ColorAccentManager.getCurrentAccentColor(context)
        val alphaAccent = ColorUtils.setAlphaComponent(accentColor, 45)
        val radiusPx = 24 * context.resources.displayMetrics.density

        val shape = GradientDrawable().apply {
            setColor(alphaAccent)
            cornerRadius = radiusPx
            setStroke((2 * context.resources.displayMetrics.density).toInt(), accentColor)
        }

        val mask = GradientDrawable().apply {
            setColor(android.graphics.Color.WHITE)
            cornerRadius = radiusPx
        }

        return RippleDrawable(
            ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, 90)),
            shape,
            mask
        )
    }

    private fun getActiveChatBackground(context: Context): Drawable {
        val accentColor = ColorAccentManager.getCurrentAccentColor(context)
        val alphaAccent = ColorUtils.setAlphaComponent(accentColor, 38)
        val radiusPx = 24 * context.resources.displayMetrics.density

        val shape = GradientDrawable().apply {
            setColor(alphaAccent)
            cornerRadius = radiusPx
            setStroke((1.5f * context.resources.displayMetrics.density).toInt(), ColorUtils.setAlphaComponent(accentColor, 180))
        }

        val mask = GradientDrawable().apply {
            setColor(android.graphics.Color.WHITE)
            cornerRadius = radiusPx
        }

        return RippleDrawable(
            ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, 70)),
            shape,
            mask
        )
    }

    fun setSearchQuery(query: String) {
        currentSearchQuery = query.trim()
    }

    private fun highlightSearchText(text: String, query: String, accentColor: Int): CharSequence {
        if (query.isEmpty() || text.isEmpty()) return text
        val normalizedText = text.replace('ё', 'е').replace('Ё', 'Е')
        val normalizedQuery = query.replace('ё', 'е').replace('Ё', 'Е')
        val tokens = normalizedQuery.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return text

        val spannable = SpannableString(text)
        var hasMatch = false

        for (token in tokens) {
            var startIdx = normalizedText.indexOf(token, 0, ignoreCase = true)
            while (startIdx >= 0) {
                val endIdx = (startIdx + token.length).coerceAtMost(text.length)
                spannable.setSpan(
                    ForegroundColorSpan(accentColor),
                    startIdx,
                    endIdx,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                spannable.setSpan(
                    StyleSpan(Typeface.BOLD),
                    startIdx,
                    endIdx,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                hasMatch = true
                startIdx = normalizedText.indexOf(token, endIdx, ignoreCase = true)
            }
        }
        return if (hasMatch) spannable else text
    }

    class ChatViewHolder(val binding: ItemChatBinding) : RecyclerView.ViewHolder(binding.root) {
        var isRevealed = false
        var typingRunnable: Runnable? = null
        var typingDotsCount = 0
        var isTypingAnimationRunning = false
        var currentBaseText = "Печатает"
        val handler = Handler(Looper.getMainLooper())

        @SuppressLint("SetTextI18n")
        fun startTypingAnimation(baseText: String = "Печатает") {
            if ((isTypingAnimationRunning && currentBaseText == baseText)) return
            stopTypingAnimation()

            isTypingAnimationRunning = true
            currentBaseText = baseText
            typingDotsCount = 0
            typingRunnable = object : Runnable {
                override fun run() {
                    typingDotsCount = (typingDotsCount + 1) % 4
                    val dots = ".".repeat(typingDotsCount)
                    binding.tvLastMessage.text = "$currentBaseText$dots"
                    handler.postDelayed(this, 300)
                }
            }
            handler.post(typingRunnable!!)
        }

        fun stopTypingAnimation() {
            isTypingAnimationRunning = false
            typingRunnable?.let { handler.removeCallbacks(it) }
            typingRunnable = null
        }

        fun resetReveal() {
            binding.layoutContent.animate().cancel()
            binding.layoutContent.translationX = 0f
            binding.layoutDelete.visibility = View.INVISIBLE
            isRevealed = false
        }
    }

    class FooterViewHolder(val binding: ItemChatFooterBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemViewType(position: Int): Int {
        if (position == chatList.size) return TYPE_FOOTER
        return TYPE_CHAT
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == TYPE_FOOTER) {
            val binding = ItemChatFooterBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            if (!PrimeTransitions.areAnimationsDisabled(parent.context)) {
                binding.cardFindPeer.addM3EBounceEffect(scaleDown = 0.97f)
            }
            binding.cardFindPeer.setOnClickListener {
                onFindPeerClick?.invoke()
            }
            FooterViewHolder(binding)
        } else {
            val binding = ItemChatBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            ChatViewHolder(binding)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isEmpty() || holder !is ChatViewHolder || position >= chatList.size) {
            super.onBindViewHolder(holder, position, payloads)
            return
        }

        val diffBundle = payloads.first() as? Bundle ?: run {
            super.onBindViewHolder(holder, position, payloads)
            return
        }

        val context = holder.itemView.context
        val chat = chatList[position]
        val binding = holder.binding

        if (diffBundle.containsKey("name")) {
            val rawName = if (isBluetoothAddress(chat.name)) "Собеседник" else chat.name
            val cleanName = rawName.replace("💻", "").trim()
            val isDesktop = AvatarManager.isDesktopContact(context, chat.id, chat.name)
            val accentColor = ColorAccentManager.getCurrentAccentColor(context)
            val displayName: CharSequence = if (isSearchActive && currentSearchQuery.isNotEmpty()) {
                val highlighted = highlightSearchText(cleanName, currentSearchQuery, accentColor)
                if (isDesktop) {
                    AvatarManager.formatNameWithDesktopIcon(context, highlighted.toString(), true, accentColor)
                } else {
                    highlighted
                }
            } else {
                AvatarManager.formatNameWithDesktopIcon(context, cleanName, isDesktop, accentColor)
            }
            binding.tvContactName.text = displayName
        }

        if (diffBundle.containsKey("lastMessage") || diffBundle.containsKey("activityState") || diffBundle.containsKey("isTyping") || diffBundle.containsKey("onlineStatus")) {
            val now = System.currentTimeMillis()
            val isOnline = chat.onlineStatus == OnlineStatus.ONLINE
            val isCurrentlyTyping = isOnline && (chat.isTyping || "TYPING".equals(chat.activityState, ignoreCase = true) || (chat.typingUntil > 0 && chat.typingUntil > now))
            val accentColor = ColorAccentManager.getCurrentAccentColor(context)

            if (!isOnline) {
                holder.stopTypingAnimation()
                binding.tvLastMessage.text = if (isSearchActive && currentSearchQuery.isNotEmpty()) {
                    highlightSearchText(chat.lastMessage, currentSearchQuery, accentColor)
                } else {
                    chat.lastMessage
                }
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_text_secondary))
                binding.tvLastMessage.setTypeface(null, Typeface.NORMAL)
            } else if (!isCurrentlyTyping && chat.activityState == "IDLE" && isSearchActive && currentSearchQuery.isNotEmpty()) {
                holder.stopTypingAnimation()
                binding.tvLastMessage.text = highlightSearchText(chat.lastMessage, currentSearchQuery, accentColor)
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_text_secondary))
                binding.tvLastMessage.setTypeface(null, Typeface.NORMAL)
            } else if ("RECORDING_VOICE".equals(chat.activityState, ignoreCase = true) || "RECORDING_AUDIO".equals(chat.activityState, ignoreCase = true)) {
                holder.startTypingAnimation("Записывает голосовое")
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
            } else if ("RECORDING_VIDEO_NOTE".equals(chat.activityState, ignoreCase = true)) {
                holder.startTypingAnimation("Записывает видеокружок")
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
            } else if ("SENDING_VIDEO_NOTE".equals(chat.activityState, ignoreCase = true)) {
                holder.startTypingAnimation("Отправка видеокружка")
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
            } else if ("SELECTING_MEDIA".equals(chat.activityState, ignoreCase = true) || "SELECTING_FILE".equals(chat.activityState, ignoreCase = true)) {
                holder.startTypingAnimation("Выбирает файл или медиа")
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_success))
                binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
            } else if ("SENDING_MEDIA".equals(chat.activityState, ignoreCase = true) || "SENDING_PHOTO".equals(chat.activityState, ignoreCase = true) || "SENDING_VIDEO".equals(chat.activityState, ignoreCase = true)) {
                holder.startTypingAnimation("Отправка медиа")
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_success))
                binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
            } else if ("SENDING_FILE".equals(chat.activityState, ignoreCase = true)) {
                holder.startTypingAnimation("Отправка файла")
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_success))
                binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
            } else if ("VIEWING_PHOTO".equals(chat.activityState, ignoreCase = true)) {
                holder.stopTypingAnimation()
                binding.tvLastMessage.text = "Смотрит фото"
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
            } else if ("VIEWING_VIDEO".equals(chat.activityState, ignoreCase = true)) {
                holder.stopTypingAnimation()
                binding.tvLastMessage.text = "Смотрит видео"
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
            } else if ("VIEWING_FILE".equals(chat.activityState, ignoreCase = true)) {
                holder.stopTypingAnimation()
                binding.tvLastMessage.text = "Смотрит файл"
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
            } else if ("READING_MODE".equals(chat.activityState, ignoreCase = true)) {
                holder.stopTypingAnimation()
                binding.tvLastMessage.text = "В режиме чтения"
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
            } else if ("LISTENING_MUSIC".equals(chat.activityState, ignoreCase = true) || "LISTENING_AUDIO".equals(chat.activityState, ignoreCase = true) || chat.activityState.startsWith("LISTENING_TRACK", ignoreCase = true)) {
                holder.stopTypingAnimation()
                binding.tvLastMessage.text = "Слушает аудио..."
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
            } else if (isCurrentlyTyping) {
                holder.startTypingAnimation("Печатает")
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_success))
                binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
            } else {
                holder.stopTypingAnimation()
                binding.tvLastMessage.text = chat.lastMessage
                binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_text_secondary))
                binding.tvLastMessage.setTypeface(null, Typeface.NORMAL)
            }
        }

        if (diffBundle.containsKey("time")) {
            binding.tvMessageTime.text = chat.time
        }

        if (diffBundle.containsKey("unreadCount")) {
            val count = diffBundle.getInt("unreadCount")
            if (count > 0) {
                binding.tvUnreadCounter.visibility = View.VISIBLE
                binding.tvUnreadCounter.text = if (count > 99) "99+" else count.toString()
                val bg = (binding.tvUnreadCounter.background as? GradientDrawable) ?: GradientDrawable().apply { cornerRadius = 100f }
                bg.setColor(if (chat.isMuted) ContextCompat.getColor(context, R.color.prime_text_secondary) else ContextCompat.getColor(context, R.color.prime_brand))
                binding.tvUnreadCounter.background = bg
            } else {
                binding.tvUnreadCounter.visibility = View.GONE
            }
        }

        if (diffBundle.containsKey("messageStatus")) {
            when (chat.messageStatus) {
                MessageStatus.SENDING -> {
                    binding.ivMessageStatus.visibility = View.VISIBLE
                    binding.ivMessageStatus.setImageResource(R.drawable.ic_clock)
                }
                MessageStatus.SENT -> {
                    binding.ivMessageStatus.visibility = View.VISIBLE
                    binding.ivMessageStatus.setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_done))
                }
                MessageStatus.READ -> {
                    binding.ivMessageStatus.visibility = View.VISIBLE
                    binding.ivMessageStatus.setImageResource(R.drawable.ic_done_all)
                }
                MessageStatus.ERROR -> {
                    binding.ivMessageStatus.visibility = View.VISIBLE
                    binding.ivMessageStatus.setImageResource(R.drawable.ic_error)
                }
                MessageStatus.NONE -> {
                    binding.ivMessageStatus.visibility = View.GONE
                }
            }
        }

        if (diffBundle.containsKey("onlineStatus")) {
            when (chat.onlineStatus) {
                OnlineStatus.ONLINE -> {
                    binding.viewOnlineStatus.visibility = View.VISIBLE
                    val bg = (binding.viewOnlineStatus.background as? GradientDrawable) ?: GradientDrawable().apply { shape = GradientDrawable.OVAL }
                    bg.setColor(ContextCompat.getColor(context, R.color.prime_success))
                    binding.viewOnlineStatus.background = bg
                }
                OnlineStatus.BLOCKED -> {
                    binding.viewOnlineStatus.visibility = View.VISIBLE
                    val bg = (binding.viewOnlineStatus.background as? GradientDrawable) ?: GradientDrawable().apply { shape = GradientDrawable.OVAL }
                    bg.setColor(ContextCompat.getColor(context, R.color.prime_danger))
                    binding.viewOnlineStatus.background = bg
                }
                OnlineStatus.OFFLINE -> {
                    binding.viewOnlineStatus.visibility = View.GONE
                }
            }
        }

        if (diffBundle.containsKey("isMuted") || diffBundle.containsKey("isPinned")) {
            binding.ivMuteStatus.visibility = if (chat.isMuted) View.VISIBLE else View.GONE
            binding.ivPinStatus.visibility = if (chat.isPinned) View.VISIBLE else View.GONE
        }

        if (diffBundle.containsKey("mediaPreviewPath")) {
            bindMediaPreview(holder, chat)
        }

        if (diffBundle.containsKey("avatarUri")) {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    private fun bindMediaPreview(holder: ChatViewHolder, chat: ChatModel) {
        val binding = holder.binding
        val context = holder.itemView.context
        val path = chat.mediaPreviewPath

        if (!path.isNullOrEmpty()) {
            val cachedModified = mediaFileMetaCache.get(path)
            val lastModified = if (cachedModified != null) {
                cachedModified
            } else {
                val file = File(path)
                val meta = if (file.exists() && file.length() > 0L) file.lastModified() else 0L
                mediaFileMetaCache.put(path, meta)
                meta
            }
            if (lastModified > 0L) {
                binding.ivMediaPreview.visibility = View.VISIBLE
                val radiusPx = (8 * context.resources.displayMetrics.density).toInt()
                val key = "$path|$lastModified|r=$radiusPx"
                if (binding.ivMediaPreview.getTag(R.id.tag_media_path_key) == key && binding.ivMediaPreview.drawable != null) {
                    return
                }
                val samePath = binding.ivMediaPreview.getTag(R.id.tag_media_path_key)?.toString()?.startsWith("$path|") == true
                val existing = if (samePath) binding.ivMediaPreview.drawable else null
                binding.ivMediaPreview.setTag(R.id.tag_media_path_key, key)
                try {
                    Glide.with(context)
                        .load(File(path))
                        .transform(CenterCrop(), RoundedCorners(radiusPx))
                        .dontAnimate()
                        .placeholder(existing)
                        .into(binding.ivMediaPreview)
                } catch (_: Exception) {}
                return
            }
        }

        binding.ivMediaPreview.setTag(R.id.tag_media_path_key, null)
        binding.ivMediaPreview.visibility = View.GONE
        try {
            Glide.with(context).clear(binding.ivMediaPreview)
        } catch (_: Exception) {}
        binding.ivMediaPreview.setImageDrawable(null)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is FooterViewHolder -> {
                if (isSearchActive || isSelectionMode || chatList.isEmpty()) {
                    holder.itemView.layoutParams = RecyclerView.LayoutParams(0, 0)
                    holder.itemView.visibility = View.GONE
                } else {
                    val context = holder.itemView.context
                    val accentColor = ColorAccentManager.getCurrentAccentColor(context)
                    val isDark = SettingsSupport.isDarkThemeActive(context)
                    val density = context.resources.displayMetrics.density

                    holder.itemView.layoutParams = RecyclerView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    holder.itemView.visibility = View.VISIBLE

                    val iconBg = (holder.binding.flFindPeerIcon.background as? GradientDrawable) ?: GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                    }
                    iconBg.cornerRadius = 14 * density
                    iconBg.setColor(ColorUtils.setAlphaComponent(accentColor, if (isDark) 42 else 26))
                    holder.binding.flFindPeerIcon.background = iconBg
                    holder.binding.ivFindPeerIcon.setColorFilter(accentColor)
                }
            }
            is ChatViewHolder -> {
                if (position < 0 || position >= chatList.size) return
                val chat = chatList[position]
                val context = holder.itemView.context
                val binding = holder.binding

                holder.resetReveal()
                bindMediaPreview(holder, chat)

                binding.tvUserInitials.visibility = View.GONE

                val now = System.currentTimeMillis()
                val isOnline = chat.onlineStatus == OnlineStatus.ONLINE
                val isCurrentlyTyping = isOnline && (chat.isTyping || "TYPING".equals(chat.activityState, ignoreCase = true) || (chat.typingUntil > 0 && chat.typingUntil > now))

                val rawName = if (isBluetoothAddress(chat.name)) "Собеседник" else chat.name
                val cleanName = rawName.replace("💻", "").trim()
                val isDesktop = AvatarManager.isDesktopContact(context, chat.id, chat.name)
                val accentColor = ColorAccentManager.getCurrentAccentColor(context)

                val displayName: CharSequence = if (isSearchActive && currentSearchQuery.isNotEmpty()) {
                    val highlighted = highlightSearchText(cleanName, currentSearchQuery, accentColor)
                    if (isDesktop) {
                        AvatarManager.formatNameWithDesktopIcon(context, highlighted.toString(), true, accentColor)
                    } else {
                        highlighted
                    }
                } else {
                    AvatarManager.formatNameWithDesktopIcon(context, cleanName, isDesktop, accentColor)
                }
                binding.tvContactName.text = displayName

                if (!isOnline) {
                    holder.stopTypingAnimation()
                    binding.tvLastMessage.text = if (isSearchActive && currentSearchQuery.isNotEmpty()) {
                        highlightSearchText(chat.lastMessage, currentSearchQuery, accentColor)
                    } else {
                        chat.lastMessage
                    }
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_text_secondary))
                    binding.tvLastMessage.setTypeface(null, Typeface.NORMAL)
                } else if (!isCurrentlyTyping && chat.activityState == "IDLE" && isSearchActive && currentSearchQuery.isNotEmpty()) {
                    holder.stopTypingAnimation()
                    binding.tvLastMessage.text = highlightSearchText(chat.lastMessage, currentSearchQuery, accentColor)
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_text_secondary))
                    binding.tvLastMessage.setTypeface(null, Typeface.NORMAL)
                } else if ("RECORDING_VOICE".equals(chat.activityState, ignoreCase = true) || "RECORDING_AUDIO".equals(chat.activityState, ignoreCase = true)) {
                    holder.startTypingAnimation("Записывает голосовое")
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                    binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
                } else if ("RECORDING_VIDEO_NOTE".equals(chat.activityState, ignoreCase = true)) {
                    holder.startTypingAnimation("Записывает видеокружок")
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                    binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
                } else if ("SENDING_VIDEO_NOTE".equals(chat.activityState, ignoreCase = true)) {
                    holder.startTypingAnimation("Отправка видеокружка")
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                    binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
                } else if ("SELECTING_MEDIA".equals(chat.activityState, ignoreCase = true) || "SELECTING_FILE".equals(chat.activityState, ignoreCase = true)) {
                    holder.startTypingAnimation("Выбирает файл или медиа")
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_success))
                    binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
                } else if ("SENDING_MEDIA".equals(chat.activityState, ignoreCase = true) || "SENDING_PHOTO".equals(chat.activityState, ignoreCase = true) || "SENDING_VIDEO".equals(chat.activityState, ignoreCase = true)) {
                    holder.startTypingAnimation("Отправка медиа")
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_success))
                    binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
                } else if ("SENDING_FILE".equals(chat.activityState, ignoreCase = true)) {
                    holder.startTypingAnimation("Отправка файла")
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_success))
                    binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
                } else if ("VIEWING_PHOTO".equals(chat.activityState, ignoreCase = true)) {
                    holder.stopTypingAnimation()
                    binding.tvLastMessage.text = "Смотрит фото"
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                    binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
                } else if ("VIEWING_VIDEO".equals(chat.activityState, ignoreCase = true)) {
                    holder.stopTypingAnimation()
                    binding.tvLastMessage.text = "Смотрит видео"
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                    binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
                } else if ("VIEWING_FILE".equals(chat.activityState, ignoreCase = true)) {
                    holder.stopTypingAnimation()
                    binding.tvLastMessage.text = "Смотрит файл"
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                    binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
                } else if ("READING_MODE".equals(chat.activityState, ignoreCase = true)) {
                    holder.stopTypingAnimation()
                    binding.tvLastMessage.text = "В режиме чтения"
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                    binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
                } else if ("LISTENING_MUSIC".equals(chat.activityState, ignoreCase = true) || "LISTENING_AUDIO".equals(chat.activityState, ignoreCase = true) || chat.activityState.startsWith("LISTENING_TRACK", ignoreCase = true)) {
                    holder.stopTypingAnimation()
                    binding.tvLastMessage.text = "Слушает аудио..."
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_brand))
                    binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
                } else if (isCurrentlyTyping) {
                    holder.startTypingAnimation("Печатает")
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_success))
                    binding.tvLastMessage.setTypeface(null, Typeface.ITALIC)
                } else {
                    holder.stopTypingAnimation()
                    binding.tvLastMessage.text = chat.lastMessage
                    binding.tvLastMessage.setTextColor(ContextCompat.getColor(context, R.color.prime_text_secondary))
                    binding.tvLastMessage.setTypeface(null, Typeface.NORMAL)
                }
                binding.tvMessageTime.text = chat.time

                if (chat.id == "block_test_contact") {
                    AvatarFrameHelper.applyPeerAvatarFrame(
                        binding.avatarFrameChatItem,
                        context,
                        AvatarFrameHelper.DEFAULT_FRAME_KEY,
                        1.5f
                    )
                    val radiusPx = (14 * context.resources.displayMetrics.density).toInt()
                    Glide.with(context)
                        .load(R.drawable.prime_logo)
                        .transform(CenterCrop(), RoundedCorners(radiusPx))
                        .placeholder(R.drawable.ic_person)
                        .into(binding.ivUserAvatar)
                    binding.ivUserAvatar.visibility = View.VISIBLE
                    binding.tvUserInitials.visibility = View.GONE
                } else {
                    val peerFrameKey = if (isSystemChat(chat)) {
                        AvatarFrameHelper.DEFAULT_FRAME_KEY
                    } else {
                        AccountManager.getPeerAvatarFrame(context, chat.name, chat.id)
                    }
                    AvatarFrameHelper.applyPeerAvatarFrame(
                        binding.avatarFrameChatItem,
                        context,
                        peerFrameKey,
                        1.5f
                    )
                    val avatarToLoad = chat.avatarUri ?: AvatarManager.getContactAvatarUriOrFile(context, chat.id, chat.name)
                    if (peerFrameKey != AvatarFrameHelper.DEFAULT_FRAME_KEY) {
                        val sizePx = (56 * context.resources.displayMetrics.density).toInt()
                        AvatarFrameHelper.loadFullBleedAvatar(context, avatarToLoad, binding.ivUserAvatar, cleanName, sizePx)
                        binding.ivUserAvatar.visibility = View.VISIBLE
                        binding.tvUserInitials.visibility = View.GONE
                    } else if (!avatarToLoad.isNullOrEmpty()) {
                        loadAvatarIntoView(context, avatarToLoad, binding.ivUserAvatar, chat.name)
                        binding.ivUserAvatar.visibility = View.VISIBLE
                        binding.tvUserInitials.visibility = View.GONE
                    } else {
                        binding.ivUserAvatar.setTag(R.id.tag_avatar_load_key, null)
                        binding.ivUserAvatar.setImageDrawable(null)
                        val initial = if (chat.name.isNotEmpty()) chat.name.take(1).uppercase() else "P"
                        binding.tvUserInitials.text = initial
                        binding.tvUserInitials.visibility = View.VISIBLE
                        binding.ivUserAvatar.visibility = View.INVISIBLE
                        val color = getAvatarColor(chat.name)
                        val radiusPx = getAvatarCornerRadiusPx(context, (54 * context.resources.displayMetrics.density).toInt()).toFloat()
                        val bg = (binding.tvUserInitials.background as? GradientDrawable) ?: GradientDrawable().apply { shape = GradientDrawable.RECTANGLE }
                        bg.cornerRadius = radiusPx
                        bg.setColor(color)
                        binding.tvUserInitials.background = bg
                    }
                }

                if (isSelectionMode) {
                    val isSelected = selectedItems.contains(chat.id)
                    if (isSelected) {
                        binding.layoutContent.background = getSelectedItemBackground(context)
                    } else {
                        binding.layoutContent.setBackgroundResource(R.drawable.bg_chat_item_light)
                    }
                } else {
                    val isTablet = context.resources.configuration.screenWidthDp >= 600 || context.resources.configuration.smallestScreenWidthDp >= 600
                    val isActive = isTablet && activeChatId != null && (chat.id.equals(activeChatId, ignoreCase = true) || chat.name.equals(activeChatId, ignoreCase = true))
                    if (isActive) {
                        binding.layoutContent.background = getActiveChatBackground(context)
                    } else {
                        binding.layoutContent.setBackgroundResource(R.drawable.bg_chat_item_light)
                    }
                }

                binding.layoutContent.setOnClickListener {
                    if (isSelectionMode) {
                        toggleSelection(chat.id)
                    } else if (holder.isRevealed) {
                        animateHideDelete(holder)
                    } else {
                        onChatClick(chat)
                    }
                }

                binding.layoutContent.setOnLongClickListener {
                    if (!isSelectionMode) {
                        it.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                        enterSelectionMode(chat.id)
                    } else {
                        toggleSelection(chat.id)
                    }
                    true
                }

                binding.btnDeleteContact.setOnClickListener {
                    onDeleteClick(chat, position)
                    holder.resetReveal()
                }

                if (chat.id == "notes_chat_item" || chat.name == "Заметки") {
                    binding.viewOnlineStatus.visibility = View.GONE
                } else {
                    when (chat.onlineStatus) {
                        OnlineStatus.ONLINE -> {
                            binding.viewOnlineStatus.visibility = View.VISIBLE
                            binding.viewOnlineStatus.setBackgroundResource(R.drawable.bg_online_dot_m3)
                        }
                        OnlineStatus.BLOCKED -> {
                            binding.viewOnlineStatus.visibility = View.VISIBLE
                            val bg = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(ContextCompat.getColor(context, R.color.prime_danger))
                                setStroke((2.5f * context.resources.displayMetrics.density).toInt(), ContextCompat.getColor(context, R.color.prime_surface))
                            }
                            binding.viewOnlineStatus.background = bg
                        }
                        OnlineStatus.OFFLINE -> {
                            binding.viewOnlineStatus.visibility = View.GONE
                        }
                    }
                }

                when (chat.messageStatus) {
                    MessageStatus.SENDING -> {
                        binding.ivMessageStatus.visibility = View.VISIBLE
                        binding.ivMessageStatus.setImageResource(R.drawable.ic_clock)
                    }
                    MessageStatus.SENT -> {
                        binding.ivMessageStatus.visibility = View.VISIBLE
                        binding.ivMessageStatus.setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_done))
                    }
                    MessageStatus.READ -> {
                        binding.ivMessageStatus.visibility = View.VISIBLE
                        binding.ivMessageStatus.setImageResource(R.drawable.ic_done_all)
                    }
                    MessageStatus.ERROR -> {
                        binding.ivMessageStatus.visibility = View.VISIBLE
                        binding.ivMessageStatus.setImageResource(R.drawable.ic_error)
                    }
                    MessageStatus.NONE -> {
                        binding.ivMessageStatus.visibility = View.GONE
                    }
                }

                binding.ivMuteStatus.visibility = if (chat.isMuted) View.VISIBLE else View.GONE
                binding.ivPinStatus.visibility = if (chat.isPinned) View.VISIBLE else View.GONE

                if (chat.unreadCount > 0) {
                    binding.tvUnreadCounter.visibility = View.VISIBLE
                    binding.tvUnreadCounter.text = if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString()
                    val counterBg = (binding.tvUnreadCounter.background as? GradientDrawable) ?: GradientDrawable().apply { cornerRadius = 100f }
                    counterBg.setColor(if (chat.isMuted) ContextCompat.getColor(context, R.color.prime_text_secondary) else ContextCompat.getColor(context, R.color.prime_brand))
                    binding.tvUnreadCounter.background = counterBg
                } else {
                    binding.tvUnreadCounter.visibility = View.GONE
                }
            }
        }
    }

    override fun onViewDetachedFromWindow(holder: RecyclerView.ViewHolder) {
        super.onViewDetachedFromWindow(holder)
        if (holder is ChatViewHolder) {
            holder.stopTypingAnimation()
            AvatarFrameHelper.stopFrameRotation(holder.binding.avatarFrameChatItem)
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        if (holder is ChatViewHolder) {
            holder.stopTypingAnimation()
            AvatarFrameHelper.stopFrameRotation(holder.binding.avatarFrameChatItem)
        }
    }

    override fun getItemCount(): Int = if (chatList.isEmpty()) 0 else chatList.size + 1

    fun updateList(newList: List<ChatModel>) {
        mediaFileMetaCache.evictAll()
        val oldAdapterItems = if (chatList.isEmpty()) emptyList() else chatList + footerDummy
        val newAdapterItems = if (newList.isEmpty()) emptyList() else newList + footerDummy

        val diffCallback = ChatDiffCallback(oldAdapterItems, newAdapterItems)
        val diffResult = DiffUtil.calculateDiff(diffCallback)

        chatList = ArrayList(newList)
        diffResult.dispatchUpdatesTo(this)
    }

    fun getChatList(): List<ChatModel> = chatList

    fun setSearchActive(active: Boolean) {
        if (isSearchActive == active) return
        isSearchActive = active
        notifyItemRangeChanged(0, itemCount)
    }

    private fun animateShowDelete(holder: ChatViewHolder) {
        val density = holder.itemView.resources.displayMetrics.density
        val targetTranslationX = -90f * density

        holder.binding.layoutDelete.visibility = View.VISIBLE
        holder.binding.layoutContent.animate()
            .translationX(targetTranslationX)
            .setDuration(250)
            .setInterpolator(android.view.animation.DecelerateInterpolator())
            .withEndAction { holder.isRevealed = true }
            .start()
    }

    private fun animateHideDelete(holder: ChatViewHolder) {
        holder.binding.layoutContent.animate()
            .translationX(0f)
            .setDuration(220)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .withEndAction {
                holder.resetReveal()
            }
            .start()
    }
}
