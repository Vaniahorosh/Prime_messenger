package com.messenger.prime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.bumptech.glide.Glide
import com.bumptech.glide.signature.ObjectKey
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputLayout
import com.messenger.prime.databinding.ActivitySettingsAccountBinding
import com.messenger.prime.shapes.M3EShapes
import java.util.concurrent.Executors

class SettingsAccountActivity : BaseSettingsDetailActivity() {

    private lateinit var b: ActivitySettingsAccountBinding
    private var currentAccountId = ""
    private var currentNameInDB = ""
    private var currentUsernameInDB = ""
    private var currentStatusInDB = ""
    private var currentEmailInDB = ""
    private var currentPassInDB = ""
    private var isProgrammaticUpdate = false
    private val frameOptionCards = LinkedHashMap<String, Pair<MaterialCardView, TextView>>()
    private var lastPickerAvatarKey: String? = null
    private var lastHeaderCoverKey: String? = null
    private var topSystemInset = 0
    private var isStickyToolbarVisible = false
    private var lastAppliedBannerBlurPx = 0f
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val frameStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            runOnUiThread {
                bindHeroAvatarFrame()
                updateAvatarFrameSelectionUi()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySettingsAccountBinding.inflate(layoutInflater)
        setContentView(b.root)

        setupProfileChrome()
        applyAccentStyling()
        loadAccountStateIntoForm(forceResetFields = true)
        setupProfileActions()
        setupEditingListeners()
        setupAvatarFrameSection()
        setupProfilesSection()
        setupSessionActions()
        ColorAccentManager.tintViewTree(b.root, ColorAccentManager.getCurrentAccentColor(this))
        handleSearchHighlightIntent()
    }

