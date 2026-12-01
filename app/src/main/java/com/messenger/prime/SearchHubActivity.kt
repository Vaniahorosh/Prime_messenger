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
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.core.view.isVisible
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

    private enum class FileSort {
        DATE_DESC, SIZE_DESC, NAME_ASC
    }

    private var currentTab = TabMode.ALL
    private var currentCategoryFilter = "ALL"
    private var isGridMode = false
    private var currentQuery = ""
    private var currentFileSort = FileSort.DATE_DESC

    private var lastSafeTop = 0
    private var lastSafeBottom = 0
    private var isImeVisible = false
    private var imeHeight = 0

    private val activeTransfersList = mutableListOf<ActiveTransfer>()

    private fun getRecentSearches(): List<String> {
        val prefs = getSharedPreferences("PrimeSearchHub", MODE_PRIVATE)
        val json = prefs.getString("recent_queries_json", "[]")
        return try {
            val array = JSONArray(json)
            val list = mutableListOf<String>()
            for (i in 0 until array.length()) {
                list.add(array.getString(i))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveRecentSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        val list = getRecentSearches().toMutableList()
        list.remove(q)
        list.add(0, q)
        if (list.size > 15) {
            list.removeAt(list.size - 1)
        }
        val array = JSONArray()
        for (item in list) {
            array.put(item)
        }
        val prefs = getSharedPreferences("PrimeSearchHub", MODE_PRIVATE)
        prefs.edit().putString("recent_queries_json", array.toString()).apply()
    }

    private fun clearRecentSearches() {
        val prefs = getSharedPreferences("PrimeSearchHub", MODE_PRIVATE)
        prefs.edit().remove("recent_queries_json").apply()
        refreshData()
    }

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
                        text = activity.getString(R.string.hub_apk_perm_dialog_desc)
                        textSize = 14f
                        setTextColor(if (isDark) android.graphics.Color.parseColor("#E2E8F0") else android.graphics.Color.parseColor("#1E293B"))
                        setLineSpacing(0f, 1.2f)
                    }
                    container.addView(tvDescription)

                    PrimeBlurDialog.show(
                        activity = activity,
                        title = activity.getString(R.string.hub_apk_perm_dialog_title),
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

        blurHubHeader.setupBlur(
            rootView = blurTarget,
            blurRadius = 18f,
            tintColor = getDefaultBlurOverlayColor(this),
            frameClearDrawable = window.decorView.background
        )

        blurHubHeader.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updateRecyclerViewPadding()
        }

        ViewCompat.setWindowInsetsAnimationCallback(
            searchHubRoot,
            object : androidx.core.view.WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_STOP) {
                override fun onProgress(
                    insets: WindowInsetsCompat,
                    runningAnimations: MutableList<androidx.core.view.WindowInsetsAnimationCompat>
                ): WindowInsetsCompat {
                    val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
                    imeHeight = imeInsets.bottom
                    updateRecyclerViewPadding()
                    return insets
                }
            }
        )

        ViewCompat.setOnApplyWindowInsetsListener(searchHubRoot) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
            isImeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            
            imeHeight = if (isImeVisible) imeInsets.bottom else 0
            
            val density = resources.displayMetrics.density

            searchHubRoot.setPadding(cutout.left, 0, cutout.right, 0)

            lastSafeTop = maxOf(systemBars.top, cutout.top)
            lastSafeBottom = maxOf(systemBars.bottom, cutout.bottom)

            val headerLp = blurHubHeader.layoutParams as? ViewGroup.MarginLayoutParams
            if (headerLp != null) {
                val targetTopMargin = lastSafeTop + (8 * density).toInt()
                if (headerLp.topMargin != targetTopMargin) {
                    headerLp.topMargin = targetTopMargin
                    blurHubHeader.layoutParams = headerLp
                }
            }

            val navView = findViewById<View>(R.id.blurBottomNav)
            val navEnabled = PrimeBottomNavHelper.isBottomBarEnabled(this, hideOnTabletOrEmbedded = true)
            PrimeBottomNavHelper.updateForIme(navView, isImeVisible, navEnabled)

            if (navView != null && navEnabled && !isImeVisible) {
                PrimeBottomNavHelper.applyBottomMargin(navView, lastSafeBottom)
            }

            updateRecyclerViewPadding()

            insets
        }

        val initialTab = intent.getStringExtra("EXTRA_INITIAL_TAB")
        when (initialTab) {
            "files" -> currentTab = TabMode.FILES
            "chats" -> currentTab = TabMode.CHATS
            else -> currentTab = TabMode.ALL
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

        btnHubBack.setOnClickListener { 
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            backAction() 
        }
        btnHubClear.setOnClickListener { 
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            etHubQuery.setText("") 
        }

        btnHubViewMode.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            isGridMode = !isGridMode
            updateViewModeUi()
            refreshData()
        }

        btnHubMore.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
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

    private fun updateRecyclerViewPadding() {
        val density = resources.displayMetrics.density
        val navEnabled = PrimeBottomNavHelper.isBottomBarEnabled(this, hideOnTabletOrEmbedded = true)
        
        val baseBottomPadding = if (navEnabled) {
            lastSafeBottom + (88 * density).toInt()
        } else {
            lastSafeBottom + (24 * density).toInt()
        }
        val keyboardBottomPadding = imeHeight + (24 * density).toInt()
        val bottomPadding = maxOf(baseBottomPadding, keyboardBottomPadding)

        val headerHeight = blurHubHeader.height
        val topPadding = if (headerHeight > 0) {
            headerHeight + lastSafeTop + (16 * density).toInt()
        } else {
            val chipsHeight = if (currentTab == TabMode.FILES) (48 * density).toInt() else 0
            lastSafeTop + (120 * density).toInt() + chipsHeight
        }
        
        rvHubContent.setPadding(
            rvHubContent.paddingLeft,
            topPadding,
            rvHubContent.paddingRight,
            bottomPadding
        )
    }

    private fun setupTabs() {
        val switchTab = { tab: TabMode, view: View ->
            if (currentTab != tab) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                val blurHeader = findViewById<ViewGroup>(R.id.blurHubHeader)
                
                val transition = androidx.transition.AutoTransition()
                transition.duration = 200
                
                androidx.transition.TransitionManager.beginDelayedTransition(blurHeader, transition)
                
                currentTab = tab
                updateTabStyling()
                updateHeaderControlsForTab()
                updateRecyclerViewPadding()
                refreshData()
            }
        }

        tabModeAll.setOnClickListener { switchTab(TabMode.ALL, it) }
        tabModeChats.setOnClickListener { switchTab(TabMode.CHATS, it) }
        tabModeFiles.setOnClickListener { switchTab(TabMode.FILES, it) }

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
                    if (currentCategoryFilter != key) {
                        it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        val transition = androidx.transition.AutoTransition()
                        transition.duration = 150
                        androidx.transition.TransitionManager.beginDelayedTransition(llSubFilters, transition)
                        currentCategoryFilter = key
                        updateSubFilterChipStyles()
                        refreshData()
                    }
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
            val gridLayoutManager = GridLayoutManager(this, 2)
            gridLayoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int): Int {
                    val viewType = rvHubContent.adapter?.getItemViewType(position) ?: return 2
                    return if (viewType == 8) 1 else 2 // 8 is TYPE_FILE_GRID
                }
            }
            rvHubContent.layoutManager = gridLayoutManager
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
            val queryWords = queryLower.split(Regex("\\s+")).filter { it.isNotEmpty() }

            fun matchesQuery(text: String): Boolean {
                if (queryLower.isEmpty()) return true
                val t = text.lowercase(Locale.ROOT)
                return t.contains(queryLower) || queryWords.all { t.contains(it) }
            }

            if (currentQuery.isEmpty()) {
                if (currentTab == TabMode.ALL || currentTab == TabMode.CHATS) {
                    val recents = getRecentSearches()
                    if (recents.isNotEmpty()) {
                        items.add(HubItem.SectionHeader(getString(R.string.hub_section_recent)))
                        items.add(HubItem.RecentSearches(
                            queries = recents,
                            onQueryClick = { q -> etHubQuery.setText(q); etHubQuery.setSelection(q.length) },
                            onClearClick = { clearRecentSearches() }
                        ))
                    }
                }
                
                if (currentTab == TabMode.ALL || currentTab == TabMode.FILES) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls() && currentTab == TabMode.FILES) {
                        items.add(HubItem.PermissionBanner {
                            try {
                                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
                                startActivity(intent)
                            } catch (_: Exception) {}
                        })
                    }
                    val allFiles = DownloadsManager.getDownloadsForCurrentUser(this@SearchHubActivity)
                    if (allFiles.isNotEmpty() && currentTab == TabMode.FILES) {
                        val totalSize = allFiles.sumOf { it.fileSize }
                        items.add(HubItem.StorageSummary(totalSize, allFiles.size) {
                            // "Очистить загрузки" -> clear downloads
                            PrimeBlurDialog.show(
                                activity = this@SearchHubActivity,
                                title = "Очистить список загрузок?",
                                positiveText = "Очистить",
                                negativeText = "Отмена",
                                isPositiveDanger = true,
                                iconRes = R.drawable.ic_trash,
                                onPositive = {
                                    val context = this@SearchHubActivity
                                    val toDelete = DownloadsManager.getDownloadsForCurrentUser(context)
                                    for (dl in toDelete) {
                                        DownloadsManager.deleteDownload(context, dl)
                                    }
                                    refreshData()
                                }
                            )
                        })
                    }
                }
            }

            val chatResults = mutableListOf<HubItem.ChatResult>()
            val fileResults = mutableListOf<HubItem.FileResult>()
            val activeTransferResults = mutableListOf<HubItem.ActiveTransferResult>()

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

                        val effectiveUser = targetUser.ifEmpty { devAddr }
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
                            matchesQuery(displayContactName) ||
                            matchesQuery(effectiveUser) ||
                            matchesQuery(devAddr) ||
                            matchesQuery(lastMsg)

                        if (matchesChat) {
                            chatResults.add(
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
                                if (matchesQuery(text)) {
                                    chatResults.add(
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
                    val matchesTransfer = currentQuery.isEmpty() || matchesQuery(transfer.fileName)
                    if (matchesTransfer) {
                        activeTransferResults.add(HubItem.ActiveTransferResult(transfer))
                    }
                }

                val allFiles = DownloadsManager.getDownloadsForCurrentUser(this@SearchHubActivity)
                
                val sortedFiles = when (currentFileSort) {
                    FileSort.DATE_DESC -> allFiles.sortedByDescending { it.timestamp }
                    FileSort.SIZE_DESC -> allFiles.sortedByDescending { it.fileSize }
                    FileSort.NAME_ASC -> allFiles.sortedBy { it.fileName.lowercase(Locale.ROOT) }
                }

                for (fileItem in sortedFiles) {
                    val matchesCategory = when (currentCategoryFilter) {
                        "MEDIA" -> fileItem.mimeType.startsWith("image/") || fileItem.mimeType.startsWith("video/")
                        "DOCS" -> fileItem.mimeType.contains("pdf") || fileItem.mimeType.contains("text") || fileItem.mimeType.contains("document")
                        "MUSIC" -> fileItem.mimeType.startsWith("audio/")
                        "UPDATES" -> fileItem.fileName.endsWith(".apk") || fileItem.sourceType == DownloadSourceType.UPDATE
                        else -> true
                    }

                    val matchesFile = currentQuery.isEmpty() ||
                        matchesQuery(fileItem.fileName) ||
                        matchesQuery(fileItem.sourceName)

                    if (matchesCategory && matchesFile) {
                        fileResults.add(HubItem.FileResult(fileItem))
                    }
                }
            }

            // Group into items
            if (chatResults.isNotEmpty() || (currentTab == TabMode.CHATS && currentQuery.isEmpty())) {
                if (currentQuery.isNotEmpty() || currentTab == TabMode.ALL) {
                    items.add(HubItem.SectionHeader(getString(R.string.hub_section_chats)))
                }
                items.addAll(chatResults)
            }

            if (activeTransferResults.isNotEmpty()) {
                items.add(HubItem.SectionHeader(getString(R.string.hub_section_transfers)))
                items.addAll(activeTransferResults)
            }

            if (fileResults.isNotEmpty() || (currentTab == TabMode.FILES && currentQuery.isEmpty())) {
                if (currentQuery.isNotEmpty() || currentTab == TabMode.ALL) {
                    items.add(HubItem.SectionHeader(getString(R.string.hub_section_files)))
                }
                items.addAll(fileResults)
            }

            withContext(Dispatchers.Main) {
                if (!isFinishing && !isDestroyed) {
                    adapter.setItems(items, currentQuery)
                    // If items only contain SectionHeaders/Summaries/Permission but no real items, it's not "empty" visually, but practically for search.
                    val hasResults = items.any { it is HubItem.ChatResult || it is HubItem.FileResult || it is HubItem.ActiveTransferResult }
                    
                    val isEmpty = !hasResults && currentQuery.isNotEmpty()
                    val isGlobalEmpty = !hasResults && items.isEmpty()
                    
                    val showEmpty = isEmpty || isGlobalEmpty
                    
                    if (layoutEmptyState.visibility == View.VISIBLE && !showEmpty) {
                        layoutEmptyState.animate().alpha(0f).setDuration(150).withEndAction { layoutEmptyState.visibility = View.GONE }.start()
                        rvHubContent.alpha = 0f
                        rvHubContent.visibility = View.VISIBLE
                        rvHubContent.animate().alpha(1f).setDuration(250).start()
                    } else if (layoutEmptyState.visibility != View.VISIBLE && showEmpty) {
                        layoutEmptyState.alpha = 0f
                        layoutEmptyState.visibility = View.VISIBLE
                        layoutEmptyState.animate().alpha(1f).setDuration(250).start()
                        rvHubContent.animate().alpha(0f).setDuration(150).withEndAction { rvHubContent.visibility = View.GONE }.start()
                    } else if (rvHubContent.visibility != View.VISIBLE && !showEmpty) {
                        rvHubContent.alpha = 1f
                        rvHubContent.visibility = View.VISIBLE
                    }

                    if (showEmpty) {
                        tvEmptyTitle.text = when (currentTab) {
                            TabMode.CHATS -> if (currentQuery.isEmpty()) getString(R.string.hub_empty_chats_title) else getString(R.string.hub_empty_search_title)
                            TabMode.FILES -> if (currentQuery.isEmpty()) getString(R.string.hub_empty_files_title) else getString(R.string.hub_empty_search_title)
                            else -> getString(R.string.hub_empty_search_title)
                        }
                        tvEmptySubtitle.text = if (currentQuery.isNotEmpty()) getString(R.string.hub_empty_search_query_sub, currentQuery) else when (currentTab) {
                            TabMode.CHATS -> getString(R.string.hub_empty_chats_sub)
                            TabMode.FILES -> getString(R.string.hub_empty_files_sub)
                            else -> getString(R.string.hub_empty_search_sub)
                        }
                    }
                }
            }
        }
    }

    private fun openChat(item: HubItem.ChatResult) {
        if (currentQuery.isNotEmpty()) {
            saveRecentSearch(currentQuery)
        }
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
        if (currentQuery.isNotEmpty()) {
            saveRecentSearch(currentQuery)
        }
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
        val popup = PrimePopupMenu.create(this, anchor)
        
        if (getRecentSearches().isNotEmpty()) {
            popup.addItem(
                title = getString(R.string.hub_menu_clear_history),
                iconResId = R.drawable.ic_clock,
                onClick = {
                    etHubQuery.text?.clear()
                    clearRecentSearches()
                }
            )
        }

        val hasFiles = DownloadsManager.getDownloadsForCurrentUser(this).isNotEmpty()
        if (hasFiles && (currentTab == TabMode.FILES || currentTab == TabMode.ALL)) {
            val sortTitle = when(currentFileSort) {
                FileSort.DATE_DESC -> "Сортировка: Новые"
                FileSort.SIZE_DESC -> "Сортировка: Большие"
                FileSort.NAME_ASC -> "Сортировка: А-Я"
            }
            
            popup.addItem(
                title = sortTitle,
                iconResId = R.drawable.ic_sort,
                onClick = {
                    currentFileSort = when(currentFileSort) {
                        FileSort.DATE_DESC -> FileSort.SIZE_DESC
                        FileSort.SIZE_DESC -> FileSort.NAME_ASC
                        FileSort.NAME_ASC -> FileSort.DATE_DESC
                    }
                    refreshData()
                }
            )

            popup.addItem(
                title = getString(R.string.hub_menu_clear_downloads),
                iconResId = R.drawable.ic_trash,
                onClick = {
                    PrimeBlurDialog.show(
                        activity = this@SearchHubActivity,
                        title = "Очистить список загрузок?",
                        positiveText = "Очистить",
                        negativeText = "Отмена",
                        isPositiveDanger = true,
                        iconRes = R.drawable.ic_trash,
                        onPositive = {
                            val context = this@SearchHubActivity
                            val toDelete = DownloadsManager.getDownloadsForCurrentUser(context)
                            for (dl in toDelete) {
                                DownloadsManager.deleteDownload(context, dl)
                            }
                            refreshData()
                        }
                    )
                }
            )
        }

        popup.show()
    }

    sealed class HubItem {
        data class SectionHeader(val title: String, val actionText: String? = null, val onActionClick: (() -> Unit)? = null) : HubItem()
        data class StorageSummary(val totalSize: Long, val fileCount: Int, val onClearClick: () -> Unit) : HubItem()
        data class RecentSearches(val queries: List<String>, val onQueryClick: (String) -> Unit, val onClearClick: () -> Unit) : HubItem()
        data class PermissionBanner(val onActionClick: () -> Unit) : HubItem()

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
            private const val TYPE_HEADER = 4
            private const val TYPE_STORAGE = 5
            private const val TYPE_RECENT = 6
            private const val TYPE_PERMISSION = 7
            private const val TYPE_FILE_GRID = 8
        }

        fun setItems(newItems: List<HubItem>, query: String) {
            val oldItems = this.items
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
                val diffCallback = object : androidx.recyclerview.widget.DiffUtil.Callback() {
                    override fun getOldListSize() = oldItems.size
                    override fun getNewListSize() = newItems.size

                    override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                        val oldItem = oldItems[oldItemPosition]
                        val newItem = newItems[newItemPosition]
                        if (oldItem::class != newItem::class) return false
            return when {
                oldItem is HubItem.ChatResult && newItem is HubItem.ChatResult -> 
                    oldItem.targetUsername == newItem.targetUsername && oldItem.deviceAddress == newItem.deviceAddress
                oldItem is HubItem.FileResult && newItem is HubItem.FileResult -> 
                    oldItem.downloadItem.id == newItem.downloadItem.id
                oldItem is HubItem.ActiveTransferResult && newItem is HubItem.ActiveTransferResult -> 
                    oldItem.activeTransfer.id == newItem.activeTransfer.id
                oldItem is HubItem.SectionHeader && newItem is HubItem.SectionHeader -> 
                    oldItem.title == newItem.title
                oldItem is HubItem.RecentSearches && newItem is HubItem.RecentSearches -> true
                oldItem is HubItem.StorageSummary && newItem is HubItem.StorageSummary -> true
                oldItem is HubItem.PermissionBanner && newItem is HubItem.PermissionBanner -> true
                else -> false
            }
                    }

                    override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                        val oldItem = oldItems[oldItemPosition]
                        val newItem = newItems[newItemPosition]
                        return oldItem == newItem
                    }
                }
                val diffResult = androidx.recyclerview.widget.DiffUtil.calculateDiff(diffCallback)
                
                withContext(Dispatchers.Main) {
                    this@HubContentAdapter.items = newItems
                    this@HubContentAdapter.currentQuery = query
                    diffResult.dispatchUpdatesTo(this@HubContentAdapter)
                }
            }
        }

        override fun getItemViewType(position: Int): Int {
            return when (items[position]) {
                is HubItem.ChatResult -> TYPE_CHAT
                is HubItem.FileResult -> if (isGrid()) TYPE_FILE_GRID else TYPE_FILE
                is HubItem.ActiveTransferResult -> TYPE_TRANSFER
                is HubItem.SectionHeader -> TYPE_HEADER
                is HubItem.StorageSummary -> TYPE_STORAGE
                is HubItem.RecentSearches -> TYPE_RECENT
                is HubItem.PermissionBanner -> TYPE_PERMISSION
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
                TYPE_HEADER -> {
                    val view = inflater.inflate(R.layout.item_hub_section_header, parent, false)
                    HeaderViewHolder(view)
                }
                TYPE_STORAGE -> {
                    val view = inflater.inflate(R.layout.item_hub_storage_summary, parent, false)
                    StorageViewHolder(view)
                }
                TYPE_RECENT -> {
                    val view = inflater.inflate(R.layout.item_hub_recent_searches, parent, false)
                    RecentViewHolder(view)
                }
                TYPE_PERMISSION -> {
                    val view = inflater.inflate(R.layout.item_hub_permission_banner, parent, false)
                    PermissionViewHolder(view)
                }
                TYPE_FILE_GRID -> {
                    val view = inflater.inflate(R.layout.item_download_file_grid, parent, false)
                    FileViewHolder(view)
                }
                else -> {
                    val view = inflater.inflate(R.layout.item_download_file, parent, false)
                    FileViewHolder(view)
                }
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val item = items[position]) {
                is HubItem.ChatResult -> (holder as ChatViewHolder).bind(item, currentQuery, onChatClick)
                is HubItem.FileResult -> (holder as FileViewHolder).bind(item.downloadItem, onFileClick)
                is HubItem.ActiveTransferResult -> (holder as TransferViewHolder).bind(item.activeTransfer, onCancelTransfer)
                is HubItem.SectionHeader -> (holder as HeaderViewHolder).bind(item)
                is HubItem.StorageSummary -> (holder as StorageViewHolder).bind(item)
                is HubItem.RecentSearches -> (holder as RecentViewHolder).bind(item)
                is HubItem.PermissionBanner -> (holder as PermissionViewHolder).bind(item)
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

                if (query.isNotEmpty()) {
                    val spannable = SpannableString(item.snippet)
                    val queryWords = query.lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotEmpty() }
                    val snippetLower = item.snippet.lowercase(Locale.ROOT)
                    
                    for (word in queryWords) {
                        var startIdx = snippetLower.indexOf(word)
                        while (startIdx >= 0) {
                            val endIdx = startIdx + word.length
                            spannable.setSpan(
                                ForegroundColorSpan(accentColor),
                                startIdx,
                                endIdx,
                                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            startIdx = snippetLower.indexOf(word, endIdx)
                        }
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

                itemView.setOnClickListener { 
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick(item) 
                }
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
                itemView.setOnClickListener { 
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick(item) 
                }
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
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onCancel(item.id)
                }
            }
        }

        class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val tvTitle: TextView = itemView.findViewById(R.id.tvSectionTitle)
            private val tvAction: TextView = itemView.findViewById(R.id.tvSectionAction)

            fun bind(item: HubItem.SectionHeader) {
                tvTitle.text = item.title
                if (item.actionText != null) {
                    tvAction.visibility = View.VISIBLE
                    tvAction.text = item.actionText
                    tvAction.setOnClickListener { 
                        it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        item.onActionClick?.invoke() 
                    }
                } else {
                    tvAction.visibility = View.GONE
                    tvAction.setOnClickListener(null)
                }
            }
        }

        class StorageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val tvDetails: TextView = itemView.findViewById(R.id.tvStorageDetails)
            private val pbBar: android.widget.ProgressBar = itemView.findViewById(R.id.pbStorageBar)
            private val btnClear: TextView = itemView.findViewById(R.id.btnClearDownloads)

            fun bind(item: HubItem.StorageSummary) {
                val context = itemView.context
                tvDetails.text = context.getString(R.string.hub_storage_summary_format, DownloadsManager.formatFileSize(item.totalSize), item.fileCount)
                
                // Assume 10GB is max for progress bar for visual purposes, or calculate based on free space
                val stat = android.os.StatFs(android.os.Environment.getDataDirectory().path)
                val totalSpace = stat.totalBytes
                val progress = if (totalSpace > 0) ((item.totalSize.toDouble() / totalSpace) * 100).toInt() else 0
                pbBar.progress = progress.coerceAtLeast(1).coerceAtMost(100)

                btnClear.setOnClickListener { 
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    item.onClearClick() 
                }
            }
        }

        class RecentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val llQueries: LinearLayout = itemView.findViewById(R.id.llRecentQueries)

            fun bind(item: HubItem.RecentSearches) {
                llQueries.removeAllViews()
                val context = itemView.context
                val density = context.resources.displayMetrics.density

                for (query in item.queries) {
                    val chip = com.google.android.material.button.MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                        text = query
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
                            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            item.onQueryClick(query) 
                        }
                        
                        val accentColor = ColorAccentManager.getCurrentAccentColor(context)
                        setTextColor(accentColor)
                        strokeColor = ColorStateList.valueOf(accentColor)
                    }
                    llQueries.addView(chip)
                }

                // Add clear button at the end
                val clearBtn = com.google.android.material.button.MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = context.getString(R.string.hub_action_clear)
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
                        it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        item.onClearClick() 
                    }
                    
                    setTextColor(ContextCompat.getColor(context, R.color.prime_danger))
                    strokeColor = ColorStateList.valueOf(Color.TRANSPARENT)
                    backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
                    strokeWidth = 0
                }
                llQueries.addView(clearBtn)
            }
        }

        class PermissionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val btnGrant: com.google.android.material.button.MaterialButton = itemView.findViewById(R.id.btnGrantApkPerm)
            
            fun bind(item: HubItem.PermissionBanner) {
                btnGrant.setOnClickListener { 
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    item.onActionClick() 
                }
                
                val context = itemView.context
                val accentColor = ColorAccentManager.getCurrentAccentColor(context)
                val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
                btnGrant.backgroundTintList = ColorStateList.valueOf(accentColor)
                btnGrant.setTextColor(onAccent)
            }
        }
    }
}
