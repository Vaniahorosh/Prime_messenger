package com.messenger.prime

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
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
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.google.android.material.button.MaterialButton
import com.messenger.prime.browser.AppBrowserManager
import eightbitlab.com.blurview.BlurView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.util.Locale

class SearchHubActivity : AppCompatActivity(), TransferListener, UpdateChecker.UpdateStateListener {

    private lateinit var rvHubContent: RecyclerView
    private lateinit var etHubQuery: EditText
    private lateinit var btnHubClear: ImageButton
    private lateinit var btnHubBack: ImageButton
    private lateinit var btnHubViewMode: ImageButton
    private lateinit var btnHubMore: ImageButton
    private lateinit var blurHubHeader: BlurView
    private lateinit var vTopFog: View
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

    private var initialTheme: String = "system"
    private var initialAccentColor: Int = 0
    private var refreshJob: Job? = null

    @Volatile
    private var activeTransfersSnapshot: List<ActiveTransfer> = emptyList()

    @Volatile
    private var updateSessionSnapshot: UpdateChecker.UpdateSessionState = UpdateChecker.getSessionState()

    private var isActivityResumed = false

    private val totalDataSpaceBytes: Long by lazy {
        try {
            StatFs(Environment.getDataDirectory().path).totalBytes
        } catch (_: Exception) {
            0L
        }
    }

    private fun hubPrefs() = getSharedPreferences("PrimeSearchHub", MODE_PRIVATE)

    private fun getRecentSearches(): List<String> {
        val json = hubPrefs().getString("recent_queries_json", "[]")
        return try {
            val array = JSONArray(json)
            val list = mutableListOf<String>()
            for (i in 0 until array.length()) {
                val value = array.optString(i).trim()
                if (value.isNotEmpty()) list.add(value)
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
            list.subList(15, list.size).clear()
        }
        val array = JSONArray()
        for (item in list) {
            array.put(item)
        }
        hubPrefs().edit().putString("recent_queries_json", array.toString()).apply()
    }

    private fun clearRecentSearches() {
        hubPrefs().edit().remove("recent_queries_json").apply()
        scheduleRefresh(immediate = true)
    }

    companion object {
        private const val EXTRA_INITIAL_TAB = "EXTRA_INITIAL_TAB"
        private const val EXTRA_INITIAL_FILTER = "EXTRA_INITIAL_FILTER"
        private const val EXTRA_HIGHLIGHT_UPDATE = "EXTRA_HIGHLIGHT_UPDATE"

        @JvmStatic
        @JvmOverloads
        fun openForUpdate(activity: Activity, highlightUpdate: Boolean = false) {
            val intent = Intent(activity, SearchHubActivity::class.java).apply {
                putExtra(EXTRA_INITIAL_TAB, "files")
                putExtra(EXTRA_INITIAL_FILTER, "UPDATES")
                putExtra(EXTRA_HIGHLIGHT_UPDATE, highlightUpdate)
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            PrimeTransitions.startActivityWithTransition(activity, intent)
        }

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
            val intent = Intent(activity, SearchHubActivity::class.java).apply {
                putExtra(EXTRA_INITIAL_TAB, initialTab)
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

    private val hubEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "com.messenger.prime.ACCENT_CHANGED" -> {
                    applyAccentStyling()
                    setupBottomNav()
                    scheduleRefresh(immediate = true)
                }
                "com.messenger.prime.THEME_CHANGED" -> {
                    recreate()
                }
                "com.messenger.prime.CHAT_DELETED" -> {
                    scheduleRefresh(immediate = true)
                }
                AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED,
                "com.messenger.prime.ANIMATIONS_TOGGLED",
                "com.messenger.prime.AVATAR_CHANGED",
                "com.messenger.prime.CHAT_METADATA_UPDATED" -> {
                    if (::adapter.isInitialized && adapter.itemCount > 0) {
                        adapter.notifyItemRangeChanged(0, adapter.itemCount)
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)

        initialTheme = WinterThemeManager.getEffectiveTheme(this)
        initialAccentColor = ColorAccentManager.getCurrentAccentColor(this)

        val isDark = SettingsSupport.isDarkThemeActive(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setupEdgeToEdge(isDarkIcons = !isDark)
        setContentView(R.layout.activity_search_hub)

        searchHubRoot = findViewById(R.id.searchHubRoot)
        blurHubHeader = findViewById(R.id.blurHubHeader)
        vTopFog = findViewById(R.id.vTopFog)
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

        vTopFog.background = null
        vTopFog.visibility = View.GONE

        val prefs = hubPrefs()
        isGridMode = prefs.getBoolean("hub_grid_mode", false)
        currentFileSort = try {
            FileSort.valueOf(prefs.getString("hub_file_sort", FileSort.DATE_DESC.name) ?: FileSort.DATE_DESC.name)
        } catch (_: Exception) {
            FileSort.DATE_DESC
        }

        val blurTarget = window.decorView.findViewById<ViewGroup>(android.R.id.content)
        blurHubHeader.setupBlur(
            rootView = blurTarget,
            blurRadius = 18f,
            tintColor = getDefaultBlurOverlayColor(this),
            frameClearDrawable = window.decorView.background
        )

        val density = resources.displayMetrics.density
        @Suppress("DiscouragedApi")
        val statusBarResId = resources.getIdentifier("status_bar_height", "dimen", "android")
        val fallbackTop = if (statusBarResId > 0) {
            resources.getDimensionPixelSize(statusBarResId)
        } else {
            (32 * density).toInt()
        }
        lastSafeTop = fallbackTop
        (blurHubHeader.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
            lp.topMargin = fallbackTop + (8 * density).toInt()
            blurHubHeader.layoutParams = lp
        }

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

            searchHubRoot.setPadding(cutout.left, 0, cutout.right, 0)

            lastSafeTop = maxOf(systemBars.top, cutout.top).takeIf { it > 0 } ?: fallbackTop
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
            val isRail = navView != null && navEnabled && PrimeBottomNavHelper.isRailMode(navView)
            if (navView != null && navEnabled && (isRail || !isImeVisible)) {
                PrimeBottomNavHelper.applyWindowInsetsMargins(navView, systemBars, cutout, parentAlreadyAppliesCutout = true)
            }

            val railClearance = if (isRail) PrimeBottomNavHelper.getRailClearancePx(navView) else 0
            val colView = findViewById<View>(R.id.layoutHubColumn)
            val colLp = colView?.layoutParams as? ViewGroup.MarginLayoutParams
            if (colLp != null && colLp.marginStart != railClearance) {
                colLp.marginStart = railClearance
                colView.layoutParams = colLp
            }

            updateRecyclerViewPadding()
            insets
        }
        ViewCompat.requestApplyInsets(searchHubRoot)

        currentTab = parseTabFromIntent(intent)
        currentCategoryFilter = parseFilterFromIntent(intent)

        setupBottomNav()
        setupTabs()
        setupSubFilters()
        setupAdapter()
        applyAccentStyling()

        val exitHub = {
            if (isTaskRoot) {
                val homeIntent = Intent(this, ChatListActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                val animationsDisabled = PrimeTransitions.areAnimationsDisabled(this)
                val isNavSlide = PrimeTransitions.isNavBarSlideActivity(this)
                val homeForward = intent?.getBooleanExtra(PrimeTransitions.EXTRA_NAV_BAR_HOME_FORWARD, true) ?: true
                val closeEnter = when {
                    animationsDisabled -> 0
                    isNavSlide -> if (homeForward) R.anim.nav_slide_in_left else R.anim.nav_slide_in_right
                    else -> R.anim.prime_close_enter
                }
                val closeExit = when {
                    animationsDisabled -> 0
                    isNavSlide -> if (homeForward) R.anim.nav_slide_out_right else R.anim.nav_slide_out_left
                    else -> R.anim.prime_close_exit
                }
                val options = android.app.ActivityOptions.makeCustomAnimation(this, closeEnter, closeExit).toBundle()
                PrimeTransitions.applyExplicitCloseXmlTransition(this, closeEnter, closeExit)
                startActivity(homeIntent, options)
                finish()
                PrimeTransitions.applyExplicitCloseXmlTransition(this, closeEnter, closeExit)
            } else {
                PrimeTransitions.finishWithSwipeBack(this)
            }
        }

        val taskRootBackCallback = object : OnBackPressedCallback(isTaskRoot) {
            override fun handleOnBackPressed() {
                exitHub()
            }
        }
        onBackPressedDispatcher.addCallback(this, taskRootBackCallback)

        val queryBackCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (currentQuery.isNotEmpty()) {
                    etHubQuery.setText("")
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, queryBackCallback)

        btnHubBack.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            exitHub()
        }

        btnHubClear.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            etHubQuery.setText("")
            etHubQuery.requestFocus()
        }

        btnHubViewMode.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            isGridMode = !isGridMode
            hubPrefs().edit().putBoolean("hub_grid_mode", isGridMode).apply()
            updateViewModeUi()
            scheduleRefresh(immediate = true)
        }

        btnHubMore.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            showMoreOptionsPopupMenu(it)
        }

        etHubQuery.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentQuery = s?.toString()?.trim() ?: ""
                queryBackCallback.isEnabled = currentQuery.isNotEmpty()
                btnHubClear.visibility = if (currentQuery.isNotEmpty()) View.VISIBLE else View.GONE
                scheduleRefresh(immediate = currentQuery.isEmpty())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        etHubQuery.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                if (currentQuery.isNotEmpty()) {
                    saveRecentSearch(currentQuery)
                    if (currentQuery.startsWith("/") && PluginRuntime.hasMatchingCommand(this, currentQuery)) {
                        hideKeyboard(v)
                        PluginRuntime.dispatchCommandAsync(this, currentQuery) { res ->
                            if (res != null && !isFinishing && !isDestroyed) {
                                val txt = if (res.success) res.output else res.error
                                if (txt.isNotBlank()) {
                                    PrimeNotification.show(this, txt.take(140))
                                }
                            }
                        }
                        return@setOnEditorActionListener true
                    }
                    PluginRuntime.dispatchSearch(this, currentQuery, "SearchHubActivity")
                }
                hideKeyboard(v)
                scheduleRefresh(immediate = true)
                true
            } else {
                false
            }
        }

        if (currentTab != TabMode.FILES) {
            etHubQuery.requestFocus()
        }

