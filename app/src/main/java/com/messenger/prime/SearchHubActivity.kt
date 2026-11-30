package com.messenger.prime

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.Spannable
import android.text.SpannableString
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import eightbitlab.com.blurview.BlurView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.util.Locale

class SearchHubActivity : AppCompatActivity(), TransferListener {

    private lateinit var rvHubContent: RecyclerView
    private lateinit var etHubQuery: EditText
    private lateinit var btnHubClear: ImageButton
    private lateinit var btnHubBack: ImageButton
    private lateinit var btnHubViewMode: ImageButton
    private lateinit var btnHubMore: ImageButton
    private lateinit var blurHubHeader: BlurView
    private lateinit var searchHubRoot: View
    private lateinit var layoutEmptyState: View
    private lateinit var tvEmptyTitle: TextView
    private lateinit var tvEmptySubtitle: TextView
    private lateinit var scrollSubFilters: View
    private lateinit var llSubFilters: LinearLayout

    private lateinit var tabModeAll: TextView
    private lateinit var tabModeChats: TextView
    private lateinit var tabModeFiles: TextView

    private lateinit var adapter: HubContentAdapter

    private enum class TabMode {
        ALL, CHATS, FILES
    }

    private var currentTab = TabMode.ALL
    private var currentCategoryFilter = "ALL"
    private var isGridMode = false
    private var currentQuery = ""

    private val activeTransfersList = mutableListOf<ActiveTransfer>()