    private fun setupProfileChrome() {
        val isDark = SettingsSupport.isDarkThemeActive(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setupEdgeToEdge(isDarkIcons = !isDark)
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)

        val baseColor = ContextCompat.getColor(this, R.color.prime_base)
        b.root.setBackgroundColor(baseColor)
        b.scrollAccountSettings.setBackgroundColor(baseColor)

        b.composeHeaderBackground.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                PrimeTheme(darkTheme = isDark) {
                    AnimatedBackground(darkTheme = isDark, ignoreSettingsToggle = false)
                }
            }
        }

        val overlayColor = getDefaultBlurOverlayColor(this)
        b.blurStickyToolbar.setupBlur(b.root, 20f, overlayColor, window.decorView.background)
        setBlurAutoUpdateSafe(b.blurStickyToolbar, false)

        val density = resources.displayMetrics.density
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val safeTop = maxOf(sysBars.top, cutout.top)
            val bottomInset = maxOf(sysBars.bottom, ime.bottom)
            topSystemInset = safeTop

            b.headerStaticBlock.updatePadding(top = 0)
            val headerLp = b.headerStaticBlock.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
            val targetHeaderTop = safeTop + (56 * density).toInt()
            if (headerLp != null && headerLp.topMargin != targetHeaderTop) {
                headerLp.topMargin = targetHeaderTop
                b.headerStaticBlock.layoutParams = headerLp
            }

            b.blurStickyToolbar.updatePadding(top = safeTop)
            b.layoutAccountScrollContent.updatePadding(
                left = cutout.left,
                right = cutout.right,
                bottom = bottomInset + (36 * density).toInt()
            )
            insets
        }
        ViewCompat.requestApplyInsets(b.root)

        b.scrollAccountSettings.setOnScrollChangeListener(
            NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, _ ->
                updateProfileScrollVisuals(scrollY)
            }
        )
    }

    private fun updateProfileScrollVisuals(scrollY: Int) {
        val density = resources.displayMetrics.density
        val sheet = b.vProfileSheetBackground
        val sheetTopInScroll = sheet.top.toFloat()

        val threshold = (190f * density).toInt()
        val shouldShowToolbar = scrollY > threshold
        if (shouldShowToolbar != isStickyToolbarVisible) {
            isStickyToolbarVisible = shouldShowToolbar
            if (shouldShowToolbar) {
                setBlurAutoUpdateSafe(b.blurStickyToolbar, true)
                b.blurStickyToolbar.visibility = View.VISIBLE
                b.blurStickyToolbar.alpha = 0f
                b.blurStickyToolbar.animate()
                    .alpha(1f)
                    .setDuration(180)
                    .setInterpolator(FastOutSlowInInterpolator())
                    .setListener(null)
                    .start()
            } else {
                b.blurStickyToolbar.animate()
                    .alpha(0f)
                    .setDuration(160)
                    .setInterpolator(FastOutSlowInInterpolator())
                    .setListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            if (!isStickyToolbarVisible) {
                                b.blurStickyToolbar.visibility = View.GONE
                                setBlurAutoUpdateSafe(b.blurStickyToolbar, false)
                            }
                        }
                    })
                    .start()
            }
        }

        if (PrimeTransitions.areAnimationsDisabled(this) || sheetTopInScroll <= 0f) {
            return
        }

        val collapseRange = (210f * density)
        val rawT = (scrollY / collapseRange).coerceIn(0f, 1f)
        val t = rawT * rawT * (3f - 2f * rawT)

        val bannerHeight = b.composeHeaderBackground.height.toFloat().coerceAtLeast(240f * density)
        val bannerScale = (1f + 0.20f * t).coerceIn(1f, 1.45f)
        val pivotX = b.composeHeaderBackground.width * 0.5f

        b.composeHeaderBackground.pivotX = pivotX
        b.composeHeaderBackground.pivotY = 0f
        b.composeHeaderBackground.scaleX = bannerScale
        b.composeHeaderBackground.scaleY = bannerScale

        b.ivHeroCover.pivotX = pivotX
        b.ivHeroCover.pivotY = 0f
        b.ivHeroCover.scaleX = bannerScale
        b.ivHeroCover.scaleY = bannerScale

        b.vBannerGlassOverlay.pivotX = pivotX
        b.vBannerGlassOverlay.pivotY = 0f
        b.vBannerGlassOverlay.scaleX = bannerScale
        b.vBannerGlassOverlay.scaleY = bannerScale
        val maxGlassAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.28f else 0.58f
        b.vBannerGlassOverlay.alpha = maxGlassAlpha * t

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val rawRadius = 18f * density * t
            val quantizedRadius = kotlin.math.round(rawRadius * 2f) / 2f
            if (quantizedRadius != lastAppliedBannerBlurPx) {
                lastAppliedBannerBlurPx = quantizedRadius
                if (quantizedRadius <= 0.5f) {
                    b.composeHeaderBackground.setRenderEffect(null)
                    b.ivHeroCover.setRenderEffect(null)
                } else {
                    val effect = RenderEffect.createBlurEffect(
                        quantizedRadius,
                        quantizedRadius,
                        Shader.TileMode.CLAMP
                    )
                    b.composeHeaderBackground.setRenderEffect(effect)
                    b.ivHeroCover.setRenderEffect(effect)
                }
            }
        }
        // Subtle parallax shift on the hero block when scrolling away
        b.headerStaticBlock.alpha = (1f - t * 0.9f).coerceIn(0f, 1f)
        b.headerStaticBlock.translationY = -scrollY * 0.14f
        if (bannerHeight > 0f && scrollY <= 0) {
            b.headerStaticBlock.translationY = 0f
        }
    }

    private fun handleSearchHighlightIntent() {
        val targetName = intent?.getStringExtra(EXTRA_TARGET_VIEW_ID_NAME)?.takeIf { it.isNotBlank() } ?: return
        val fallbackName = intent?.getStringExtra(EXTRA_FALLBACK_VIEW_ID_NAME)?.takeIf { it.isNotBlank() }
        val targetId = resources.getIdentifier(targetName, "id", packageName)
            .takeIf { it != 0 }
            ?: fallbackName?.let { resources.getIdentifier(it, "id", packageName) }
            ?: return
        val targetView = b.root.findViewById<View>(targetId) ?: return
        b.scrollAccountSettings.postDelayed({
            if (!isFinishing && !isDestroyed) {
                scrollAndFocusView(targetView)
            }
        }, 260L)
    }

    private fun scrollAndFocusView(target: View) {
        val scrollRect = Rect()
        b.scrollAccountSettings.getHitRect(scrollRect)
        var y = 0
        var cur: View? = target
        while (cur != null && cur !== b.scrollAccountSettings.getChildAt(0)) {
            y += cur.top
            cur = cur.parent as? View
        }
        val offset = (topSystemInset + (84 * resources.displayMetrics.density).toInt())
        b.scrollAccountSettings.smoothScrollTo(0, (y - offset).coerceAtLeast(0))
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter().apply {
            addAction(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED)
            addAction("com.messenger.prime.ANIMATIONS_TOGGLED")
        }
        ContextCompat.registerReceiver(this, frameStateReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        if (::b.isInitialized) {
            applyBlurIntensity(b.blurStickyToolbar, 20f)
            setBlurAutoUpdateSafe(b.blurStickyToolbar, isStickyToolbarVisible && b.blurStickyToolbar.isVisible)
        }

        val latestAccountId = AccountManager.getCurrentAccountId(this)
        loadAccountStateIntoForm(forceResetFields = latestAccountId != currentAccountId)
        val pickerKey = "${AvatarManager.getMyAvatarUri(this).orEmpty()}|$currentNameInDB"
        if (pickerKey != lastPickerAvatarKey) {
            setupAvatarFrameSection()
        } else {
            updateAvatarFrameSelectionUi()
        }
        bindHeroAvatarFrame()
        setupProfilesSection()
    }

    override fun onPause() {
        try {
            unregisterReceiver(frameStateReceiver)
        } catch (_: Exception) {}
        if (::b.isInitialized) {
            setBlurAutoUpdateSafe(b.blurStickyToolbar, false)
            AvatarFrameHelper.stopFrameRotation(b.avatarFrameAccount)
        }
        super.onPause()
    }

    override fun onDestroy() {
        ioExecutor.shutdownNow()
        if (::b.isInitialized) {
            AvatarFrameHelper.stopFrameRotation(b.avatarFrameAccount)
        }
        super.onDestroy()
    }

    private fun applyAccentStyling() {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val dividerColor = ContextCompat.getColor(this, R.color.prime_divider)
        val dangerColor = ContextCompat.getColor(this, R.color.prime_danger)

        SettingsSupport.applyM3EBadgeIcon(b.ivIconAccountCard, accentColor, M3EShapes.circle, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconAvatarFrame, accentColor, M3EShapes.sunny, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconProfilesCard, accentColor, M3EShapes.cookie6Sided, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconSessionLogout, dangerColor, M3EShapes.square, isDark)

        b.tvTitleAccountCard.setTextColor(accentColor)
        b.tvTitleAvatarFrame.setTextColor(accentColor)
        b.tvTitleProfilesCard.setTextColor(accentColor)
        b.tvHeroUsername.setTextColor(accentColor)

        b.btnSaveAccount.backgroundTintList = ColorStateList.valueOf(accentColor)
        b.btnSaveAccount.setTextColor(ColorAccentManager.getOnAccentColor(accentColor))

        b.btnAddProfile.strokeColor = ColorStateList.valueOf(dividerColor)
        b.btnAddProfile.setTextColor(accentColor)
        b.btnAddProfile.iconTint = ColorStateList.valueOf(accentColor)

        b.inputLayoutUsername.setPrefixTextColor(ColorStateList.valueOf(accentColor))

        val strokeStates = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_focused),
                intArrayOf()
            ),
            intArrayOf(accentColor, dividerColor)
        )
        listOf(
            b.inputLayoutName,
            b.inputLayoutUsername,
            b.inputLayoutStatus,
            b.inputLayoutEmail,
            b.inputLayoutPassword
        ).forEach { til ->
            til.setBoxStrokeColorStateList(strokeStates)
        }

        b.cardAccountSession.addBounceTouchEffect()
    }

    private fun loadAccountStateIntoForm(forceResetFields: Boolean) {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = AccountManager.getCurrentAccountId(this)
        val defaultMe = getString(R.string.settings_default_me)

        val dbPass = sharedPrefs.getString(currentUser, "") ?: ""
        val dbName = sharedPrefs.getString("${currentUser}_name", null)
            ?: sharedPrefs.getString("my_name", null)
            ?: sharedPrefs.getString("my_local_name", null)
            ?: sharedPrefs.getString("current_user_name", null)
            ?: defaultMe
        val dbUsername = AccountManager.normalizeUsername(
            sharedPrefs.getString("${currentUser}_username", null)
                ?: sharedPrefs.getString("my_username", null)
                ?: if (!currentUser.startsWith("prime_")) currentUser else ""
        )
        val dbStatus = AccountManager.getMyStatus(this)
        val dbEmail = AccountManager.normalizeEmail(
            sharedPrefs.getString("${currentUser}_email", null)
                ?: sharedPrefs.getString("my_email", null)
        )

        currentAccountId = currentUser
        currentNameInDB = dbName
        currentUsernameInDB = dbUsername
        currentStatusInDB = dbStatus
        currentEmailInDB = dbEmail
        currentPassInDB = dbPass

        if (forceResetFields) {
            isProgrammaticUpdate = true
            b.etSettingsName.setText(currentNameInDB)
            b.etSettingsUsername.setText(currentUsernameInDB)
            b.etSettingsStatus.setText(currentStatusInDB)
            b.etSettingsEmail.setText(currentEmailInDB)
            b.etSettingsPassword.setText(currentPassInDB)
            clearFieldErrors()
            isProgrammaticUpdate = false
        }

        val previewName = b.etSettingsName.text?.toString()?.trim().orEmpty()
        val previewUsername = AccountManager.normalizeUsername(b.etSettingsUsername.text?.toString())
        val previewStatus = b.etSettingsStatus.text?.toString()?.trim().orEmpty()
        bindHeroAccountPreview(previewName, previewUsername, previewStatus)
        checkAccountChanges()
    }

    private fun bindHeroAccountPreview(displayName: String, username: String, status: String = "") {
        val safeName = displayName.ifBlank { currentNameInDB.ifBlank { getString(R.string.settings_default_me) } }
        b.tvHeroAccountName.text = safeName
        b.tvStickyName.text = safeName

        val cleanUsername = AccountManager.normalizeUsername(username)
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        if (cleanUsername.isNotEmpty()) {
            b.tvHeroUsername.text = "@$cleanUsername"
            b.tvHeroUsername.setTextColor(accentColor)
            b.tvStickyStatus.text = "@$cleanUsername"
            b.cardAccountUsername.isClickable = true
        } else {
            b.tvHeroUsername.setText(R.string.settings_account_username_not_set)
            b.tvHeroUsername.setTextColor(ContextCompat.getColor(this, R.color.prime_text_secondary))
            b.tvStickyStatus.text = "в сети"
            b.cardAccountUsername.isClickable = false
        }

        val displayStatus = status.ifBlank { currentStatusInDB }
        if (displayStatus.isNotBlank()) {
            b.tvHeroStatus.text = displayStatus
            b.cardAccountBio.visibility = View.VISIBLE
        } else {
            b.cardAccountBio.visibility = View.GONE
        }

        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val coverUri = sharedPrefs.getString("${currentAccountId}_cover", null)?.takeIf { it.isNotBlank() }
            ?: sharedPrefs.getString("my_profile_cover", null)?.takeIf { it.isNotBlank() }
        if (!coverUri.isNullOrEmpty()) {
            val (model, file) = parseAvatarModelAndFile(coverUri)
            if (model != null && (file == null || file.exists())) {
                val coverKey = if (file != null && file.exists()) {
                    "${file.absolutePath}_${file.lastModified()}"
                } else {
                    coverUri
                }
                if (lastHeaderCoverKey != coverKey || b.ivHeroCover.visibility != View.VISIBLE || b.ivHeroCover.drawable == null) {
                    lastHeaderCoverKey = coverKey
                    b.ivHeroCover.visibility = View.VISIBLE
                    Glide.with(this)
                        .load(model)
                        .signature(ObjectKey(coverKey))
                        .centerCrop()
                        .dontAnimate()
                        .into(b.ivHeroCover)
                }
            } else {
                lastHeaderCoverKey = null
                b.ivHeroCover.visibility = View.GONE
            }
        } else {
            lastHeaderCoverKey = null
            b.ivHeroCover.visibility = View.GONE
        }

        val avatarUri = AvatarManager.getMyAvatarUri(this)
        b.avatarFrameAccount.rotation = 0f
        b.ivHeroAvatar.rotation = 0f
        b.tvHeroAvatarInitials.rotation = 0f

        if (!avatarUri.isNullOrEmpty()) {
            b.ivHeroAvatar.visibility = View.VISIBLE
            b.tvHeroAvatarInitials.visibility = View.GONE
            val heroSizePx = (240 * resources.displayMetrics.density).toInt()
            AvatarFrameHelper.loadFullBleedAvatar(this, avatarUri, b.ivHeroAvatar, safeName, heroSizePx)
        } else {
            b.ivHeroAvatar.visibility = View.GONE
            b.tvHeroAvatarInitials.visibility = View.VISIBLE
            b.tvHeroAvatarInitials.text = safeName.take(1).uppercase()
            b.tvHeroAvatarInitials.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 0f
                setColor(ColorAccentManager.getAvatarColor(safeName))
            }
        }
        bindHeroAvatarFrame()
    }

    private fun bindHeroAvatarFrame() {
        AvatarFrameHelper.bindFrameLayout(b.avatarFrameAccount, this)
        AvatarFrameHelper.syncFrameRotation(b.avatarFrameAccount, this)
    }

    private fun openMyAvatarInMediaPlayer() {
        val history = AvatarHistoryManager.getMyAvatarHistory(this)
            .filter { it.isNotBlank() }
            .toMutableList()
        val current = AvatarManager.getMyAvatarUri(this)
        if (!current.isNullOrBlank() && history.none { AvatarHistoryManager.isSameAvatarPath(it, current) }) {
            history.add(0, current)
        }
        if (history.isEmpty()) {
            PrimeNotification.show(this, "Фото профиля ещё не добавлено")
            return
        }
        val safeName = currentNameInDB.ifBlank { getString(R.string.settings_default_me) }
        val mediaList = history.mapIndexed { idx, path ->
            ChatMessage(
                "Аватар профиля",
                if (idx == 0) "Это вы" else "Предыдущий аватар",
                safeName,
                true,
                null,
                0L,
                path,
                "my_avatar_preview_$idx"
            ).apply {
                messageType = ChatMessage.MessageType.IMAGE
            }
        }
        MediaPlayerActivity.setSharedMediaList(mediaList, 0)
        val rect = Rect()
        b.photoCard.getGlobalVisibleRect(rect)
        val intent = Intent(this, MediaPlayerActivity::class.java).apply {
            putExtra(MediaPlayerActivity.EXTRA_MEDIA_ID, "my_avatar_preview_0")
            if (!rect.isEmpty) {
                putExtra(MediaPlayerActivity.EXTRA_RECT, rect)
                putExtra(MediaPlayerActivity.EXTRA_CORNER_RADIUS_PX, 104f * resources.displayMetrics.density)
                putExtra(MediaPlayerActivity.EXTRA_MEDIA_ASPECT, 1f)
            }
        }
        PrimeTransitions.startMediaActivityWithHero(this, intent)
    }

    private fun setupProfileActions() {
        b.btnHeroBack.setOnClickListener { finish() }
        b.btnStickyBack.setOnClickListener { finish() }
        b.btnHeroViewPhoto.setOnClickListener { openMyAvatarInMediaPlayer() }
        b.photoCard.setOnClickListener { openMyAvatarInMediaPlayer() }
        b.btnHeroEditProfile.setOnClickListener {
            scrollAndFocusView(b.cardAccountForm)
            b.etSettingsName.postDelayed({
                if (!isFinishing && !isDestroyed) {
                    b.etSettingsName.requestFocus()
                    b.etSettingsName.setSelection(b.etSettingsName.text?.length ?: 0)
                    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(b.etSettingsName, 0)
                }
            }, 220L)
        }
        b.cardAccountBio.setOnClickListener {
            scrollAndFocusView(b.inputLayoutStatus)
            b.etSettingsStatus.requestFocus()
        }
        b.cardAccountUsername.setOnClickListener {
            val cleanUsername = AccountManager.normalizeUsername(b.etSettingsUsername.text?.toString())
                .ifBlank { currentUsernameInDB }
            if (cleanUsername.isEmpty()) return@setOnClickListener
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("username", "@$cleanUsername"))
            PrimeNotification.show(this, getString(R.string.settings_account_username_copied, cleanUsername))
        }
    }

    private fun setupAvatarFrameSection() {
        b.containerAvatarFrameOptions.removeAllViews()
        frameOptionCards.clear()

        val density = resources.displayMetrics.density
        val cardWidth = (92 * density).toInt()
        val marginEndPx = (8 * density).toInt()
        val padH = (8 * density).toInt()
        val padV = (10 * density).toInt()
        val previewSize = (56 * density).toInt()
        val avatarUri = AvatarManager.getMyAvatarUri(this)
        val previewName = currentNameInDB.ifBlank { getString(R.string.settings_default_me) }
        lastPickerAvatarKey = "${avatarUri.orEmpty()}|$currentNameInDB"

        AvatarFrameHelper.AVAILABLE_FRAMES.forEach { option ->
            val card = MaterialCardView(this).apply {
                tag = "do_not_tint"
                layoutParams = LinearLayout.LayoutParams(cardWidth, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = marginEndPx
                }
                radius = 16f * density
                cardElevation = 0f
                isClickable = true
                isFocusable = true
            }

            val content = LinearLayout(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                )
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(padH, padV, padH, padV)
            }

            val previewFrame = AvatarFrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(previewSize, previewSize)
                tag = "do_not_tint"
                setPassthrough(false)
                isClickable = false
                isFocusable = false
                AvatarFrameHelper.bindFrameLayout(this, this@SettingsAccountActivity, frameKey = option.key)
            }

            if (!avatarUri.isNullOrEmpty()) {
                val previewImage = ImageView(this).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    isClickable = false
                    isFocusable = false
                }
                AvatarFrameHelper.loadFullBleedAvatar(
                    context = this,
                    avatarSource = avatarUri,
                    imageView = previewImage,
                    fallbackName = previewName,
                    sizePx = previewSize
                )
                previewFrame.addView(previewImage)
            } else {
                val previewInitials = TextView(this).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                    gravity = Gravity.CENTER
                    text = previewName.take(1).uppercase()
                    textSize = 18f
                    setTextColor(Color.WHITE)
                    typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 0f
                        setColor(ColorAccentManager.getAvatarColor(previewName))
                    }
                }
                previewFrame.addView(previewInitials)
            }

            val label = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (8 * density).toInt()
                }
                text = getString(option.nameRes)
                textSize = 12f
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                fontFeatureSettings = "tnum"
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            }

            content.addView(previewFrame)
            content.addView(label)
            card.addView(content)
            card.addBounceTouchEffect()
            card.setOnClickListener {
                AvatarFrameHelper.setSavedFrameKey(this, option.key)
                bindHeroAvatarFrame()
                updateAvatarFrameSelectionUi()
                ioExecutor.execute {
                    BluetoothSocketHolder.notifyProfileMetadataChanged(applicationContext)
                }
            }

            b.containerAvatarFrameOptions.addView(card)
            frameOptionCards[option.key] = card to label
        }

        b.btnResetAvatarFrame.setOnClickListener {
            AvatarFrameHelper.setSavedFrameKey(this, AvatarFrameHelper.DEFAULT_FRAME_KEY)
            bindHeroAvatarFrame()
            updateAvatarFrameSelectionUi()
            ioExecutor.execute {
                BluetoothSocketHolder.notifyProfileMetadataChanged(applicationContext)
            }
        }

        updateAvatarFrameSelectionUi()
    }

    private fun updateAvatarFrameSelectionUi() {
        val savedKey = AvatarFrameHelper.getSavedFrameKey(this)
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val baseCardBg = ContextCompat.getColor(this, R.color.prime_base)
        val selectedCardBg = ColorUtils.blendARGB(baseCardBg, accentColor, if (isDark) 0.16f else 0.08f)
        val dividerColor = ContextCompat.getColor(this, R.color.prime_divider)
        val primaryText = ContextCompat.getColor(this, R.color.prime_text_primary)
        val density = resources.displayMetrics.density
        val activeStroke = (2f * density).toInt().coerceAtLeast(1)
        val inactiveStroke = (1f * density).toInt().coerceAtLeast(1)

        b.tvAvatarFrameValue.text = AvatarFrameHelper.getDisplayName(this, savedKey)
        b.btnResetAvatarFrame.visibility =
            if (savedKey != AvatarFrameHelper.DEFAULT_FRAME_KEY) View.VISIBLE else View.GONE

        frameOptionCards.forEach { (key, pair) ->
            val (card, label) = pair
            val selected = key == savedKey
            card.setCardBackgroundColor(if (selected) selectedCardBg else baseCardBg)
            card.strokeWidth = if (selected) activeStroke else inactiveStroke
            card.strokeColor = if (selected) accentColor else dividerColor
            label.setTextColor(if (selected) accentColor else primaryText)
        }
    }

    private fun clearFieldErrors() {
        b.inputLayoutName.error = null
        b.inputLayoutUsername.error = null
        b.inputLayoutEmail.error = null
        b.inputLayoutPassword.error = null
    }

    private fun setupEditingListeners() {
        val textWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (isProgrammaticUpdate) return
                clearFieldErrors()
                checkAccountChanges()
                val liveName = b.etSettingsName.text?.toString()?.trim().orEmpty()
                val liveUsername = AccountManager.normalizeUsername(b.etSettingsUsername.text?.toString())
                val liveStatus = b.etSettingsStatus.text?.toString()?.trim().orEmpty()
                bindHeroAccountPreview(liveName, liveUsername, liveStatus)
            }
            override fun afterTextChanged(s: Editable?) {}
        }
        b.etSettingsName.addTextChangedListener(textWatcher)
        b.etSettingsUsername.addTextChangedListener(textWatcher)
        b.etSettingsStatus.addTextChangedListener(textWatcher)
        b.etSettingsEmail.addTextChangedListener(textWatcher)
        b.etSettingsPassword.addTextChangedListener(textWatcher)

        b.etSettingsName.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                b.etSettingsUsername.requestFocus()
                true
            } else false
        }

        b.etSettingsUsername.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                b.etSettingsStatus.requestFocus()
                true
            } else false
        }

        b.etSettingsStatus.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                b.etSettingsEmail.requestFocus()
                true
            } else false
        }

        b.etSettingsEmail.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                b.etSettingsPassword.requestFocus()
                true
            } else false
        }

        b.etSettingsPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                if (b.btnSaveAccount.visibility == View.VISIBLE) {
                    b.btnSaveAccount.performClick()
                } else {
                    clearInputFocus()
                }
                true
            } else false
        }

        b.btnSaveAccount.setOnClickListener {
            val newName = b.etSettingsName.text?.toString()?.trim().orEmpty()
            val newUsername = AccountManager.normalizeUsername(b.etSettingsUsername.text?.toString())
            val newStatus = b.etSettingsStatus.text?.toString()?.trim().orEmpty()
            val newEmail = AccountManager.normalizeEmail(b.etSettingsEmail.text?.toString())
            val newPass = b.etSettingsPassword.text?.toString().orEmpty()
            val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)

            val errorName = ValidationUtils.validateName(newName)
            val errorUsername = ValidationUtils.validateUsername(newUsername, sharedPrefs, currentAccountId)
            val errorEmail = if (newEmail.isNotBlank() || currentEmailInDB.isNotBlank()) {
                ValidationUtils.validateEmail(newEmail, sharedPrefs, currentAccountId)
            } else {
                null
            }
            val errorPass = ValidationUtils.validatePassword(newPass)

            if (errorName != null || errorUsername != null || errorEmail != null || errorPass != null) {
                val firstInvalid: TextInputLayout? = listOfNotNull(
                    errorName?.let {
                        b.inputLayoutName.error = it
                        b.inputLayoutName.shake()
                        b.inputLayoutName
                    },
                    errorUsername?.let {
                        b.inputLayoutUsername.error = it
                        b.inputLayoutUsername.shake()
                        b.inputLayoutUsername
                    },
                    errorEmail?.let {
                        b.inputLayoutEmail.error = it
                        b.inputLayoutEmail.shake()
                        b.inputLayoutEmail
                    },
                    errorPass?.let {
                        b.inputLayoutPassword.error = it
                        b.inputLayoutPassword.shake()
                        b.inputLayoutPassword
                    }
                ).firstOrNull()
                firstInvalid?.editText?.requestFocus()
                return@setOnClickListener
            }

            AccountManager.updateAccountCredentials(
                context = this,
                accountId = currentAccountId,
                newEmail = newEmail,
                newUsername = newUsername,
                newDisplayName = newName,
                newPassword = newPass,
                newStatus = newStatus
            )

            currentNameInDB = newName
            currentUsernameInDB = newUsername
            currentStatusInDB = newStatus
            currentEmailInDB = newEmail
            currentPassInDB = newPass

            isProgrammaticUpdate = true
            if (b.etSettingsName.text?.toString() != newName) b.etSettingsName.setText(newName)
            if (b.etSettingsUsername.text?.toString() != newUsername) b.etSettingsUsername.setText(newUsername)
            if (b.etSettingsStatus.text?.toString() != newStatus) b.etSettingsStatus.setText(newStatus)
            if (b.etSettingsEmail.text?.toString() != newEmail) b.etSettingsEmail.setText(newEmail)
            isProgrammaticUpdate = false

            bindHeroAccountPreview(newName, newUsername, newStatus)
            setupProfilesSection()

            ioExecutor.execute {
                SettingsSupport.sendProfileUpdateOverBluetooth(applicationContext)
            }

            PrimeNotification.show(this, getString(R.string.settings_account_updated_short))
            clearInputFocus()
            checkAccountChanges()
        }

        checkAccountChanges()
    }

    private fun clearInputFocus() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val focused = currentFocus ?: b.etSettingsName
        imm.hideSoftInputFromWindow(focused.windowToken, 0)
        b.etSettingsName.clearFocus()
        b.etSettingsUsername.clearFocus()
        b.etSettingsStatus.clearFocus()
        b.etSettingsEmail.clearFocus()
        b.etSettingsPassword.clearFocus()
    }

    private fun checkAccountChanges() {
        val newName = b.etSettingsName.text?.toString()?.trim().orEmpty()
        val newUsername = AccountManager.normalizeUsername(b.etSettingsUsername.text?.toString())
        val newStatus = b.etSettingsStatus.text?.toString()?.trim().orEmpty()
        val newEmail = AccountManager.normalizeEmail(b.etSettingsEmail.text?.toString())
        val newPass = b.etSettingsPassword.text?.toString().orEmpty()

        val nameChanged = newName != currentNameInDB
        val usernameChanged = newUsername != currentUsernameInDB
        val statusChanged = newStatus != currentStatusInDB
        val emailChanged = newEmail != currentEmailInDB
        val passChanged = newPass != currentPassInDB

        val show = (nameChanged || usernameChanged || statusChanged || emailChanged || passChanged) &&
            newName.isNotEmpty()
        b.btnSaveAccount.visibility = if (show) View.VISIBLE else View.GONE
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val v = currentFocus
            if (v is EditText) {
                val outRect = Rect()
                v.getGlobalVisibleRect(outRect)
                if (!outRect.contains(event.rawX.toInt(), event.rawY.toInt())) {
                    v.clearFocus()
                    val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.hideSoftInputFromWindow(v.windowToken, 0)
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun setupProfilesSection() {
        b.containerProfilesList.removeAllViews()
        val savedAccounts = AccountManager.getSavedAccounts(this)
        val density = resources.displayMetrics.density
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)

        b.btnAddProfile.setOnClickListener {
            val intent = Intent(this, LoginActivity::class.java).apply {
                putExtra("IS_ADDING_NEW_ACCOUNT", true)
            }
            startActivity(intent)
            PrimeTransitions.applyOpenTransition(this)
        }

        if (savedAccounts.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = getString(R.string.settings_account_profiles_empty)
                setTextColor(ContextCompat.getColor(context, R.color.prime_text_secondary))
                textSize = 13f
                setPadding(0, (8 * density).toInt(), 0, (8 * density).toInt())
            }
            b.containerProfilesList.addView(emptyTv)
            return
        }

        savedAccounts.forEach { account ->
            val row = layoutInflater.inflate(R.layout.item_settings_profile_row, b.containerProfilesList, false)
            row.outlineProvider = ViewOutlineProvider.BACKGROUND
            row.clipToOutline = true

            val ivAvatar = row.findViewById<com.google.android.material.imageview.ShapeableImageView>(R.id.ivProfileRowAvatar)
            val tvInitials = row.findViewById<TextView>(R.id.tvProfileRowInitials)
            val tvName = row.findViewById<TextView>(R.id.tvProfileRowName)
            val tvEmail = row.findViewById<TextView>(R.id.tvProfileRowEmail)
            val tvActiveBadge = row.findViewById<TextView>(R.id.tvProfileActiveBadge)
            val btnDelete = row.findViewById<ImageView>(R.id.btnDeleteProfile)

            tvName.text = account.displayName
            val subText = buildString {
                if (account.username.isNotBlank()) append("@${account.username}")
                if (account.email.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(account.email)
                }
                if (isEmpty()) append(account.id)
            }
            tvEmail.text = subText

            val radiusPx = getAvatarCornerRadiusPx(this, (48 * density).toInt())
            if (!account.avatarUri.isNullOrEmpty()) {
                ivAvatar.visibility = View.VISIBLE
                tvInitials.visibility = View.GONE
                loadAvatarIntoView(this, account.avatarUri, ivAvatar, account.displayName)
            } else {
                ivAvatar.visibility = View.GONE
                tvInitials.visibility = View.VISIBLE
                tvInitials.text = account.displayName.take(1).uppercase()
                tvInitials.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = radiusPx.toFloat()
                    setColor(ColorAccentManager.getAvatarColor(account.displayName))
                }
            }

            if (account.isActive) {
                tvActiveBadge.visibility = View.VISIBLE
                tvActiveBadge.backgroundTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, if (isDark) 48 else 28))
                tvActiveBadge.setTextColor(accentColor)
                btnDelete.visibility = View.GONE
                row.backgroundTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, if (isDark) 32 else 16))
                row.isClickable = false
                row.isFocusable = false
            } else {
                tvActiveBadge.visibility = View.GONE
                btnDelete.visibility = View.VISIBLE
                row.backgroundTintList = null
                row.setOnClickListener {
                    if (AccountManager.switchActiveAccount(this, account.id, notifyBroadcasts = true)) {
                        PrimeNotification.show(this, getString(R.string.settings_account_switched_format, account.displayName))
                        val intent = Intent(this, ChatListActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        startActivity(intent)
                        PrimeTransitions.applyOpenTransition(this)
                        finishAffinity()
                    }
                }
                btnDelete.setOnClickListener {
                    PrimeBlurDialog.show(
                        activity = this,
                        title = getString(R.string.settings_account_remove_profile_title),
                        message = getString(R.string.settings_account_remove_profile_msg, account.displayName),
                        positiveText = getString(R.string.action_delete),
                        negativeText = getString(R.string.common_no),
                        isPositiveDanger = true,
                        onPositive = {
                            AccountManager.removeAccount(this, account.id)
                            PrimeNotification.show(this, getString(R.string.settings_account_removed_short))
                            setupProfilesSection()
                        }
                    )
                }
            }

            b.containerProfilesList.addView(row)
        }
    }

    private fun setupSessionActions() {
        b.rowAccountLogout.setOnClickListener {
            PrimeBlurDialog.show(
                activity = this,
                title = getString(R.string.settings_logout_prompt_title),
                message = getString(R.string.settings_logout_prompt_msg),
                positiveText = getString(R.string.common_yes),
                negativeText = getString(R.string.common_no),
                isPositiveDanger = true,
                onPositive = {
                    try {
                        BluetoothConnectionManager.getInstance().broadcastPacket(9.toByte(), "DISCONNECT".toByteArray(Charsets.UTF_8))
                        BluetoothConnectionManager.getInstance().disconnect()
                        BluetoothSocketHolder.clearSocket()
                        PrimeBluetoothService.stopService(this)
                    } catch (_: Exception) {}
                    AccountManager.signOutCurrentSession(this)
                    startActivity(Intent(this, LoginActivity::class.java))
                    PrimeTransitions.applyOpenTransition(this)
                    finishAffinity()
                }
            )
        }
    }
}
