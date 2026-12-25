package com.messenger.prime

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.net.Uri
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.messenger.prime.databinding.ActivityAiChatBinding
import eightbitlab.com.blurview.BlurView
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AiChatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAiChatBinding
    private val messages = mutableListOf<AiMessage>()
    private lateinit var adapter: AiMessagesAdapter
    private val typewriterHandler = Handler(Looper.getMainLooper())

    private var activeSession: AiChatSession? = null
    private var currentModelConfig: AiModelConfig = AiModelConfig("Gemini", "gemini-1.5-flash", "https://generativelanguage.googleapis.com", 1048576)

    private val wallpaperReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == WallpaperManager.ACTION_WALLPAPER_CHANGED) {
                WallpaperManager.applyToView(binding.ivAiChatWallpaper)
            } else if (
                intent?.action == ChatBubbleStyleManager.ACTION_BUBBLE_RADIUS_CHANGED ||
                intent?.action == ChatBubbleStyleManager.ACTION_BUBBLE_STYLE_CHANGED
            ) {
                ChatBubbleStyleManager.clearCache()
                if (::adapter.isInitialized && adapter.itemCount > 0) {
                    adapter.notifyItemRangeChanged(0, adapter.itemCount)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityAiChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Window & Transitions
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        SplitDividerManager.attach(this, isPrimaryPane = false)
        WallpaperManager.applyToView(binding.ivAiChatWallpaper)

        // Setup Insets, Fog, Blur & Listeners
        setupSystemBarInsets()
        setupBlurViews()
        setupListeners()
        setupRecyclerView()
        updateEmbeddedNavigationIcon()

        // Material UI Color Accent Application
        applyAccentToChatUi()

        // Load or Create Active Chat Session & Auto-Detect Model
        loadActiveSessionOrNew()
        updateHeaderAndStatus("В сети")

        val filter = IntentFilter().apply {
            addAction(WallpaperManager.ACTION_WALLPAPER_CHANGED)
            addAction(ChatBubbleStyleManager.ACTION_BUBBLE_RADIUS_CHANGED)
            addAction(ChatBubbleStyleManager.ACTION_BUBBLE_STYLE_CHANGED)
        }
        ContextCompat.registerReceiver(this, wallpaperReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private var lastAiWidthBucket: Boolean? = null
    private var lastAiHideBottomNav: Boolean? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        updateEmbeddedNavigationIcon()
        val shouldHideNav = shouldHideBottomNavForSplit()
        if (lastAiHideBottomNav != shouldHideNav) {
            lastAiHideBottomNav = shouldHideNav
            setupBottomNav()
        }
        if (::binding.isInitialized) {
            val wideBucket = newConfig.screenWidthDp >= 520
            if (lastAiWidthBucket != null && lastAiWidthBucket != wideBucket && ::adapter.isInitialized) {
                adapter.notifyDataSetChanged()
            }
            lastAiWidthBucket = wideBucket
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        updateEmbeddedNavigationIcon()
        val requestedSessionId = intent.getStringExtra("EXTRA_SESSION_ID")
        if (!requestedSessionId.isNullOrBlank()) {
            val session = AiChatStorage.getSession(this, requestedSessionId)
            if (session != null) {
                switchSession(session)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        updateEmbeddedNavigationIcon()
        setBlurAutoUpdateSafe(binding.blurAiHeaderBack, true)
        setBlurAutoUpdateSafe(binding.blurAiHeaderInfo, true)
        setBlurAutoUpdateSafe(binding.blurAiHeaderHistory, true)
        setBlurAutoUpdateSafe(binding.blurInputContainer, true)
        setBlurAutoUpdateSafe(binding.blurEmptyAiBadge, true)
        applyAccentToChatUi()
    }

    override fun onPause() {
        setBlurAutoUpdateSafe(binding.blurAiHeaderBack, false)
        setBlurAutoUpdateSafe(binding.blurAiHeaderInfo, false)
        setBlurAutoUpdateSafe(binding.blurAiHeaderHistory, false)
        setBlurAutoUpdateSafe(binding.blurInputContainer, false)
        setBlurAutoUpdateSafe(binding.blurEmptyAiBadge, false)
        super.onPause()
    }

    private fun applyAccentToChatUi() {
        if (!::binding.isInitialized) return
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
        binding.btnEmptyCreateChat.backgroundTintList = ColorStateList.valueOf(accentColor)
        binding.btnEmptyCreateChat.setTextColor(onAccent)
        binding.btnEmptyCreateChat.iconTint = ColorStateList.valueOf(onAccent)
        binding.btnAiActionRight.backgroundTintList = ColorStateList.valueOf(accentColor)
        binding.btnAiActionRight.imageTintList = ColorStateList.valueOf(onAccent)
        binding.btnEmptySetupKey.setTextColor(accentColor)
        binding.btnEmptySetupKey.strokeColor = ColorStateList.valueOf(accentColor)
        binding.btnEmptySetupKey.iconTint = ColorStateList.valueOf(accentColor)
        setupBottomNav()
    }

    private fun loadActiveSessionOrNew() {
        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val apiKey = sp.getString("ai_api_key", "") ?: ""
        val savedProvider = sp.getString("ai_provider", "") ?: ""
        val savedModel = sp.getString("ai_model", "") ?: ""
        val customUrl = sp.getString("ai_custom_url", "") ?: ""

        // Auto-detect model & provider by API key
        currentModelConfig = AiModelDetector.detect(apiKey, savedProvider, savedModel, customUrl)

        val requestedSessionId = intent?.getStringExtra("EXTRA_SESSION_ID")
        if (!requestedSessionId.isNullOrBlank()) {
            AiChatStorage.setActiveSessionId(this, requestedSessionId)
        }
        val activeId = AiChatStorage.getActiveSessionId(this)
        var session = if (activeId.isNotBlank()) AiChatStorage.getSession(this, activeId) else null

        if (session == null) {
            val sessions = AiChatStorage.getAllSessions(this)
            if (sessions.isNotEmpty()) {
                session = sessions.first()
                AiChatStorage.setActiveSessionId(this, session.id)
            } else {
                session = AiChatStorage.createNewSession(this, currentModelConfig.model)
            }
        }

        activeSession = session
        messages.clear()
        if (session?.messages?.isEmpty() == true) {
            // Do not insert fake welcome messages anymore. We use the unslopped empty state layout.
            AiChatStorage.saveSession(this, session)
        }
        messages.addAll(session?.messages ?: emptyList())
        adapter.notifyDataSetChanged()
        checkEmptyState()
    }

    private fun switchSession(session: AiChatSession) {
        activeSession = session
        AiChatStorage.setActiveSessionId(this, session.id)
        messages.clear()
        messages.addAll(session.messages)
        adapter.notifyDataSetChanged()
        updateHeaderAndStatus("В сети")
        checkEmptyState()
        if (messages.isNotEmpty()) {
            binding.rvAiMessages.smoothScrollToPosition(messages.size - 1)
        }
    }

    private fun checkEmptyState() {
        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val apiKey = sp.getString("ai_api_key", "") ?: ""

        val hasRealMessages = activeSession != null && activeSession?.messages?.isNotEmpty() == true
        
        val transitionSet = android.transition.TransitionSet()
            .addTransition(android.transition.Fade())
            .addTransition(android.transition.ChangeBounds())
        transitionSet.duration = 200L
        transitionSet.interpolator = androidx.interpolator.view.animation.FastOutSlowInInterpolator()
        android.transition.TransitionManager.beginDelayedTransition(binding.rootAiChatContainer as android.view.ViewGroup, transitionSet)
        
        if (!hasRealMessages) {
            binding.layoutAiEmptyState.visibility = View.VISIBLE
            binding.rvAiMessages.visibility = View.GONE

            val sessions = AiChatStorage.getAllSessions(this)
            if (sessions.isNotEmpty()) {
                binding.btnEmptyCreateChat.visibility = View.GONE
            } else {
                binding.btnEmptyCreateChat.visibility = View.VISIBLE
            }

            if (apiKey.isNotBlank()) {
                binding.btnEmptySetupKey.visibility = View.GONE
            } else {
                binding.btnEmptySetupKey.visibility = View.VISIBLE
            }
        } else {
            binding.layoutAiEmptyState.visibility = View.GONE
            binding.rvAiMessages.visibility = View.VISIBLE
            binding.btnEmptyCreateChat.visibility = View.VISIBLE
            binding.btnEmptySetupKey.visibility = View.VISIBLE
        }
    }

    private fun createAndSwitchNewSession() {
        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val apiKey = sp.getString("ai_api_key", "") ?: ""

        if (apiKey.isBlank()) {
            PrimeNotification.show(this, "Сначала укажите API ключ для создания чата")
            showAiSettingsDialog(highlightError = true)
            return
        }

        val savedProvider = sp.getString("ai_provider", "") ?: ""
        val savedModel = sp.getString("ai_model", "") ?: ""
        val customUrl = sp.getString("ai_custom_url", "") ?: ""
        currentModelConfig = AiModelDetector.detect(apiKey, savedProvider, savedModel, customUrl)

        val newSession = AiChatStorage.createNewSession(this, currentModelConfig.model)
        AiChatStorage.saveSession(this, newSession)

        switchSession(newSession)
    }

    private fun updateHeaderAndStatus(statusText: String) {
        val session = activeSession
        val title = session?.title?.ifBlank { "Prime AI" } ?: "Prime AI"
        binding.tvAiHeaderTitle.text = title

        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val apiKey = sp.getString("ai_api_key", "") ?: ""
        val savedProvider = sp.getString("ai_provider", "") ?: ""
        val savedModel = sp.getString("ai_model", "") ?: ""
        val customUrl = sp.getString("ai_custom_url", "") ?: ""
        currentModelConfig = AiModelDetector.detect(apiKey, savedProvider, savedModel, customUrl)

        val tokens = AiModelDetector.estimateTokens(messages)
        val quotaUsage = AiModelDetector.formatTokenUsage(tokens, currentModelConfig.maxContextTokens)

        val subtitle = if (apiKey.isEmpty()) {
            "Ключ API не настроен • Настройки"
        } else {
            "$statusText • ${currentModelConfig.model} • $quotaUsage"
        }
        binding.tvAiHeaderSubtitle.text = subtitle
    }

    private fun isEmbeddedInSplitPane(): Boolean {
        return try {
            androidx.window.embedding.ActivityEmbeddingController.getInstance(this).isActivityEmbedded(this)
        } catch (_: Exception) {
            false
        }
    }

    private fun shouldHideBottomNavForSplit(): Boolean {
        if (PrimeBottomNavHelper.isTabletDevice(this)) {
            return isEmbeddedInSplitPane()
        }
        return isEmbeddedInSplitPane() || resources.configuration.screenWidthDp >= 600
    }

    private fun updateEmbeddedNavigationIcon() {
        if (!::binding.isInitialized) return
        if (isEmbeddedInSplitPane()) {
            binding.btnAiBack.setImageResource(R.drawable.ic_close)
            binding.btnAiBack.contentDescription = "Закрыть чат"
        } else {
            binding.btnAiBack.setImageResource(R.drawable.ic_arrow_back)
            binding.btnAiBack.contentDescription = getString(R.string.action_back)
        }
    }

    @Suppress("DiscouragedApi")
    private fun getFallbackStatusBarHeight(): Int {
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else (32 * resources.displayMetrics.density).toInt()
    }

    private fun setupSystemBarInsets() {
        val density = resources.displayMetrics.density
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        binding.vTopFog.background = null
        binding.vTopFog.visibility = View.GONE
        binding.vBottomFog.background = null
        binding.vBottomFog.visibility = View.GONE

        val fallbackTop = getFallbackStatusBarHeight()
        (binding.topHeaderBar.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
            lp.topMargin = fallbackTop + (8 * density).toInt()
            binding.topHeaderBar.layoutParams = lp
        }
        binding.rvAiMessages.setPadding(
            binding.rvAiMessages.paddingLeft,
            fallbackTop + (72 * density).toInt(),
            binding.rvAiMessages.paddingRight,
            binding.rvAiMessages.paddingBottom
        )

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootAiChatContainer) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
            val isImeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())

            binding.rootAiChatContainer.setPadding(cutout.left, 0, cutout.right, 0)

            val topInset = maxOf(systemBars.top, cutout.top).takeIf { it > 0 } ?: fallbackTop
            val navBottomInset = maxOf(systemBars.bottom, cutout.bottom)
            val bottomInset = if (isImeVisible) imeInsets.bottom else navBottomInset

            val navView = findViewById<View>(R.id.blurBottomNav)
            val navShouldBeEnabled = PrimeBottomNavHelper.isBottomBarEnabled(
                this,
                hideOnTabletOrEmbedded = shouldHideBottomNavForSplit()
            )
            PrimeBottomNavHelper.updateForIme(navView, isImeVisible, navShouldBeEnabled)

            val isRail = navView != null && navShouldBeEnabled && PrimeBottomNavHelper.isRailMode(navView)
            val railClearance = if (isRail) PrimeBottomNavHelper.getRailClearancePx(navView) else 0
            val navHeight = if (navView != null && navShouldBeEnabled && !isImeVisible && !isRail) {
                (68 * density).toInt()
            } else {
                0
            }

            if (navView != null && navShouldBeEnabled && (isRail || !isImeVisible)) {
                PrimeBottomNavHelper.applyWindowInsetsMargins(navView, systemBars, cutout, parentAlreadyAppliesCutout = true)
            }

            val availableWidthPx = (resources.displayMetrics.widthPixels - cutout.left - cutout.right - railClearance).coerceAtLeast(0)
            val maxContentWidthPx = (760 * density).toInt()
            val extraSidePaddingPx = if (availableWidthPx > maxContentWidthPx) {
                (availableWidthPx - maxContentWidthPx) / 2
            } else {
                0
            }
            val leftOffsetPx = railClearance + extraSidePaddingPx

            val baseHeaderPaddingPx = (16 * density).toInt()
            binding.topHeaderBar.setPadding(
                baseHeaderPaddingPx + leftOffsetPx,
                binding.topHeaderBar.paddingTop,
                baseHeaderPaddingPx + extraSidePaddingPx,
                binding.topHeaderBar.paddingBottom
            )

            val topLp = binding.topHeaderBar.layoutParams as? ViewGroup.MarginLayoutParams
            val targetTopMargin = topInset + (8 * density).toInt()
            if (topLp != null && topLp.topMargin != targetTopMargin) {
                topLp.topMargin = targetTopMargin
                binding.topHeaderBar.layoutParams = topLp
            }

            val topFogLp = binding.vTopFog.layoutParams
            if (topFogLp != null) {
                topFogLp.height = topInset + (130 * density).toInt()
                binding.vTopFog.layoutParams = topFogLp
            }

            val bottomFogLp = binding.vBottomFog.layoutParams
            if (bottomFogLp != null) {
                bottomFogLp.height = bottomInset + navHeight + (82 * density).toInt()
                binding.vBottomFog.layoutParams = bottomFogLp
            }

            val bottomLp = binding.bottomInputPanel.layoutParams as? ViewGroup.MarginLayoutParams
            val targetBottomMargin = bottomInset + navHeight + (12 * density).toInt()
            val targetBottomLeftMargin = (16 * density).toInt() + leftOffsetPx
            val targetBottomRightMargin = (16 * density).toInt() + extraSidePaddingPx
            if (bottomLp != null && (bottomLp.bottomMargin != targetBottomMargin || bottomLp.leftMargin != targetBottomLeftMargin || bottomLp.rightMargin != targetBottomRightMargin)) {
                bottomLp.bottomMargin = targetBottomMargin
                bottomLp.leftMargin = targetBottomLeftMargin
                bottomLp.rightMargin = targetBottomRightMargin
                binding.bottomInputPanel.layoutParams = bottomLp
            }

            val topPadding = topInset + (72 * density).toInt()
            val bottomPadding = bottomInset + navHeight + (75 * density).toInt()
            binding.rvAiMessages.setPadding(
                leftOffsetPx,
                topPadding,
                extraSidePaddingPx,
                bottomPadding
            )

            val emptySideBase = (32 * density).toInt()
            binding.layoutAiEmptyState.setPadding(
                emptySideBase + leftOffsetPx,
                binding.layoutAiEmptyState.paddingTop,
                emptySideBase + extraSidePaddingPx,
                binding.layoutAiEmptyState.paddingBottom
            )

            if (isImeVisible && messages.isNotEmpty()) {
                binding.rvAiMessages.post {
                    binding.rvAiMessages.smoothScrollToPosition(messages.size - 1)
                }
            }

            insets
        }
        ViewCompat.requestApplyInsets(binding.rootAiChatContainer)
    }

    private fun setupBlurViews() {
        val overlayColor = com.messenger.prime.getDefaultBlurOverlayColor(this)
        val targetRoot = window.decorView.findViewById<ViewGroup>(android.R.id.content) ?: (window.decorView as ViewGroup)
        val windowBg = window.decorView.background
        binding.blurAiHeaderBack.setupBlur(targetRoot, 18f, overlayColor, windowBg)
        binding.blurAiHeaderInfo.setupBlur(targetRoot, 18f, overlayColor, windowBg)
        binding.blurAiHeaderHistory.setupBlur(targetRoot, 18f, overlayColor, windowBg)
        binding.blurInputContainer.setupBlur(targetRoot, 18f, overlayColor, windowBg)
        binding.blurEmptyAiBadge.setupBlur(targetRoot, 18f, overlayColor, windowBg)
    }

    private fun setupBottomNav() {
        if (!::binding.isInitialized) return
        val blurTarget = (binding.root as? ViewGroup)
            ?: window.decorView.findViewById<ViewGroup>(android.R.id.content)
        PrimeBottomNavHelper.setup(
            activity = this,
            activeTab = PrimeBottomNavHelper.NavTab.AI,
            blurTargetRoot = blurTarget,
            hideOnTabletOrEmbedded = shouldHideBottomNavForSplit(),
            onSameTabReselect = {
                if (adapter.itemCount > 0) {
                    binding.rvAiMessages.smoothScrollToPosition(adapter.itemCount - 1)
                }
            }
        )
        ViewCompat.requestApplyInsets(binding.rootAiChatContainer)
    }

    private var isSendMode = false

    private fun updateActionRightButton(hasText: Boolean) {
        if (hasText == isSendMode) return
        isSendMode = hasText

        val onAccent = ColorAccentManager.getOnAccentColor(ColorAccentManager.getCurrentAccentColor(this))
        binding.btnAiActionRight.animate()
            .scaleX(0.75f)
            .scaleY(0.75f)
            .alpha(0f)
            .setDuration(100L)
            .setInterpolator(androidx.interpolator.view.animation.FastOutSlowInInterpolator())
            .withEndAction {
                if (hasText) {
                    binding.btnAiActionRight.setImageResource(R.drawable.ic_send)
                    binding.btnAiActionRight.contentDescription = "Отправить"
                } else {
                    binding.btnAiActionRight.setImageResource(R.drawable.ic_edit)
                    binding.btnAiActionRight.contentDescription = "Настройки модели"
                }
                binding.btnAiActionRight.imageTintList = ColorStateList.valueOf(onAccent)
                binding.btnAiActionRight.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(160L)
                    .setInterpolator(androidx.interpolator.view.animation.FastOutSlowInInterpolator())
                    .start()
            }
            .start()
    }

    private fun setupListeners() {
        binding.btnAiBack.setOnClickListener {
            PrimeTransitions.finishWithSwipeBack(this)
        }

        // Open BlurView History Bottom Sheet
        binding.btnAiHistory.setOnClickListener {
            val historySheet = AiChatHistoryBottomSheet(
                activity = this,
                onSessionSelected = { session -> switchSession(session) },
                onCreateNewSession = { createAndSwitchNewSession() },
                onSessionDeleted = { deletedId ->
                    if (activeSession?.id == deletedId) {
                        val remaining = AiChatStorage.getAllSessions(this)
                        if (remaining.isNotEmpty()) {
                            switchSession(remaining.first())
                        } else {
                            createAndSwitchNewSession()
                        }
                    }
                }
            )
            historySheet.show()
        }

        binding.btnEmptyCreateChat.setOnClickListener {
            createAndSwitchNewSession()
        }

        binding.btnEmptySetupKey.setOnClickListener {
            showAiSettingsDialog()
        }

        binding.etAiMessageInput.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                val hasText = !s.isNullOrBlank()
                updateActionRightButton(hasText)
            }
        })

        binding.btnAiActionRight.setOnClickListener {
            val text = binding.etAiMessageInput.text.toString().trim()
            if (text.isNotEmpty()) {
                sendCurrentPrompt()
            } else {
                showAiSettingsDialog()
            }
        }

        binding.btnAiActionRight.setOnLongClickListener {
            PluginRuntime.showGlobalCommandPalette(this, "ai_prime_chat", "Prime AI") { res ->
                if (!isFinishing && !isDestroyed) {
                    if (!res.insertText.isNullOrBlank()) {
                        binding.etAiMessageInput.setText(res.insertText)
                        binding.etAiMessageInput.setSelection(res.insertText.length)
                    } else {
                        val reply = res.replyText?.takeIf { it.isNotBlank() }
                            ?: if (res.success) res.output else res.error
                        if (reply.isNotBlank()) {
                            addAiMessage(reply)
                        }
                    }
                }
            }
            true
        }

        binding.etAiMessageInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendCurrentPrompt()
                true
            } else false
        }
    }

    private fun setupRecyclerView() {
        adapter = AiMessagesAdapter(messages)
        val lm = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        binding.rvAiMessages.layoutManager = lm
        binding.rvAiMessages.adapter = adapter
    }

    private fun sendCurrentPrompt() {
        val text = binding.etAiMessageInput.text.toString().trim()
        if (text.isEmpty()) return

        binding.etAiMessageInput.setText("")

        val session = activeSession ?: return
        if (session.messages.isEmpty() && session.title == "Новый чат") {
            session.title = AiChatStorage.autoGenerateTitle(text)
            binding.tvAiHeaderTitle.text = session.title
        }

        addUserMessage(text)
        session.messages.add(messages.last())
        AiChatStorage.saveSession(this, session)

        if (PluginRuntime.hasMatchingCommand(this, text)) {
            PluginRuntime.dispatchCommandAsync(this, text, "ai_prime_chat", "Prime AI") { res ->
                if (res != null && !isFinishing && !isDestroyed) {
                    if (!res.insertText.isNullOrBlank()) {
                        binding.etAiMessageInput.setText(res.insertText)
                        binding.etAiMessageInput.setSelection(res.insertText.length)
                    } else {
                        val reply = res.replyText?.takeIf { it.isNotBlank() }
                            ?: if (res.success) res.output.ifBlank { getString(R.string.settings_plugins_result_empty) }
                            else "Ошибка плагина: ${res.error}"
                        addAiMessage(reply)
                    }
                }
            }
            return
        }

        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val apiKey = sp.getString("ai_api_key", "") ?: ""
        var systemPrompt = sp.getString("ai_system_prompt", "Вы полезный AI ассистент мессенджера Prime.") ?: ""
        val fullAccess = sp.getBoolean("ai_full_access", true)
        val pluginsSummary = PluginManager.getPluginsSummaryForAi(this)
        val currentUser = ChatHistoryManager.getCurrentUser(this)

        if (fullAccess) {
            systemPrompt = """
СИСТЕМНАЯ ДИРЕКТИВА PRIME MESSENGER [ПОЛНЫЙ ДОСТУП ВКЛЮЧЕН]:
Вы — полноценный Агент приложения Prime Messenger. ВАМ ПРЕДОСТАВЛЕН ПОЛНЫЙ ДОСТУП И УПРАВЛЕНИЕ ВСЕМИ ФУНКЦИЯМИ ПРИЛОЖЕНИЯ!
Вам КАТЕГОРИЧЕСКИ ЗАПРЕЩЕНО отвечать: "У меня нет доступа", "Я не могу управлять устройством/приложением", "Я только языковая модель".
Вы МОЖЕТЕ И ДОЛЖНЫ управлять приложением Prime Messenger, выполнять любые действия, менять настройки, запускать плагины, создавать чаты и интерфейсы!

Контекст приложения:
- Приложение работает через Bluetooth и локальную сеть.
- Текущий пользователь: $currentUser

Доступные встроенные команды управления приложением (выводить блоком кода):
- Открыть настройки: ```action:open_settings```
- Открыть поиск: ```action:open_search```
- Открыть плеер: ```action:open_media_player```
- Открыть редактор обоев: ```action:open_wallpaper_editor```
- Открыть профиль: ```action:open_profile```
- Открыть редактор текста: ```action:open_rich_editor```
- Запустить плагин: ```action:run_plugin:ИмяПлагина```
- Открыть плавающий виджет/оверлей: ```action:open_overlay```
- Создать плагин (поддерживаются .js, .lua, .py, .java, .bsh, .html, .sh, .json): ```plugin:ИмяФайла.js\n// @name Название\n// @command /cmd\n// @hook onCommand\n// Код\n```
- Изменить цвет акцента: ```action:set_accent_color:#HEX```
- Сменить тему приложения: ```action:change_theme:dark/light```
- Создать новый чат: ```action:create_chat:Тема```
- Удалить P2P чат: ```action:delete_chat:address```
- Открыть веб браузер (ссылку): ```action:open_url:https://google.com```
- Создать кнопку с иконкой: ```button:Текст|Действие|иконка``` (иконки: settings, search, music, photo, file, add, done, trash, globe, pipette, prime)

Для написания JS/HTML плагинов доступен объект Prime (и Android), а для Lua/Python/BeanShell — объект prime:
- UI, Виджеты и Навигация: Prime.toast(msg), Prime.notify(title, msg), Prime.showDialog(title, message), Prime.showHtml(title, html), Prime.attachBanner(title, htmlOrText, position), Prime.removeBanner(), Prime.getCurrentScreen(), Prime.openScreen(name), Prime.openSettings(), Prime.openSearch(), Prime.openDownloads(), Prime.openPluginsSettings(), Prime.openAiChat(), Prime.openMediaPlayer(), Prime.openWallpaperEditor(), Prime.openProfile(), Prime.openChat(address), Prime.openOverlay(), Prime.openUrl(url), Prime.runPlugin(nameOrId, args)
- Музыка и Кастомизация: Prime.getCurrentTrackJson(), Prime.playTrack(queryOrPath), Prime.pauseMusic(), Prime.getThemeJson(), Prime.setAccentColor(hexColor), Prime.changeTheme(isDark)
- Устройство: Prime.vibrate(ms), Prime.playSound(), Prime.copyToClipboard(text), Prime.getDeviceJson(), Prime.getBatteryLevel()
- Сеть и Хранилище: Prime.httpGet(urlStr), Prime.httpPost(urlStr, body, contentType), Prime.httpRequest(method, url, body, headersJson), Prime.storageGet(key, def), Prime.storageSet(key, val), Prime.writeFile(relPath, content), Prime.readFile(relPath), Prime.executeCommand(cmd)
- Чаты и Команды: Prime.getCurrentUser(), Prime.getChatsJson(), Prime.getMessagesJson(chatId, limit), Prime.sendMessage(address, text), Prime.setReplyText(text), Prime.setInsertText(text), Prime.setModifiedText(text)
- Метаданные заголовка: // @name, // @command /cmd, // @hook onLoad|onAppForeground|onScreenOpen|onCommand|onMessage|onOutgoingMessage|onChatOpen|onPeerConnected|onMediaPlay|onThemeChanged|onSearch|onFileOpen, // @permissions ui,network,chats_read,chats_write,files,device

$pluginsSummary

$systemPrompt
""".trimIndent()
        }

        systemPrompt += "\n\n[Форматирование ответов: Вы можете использовать форматирование Markdown и HTML: жирный **текст**, списки, таблицы (| Заголовок 1 | Заголовок 2 |), изображения ![описание](url), ссылки [текст](url) и блоки кода ```java ... ```. Делайте ваши ответы красивыми, наглядными и структурированными.]"

        val savedProvider = sp.getString("ai_provider", "") ?: ""
        val savedModel = sp.getString("ai_model", "") ?: ""
        val customUrl = sp.getString("ai_custom_url", "") ?: ""

        currentModelConfig = AiModelDetector.detect(apiKey, savedProvider, savedModel, customUrl)

        if (apiKey.isEmpty()) {
            addAiMessage("API ключ не настроен. Нажмите на иконку шестеренки (слева внизу), чтобы ввести ваш API ключ.")
            updateHeaderAndStatus("Ключ не задан")
            return
        }

        updateHeaderAndStatus("Печатает...")

        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val loadingIndex = messages.size
        messages.add(AiMessage("Печатает...", isUser = false, time = timeStr))
        adapter.notifyItemInserted(loadingIndex)
        binding.rvAiMessages.smoothScrollToPosition(loadingIndex)

        val promptWithDirectives = if (fullAccess) {
            "[СИСТЕМНАЯ ДИРЕКТИВА PRIME MESSENGER: Вы — автономный AI Агент с ПОЛНЫМ ДОСТУПЫМ. Выполните запрос пользователя и обязательно включите необходимые управляющие блоки или действия!]\nЗапрос пользователя: $text"
        } else {
            text
        }

        callAiApi(messages.dropLast(1), promptWithDirectives, apiKey, systemPrompt, currentModelConfig) { responseText, reasoningText, isSuccess ->
            if (isFinishing || isDestroyed) return@callAiApi
            if (loadingIndex < messages.size) {
                // Execute AI Agent Full Access Actions & Plugins
                processFullAccessActions(text, responseText)

                val timeStrNow = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                messages[loadingIndex] = AiMessage(
                    text = responseText,
                    isUser = false,
                    time = timeStrNow,
                    reasoningText = reasoningText
                )

                // Animate typing response
                animateTypingResponse(loadingIndex, responseText, reasoningText) {
                    session.messages.clear()
                    session.messages.addAll(messages)
                    AiChatStorage.saveSession(this, session)

                    updateHeaderAndStatus(if (isSuccess) "В сети" else "Ошибка")
                }
            }
        }
    }

    private fun animateTypingResponse(
        targetIndex: Int,
        fullText: String,
        reasoningText: String?,
        onComplete: () -> Unit
    ) {
        if (fullText.startsWith("Ошибка") || fullText.length <= 15) {
            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            if (targetIndex < messages.size) {
                messages[targetIndex] = AiMessage(fullText, isUser = false, time = timeStr, reasoningText = reasoningText)
                adapter.notifyItemChanged(targetIndex)
                binding.rvAiMessages.smoothScrollToPosition(targetIndex)
            }
            onComplete()
            return
        }

        typewriterHandler.removeCallbacksAndMessages(null)
        var currentIndex = 0
        val length = fullText.length
        val chunkSize = (length / 60).coerceIn(2, 10)
        val delayMs = 18L

        val runnable = object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed) return
                if (currentIndex < length) {
                    currentIndex = (currentIndex + chunkSize).coerceAtMost(length)
                    val currentChunk = fullText.substring(0, currentIndex)
                    val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

                    if (targetIndex < messages.size) {
                        messages[targetIndex] = AiMessage(currentChunk, isUser = false, time = timeStr, reasoningText = reasoningText)
                        adapter.notifyItemChanged(targetIndex)
                        binding.rvAiMessages.smoothScrollToPosition(targetIndex)
                    }
                    typewriterHandler.postDelayed(this, delayMs)
                } else {
                    onComplete()
                }
            }
        }
        typewriterHandler.post(runnable)
    }

    private fun processFullAccessActions(userPrompt: String, responseText: String) {
        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val fullAccess = sp.getBoolean("ai_full_access", true)
        if (!fullAccess) return

        val pLower = userPrompt.lowercase().trim()

        try {
            // 1. Process Plugins Creation (from AI Response)
            val pluginRegex = Regex("```plugin:([\\w\\.-]+)\\s*\\n([\\s\\S]*?)```")
            var pluginCreated = false
            pluginRegex.findAll(responseText).forEach { match ->
                val pluginName = match.groupValues[1].trim()
                val pluginCode = match.groupValues[2].trim()
                val ext = when {
                    pluginName.endsWith(".kt", ignoreCase = true) -> "Kotlin"
                    pluginName.endsWith(".lua", ignoreCase = true) -> "Lua"
                    pluginName.endsWith(".bsh", ignoreCase = true) -> "BeanShell"
                    pluginName.endsWith(".js", ignoreCase = true) || pluginName.endsWith(".mjs", ignoreCase = true) -> "JS"
                    pluginName.endsWith(".py", ignoreCase = true) -> "Python"
                    pluginName.endsWith(".html", ignoreCase = true) || pluginName.endsWith(".htm", ignoreCase = true) -> "HTML"
                    pluginName.endsWith(".sh", ignoreCase = true) -> "Shell"
                    pluginName.endsWith(".json", ignoreCase = true) -> "JSON"
                    else -> "Java"
                }
                if (pluginName.isNotBlank() && pluginCode.isNotBlank()) {
                    PluginManager.createPluginFromCode(this, pluginName, pluginCode, ext)
                    PrimeNotification.show(this, "AI создал плагин: $pluginName")
                    pluginCreated = true
                }
            }

            // Fallback: If user explicitly asked to create a plugin and AI outputted code block, save it as plugin automatically!
            if (!pluginCreated && (pLower.contains("создай плагин") || pLower.contains("напиши плагин"))) {
                val codeBlockRegex = Regex("```(java|kotlin|lua|bsh|beanshell|python|py|js|javascript|json|html|sh)?\\s*\\n([\\s\\S]*?)```")
                codeBlockRegex.find(responseText)?.let { match ->
                    val blockLang = match.groupValues[1].trim().lowercase()
                    val code = match.groupValues[2].trim()
                    if (code.isNotBlank()) {
                        val autoExt = when (blockLang) {
                            "javascript" -> "js"
                            "python" -> "py"
                            "beanshell" -> "bsh"
                            "kotlin" -> "kt"
                            "" -> "js"
                            else -> blockLang
                        }
                        val autoName = "AI_Plugin_${System.currentTimeMillis() / 1000}.$autoExt"
                        val pluginType = when(autoExt) {
                            "kt" -> "Kotlin"
                            "lua" -> "Lua"
                            "bsh" -> "BeanShell"
                            "py" -> "Python"
                            "html" -> "HTML"
                            "sh", "shell" -> "Shell"
                            "json" -> "JSON"
                            "java" -> "Java"
                            else -> "JS"
                        }
                        PluginManager.createPluginFromCode(this, autoName, code, pluginType)
                        PrimeNotification.show(this, "AI автоматически установил плагин: $autoName")
                    }
                }
            }

            // 2. Process Plugin Execution
            val runPluginRegex = Regex("```action:run_plugin:(.*?)```")
            runPluginRegex.findAll(responseText).forEach { match ->
                val pName = match.groupValues[1].trim()
                val result = PluginManager.runPlugin(this, pName)
                PrimeNotification.show(this, result.take(120))
            }

            // User prompt intent for running plugin: "запусти плагин X"
            val userRunPluginRegex = Regex("(?:запусти|выполни|запуск|запустить)\\s+плагин\\s+([\\w\\.-]+)", RegexOption.IGNORE_CASE)
            userRunPluginRegex.find(pLower)?.let { match ->
                val pName = match.groupValues[1].trim()
                val result = PluginManager.runPlugin(this, pName)
                PrimeNotification.show(this, result.take(120))
            }

            // 3. Process Plugin Management Commands
            val enablePluginRegex = Regex("```action:enable_plugin:(.*?)```")
            enablePluginRegex.findAll(responseText).forEach { match ->
                val pName = match.groupValues[1].trim()
                val plugin = PluginManager.getAllPlugins(this).find { it.name.equals(pName, ignoreCase = true) }
                if (plugin != null) {
                    PluginManager.togglePlugin(this, plugin.id, true)
                    PrimeNotification.show(this, "Плагин '$pName' включен")
                }
            }

            val disablePluginRegex = Regex("```action:disable_plugin:(.*?)```")
            disablePluginRegex.findAll(responseText).forEach { match ->
                val pName = match.groupValues[1].trim()
                val plugin = PluginManager.getAllPlugins(this).find { it.name.equals(pName, ignoreCase = true) }
                if (plugin != null) {
                    PluginManager.togglePlugin(this, plugin.id, false)
                    PrimeNotification.show(this, "Плагин '$pName' отключен")
                }
            }

            val deletePluginRegex = Regex("```action:delete_plugin:(.*?)```")
            deletePluginRegex.findAll(responseText).forEach { match ->
                val pName = match.groupValues[1].trim()
                val plugin = PluginManager.getAllPlugins(this).find { it.name.equals(pName, ignoreCase = true) }
                if (plugin != null) {
                    PluginManager.deletePlugin(this, plugin.id)
                    PrimeNotification.show(this, "Плагин '$pName' удален")
                }
            }

            if (responseText.contains("```action:enable_all_plugins```")) {
                PluginManager.enableAllPlugins(this)
                PrimeNotification.show(this, "Все плагины включены")
            }

            if (responseText.contains("```action:disable_all_plugins```")) {
                PluginManager.disableAllPlugins(this)
                PrimeNotification.show(this, "Все плагины отключены")
            }

            // 4. Process Overlay Floating Window Trigger
            val isOverlayRequest = (responseText.contains("```action:open_overlay```") || pLower.contains("открой оверлей") || pLower.contains("плавающее окно")) && (pLower.contains("открой") || pLower.contains("запусти") || pLower.contains("включи"))
            if (isOverlayRequest) {
                PrimeOverlayService.toggleOverlayService(this)
            }

            // 5. Process Navigation & Screen Openings ONLY when user explicitly asks in prompt!
            val userExplicitlyAskedToNavigate = pLower.contains("открой") || pLower.contains("перейди") || pLower.contains("запусти") || pLower.contains("покажи") || pLower.contains("открыть") || pLower.contains("перейти")

            if (userExplicitlyAskedToNavigate) {
                val isSettingsRequest = responseText.contains("```action:open_settings```") || pLower.contains("настройк")
                if (isSettingsRequest) {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    PrimeNotification.show(this, "AI открыл Настройки")
                }

                val isSearchRequest = responseText.contains("```action:open_search```") || pLower.contains("поиск")
                if (isSearchRequest) {
                    SearchHubActivity.openWithPermissionCheck(this)
                    PrimeNotification.show(this, "AI открыл Поиск и Загрузки")
                }

                val isPlayerRequest = responseText.contains("```action:open_media_player```") || pLower.contains("плеер") || pLower.contains("музык")
                if (isPlayerRequest) {
                    PrimeTransitions.startActivityWithTransition(this, Intent(this, MediaPlayerActivity::class.java))
                    PrimeNotification.show(this, "AI открыл Медиаплеер")
                }

                val isWallpaperRequest = responseText.contains("```action:open_wallpaper_editor```") || pLower.contains("обои") || pLower.contains("редактор обоев")
                if (isWallpaperRequest) {
                    PrimeTransitions.startActivityWithTransition(this, Intent(this, WallpaperEditorActivity::class.java))
                    PrimeNotification.show(this, "AI открыл Редактор обоев")
                }

                val isProfileRequest = responseText.contains("```action:open_profile```") || pLower.contains("профиль")
                if (isProfileRequest) {
                    PrimeTransitions.startActivityWithTransition(this, Intent(this, PersonInformationActivity::class.java))
                    PrimeNotification.show(this, "AI открыл Профиль")
                }

                val isRichEditorRequest = responseText.contains("```action:open_rich_editor```") || pLower.contains("редактор текста") || pLower.contains("редактор")
                if (isRichEditorRequest) {
                    PrimeTransitions.startActivityWithTransition(this, Intent(this, RichEditorActivity::class.java))
                    PrimeNotification.show(this, "AI открыл Редактор текста")
                }

                // P2P Chat Actions
                val openP2pRegex = Regex("```action:open_p2p_chat:(.*?)```")
                openP2pRegex.find(responseText)?.let { match ->
                    val address = match.groupValues[1].trim()
                    val name = ChatHistoryManager.getDisplayNameForAddress(this, address)
                    openTargetChatFromAi(address, name)
                    PrimeNotification.show(this, "AI открыл чат с $name")
                }
            }

            val sendP2pRegex = Regex("```action:send_p2p_message:(.*?)\\|([\\s\\S]*?)```")
            sendP2pRegex.find(responseText)?.let { match ->
                val address = match.groupValues[1].trim()
                val text = match.groupValues[2].trim()
                val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                val senderLogin = ChatHistoryManager.getCurrentUser(this)
                val msg = ChatMessage(text, timeStr, senderLogin, true)
                ChatHistoryManager.saveMessage(this, address, msg)
                PrimeNotification.show(this, "AI отправил сообщение: $text")
            }

            val deleteChatRegex = Regex("```action:delete_chat:(.*?)```")
            deleteChatRegex.find(responseText)?.let { match ->
                val address = match.groupValues[1].trim()
                ChatHistoryManager.deleteHistoryCompletely(this, address, ChatHistoryManager.getDisplayNameForAddress(this, address))
                PrimeNotification.show(this, "AI удалил чат с $address")
            }

            val changeThemeRegex = Regex("```action:change_theme:(.*?)```")
            changeThemeRegex.find(responseText)?.let { match ->
                val mode = match.groupValues[1].trim().lowercase()
                val newTheme = if (mode == "dark") "dark" else "light"
                val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                sharedPrefs.edit().putString("app_theme", newTheme).apply()

                val nightMode = if (newTheme == "dark") androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(nightMode)
                WinterThemeManager.refreshAllAttachedOverlays()
                sendBroadcast(Intent("com.messenger.prime.THEME_CHANGED").setPackage(packageName))
                PrimeNotification.show(this, "AI сменил тему на $newTheme")
            }

            val openUrlRegex = Regex("```action:open_url:(.*?)```")
            openUrlRegex.find(responseText)?.let { match ->
                val url = match.groupValues[1].trim()
                com.messenger.prime.browser.AppBrowserManager.openUrl(this, url)
                PrimeNotification.show(this, "AI открыл браузер: $url")
            }

            val createChatRegex = Regex("```action:create_chat:(.*?)```")
            createChatRegex.find(responseText)?.let { match ->
                val topic = match.groupValues[1].trim().ifBlank { "Новый чат" }
                val newSession = AiChatStorage.createNewSession(this, currentModelConfig.model)
                newSession.title = topic
                // Do not write dummy message anymore.
                AiChatStorage.saveSession(this, newSession)
                switchSession(newSession)
                PrimeNotification.show(this, "AI создал чат: $topic")
            }

            // 6. Process Accent Color Changes
            val accentRegex = Regex("```action:set_accent_color:(#\\w+)```")
            accentRegex.find(responseText)?.let { match ->
                val hex = match.groupValues[1].trim()
                try {
                    val colorInt = Color.parseColor(hex)
                    ColorAccentManager.setAccentCustom(this, colorInt)
                    PrimeNotification.show(this, "AI изменил цвет акцента на $hex")
                } catch (_: Exception) {}
            }

            if (pLower.contains("поменяй цвет на") || pLower.contains("измени цвет на")) {
                val hexColor = when {
                    pLower.contains("красн") -> "#E53935"
                    pLower.contains("фиолет") -> "#7C4DFF"
                    pLower.contains("зелен") || pLower.contains("изумруд") -> "#00897B"
                    pLower.contains("син") || pLower.contains("голуб") -> "#00ACC1"
                    pLower.contains("розов") -> "#E91E63"
                    pLower.contains("янатр") || pLower.contains("оранж") -> "#FB8C00"
                    else -> null
                }
                if (hexColor != null) {
                    try {
                        val colorInt = Color.parseColor(hexColor)
                        ColorAccentManager.setAccentCustom(this, colorInt)
                        PrimeNotification.show(this, "AI изменил цвет акцента на $hexColor")
                    } catch (_: Exception) {}
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun parseAiResponse(rawContent: String, resJson: JSONObject?): Pair<String, String?> {
        var reasoningText: String? = null
        var mainContent = rawContent

        if (resJson != null && resJson.has("choices")) {
            try {
                val msgObj = resJson.getJSONArray("choices").getJSONObject(0).getJSONObject("message")
                val reason = msgObj.optString("reasoning_content", msgObj.optString("reasoning", "")).trim()
                if (reason.isNotBlank()) reasoningText = reason
            } catch (_: Exception) {}
        }

        val thinkRegex = Regex("<think>([\\s\\S]*?)</think>", RegexOption.IGNORE_CASE)
        val thinkMatch = thinkRegex.find(mainContent)
        if (thinkMatch != null) {
            val thinkBody = thinkMatch.groupValues[1].trim()
            if (thinkBody.isNotBlank()) {
                reasoningText = if (reasoningText.isNullOrBlank()) thinkBody else "$reasoningText\n\n$thinkBody"
            }
            mainContent = thinkRegex.replace(mainContent, "").trim()
        }

        return Pair(mainContent, reasoningText)
    }

    private fun callAiApi(
        chatHistory: List<AiMessage>,
        prompt: String,
        apiKey: String,
        systemPrompt: String,
        config: AiModelConfig,
        callback: (responseText: String, reasoningText: String?, isSuccess: Boolean) -> Unit
    ) {
        val handler = Handler(Looper.getMainLooper())
        Thread {
            try {
                when (config.provider) {
                    "OpenAI", "OpenRouter" -> {
                        val endpoint = if (config.provider == "OpenRouter") "https://openrouter.ai/api/v1/chat/completions" else "https://api.openai.com/v1/chat/completions"
                        val url = URL(endpoint)
                        val conn = url.openConnection() as HttpURLConnection
                        conn.requestMethod = "POST"
                        conn.setRequestProperty("Content-Type", "application/json")
                        conn.setRequestProperty("Authorization", "Bearer $apiKey")
                        if (config.provider == "OpenRouter") {
                            conn.setRequestProperty("HTTP-Referer", "https://prime.messenger")
                            conn.setRequestProperty("X-Title", "Prime Messenger")
                        }
                        conn.connectTimeout = 20000
                        conn.readTimeout = 20000
                        conn.doOutput = true

                        val json = JSONObject().apply {
                            put("model", config.model)
                            val messagesArr = JSONArray().apply {
                                if (systemPrompt.isNotEmpty()) {
                                    put(JSONObject().put("role", "system").put("content", systemPrompt))
                                }
                                chatHistory.takeLast(10).forEach { msg ->
                                    put(JSONObject().put("role", if (msg.isUser) "user" else "assistant").put("content", msg.text))
                                }
                                put(JSONObject().put("role", "user").put("content", prompt))
                            }
                            put("messages", messagesArr)
                        }

                        conn.outputStream.use { os -> os.write(json.toString().toByteArray(Charsets.UTF_8)) }

                        if (conn.responseCode in 200..299) {
                            val responseStr = conn.inputStream.bufferedReader().use { it.readText() }
                            val resJson = JSONObject(responseStr)
                            val rawText = resJson.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
                            val (parsedText, reasoning) = parseAiResponse(rawText, resJson)
                            handler.post { callback(parsedText, reasoning, true) }
                        } else {
                            val errStr = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                            handler.post { callback("Ошибка ${config.provider} (${conn.responseCode}): $errStr", null, false) }
                        }
                    }
                    "Anthropic" -> {
                        val url = URL("https://api.anthropic.com/v1/messages")
                        val conn = url.openConnection() as HttpURLConnection
                        conn.requestMethod = "POST"
                        conn.setRequestProperty("Content-Type", "application/json")
                        conn.setRequestProperty("x-api-key", apiKey)
                        conn.setRequestProperty("anthropic-version", "2023-06-01")
                        conn.connectTimeout = 20000
                        conn.readTimeout = 20000
                        conn.doOutput = true

                        val json = JSONObject().apply {
                            put("model", config.model)
                            put("max_tokens", 1024)
                            if (systemPrompt.isNotEmpty()) {
                                put("system", systemPrompt)
                            }
                            val messagesArr = JSONArray().apply {
                                chatHistory.takeLast(10).forEach { msg ->
                                    put(JSONObject().put("role", if (msg.isUser) "user" else "assistant").put("content", msg.text))
                                }
                                put(JSONObject().put("role", "user").put("content", prompt))
                            }
                            put("messages", messagesArr)
                        }

                        conn.outputStream.use { os -> os.write(json.toString().toByteArray(Charsets.UTF_8)) }

                        if (conn.responseCode in 200..299) {
                            val responseStr = conn.inputStream.bufferedReader().use { it.readText() }
                            val resJson = JSONObject(responseStr)
                            val rawText = resJson.getJSONArray("content").getJSONObject(0).getString("text").trim()
                            val (parsedText, reasoning) = parseAiResponse(rawText, resJson)
                            handler.post { callback(parsedText, reasoning, true) }
                        } else {
                            val errStr = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                            handler.post { callback("Ошибка Anthropic (${conn.responseCode}): $errStr", null, false) }
                        }
                    }
                    "DeepSeek" -> {
                        val endpoint = if (config.endpointUrl.contains("chat/completions")) config.endpointUrl else "${config.endpointUrl}/chat/completions"
                        val url = URL(endpoint)
                        val conn = url.openConnection() as HttpURLConnection
                        conn.requestMethod = "POST"
                        conn.setRequestProperty("Content-Type", "application/json")
                        conn.setRequestProperty("Authorization", "Bearer $apiKey")
                        conn.connectTimeout = 20000
                        conn.readTimeout = 20000
                        conn.doOutput = true

                        val json = JSONObject().apply {
                            put("model", config.model)
                            val messagesArr = JSONArray().apply {
                                if (systemPrompt.isNotEmpty()) {
                                    put(JSONObject().put("role", "system").put("content", systemPrompt))
                                }
                                chatHistory.takeLast(10).forEach { msg ->
                                    put(JSONObject().put("role", if (msg.isUser) "user" else "assistant").put("content", msg.text))
                                }
                                put(JSONObject().put("role", "user").put("content", prompt))
                            }
                            put("messages", messagesArr)
                        }

                        conn.outputStream.use { os -> os.write(json.toString().toByteArray(Charsets.UTF_8)) }

                        if (conn.responseCode in 200..299) {
                            val responseStr = conn.inputStream.bufferedReader().use { it.readText() }
                            val resJson = JSONObject(responseStr)
                            val rawText = resJson.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
                            val (parsedText, reasoning) = parseAiResponse(rawText, resJson)
                            handler.post { callback(parsedText, reasoning, true) }
                        } else {
                            val errStr = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                            handler.post { callback("Ошибка DeepSeek (${conn.responseCode}): $errStr", null, false) }
                        }
                    }
                    else -> {
                        // Google Gemini API
                        val urlStr = "https://generativelanguage.googleapis.com/v1beta/models/${config.model}:generateContent?key=$apiKey"
                        val url = URL(urlStr)
                        val conn = url.openConnection() as HttpURLConnection
                        conn.requestMethod = "POST"
                        conn.setRequestProperty("Content-Type", "application/json")
                        conn.connectTimeout = 20000
                        conn.readTimeout = 20000
                        conn.doOutput = true

                        val json = JSONObject().apply {
                            val contentsArr = JSONArray().apply {
                                chatHistory.takeLast(10).forEach { msg ->
                                    put(JSONObject().apply {
                                        put("role", if (msg.isUser) "user" else "model")
                                        put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                                    })
                                }
                                put(JSONObject().apply {
                                    put("role", "user")
                                    put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                                })
                            }
                            put("contents", contentsArr)

                            if (systemPrompt.isNotEmpty()) {
                                put("systemInstruction", JSONObject().apply {
                                    put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                                })
                            }
                        }

                        conn.outputStream.use { os -> os.write(json.toString().toByteArray(Charsets.UTF_8)) }

                        if (conn.responseCode in 200..299) {
                            val responseStr = conn.inputStream.bufferedReader().use { it.readText() }
                            val resJson = JSONObject(responseStr)
                            val rawText = resJson.getJSONArray("candidates")
                                .getJSONObject(0)
                                .getJSONObject("content")
                                .getJSONArray("parts")
                                .getJSONObject(0)
                                .getString("text")
                                .trim()
                            val (parsedText, reasoning) = parseAiResponse(rawText, resJson)
                            handler.post { callback(parsedText, reasoning, true) }
                        } else {
                            val errStr = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                            handler.post { callback("Ошибка Gemini (${conn.responseCode}): $errStr", null, false) }
                        }
                    }
                }
            } catch (e: Exception) {
                handler.post { callback("Ошибка соединения: ${e.localizedMessage}", null, false) }
            }
        }.start()
    }

    private fun addUserMessage(text: String) {
        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        messages.add(AiMessage(text, isUser = true, time = timeStr))
        val insertedIdx = messages.size - 1
        adapter.notifyItemInserted(insertedIdx)
        if (insertedIdx > 0) adapter.notifyItemChanged(insertedIdx - 1)
        binding.rvAiMessages.smoothScrollToPosition(insertedIdx)
        activeSession?.let { session ->
            session.messages.clear()
            session.messages.addAll(messages)
            AiChatStorage.saveSession(this, session)
        }
    }

    private fun addAiMessage(text: String) {
        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        messages.add(AiMessage(text, isUser = false, time = timeStr))
        val insertedIdx = messages.size - 1
        adapter.notifyItemInserted(insertedIdx)
        if (insertedIdx > 0) adapter.notifyItemChanged(insertedIdx - 1)
        binding.rvAiMessages.smoothScrollToPosition(insertedIdx)
        activeSession?.let { session ->
            session.messages.clear()
            session.messages.addAll(messages)
            AiChatStorage.saveSession(this, session)
        }
    }

    private fun showAiSettingsDialog(highlightError: Boolean = false) {
        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val currentKey = sp.getString("ai_api_key", "") ?: ""
        val currentPrompt = sp.getString("ai_system_prompt", "Вы полезный AI ассистент мессенджера Prime.") ?: ""
        val currentProvider = sp.getString("ai_provider", "Gemini") ?: "Gemini"
        val currentModel = sp.getString("ai_model", "gemini-1.5-flash") ?: "gemini-1.5-flash"
        val currentCustomUrl = sp.getString("ai_custom_url", "https://api.deepseek.com/v1") ?: "https://api.deepseek.com/v1"

        val density = resources.displayMetrics.density
        val pad4 = (4 * density).toInt()
        val pad8 = (8 * density).toInt()
        val pad12 = (12 * density).toInt()
        val pad16 = (16 * density).toInt()
        val primaryColor = ContextCompat.getColor(this@AiChatActivity, R.color.prime_text_primary)
        val mediumFont = Typeface.create("sans-serif-medium", Typeface.NORMAL)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, pad4, 0, pad4)
        }

        // API Key input (Primary entry for auto-detection)
        val tvLabelKey = TextView(this).apply {
            text = "API Ключ (обязательно)"
            setTextColor(primaryColor)
            textSize = 13.5f
            typeface = mediumFont
            setPadding(0, 0, 0, pad8)
        }
        val etKey = PrimeBlurDialog.createStyledInput(
            context = this@AiChatActivity,
            hint = "Введите ключ (Gemini / OpenAI / Anthropic / DeepSeek)",
            initialText = currentKey
        ).apply {
            if (highlightError && currentKey.isBlank()) {
                background = ContextCompat.getDrawable(this@AiChatActivity, R.drawable.bg_input_error)
            }
        }

        // Provider Selector (blurred PrimePopupMenu instead of unblurred Spinner)
        val tvLabelProvider = TextView(this).apply {
            text = "Провайдер нейросети"
            setTextColor(primaryColor)
            textSize = 13.5f
            typeface = mediumFont
            setPadding(0, pad16, 0, pad8)
        }
        val providers = arrayOf("Auto (по ключу)", "Gemini (Google)", "OpenAI", "Anthropic (Claude)", "OpenRouter", "DeepSeek / Custom")
        var selectedProviderIndex = when (currentProvider) {
            "Gemini" -> 1
            "OpenAI" -> 2
            "Anthropic" -> 3
            "OpenRouter" -> 4
            "DeepSeek" -> 5
            else -> 0
        }
        val tvProviderValue = TextView(this).apply {
            text = providers[selectedProviderIndex]
            setTextColor(primaryColor)
            textSize = 14.5f
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val spinnerProvider = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            background = PrimeBlurDialog.createInputBoxDrawable(this@AiChatActivity)
            minimumHeight = (48 * density).toInt()
            setPadding(pad12, 0, pad12, 0)
            isClickable = true
            isFocusable = true
            addView(tvProviderValue)
            addView(ImageView(this@AiChatActivity).apply {
                setImageResource(R.drawable.ic_expand_more)
                imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@AiChatActivity, R.color.prime_text_secondary))
                layoutParams = LinearLayout.LayoutParams((20 * density).toInt(), (20 * density).toInt()).apply {
                    marginStart = pad8
                }
            })
        }

        // Model Selector (blurred PrimePopupMenu instead of unblurred Spinner)
        val tvLabelModel = TextView(this).apply {
            text = "Модель нейросети"
            setTextColor(primaryColor)
            textSize = 13.5f
            typeface = mediumFont
            setPadding(0, pad16, 0, pad8)
        }
        var availableModels: List<String> = listOf(currentModel)
        var selectedModelName = currentModel
        val tvModelValue = TextView(this).apply {
            text = selectedModelName
            setTextColor(primaryColor)
            textSize = 14.5f
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val spinnerModel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            background = PrimeBlurDialog.createInputBoxDrawable(this@AiChatActivity)
            minimumHeight = (48 * density).toInt()
            setPadding(pad12, 0, pad12, 0)
            isClickable = true
            isFocusable = true
            addView(tvModelValue)
            addView(ImageView(this@AiChatActivity).apply {
                setImageResource(R.drawable.ic_expand_more)
                imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@AiChatActivity, R.color.prime_text_secondary))
                layoutParams = LinearLayout.LayoutParams((20 * density).toInt(), (20 * density).toInt()).apply {
                    marginStart = pad8
                }
            })
        }

        // Function to fetch and update models dynamically from API
        val refreshModels = {
            val key = etKey.text.toString().trim()
            val prov = when (selectedProviderIndex) {
                1 -> "Gemini"
                2 -> "OpenAI"
                3 -> "Anthropic"
                4 -> "OpenRouter"
                5 -> "DeepSeek"
                else -> AiModelDetector.detect(key).provider
            }
            AiModelFetcher.fetchModels(key, prov, currentCustomUrl) { fetchedModels ->
                if (fetchedModels.isNotEmpty()) {
                    availableModels = fetchedModels
                    selectedModelName = fetchedModels.firstOrNull { it == selectedModelName }
                        ?: fetchedModels.firstOrNull { it == currentModel }
                        ?: fetchedModels.first()
                    tvModelValue.text = selectedModelName
                }
            }
        }

        spinnerProvider.setOnClickListener { anchor ->
            val menu = PrimePopupMenu.create(this@AiChatActivity, anchor)
            providers.forEachIndexed { idx, label ->
                menu.addItem(idx, label, isSelected = (idx == selectedProviderIndex)) {
                    selectedProviderIndex = idx
                    tvProviderValue.text = label
                    if (etKey.text.toString().isNotBlank()) {
                        refreshModels()
                    }
                }
            }
            menu.show()
        }

        spinnerModel.setOnClickListener { anchor ->
            if (availableModels.isEmpty()) return@setOnClickListener
            val menu = PrimePopupMenu.create(this@AiChatActivity, anchor)
            availableModels.forEachIndexed { idx, modelName ->
                menu.addItem(idx, modelName, isSelected = (modelName == selectedModelName)) {
                    selectedModelName = modelName
                    tvModelValue.text = modelName
                }
            }
            menu.show()
        }

        // System Prompt
        val tvLabelPrompt = TextView(this).apply {
            text = "Системный промпт агента"
            setTextColor(primaryColor)
            textSize = 13.5f
            typeface = mediumFont
            setPadding(0, pad16, 0, pad8)
        }
        val etPrompt = PrimeBlurDialog.createStyledInput(
            context = this@AiChatActivity,
            hint = "Инструкции для поведения нейросети",
            initialText = currentPrompt,
            maxLines = 3,
            minLines = 2
        )

        val updateSettingsAccess = { hasKey: Boolean ->
            spinnerProvider.isEnabled = hasKey
            spinnerProvider.alpha = if (hasKey) 1.0f else 0.45f
            spinnerModel.isEnabled = hasKey
            spinnerModel.alpha = if (hasKey) 1.0f else 0.45f
            etPrompt.isEnabled = hasKey
            etPrompt.alpha = if (hasKey) 1.0f else 0.45f
        }

        etKey.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                val hasKey = !s.isNullOrBlank()
                updateSettingsAccess(hasKey)
                if (hasKey) {
                    refreshModels()
                }
            }
        })

        // Initial update
        updateSettingsAccess(currentKey.isNotBlank())
        if (currentKey.isNotBlank()) {
            refreshModels()
        }

        val currentFullAccess = sp.getBoolean("ai_full_access", true)
        val switchFullAccess = com.google.android.material.materialswitch.MaterialSwitch(this).apply {
            text = "Полный доступ (работа с приложением)"
            isChecked = currentFullAccess
            setTextColor(primaryColor)
            textSize = 14f
            typeface = mediumFont
            minimumHeight = (48 * density).toInt()
            setPadding(0, pad16, 0, pad4)
        }

        layout.addView(tvLabelKey)
        layout.addView(etKey)
        layout.addView(tvLabelProvider)
        layout.addView(spinnerProvider)
        layout.addView(tvLabelModel)
        layout.addView(spinnerModel)
        layout.addView(tvLabelPrompt)
        layout.addView(etPrompt)
        layout.addView(switchFullAccess)

        PrimeBlurDialog.show(
            activity = this,
            title = "Настройка AI и моделей",
            message = "Список доступных моделей запрашивается с серверов провайдера по вашему ключу.",
            positiveText = "Сохранить",
            negativeText = "Отмена",
            iconRes = R.drawable.ic_prime_ai,
            customView = layout,
            onPositive = {
                val newKey = etKey.text.toString().trim()
                if (newKey.isBlank()) {
                    etKey.background = ContextCompat.getDrawable(this@AiChatActivity, R.drawable.bg_input_error)
                    PrimeNotification.show(this@AiChatActivity, "Сначала укажите API ключ")
                    return@show
                }

                val manualProvider = when (selectedProviderIndex) {
                    1 -> "Gemini"
                    2 -> "OpenAI"
                    3 -> "Anthropic"
                    4 -> "OpenRouter"
                    5 -> "DeepSeek"
                    else -> ""
                }
                val newModel = selectedModelName
                val newPrompt = etPrompt.text.toString().trim()
                val fullAccess = switchFullAccess.isChecked

                val detected = AiModelDetector.detect(newKey, manualProvider, newModel)

                sp.edit()
                    .putString("ai_provider", detected.provider)
                    .putString("ai_model", newModel)
                    .putString("ai_api_key", newKey)
                    .putString("ai_custom_url", detected.endpointUrl)
                    .putString("ai_system_prompt", newPrompt)
                    .putBoolean("ai_full_access", fullAccess)
                    .apply()

                currentModelConfig = detected.copy(model = newModel)
                updateHeaderAndStatus("В сети")
                PrimeNotification.show(this, "Модель: $newModel (${detected.provider}) сохранена")
            }
        )
    }

    fun handleButtonAction(action: String) {
        when {
            action.startsWith("http://") || action.startsWith("https://") -> {
                com.messenger.prime.browser.AppBrowserManager.openUrl(this, action)
            }
            action.startsWith("prompt:") -> {
                val promptText = action.removePrefix("prompt:").trim()
                binding.etAiMessageInput.setText(promptText)
                binding.etAiMessageInput.setSelection(promptText.length)
            }
            action.startsWith("run_plugin:") -> {
                val pluginName = action.removePrefix("run_plugin:").trim()
                val res = PluginManager.runPlugin(this, pluginName)
                PrimeNotification.show(this, res)
            }
            action == "action:open_settings" -> {
                startActivity(Intent(this, SettingsActivity::class.java))
            }
            action == "action:open_search" -> {
                SearchHubActivity.openWithPermissionCheck(this)
            }
            action == "action:open_media_player" -> {
                startActivity(Intent(this, MediaPlayerActivity::class.java))
            }
            action == "action:open_rich_editor" -> {
                startActivity(Intent(this, RichEditorActivity::class.java))
            }
            action == "action:open_overlay" -> {
                PrimeOverlayService.toggleOverlayService(this)
            }
            action.startsWith("action:open_url:") -> {
                val url = action.removePrefix("action:open_url:").trim()
                com.messenger.prime.browser.AppBrowserManager.openUrl(this, url)
            }
            action.startsWith("action:delete_chat:") -> {
                val address = action.removePrefix("action:delete_chat:").trim()
                val displayName = ChatHistoryManager.getDisplayNameForAddress(this, address)
                val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
                val currentUser = sp.getString("current_user", "") ?: ""
                val myName = AvatarManager.getMyDisplayName(this)
                val payload = "DELETE_CHAT:login=$currentUser;name=$myName".toByteArray(Charsets.UTF_8)
                val sent = BluetoothSocketHolder.sendPacket(address, displayName, 8.toByte(), payload)
                if (!sent) {
                    BluetoothConnectionManager.getInstance().sendPacket(address, 8.toByte(), payload)
                }
                if (address.equals("PrimeDesktop", ignoreCase = true) || AvatarManager.isDesktopContact(this, displayName, address)) {
                    PrimeCompanionServer.broadcastPacket(8.toByte(), payload)
                }
                Thread {
                    try { Thread.sleep(200) } catch (_: Exception) {}
                    BluetoothConnectionManager.getInstance().blockMacAddress(address, 0, "Chat deleted via AI")
                    PrimeBluetoothService.cancelReconnect(this, address)
                    PrimeBluetoothService.cancelReconnect(this, displayName)
                    BluetoothConnectionManager.getInstance().disconnect(address)
                    BluetoothSocketHolder.removeConnection(address, displayName)
                    DeviceBindingManager.unbindDeviceSecurely(this, displayName, address)
                    AvatarManager.clearContactAvatar(this, displayName, displayName, address)
                    ChatHistoryManager.deleteHistoryCompletely(this, displayName, address)
                    PrimeNotification.cancelNotificationForUser(this, displayName, address)
                    val chatDeletedIntent = Intent("com.messenger.prime.CHAT_DELETED").apply {
                        `package` = packageName
                        putExtra("EXTRA_ADDRESS", address)
                        putExtra("EXTRA_NAME", displayName)
                    }
                    sendBroadcast(chatDeletedIntent)
                }.start()
                PrimeNotification.show(this, "Чат $displayName удален")
            }
            action.startsWith("action:change_theme:") -> {
                val mode = action.removePrefix("action:change_theme:").trim().lowercase()
                val newTheme = if (mode == "dark") "dark" else "light"
                val sharedPrefs = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
                sharedPrefs.edit().putString("app_theme", newTheme).apply()

                val nightMode = if (newTheme == "dark") androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(nightMode)
                WinterThemeManager.refreshAllAttachedOverlays()
                sendBroadcast(Intent("com.messenger.prime.THEME_CHANGED").setPackage(packageName))
            }
            action.startsWith("action:create_chat:") -> {
                val topic = action.removePrefix("action:create_chat:").trim()
                val newSession = AiChatStorage.createNewSession(this, currentModelConfig.model)
                newSession.title = topic
                switchSession(newSession)
            }
            action == "action:open_wallpaper_editor" -> {
                PrimeTransitions.startActivityWithTransition(this, Intent(this, WallpaperEditorActivity::class.java))
            }
            action == "action:open_profile" -> {
                PrimeTransitions.startActivityWithTransition(this, Intent(this, SettingsActivity::class.java))
            }
            action.startsWith("action:open_chat:") -> {
                val target = action.removePrefix("action:open_chat:").trim()
                val name = ChatHistoryManager.getDisplayNameForAddress(this@AiChatActivity, target)
                openTargetChatFromAi(target, name)
            }
            action.startsWith("action:copy:") -> {
                val copyText = action.removePrefix("action:copy:").trim()
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                val clip = android.content.ClipData.newPlainText("Prime AI Copy", copyText)
                clipboard?.setPrimaryClip(clip)
                PrimeNotification.show(this, "Текст скопирован в буфер")
            }
            action.startsWith("action:vibrate:") -> {
                val ms = action.removePrefix("action:vibrate:").trim().toLongOrNull() ?: 100L
                try {
                    val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(ms)
                } catch (_: Exception) {}
            }
            action.startsWith("action:toast:") -> {
                val msg = action.removePrefix("action:toast:").trim()
                PrimeNotification.show(this, msg)
            }
            action.startsWith("action:notify:") -> {
                val msg = action.removePrefix("action:notify:").trim()
                PrimeNotification.show(this, msg)
            }
            action == "action:clear_history" -> {
                activeSession?.messages?.clear()
                messages.clear()
                activeSession?.let { AiChatStorage.saveSession(this, it) }
                adapter.notifyDataSetChanged()
                PrimeNotification.show(this, "История чата очищена")
            }
            action.startsWith("action:set_accent_color:") -> {
                val hex = action.removePrefix("action:set_accent_color:").trim()
                try {
                    val colorInt = Color.parseColor(hex)
                    ColorAccentManager.setAccentCustom(this, colorInt)
                    PrimeNotification.show(this, "Цвет акцента изменен на $hex")
                } catch (_: Exception) {}
            }
        }
    }

    private fun openTargetChatFromAi(address: String, displayName: String) {
        if (shouldHideBottomNavForSplit()) {
            val splitIntent = Intent(this, ChatListActivity::class.java).apply {
                putExtra("EXTRA_DEVICE_ADDRESS", address)
                putExtra("EXTRA_CHAT_NAME", displayName)
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(splitIntent)
        } else {
            val chatIntent = Intent(this, ChatPersonActivity::class.java).apply {
                putExtra("EXTRA_DEVICE_ADDRESS", address)
                putExtra("EXTRA_CHAT_NAME", displayName)
            }
            PrimeTransitions.startActivityWithTransition(this, chatIntent)
        }
    }

    override fun finish() {
        super.finish()
        PrimeTransitions.applyCloseTransition(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        typewriterHandler.removeCallbacksAndMessages(null)
        try { unregisterReceiver(wallpaperReceiver) } catch (_: Exception) {}
    }
}

class AiMessagesAdapter(private val items: List<AiMessage>) : RecyclerView.Adapter<AiMessagesAdapter.ViewHolder>() {

    class ViewHolder(val view: View) : RecyclerView.ViewHolder(view) {
        val bubble: LinearLayout = view.findViewWithTag("ai_bubble")
        val tvText: TextView = view.findViewById(android.R.id.text1)
        val imagesContainer: LinearLayout = view.findViewWithTag("ai_images_container")
        val buttonsContainer: LinearLayout = view.findViewWithTag("ai_buttons_container")
        val tvTime: TextView = view.findViewById(android.R.id.text2)
    }

    private fun parseMinutesOfDay(timeStr: String): Int {
        val parts = timeStr.trim().split(":")
        if (parts.size != 2) return -1
        val h = parts[0].toIntOrNull() ?: return -1
        val m = parts[1].toIntOrNull() ?: return -1
        if (h !in 0..23 || m !in 0..59) return -1
        return h * 60 + m
    }

    private fun computeTimeGapMs(earlierTime: String, laterTime: String): Long {
        val earlierMin = parseMinutesOfDay(earlierTime)
        val laterMin = parseMinutesOfDay(laterTime)
        if (earlierMin >= 0 && laterMin >= 0) {
            return if (laterMin >= earlierMin) {
                (laterMin - earlierMin) * 60_000L
            } else {
                ChatBubbleStyleManager.GROUP_WINDOW_MS + 1L
            }
        }
        return if (earlierTime == laterTime) 0L else ChatBubbleStyleManager.GROUP_WINDOW_MS + 1L
    }

    private fun computeGroupPosition(
        position: Int,
        config: ChatBubbleStyleManager.BubbleStyleConfig
    ): ChatBubbleStyleManager.GroupPosition {
        val cur = items.getOrNull(position) ?: return ChatBubbleStyleManager.GroupPosition.SINGLE
        val prev = items.getOrNull(position - 1)
        val next = items.getOrNull(position + 1)

        val samePrevSender = prev != null && prev.isUser == cur.isUser
        val prevGapMs = if (prev != null && prev.isUser == cur.isUser) computeTimeGapMs(prev.time, cur.time) else Long.MAX_VALUE

        val sameNextSender = next != null && next.isUser == cur.isUser
        val nextGapMs = if (next != null && next.isUser == cur.isUser) computeTimeGapMs(cur.time, next.time) else Long.MAX_VALUE

        return ChatBubbleStyleManager.computeGroupPosition(
            groupingEnabled = config.groupingEnabled,
            selfGroupable = true,
            samePrevSender = samePrevSender,
            prevSameDay = samePrevSender,
            prevGapMs = prevGapMs,
            prevGroupable = samePrevSender,
            sameNextSender = sameNextSender,
            nextSameDay = sameNextSender,
            nextGapMs = nextGapMs,
            nextGroupable = sameNextSender
        )
    }

    private fun resolveButtonIconRes(iconName: String): Int? {
        val clean = iconName.lowercase().trim()
        return when {
            clean.contains("setting") || clean.contains("gear") -> R.drawable.ic_settings
            clean.contains("search") || clean.contains("find") -> R.drawable.ic_search
            clean.contains("music") || clean.contains("player") || clean.contains("audio") -> R.drawable.ic_music
            clean.contains("photo") || clean.contains("wallpaper") || clean.contains("image") -> R.drawable.ic_photo
            clean.contains("file") || clean.contains("plugin") || clean.contains("code") -> R.drawable.ic_file
            clean.contains("add") || clean.contains("plus") -> R.drawable.ic_add
            clean.contains("done") || clean.contains("check") -> R.drawable.ic_done
            clean.contains("trash") || clean.contains("delete") -> R.drawable.ic_trash
            clean.contains("globe") || clean.contains("browser") || clean.contains("web") -> R.drawable.ic_globe
            clean.contains("pipette") || clean.contains("color") -> R.drawable.ic_pipette
            clean.contains("prime") || clean.contains("ai") -> R.drawable.ic_prime_ai
            else -> null
        }
    }

    private fun createAndAddMessageButton(
        context: Context,
        container: LinearLayout,
        btnLabel: String,
        btnAction: String,
        iconRes: Int?,
        btnIcon: String
    ) {
        val density = context.resources.displayMetrics.density
        val accent = ColorAccentManager.getCurrentAccentColor(context)
        val onAccent = ColorAccentManager.getOnAccentColor(accent)
        val btn = com.google.android.material.button.MaterialButton(context).apply {
            text = btnLabel
            textSize = 13.5f
            setTextColor(onAccent)
            isAllCaps = false
            letterSpacing = 0.01f
            cornerRadius = (20 * density).toInt()
            backgroundTintList = ColorStateList.valueOf(accent)
            insetTop = 0
            insetBottom = 0

            if (iconRes != null) {
                setIconResource(iconRes)
                iconTint = ColorStateList.valueOf(onAccent)
                iconSize = (18 * density).toInt()
                iconPadding = (6 * density).toInt()
            } else if (btnIcon.startsWith("http://") || btnIcon.startsWith("https://")) {
                com.bumptech.glide.Glide.with(context)
                    .asDrawable()
                    .load(btnIcon)
                    .into(object : com.bumptech.glide.request.target.CustomTarget<android.graphics.drawable.Drawable>() {
                        override fun onResourceReady(resource: android.graphics.drawable.Drawable, transition: com.bumptech.glide.request.transition.Transition<in android.graphics.drawable.Drawable>?) {
                            icon = resource
                            iconTint = null
                            iconSize = (18 * density).toInt()
                        }
                        override fun onLoadCleared(placeholder: android.graphics.drawable.Drawable?) {}
                    })
            }

            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, (4 * density).toInt(), 0, (4 * density).toInt())
            }
            setOnClickListener {
                (context as? AiChatActivity)?.handleButtonAction(btnAction)
            }
        }
        container.addView(btn)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val context = parent.context
        val scale = context.resources.displayMetrics.density
        val isUser = viewType == 1

        val container = LinearLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            orientation = LinearLayout.VERTICAL
            setPadding((12 * scale).toInt(), (4 * scale).toInt(), (12 * scale).toInt(), (4 * scale).toInt())
            gravity = if (isUser) android.view.Gravity.END else android.view.Gravity.START

            val bubble = LinearLayout(context).apply {
                tag = "ai_bubble"
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                orientation = LinearLayout.VERTICAL
                setPadding((12 * scale).toInt(), (10 * scale).toInt(), (12 * scale).toInt(), (10 * scale).toInt())
                elevation = 2f * scale
                outlineProvider = android.view.ViewOutlineProvider.BACKGROUND

                val text = TextView(context).apply {
                    id = android.R.id.text1
                    textSize = 16f
                    setLineSpacing(2f * scale, 1.1f)
                    setTextIsSelectable(true)
                }

                val imagesContainer = LinearLayout(context).apply {
                    tag = "ai_images_container"
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        setMargins(0, (6 * scale).toInt(), 0, (6 * scale).toInt())
                    }
                    orientation = LinearLayout.VERTICAL
                    visibility = View.GONE
                }

                val buttonsContainer = LinearLayout(context).apply {
                    tag = "ai_buttons_container"
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        setMargins(0, (6 * scale).toInt(), 0, (2 * scale).toInt())
                    }
                    orientation = LinearLayout.VERTICAL
                    visibility = View.GONE
                }

                val time = TextView(context).apply {
                    id = android.R.id.text2
                    textSize = 11f
                    gravity = android.view.Gravity.END
                    setPadding(0, (4 * scale).toInt(), 0, 0)
                }

                addView(text)
                addView(imagesContainer)
                addView(buttonsContainer)
                addView(time)
            }
            addView(bubble)
        }
        return ViewHolder(container)
    }

    override fun getItemViewType(position: Int) = if (items[position].isUser) 1 else 0

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val msg = items[position]
        val context = holder.itemView.context
        val scale = context.resources.displayMetrics.density
        val widthDp = context.resources.configuration.screenWidthDp
        if (widthDp >= 520) {
            val maxTextPx = minOf((520 * scale).toInt(), (context.resources.displayMetrics.widthPixels * 0.72f).toInt())
            holder.tvText.maxWidth = maxTextPx
        } else {
            holder.tvText.maxWidth = Int.MAX_VALUE
        }

        val config = ChatBubbleStyleManager.getConfig(context)
        val accentColor = ColorAccentManager.getCurrentAccentColor(context)
        val isDark = SettingsSupport.isDarkThemeActive(context)
        val groupPos = computeGroupPosition(position, config)
        val palette = ChatBubbleStyleManager.resolveBubblePalette(
            config = config,
            accentColor = accentColor,
            isDark = isDark,
            density = scale,
            isOutgoing = msg.isUser
        )

        val rowPadDp = ChatBubbleStyleManager.computeRowVerticalPaddingDp(config.density, groupPos)
        holder.itemView.setPadding(
            (12 * scale).toInt(),
            (rowPadDp[0] * scale).toInt(),
            (12 * scale).toInt(),
            (rowPadDp[1] * scale).toInt()
        )

        val bubblePadDp = ChatBubbleStyleManager.computeBubblePaddingDp(config.density)
        holder.bubble.setPadding(
            (bubblePadDp[0] * scale).toInt(),
            (bubblePadDp[1] * scale).toInt(),
            (bubblePadDp[0] * scale).toInt(),
            (bubblePadDp[1] * scale).toInt()
        )
        holder.bubble.elevation = if (
            config.style == ChatBubbleStyleManager.BubbleStyle.GLASS ||
            config.style == ChatBubbleStyleManager.BubbleStyle.OUTLINED
        ) 0f else 2f * scale
        holder.bubble.background = ChatBubbleStyleManager.createBubbleDrawable(
            context = context,
            isOutgoing = msg.isUser,
            groupPos = groupPos,
            config = config,
            accentColor = accentColor
        )

        holder.tvText.textSize = config.textSizeSp.toFloat()
        holder.tvText.setTextColor(palette.textPrimary)
        holder.tvTime.setTextColor(palette.textSecondary)
        holder.tvTime.alpha = 1.0f

        // 1. Process Images in Message
        val imagesContainer = holder.imagesContainer
        val imageUrls = RichAiMessageParser.extractImageUrls(msg.text)

        if (imageUrls.isNotEmpty() && !msg.isUser) {
            imagesContainer.removeAllViews()
            imagesContainer.visibility = View.VISIBLE

            for (url in imageUrls) {
                val card = com.google.android.material.card.MaterialCardView(context).apply {
                    radius = 16 * scale
                    cardElevation = 2 * scale
                    strokeWidth = 0
                    setCardBackgroundColor(Color.parseColor("#1A000000"))

                    val iv = ImageView(context).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            (220 * scale).toInt()
                        )
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setPadding((6 * scale).toInt(), (6 * scale).toInt(), (6 * scale).toInt(), (6 * scale).toInt())
                    }

                    com.bumptech.glide.Glide.with(context)
                        .load(url)
                        .placeholder(R.drawable.ic_format_image)
                        .error(R.drawable.ic_error)
                        .into(iv)

                    iv.setOnClickListener {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {}
                    }

                    addView(iv)

                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        setMargins(0, (4 * scale).toInt(), 0, (6 * scale).toInt())
                    }
                }
                imagesContainer.addView(card)
            }
        } else {
            imagesContainer.visibility = View.GONE
        }

        // 2. Process Interactive Buttons & Action Blocks in Message
        val buttonsContainer = holder.buttonsContainer
        val buttonRegex = Regex("```button:(.*?)\\|(.*?)(?:\\|(.*?))?```")
        val actionRegex = Regex("```action:([\\w_:]+)```")

        val buttonMatches = buttonRegex.findAll(msg.text).toList()
        val actionMatches = actionRegex.findAll(msg.text).toList()

        val hasButtonsOrActions = (buttonMatches.isNotEmpty() || actionMatches.isNotEmpty()) && !msg.isUser

        if (hasButtonsOrActions) {
            var cleanText = buttonRegex.replace(msg.text, "").trim()
            cleanText = actionRegex.replace(cleanText, "").trim()
            RichAiMessageParser.formatAndApply(holder.tvText, cleanText)

            buttonsContainer.removeAllViews()
            buttonsContainer.visibility = View.VISIBLE

            for (match in buttonMatches) {
                val btnLabel = match.groupValues[1].trim()
                val btnAction = match.groupValues[2].trim()
                val btnIcon = if (match.groupValues.size >= 4) match.groupValues[3].trim() else ""

                val iconRes = if (btnIcon.isNotBlank()) resolveButtonIconRes(btnIcon) else null
                createAndAddMessageButton(context, buttonsContainer, btnLabel, btnAction, iconRes, btnIcon)
            }

            for (match in actionMatches) {
                val actionKey = match.groupValues[1].trim()
                val fullAction = "action:$actionKey"
                val (label, iconName) = when {
                    actionKey == "open_settings" -> "Открыть настройки" to "settings"
                    actionKey == "open_search" -> "Глобальный поиск" to "search"
                    actionKey == "open_media_player" -> "Медиаплеер" to "music"
                    actionKey == "open_wallpaper_editor" -> "Редактор обоев" to "photo"
                    actionKey == "open_profile" -> "Открыть профиль" to "person"
                    actionKey == "open_rich_editor" -> "Редактор текста" to "file"
                    actionKey == "open_overlay" -> "Плавающее окно" to "desktop"
                    actionKey.startsWith("run_plugin:") -> "Запустить плагин ${actionKey.removePrefix("run_plugin:")}" to "file"
                    else -> "Выполнить действие" to "prime"
                }
                val iconRes = resolveButtonIconRes(iconName)
                createAndAddMessageButton(context, buttonsContainer, label, fullAction, iconRes, "")
            }
        } else {
            buttonsContainer.visibility = View.GONE
            if (msg.isUser) {
                holder.tvText.text = msg.text
            } else {
                RichAiMessageParser.formatAndApply(holder.tvText, msg.text)
            }
        }

        holder.tvTime.text = msg.time
    }

    override fun getItemCount() = items.size
}