    companion object {
        @JvmStatic
        @JvmOverloads
        fun openWithPermissionCheck(
            activity: Activity,
            useBottomNavSlide: Boolean = false,
            isForward: Boolean = true,
            homeForward: Boolean = true,
            finishCurrent: Boolean = false,
            initialTab: String = "all"
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!activity.packageManager.canRequestPackageInstalls()) {
                    val density = activity.resources.displayMetrics.density
                    val isDark = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                    val container = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding((16 * density).toInt(), (8 * density).toInt(), (16 * density).toInt(), (8 * density).toInt())
                    }
                    val tvDescription = TextView(activity).apply {
                        text = "Для стабильности работы приложения, сохранения файлов и возможности автоматической установки обновлений Prime необходимо разрешить 'Установку из неизвестных источников'."
                        textSize = 14f
                        setTextColor(if (isDark) Color.parseColor("#E2E8F0") else Color.parseColor("#1E293B"))
                        setLineSpacing(0f, 1.2f)
                    }
                    container.addView(tvDescription)

                    PrimeBlurDialog.show(
                        activity = activity,
                        title = "Разрешение на поиск и загрузки",
                        customView = container,
                        positiveText = "Настройки",
                        negativeText = "Отмена",
                        iconRes = R.drawable.ic_download,
                        onPositive = {
                            try {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:${activity.packageName}")
                                )
                                activity.startActivity(intent)
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    )
                    return
                }
            }
            val intent = Intent(activity, SearchHubActivity::class.java).apply {
                putExtra("EXTRA_INITIAL_TAB", initialTab)
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            if (useBottomNavSlide) {
                PrimeTransitions.startNavTabActivity(
                    activity = activity,
                    intent = intent,
                    isForward = isForward,
                    homeForward = homeForward,
                    finishCurrent = finishCurrent
                )
            } else {
                PrimeTransitions.startActivityWithTransition(activity, intent)
            }
        }
    }

    private val accentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "com.messenger.prime.ACCENT_CHANGED") {
                applyAccentStyling()
                setupBottomNav()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_search_hub)

        searchHubRoot = findViewById(R.id.searchHubRoot)
        blurHubHeader = findViewById(R.id.blurHubHeader)
        rvHubContent = findViewById(R.id.rvHubContent)
        etHubQuery = findViewById(R.id.etHubQuery)
        btnHubClear = findViewById(R.id.btnHubClear)
        btnHubBack = findViewById(R.id.btnHubBack)
        btnHubViewMode = findViewById(R.id.btnHubViewMode)
        btnHubMore = findViewById(R.id.btnHubMore)

        tabModeAll = findViewById(R.id.tabModeAll)
        tabModeChats = findViewById(R.id.tabModeChats)
        tabModeFiles = findViewById(R.id.tabModeFiles)

        scrollSubFilters = findViewById(R.id.scrollSubFilters)
        llSubFilters = findViewById(R.id.llSubFilters)

        layoutEmptyState = findViewById(R.id.layoutEmptyState)
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle)
        tvEmptySubtitle = findViewById(R.id.tvEmptySubtitle)

        val blurTarget = window.decorView.findViewById<ViewGroup>(android.R.id.content)
            ?: (window.decorView as ViewGroup)
        blurHubHeader.setupBlur(
            rootView = blurTarget,
            blurRadius = 18f,
            tintColor = getDefaultBlurOverlayColor(this),
            frameClearDrawable = window.decorView.background
        )

        ViewCompat.setOnApplyWindowInsetsListener(searchHubRoot) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
            val isImeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            val density = resources.displayMetrics.density

            searchHubRoot.setPadding(cutout.left, 0, cutout.right, 0)

            val safeTop = maxOf(systemBars.top, cutout.top)
            val headerLp = blurHubHeader.layoutParams as? ViewGroup.MarginLayoutParams
            if (headerLp != null) {
                val targetTopMargin = safeTop + (8 * density).toInt()
                if (headerLp.topMargin != targetTopMargin) {
                    headerLp.topMargin = targetTopMargin
                    blurHubHeader.layoutParams = headerLp
                }
            }

            val navView = findViewById<View>(R.id.blurBottomNav)
            val navEnabled = PrimeBottomNavHelper.isBottomBarEnabled(this, hideOnTabletOrEmbedded = true)
            PrimeBottomNavHelper.updateForIme(navView, isImeVisible, navEnabled)

            val safeBottom = maxOf(systemBars.bottom, cutout.bottom)
            if (navView != null && navEnabled && !isImeVisible) {
                PrimeBottomNavHelper.applyBottomMargin(navView, safeBottom)
            }

            val bottomPadding = if (navEnabled && !isImeVisible) {
                safeBottom + (88 * density).toInt()
            } else {
                maxOf(safeBottom, imeInsets.bottom) + (24 * density).toInt()
            }

            val topPadding = safeTop + (136 * density).toInt()
            rvHubContent.setPadding(
                rvHubContent.paddingLeft,
                topPadding,
                rvHubContent.paddingRight,
                bottomPadding
            )

            insets
        }

        val initialTab = intent.getStringExtra("EXTRA_INITIAL_TAB")
        if (initialTab == "files") {
            currentTab = TabMode.FILES
        } else if (initialTab == "chats") {
            currentTab = TabMode.CHATS
        } else {
            currentTab = TabMode.ALL
        }

        setupBottomNav()
        setupTabs()
        setupSubFilters()
        setupAdapter()

        val backAction = {
            if (isTaskRoot) {
                val intent = Intent(this, ChatListActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                startActivity(intent)
            }
            finish()
            PrimeTransitions.applyCloseTransition(this)
        }

        btnHubBack.setOnClickListener { backAction() }
        btnHubClear.setOnClickListener { etHubQuery.setText("") }

        btnHubViewMode.setOnClickListener {
            isGridMode = !isGridMode
            updateViewModeUi()
            refreshData()
        }

        btnHubMore.setOnClickListener {
            showMoreOptionsPopupMenu(it)
        }

        etHubQuery.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentQuery = s?.toString()?.trim() ?: ""
                btnHubClear.visibility = if (currentQuery.isNotEmpty()) View.VISIBLE else View.GONE
                refreshData()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        etHubQuery.requestFocus()

        try {
            val filter = IntentFilter("com.messenger.prime.ACCENT_CHANGED")
            ContextCompat.registerReceiver(this, accentReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {}
    }

    override fun onStart() {
        super.onStart()
        TransferManager.registerListener(this)
    }

    override fun onResume() {
        super.onResume()
        setBlurAutoUpdateSafe(blurHubHeader, true)
        applyAccentStyling()
        setupBottomNav()
        refreshData()
    }

    override fun onPause() {
        setBlurAutoUpdateSafe(blurHubHeader, false)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        TransferManager.unregisterListener(this)
    }

    override fun finish() {
        super.finish()
        PrimeTransitions.applyCloseTransition(this)
    }

    override fun onTransferUpdated(transfers: List<ActiveTransfer>) {
        val currentUser = DownloadsManager.getCurrentUser(this)
        val userTransfers = transfers.filter { it.userLogin == currentUser || currentUser.isEmpty() }
        activeTransfersList.clear()
        activeTransfersList.addAll(userTransfers)
        runOnUiThread {
            val hasActive = userTransfers.isNotEmpty()
            val navView = findViewById<View>(R.id.blurBottomNav)
            val ivNavHubIcon = navView?.findViewById<ImageView>(R.id.ivNavHubIcon)
            DownloadsIconAnimator.updateAnimationState(ivNavHubIcon, hasActive)
            if (currentTab == TabMode.FILES || currentTab == TabMode.ALL) {
                refreshData()
            }
        }
    }

    private fun applyAccentStyling() {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        ColorAccentManager.tintViewTree(searchHubRoot, accentColor)
        updateTabStyling()
        updateSubFilterChipStyles()
    }

    private fun setupBottomNav() {
        val blurTarget = window.decorView.findViewById<ViewGroup>(android.R.id.content)
        PrimeBottomNavHelper.setup(
            activity = this,
            activeTab = PrimeBottomNavHelper.NavTab.HUB,
            blurTargetRoot = blurTarget,
            hideOnTabletOrEmbedded = true,
            onSameTabReselect = {
                etHubQuery.text?.clear()
                etHubQuery.requestFocus()
                val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
                @Suppress("DEPRECATION")
                imm?.showSoftInput(etHubQuery, InputMethodManager.SHOW_IMPLICIT)
            }
        )
        ViewCompat.requestApplyInsets(searchHubRoot)
    }

    private fun setupTabs() {
        val switchTab = { tab: TabMode ->
            currentTab = tab
            updateTabStyling()
            updateHeaderControlsForTab()
            refreshData()
        }

        tabModeAll.setOnClickListener { switchTab(TabMode.ALL) }
        tabModeChats.setOnClickListener { switchTab(TabMode.CHATS) }
        tabModeFiles.setOnClickListener { switchTab(TabMode.FILES) }

        updateTabStyling()
        updateHeaderControlsForTab()
    }

    private fun updateTabStyling() {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val secondaryColor = ContextCompat.getColor(this, R.color.prime_text_secondary)

        val tabs = listOf(
            tabModeAll to (currentTab == TabMode.ALL),
            tabModeChats to (currentTab == TabMode.CHATS),
            tabModeFiles to (currentTab == TabMode.FILES)
        )

        for ((tv, isSelected) in tabs) {
            if (isSelected) {
                tv.setTextColor(accentColor)
                tv.setBackgroundColor(Color.TRANSPARENT)
            } else {
                tv.setTextColor(secondaryColor)
                tv.setBackgroundColor(Color.TRANSPARENT)
            }
        }
    }

    private fun updateHeaderControlsForTab() {
        scrollSubFilters.visibility = if (currentTab == TabMode.FILES) View.VISIBLE else View.GONE
        btnHubViewMode.visibility = if (currentTab == TabMode.FILES) View.VISIBLE else View.GONE

        etHubQuery.hint = when (currentTab) {
            TabMode.ALL -> getString(R.string.hub_search_hint_all)
            TabMode.CHATS -> getString(R.string.hub_search_hint_chats)
            TabMode.FILES -> getString(R.string.hub_search_hint_files)
        }
    }

    private fun setupSubFilters() {
        llSubFilters.removeAllViews()
        val categories = listOf(
            "ALL" to "Все файлы",
            "MEDIA" to "Медиа",
            "DOCS" to "Документы",
            "MUSIC" to "Музыка",
            "UPDATES" to "Обновления"
        )

        val density = resources.displayMetrics.density
        for ((key, label) in categories) {
            val chip = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = label
                textSize = 12f
                isAllCaps = false
                cornerRadius = (16 * density).toInt()
                setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    (36 * density).toInt()
                ).apply {
                    marginEnd = (8 * density).toInt()
                }
                setOnClickListener {
                    currentCategoryFilter = key
                    updateSubFilterChipStyles()
                    refreshData()
                }
            }
            llSubFilters.addView(chip)
        }
        updateSubFilterChipStyles()
    }

    private fun updateSubFilterChipStyles() {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val unselectedStroke = ContextCompat.getColor(this, R.color.prime_divider)
        val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
        val primaryText = ContextCompat.getColor(this, R.color.prime_text_primary)

        for (i in 0 until llSubFilters.childCount) {
            val btn = llSubFilters.getChildAt(i) as? MaterialButton ?: continue
            val key = when (i) {
                0 -> "ALL"
                1 -> "MEDIA"
                2 -> "DOCS"
                3 -> "MUSIC"
                4 -> "UPDATES"
                else -> "ALL"
            }
            if (key == currentCategoryFilter) {
                btn.backgroundTintList = ColorStateList.valueOf(accentColor)
                btn.setTextColor(onAccent)
                btn.strokeWidth = 0
            } else {
                btn.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
                btn.setTextColor(primaryText)
                btn.strokeColor = ColorStateList.valueOf(unselectedStroke)
                btn.strokeWidth = (1 * resources.displayMetrics.density).toInt()
            }
        }
    }

    private fun updateViewModeUi() {
        if (isGridMode) {
            btnHubViewMode.setImageResource(R.drawable.ic_format_table)
            btnHubViewMode.contentDescription = "Показать списком"
            rvHubContent.layoutManager = GridLayoutManager(this, 2)
        } else {
            btnHubViewMode.setImageResource(R.drawable.ic_format_list_bulleted)
            btnHubViewMode.contentDescription = "Показать сеткой"
            rvHubContent.layoutManager = LinearLayoutManager(this)
        }
    }

    private fun setupAdapter() {
        updateViewModeUi()
        adapter = HubContentAdapter(
            onChatClick = { chatItem -> openChat(chatItem) },
            onFileClick = { fileItem -> openFile(fileItem) },
            onCancelTransfer = { transferId -> TransferManager.cancelTransfer(transferId) },
            isGrid = { isGridMode }
        )
        rvHubContent.adapter = adapter
    }

    private fun refreshData() {
        lifecycleScope.launch(Dispatchers.IO) {
            val items = mutableListOf<HubItem>()
            val queryLower = currentQuery.lowercase(Locale.ROOT)

            // 1. Collect Chats if All or Chats tab
            if (currentTab == TabMode.ALL || currentTab == TabMode.CHATS) {
                val json = ChatHistoryManager.getPersistedChatsJson(this@SearchHubActivity)
                try {
                    val array = JSONArray(json)
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val targetUser = obj.optString("name", "")
                        val devAddr = obj.optString("id", "")
                        val lastMsg = obj.optString("lastMessage", "")
                        val timeStr = obj.optString("time", "")

                        val effectiveUser = if (targetUser.isNotEmpty()) targetUser else devAddr
                        if (effectiveUser.isEmpty()) continue

                        val isForgotten = (targetUser.isNotEmpty() && ChatHistoryManager.isDeviceForgotten(this@SearchHubActivity, targetUser)) ||
                                          (devAddr.isNotEmpty() && ChatHistoryManager.isDeviceForgotten(this@SearchHubActivity, devAddr))
                        if (isForgotten) continue

                        val isSystemChat = effectiveUser.equals("notes_chat_item", ignoreCase = true) ||
                                           effectiveUser.equals("ai_prime_chat", ignoreCase = true) ||
                                           devAddr.equals("notes_chat_item", ignoreCase = true) ||
                                           devAddr.equals("ai_prime_chat", ignoreCase = true) ||
                                           targetUser.equals("Заметки", ignoreCase = true)
                        if (isSystemChat && currentQuery.isEmpty()) {
                            continue
                        }

                        val displayContactName = AvatarManager.getContactDisplayName(this@SearchHubActivity, effectiveUser, devAddr, effectiveUser)
                        val avatarUri = AvatarManager.getContactAvatarUriOrFile(this@SearchHubActivity, effectiveUser, displayContactName, devAddr)

                        val matchesChat = currentQuery.isEmpty() ||
                            displayContactName.lowercase(Locale.ROOT).contains(queryLower) ||
                            effectiveUser.lowercase(Locale.ROOT).contains(queryLower) ||
                            devAddr.lowercase(Locale.ROOT).contains(queryLower) ||
                            lastMsg.lowercase(Locale.ROOT).contains(queryLower)

                        if (matchesChat) {
                            items.add(
                                HubItem.ChatResult(
                                    title = displayContactName,
                                    snippet = if (lastMsg.isNotEmpty()) lastMsg else "Чат с пользователем",
                                    time = timeStr,
                                    targetUsername = effectiveUser,
                                    deviceAddress = devAddr,
                                    avatarUri = avatarUri
                                )
                            )
                        }

                        // Search messages inside history if query is not empty
                        if (currentQuery.isNotEmpty()) {
                            val history = ChatHistoryManager.loadMessages(this@SearchHubActivity, effectiveUser)
                            for (msg in history) {
                                val text = msg.text ?: ""
                                if (text.lowercase(Locale.ROOT).contains(queryLower)) {
                                    items.add(
                                        HubItem.ChatResult(
                                            title = displayContactName,
                                            snippet = text,
                                            time = msg.time ?: timeStr,
                                            targetUsername = effectiveUser,
                                            deviceAddress = devAddr,
                                            avatarUri = avatarUri,
                                            matchedMessageId = msg.messageId
                                        )
                                    )
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
            }

            // 2. Collect Files & Active Transfers if All or Files tab
            if (currentTab == TabMode.ALL || currentTab == TabMode.FILES) {
                // Add active transfers first
                for (transfer in activeTransfersList) {
                    val matchesQuery = currentQuery.isEmpty() || transfer.fileName.lowercase(Locale.ROOT).contains(queryLower)
                    if (matchesQuery) {
                        items.add(HubItem.ActiveTransferResult(transfer))
                    }
                }

                val allFiles = DownloadsManager.getDownloadsForCurrentUser(this@SearchHubActivity)
                for (fileItem in allFiles) {
                    val matchesCategory = when (currentCategoryFilter) {
                        "MEDIA" -> fileItem.mimeType.startsWith("image/") || fileItem.mimeType.startsWith("video/")
                        "DOCS" -> fileItem.mimeType.contains("pdf") || fileItem.mimeType.contains("text") || fileItem.mimeType.contains("document")
                        "MUSIC" -> fileItem.mimeType.startsWith("audio/")
                        "UPDATES" -> fileItem.fileName.endsWith(".apk") || fileItem.sourceType == DownloadSourceType.UPDATE
                        else -> true
                    }

                    val matchesQuery = currentQuery.isEmpty() ||
                        fileItem.fileName.lowercase(Locale.ROOT).contains(queryLower) ||
                        fileItem.sourceName.lowercase(Locale.ROOT).contains(queryLower)

                    if (matchesCategory && matchesQuery) {
                        items.add(HubItem.FileResult(fileItem))
                    }
                }
            }

            withContext(Dispatchers.Main) {
                if (!isFinishing && !isDestroyed) {
                    adapter.setItems(items, currentQuery)
                    val isEmpty = items.isEmpty()
                    layoutEmptyState.visibility = if (isEmpty) View.VISIBLE else View.GONE
                    rvHubContent.visibility = if (isEmpty) View.GONE else View.VISIBLE

                    if (isEmpty) {
                        tvEmptyTitle.text = when (currentTab) {
                            TabMode.CHATS -> "Чаты не найдены"
                            TabMode.FILES -> "Файлы не найдены"
                            else -> "Ничего не найдено"
                        }
                        tvEmptySubtitle.text = if (currentQuery.isNotEmpty()) "По запросу '$currentQuery' ничего не найдено" else "Здесь пока ничего нет"
                    }
                }
            }
        }
    }

    private fun openChat(item: HubItem.ChatResult) {
        val config = resources.configuration
        val isFoldableOrTablet = config.smallestScreenWidthDp >= 600
        if (isFoldableOrTablet) {
            val intent = Intent(this, ChatListActivity::class.java).apply {
                putExtra("EXTRA_CHAT_NAME", item.targetUsername)
                if (!item.deviceAddress.isNullOrEmpty()) {
                    putExtra("EXTRA_DEVICE_ADDRESS", item.deviceAddress)
                }
                if (!item.matchedMessageId.isNullOrEmpty()) {
                    putExtra("EXTRA_TARGET_MESSAGE_ID", item.matchedMessageId)
                }
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
            finish()
        } else {
            val intent = Intent(this, ChatPersonActivity::class.java).apply {
                putExtra("EXTRA_CHAT_NAME", item.targetUsername)
                if (!item.deviceAddress.isNullOrEmpty()) {
                    putExtra("EXTRA_DEVICE_ADDRESS", item.deviceAddress)
                }
                if (!item.avatarUri.isNullOrEmpty()) {
                    putExtra("EXTRA_AVATAR_URI", item.avatarUri)
                }
                if (!item.matchedMessageId.isNullOrEmpty()) {
                    putExtra("EXTRA_TARGET_MESSAGE_ID", item.matchedMessageId)
                }
            }
            PrimeTransitions.startActivityWithTransition(this, intent)
        }
    }

    private fun openFile(item: DownloadItem) {
        val file = File(item.filePath)
        if (!file.exists()) {
            PrimeNotification.show(this, "Файл не найден на устройстве")
            return
        }

        try {
            val uri = androidx.core.content.FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
            PrimeNotification.show(this, "Не удалось открыть файл: ${e.localizedMessage}")
        }
    }

    private fun showMoreOptionsPopupMenu(anchor: View) {
        val popup = androidx.appcompat.widget.PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, "Показать только файлы")
        popup.menu.add(0, 2, 1, "Очистить историю поиска")
        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                1 -> {
                    currentTab = TabMode.FILES
                    updateTabStyling()
                    updateHeaderControlsForTab()
                    refreshData()
                    true
                }
                2 -> {
                    etHubQuery.setText("")
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    sealed class HubItem {
        data class ChatResult(
            val title: String,
            val snippet: String,
            val time: String,
            val targetUsername: String,
            val deviceAddress: String?,
            val avatarUri: String?,
            val matchedMessageId: String? = null
        ) : HubItem()

        data class FileResult(
            val downloadItem: DownloadItem
        ) : HubItem()

        data class ActiveTransferResult(
            val activeTransfer: ActiveTransfer
        ) : HubItem()
    }

    private class HubContentAdapter(
        private val onChatClick: (HubItem.ChatResult) -> Unit,
        private val onFileClick: (DownloadItem) -> Unit,
        private val onCancelTransfer: (String) -> Unit,
        private val isGrid: () -> Boolean
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private var items = listOf<HubItem>()
        private var currentQuery = ""

        companion object {
            private const val TYPE_CHAT = 1
            private const val TYPE_FILE = 2
            private const val TYPE_TRANSFER = 3
        }

        fun setItems(newItems: List<HubItem>, query: String) {
            this.items = newItems
            this.currentQuery = query
            notifyDataSetChanged()
        }

        override fun getItemViewType(position: Int): Int {
            return when (items[position]) {
                is HubItem.ChatResult -> TYPE_CHAT
                is HubItem.FileResult -> TYPE_FILE
                is HubItem.ActiveTransferResult -> TYPE_TRANSFER
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return when (viewType) {
                TYPE_CHAT -> {
                    val view = inflater.inflate(R.layout.item_global_search_result, parent, false)
                    ChatViewHolder(view)
                }
                TYPE_TRANSFER -> {
                    val view = inflater.inflate(R.layout.item_download_file, parent, false)
                    TransferViewHolder(view)
                }
                else -> {
                    val layoutRes = if (isGrid()) R.layout.item_download_file_grid else R.layout.item_download_file
                    val view = inflater.inflate(layoutRes, parent, false)
                    FileViewHolder(view)
                }
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val item = items[position]) {
                is HubItem.ChatResult -> (holder as ChatViewHolder).bind(item, currentQuery, onChatClick)
                is HubItem.FileResult -> (holder as FileViewHolder).bind(item.downloadItem, onFileClick)
                is HubItem.ActiveTransferResult -> (holder as TransferViewHolder).bind(item.activeTransfer, onCancelTransfer)
            }
        }

        override fun getItemCount(): Int = items.size

        class ChatViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val ivAvatar: ImageView = itemView.findViewById(R.id.ivResultAvatar)
            private val tvTitle: TextView = itemView.findViewById(R.id.tvResultTitle)
            private val tvTime: TextView = itemView.findViewById(R.id.tvResultTime)
            private val tvSnippet: TextView = itemView.findViewById(R.id.tvResultSnippet)

            fun bind(item: HubItem.ChatResult, query: String, onClick: (HubItem.ChatResult) -> Unit) {
                val context = itemView.context
                val isDesktop = AvatarManager.isDesktopContact(context, item.targetUsername, item.deviceAddress)
                val cleanTitle = item.title.replace("💻", "").trim()
                val accentColor = ColorAccentManager.getCurrentAccentColor(context)

                tvTitle.text = AvatarManager.formatNameWithDesktopIcon(context, cleanTitle, isDesktop, accentColor)
                tvTime.text = item.time

                if (query.isNotEmpty() && item.snippet.contains(query, ignoreCase = true)) {
                    val spannable = SpannableString(item.snippet)
                    val startIdx = item.snippet.lowercase(Locale.ROOT).indexOf(query.lowercase(Locale.ROOT))
                    if (startIdx >= 0) {
                        val endIdx = startIdx + query.length
                        spannable.setSpan(
                            ForegroundColorSpan(accentColor),
                            startIdx,
                            endIdx,
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                    }
                    tvSnippet.text = spannable
                } else {
                    tvSnippet.text = item.snippet
                }

                val avatarToLoad = item.avatarUri ?: AvatarManager.getContactAvatarUriOrFile(context, item.targetUsername, item.title, item.deviceAddress)
                if (!avatarToLoad.isNullOrEmpty()) {
                    loadAvatarIntoView(context, avatarToLoad, ivAvatar, item.title)
                } else {
                    ivAvatar.setImageResource(R.drawable.ic_person)
                }

                itemView.setOnClickListener { onClick(item) }
            }
        }

        class FileViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val tvFileName: TextView? = itemView.findViewById(R.id.tvFileName)
            private val tvFileMeta: TextView? = itemView.findViewById(R.id.tvFileMeta)
            private val tvSourceBadge: TextView? = itemView.findViewById(R.id.tvSourceBadge)
            private val ivFileIcon: ImageView? = itemView.findViewById(R.id.ivFileIcon)

            fun bind(item: DownloadItem, onClick: (DownloadItem) -> Unit) {
                tvFileName?.text = item.fileName
                tvFileMeta?.text = "${DownloadsManager.formatFileSize(item.fileSize)} • ${DownloadsManager.formatDate(item.timestamp)}"
                tvSourceBadge?.text = item.sourceName
                ivFileIcon?.setImageResource(R.drawable.ic_download)
                itemView.setOnClickListener { onClick(item) }
            }
        }

        class TransferViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val tvFileName: TextView? = itemView.findViewById(R.id.tvFileName)
            private val tvFileMeta: TextView? = itemView.findViewById(R.id.tvFileMeta)
            private val tvSourceBadge: TextView? = itemView.findViewById(R.id.tvSourceBadge)
            private val ivFileIcon: ImageView? = itemView.findViewById(R.id.ivFileIcon)

            fun bind(item: ActiveTransfer, onCancel: (String) -> Unit) {
                tvFileName?.text = item.fileName
                tvFileMeta?.text = "Загрузка... ${item.progress}% • ${DownloadsManager.formatFileSize(item.fileSize)}"
                tvSourceBadge?.text = item.sourceName
                ivFileIcon?.setImageResource(R.drawable.ic_download)
                itemView.setOnClickListener {
                    onCancel(item.id)
                }
            }
        }
    }
}
