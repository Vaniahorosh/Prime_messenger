package com.messenger.prime

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.materialswitch.MaterialSwitch
import com.messenger.prime.databinding.ActivityArchiveBinding
import org.json.JSONArray
import java.util.Locale

class ArchiveActivity : AppCompatActivity() {

    private lateinit var binding: ActivityArchiveBinding
    private lateinit var adapter: ChatListAdapter
    private var archivedChats: List<ChatModel> = emptyList()

    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (::adapter.isInitialized && adapter.isSelectionMode) {
                adapter.clearSelection()
            }
        }
    }

    private val archiveReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!isFinishing && !isDestroyed) {
                refreshArchiveList()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityArchiveBinding.inflate(layoutInflater)
        setContentView(binding.root)

        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        onBackPressedDispatcher.addCallback(this, backCallback)

        val blurTarget = (binding.root as? ViewGroup)
            ?: window.decorView.findViewById<ViewGroup>(android.R.id.content)
        if (blurTarget != null) {
            binding.blurArchiveHeader.setupBlur(
                blurTarget,
                18f,
                getDefaultBlurOverlayColor(this),
                window.decorView.background
            )
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.archiveRoot) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val density = resources.displayMetrics.density
            val lp = binding.blurArchiveHeader.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null) {
                lp.topMargin = sysBars.top + (8 * density).toInt()
                binding.blurArchiveHeader.layoutParams = lp
            }
            binding.rvArchiveItems.setPadding(
                0,
                sysBars.top + (76 * density).toInt(),
                0,
                sysBars.bottom + (20 * density).toInt()
            )
            insets
        }
        ViewCompat.requestApplyInsets(binding.archiveRoot)

        adapter = ChatListAdapter(
            chatList = emptyList(),
            onChatClick = { chat -> openArchivedChat(chat) },
            onDeleteClick = { chat, _ -> showArchivedItemMenu(chat) }
        )
        adapter.onSelectionChanged = { selectedIds ->
            updateSelectionHeader(selectedIds)
        }
        binding.rvArchiveItems.layoutManager = LinearLayoutManager(this)
        binding.rvArchiveItems.adapter = adapter
        setupTouchHelper()

        binding.btnArchiveBack.setOnClickListener {
            PrimeTransitions.finishWithSwipeBack(this)
        }

        binding.btnArchiveCustomize.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            showArchiveCustomizeDialog()
        }

        binding.btnArchiveSelectionClose.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            adapter.clearSelection()
        }

        binding.btnArchiveSelectionPin.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            togglePinForSelection()
        }

        binding.btnArchiveSelectionUnarchive.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            unarchiveSelection()
        }

        binding.btnArchiveSelectionMore.setOnClickListener { anchor ->
            anchor.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            showSelectionMoreMenu(anchor)
        }

        val filter = IntentFilter(ArchiveManager.ACTION_ARCHIVE_CHANGED)
        ContextCompat.registerReceiver(this, archiveReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        refreshArchiveList()
    }

    override fun onResume() {
        super.onResume()
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        if (::binding.isInitialized) {
            setBlurAutoUpdateSafe(binding.blurArchiveHeader, true)
        }
        refreshArchiveList()
    }

    override fun onPause() {
        if (::binding.isInitialized) {
            setBlurAutoUpdateSafe(binding.blurArchiveHeader, false)
        }
        super.onPause()
    }

    override fun onDestroy() {
        try { unregisterReceiver(archiveReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    private fun setupTouchHelper() {
        val swipeHandler = object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN,
            ItemTouchHelper.LEFT
        ) {
            override fun isLongPressDragEnabled(): Boolean = adapter.isSelectionMode

            override fun getMovementFlags(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ): Int {
                if (viewHolder.itemViewType != 0) return makeMovementFlags(0, 0)
                val pos = viewHolder.bindingAdapterPosition
                val list = adapter.getChatList()
                val swipeAction = ArchiveManager.getSwipeAction(this@ArchiveActivity)
                val swipeFlags = if (swipeAction == "none") 0 else ItemTouchHelper.LEFT
                val dragFlags = if (pos in list.indices && list[pos].isPinned) {
                    ItemTouchHelper.UP or ItemTouchHelper.DOWN
                } else {
                    0
                }
                return makeMovementFlags(dragFlags, swipeFlags)
            }

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                val fromPos = viewHolder.bindingAdapterPosition
                val toPos = target.bindingAdapterPosition
                val list = adapter.getChatList()
                if (fromPos in list.indices && toPos in list.indices) {
                    val fromItem = list[fromPos]
                    val toItem = list[toPos]
                    if (fromItem.isPinned && toItem.isPinned) {
                        adapter.swapItems(fromPos, toPos)
                        adapter.getChatList().forEachIndexed { index, chat ->
                            if (chat.isPinned) {
                                ArchiveManager.setArchivePinOrder(this@ArchiveActivity, chat.id, index)
                            }
                        }
                        return true
                    }
                }
                return false
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val pos = viewHolder.bindingAdapterPosition
                val list = adapter.getChatList()
                if (pos !in list.indices) {
                    refreshArchiveList()
                    return
                }
                val target = list[pos]
                when (ArchiveManager.getSwipeAction(this@ArchiveActivity)) {
                    "pin" -> {
                        val nextPinned = !target.isPinned
                        val keys = buildKeysForChat(target)
                        ArchiveManager.setPinnedInArchive(this@ArchiveActivity, keys, nextPinned)
                        PrimeNotification.show(
                            this@ArchiveActivity,
                            if (nextPinned) "«${target.name}» закреплён в архиве"
                            else "«${target.name}» откреплён"
                        )
                        refreshArchiveList()
                    }
                    "unarchive" -> {
                        ArchiveManager.unarchiveItems(this@ArchiveActivity, buildKeysForChat(target))
                        PrimeNotification.show(this@ArchiveActivity, "«${target.name}» возвращён из архива")
                        refreshArchiveList()
                    }
                    else -> refreshArchiveList()
                }
            }
        }
        ItemTouchHelper(swipeHandler).attachToRecyclerView(binding.rvArchiveItems)
    }

    private fun updateSelectionHeader(selectedIds: Set<String>) {
        val hasSelection = selectedIds.isNotEmpty()
        backCallback.isEnabled = hasSelection

        if (!hasSelection) {
            binding.layoutArchiveSelectionMode.visibility = View.GONE
            binding.layoutArchiveNormalHeader.visibility = View.VISIBLE
            return
        }

        val accentColor = ArchiveManager.resolveAccentColor(this)
        binding.layoutArchiveNormalHeader.visibility = View.GONE
        binding.layoutArchiveSelectionMode.visibility = View.VISIBLE
        binding.tvArchiveSelectionCount.text = selectedIds.size.toString()

        val selectedChats = archivedChats.filter { selectedIds.contains(it.id) }
        val allPinned = selectedChats.isNotEmpty() && selectedChats.all { it.isPinned }
        binding.btnArchiveSelectionPin.setImageResource(
            if (allPinned) R.drawable.ic_unpin else R.drawable.ic_pin
        )
        binding.btnArchiveSelectionPin.contentDescription =
            if (allPinned) "Открепить в архиве" else "Закрепить в архиве"
        binding.btnArchiveSelectionPin.imageTintList = ColorStateList.valueOf(accentColor)
        binding.btnArchiveSelectionUnarchive.imageTintList = ColorStateList.valueOf(accentColor)
    }

    private fun togglePinForSelection() {
        val selectedIds = adapter.selectedItems.toSet()
        if (selectedIds.isEmpty()) return
        val targets = archivedChats.filter { selectedIds.contains(it.id) }
        if (targets.isEmpty()) return

        val allPinned = targets.all { it.isPinned }
        val nextPinned = !allPinned
        val keys = targets.flatMap { buildKeysForChat(it) }
        ArchiveManager.setPinnedInArchive(this, keys, nextPinned)
        if (nextPinned) {
            targets.forEachIndexed { idx, chat ->
                if (ArchiveManager.getArchivePinOrder(this, chat.id) == Int.MAX_VALUE) {
                    ArchiveManager.setArchivePinOrder(this, chat.id, idx)
                }
            }
        }
        adapter.clearSelection()
        refreshArchiveList()
        PrimeNotification.show(
            this,
            if (nextPinned) "Закреплено в архиве: ${targets.size}" else "Откреплено: ${targets.size}"
        )
    }

    private fun unarchiveSelection() {
        val selectedIds = adapter.selectedItems.toSet()
        if (selectedIds.isEmpty()) return
        val targets = archivedChats.filter { selectedIds.contains(it.id) }
        val keys = targets.flatMap { buildKeysForChat(it) }
        ArchiveManager.unarchiveItems(this, keys)
        adapter.clearSelection()
        refreshArchiveList()
        PrimeNotification.show(this, "Возвращено из архива: ${targets.size}")
    }

    private fun showSelectionMoreMenu(anchor: View) {
        val selectedIds = adapter.selectedItems.toSet()
        val targets = archivedChats.filter { selectedIds.contains(it.id) }
        val allPinned = targets.isNotEmpty() && targets.all { it.isPinned }
        val menu = PrimePopupMenu.create(this, anchor)

        if (selectedIds.size < archivedChats.size) {
            menu.addItem("Выбрать все", R.drawable.ic_done_all) {
                archivedChats.forEach { chat ->
                    if (!adapter.selectedItems.contains(chat.id)) {
                        adapter.toggleSelection(chat.id)
                    }
                }
            }
        }
        menu.addItem(
            if (allPinned) "Открепить в архиве" else "Закрепить в архиве",
            if (allPinned) R.drawable.ic_unpin else R.drawable.ic_pin
        ) {
            togglePinForSelection()
        }
        menu.addItem("Вернуть из архива", R.drawable.ic_arrow_up) {
            unarchiveSelection()
        }
        menu.show()
    }

    private fun buildKeysForChat(chat: ChatModel): List<String> {
        val keys = mutableListOf(chat.id, chat.name)
        if (chat.id == NotesHelper.NOTES_DEVICE_ID || chat.name.equals(NotesHelper.NOTES_CANONICAL_NAME, ignoreCase = true)) {
            keys.add(NotesHelper.NOTES_DEVICE_ID)
            keys.add(NotesHelper.NOTES_CANONICAL_NAME)
        }
        if (chat.id == "ai_prime_chat" || chat.name.equals("AI Prime Chat", ignoreCase = true)) {
            keys.add("ai_prime_chat")
            keys.add("AI Prime Chat")
        }
        return keys
    }

    private fun refreshArchiveList() {
        val customTitle = ArchiveManager.getCustomTitle(this)
        val customSubtitle = ArchiveManager.getCustomSubtitle(this)
        val iconKey = ArchiveManager.getCustomIcon(this)
        val iconRes = ArchiveManager.getCustomIconDrawableRes(iconKey)
        val showHeaderIcon = ArchiveManager.isShowHeaderIcon(this)
        val accentColor = ArchiveManager.resolveAccentColor(this)
        val showCount = ArchiveManager.isShowCount(this)
        val hidePreviews = ArchiveManager.isHidePreviews(this)
        val hideAvatars = ArchiveManager.isHideAvatars(this)
        val compact = ArchiveManager.isCompactMode(this)
        val sortOrder = ArchiveManager.getSortOrder(this)
        val pinnedFirst = ArchiveManager.isPinnedFirst(this)

        val loaded = loadArchivedItems(hidePreviews, hideAvatars, sortOrder, pinnedFirst)
        archivedChats = loaded

        binding.ivArchiveHeaderIcon.visibility = if (showHeaderIcon) View.VISIBLE else View.GONE
        binding.ivArchiveHeaderIcon.setImageResource(iconRes)
        binding.ivArchiveHeaderIcon.imageTintList = ColorStateList.valueOf(accentColor)
        binding.ivArchiveEmptyIcon.setImageResource(iconRes)
        binding.ivArchiveEmptyIcon.imageTintList = ColorStateList.valueOf(accentColor)

        binding.tvArchiveTitle.text = if (showCount && loaded.isNotEmpty()) {
            "$customTitle (${loaded.size})"
        } else {
            customTitle
        }
        binding.tvArchiveSubtitle.text = when {
            customSubtitle.isNotEmpty() -> customSubtitle
            loaded.isEmpty() -> "Зажмите чат или заметки для выбора"
            hidePreviews -> "Превью сообщений скрыты"
            else -> "Зажмите для выбора и закрепления"
        }

        adapter.setCompactMode(compact)
        adapter.updateList(loaded)

        val isEmpty = loaded.isEmpty()
        binding.layoutArchiveEmpty.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.rvArchiveItems.visibility = if (isEmpty) View.GONE else View.VISIBLE
    }

    private fun loadArchivedItems(
        hidePreviews: Boolean,
        hideAvatars: Boolean,
        sortOrder: String,
        pinnedFirst: Boolean
    ): List<ChatModel> {
        val archivedIds = ArchiveManager.getArchivedIds(this)
        if (archivedIds.isEmpty()) return emptyList()

        val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = sp.getString("current_user", "") ?: ""
        val myName = sp.getString("${currentUser}_name", currentUser) ?: currentUser
        val results = ArrayList<Pair<ChatModel, Long>>()
        val now = System.currentTimeMillis()

        val json = ChatHistoryManager.getPersistedChatsJson(this)
        if (!json.isNullOrEmpty() && json != "[]") {
            try {
                val arr = JSONArray(json)
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val idStr = item.optString("id", "").trim()
                    if (idStr.isEmpty() || idStr == "ai_prime_chat" || idStr == "notes_chat_item") continue
                    val nameStr = item.optString("name", "Контакт").trim()
                    val finalName = AvatarManager.getContactDisplayName(this, idStr, idStr, nameStr)
                    if (myName.isNotEmpty() && (finalName.equals(myName, ignoreCase = true) || idStr.equals(currentUser, ignoreCase = true))) {
                        continue
                    }
                    if (!ArchiveManager.isArchived(this, idStr, finalName)) continue

                    val rawAvatar = if (item.isNull("avatarUri")) null else item.optString("avatarUri")
                    val resolvedAvatar = AvatarManager.getContactAvatarUriOrFile(this, idStr, finalName, idStr)
                    val finalAvatar = if (hideAvatars) null else {
                        if (!resolvedAvatar.isNullOrEmpty()) resolvedAvatar else rawAvatar
                    }
                    val rawLastMsg = item.optString("lastMessage", "")
                    val displayLastMsg = if (hidePreviews) "Содержимое скрыто" else rawLastMsg
                    val ts = item.optLong("timestamp", 0L)
                    val timeStr = item.optString("time", "")
                    val unread = item.optInt("unreadCount", 0)
                    val muted = ArchiveManager.isAutoMute(this) ||
                        sp.getLong("mute_until_$idStr", 0L) > now ||
                        sp.getLong("mute_until_$finalName", 0L) > now
                    val isPinned = ArchiveManager.isPinnedInArchive(this, idStr, finalName)
                    val pinOrder = if (isPinned) ArchiveManager.getArchivePinOrder(this, idStr) else Int.MAX_VALUE

                    results.add(
                        ChatModel(
                            id = idStr,
                            name = finalName,
                            lastMessage = displayLastMsg,
                            time = timeStr,
                            avatarUri = finalAvatar,
                            unreadCount = unread,
                            isPinned = isPinned,
                            pinOrder = pinOrder,
                            isMuted = muted
                        ) to ts
                    )
                }
            } catch (_: Exception) {}
        }

        if (ArchiveManager.isArchived(this, NotesHelper.NOTES_DEVICE_ID, NotesHelper.NOTES_CANONICAL_NAME)) {
            val notesHistory = ChatHistoryManager.loadMessages(this, NotesHelper.NOTES_CANONICAL_NAME)
            val lastMsg = notesHistory?.lastOrNull()
            val preview = if (hidePreviews) {
                "Заметки скрыты"
            } else {
                lastMsg?.let { NotesHelper.formatNotePreview(it) }?.takeIf { it.isNotBlank() }
                    ?: "Личные заметки и файлы"
            }
            val isPinned = ArchiveManager.isPinnedInArchive(this, NotesHelper.NOTES_DEVICE_ID, NotesHelper.NOTES_CANONICAL_NAME)
            val pinOrder = if (isPinned) ArchiveManager.getArchivePinOrder(this, NotesHelper.NOTES_DEVICE_ID) else Int.MAX_VALUE
            results.add(
                ChatModel(
                    id = NotesHelper.NOTES_DEVICE_ID,
                    name = NotesHelper.NOTES_CANONICAL_NAME,
                    lastMessage = preview,
                    time = lastMsg?.time ?: "",
                    avatarUri = if (hideAvatars) null else "android.resource://$packageName/drawable/ic_book",
                    isPinned = isPinned,
                    pinOrder = pinOrder
                ) to (lastMsg?.timestamp ?: Long.MAX_VALUE)
            )
        }

        if (ArchiveManager.isArchived(this, "ai_prime_chat", "AI Prime Chat")) {
            val isPinned = ArchiveManager.isPinnedInArchive(this, "ai_prime_chat", "AI Prime Chat")
            val pinOrder = if (isPinned) ArchiveManager.getArchivePinOrder(this, "ai_prime_chat") else Int.MAX_VALUE
            results.add(
                ChatModel(
                    id = "ai_prime_chat",
                    name = "AI Prime Chat",
                    lastMessage = if (hidePreviews) "Скрыто" else "Ваш персональный нейро-ассистент",
                    time = "онлайн",
                    avatarUri = null,
                    onlineStatus = OnlineStatus.ONLINE,
                    isPinned = isPinned,
                    pinOrder = pinOrder
                ) to Long.MAX_VALUE - 1
            )
        }

        return results.sortedWith { a, b ->
            val chatA = a.first
            val chatB = b.first
            if (pinnedFirst && chatA.isPinned != chatB.isPinned) {
                return@sortedWith if (chatA.isPinned) -1 else 1
            }
            if (pinnedFirst && chatA.isPinned) {
                val pinCmp = chatA.pinOrder.compareTo(chatB.pinOrder)
                if (pinCmp != 0) return@sortedWith pinCmp
            }
            when (sortOrder) {
                "name" -> chatA.name.lowercase(Locale.ROOT).compareTo(chatB.name.lowercase(Locale.ROOT))
                "unread" -> {
                    val unreadCmp = b.first.unreadCount.compareTo(a.first.unreadCount)
                    if (unreadCmp != 0) unreadCmp else b.second.compareTo(a.second)
                }
                else -> b.second.compareTo(a.second)
            }
        }.map { it.first }
    }

    private fun openArchivedChat(chat: ChatModel) {
        if (chat.id == "ai_prime_chat") {
            PrimeTransitions.startActivityWithTransition(this, Intent(this, AiChatActivity::class.java))
            return
        }
        val isNotes = chat.id == NotesHelper.NOTES_DEVICE_ID ||
            chat.name.equals(NotesHelper.NOTES_CANONICAL_NAME, ignoreCase = true)
        val intent = Intent(this, ChatPersonActivity::class.java).apply {
            putExtra("EXTRA_CHAT_NAME", if (isNotes) NotesHelper.NOTES_CANONICAL_NAME else chat.name)
            putExtra("EXTRA_DEVICE_ADDRESS", if (isNotes) NotesHelper.NOTES_DEVICE_ID else chat.id)
            if (isNotes) putExtra("EXTRA_IS_NOTES", true)
        }
        PrimeTransitions.startActivityWithTransition(this, intent)
    }

    private fun showArchivedItemMenu(chat: ChatModel) {
        val anchor = binding.rvArchiveItems.findViewHolderForAdapterPosition(
            archivedChats.indexOfFirst { it.id == chat.id }
        )?.itemView ?: binding.blurArchiveHeader

        val nextPinned = !chat.isPinned
        PrimePopupMenu.create(this, anchor)
            .addItem(
                if (nextPinned) "Закрепить в архиве" else "Открепить",
                if (nextPinned) R.drawable.ic_pin else R.drawable.ic_unpin
            ) {
                ArchiveManager.setPinnedInArchive(this, buildKeysForChat(chat), nextPinned)
                PrimeNotification.show(
                    this,
                    if (nextPinned) "«${chat.name}» закреплён в архиве" else "«${chat.name}» откреплён"
                )
                refreshArchiveList()
            }
            .addItem("Вернуть из архива", R.drawable.ic_arrow_up) {
                ArchiveManager.unarchiveItems(this, buildKeysForChat(chat))
                PrimeNotification.show(this, "«${chat.name}» возвращён из архива")
                refreshArchiveList()
            }
            .addItem("Открыть", R.drawable.ic_arrow_forward) {
                openArchivedChat(chat)
            }
            .show()
    }

    private fun showArchiveCustomizeDialog() {
        val density = resources.displayMetrics.density
        val pad = (12 * density).toInt()
        val scroll = ScrollView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (420 * density).toInt()
            )
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, (4 * density).toInt(), 0, (8 * density).toInt())
        }
        scroll.addView(container)

        val textPrimary = ContextCompat.getColor(this, R.color.prime_text_primary)
        val textSecondary = ContextCompat.getColor(this, R.color.prime_text_secondary)
        val surfaceBg = ContextCompat.getColor(this, R.color.prime_search_bg)
        var selectedIcon = ArchiveManager.getCustomIcon(this)
        var selectedAccent = ArchiveManager.getCustomAccent(this)
        var selectedSort = ArchiveManager.getSortOrder(this)
        var selectedSwipe = ArchiveManager.getSwipeAction(this)

        fun addSectionHeader(title: String) {
            val tv = TextView(this).apply {
                text = title
                textSize = 12f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(textSecondary)
                setPadding(0, (12 * density).toInt(), 0, (4 * density).toInt())
            }
            container.addView(tv)
        }

        val etTitle = EditText(this).apply {
            hint = "Название архива"
            setText(ArchiveManager.getCustomTitle(this@ArchiveActivity))
            setTextColor(textPrimary)
            setHintTextColor(textSecondary)
            setPadding(pad, pad, pad, pad)
        }
        container.addView(etTitle)

        val etSubtitle = EditText(this).apply {
            hint = "Подзаголовок (необязательно)"
            setText(ArchiveManager.getCustomSubtitle(this@ArchiveActivity))
            setTextColor(textPrimary)
            setHintTextColor(textSecondary)
            setPadding(pad, pad, pad, pad)
        }
        container.addView(etSubtitle)

        fun addChipSelector(
            items: List<Pair<String, String>>,
            currentKey: () -> String,
            onSelect: (String) -> Unit
        ) {
            val hsv = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                setPadding(0, (4 * density).toInt(), 0, (4 * density).toInt())
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            val views = mutableListOf<Pair<String, TextView>>()

            fun refreshChips() {
                val active = currentKey()
                val activeColor = when (selectedAccent) {
                    "indigo" -> 0xFF5C6BC0.toInt()
                    "emerald" -> 0xFF10B981.toInt()
                    "amber" -> 0xFFF59E0B.toInt()
                    "rose" -> 0xFFF43F5E.toInt()
                    "mono" -> textPrimary
                    else -> ColorAccentManager.getCurrentAccentColor(this@ArchiveActivity)
                }
                views.forEach { (key, tv) ->
                    val isSelected = key == active
                    val bg = GradientDrawable().apply {
                        cornerRadius = 16f * density
                        setColor(if (isSelected) ColorUtils.setAlphaComponent(activeColor, 38) else surfaceBg)
                        if (isSelected) {
                            setStroke((1.5f * density).toInt().coerceAtLeast(1), activeColor)
                        }
                    }
                    tv.background = bg
                    tv.setTextColor(if (isSelected) activeColor else textPrimary)
                }
            }

            items.forEach { (key, label) ->
                val chip = TextView(this).apply {
                    text = label
                    textSize = 12.5f
                    setPadding((12 * density).toInt(), (7 * density).toInt(), (12 * density).toInt(), (7 * density).toInt())
                    val lp = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    lp.marginEnd = (8 * density).toInt()
                    layoutParams = lp
                    setOnClickListener {
                        onSelect(key)
                        refreshChips()
                    }
                }
                views.add(key to chip)
                row.addView(chip)
            }
            refreshChips()
            hsv.addView(row)
            container.addView(hsv)
        }

        addSectionHeader("Иконка архива")
        addChipSelector(
            items = listOf(
                "archive" to "Архив",
                "book" to "Книга",
                "lock" to "Сейф",
                "star" to "Избранное",
                "hide" to "Скрыто"
            ),
            currentKey = { selectedIcon },
            onSelect = { selectedIcon = it }
        )

        addSectionHeader("Акцент оформления")
        addChipSelector(
            items = listOf(
                "default" to "По теме",
                "indigo" to "Индиго",
                "emerald" to "Изумруд",
                "amber" to "Янтарь",
                "rose" to "Роза",
                "mono" to "Моно"
            ),
            currentKey = { selectedAccent },
            onSelect = { selectedAccent = it }
        )

        addSectionHeader("Сортировка")
        addChipSelector(
            items = listOf(
                "recent" to "По дате",
                "name" to "По имени",
                "unread" to "Непрочитанные"
            ),
            currentKey = { selectedSort },
            onSelect = { selectedSort = it }
        )

        addSectionHeader("Свайп влево по чату")
        addChipSelector(
            items = listOf(
                "unarchive" to "Из архива",
                "pin" to "Закрепить",
                "none" to "Выкл."
            ),
            currentKey = { selectedSwipe },
            onSelect = { selectedSwipe = it }
        )

        fun addToggleRow(label: String, initial: Boolean): MaterialSwitch {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (6 * density).toInt(), 0, (6 * density).toInt())
            }
            val tv = TextView(this).apply {
                text = label
                textSize = 14f
                setTextColor(textPrimary)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val sw = MaterialSwitch(this).apply { isChecked = initial }
            row.addView(tv)
            row.addView(sw)
            row.setOnClickListener { sw.toggle() }
            container.addView(row)
            return sw
        }

        addSectionHeader("Отображение и поведение")
        val swHeaderIcon = addToggleRow("Показывать иконку в шапке", ArchiveManager.isShowHeaderIcon(this))
        val swShowCount = addToggleRow("Показывать счётчик в шапке", ArchiveManager.isShowCount(this))
        val swPinnedFirst = addToggleRow("Закреплённые всегда сверху", ArchiveManager.isPinnedFirst(this))
        val swHidePreviews = addToggleRow("Скрывать текст сообщений", ArchiveManager.isHidePreviews(this))
        val swHideAvatars = addToggleRow("Скрывать аватары", ArchiveManager.isHideAvatars(this))
        val swCompact = addToggleRow("Компактный вид списка", ArchiveManager.isCompactMode(this))
        val swKeepArchived = addToggleRow("Не возвращать при новых сообщениях", ArchiveManager.isKeepOnNewMessage(this))
        val swAutoMute = addToggleRow("Отключить звук в архиве", ArchiveManager.isAutoMute(this))

        val tvReset = TextView(this).apply {
            text = "Сбросить оформление по умолчанию"
            textSize = 13.5f
            setTextColor(ContextCompat.getColor(this@ArchiveActivity, R.color.prime_danger))
            setPadding(0, (12 * density).toInt(), 0, (4 * density).toInt())
            setOnClickListener {
                ArchiveManager.resetCustomization(this@ArchiveActivity)
                refreshArchiveList()
                PrimeNotification.show(this@ArchiveActivity, "Настройки архива сброшены")
            }
        }
        container.addView(tvReset)

        PrimeBlurDialog.show(
            activity = this,
            title = "Кастомизация архива",
            message = null,
            positiveText = "Сохранить",
            negativeText = "Отмена",
            customView = scroll,
            onPositive = {
                ArchiveManager.setCustomTitle(this, etTitle.text?.toString().orEmpty())
                ArchiveManager.setCustomSubtitle(this, etSubtitle.text?.toString().orEmpty())
                ArchiveManager.setCustomIcon(this, selectedIcon)
                ArchiveManager.setCustomAccent(this, selectedAccent)
                ArchiveManager.setSortOrder(this, selectedSort)
                ArchiveManager.setSwipeAction(this, selectedSwipe)
                ArchiveManager.setShowHeaderIcon(this, swHeaderIcon.isChecked)
                ArchiveManager.setShowCount(this, swShowCount.isChecked)
                ArchiveManager.setPinnedFirst(this, swPinnedFirst.isChecked)
                ArchiveManager.setHidePreviews(this, swHidePreviews.isChecked)
                ArchiveManager.setHideAvatars(this, swHideAvatars.isChecked)
                ArchiveManager.setCompactMode(this, swCompact.isChecked)
                ArchiveManager.setKeepOnNewMessage(this, swKeepArchived.isChecked)
                ArchiveManager.setAutoMute(this, swAutoMute.isChecked)
                refreshArchiveList()
                PrimeNotification.show(this, "Настройки архива сохранены")
            }
        )
    }

    override fun finish() {
        LavaBackgroundState.onTransitionStart()
        super.finish()
        PrimeTransitions.applyCloseTransition(this)
    }
}