        try {
            val filter = IntentFilter().apply {
                addAction("com.messenger.prime.ACCENT_CHANGED")
                addAction("com.messenger.prime.THEME_CHANGED")
                addAction("com.messenger.prime.CHAT_DELETED")
                addAction(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED)
                addAction("com.messenger.prime.ANIMATIONS_TOGGLED")
                addAction("com.messenger.prime.AVATAR_CHANGED")
                addAction("com.messenger.prime.CHAT_METADATA_UPDATED")
            }
            ContextCompat.registerReceiver(this, hubEventReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {}
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val nextTab = parseTabFromIntent(intent)
        val nextFilter = parseFilterFromIntent(intent)
        val filterChanged = nextFilter != currentCategoryFilter
        if (filterChanged) {
            currentCategoryFilter = nextFilter
            updateSubFilterChipStyles()
        }
        if (nextTab != currentTab) {
            switchToTab(nextTab, animate = false)
        } else {
            scheduleRefresh(immediate = true)
        }
    }

    private fun parseTabFromIntent(intent: Intent?): TabMode {
        return when (intent?.getStringExtra(EXTRA_INITIAL_TAB)) {
            "files" -> TabMode.FILES
            "chats" -> TabMode.CHATS
            else -> TabMode.ALL
        }
    }

    private fun parseFilterFromIntent(intent: Intent?): String {
        val raw = intent?.getStringExtra(EXTRA_INITIAL_FILTER)?.uppercase(Locale.ROOT)
        return when (raw) {
            "MEDIA", "DOCS", "MUSIC", "UPDATES" -> raw
            else -> "ALL"
        }
    }

    override fun onStart() {
        super.onStart()
        TransferManager.registerListener(this)
        UpdateChecker.registerStateListener(this)
        if (intent?.getBooleanExtra(EXTRA_HIGHLIGHT_UPDATE, false) == true) {
            intent?.removeExtra(EXTRA_HIGHLIGHT_UPDATE)
            highlightUpdateBannerCard()
        }
    }

    private fun highlightUpdateBannerCard() {
        if (PrimeTransitions.areAnimationsDisabled(this)) return
        rvHubContent.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            val vh = (0 until rvHubContent.childCount)
                .map { rvHubContent.getChildAt(it) }
                .firstOrNull { rvHubContent.getChildViewHolder(it) is HubContentAdapter.UpdateBannerViewHolder }
                ?: return@postDelayed
            val pulse = android.animation.ObjectAnimator.ofFloat(vh, View.ALPHA, 1f, 0.35f, 1f, 0.45f, 1f).apply {
                duration = 900L
                interpolator = androidx.interpolator.view.animation.FastOutSlowInInterpolator()
            }
            val card = vh as? com.google.android.material.card.MaterialCardView
            if (card != null) {
                val origStroke = card.strokeColor
                val origWidth = card.strokeWidth
                val density = resources.displayMetrics.density
                card.strokeColor = android.graphics.Color.parseColor("#EAB308")
                card.strokeWidth = (2f * density).toInt().coerceAtLeast(2)
                pulse.addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        card.strokeColor = origStroke
                        card.strokeWidth = origWidth
                    }
                })
            }
            pulse.start()
        }, 180L)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        updateViewModeUi()
        setupBottomNav()
        if (::searchHubRoot.isInitialized) {
            ViewCompat.requestApplyInsets(searchHubRoot)
        }
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        val latestTheme = WinterThemeManager.getEffectiveTheme(this)
        val latestAccent = ColorAccentManager.getCurrentAccentColor(this)
        if (latestTheme != initialTheme || latestAccent != initialAccentColor) {
            recreate()
            return
        }

        setBlurAutoUpdateSafe(blurHubHeader, true)
        applyAccentStyling()
        setupBottomNav()
        UpdateChecker.syncPermissionAndMaybeInstall(this)
        UpdateChecker.checkForUpdatesForHub(this)
        scheduleRefresh(immediate = true)
    }

    override fun onPause() {
        isActivityResumed = false
        setBlurAutoUpdateSafe(blurHubHeader, false)
        for (i in 0 until rvHubContent.childCount) {
            rvHubContent.getChildAt(i)
                ?.findViewById<AvatarFrameLayout>(R.id.avatarFrameResult)
                ?.let { AvatarFrameHelper.stopFrameRotation(it) }
        }
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        TransferManager.unregisterListener(this)
        UpdateChecker.unregisterStateListener(this)
    }

    override fun onDestroy() {
        refreshJob?.cancel()
        try {
            unregisterReceiver(hubEventReceiver)
        } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun finish() {
        super.finish()
        PrimeTransitions.applyCloseTransition(this)
    }

    override fun onTransferUpdated(transfers: List<ActiveTransfer>) {
        val currentUser = DownloadsManager.getCurrentUser(this)
        val userTransfers = transfers
            .filter {
                it.sourceType == DownloadSourceType.UPDATE ||
                    it.userLogin == currentUser ||
                    currentUser.isEmpty()
            }
            .map { it.copy() }
        activeTransfersSnapshot = userTransfers
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            val hasActive = userTransfers.isNotEmpty() ||
                updateSessionSnapshot.phase == UpdateChecker.UpdatePhase.DOWNLOADING
            val navView = findViewById<View>(R.id.blurBottomNav)
            val ivNavHubIcon = navView?.findViewById<ImageView>(R.id.ivNavHubIcon)
            DownloadsIconAnimator.updateAnimationState(ivNavHubIcon, hasActive)
            if (currentTab == TabMode.FILES || currentTab == TabMode.ALL) {
                scheduleRefresh(immediate = true)
            }
        }
    }

    override fun onUpdateStateChanged(state: UpdateChecker.UpdateSessionState) {
        updateSessionSnapshot = state
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            val navView = findViewById<View>(R.id.blurBottomNav)
            val ivNavHubIcon = navView?.findViewById<ImageView>(R.id.ivNavHubIcon)
            val hasActive = activeTransfersSnapshot.isNotEmpty() ||
                state.phase == UpdateChecker.UpdatePhase.DOWNLOADING
            DownloadsIconAnimator.updateAnimationState(ivNavHubIcon, hasActive)

            if (isActivityResumed &&
                state.phase == UpdateChecker.UpdatePhase.READY_TO_INSTALL &&
                !state.autoInstallTriggered
            ) {
                UpdateChecker.continuePendingInstall(this, forceLaunch = true)
            }

            if (currentTab == TabMode.FILES || currentTab == TabMode.ALL) {
                scheduleRefresh(immediate = true)
            }
        }
    }

    private fun showUpdateMirrorsDialog() {
        val state = updateSessionSnapshot
        val mirrors = state.mirrors
        val labels = ArrayList<String>(mirrors.size + 1)
        for ((index, mirror) in mirrors.withIndex()) {
            val suffix = if (index == state.activeMirrorIndex && state.phase == UpdateChecker.UpdatePhase.DOWNLOADING) {
                " · активно"
            } else {
                ""
            }
            labels.add("${mirror.label}$suffix")
        }
        labels.add(getString(R.string.update_hub_btn_browser))

        PrimeBlurDialog.showList(
            activity = this,
            title = getString(R.string.update_hub_mirrors_title),
            items = labels.toTypedArray()
        ) { index, _ ->
            if (index in mirrors.indices) {
                UpdateChecker.selectMirrorAndDownload(this, index)
            } else {
                AppBrowserManager.openUrl(this, state.releaseUrl)
            }
        }
    }

    private fun hideKeyboard(view: View) {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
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
                rvHubContent.smoothScrollToPosition(0)
                if (currentQuery.isNotEmpty()) {
                    etHubQuery.text?.clear()
                }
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
        val navView = findViewById<View>(R.id.blurBottomNav)
        val isRail = navView != null && navEnabled && PrimeBottomNavHelper.isRailMode(navView)

        val baseBottomPadding = if (navEnabled && !isRail) {
            lastSafeBottom + (88 * density).toInt()
        } else {
            lastSafeBottom + (24 * density).toInt()
        }
        val keyboardBottomPadding = imeHeight + (24 * density).toInt()
        val bottomPadding = maxOf(baseBottomPadding, keyboardBottomPadding)

        val headerHeight = blurHubHeader.height
        val topPadding = if (headerHeight > 0) {
            headerHeight + lastSafeTop + (12 * density).toInt()
        } else {
            val chipsHeight = if (currentTab == TabMode.FILES) (48 * density).toInt() else 0
            lastSafeTop + (124 * density).toInt() + chipsHeight
        }

        rvHubContent.setPadding(
            rvHubContent.paddingLeft,
            topPadding,
            rvHubContent.paddingRight,
            bottomPadding
        )

        val emptyLp = layoutEmptyState.layoutParams as? ViewGroup.MarginLayoutParams
        if (emptyLp != null && emptyLp.bottomMargin != bottomPadding) {
            emptyLp.bottomMargin = bottomPadding
            layoutEmptyState.layoutParams = emptyLp
        }
    }

    private fun switchToTab(tab: TabMode, animate: Boolean = true) {
        if (currentTab == tab) return
        if (animate) {
            val blurHeader = findViewById<ViewGroup>(R.id.blurHubHeader)
            val transition = androidx.transition.AutoTransition().apply { duration = 180 }
            androidx.transition.TransitionManager.beginDelayedTransition(blurHeader, transition)
        }
        currentTab = tab
        updateTabStyling()
        updateHeaderControlsForTab()
        updateRecyclerViewPadding()
        scheduleRefresh(immediate = true)
    }

    private fun setupTabs() {
        tabModeAll.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            switchToTab(TabMode.ALL)
        }
        tabModeChats.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            switchToTab(TabMode.CHATS)
        }
        tabModeFiles.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            switchToTab(TabMode.FILES)
        }

        updateTabStyling()
        updateHeaderControlsForTab()
    }

    private fun updateTabStyling() {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val secondaryColor = ContextCompat.getColor(this, R.color.prime_text_secondary)
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val density = resources.displayMetrics.density
        val activePillColor = ColorUtils.setAlphaComponent(accentColor, if (isDark) 48 else 26)

        val tabs = listOf(
            tabModeAll to (currentTab == TabMode.ALL),
            tabModeChats to (currentTab == TabMode.CHATS),
            tabModeFiles to (currentTab == TabMode.FILES)
        )

        for ((tv, isSelected) in tabs) {
            if (isSelected) {
                tv.setTextColor(accentColor)
                tv.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 12f * density
                    setColor(activePillColor)
                }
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
            "ALL" to getString(R.string.hub_filter_all),
            "MEDIA" to getString(R.string.hub_filter_media),
            "DOCS" to getString(R.string.hub_filter_docs),
            "MUSIC" to getString(R.string.hub_filter_music),
            "UPDATES" to getString(R.string.hub_filter_updates)
        )

        val density = resources.displayMetrics.density
        for ((key, label) in categories) {
            val chip = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = label
                textSize = 12f
                isAllCaps = false
                cornerRadius = (16 * density).toInt()
                insetTop = 0
                insetBottom = 0
                minWidth = 0
                minimumWidth = 0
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
                        val transition = androidx.transition.AutoTransition().apply { duration = 150 }
                        androidx.transition.TransitionManager.beginDelayedTransition(llSubFilters, transition)
                        currentCategoryFilter = key
                        updateSubFilterChipStyles()
                        scheduleRefresh(immediate = true)
                    }
                }
            }
            llSubFilters.addView(chip)
        }
        updateSubFilterChipStyles()
    }

    private fun updateSubFilterChipStyles() {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
        val primaryText = ContextCompat.getColor(this, R.color.prime_text_primary)
        val unselectedFill = ColorUtils.setAlphaComponent(primaryText, if (isDark) 20 else 12)
        val keys = listOf("ALL", "MEDIA", "DOCS", "MUSIC", "UPDATES")

        for (i in 0 until llSubFilters.childCount) {
            val btn = llSubFilters.getChildAt(i) as? MaterialButton ?: continue
            val key = keys.getOrElse(i) { "ALL" }
            btn.strokeWidth = 0
            if (key == currentCategoryFilter) {
                btn.backgroundTintList = ColorStateList.valueOf(accentColor)
                btn.setTextColor(onAccent)
            } else {
                btn.backgroundTintList = ColorStateList.valueOf(unselectedFill)
                btn.setTextColor(primaryText)
            }
        }
    }

    private fun updateViewModeUi() {
        if (isGridMode) {
            btnHubViewMode.setImageResource(R.drawable.ic_format_table)
            btnHubViewMode.contentDescription = getString(R.string.hub_view_list)
            val screenWidthDp = resources.configuration.screenWidthDp
            val navView = findViewById<View>(R.id.blurBottomNav)
            val isRail = navView != null && PrimeBottomNavHelper.isBottomBarEnabled(this, hideOnTabletOrEmbedded = true) &&
                PrimeBottomNavHelper.isRailMode(navView)
            val railDp = if (isRail) 92 else 0
            val contentWidthDp = (screenWidthDp - railDp).coerceAtMost(640)
            val gridSpanCount = when {
                contentWidthDp >= 560 -> 3
                else -> 2
            }
            val gridLayoutManager = GridLayoutManager(this, gridSpanCount)
            gridLayoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int): Int {
                    val viewType = rvHubContent.adapter?.getItemViewType(position) ?: return gridSpanCount
                    return if (viewType == HubContentAdapter.TYPE_FILE_GRID) 1 else gridSpanCount
                }
            }
            rvHubContent.layoutManager = gridLayoutManager
        } else {
            btnHubViewMode.setImageResource(R.drawable.ic_format_list_bulleted)
            btnHubViewMode.contentDescription = getString(R.string.hub_view_grid)
            rvHubContent.layoutManager = LinearLayoutManager(this)
        }
        if (::adapter.isInitialized) {
            adapter.notifyDataSetChanged()
        }
    }

    private fun setupAdapter() {
        adapter = HubContentAdapter(
            onChatClick = { chatItem -> openChat(chatItem) },
            onPluginClick = { pluginResult -> runPluginFromHub(pluginResult) },
            onFileClick = { fileItem -> openFile(fileItem) },
            onShareFile = { fileItem -> shareFile(fileItem) },
            onFileMoreClick = { anchor, fileItem -> showFilePopupMenu(anchor, fileItem) },
            onCancelTransfer = { transferId -> TransferManager.cancelTransfer(transferId) },
            isGrid = { isGridMode && currentTab == TabMode.FILES },
            totalSpaceBytesProvider = { totalDataSpaceBytes }
        )
        updateViewModeUi()
        rvHubContent.adapter = adapter
    }

    private data class ComputedHubState(
        val items: List<HubItem>,
        val query: String,
        val diffResult: DiffUtil.DiffResult
    )

    private fun scheduleRefresh(immediate: Boolean = false) {
        refreshJob?.cancel()
        val tabSnapshot = currentTab
        val categorySnapshot = currentCategoryFilter
        val sortSnapshot = currentFileSort
        val querySnapshot = currentQuery
        val transfersSnapshot = activeTransfersSnapshot
        val updateSnapshot = updateSessionSnapshot
        val oldItemsSnapshot = adapter.snapshotItems()

        refreshJob = lifecycleScope.launch {
            if (!immediate) {
                delay(110L)
            }

            val computed = withContext(Dispatchers.IO) {
                val items = buildHubItems(
                    tab = tabSnapshot,
                    categoryFilter = categorySnapshot,
                    fileSort = sortSnapshot,
                    query = querySnapshot,
                    transfers = transfersSnapshot,
                    updateState = updateSnapshot
                )
                val diffResult = adapter.calculateDiff(oldItemsSnapshot, items)
                ComputedHubState(items, querySnapshot, diffResult)
            }

            if (!isActive || isFinishing || isDestroyed) return@launch

            adapter.applyDiff(computed.items, computed.query, computed.diffResult)
            updateEmptyStateVisibility(computed.items, computed.query, tabSnapshot)
        }
    }

    private fun buildHubItems(
        tab: TabMode,
        categoryFilter: String,
        fileSort: FileSort,
        query: String,
        transfers: List<ActiveTransfer>,
        updateState: UpdateChecker.UpdateSessionState
    ): List<HubItem> {
        val items = mutableListOf<HubItem>()
        val queryNorm = ChatSearchEngine.normalizeForSearch(query)
        val queryWords = queryNorm.split(" ").filter { it.isNotEmpty() }

        fun matchesQuery(text: String): Boolean {
            if (queryNorm.isEmpty()) return true
            val t = ChatSearchEngine.normalizeForSearch(text)
            return t.contains(queryNorm) || queryWords.all { t.contains(it) }
        }

        val showUpdateCard = (tab == TabMode.FILES || tab == TabMode.ALL) &&
            updateState.phase != UpdateChecker.UpdatePhase.IDLE &&
            (query.isEmpty() ||
                matchesQuery("обновление prime ${updateState.version}") ||
                matchesQuery("update prime ${updateState.version}"))

        if (showUpdateCard) {
            items.add(
                HubItem.UpdateBannerItem(
                    state = updateState,
                    onPrimaryAction = {
                        when (updateState.phase) {
                            UpdateChecker.UpdatePhase.AVAILABLE -> UpdateChecker.startUpdateInHub(
                                activity = this,
                                version = updateState.version,
                                notes = updateState.notes,
                                releaseUrl = updateState.releaseUrl,
                                apkUrl = updateState.primaryApkUrl
                            )
                            UpdateChecker.UpdatePhase.DOWNLOADING -> UpdateChecker.cancelActiveUpdate(this)
                            UpdateChecker.UpdatePhase.WAITING_PERMISSION -> UpdateChecker.openUnknownSourcesSettings(this)
                            UpdateChecker.UpdatePhase.READY_TO_INSTALL -> UpdateChecker.continuePendingInstall(this, forceLaunch = true)
                            UpdateChecker.UpdatePhase.FAILED -> UpdateChecker.retryUpdateDownload(this)
                            UpdateChecker.UpdatePhase.IDLE -> {}
                        }
                    },
                    onSecondaryAction = {
                        when (updateState.phase) {
                            UpdateChecker.UpdatePhase.AVAILABLE -> Unit
                            UpdateChecker.UpdatePhase.DOWNLOADING -> showUpdateMirrorsDialog()
                            UpdateChecker.UpdatePhase.FAILED -> {
                                if (updateState.mirrors.size <= 1) {
                                    AppBrowserManager.openUrl(this, updateState.releaseUrl)
                                } else {
                                    showUpdateMirrorsDialog()
                                }
                            }
                            UpdateChecker.UpdatePhase.WAITING_PERMISSION -> UpdateChecker.cancelActiveUpdate(this)
                            UpdateChecker.UpdatePhase.READY_TO_INSTALL -> UpdateChecker.dismissUpdateCard()
                            UpdateChecker.UpdatePhase.IDLE -> {}
                        }
                    },
                    onDismiss = {
                        UpdateChecker.dismissUpdateCard()
                        PrimeNotification.show(
                            this,
                            "Вы можете вернуть окно с предложением обновиться через «Обновить» в разделе «Информация»"
                        )
                    }
                )
            )
        }

        if (query.isEmpty()) {
            if (tab == TabMode.ALL || tab == TabMode.CHATS) {
                val recents = getRecentSearches()
                if (recents.isNotEmpty()) {
                    items.add(HubItem.SectionHeader(getString(R.string.hub_section_recent)))
                    items.add(
                        HubItem.RecentSearches(
                            queries = recents,
                            onQueryClick = { q ->
                                etHubQuery.setText(q)
                                etHubQuery.setSelection(q.length)
                            },
                            onClearClick = { clearRecentSearches() }
                        )
                    )
                }
            }

            if (tab == TabMode.FILES) {
                if (updateState.phase != UpdateChecker.UpdatePhase.WAITING_PERMISSION &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !packageManager.canRequestPackageInstalls()
                ) {
                    items.add(HubItem.PermissionBanner {
                        openUnknownAppSourcesSettings()
                    })
                }
                val allFiles = DownloadsManager.getDownloadsForCurrentUser(this)
                if (allFiles.isNotEmpty()) {
                    val totalSize = allFiles.sumOf { it.fileSize }
                    items.add(HubItem.StorageSummary(totalSize, allFiles.size) {
                        confirmClearDownloads(allFiles.size)
                    })
                }
            }
        }

        val chatResults = mutableListOf<HubItem.ChatResult>()
        val fileResults = mutableListOf<HubItem.FileResult>()
        val activeTransferResults = mutableListOf<HubItem.ActiveTransferResult>()

        if (tab == TabMode.ALL || tab == TabMode.CHATS) {
            val json = ChatHistoryManager.getPersistedChatsJson(this)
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

                    val isForgotten = (targetUser.isNotEmpty() && ChatHistoryManager.isDeviceForgotten(this, targetUser)) ||
                        (devAddr.isNotEmpty() && ChatHistoryManager.isDeviceForgotten(this, devAddr))
                    if (isForgotten) continue

                    val isAiChat = effectiveUser.equals("ai_prime_chat", ignoreCase = true) ||
                        devAddr.equals("ai_prime_chat", ignoreCase = true)
                    val isNotesChat = effectiveUser.equals("notes_chat_item", ignoreCase = true) ||
                        devAddr.equals("notes_chat_item", ignoreCase = true) ||
                        targetUser.equals("Заметки", ignoreCase = true)
                    // Notes and AI Agent are now shown directly inside Hub alongside regular chats.

                    val displayContactName = AvatarManager.getContactDisplayName(this, effectiveUser, devAddr, effectiveUser)
                    val avatarUri = AvatarManager.getContactAvatarUriOrFile(this, effectiveUser, displayContactName, devAddr)
                    val specialBadge = when {
                        isAiChat -> getString(R.string.hub_badge_ai)
                        isNotesChat -> getString(R.string.hub_badge_notes)
                        else -> null
                    }

                    val matchesChat = query.isEmpty() ||
                        matchesQuery(displayContactName) ||
                        matchesQuery(effectiveUser) ||
                        matchesQuery(devAddr) ||
                        matchesQuery(lastMsg)

                    if (matchesChat) {
                        chatResults.add(
                            HubItem.ChatResult(
                                title = displayContactName,
                                snippet = lastMsg.ifEmpty { getString(R.string.hub_chat_with_user) },
                                time = timeStr,
                                targetUsername = effectiveUser,
                                deviceAddress = devAddr,
                                avatarUri = avatarUri,
                                badgeLabel = specialBadge
                            )
                        )
                    }

                    if (query.isNotEmpty()) {
                        val historyPrimary = ChatHistoryManager.loadMessages(this, effectiveUser)
                        val history = if (historyPrimary.isEmpty() && devAddr.isNotEmpty() && !devAddr.equals(effectiveUser, ignoreCase = true)) {
                            ChatHistoryManager.loadMessages(this, devAddr)
                        } else {
                            historyPrimary
                        }
                        val seenMsgKeys = HashSet<String>()
                        var chatHitCount = 0
                        for (msg in history) {
                            if (chatHitCount >= 40) break
                            val cleanText = ChatSearchEngine.extractReadableText(msg)
                            val searchable = buildString {
                                if (cleanText.isNotEmpty()) append(cleanText).append(' ')
                                if (!msg.fileName.isNullOrBlank()) append(msg.fileName).append(' ')
                                if (!msg.trackTitle.isNullOrBlank()) append(msg.trackTitle).append(' ')
                                if (!msg.artistName.isNullOrBlank()) append(msg.artistName).append(' ')
                                if (!msg.replyToText.isNullOrBlank()) append(msg.replyToText)
                            }
                            if (matchesQuery(searchable)) {
                                val dedupKey = msg.messageId?.takeIf { it.isNotBlank() }
                                    ?: "${msg.timestamp}|${cleanText}"
                                if (!seenMsgKeys.add(dedupKey)) continue
                                val snippet = when {
                                    cleanText.isNotBlank() -> cleanText
                                    !msg.fileName.isNullOrBlank() -> msg.fileName
                                    !msg.trackTitle.isNullOrBlank() -> msg.trackTitle
                                    else -> msg.text ?: ""
                                }
                                chatResults.add(
                                    HubItem.ChatResult(
                                        title = displayContactName,
                                        snippet = snippet,
                                        time = msg.time ?: timeStr,
                                        targetUsername = effectiveUser,
                                        deviceAddress = devAddr,
                                        avatarUri = avatarUri,
                                        matchedMessageId = msg.messageId,
                                        badgeLabel = getString(R.string.hub_badge_message)
                                    )
                                )
                                chatHitCount++
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        if (tab == TabMode.ALL || tab == TabMode.FILES) {
            for (transfer in transfers) {
                if (showUpdateCard && transfer.id == UpdateChecker.UPDATE_TRANSFER_ID) continue
                if (query.isEmpty() || matchesQuery(transfer.fileName) || matchesQuery(transfer.sourceName)) {
                    activeTransferResults.add(HubItem.ActiveTransferResult(transfer, transfer.progress))
                }
            }

            val allFiles = DownloadsManager.getDownloadsForCurrentUser(this)
            val sortedFiles = when (fileSort) {
                FileSort.DATE_DESC -> allFiles.sortedByDescending { it.timestamp }
                FileSort.SIZE_DESC -> allFiles.sortedByDescending { it.fileSize }
                FileSort.NAME_ASC -> allFiles.sortedBy { it.fileName.lowercase(Locale.ROOT) }
            }

            for (fileItem in sortedFiles) {
                val lowerName = fileItem.fileName.lowercase(Locale.ROOT)
                val matchesCategory = if (tab == TabMode.ALL) {
                    true
                } else {
                    when (categoryFilter) {
                        "MEDIA" -> fileItem.mimeType.startsWith("image/") || fileItem.mimeType.startsWith("video/")
                        "DOCS" -> fileItem.mimeType.contains("pdf") ||
                            fileItem.mimeType.contains("text") ||
                            fileItem.mimeType.contains("document") ||
                            lowerName.endsWith(".doc") ||
                            lowerName.endsWith(".docx") ||
                            lowerName.endsWith(".xls") ||
                            lowerName.endsWith(".xlsx") ||
                            lowerName.endsWith(".zip")
                        "MUSIC" -> fileItem.mimeType.startsWith("audio/")
                        "UPDATES" -> lowerName.endsWith(".apk") || fileItem.sourceType == DownloadSourceType.UPDATE
                        else -> true
                    }
                }

                val matchesFile = query.isEmpty() ||
                    matchesQuery(fileItem.fileName) ||
                    matchesQuery(fileItem.sourceName)

                if (matchesCategory && matchesFile) {
                    fileResults.add(HubItem.FileResult(fileItem))
                }
            }
        }

        if (chatResults.isNotEmpty()) {
            items.add(
                HubItem.SectionHeader(
                    title = getString(R.string.hub_section_count_format, getString(R.string.hub_section_chats), chatResults.size),
                    actionText = if (tab == TabMode.ALL) getString(R.string.hub_action_show_all) else null,
                    onActionClick = if (tab == TabMode.ALL) ({ switchToTab(TabMode.CHATS) }) else null
                )
            )
            items.addAll(chatResults)
        }

        if (activeTransferResults.isNotEmpty()) {
            items.add(
                HubItem.SectionHeader(
                    title = getString(R.string.hub_section_count_format, getString(R.string.hub_section_transfers), activeTransferResults.size)
                )
            )
            items.addAll(activeTransferResults)
        }

        if (fileResults.isNotEmpty()) {
            items.add(
                HubItem.SectionHeader(
                    title = getString(R.string.hub_section_count_format, getString(R.string.hub_section_files), fileResults.size),
                    actionText = if (tab == TabMode.ALL) getString(R.string.hub_action_show_all) else null,
                    onActionClick = if (tab == TabMode.ALL) ({ switchToTab(TabMode.FILES) }) else null
                )
            )
            items.addAll(fileResults)
        }

        if (query.isNotEmpty() && (tab == TabMode.ALL || tab == TabMode.CHATS)) {
            val cmdToken = if (queryNorm.startsWith("/")) queryNorm.substringBefore(' ') else queryNorm
            val pluginResults = mutableListOf<HubItem.PluginResult>()
            val enabledPlugins = PluginManager.getAllPlugins(this).filter { it.isEnabled }
            for (plugin in enabledPlugins) {
                val matchedCmd = plugin.commands.firstOrNull {
                    it.lowercase(Locale.ROOT).contains(cmdToken) || matchesQuery(it)
                }
                val matchedMeta = matchesQuery(plugin.effectiveTitle()) ||
                    matchesQuery(plugin.name) ||
                    matchesQuery(plugin.description) ||
                    matchesQuery(plugin.engineDisplayLabel())
                if (matchedCmd != null || matchedMeta) {
                    pluginResults.add(HubItem.PluginResult(plugin, matchedCmd))
                }
            }
            if (pluginResults.isNotEmpty()) {
                items.add(
                    HubItem.SectionHeader(
                        title = getString(R.string.hub_section_count_format, getString(R.string.hub_section_plugins), pluginResults.size),
                        actionText = getString(R.string.settings_plugins_title),
                        onActionClick = { startActivity(Intent(this, SettingsPluginsActivity::class.java)) }
                    )
                )
                items.addAll(pluginResults)
            }
        }

        return items
    }

    private fun runPluginFromHub(result: HubItem.PluginResult) {
        val raw = currentQuery.trim()
        val argsText = if (result.matchedCommand != null && raw.startsWith(result.matchedCommand, ignoreCase = true)) {
            raw.substringAfter(' ', "").trim()
        } else {
            ""
        }
        if (raw.isNotEmpty()) saveRecentSearch(raw)
        val event = PluginEventContext(
            hook = if (result.matchedCommand != null) PluginHook.ON_COMMAND else "manual",
            args = argsText,
            command = result.matchedCommand ?: "",
            screen = "SearchHubActivity"
        )
        PluginExecutor.executeDetailedAsync(this, result.plugin, event) { res ->
            if (!isFinishing && !isDestroyed) {
                val msg = if (res.success) res.output else res.error
                if (msg.isNotBlank()) {
                    PrimeNotification.show(this, msg.take(140))
                }
            }
        }
    }

    private fun updateEmptyStateVisibility(items: List<HubItem>, query: String, tab: TabMode) {
        val hasResults = items.any {
            it is HubItem.ChatResult ||
                it is HubItem.PluginResult ||
                it is HubItem.FileResult ||
                it is HubItem.ActiveTransferResult ||
                it is HubItem.UpdateBannerItem
        }
        val showEmpty = (!hasResults && query.isNotEmpty()) || (!hasResults && items.isEmpty())

        if (layoutEmptyState.visibility == View.VISIBLE && !showEmpty) {
            layoutEmptyState.animate()
                .alpha(0f)
                .setDuration(150)
                .withEndAction { layoutEmptyState.visibility = View.GONE }
                .start()
            rvHubContent.alpha = 0f
            rvHubContent.visibility = View.VISIBLE
            rvHubContent.animate().alpha(1f).setDuration(200).start()
        } else if (layoutEmptyState.visibility != View.VISIBLE && showEmpty) {
            layoutEmptyState.alpha = 0f
            layoutEmptyState.visibility = View.VISIBLE
            layoutEmptyState.animate().alpha(1f).setDuration(200).start()
            rvHubContent.animate()
                .alpha(0f)
                .setDuration(150)
                .withEndAction { rvHubContent.visibility = View.GONE }
                .start()
        } else if (rvHubContent.visibility != View.VISIBLE && !showEmpty) {
            rvHubContent.alpha = 1f
            rvHubContent.visibility = View.VISIBLE
        }

        if (showEmpty) {
            tvEmptyTitle.text = when (tab) {
                TabMode.CHATS -> if (query.isEmpty()) getString(R.string.hub_empty_chats_title) else getString(R.string.hub_empty_search_title)
                TabMode.FILES -> if (query.isEmpty()) getString(R.string.hub_empty_files_title) else getString(R.string.hub_empty_search_title)
                TabMode.ALL -> getString(R.string.hub_empty_search_title)
            }
            tvEmptySubtitle.text = if (query.isNotEmpty()) {
                getString(R.string.hub_empty_search_query_sub, query)
            } else {
                when (tab) {
                    TabMode.CHATS -> getString(R.string.hub_empty_chats_sub)
                    TabMode.FILES -> getString(R.string.hub_empty_files_sub)
                    TabMode.ALL -> getString(R.string.hub_empty_search_sub)
                }
            }
        }
    }

    private fun openUnknownAppSourcesSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } catch (_: Exception) {}
    }

    private fun openChat(item: HubItem.ChatResult) {
        if (currentQuery.isNotEmpty()) {
            saveRecentSearch(currentQuery)
        }
        val isFoldableOrTablet = resources.configuration.screenWidthDp >= 600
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
            PrimeNotification.show(this, getString(R.string.hub_file_not_found))
            scheduleRefresh(immediate = true)
            return
        }

        if (item.fileName.endsWith(".primeplugin", ignoreCase = true)) {
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
            PrimeBlurDialog.show(
                activity = this,
                title = getString(R.string.settings_plugins_add_dialog_title),
                message = item.fileName,
                positiveText = getString(R.string.settings_plugins_install_btn),
                negativeText = getString(R.string.hub_action_open),
                iconRes = R.drawable.ic_extension,
                onPositive = {
                    val imported = PluginManager.importPluginFile(this, uri, item.fileName)
                    if (imported != null) {
                        PrimeNotification.show(this, getString(R.string.settings_plugins_imported_format, imported.effectiveTitle()))
                    } else {
                        PrimeNotification.show(this, getString(R.string.settings_plugins_import_error))
                    }
                },
                onNegative = {
                    ChatFileHelper.openOrInstallChatFile(this, item.filePath, item.fileName)
                }
            )
            return
        }

        ChatFileHelper.openOrInstallChatFile(this, item.filePath, item.fileName)
    }

    private fun shareFile(item: DownloadItem) {
        val file = File(item.filePath)
        if (!file.exists()) {
            PrimeNotification.show(this, getString(R.string.hub_file_not_found))
            scheduleRefresh(immediate = true)
            return
        }
        try {
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
            val mime = item.mimeType.ifBlank { DownloadsManager.getMimeType(item.fileName) }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(sendIntent, getString(R.string.hub_action_share)))
        } catch (_: Exception) {
            PrimeNotification.show(this, getString(R.string.hub_file_open_error))
        }
    }

    private fun showFilePopupMenu(anchor: View, item: DownloadItem) {
        val popup = PrimePopupMenu.create(this, anchor)
        popup.addItem(
            title = getString(R.string.hub_action_open),
            iconResId = R.drawable.ic_file,
            onClick = { openFile(item) }
        )
        popup.addItem(
            title = getString(R.string.hub_action_share),
            iconResId = R.drawable.ic_share,
            onClick = { shareFile(item) }
        )
        popup.addItem(
            title = getString(R.string.action_delete),
            iconResId = R.drawable.ic_trash,
            onClick = {
                PrimeBlurDialog.show(
                    activity = this,
                    title = getString(R.string.hub_delete_file_title),
                    message = getString(R.string.hub_delete_file_msg, item.fileName),
                    positiveText = getString(R.string.action_delete),
                    negativeText = getString(R.string.action_cancel),
                    isPositiveDanger = true,
                    iconRes = R.drawable.ic_trash,
                    onPositive = {
                        DownloadsManager.deleteDownload(this, item)
                        PrimeNotification.show(this, getString(R.string.hub_file_deleted))
                        scheduleRefresh(immediate = true)
                    }
                )
            }
        )
        popup.show()
    }

    private fun confirmClearDownloads(count: Int) {
        PrimeBlurDialog.show(
            activity = this,
            title = getString(R.string.hub_clear_downloads_title),
            message = getString(R.string.hub_clear_downloads_msg, count),
            positiveText = getString(R.string.action_clear),
            negativeText = getString(R.string.action_cancel),
            isPositiveDanger = true,
            iconRes = R.drawable.ic_trash,
            onPositive = {
                lifecycleScope.launch(Dispatchers.IO) {
                    val toDelete = DownloadsManager.getDownloadsForCurrentUser(this@SearchHubActivity)
                    for (dl in toDelete) {
                        DownloadsManager.deleteDownload(this@SearchHubActivity, dl)
                    }
                    withContext(Dispatchers.Main) {
                        if (!isFinishing && !isDestroyed) {
                            PrimeNotification.show(this@SearchHubActivity, getString(R.string.hub_downloads_cleared))
                            scheduleRefresh(immediate = true)
                        }
                    }
                }
            }
        )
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

        val allFiles = DownloadsManager.getDownloadsForCurrentUser(this)
        if (allFiles.isNotEmpty() && (currentTab == TabMode.FILES || currentTab == TabMode.ALL)) {
            val sortTitle = when (currentFileSort) {
                FileSort.DATE_DESC -> getString(R.string.hub_sort_newest)
                FileSort.SIZE_DESC -> getString(R.string.hub_sort_largest)
                FileSort.NAME_ASC -> getString(R.string.hub_sort_name)
            }

            popup.addItem(
                title = sortTitle,
                iconResId = R.drawable.ic_sort,
                onClick = {
                    currentFileSort = when (currentFileSort) {
                        FileSort.DATE_DESC -> FileSort.SIZE_DESC
                        FileSort.SIZE_DESC -> FileSort.NAME_ASC
                        FileSort.NAME_ASC -> FileSort.DATE_DESC
                    }
                    hubPrefs().edit().putString("hub_file_sort", currentFileSort.name).apply()
                    scheduleRefresh(immediate = true)
                }
            )

            popup.addItem(
                title = getString(R.string.hub_menu_clear_downloads),
                iconResId = R.drawable.ic_trash,
                onClick = { confirmClearDownloads(allFiles.size) }
            )
        }

        popup.show()
    }

    sealed class HubItem {
        data class SectionHeader(
            val title: String,
            val actionText: String? = null,
            val onActionClick: (() -> Unit)? = null
        ) : HubItem()

        data class StorageSummary(
            val totalSize: Long,
            val fileCount: Int,
            val onClearClick: () -> Unit
        ) : HubItem()

        data class RecentSearches(
            val queries: List<String>,
            val onQueryClick: (String) -> Unit,
            val onClearClick: () -> Unit
        ) : HubItem()

        data class PermissionBanner(
            val onActionClick: () -> Unit
        ) : HubItem()

        data class UpdateBannerItem(
            val state: UpdateChecker.UpdateSessionState,
            val onPrimaryAction: () -> Unit,
            val onSecondaryAction: () -> Unit,
            val onDismiss: () -> Unit
        ) : HubItem()

        data class ChatResult(
            val title: String,
            val snippet: String,
            val time: String,
            val targetUsername: String,
            val deviceAddress: String?,
            val avatarUri: String?,
            val matchedMessageId: String? = null,
            val badgeLabel: String? = null
        ) : HubItem()

        data class FileResult(
            val downloadItem: DownloadItem
        ) : HubItem()

        data class ActiveTransferResult(
            val activeTransfer: ActiveTransfer,
            val progressSnapshot: Int = activeTransfer.progress
        ) : HubItem()

        data class PluginResult(
            val plugin: PluginItem,
            val matchedCommand: String? = null
        ) : HubItem()
    }

    private class HubContentAdapter(
        private val onChatClick: (HubItem.ChatResult) -> Unit,
        private val onPluginClick: (HubItem.PluginResult) -> Unit,
        private val onFileClick: (DownloadItem) -> Unit,
        private val onShareFile: (DownloadItem) -> Unit,
        private val onFileMoreClick: (View, DownloadItem) -> Unit,
        private val onCancelTransfer: (String) -> Unit,
        private val isGrid: () -> Boolean,
        private val totalSpaceBytesProvider: () -> Long
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private var items = listOf<HubItem>()
        private var currentQuery = ""

        companion object {
            const val TYPE_CHAT = 1
            const val TYPE_FILE = 2
            const val TYPE_TRANSFER = 3
            const val TYPE_HEADER = 4
            const val TYPE_STORAGE = 5
            const val TYPE_RECENT = 6
            const val TYPE_PERMISSION = 7
            const val TYPE_FILE_GRID = 8
            const val TYPE_UPDATE_CARD = 9
            const val TYPE_PLUGIN = 10
        }

        fun snapshotItems(): List<HubItem> = items

        fun calculateDiff(oldItems: List<HubItem>, newItems: List<HubItem>): DiffUtil.DiffResult {
            return DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize() = oldItems.size
                override fun getNewListSize() = newItems.size

                override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                    val oldItem = oldItems[oldItemPosition]
                    val newItem = newItems[newItemPosition]
                    if (oldItem::class != newItem::class) return false
                    return when {
                        oldItem is HubItem.ChatResult && newItem is HubItem.ChatResult ->
                            oldItem.targetUsername == newItem.targetUsername &&
                                oldItem.deviceAddress == newItem.deviceAddress &&
                                oldItem.matchedMessageId == newItem.matchedMessageId
                        oldItem is HubItem.PluginResult && newItem is HubItem.PluginResult ->
                            oldItem.plugin.id == newItem.plugin.id && oldItem.matchedCommand == newItem.matchedCommand
                        oldItem is HubItem.FileResult && newItem is HubItem.FileResult ->
                            oldItem.downloadItem.id == newItem.downloadItem.id
                        oldItem is HubItem.ActiveTransferResult && newItem is HubItem.ActiveTransferResult ->
                            oldItem.activeTransfer.id == newItem.activeTransfer.id
                        oldItem is HubItem.UpdateBannerItem && newItem is HubItem.UpdateBannerItem -> true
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
                    return when {
                        oldItem is HubItem.ChatResult && newItem is HubItem.ChatResult -> oldItem == newItem
                        oldItem is HubItem.PluginResult && newItem is HubItem.PluginResult -> oldItem == newItem
                        oldItem is HubItem.FileResult && newItem is HubItem.FileResult -> oldItem == newItem
                        oldItem is HubItem.ActiveTransferResult && newItem is HubItem.ActiveTransferResult ->
                            oldItem.progressSnapshot == newItem.progressSnapshot &&
                                oldItem.activeTransfer.fileName == newItem.activeTransfer.fileName &&
                                oldItem.activeTransfer.fileSize == newItem.activeTransfer.fileSize &&
                                oldItem.activeTransfer.isSending == newItem.activeTransfer.isSending &&
                                oldItem.activeTransfer.sourceName == newItem.activeTransfer.sourceName
                        oldItem is HubItem.UpdateBannerItem && newItem is HubItem.UpdateBannerItem ->
                            oldItem.state == newItem.state
                        oldItem is HubItem.SectionHeader && newItem is HubItem.SectionHeader ->
                            oldItem.title == newItem.title && oldItem.actionText == newItem.actionText
                        oldItem is HubItem.StorageSummary && newItem is HubItem.StorageSummary ->
                            oldItem.totalSize == newItem.totalSize && oldItem.fileCount == newItem.fileCount
                        oldItem is HubItem.RecentSearches && newItem is HubItem.RecentSearches ->
                            oldItem.queries == newItem.queries
                        oldItem is HubItem.PermissionBanner && newItem is HubItem.PermissionBanner -> true
                        else -> false
                    }
                }
            })
        }

        fun applyDiff(newItems: List<HubItem>, query: String, diffResult: DiffUtil.DiffResult) {
            items = newItems
            currentQuery = query
            diffResult.dispatchUpdatesTo(this)
        }

        override fun getItemViewType(position: Int): Int {
            return when (items[position]) {
                is HubItem.ChatResult -> TYPE_CHAT
                is HubItem.PluginResult -> TYPE_PLUGIN
                is HubItem.FileResult -> if (isGrid()) TYPE_FILE_GRID else TYPE_FILE
                is HubItem.ActiveTransferResult -> TYPE_TRANSFER
                is HubItem.SectionHeader -> TYPE_HEADER
                is HubItem.StorageSummary -> TYPE_STORAGE
                is HubItem.RecentSearches -> TYPE_RECENT
                is HubItem.PermissionBanner -> TYPE_PERMISSION
                is HubItem.UpdateBannerItem -> TYPE_UPDATE_CARD
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return when (viewType) {
                TYPE_CHAT -> ChatViewHolder(inflater.inflate(R.layout.item_global_search_result, parent, false))
                TYPE_PLUGIN -> PluginViewHolder(inflater.inflate(R.layout.item_global_search_result, parent, false))
                TYPE_TRANSFER -> TransferViewHolder(inflater.inflate(R.layout.item_active_transfer, parent, false))
                TYPE_HEADER -> HeaderViewHolder(inflater.inflate(R.layout.item_hub_section_header, parent, false))
                TYPE_STORAGE -> StorageViewHolder(inflater.inflate(R.layout.item_hub_storage_summary, parent, false), totalSpaceBytesProvider)
                TYPE_RECENT -> RecentViewHolder(inflater.inflate(R.layout.item_hub_recent_searches, parent, false))
                TYPE_PERMISSION -> PermissionViewHolder(inflater.inflate(R.layout.item_hub_permission_banner, parent, false))
                TYPE_UPDATE_CARD -> UpdateBannerViewHolder(inflater.inflate(R.layout.item_hub_update_card, parent, false))
                TYPE_FILE_GRID -> FileViewHolder(inflater.inflate(R.layout.item_download_file_grid, parent, false))
                else -> FileViewHolder(inflater.inflate(R.layout.item_download_file, parent, false))
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val item = items[position]) {
                is HubItem.ChatResult -> (holder as ChatViewHolder).bind(item, currentQuery, onChatClick)
                is HubItem.PluginResult -> (holder as PluginViewHolder).bind(item, onPluginClick)
                is HubItem.FileResult -> (holder as FileViewHolder).bind(item.downloadItem, onFileClick, onShareFile, onFileMoreClick)
                is HubItem.ActiveTransferResult -> (holder as TransferViewHolder).bind(item, onCancelTransfer)
                is HubItem.SectionHeader -> (holder as HeaderViewHolder).bind(item)
                is HubItem.StorageSummary -> (holder as StorageViewHolder).bind(item)
                is HubItem.RecentSearches -> (holder as RecentViewHolder).bind(item)
                is HubItem.PermissionBanner -> (holder as PermissionViewHolder).bind(item)
                is HubItem.UpdateBannerItem -> (holder as UpdateBannerViewHolder).bind(item)
            }
        }

        override fun getItemCount(): Int = items.size

        override fun onViewDetachedFromWindow(holder: RecyclerView.ViewHolder) {
            super.onViewDetachedFromWindow(holder)
            holder.itemView.findViewById<AvatarFrameLayout>(R.id.avatarFrameResult)?.let {
                AvatarFrameHelper.stopFrameRotation(it)
            }
        }

        override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
            super.onViewRecycled(holder)
            holder.itemView.findViewById<AvatarFrameLayout>(R.id.avatarFrameResult)?.let {
                AvatarFrameHelper.stopFrameRotation(it)
            }
        }

        class PluginViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val avatarFrame: AvatarFrameLayout? = itemView.findViewById(R.id.avatarFrameResult)
            private val ivAvatar: ImageView = itemView.findViewById(R.id.ivResultAvatar)
            private val tvTitle: TextView = itemView.findViewById(R.id.tvResultTitle)
            private val tvBadge: TextView = itemView.findViewById(R.id.tvResultBadge)
            private val tvTime: TextView = itemView.findViewById(R.id.tvResultTime)
            private val tvSnippet: TextView = itemView.findViewById(R.id.tvResultSnippet)

            fun bind(item: HubItem.PluginResult, onClick: (HubItem.PluginResult) -> Unit) {
                val context = itemView.context
                val accentColor = ColorAccentManager.getCurrentAccentColor(context)
                avatarFrame?.let {
                    AvatarFrameHelper.applyPeerAvatarFrame(it, context, AvatarFrameHelper.DEFAULT_FRAME_KEY, 1.5f)
                }
                tvTitle.text = item.matchedCommand ?: item.plugin.effectiveTitle()
                tvBadge.visibility = View.VISIBLE
                tvBadge.text = item.plugin.shortBadgeLabel()
                tvTime.text = item.plugin.engineDisplayLabel()
                tvSnippet.text = item.plugin.description.ifBlank { item.plugin.name }
                ivAvatar.setImageResource(R.drawable.ic_extension)
                ivAvatar.imageTintList = ColorStateList.valueOf(accentColor)
                itemView.setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick(item)
                }
            }
        }

        class ChatViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val avatarFrame: AvatarFrameLayout? = itemView.findViewById(R.id.avatarFrameResult)
            private val ivAvatar: ImageView = itemView.findViewById(R.id.ivResultAvatar)
            private val tvTitle: TextView = itemView.findViewById(R.id.tvResultTitle)
            private val tvBadge: TextView = itemView.findViewById(R.id.tvResultBadge)
            private val tvTime: TextView = itemView.findViewById(R.id.tvResultTime)
            private val tvSnippet: TextView = itemView.findViewById(R.id.tvResultSnippet)

            fun bind(item: HubItem.ChatResult, query: String, onClick: (HubItem.ChatResult) -> Unit) {
                val context = itemView.context
                val isDesktop = AvatarManager.isDesktopContact(context, item.targetUsername, item.deviceAddress)
                val cleanTitle = item.title.replace("💻", "").trim()
                val accentColor = ColorAccentManager.getCurrentAccentColor(context)
                ivAvatar.imageTintList = null

                tvTitle.text = AvatarManager.formatNameWithDesktopIcon(context, cleanTitle, isDesktop, accentColor)
                tvTime.text = item.time

                if (!item.badgeLabel.isNullOrEmpty()) {
                    tvBadge.visibility = View.VISIBLE
                    tvBadge.text = item.badgeLabel
                } else {
                    tvBadge.visibility = View.GONE
                }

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

                val isSystem = item.targetUsername.equals("ai_prime_chat", ignoreCase = true) ||
                    item.deviceAddress.equals("ai_prime_chat", ignoreCase = true) ||
                    item.targetUsername.equals("notes_chat_item", ignoreCase = true) ||
                    item.deviceAddress.equals("notes_chat_item", ignoreCase = true) ||
                    item.targetUsername.equals("Заметки", ignoreCase = true)
                val peerFrameKey = if (isSystem) {
                    AvatarFrameHelper.DEFAULT_FRAME_KEY
                } else {
                    AccountManager.getPeerAvatarFrame(context, item.targetUsername, item.deviceAddress)
                }
                avatarFrame?.let {
                    AvatarFrameHelper.applyPeerAvatarFrame(it, context, peerFrameKey, 1.5f)
                }

                val avatarToLoad = item.avatarUri ?: AvatarManager.getContactAvatarUriOrFile(context, item.targetUsername, item.title, item.deviceAddress)
                if (peerFrameKey != AvatarFrameHelper.DEFAULT_FRAME_KEY) {
                    val sizePx = (44 * context.resources.displayMetrics.density).toInt()
                    AvatarFrameHelper.loadFullBleedAvatar(context, avatarToLoad, ivAvatar, cleanTitle, sizePx)
                } else if (!avatarToLoad.isNullOrEmpty()) {
                    loadAvatarIntoView(context, avatarToLoad, ivAvatar, item.title)
                } else {
                    if (ivAvatar is com.google.android.material.imageview.ShapeableImageView) {
                        val radiusPx = getAvatarCornerRadiusPx(context, (44 * context.resources.displayMetrics.density).toInt()).toFloat()
                        ivAvatar.shapeAppearanceModel = ivAvatar.shapeAppearanceModel.toBuilder()
                            .setAllCornerSizes(radiusPx)
                            .build()
                    }
                    ivAvatar.setImageResource(R.drawable.ic_person)
                }

                itemView.setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick(item)
                }
            }
        }

        class FileViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val layoutIconHolder: View? = itemView.findViewById(R.id.layoutIconHolder)
            private val tvFileName: TextView? = itemView.findViewById(R.id.tvFileName)
            private val tvFileMeta: TextView? = itemView.findViewById(R.id.tvFileMeta)
            private val tvSourceBadge: TextView? = itemView.findViewById(R.id.tvSourceBadge)
            private val ivFileIcon: ImageView? = itemView.findViewById(R.id.ivFileIcon)
            private val ivFileThumbnail: ImageView? = itemView.findViewById(R.id.ivFileThumbnail)
            private val btnOpenFile: MaterialButton? = itemView.findViewById(R.id.btnOpenFile)
            private val btnShareFile: ImageButton? = itemView.findViewById(R.id.btnShareFile)
            private val btnMore: ImageButton? = itemView.findViewById(R.id.btnMore)

            fun bind(
                item: DownloadItem,
                onClick: (DownloadItem) -> Unit,
                onShare: (DownloadItem) -> Unit,
                onMore: (View, DownloadItem) -> Unit
            ) {
                val context = itemView.context
                val accentColor = ColorAccentManager.getCurrentAccentColor(context)
                val isDark = SettingsSupport.isDarkThemeActive(context)

                layoutIconHolder?.clipToOutline = true
                tvFileName?.text = item.fileName
                tvFileMeta?.text = "${DownloadsManager.formatFileSize(item.fileSize)} • ${DownloadsManager.formatDate(item.timestamp)}"
                tvSourceBadge?.text = item.sourceName

                val lowerName = item.fileName.lowercase(Locale.ROOT)
                val isMedia = item.mimeType.startsWith("image/") || item.mimeType.startsWith("video/")
                val iconRes = when {
                    item.mimeType.startsWith("audio/") -> R.drawable.ic_music
                    lowerName.endsWith(".apk") || item.sourceType == DownloadSourceType.UPDATE -> R.drawable.ic_download
                    item.mimeType.startsWith("video/") -> R.drawable.ic_video
                    item.mimeType.startsWith("image/") -> R.drawable.ic_photo
                    else -> R.drawable.ic_file
                }
                ivFileIcon?.setImageResource(iconRes)
                ivFileIcon?.imageTintList = ColorStateList.valueOf(accentColor)

                val thumbView = ivFileThumbnail
                val file = File(item.filePath)
                if (thumbView != null && isMedia && file.exists()) {
                    thumbView.visibility = View.VISIBLE
                    ivFileIcon?.visibility = View.GONE
                    Glide.with(context)
                        .load(file)
                        .centerCrop()
                        .listener(object : RequestListener<Drawable> {
                            override fun onLoadFailed(
                                e: GlideException?,
                                model: Any?,
                                target: Target<Drawable>,
                                isFirstResource: Boolean
                            ): Boolean {
                                thumbView.visibility = View.GONE
                                ivFileIcon?.visibility = View.VISIBLE
                                return false
                            }

                            override fun onResourceReady(
                                resource: Drawable,
                                model: Any,
                                target: Target<Drawable>,
                                dataSource: DataSource,
                                isFirstResource: Boolean
                            ): Boolean {
                                thumbView.visibility = View.VISIBLE
                                ivFileIcon?.visibility = View.GONE
                                return false
                            }
                        })
                        .into(thumbView)
                } else {
                    if (thumbView != null) {
                        Glide.with(context).clear(thumbView)
                        thumbView.visibility = View.GONE
                    }
                    ivFileIcon?.visibility = View.VISIBLE
                }

                btnOpenFile?.let { openBtn ->
                    openBtn.backgroundTintList = ColorStateList.valueOf(
                        ColorUtils.setAlphaComponent(accentColor, if (isDark) 44 else 24)
                    )
                    openBtn.setTextColor(accentColor)
                    openBtn.setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onClick(item)
                    }
                }

                btnShareFile?.apply {
                    visibility = View.VISIBLE
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onShare(item)
                    }
                }

                btnMore?.apply {
                    visibility = View.VISIBLE
                    setImageResource(R.drawable.ic_more_vert)
                    imageTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.prime_text_secondary))
                    contentDescription = context.getString(R.string.hub_action_more)
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onMore(it, item)
                    }
                }

                itemView.setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick(item)
                }
            }
        }

        class TransferViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val ivTransferIcon: ImageView = itemView.findViewById(R.id.ivTransferIcon)
            private val tvTransferFileName: TextView = itemView.findViewById(R.id.tvTransferFileName)
            private val tvTransferSource: TextView = itemView.findViewById(R.id.tvTransferSource)
            private val tvTransferPercent: TextView = itemView.findViewById(R.id.tvTransferPercent)
            private val btnCancelActiveTransfer: MaterialButton = itemView.findViewById(R.id.btnCancelActiveTransfer)
            private val pbTransferProgress: ProgressBar = itemView.findViewById(R.id.pbTransferProgress)

            fun bind(result: HubItem.ActiveTransferResult, onCancel: (String) -> Unit) {
                val context = itemView.context
                val item = result.activeTransfer
                val progress = result.progressSnapshot.coerceIn(0, 100)
                val accentColor = ColorAccentManager.getCurrentAccentColor(context)

                ivTransferIcon.setImageResource(R.drawable.ic_download)
                ivTransferIcon.imageTintList = ColorStateList.valueOf(accentColor)

                tvTransferFileName.text = item.fileName
                val isUnknownTotal = !item.isSending && progress == 0
                val statusText = when {
                    item.isSending -> context.getString(R.string.hub_transfer_sending, progress)
                    isUnknownTotal && item.fileSize > 0L -> "Загрузка"
                    else -> context.getString(R.string.hub_transfer_downloading, progress)
                }
                val sizeSuffix = if (item.fileSize > 0L) " • ${DownloadsManager.formatFileSize(item.fileSize)}" else ""
                tvTransferPercent.text = "$statusText$sizeSuffix"
                tvTransferSource.text = item.sourceName

                pbTransferProgress.isIndeterminate = isUnknownTotal
                val allowAnim = !PrimeTransitions.areAnimationsDisabled(context)
                if (allowAnim) {
                    pbTransferProgress.setProgress(progress, true)
                } else {
                    pbTransferProgress.progress = progress
                }
                pbTransferProgress.progressTintList = ColorStateList.valueOf(accentColor)
                pbTransferProgress.indeterminateTintList = ColorStateList.valueOf(accentColor)

                btnCancelActiveTransfer.setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onCancel(item.id)
                }
            }
        }

        class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val tvTitle: TextView = itemView.findViewById(R.id.tvSectionTitle)
            private val tvAction: TextView = itemView.findViewById(R.id.tvSectionAction)

            fun bind(item: HubItem.SectionHeader) {
                val accentColor = ColorAccentManager.getCurrentAccentColor(itemView.context)
                tvTitle.text = item.title
                if (item.actionText != null) {
                    tvAction.visibility = View.VISIBLE
                    tvAction.text = item.actionText
                    tvAction.setTextColor(accentColor)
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

        class StorageViewHolder(
            itemView: View,
            private val totalSpaceBytesProvider: () -> Long
        ) : RecyclerView.ViewHolder(itemView) {
            private val tvDetails: TextView = itemView.findViewById(R.id.tvStorageDetails)
            private val pbBar: ProgressBar = itemView.findViewById(R.id.pbStorageBar)
            private val btnClear: TextView = itemView.findViewById(R.id.btnClearDownloads)

            fun bind(item: HubItem.StorageSummary) {
                val context = itemView.context
                val accentColor = ColorAccentManager.getCurrentAccentColor(context)
                tvDetails.text = context.getString(
                    R.string.hub_storage_summary_format,
                    DownloadsManager.formatFileSize(item.totalSize),
                    item.fileCount
                )

                val totalSpace = totalSpaceBytesProvider()
                val progress = if (totalSpace > 0) ((item.totalSize.toDouble() / totalSpace) * 100).toInt() else 0
                pbBar.progress = progress.coerceIn(2, 100)
                pbBar.progressTintList = ColorStateList.valueOf(accentColor)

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
                val isDark = SettingsSupport.isDarkThemeActive(context)
                val primaryText = ContextCompat.getColor(context, R.color.prime_text_primary)
                val chipFillColor = ColorUtils.setAlphaComponent(primaryText, if (isDark) 20 else 12)
                val dangerText = ContextCompat.getColor(context, R.color.prime_danger)

                for (query in item.queries) {
                    val chip = MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                        text = query
                        textSize = 12f
                        isAllCaps = false
                        cornerRadius = (16 * density).toInt()
                        insetTop = 0
                        insetBottom = 0
                        minWidth = 0
                        minimumWidth = 0
                        setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            (36 * density).toInt()
                        ).apply {
                            marginEnd = (8 * density).toInt()
                        }
                        setTextColor(primaryText)
                        backgroundTintList = ColorStateList.valueOf(chipFillColor)
                        strokeWidth = 0
                        setOnClickListener {
                            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            item.onQueryClick(query)
                        }
                    }
                    llQueries.addView(chip)
                }

                val clearBtn = MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = context.getString(R.string.hub_action_clear)
                    textSize = 12f
                    isAllCaps = false
                    cornerRadius = (16 * density).toInt()
                    insetTop = 0
                    insetBottom = 0
                    minWidth = 0
                    minimumWidth = 0
                    setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        (36 * density).toInt()
                    ).apply {
                        marginEnd = (8 * density).toInt()
                    }
                    setTextColor(dangerText)
                    backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
                    strokeWidth = 0
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        item.onClearClick()
                    }
                }
                llQueries.addView(clearBtn)
            }
        }

        class PermissionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val btnGrant: MaterialButton = itemView.findViewById(R.id.btnGrantApkPerm)

            fun bind(item: HubItem.PermissionBanner) {
                val context = itemView.context
                val accentColor = ColorAccentManager.getCurrentAccentColor(context)
                val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
                btnGrant.backgroundTintList = ColorStateList.valueOf(accentColor)
                btnGrant.setTextColor(onAccent)
                btnGrant.setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    item.onActionClick()
                }
            }
        }

        class UpdateBannerViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val ivIcon: ImageView = itemView.findViewById(R.id.ivUpdateCardIcon)
            private val tvTitle: TextView = itemView.findViewById(R.id.tvUpdateCardTitle)
            private val tvStatus: TextView = itemView.findViewById(R.id.tvUpdateCardStatus)
            private val btnDismiss: ImageButton = itemView.findViewById(R.id.btnUpdateCardDismiss)
            private val pbProgress: WavyLinearProgressView = itemView.findViewById(R.id.pbUpdateCardProgress)
            private val svNotes: androidx.core.widget.NestedScrollView = itemView.findViewById(R.id.svUpdateCardNotes)
            private val tvNotes: TextView = itemView.findViewById(R.id.tvUpdateCardNotes)
            private val btnPrimary: MaterialButton = itemView.findViewById(R.id.btnUpdateCardPrimary)
            private val btnSecondary: MaterialButton = itemView.findViewById(R.id.btnUpdateCardSecondary)
            private var notesExpanded = false

            fun bind(item: HubItem.UpdateBannerItem) {
                val context = itemView.context
                val state = item.state
                val density = context.resources.displayMetrics.density
                val accentColor = ColorAccentManager.getCurrentAccentColor(context)
                val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
                val dangerColor = ContextCompat.getColor(context, R.color.prime_danger)
                val primaryText = ContextCompat.getColor(context, R.color.prime_text_primary)
                val strokeColor = ContextCompat.getColor(context, R.color.chat_island_stroke)
                val previewNotesHeight = (84f * density).toInt()

                tvTitle.text = context.getString(R.string.update_hub_title_format, state.version)
                if (state.phase != UpdateChecker.UpdatePhase.AVAILABLE) {
                    notesExpanded = false
                    svNotes.visibility = View.GONE
                }

                when (state.phase) {
                    UpdateChecker.UpdatePhase.AVAILABLE -> {
                        tvTitle.text = context.getString(R.string.update_available_title_format, state.version)
                        ivIcon.setImageResource(R.drawable.ic_download)
                        ivIcon.imageTintList = ColorStateList.valueOf(accentColor)
                        // Hide the short duplicate summary line under "Доступно обновление".
                        tvStatus.visibility = View.GONE

                        val defaultNotes = context.getString(R.string.update_default_notes)
                        tvNotes.text = state.notes.trim().ifEmpty { defaultNotes }
                        svNotes.visibility = View.VISIBLE
                        svNotes.layoutParams = svNotes.layoutParams.apply {
                            height = if (notesExpanded) ViewGroup.LayoutParams.WRAP_CONTENT else previewNotesHeight
                        }
                        if (notesExpanded) {
                            val maxExpanded = (context.resources.displayMetrics.heightPixels * 0.34f).toInt()
                            svNotes.post {
                                if (svNotes.height > maxExpanded) {
                                    svNotes.layoutParams = svNotes.layoutParams.apply { height = maxExpanded }
                                }
                            }
                        }

                        pbProgress.visibility = View.GONE
                        pbProgress.isWaveActive = false
                        btnDismiss.visibility = View.VISIBLE

                        btnPrimary.text = context.getString(R.string.update_hub_btn_update)
                        btnPrimary.backgroundTintList = ColorStateList.valueOf(accentColor)
                        btnPrimary.setTextColor(onAccent)

                        btnSecondary.visibility = View.VISIBLE
                        btnSecondary.text = if (notesExpanded) "Скрыть" else "Еще"
                        btnSecondary.setTextColor(primaryText)
                        btnSecondary.strokeColor = ColorStateList.valueOf(strokeColor)
                    }
                    UpdateChecker.UpdatePhase.DOWNLOADING -> {
                        ivIcon.setImageResource(R.drawable.ic_download)
                        ivIcon.imageTintList = ColorStateList.valueOf(accentColor)
                        tvStatus.visibility = View.VISIBLE
                        tvStatus.text = when {
                            state.totalBytes > 0L -> {
                                val pct = state.progress.coerceIn(0, 100)
                                val dlText = DownloadsManager.formatFileSize(state.downloadedBytes)
                                val totText = DownloadsManager.formatFileSize(state.totalBytes)
                                "Загрузка $pct% ($dlText / $totText)"
                            }
                            state.downloadedBytes > 0L -> {
                                val dlText = DownloadsManager.formatFileSize(state.downloadedBytes)
                                "Загрузка ($dlText)"
                            }
                            else -> "Подготовка загрузки…"
                        }
                        pbProgress.visibility = View.VISIBLE
                        pbProgress.isIndeterminate = state.totalBytes <= 0L
                        pbProgress.progress = state.progress.coerceIn(0, 100)
                        pbProgress.progressTintList = ColorStateList.valueOf(accentColor)
                        pbProgress.isWaveActive = true

                        btnDismiss.visibility = View.VISIBLE
                        btnPrimary.text = "Остановить"
                        btnPrimary.backgroundTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(dangerColor, 28))
                        btnPrimary.setTextColor(dangerColor)

                        // Mirrors are selected automatically; no manual mirrors button.
                        btnSecondary.visibility = View.GONE
                    }
                    UpdateChecker.UpdatePhase.WAITING_PERMISSION -> {
                        ivIcon.setImageResource(R.drawable.ic_download)
                        ivIcon.imageTintList = ColorStateList.valueOf(accentColor)
                        tvStatus.visibility = View.VISIBLE
                        tvStatus.text = context.getString(R.string.update_hub_status_permission)
                        pbProgress.visibility = View.GONE
                        pbProgress.isWaveActive = false
                        btnDismiss.visibility = View.VISIBLE

                        btnPrimary.text = context.getString(R.string.update_hub_btn_allow)
                        btnPrimary.backgroundTintList = ColorStateList.valueOf(accentColor)
                        btnPrimary.setTextColor(onAccent)

                        btnSecondary.visibility = View.VISIBLE
                        btnSecondary.text = context.getString(R.string.action_cancel)
                        btnSecondary.setTextColor(primaryText)
                        btnSecondary.strokeColor = ColorStateList.valueOf(strokeColor)
                    }
                    UpdateChecker.UpdatePhase.READY_TO_INSTALL -> {
                        ivIcon.setImageResource(R.drawable.ic_done)
                        ivIcon.imageTintList = ColorStateList.valueOf(accentColor)
                        val sizeText = DownloadsManager.formatFileSize(state.totalBytes)
                        tvStatus.visibility = View.VISIBLE
                        tvStatus.text = "Загружено 100% ($sizeText) · готово к установке"
                        pbProgress.visibility = View.GONE
                        pbProgress.isWaveActive = false
                        btnDismiss.visibility = View.VISIBLE

                        btnPrimary.text = context.getString(R.string.update_hub_btn_install)
                        btnPrimary.backgroundTintList = ColorStateList.valueOf(accentColor)
                        btnPrimary.setTextColor(onAccent)

                        btnSecondary.visibility = View.GONE
                    }
                    UpdateChecker.UpdatePhase.FAILED -> {
                        ivIcon.setImageResource(R.drawable.ic_error)
                        ivIcon.imageTintList = ColorStateList.valueOf(dangerColor)
                        tvStatus.visibility = View.VISIBLE
                        tvStatus.text = state.errorMessage?.takeIf { it.isNotBlank() }
                            ?: context.getString(R.string.update_hub_status_failed)
                        pbProgress.visibility = View.GONE
                        pbProgress.isWaveActive = false
                        btnDismiss.visibility = View.VISIBLE

                        btnPrimary.text = context.getString(R.string.update_hub_btn_retry)
                        btnPrimary.backgroundTintList = ColorStateList.valueOf(accentColor)
                        btnPrimary.setTextColor(onAccent)

                        btnSecondary.visibility = View.GONE
                    }
                    UpdateChecker.UpdatePhase.IDLE -> {}
                }

                btnPrimary.setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    item.onPrimaryAction()
                }
                btnSecondary.setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    if (state.phase == UpdateChecker.UpdatePhase.AVAILABLE) {
                        notesExpanded = !notesExpanded
                        btnSecondary.text = if (notesExpanded) "Скрыть" else "Еще"
                        val startH = svNotes.height.takeIf { h -> h > 0 } ?: previewNotesHeight
                        val targetH = if (notesExpanded) {
                            val availW = (svNotes.width - svNotes.paddingLeft - svNotes.paddingRight).coerceAtLeast(1)
                            tvNotes.measure(
                                View.MeasureSpec.makeMeasureSpec(availW, View.MeasureSpec.EXACTLY),
                                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                            )
                            val maxExpanded = (context.resources.displayMetrics.heightPixels * 0.34f).toInt()
                            val measuredTotal = tvNotes.measuredHeight + svNotes.paddingTop + svNotes.paddingBottom
                            measuredTotal.coerceIn(previewNotesHeight, maxExpanded)
                        } else {
                            previewNotesHeight
                        }
                        if (PrimeTransitions.areAnimationsDisabled(context) || startH == targetH) {
                            svNotes.layoutParams = svNotes.layoutParams.apply { height = targetH }
                        } else {
                            android.animation.ValueAnimator.ofInt(startH, targetH).apply {
                                duration = 220L
                                interpolator = androidx.interpolator.view.animation.FastOutSlowInInterpolator()
                                addUpdateListener { anim ->
                                    svNotes.layoutParams = svNotes.layoutParams.apply {
                                        height = anim.animatedValue as Int
                                    }
                                }
                                start()
                            }
                        }
                    } else {
                        item.onSecondaryAction()
                    }
                }
                btnDismiss.setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    item.onDismiss()
                }
            }
        }
    }
}
