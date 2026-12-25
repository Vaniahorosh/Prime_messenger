package com.messenger.prime

import android.animation.Animator
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.google.android.material.card.MaterialCardView
import com.messenger.prime.browser.BrowserPreferences
import com.messenger.prime.databinding.ActivitySettingsContentBinding
import com.messenger.prime.shapes.M3EDrawable
import com.messenger.prime.shapes.M3EShapes
import eightbitlab.com.blurview.BlurView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class SettingsActivity : AppCompatActivity() {

    private var binding: ActivitySettingsContentBinding? = null

    private var isClosing = false
    private val isPhotoMenuMode = mutableStateOf(false)
    private val wobbleAnimators = mutableListOf<Animator>()

    private var currentAvatarUri: String? = null
    private var currentNameInDB: String = ""
    private var currentLoginInDB: String = ""
    private var currentAvatarIndex = 0
    private var avatarCollageAdapter: AvatarCollageAdapter? = null
    private var isUpdatingAvatarPager = false
    private val btSyncHandler = Handler(Looper.getMainLooper())
    private var lastAdaptiveLayoutSig: String? = null
    private val btSyncRunnable = Runnable {
        val appCtx = applicationContext
        lifecycleScope.launch(Dispatchers.IO) {
            SettingsSupport.sendProfileUpdateOverBluetooth(appCtx)
        }
    }

    private var initialTheme: String = "system"
    private var initialAccentColor: Int = 0
    private var initialLanguageTag: String = ""
    private var latestBottomInset: Int = 0
    private var activePhotoPickerSheet: PhotoPickerBottomSheet? = null
    private var headerMotionController: ProfileHeaderMotionController? = null
    private var lastHasAvatarPhoto: Boolean? = null
    private var bannerGlassOverlay: View? = null
    private var topBlurContainer: TopBlurGradientLayout? = null
    private var topBlurView: BlurView? = null
    private var topBlurInitialized = false
    private var lastAppliedBannerBlurPx = -1f
    private var currentAvatarExpandProgress = 0f
    private var isTwoPaneHubLayout: Boolean = false
    private var isPickerForCover: Boolean = false
    private var cachedSearchEntries: List<SettingsSearchRegistry.ResolvedSearchEntry>? = null
    private var activeSearchQuery: String = ""
    private var isSearchImeVisible: Boolean = false
    private var touchDownOutsideSearch: Boolean = false
    private var touchDownRawX: Float = 0f
    private var touchDownRawY: Float = 0f

    private val photoEditorLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK && result.data != null) {
                val data = result.data
                var uriStr = data?.getStringExtra("EDITED_IMAGE_URI")
                if (uriStr.isNullOrEmpty()) uriStr = data?.getStringExtra("EXTRA_IMAGE_URI")
                if (uriStr.isNullOrEmpty() && data?.data != null) uriStr = data?.data.toString()

                if (!uriStr.isNullOrEmpty()) {
                    val isGif = uriStr.lowercase().contains(".gif")
                    val ext = if (isGif) ".gif" else ".jpg"
                    val timestamp = System.currentTimeMillis()

                    lifecycleScope.launch(Dispatchers.IO) {
                        val permanentAvatar = File(filesDir, "my_profile_avatar_${timestamp}$ext")
                        val tempAvatar = File(filesDir, "tmp_my_profile_avatar$ext")
                        try {
                            val srcUri = Uri.parse(uriStr)
                            val inputStream = try {
                                contentResolver.openInputStream(srcUri)
                            } catch (_: Exception) {
                                null
                            } ?: if (srcUri.scheme == "file" && srcUri.path != null) {
                                FileInputStream(File(srcUri.path!!))
                            } else {
                                FileInputStream(File(uriStr.removePrefix("file://")))
                            }

                            inputStream.use { input ->
                                FileOutputStream(tempAvatar).use { output ->
                                    input.copyTo(output)
                                    output.flush()
                                }
                            }
                            if (tempAvatar.exists() && tempAvatar.length() > 0) {
                                if (permanentAvatar.exists()) permanentAvatar.delete()
                                tempAvatar.renameTo(permanentAvatar)
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }

                        val permAvatarUri = Uri.fromFile(permanentAvatar).toString()
                        AvatarHistoryManager.addMyAvatar(this@SettingsActivity, permAvatarUri)
                        SettingsSupport.sendProfileUpdateOverBluetooth(applicationContext)

                        withContext(Dispatchers.Main) {
                            if (isFinishing || isDestroyed) return@withContext
                            currentAvatarIndex = 0
                            currentAvatarUri = permAvatarUri

                            binding?.let { updatePhotoCardImage(it) }
                            applyAvatarState(permAvatarUri)
                            sendBroadcast(Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(packageName))
                            PrimeNotification.show(
                                this@SettingsActivity,
                                getString(if (isGif) R.string.settings_avatar_gif_added else R.string.settings_avatar_added)
                            )
                        }
                    }
                }
            }
        }

    private fun setGifAvatarDirectly(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            val timestamp = System.currentTimeMillis()
            val permanentAvatar = File(filesDir, "my_profile_avatar_${timestamp}.gif")
            val tempAvatar = File(filesDir, "tmp_my_profile_avatar.gif")
            try {
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempAvatar).use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                }
                if (tempAvatar.exists() && tempAvatar.length() > 0) {
                    if (permanentAvatar.exists()) permanentAvatar.delete()
                    tempAvatar.renameTo(permanentAvatar)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            val permAvatarUri = Uri.fromFile(permanentAvatar).toString()
            AvatarHistoryManager.addMyAvatar(this@SettingsActivity, permAvatarUri)
            SettingsSupport.sendProfileUpdateOverBluetooth(applicationContext)

            withContext(Dispatchers.Main) {
                if (isFinishing || isDestroyed) return@withContext
                currentAvatarIndex = 0
                currentAvatarUri = permAvatarUri

                binding?.let { updatePhotoCardImage(it) }
                applyAvatarState(permAvatarUri)
                sendBroadcast(Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(packageName))
                PrimeNotification.show(
                    this@SettingsActivity,
                    getString(R.string.settings_avatar_gif_added)
                )
            }
        }
    }

    private val coverEditorLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                val coverUriStr = result.data?.getStringExtra("COVER_URI")
                val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
                val currentUser = sp.getString("current_user", "") ?: ""

                val finalCoverUri = if (!coverUriStr.isNullOrBlank()) {
                    coverUriStr
                } else {
                    sp.getString("${currentUser}_cover", null) ?: sp.getString("my_profile_cover", null)
                }

                if (!finalCoverUri.isNullOrBlank()) {
                    sp.edit()
                        .putString("${currentUser}_cover", finalCoverUri)
                        .putString("my_profile_cover", finalCoverUri)
                        .apply()
                }

                updateHeaderCover()
                val appCtx = applicationContext
                lifecycleScope.launch(Dispatchers.IO) {
                    SettingsSupport.sendProfileUpdateOverBluetooth(appCtx)
                }
                sendBroadcast(Intent("com.messenger.prime.COVER_CHANGED").setPackage(packageName))
                PrimeNotification.show(this, getString(R.string.settings_cover_updated_short))
            }
        }

    private val galleryPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            activePhotoPickerSheet?.refreshMedia()
        }

    private val pickImage =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            uri?.let { handlePickedMediaUri(it) }
        }

    private fun handlePickedMediaUri(uri: Uri) {
        if (isPickerForCover) {
            isPickerForCover = false
            val intent = Intent(this, CoverEditorActivity::class.java).apply {
                putExtra("EXTRA_IMAGE_URI", uri.toString())
            }
            coverEditorLauncher.launch(intent)
            PrimeTransitions.applyOpenTransition(this)
            return
        }

        val uriStr = uri.toString().lowercase()
        val mime = try {
            contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }
        val isGif = uriStr.endsWith(".gif") ||
            uriStr.contains("gif") ||
            "image/gif".equals(mime, ignoreCase = true)

        if (isGif) {
            setGifAvatarDirectly(uri)
        } else {
            val intent = Intent(this, PhotoEditorActivity::class.java).apply {
                setDataAndType(uri, mime ?: "image/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra("EXTRA_IMAGE_URI", uri.toString())
                putExtra("IS_PROFILE_PHOTO", true)
            }
            photoEditorLauncher.launch(intent)
            PrimeTransitions.applyOpenTransition(this)
        }
    }

    private fun updateBackCallbackState() {
        val searchFocused = binding?.etHubSearch?.hasFocus() == true
        backCallback.isEnabled = (headerMotionController?.isInExpandedMode() == true) ||
            isPhotoMenuMode.value ||
            isSearchImeVisible ||
            searchFocused ||
            activeSearchQuery.isNotBlank()
    }

    private fun dismissSearchKeyboardAndFocus() {
        val b = binding ?: return
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(b.etHubSearch.windowToken, 0)
        if (b.etHubSearch.hasFocus()) {
            b.etHubSearch.clearFocus()
        }
        updateBackCallbackState()
    }

    private fun isPointInsideView(view: View, rawX: Float, rawY: Float): Boolean {
        if (!view.isShown) return false
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        val x = rawX.toInt()
        val y = rawY.toInt()
        return x >= loc[0] && x <= loc[0] + view.width && y >= loc[1] && y <= loc[1] + view.height
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (headerMotionController?.onDispatchTouchEvent(ev) { cancelEv -> super.dispatchTouchEvent(cancelEv) } == true) {
            return true
        }
        val b = binding
        if (b != null && (isSearchImeVisible || b.etHubSearch.hasFocus())) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    touchDownRawX = ev.rawX
                    touchDownRawY = ev.rawY
                    touchDownOutsideSearch = !isPointInsideView(b.cardHubSearch, ev.rawX, ev.rawY)
                }
                MotionEvent.ACTION_UP -> {
                    if (touchDownOutsideSearch) {
                        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop.toFloat()
                        val dx = ev.rawX - touchDownRawX
                        val dy = ev.rawY - touchDownRawY
                        if (dx * dx + dy * dy <= touchSlop * touchSlop &&
                            !isPointInsideView(b.cardHubSearch, ev.rawX, ev.rawY)
                        ) {
                            dismissSearchKeyboardAndFocus()
                        }
                    }
                    touchDownOutsideSearch = false
                }
                MotionEvent.ACTION_CANCEL -> {
                    touchDownOutsideSearch = false
                }
            }
        } else if (ev.actionMasked == MotionEvent.ACTION_DOWN ||
            ev.actionMasked == MotionEvent.ACTION_UP ||
            ev.actionMasked == MotionEvent.ACTION_CANCEL
        ) {
            touchDownOutsideSearch = false
        }
        return super.dispatchTouchEvent(ev)
    }

    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (headerMotionController?.handleBackPressed() == true) {
                updateBackCallbackState()
                return
            }
            when (
                resolveSettingsBackAction(
                    isPhotoMenuOpen = isPhotoMenuMode.value,
                    isImeVisible = isSearchImeVisible,
                    isSearchFocused = binding?.etHubSearch?.hasFocus() == true,
                    activeSearchQuery = activeSearchQuery
                )
            ) {
                SettingsBackAction.CLOSE_PHOTO_MENU -> togglePhotoMenuMode(false)
                SettingsBackAction.DISMISS_SEARCH_KEYBOARD_ONLY -> dismissSearchKeyboardAndFocus()
                SettingsBackAction.CLEAR_SEARCH_QUERY -> {
                    binding?.etHubSearch?.setText("")
                    binding?.etHubSearch?.clearFocus()
                }
                SettingsBackAction.NONE -> Unit
            }
            updateBackCallbackState()
        }
    }

    private val chatDeletedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "com.messenger.prime.CHAT_DELETED" -> {
                    val navIntent = Intent(this@SettingsActivity, ChatListActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    startActivity(navIntent)
                    finish()
                }
                "com.messenger.prime.NAV_STYLE_CHANGED" -> {
                    runOnUiThread {
                        setupBottomNav()
                        binding?.let { refreshHubSummaries(it) }
                    }
                }
                "com.messenger.prime.AVATAR_CHANGED" -> {
                    runOnUiThread {
                        setupBottomNav()
                        binding?.let { b ->
                            val latestActive = AvatarHistoryManager.getActiveMyAvatarUri(this@SettingsActivity)
                            val latestHistory = AvatarHistoryManager.getMyAvatarHistory(this@SettingsActivity)
                            if (latestActive != currentAvatarUri || latestHistory != avatarCollageAdapter?.currentItems()) {
                                currentAvatarUri = latestActive
                                applyAvatarState(latestActive)
                            }
                            refreshHubSummaries(b)
                        }
                    }
                }
                AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED,
                "com.messenger.prime.ANIMATIONS_TOGGLED" -> {
                    runOnUiThread {
                        binding?.let { bindHubAvatarFrame(it) }
                    }
                }
                "com.messenger.prime.COVER_CHANGED" -> {
                    runOnUiThread { updateHeaderCover() }
                }
                "com.messenger.prime.WALLPAPER_CHANGED",
                PluginManager.ACTION_PLUGINS_CHANGED -> {
                    runOnUiThread { binding?.let { refreshHubSummaries(it) } }
                }
                "com.messenger.prime.THEME_CHANGED",
                "com.messenger.prime.ACCENT_CHANGED",
                PrimeLocaleManager.ACTION_LANGUAGE_CHANGED -> {
                    runOnUiThread { recreate() }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)

        val b = ActivitySettingsContentBinding.inflate(layoutInflater)
        binding = b
        setContentView(b.root)

        b.root.post {
            if (!isFinishing && !isDestroyed) {
                UpdateChecker.checkForUpdates(this)
            }
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT

        val darkTheme = SettingsSupport.isDarkThemeActive(this)
        setupEdgeToEdge(isDarkIcons = !darkTheme)

        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        initialTheme = WinterThemeManager.getEffectiveTheme(this)
        initialAccentColor = ColorAccentManager.getCurrentAccentColor(this)
        initialLanguageTag = PrimeLocaleManager.getCurrentLanguageTag(this)

        val currentUser = sharedPrefs.getString("current_user", "") ?: ""
        currentLoginInDB = currentUser

        val savedName = sharedPrefs.getString("my_name", null)
            ?: sharedPrefs.getString("my_local_name", null)
            ?: sharedPrefs.getString("current_user_name", null)
            ?: sharedPrefs.getString("${currentUser}_name", null)
            ?: getString(R.string.settings_default_me)
        currentNameInDB = savedName

        val savedAvatarUri = sharedPrefs.getString("my_avatar", null)
            ?: sharedPrefs.getString("my_local_avatar", null)
            ?: sharedPrefs.getString("my_avatar_uri", null)
            ?: sharedPrefs.getString("${currentUser}_avatar", null)
        currentAvatarUri = savedAvatarUri

        b.layoutSettingsBodyContainer.translationY = 0f
        b.tvUserNameStatic.text = savedName
        b.tvUserNameWP.text = savedName
        b.tvUserNameWP.isSelected = true

        setupComposePhoto(b)
        setupHeaderListeners(b)
        setupSectionNavigation(b)
        applyAvatarState(savedAvatarUri)
        updateHeaderCover()

        b.composeHeaderBackground.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                PrimeTheme(darkTheme = darkTheme) {
                    AnimatedBackground(
                        darkTheme = darkTheme,
                        ignoreSettingsToggle = false
                    )
                }
            }
        }

        b.nestedScrollView.setBackgroundColor(ContextCompat.getColor(this, R.color.prime_base))
        b.headerStaticBlock.clipChildren = false

        val sysDensity = resources.displayMetrics.density
        val initialExtraPadding = (12 * sysDensity).toInt()
        val initialTopInset = getStatusBarHeight()
        val bottomCompactPadding = (4 * sysDensity).toInt()

        b.headerStaticBlock.updatePadding(top = 0, bottom = 0)
        b.layoutWithPhoto.updatePadding(
            top = initialTopInset + initialExtraPadding,
            bottom = bottomCompactPadding
        )
        b.layoutNoPhoto.updatePadding(
            top = initialTopInset + initialExtraPadding,
            bottom = bottomCompactPadding
        )

        b.btnEditCover?.let { btn ->
            (btn.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                lp.topMargin = initialTopInset + (16 * sysDensity).toInt()
                btn.layoutParams = lp
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(b.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val sDensity = resources.displayMetrics.density
            val extraPadding = (12 * sDensity).toInt()
            val compactPadding = (4 * sDensity).toInt()
            val topInset = maxOf(systemBars.top, cutout.top).takeIf { it > 0 } ?: getStatusBarHeight()
            latestBottomInset = maxOf(systemBars.bottom, cutout.bottom)
            latestSystemBarsLeft = systemBars.left
            latestCutoutLeft = cutout.left
            latestTopInset = topInset

            b.root.setPadding(cutout.left, 0, cutout.right, 0)
            b.headerStaticBlock.updatePadding(top = 0, bottom = 0)
            b.layoutWithPhoto.updatePadding(
                top = topInset + extraPadding,
                bottom = compactPadding
            )
            b.layoutNoPhoto.updatePadding(
                top = topInset + extraPadding,
                bottom = compactPadding
            )

            b.btnEditCover?.let { btn ->
                (btn.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                    lp.topMargin = topInset + (16 * sDensity).toInt()
                    btn.layoutParams = lp
                }
            }

            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            val wasImeVisible = isSearchImeVisible
            isSearchImeVisible = imeVisible
            if (wasImeVisible && !imeVisible && b.etHubSearch.hasFocus()) {
                b.etHubSearch.clearFocus()
            }
            updateBackCallbackState()

            applyAdaptiveLayout(b, insets)
            applyBottomBarInsets(b)
            headerMotionController?.updateWindowInsets(insets)
            updateTopBlurBarHeight(b)
            updateSettingsScrollVisuals(b, b.nestedScrollView.scrollY)
            insets
        }
        ViewCompat.requestApplyInsets(b.root)

        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !darkTheme

        bannerGlassOverlay = b.root.findViewById(R.id.vBannerGlassOverlay)
        topBlurContainer = b.root.findViewById(R.id.vSettingsTopBlurContainer)
        topBlurView = b.root.findViewById(R.id.blurSettingsTopBar)
        setupSettingsTopBlurBar(b)

        setupM3ECardsAndSections(b)
        setupHubSearch(b)
        refreshHubSummaries(b)
        setupBottomNav(b)

        b.headerStaticBlock.translationZ = 4f
        b.photoCard.translationZ = 8f

        headerMotionController = ProfileHeaderMotionController(
            context = this,
            nestedScrollView = b.nestedScrollView,
            headerStaticBlock = b.headerStaticBlock,
            photoCard = b.photoCard,
            avatarPager = b.vpPhotoCard,
            avatarCounter = b.tvAvatarCounter,
            nameView = b.tvUserNameWP,
            statusView = b.tvStatusWP,
            leftButtonsColumn = b.layoutLeftColumn,
            // SettingsActivity drives banner zoom/blur and sheet drop directly (phone only).
            coverViews = emptyList(),
            sheetBackground = null,
            contentSection = b.layoutSettingsBodyContainer,
            editCoverButton = b.btnEditCover,
            onExpandedLockChanged = { _ -> updateBackCallbackState() },
            onExpandProgressChanged = { expand ->
                currentAvatarExpandProgress = expand
                binding?.let { current ->
                    updateSettingsScrollVisuals(current, current.nestedScrollView.scrollY)
                }
            },
            onOpenFullScreenPhoto = {
                if (currentAvatarUri != null) {
                    openFullPhoto()
                }
            },
            isDisabled = { isHeaderMotionDisabled() },
            noPhotoLayout = b.layoutNoPhoto,
            noPhotoNameView = b.tvUserNameStatic,
            noPhotoStatusView = b.tvStatusStatic,
            noPhotoButtonsRow = b.layoutNoPhotoButtons
        ).also { it.attach() }

        b.nestedScrollView.setOnScrollChangeListener(
            androidx.core.widget.NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, _ ->
                headerMotionController?.onScrollChanged(scrollY)
                updateSettingsScrollVisuals(b, scrollY)
            }
        )

        onBackPressedDispatcher.addCallback(this, backCallback)
    }

    private var latestSystemBarsLeft = 0
    private var latestCutoutLeft = 0
    private var latestTopInset = 0

    private fun applyBottomBarInsets(b: ActivitySettingsContentBinding) {
        val density = resources.displayMetrics.density
        val navView = b.root.findViewById<View>(R.id.blurBottomNav)
        val isNavVisible = navView != null && navView.visibility == View.VISIBLE
        val isRail = isNavVisible && PrimeBottomNavHelper.isRailMode(navView)
        val railClearance = if (isRail) PrimeBottomNavHelper.getRailClearancePx(navView) else 0

        if (isNavVisible && navView != null) {
            if (isRail) {
                PrimeBottomNavHelper.applyRailPositionAndMargins(
                    navView = navView,
                    leftInsetPx = maxOf(0, latestSystemBarsLeft - latestCutoutLeft),
                    topInsetPx = latestTopInset.takeIf { it > 0 } ?: getStatusBarHeight(),
                    bottomInsetPx = latestBottomInset
                )
            } else {
                PrimeBottomNavHelper.applyBottomMargin(navView, latestBottomInset)
            }
        }

        (b.nestedScrollView.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
            if (lp.marginStart != railClearance) {
                lp.marginStart = railClearance
                b.nestedScrollView.layoutParams = lp
            }
        }

        val bottomPad = latestBottomInset + if (isNavVisible && !isRail) (92 * density).toInt() else (24 * density).toInt()
        if (b.nestedScrollView.paddingBottom != bottomPad) {
            b.nestedScrollView.updatePadding(bottom = bottomPad)
        }
    }

    private fun setCoverRoundedOutline(
        view: View,
        roundLeft: Boolean,
        roundRight: Boolean,
        radiusPx: Float
    ) {
        if (!roundLeft && !roundRight) {
            view.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            view.clipToOutline = false
            return
        }
        val rInt = radiusPx.toInt().coerceAtLeast(1)
        view.outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(target: View, outline: android.graphics.Outline) {
                if (target.width <= 0 || target.height <= 0) return
                val left = if (roundLeft) 0 else -rInt
                val right = if (roundRight) target.width else target.width + rInt
                outline.setRoundRect(left, 0, right, target.height, radiusPx)
            }
        }
        view.clipToOutline = true
        view.invalidateOutline()
    }

    private fun applyAdaptiveLayout(b: ActivitySettingsContentBinding, insets: WindowInsetsCompat) {
        val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime())

        val navView = b.root.findViewById<View>(R.id.blurBottomNav)
        val railClearance = PrimeBottomNavHelper.getRailClearancePx(navView)
        val profile = SettingsAdaptiveHelper.computeWindowProfile(
            activity = this,
            safeTopPx = systemBars.top,
            safeBottomPx = systemBars.bottom,
            cutoutLeftPx = maxOf(systemBars.left, cutout.left) + railClearance,
            cutoutRightPx = cutout.right,
            imeBottomPx = ime.bottom,
            imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
        )

        val mainContainer = b.headerStaticBlock.parent as? androidx.constraintlayout.widget.ConstraintLayout ?: return
        val topInset = maxOf(systemBars.top, cutout.top).takeIf { it > 0 } ?: getStatusBarHeight()
        val wasHeaderMotionDisabled = isHeaderMotionDisabled()
        isTwoPaneHubLayout = profile.isTwoPaneHub
        val headerMotionDisabledChanged = wasHeaderMotionDisabled != isHeaderMotionDisabled()
        val adaptiveSig = "${profile.isTwoPaneHub}|${profile.safeWidthPx}|$topInset|$railClearance"
        if (lastAdaptiveLayoutSig == adaptiveSig) {
            if (headerMotionDisabledChanged) headerMotionController?.onModeChanged()
            return
        }
        lastAdaptiveLayoutSig = adaptiveSig

        val constraintSet = androidx.constraintlayout.widget.ConstraintSet()
        constraintSet.clone(mainContainer)

        val d = profile.density

        if (profile.isTwoPaneHub) {
            val leftWidthPx = SettingsAdaptiveHelper.computeTwoPaneLeftWidthPx(
                profile = profile,
                minDp = 308,
                maxDp = 420
            )
            val coverHeight = topInset + (200 * d).toInt()

            constraintSet.connect(b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.START, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.START)
            constraintSet.clear(b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.END)
            constraintSet.constrainWidth(b.composeHeaderBackground.id, leftWidthPx)
            constraintSet.constrainMaxWidth(b.composeHeaderBackground.id, 0)
            constraintSet.constrainHeight(b.composeHeaderBackground.id, coverHeight)

            constraintSet.connect(b.ivProfileCover.id, androidx.constraintlayout.widget.ConstraintSet.START, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.START)
            constraintSet.clear(b.ivProfileCover.id, androidx.constraintlayout.widget.ConstraintSet.END)
            constraintSet.constrainWidth(b.ivProfileCover.id, leftWidthPx)
            constraintSet.constrainMaxWidth(b.ivProfileCover.id, 0)
            constraintSet.constrainHeight(b.ivProfileCover.id, coverHeight)

            constraintSet.connect(b.vProfileSheetOverlapAnchor.id, androidx.constraintlayout.widget.ConstraintSet.START, b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.START)
            constraintSet.connect(b.vProfileSheetOverlapAnchor.id, androidx.constraintlayout.widget.ConstraintSet.END, b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.END)
            constraintSet.constrainWidth(b.vProfileSheetOverlapAnchor.id, androidx.constraintlayout.widget.ConstraintSet.MATCH_CONSTRAINT)
            constraintSet.connect(b.vProfileSheetOverlapAnchor.id, androidx.constraintlayout.widget.ConstraintSet.BOTTOM, b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.BOTTOM)

            constraintSet.connect(b.vProfileSheetBackground.id, androidx.constraintlayout.widget.ConstraintSet.START, b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.START)
            constraintSet.connect(b.vProfileSheetBackground.id, androidx.constraintlayout.widget.ConstraintSet.END, b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.END)
            constraintSet.constrainWidth(b.vProfileSheetBackground.id, androidx.constraintlayout.widget.ConstraintSet.MATCH_CONSTRAINT)
            constraintSet.connect(b.vProfileSheetBackground.id, androidx.constraintlayout.widget.ConstraintSet.TOP, b.vProfileSheetOverlapAnchor.id, androidx.constraintlayout.widget.ConstraintSet.TOP)
            constraintSet.connect(b.vProfileSheetBackground.id, androidx.constraintlayout.widget.ConstraintSet.BOTTOM, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.BOTTOM)

            b.btnEditCover?.let { btn ->
                constraintSet.connect(btn.id, androidx.constraintlayout.widget.ConstraintSet.END, b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.END)
                constraintSet.setMargin(btn.id, androidx.constraintlayout.widget.ConstraintSet.END, (16 * d).toInt())
            }

            constraintSet.connect(b.headerStaticBlock.id, androidx.constraintlayout.widget.ConstraintSet.START, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.START)
            constraintSet.connect(b.headerStaticBlock.id, androidx.constraintlayout.widget.ConstraintSet.END, b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.START)
            constraintSet.constrainWidth(b.headerStaticBlock.id, leftWidthPx)

            constraintSet.connect(b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.START, b.headerStaticBlock.id, androidx.constraintlayout.widget.ConstraintSet.END)
            constraintSet.connect(b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.END, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.END)
            constraintSet.constrainWidth(b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.MATCH_CONSTRAINT)

            constraintSet.connect(b.headerStaticBlock.id, androidx.constraintlayout.widget.ConstraintSet.TOP, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.TOP)
            constraintSet.setMargin(b.headerStaticBlock.id, androidx.constraintlayout.widget.ConstraintSet.TOP, (92 * d).toInt())

            constraintSet.connect(b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.TOP, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.TOP)
            constraintSet.connect(b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.BOTTOM, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.BOTTOM)
            constraintSet.setVerticalBias(b.layoutSettingsBodyContainer.id, 0.0f)
            constraintSet.setMargin(b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.TOP, topInset + (16 * d).toInt())

            setCoverRoundedOutline(b.composeHeaderBackground, roundLeft = false, roundRight = true, radiusPx = 24f * d)
            setCoverRoundedOutline(b.ivProfileCover, roundLeft = false, roundRight = true, radiusPx = 24f * d)

            val leftDp = leftWidthPx / d
            val photoSizeDp = when {
                leftDp < 340f -> 172
                leftDp < 385f -> 188
                else -> 204
            }
            val photoBias = when {
                leftDp < 340f -> 0.72f
                leftDp < 385f -> 0.68f
                else -> 0.62f
            }
            val colWidthDp = when {
                leftDp < 340f -> 86
                leftDp < 385f -> 92
                else -> 98
            }
            val btnSizeDp = when {
                leftDp < 340f -> 34
                leftDp < 385f -> 37
                else -> 39
            }
            val iconSizeDp = when {
                leftDp < 340f -> 18
                leftDp < 385f -> 19
                else -> 20
            }
            val gapDp = if (leftDp < 340f) 3 else 4
            val cornerRadiusDp = when {
                leftDp < 340f -> 12
                leftDp < 385f -> 13
                else -> 14
            }

            val size = (photoSizeDp * d).toInt()
            updateHubPhotoSizes(b, size, photoBias)
            updateLeftColumnSizing(
                b = b,
                btnSizePx = (btnSizeDp * d).toInt(),
                iconSizePx = (iconSizeDp * d).toInt(),
                colWidthPx = (colWidthDp * d).toInt(),
                gapPx = (gapDp * d).toInt(),
                cornerRadiusPx = (cornerRadiusDp * d).toInt()
            )
        } else {
            val maxWideCoverPx = if (profile.safeWidthDp >= 600f) (640 * d).toInt() else 0
            val coverHeight = (240 * d).toInt()

            constraintSet.connect(b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.START, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.START)
            constraintSet.connect(b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.END, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.END)
            constraintSet.constrainWidth(b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.MATCH_CONSTRAINT)
            constraintSet.constrainMaxWidth(b.composeHeaderBackground.id, maxWideCoverPx)
            constraintSet.constrainHeight(b.composeHeaderBackground.id, coverHeight)

            constraintSet.connect(b.ivProfileCover.id, androidx.constraintlayout.widget.ConstraintSet.START, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.START)
            constraintSet.connect(b.ivProfileCover.id, androidx.constraintlayout.widget.ConstraintSet.END, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.END)
            constraintSet.constrainWidth(b.ivProfileCover.id, androidx.constraintlayout.widget.ConstraintSet.MATCH_CONSTRAINT)
            constraintSet.constrainMaxWidth(b.ivProfileCover.id, maxWideCoverPx)
            constraintSet.constrainHeight(b.ivProfileCover.id, coverHeight)

            constraintSet.connect(b.vProfileSheetOverlapAnchor.id, androidx.constraintlayout.widget.ConstraintSet.START, b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.START)
            constraintSet.connect(b.vProfileSheetOverlapAnchor.id, androidx.constraintlayout.widget.ConstraintSet.END, b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.END)
            constraintSet.constrainWidth(b.vProfileSheetOverlapAnchor.id, androidx.constraintlayout.widget.ConstraintSet.MATCH_CONSTRAINT)
            constraintSet.connect(b.vProfileSheetOverlapAnchor.id, androidx.constraintlayout.widget.ConstraintSet.BOTTOM, b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.BOTTOM)

            constraintSet.connect(b.vProfileSheetBackground.id, androidx.constraintlayout.widget.ConstraintSet.START, b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.START)
            constraintSet.connect(b.vProfileSheetBackground.id, androidx.constraintlayout.widget.ConstraintSet.END, b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.END)
            constraintSet.constrainWidth(b.vProfileSheetBackground.id, androidx.constraintlayout.widget.ConstraintSet.MATCH_CONSTRAINT)
            constraintSet.connect(b.vProfileSheetBackground.id, androidx.constraintlayout.widget.ConstraintSet.TOP, b.vProfileSheetOverlapAnchor.id, androidx.constraintlayout.widget.ConstraintSet.TOP)
            constraintSet.connect(b.vProfileSheetBackground.id, androidx.constraintlayout.widget.ConstraintSet.BOTTOM, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.BOTTOM)

            b.btnEditCover?.let { btn ->
                constraintSet.connect(btn.id, androidx.constraintlayout.widget.ConstraintSet.END, b.composeHeaderBackground.id, androidx.constraintlayout.widget.ConstraintSet.END)
                constraintSet.setMargin(btn.id, androidx.constraintlayout.widget.ConstraintSet.END, (16 * d).toInt())
            }

            val shouldRoundSides = maxWideCoverPx > 0 && profile.safeWidthPx > maxWideCoverPx
            setCoverRoundedOutline(b.composeHeaderBackground, roundLeft = shouldRoundSides, roundRight = shouldRoundSides, radiusPx = 24f * d)
            setCoverRoundedOutline(b.ivProfileCover, roundLeft = shouldRoundSides, roundRight = shouldRoundSides, radiusPx = 24f * d)

            constraintSet.connect(b.headerStaticBlock.id, androidx.constraintlayout.widget.ConstraintSet.START, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.START)
            constraintSet.connect(b.headerStaticBlock.id, androidx.constraintlayout.widget.ConstraintSet.END, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.END)
            constraintSet.constrainWidth(b.headerStaticBlock.id, androidx.constraintlayout.widget.ConstraintSet.MATCH_CONSTRAINT)

            constraintSet.connect(b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.START, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.START)
            constraintSet.connect(b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.END, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.END)
            constraintSet.constrainWidth(b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.MATCH_CONSTRAINT)

            constraintSet.connect(b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.TOP, b.headerStaticBlock.id, androidx.constraintlayout.widget.ConstraintSet.BOTTOM)
            constraintSet.connect(b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.BOTTOM, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.BOTTOM)
            constraintSet.setVerticalBias(b.layoutSettingsBodyContainer.id, 0.5f)
            constraintSet.setMargin(b.layoutSettingsBodyContainer.id, androidx.constraintlayout.widget.ConstraintSet.TOP, (12 * d).toInt())

            constraintSet.connect(b.headerStaticBlock.id, androidx.constraintlayout.widget.ConstraintSet.TOP, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.TOP)
            constraintSet.setMargin(b.headerStaticBlock.id, androidx.constraintlayout.widget.ConstraintSet.TOP, (116 * d).toInt())

            val photoSizeDp = when {
                profile.safeWidthDp < 370f -> 180
                profile.safeWidthDp < 420f -> 192
                else -> 208
            }
            val photoBias = when {
                profile.safeWidthDp < 370f -> 0.64f
                profile.safeWidthDp < 420f -> 0.60f
                else -> 0.54f
            }
            val colWidthDp = when {
                profile.safeWidthDp < 370f -> 90
                profile.safeWidthDp < 420f -> 94
                else -> 98
            }
            val btnSizeDp = when {
                profile.safeWidthDp < 370f -> 35
                profile.safeWidthDp < 420f -> 37
                else -> 39
            }
            val iconSizeDp = when {
                profile.safeWidthDp < 370f -> 18
                profile.safeWidthDp < 420f -> 19
                else -> 20
            }
            val gapDp = if (profile.safeWidthDp < 370f) 3 else 4
            val cornerRadiusDp = when {
                profile.safeWidthDp < 370f -> 12
                profile.safeWidthDp < 420f -> 13
                else -> 14
            }

            val size = (photoSizeDp * d).toInt()
            updateHubPhotoSizes(b, size, photoBias)
            updateLeftColumnSizing(
                b = b,
                btnSizePx = (btnSizeDp * d).toInt(),
                iconSizePx = (iconSizeDp * d).toInt(),
                colWidthPx = (colWidthDp * d).toInt(),
                gapPx = (gapDp * d).toInt(),
                cornerRadiusPx = (cornerRadiusDp * d).toInt()
            )
        }
        constraintSet.applyTo(mainContainer)
        if (headerMotionDisabledChanged) headerMotionController?.onModeChanged()
    }

    private fun isHeaderMotionDisabled(): Boolean =
        isPhotoMenuMode.value ||
            isTwoPaneHubLayout ||
            PrimeTransitions.isTabletOrMultiPane(this) ||
            PrimeTransitions.isEmbedded(this)

    private fun updateLeftColumnSizing(
        b: ActivitySettingsContentBinding,
        btnSizePx: Int,
        iconSizePx: Int,
        colWidthPx: Int,
        gapPx: Int,
        cornerRadiusPx: Int
    ) {
        b.layoutLeftColumn.layoutParams?.let { lp ->
            if (lp.width != colWidthPx) {
                lp.width = colWidthPx
                b.layoutLeftColumn.layoutParams = lp
            }
        }

        val items = listOf(
            b.btnBackWPLayout,
            b.btnChangePhotoWPLayout,
            b.btnLogoutWPLayout,
            b.btnExtraSettingsWPLayout
        )
        items.forEachIndexed { idx, item ->
            (item.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                val targetTop = if (idx == 0) 0 else gapPx
                if (lp.topMargin != targetTop) {
                    lp.topMargin = targetTop
                    item.layoutParams = lp
                }
            }
        }

        listOf(b.btnBackWP, b.btnChangePhotoWP, b.btnLogoutWP, b.btnExtraSettingsWP).forEach { btn ->
            btn.layoutParams?.let { lp ->
                if (lp.width != btnSizePx || lp.height != btnSizePx) {
                    lp.width = btnSizePx
                    lp.height = btnSizePx
                    btn.layoutParams = lp
                }
            }
            if (btn.iconSize != iconSizePx) {
                btn.iconSize = iconSizePx
            }
            if (btn.cornerRadius != cornerRadiusPx) {
                btn.cornerRadius = cornerRadiusPx
            }
        }
    }

    private fun updateHubPhotoSizes(
        b: ActivitySettingsContentBinding,
        outerSizePx: Int,
        photoBias: Float
    ) {
        b.photoCard.layoutParams?.let { lp ->
            if (lp.width != outerSizePx || lp.height != outerSizePx) {
                lp.width = outerSizePx
                lp.height = outerSizePx
                b.photoCard.layoutParams = lp
            }
        }
        (b.photoCard.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams)?.let { lp ->
            if (lp.horizontalBias != photoBias) {
                lp.horizontalBias = photoBias
                b.photoCard.layoutParams = lp
            }
        }
    }

    private fun updateHeaderCover() {
        val b = binding ?: return
        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val currentUser = sp.getString("current_user", "") ?: ""
        val coverUriStr = sp.getString("${currentUser}_cover", null)
            ?: sp.getString("my_profile_cover", null)

        val iv = b.ivProfileCover
        if (!coverUriStr.isNullOrBlank()) {
            iv.visibility = View.VISIBLE
            Glide.with(this)
                .load(Uri.parse(coverUriStr))
                .centerCrop()
                .into(iv)
        } else {
            iv.visibility = View.GONE
        }
    }

    private fun showCoverOptionDialog() {
        val b = binding ?: return
        val anchorView = b.btnEditCover ?: return
        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val currentUser = sp.getString("current_user", "") ?: ""
        val coverUriStr = sp.getString("${currentUser}_cover", null)
            ?: sp.getString("my_profile_cover", null)

        val hasCover = !coverUriStr.isNullOrBlank()
        val menu = PrimePopupMenu.create(this, anchorView)

        if (hasCover) {
            menu.addItem(getString(R.string.settings_cover_edit), R.drawable.ic_edit) {
                showCoverPickerSheet()
            }
            menu.addItem(getString(R.string.settings_cover_remove), R.drawable.ic_trash) {
                sp.edit()
                    .remove("${currentUser}_cover")
                    .remove("my_profile_cover")
                    .apply()
                updateHeaderCover()
                val appCtx = applicationContext
                lifecycleScope.launch(Dispatchers.IO) {
                    SettingsSupport.sendProfileUpdateOverBluetooth(appCtx)
                }
                sendBroadcast(Intent("com.messenger.prime.COVER_CHANGED").setPackage(packageName))
                PrimeNotification.show(this, getString(R.string.settings_cover_removed_short))
            }
        } else {
            menu.addItem(getString(R.string.settings_cover_choose), R.drawable.ic_edit) {
                showCoverPickerSheet()
            }
        }

        menu.show()
    }

    private fun showCoverPickerSheet() {
        isPickerForCover = true
        val sheet = PhotoPickerBottomSheet(
            activity = this,
            title = getString(R.string.settings_cover_dialog_title),
            allowGif = false,
            showPresets = false,
            onMediaSelected = { uri, _ ->
                activePhotoPickerSheet = null
                handlePickedMediaUri(uri)
            },
            onOpenSystemPicker = {
                activePhotoPickerSheet = null
                isPickerForCover = true
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRequestPermission = {
                galleryPermissionLauncher.launch(PhotoPickerBottomSheet.getRequiredImagePermissions())
            },
            onDismissWithoutSelection = {
                activePhotoPickerSheet = null
            }
        )
        activePhotoPickerSheet = sheet
        sheet.show()
    }

    private fun setupComposePhoto(b: ActivitySettingsContentBinding) {
        setupAvatarCollagePager(b)
        updatePhotoCardImage(b)
    }

    private fun setupAvatarCollagePager(b: ActivitySettingsContentBinding) {
        if (avatarCollageAdapter != null && b.vpPhotoCard.adapter === avatarCollageAdapter) return

        val adapter = AvatarCollageAdapter(
            onItemClick = { _, _ ->
                if (!isPhotoMenuMode.value && headerMotionController?.isAtDefaultState() == false) return@AvatarCollageAdapter
                if (currentAvatarUri != null) togglePhotoMenuMode(!isPhotoMenuMode.value)
                else showAvatarChoiceDialog()
            },
            onItemLongClick = { _, _ ->
                if (!isPhotoMenuMode.value && headerMotionController?.isAtDefaultState() == false) return@AvatarCollageAdapter false
                if (currentAvatarUri != null) {
                    togglePhotoMenuMode(!isPhotoMenuMode.value)
                    true
                } else {
                    false
                }
            }
        )
        avatarCollageAdapter = adapter
        b.vpPhotoCard.adapter = adapter
        b.vpPhotoCard.offscreenPageLimit = 1
        AvatarCollageAdapter.attachHorizontalPagingProtection(b.vpPhotoCard)

        b.vpPhotoCard.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                if (isUpdatingAvatarPager) return
                val history = adapter.currentItems()
                if (position !in history.indices) return
                val selectedUri = history[position]
                val changed = !AvatarHistoryManager.isSameAvatarPath(selectedUri, currentAvatarUri)
                currentAvatarIndex = position
                currentAvatarUri = selectedUri
                animateAvatarCounterBadge(b.tvAvatarCounter, position, history.size)
                if (changed) {
                    AvatarHistoryManager.setActiveMyAvatar(this@SettingsActivity, selectedUri)
                    sendBroadcast(Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(packageName))
                    btSyncHandler.removeCallbacks(btSyncRunnable)
                    btSyncHandler.postDelayed(btSyncRunnable, 450L)
                }
            }
        })

        b.photoCard.setOnClickListener {
            if (!isPhotoMenuMode.value && headerMotionController?.isAtDefaultState() == false) return@setOnClickListener
            if (currentAvatarUri != null) togglePhotoMenuMode(!isPhotoMenuMode.value)
            else showAvatarChoiceDialog()
        }
        b.photoCard.setOnLongClickListener {
            if (!isPhotoMenuMode.value && headerMotionController?.isAtDefaultState() == false) return@setOnLongClickListener false
            if (currentAvatarUri != null) {
                togglePhotoMenuMode(!isPhotoMenuMode.value)
                true
            } else {
                false
            }
        }
    }

    private fun bindHubAvatarFrame(b: ActivitySettingsContentBinding) {
        b.avatarFrameHub.rotation = 0f
        b.ivPhotoCard.rotation = 0f
        b.vpPhotoCard.rotation = 0f
        AvatarFrameHelper.bindFrameLayout(b.avatarFrameHub, this)
        AvatarFrameHelper.syncFrameRotation(b.avatarFrameHub, this)
    }

    private fun updatePhotoCardImage(b: ActivitySettingsContentBinding) {
        bindHubAvatarFrame(b)
        val history = AvatarHistoryManager.getMyAvatarHistory(this)
        val avatarSizePx = (240 * resources.displayMetrics.density).toInt()
        val fallbackName = currentNameInDB.ifBlank { "Prime" }

        if (history.isEmpty()) {
            b.vpPhotoCard.visibility = View.GONE
            b.ivPhotoCard.visibility = View.VISIBLE
            AvatarFrameHelper.loadFullBleedAvatar(this, null, b.ivPhotoCard, fallbackName, avatarSizePx)
            animateAvatarCounterBadge(b.tvAvatarCounter, 0, 0)
            currentAvatarIndex = 0
            currentAvatarUri = null
            return
        }

        val resolvedIndex = AvatarHistoryManager.getActiveMyAvatarIndex(this, history)
            .coerceIn(0, history.lastIndex)
        currentAvatarIndex = resolvedIndex
        val avatarUri = history[resolvedIndex]
        currentAvatarUri = avatarUri

        b.ivPhotoCard.visibility = View.GONE
        b.vpPhotoCard.visibility = View.VISIBLE

        val adapter = avatarCollageAdapter ?: run {
            setupAvatarCollagePager(b)
            avatarCollageAdapter!!
        }
        isUpdatingAvatarPager = true
        try {
            adapter.updateItems(history, fallbackName, avatarSizePx)
            if (b.vpPhotoCard.currentItem != resolvedIndex) {
                b.vpPhotoCard.setCurrentItem(resolvedIndex, false)
            }
        } finally {
            isUpdatingAvatarPager = false
        }

        animateAvatarCounterBadge(b.tvAvatarCounter, resolvedIndex, history.size)
    }

    private fun showAvatarChoiceDialog() {
        isPickerForCover = false
        val sheet = PhotoPickerBottomSheet(
            activity = this,
            title = getString(R.string.settings_photo_profile_title),
            allowGif = true,
            showPresets = true,
            onMediaSelected = { uri, isGif ->
                activePhotoPickerSheet = null
                if (isGif) {
                    setGifAvatarDirectly(uri)
                } else {
                    val mime = try { contentResolver.getType(uri) } catch (_: Exception) { null }
                    val intent = Intent(this, PhotoEditorActivity::class.java).apply {
                        setDataAndType(uri, mime ?: "image/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        putExtra("EXTRA_IMAGE_URI", uri.toString())
                        putExtra("IS_PROFILE_PHOTO", true)
                    }
                    photoEditorLauncher.launch(intent)
                    PrimeTransitions.applyOpenTransition(this)
                }
            },
            onPresetSelected = { presetUri ->
                activePhotoPickerSheet = null
                val uriStr = presetUri.toString()
                AvatarHistoryManager.addMyAvatar(this@SettingsActivity, uriStr)
                currentAvatarIndex = 0
                currentAvatarUri = uriStr

                binding?.let { updatePhotoCardImage(it) }
                applyAvatarState(uriStr)
                val appCtx = applicationContext
                lifecycleScope.launch(Dispatchers.IO) {
                    SettingsSupport.sendProfileUpdateOverBluetooth(appCtx)
                }
                sendBroadcast(Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(packageName))
                PrimeNotification.show(this@SettingsActivity, getString(R.string.settings_avatar_updated_short))
            },
            onOpenSystemPicker = {
                activePhotoPickerSheet = null
                isPickerForCover = false
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRequestPermission = {
                galleryPermissionLauncher.launch(PhotoPickerBottomSheet.getRequiredImagePermissions())
            },
            onDismissWithoutSelection = {
                activePhotoPickerSheet = null
            }
        )
        activePhotoPickerSheet = sheet
        sheet.show()
    }

    private fun setupHeaderListeners(b: ActivitySettingsContentBinding) {
        val handleBack = {
            if (isPhotoMenuMode.value) {
                togglePhotoMenuMode(false)
            } else if (isTaskRoot) {
                val intent = Intent(this, ChatListActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                val animationsDisabled = PrimeTransitions.areAnimationsDisabled(this)
                val options = if (animationsDisabled) {
                    android.app.ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()
                } else {
                    android.app.ActivityOptions.makeCustomAnimation(
                        this,
                        R.anim.prime_close_enter,
                        R.anim.prime_close_exit
                    ).toBundle()
                }
                if (animationsDisabled) {
                    PrimeTransitions.applyExplicitCloseXmlTransition(this, 0, 0)
                } else {
                    PrimeTransitions.applyExplicitCloseXmlTransition(
                        this,
                        R.anim.prime_close_enter,
                        R.anim.prime_close_exit
                    )
                }
                startActivity(intent, options)
                finish()
                if (animationsDisabled) {
                    PrimeTransitions.applyExplicitCloseXmlTransition(this, 0, 0)
                } else {
                    PrimeTransitions.applyExplicitCloseXmlTransition(
                        this,
                        R.anim.prime_close_enter,
                        R.anim.prime_close_exit
                    )
                }
            } else {
                PrimeTransitions.finishWithSwipeBack(this)
            }
        }

        b.btnBackWP.setOnClickListener { handleBack() }
        b.btnBackWPLayout.setOnClickListener { b.btnBackWP.performClick() }
        b.btnChangePhotoWP.setOnClickListener {
            if (!isPhotoMenuMode.value && headerMotionController?.isAtDefaultState() == false) return@setOnClickListener
            showAvatarChoiceDialog()
        }
        b.btnChangePhotoWPLayout.setOnClickListener { b.btnChangePhotoWP.performClick() }
        b.btnLogoutWP.setOnClickListener {
            if (isPhotoMenuMode.value) openFullPhoto()
            else showLogoutDialog()
        }
        b.btnLogoutWPLayout.setOnClickListener { b.btnLogoutWP.performClick() }
        b.btnExtraSettingsWP.setOnClickListener {
            if (isPhotoMenuMode.value) {
                handlePhotoDeletionWithUndo(currentAvatarUri)
                togglePhotoMenuMode(false)
            } else {
                b.nestedScrollView.smoothScrollTo(0, b.layoutSettingsBodyContainer.top)
            }
        }
        b.btnExtraSettingsWPLayout.setOnClickListener { b.btnExtraSettingsWP.performClick() }

        b.btnBackNP.setOnClickListener { handleBack() }
        b.btnChangePhotoNP.setOnClickListener { showAvatarChoiceDialog() }
        b.btnLogoutNP.setOnClickListener { showLogoutDialog() }
        b.btnExtraSettingsNP.setOnClickListener {
            b.nestedScrollView.smoothScrollTo(0, b.layoutSettingsBodyContainer.top)
        }
        b.btnEditCover?.setOnClickListener {
            showCoverOptionDialog()
        }
    }

    private fun setupSectionNavigation(b: ActivitySettingsContentBinding) {
        val openSection: (Class<out BaseSettingsDetailActivity>) -> Unit = { target ->
            startActivity(Intent(this, target))
            PrimeTransitions.applyOpenTransition(this)
        }

        b.cardSectionAccount.setOnClickListener { openSection(SettingsAccountActivity::class.java) }
        b.cardSectionAppearance.setOnClickListener { openSection(SettingsAppearanceActivity::class.java) }
        b.cardSectionChat.setOnClickListener { openSection(SettingsChatActivity::class.java) }
        b.cardSectionBrowser.setOnClickListener { openSection(SettingsBrowserActivity::class.java) }
        b.cardSectionStorage.setOnClickListener { openSection(SettingsStorageActivity::class.java) }
        b.cardSectionPlugins.setOnClickListener { openSection(SettingsPluginsActivity::class.java) }
        b.cardSectionLanguage.setOnClickListener { openSection(SettingsLanguageActivity::class.java) }
        b.cardSectionAbout.setOnClickListener { openSection(SettingsAboutActivity::class.java) }
    }

    private fun setupM3ECardsAndSections(b: ActivitySettingsContentBinding) {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)

        b.tvHubGroupTitle1.setTextColor(accentColor)
        b.tvHubGroupTitle2.setTextColor(accentColor)
        b.tvHubGroupTitle3.setTextColor(accentColor)

        SettingsSupport.applySegmentedGroupShape(b.cardSectionAccount, 0, 3)
        SettingsSupport.applySegmentedGroupShape(b.cardSectionAppearance, 1, 3)
        SettingsSupport.applySegmentedGroupShape(b.cardSectionChat, 2, 3)

        SettingsSupport.applySegmentedGroupShape(b.cardSectionBrowser, 0, 3)
        SettingsSupport.applySegmentedGroupShape(b.cardSectionStorage, 1, 3)
        SettingsSupport.applySegmentedGroupShape(b.cardSectionPlugins, 2, 3)

        SettingsSupport.applySegmentedGroupShape(b.cardSectionLanguage, 0, 2)
        SettingsSupport.applySegmentedGroupShape(b.cardSectionAbout, 1, 2)

        SettingsSupport.applyM3EBadgeIcon(b.ivHubIconAccount, accentColor, M3EShapes.circle, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivHubIconAppearance, accentColor, M3EShapes.flower, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivHubIconChat, accentColor, M3EShapes.clover4Leaf, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivHubIconBrowser, accentColor, M3EShapes.verySunny, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivHubIconStorage, accentColor, M3EShapes.cookie4Sided, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivHubIconPlugins, accentColor, M3EShapes.gem, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivHubIconLanguage, accentColor, M3EShapes.cookie9Sided, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivHubIconAbout, accentColor, M3EShapes.cookie7Sided, isDark)

        listOf(
            b.cardSectionAccount,
            b.cardSectionAppearance,
            b.cardSectionChat,
            b.cardSectionBrowser,
            b.cardSectionStorage,
            b.cardSectionPlugins,
            b.cardSectionLanguage,
            b.cardSectionAbout
        ).forEach { it.addBounceTouchEffect() }

        val headerButtons = listOfNotNull(
            b.btnBackWP, b.btnChangePhotoWP, b.btnLogoutWP, b.btnExtraSettingsWP,
            b.btnBackNP, b.btnChangePhotoNP, b.btnLogoutNP, b.btnExtraSettingsNP,
            b.btnEditCover
        )
        headerButtons.forEach { it.tag = "do_not_tint" }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            b.nestedScrollView.postDelayed({
                val shapes = listOf(
                    M3EShapes.cookie6Sided,
                    M3EShapes.flower,
                    M3EShapes.verySunny,
                    M3EShapes.cookie7Sided,
                    M3EShapes.circle
                )
                val btnBgColor = if (isDark) {
                    ContextCompat.getColor(this, R.color.glass_white_20)
                } else {
                    ContextCompat.getColor(this, R.color.prime_search_bg)
                }
                val iconColor = if (isDark) Color.WHITE else ContextCompat.getColor(this, R.color.prime_text_primary)
                val disableAnimations = PrimeTransitions.areAnimationsDisabled(this)

                for ((index, btn) in headerButtons.withIndex()) {
                    btn.backgroundTintList = null
                    btn.outlineProvider = null
                    btn.clipToOutline = false
                    btn.elevation = 0f
                    btn.background = M3EDrawable(shapes[index % shapes.size], btnBgColor)
                    if (btn == b.btnLogoutWP || btn == b.btnLogoutNP) {
                        btn.iconTint = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.prime_danger))
                    } else {
                        btn.iconTint = ColorStateList.valueOf(iconColor)
                    }

                    if (!disableAnimations) {
                        btn.scaleX = 0.5f
                        btn.scaleY = 0.5f
                        btn.alpha = 0f
                        btn.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(1f)
                            .setDuration(300)
                            .setStartDelay((index % 4) * 35L)
                            .setInterpolator(OvershootInterpolator(1.15f))
                            .start()
                    }
                }
            }, 80)
        }

        SettingsSupport.animateStaggeredEntrance(
            this,
            listOf(
                b.tvHubGroupTitle1,
                b.cardSectionAccount,
                b.cardSectionAppearance,
                b.cardSectionChat,
                b.tvHubGroupTitle2,
                b.cardSectionBrowser,
                b.cardSectionStorage,
                b.cardSectionPlugins,
                b.tvHubGroupTitle3,
                b.cardSectionLanguage,
                b.cardSectionAbout
            )
        )

        ColorAccentManager.tintViewTree(b.layoutSettingsBodyContainer, accentColor)
    }

    private fun setupHubSearch(b: ActivitySettingsContentBinding) {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val dividerColor = ContextCompat.getColor(this, R.color.prime_divider)
        val secondaryColor = ContextCompat.getColor(this, R.color.prime_text_secondary)
        val density = resources.displayMetrics.density

        b.ivHubSearchIcon.tag = "do_not_tint"
        b.btnClearHubSearch.tag = "do_not_tint"

        val syncSearchCardAppearance = {
            val focused = b.etHubSearch.hasFocus()
            val hasText = !b.etHubSearch.text.isNullOrBlank()
            b.cardHubSearch.strokeColor = if (focused || hasText) accentColor else dividerColor
            b.cardHubSearch.strokeWidth = ((if (focused) 1.5f else 1f) * density).toInt().coerceAtLeast(1)
            b.ivHubSearchIcon.imageTintList = ColorStateList.valueOf(
                if (focused || hasText) accentColor else secondaryColor
            )
        }

        syncSearchCardAppearance()

        b.etHubSearch.setOnFocusChangeListener { _, _ ->
            syncSearchCardAppearance()
            updateBackCallbackState()
        }

        b.etHubSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderHubSearchResults(b, s?.toString().orEmpty())
                syncSearchCardAppearance()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        b.etHubSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(b.etHubSearch.windowToken, 0)
                b.etHubSearch.clearFocus()
                true
            } else {
                false
            }
        }

        b.btnClearHubSearch.setOnClickListener {
            b.etHubSearch.setText("")
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(b.etHubSearch.windowToken, 0)
            b.etHubSearch.clearFocus()
        }
    }

    private fun renderHubSearchResults(b: ActivitySettingsContentBinding, rawQuery: String) {
        val trimmed = rawQuery.trim()
        activeSearchQuery = trimmed
        updateBackCallbackState()

        if (trimmed.isEmpty()) {
            b.btnClearHubSearch.visibility = View.GONE
            b.layoutHubSearchResults.visibility = View.GONE
            b.layoutHubSectionsContainer.visibility = View.VISIBLE
            return
        }

        b.btnClearHubSearch.visibility = View.VISIBLE
        b.layoutHubSectionsContainer.visibility = View.GONE
        b.layoutHubSearchResults.visibility = View.VISIBLE

        val resolved = cachedSearchEntries ?: SettingsSearchRegistry.resolveEntries(this).also {
            cachedSearchEntries = it
        }
        val matches = SettingsSearchRegistry.filterEntries(resolved, trimmed)
        b.containerHubSearchResults.removeAllViews()

        if (matches.isEmpty()) {
            b.tvHubSearchResultsCount.visibility = View.GONE
            b.containerHubSearchResults.visibility = View.GONE
            b.layoutHubSearchEmpty.visibility = View.VISIBLE
            return
        }

        b.layoutHubSearchEmpty.visibility = View.GONE
        b.containerHubSearchResults.visibility = View.VISIBLE
        b.tvHubSearchResultsCount.visibility = View.VISIBLE
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)
        b.tvHubSearchResultsCount.setTextColor(accentColor)
        b.tvHubSearchResultsCount.text = getString(R.string.settings_hub_search_results_format, matches.size)

        val density = resources.displayMetrics.density
        val surfaceColor = ContextCompat.getColor(this, R.color.prime_surface)
        val primaryTextColor = ContextCompat.getColor(this, R.color.prime_text_primary)
        val secondaryTextColor = ContextCompat.getColor(this, R.color.prime_text_secondary)
        val badgeShapes = listOf(
            M3EShapes.circle,
            M3EShapes.flower,
            M3EShapes.clover4Leaf,
            M3EShapes.verySunny,
            M3EShapes.cookie4Sided,
            M3EShapes.gem,
            M3EShapes.cookie9Sided,
            M3EShapes.cookie7Sided
        )

        val selectableBgRes = android.util.TypedValue().let { tv ->
            theme.resolveAttribute(android.R.attr.selectableItemBackground, tv, true)
            tv.resourceId
        }

        val normalizedQuery = SettingsSearchRegistry.normalizeQuery(trimmed)
        val firstToken = normalizedQuery.split(' ').firstOrNull { it.isNotEmpty() }.orEmpty()

        matches.forEachIndexed { index, item ->
            val card = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = if (index < matches.lastIndex) (4 * density).toInt() else 0
                }
                setCardBackgroundColor(surfaceColor)
                cardElevation = 0f
                strokeWidth = 0
                isClickable = true
                isFocusable = true
            }
            SettingsSupport.applySegmentedGroupShape(card, index, matches.size)

            val row = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                if (selectableBgRes != 0) setBackgroundResource(selectableBgRes)
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = (68 * density).toInt()
                orientation = LinearLayout.HORIZONTAL
                setPadding(
                    (16 * density).toInt(),
                    (14 * density).toInt(),
                    (16 * density).toInt(),
                    (14 * density).toInt()
                )
            }

            val iconSize = (40 * density).toInt()
            val ivIcon = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                    marginEnd = (16 * density).toInt()
                }
                setImageResource(item.entry.iconRes)
                contentDescription = item.title
            }
            SettingsSupport.applyM3EBadgeIcon(
                ivIcon,
                accentColor,
                badgeShapes[index % badgeShapes.size],
                isDark
            )

            val textContainer = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
                orientation = LinearLayout.VERTICAL
            }

            val titleSpannable = SpannableString(item.title)
            if (firstToken.isNotEmpty()) {
                val matchIdx = item.normalizedTitle.indexOf(firstToken)
                if (matchIdx >= 0 && matchIdx + firstToken.length <= titleSpannable.length) {
                    titleSpannable.setSpan(
                        ForegroundColorSpan(accentColor),
                        matchIdx,
                        matchIdx + firstToken.length,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
            }

            val tvTitle = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                text = titleSpannable
                setTextColor(primaryTextColor)
                textSize = 15.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }

            val tvSub = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (2 * density).toInt()
                }
                text = "${item.sectionTitle} · ${item.subtitle}"
                setTextColor(secondaryTextColor)
                textSize = 12.5f
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            }

            textContainer.addView(tvTitle)
            textContainer.addView(tvSub)

            val chevronSize = (20 * density).toInt()
            val ivChevron = ImageView(this).apply {
                tag = "do_not_tint"
                layoutParams = LinearLayout.LayoutParams(chevronSize, chevronSize).apply {
                    marginStart = (12 * density).toInt()
                }
                rotation = -90f
                setImageResource(R.drawable.ic_expand_more)
                imageTintList = ColorStateList.valueOf(secondaryTextColor)
            }

            row.addView(ivIcon)
            row.addView(textContainer)
            row.addView(ivChevron)
            card.addView(row)
            card.addBounceTouchEffect()
            card.setOnClickListener {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(b.etHubSearch.windowToken, 0)
                val targetIntent = Intent(this, item.entry.activityClass).apply {
                    putExtra(
                        BaseSettingsDetailActivity.EXTRA_TARGET_VIEW_ID_NAME,
                        item.entry.targetViewIdName
                    )
                    item.entry.fallbackViewIdName?.let { fb ->
                        putExtra(BaseSettingsDetailActivity.EXTRA_FALLBACK_VIEW_ID_NAME, fb)
                    }
                }
                startActivity(targetIntent)
                PrimeTransitions.applyOpenTransition(this)
            }

            b.containerHubSearchResults.addView(card)
        }
    }

    private fun refreshHubSummaries(b: ActivitySettingsContentBinding) {
        val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = sp.getString("current_user", "") ?: ""
        val savedName = sp.getString("my_name", null)
            ?: sp.getString("my_local_name", null)
            ?: sp.getString("current_user_name", null)
            ?: sp.getString("${currentUser}_name", null)
            ?: getString(R.string.settings_default_me)

        b.tvHubSubtitleAccount.text = getString(R.string.settings_hub_account_sub_format, savedName)

        val theme = WinterThemeManager.getEffectiveTheme(this)
        b.tvHubSubtitleAppearance.text = getString(
            R.string.settings_hub_appearance_sub_format,
            SettingsSupport.getThemeDisplayName(this, theme),
            ColorAccentManager.getAccentSummary(this)
        )

        val activeWallpaper = WallpaperManager.getActiveWallpaper(this)
        b.tvHubSubtitleChat.text = getString(
            R.string.settings_hub_chat_wallpaper_format,
            WallpaperManager.getDisplayName(this, activeWallpaper)
        )

        val browserEnabled = BrowserPreferences.isInternalBrowserEnabled(this)
        val searchEngine = BrowserPreferences.getSearchEngine(this)
        val searchEngineDisplay = if (searchEngine == "Яндекс") {
            getString(R.string.settings_browser_yandex)
        } else {
            searchEngine
        }
        b.tvHubSubtitleBrowser.text = if (browserEnabled) {
            getString(R.string.settings_hub_browser_sub_format, searchEngineDisplay)
        } else {
            getString(R.string.settings_hub_browser_external_sub)
        }

        val cachedBytes = sp.getLong("cached_storage_bytes", -1L)
        val cachedStorage = if (cachedBytes >= 0L) {
            SettingsSupport.formatStorageSize(cachedBytes)
        } else {
            sp.getString("cached_storage_summary", null)
        }
        b.tvHubSubtitleStorage.text = if (!cachedStorage.isNullOrBlank()) {
            getString(R.string.settings_hub_storage_sub_format, cachedStorage)
        } else {
            getString(R.string.settings_hub_storage_default_sub)
        }

        val plugins = PluginManager.getAllPlugins(this)
        val enabledPlugins = plugins.count { it.isEnabled }
        b.tvHubSubtitlePlugins.text = if (plugins.isEmpty()) {
            getString(R.string.settings_hub_plugins_empty)
        } else {
            getString(R.string.settings_hub_plugins_sub_format, plugins.size, enabledPlugins)
        }

        b.tvHubSubtitleLanguage.text = PrimeLocaleManager.getLanguageDisplayName(this)

        val versionName = try {
            val pInfo = packageManager.getPackageInfo(packageName, 0)
            val vName = pInfo.versionName ?: BuildConfig.VERSION_NAME
            getString(R.string.settings_hub_about_sub_simple_format, vName)
        } catch (_: Exception) {
            getString(R.string.settings_hub_about_sub_simple_format, BuildConfig.VERSION_NAME)
        }
        b.tvHubSubtitleAbout.text = versionName
    }

    private fun togglePhotoMenuMode(enable: Boolean) {
        if (isPhotoMenuMode.value == enable) return
        if (enable && headerMotionController?.isAtDefaultState() == false) return
        isPhotoMenuMode.value = enable

        val b = binding ?: return

        if (enable) {
            b.btnBackWP.setIconResource(R.drawable.ic_cancel)
            b.btnBackWP.setIconTintResource(R.color.prime_text_primary)
            b.tvBackLabelWP.text = getString(R.string.settings_close)

            b.btnLogoutWP.setIconResource(R.drawable.ic_person)
            b.btnLogoutWP.setIconTintResource(R.color.prime_text_primary)
            b.tvLogoutWP.text = getString(R.string.settings_view_photo)
            b.tvLogoutWP.setTextColor(ContextCompat.getColor(this, R.color.prime_text_primary))

            b.btnExtraSettingsWP.setIconResource(R.drawable.ic_trash)
            b.btnExtraSettingsWP.setIconTintResource(R.color.prime_danger)
            b.tvExtraSettingsWP.text = getString(R.string.action_delete)
            b.tvExtraSettingsWP.setTextColor(ContextCompat.getColor(this, R.color.prime_danger))

            startWobbling(b)
        } else {
            b.btnBackWP.setIconResource(R.drawable.ic_arrow_back)
            b.btnBackWP.setIconTintResource(R.color.prime_text_primary)
            b.tvBackLabelWP.text = getString(R.string.action_back)

            b.btnLogoutWP.setIconResource(R.drawable.ic_exit_to_app)
            b.btnLogoutWP.setIconTintResource(R.color.prime_danger)
            b.tvLogoutWP.text = getString(R.string.settings_logout)
            b.tvLogoutWP.setTextColor(ContextCompat.getColor(this, R.color.prime_danger))

            b.btnExtraSettingsWP.setIconResource(R.drawable.ic_settings)
            b.btnExtraSettingsWP.setIconTintResource(R.color.prime_text_primary)
            b.tvExtraSettingsWP.text = getString(R.string.settings_nav_to_settings)
            b.tvExtraSettingsWP.setTextColor(ContextCompat.getColor(this, R.color.prime_text_primary))

            stopWobbling()
        }
        updateBackCallbackState()
    }

    private fun startWobbling(b: ActivitySettingsContentBinding) {
        stopWobbling()
        val viewsToWobble = listOf(
            b.btnBackWPLayout,
            b.btnChangePhotoWPLayout,
            b.btnLogoutWPLayout,
            b.btnExtraSettingsWPLayout
        )

        viewsToWobble.forEach { view ->
            val animator = ObjectAnimator.ofFloat(view, "rotation", -2.5f, 2.5f).apply {
                duration = 100
                repeatCount = ObjectAnimator.INFINITE
                repeatMode = ObjectAnimator.REVERSE
                start()
            }
            wobbleAnimators.add(animator)
        }
    }

    private fun stopWobbling() {
        wobbleAnimators.forEach { it.cancel() }
        wobbleAnimators.clear()
        binding?.let { b ->
            listOf(
                b.btnBackWPLayout,
                b.btnChangePhotoWPLayout,
                b.btnLogoutWPLayout,
                b.btnExtraSettingsWPLayout
            ).forEach { it.rotation = 0f }
        }
    }

    private fun applyAvatarState(avatarUri: String?) {
        val b = binding ?: return
        val hasPhoto = avatarUri != null
        if (hasPhoto) {
            b.layoutWithPhoto.visibility = View.VISIBLE
            b.layoutNoPhoto.visibility = View.GONE
            b.headerStaticBlock.minimumHeight = (320 * resources.displayMetrics.density).toInt()
        } else {
            b.layoutWithPhoto.visibility = View.GONE
            b.layoutNoPhoto.visibility = View.VISIBLE
            b.headerStaticBlock.minimumHeight = 0
            if (isPhotoMenuMode.value) togglePhotoMenuMode(false)
        }
        updatePhotoCardImage(b)
        if (lastHasAvatarPhoto != hasPhoto) {
            lastHasAvatarPhoto = hasPhoto
            headerMotionController?.onModeChanged()
        } else {
            headerMotionController?.syncScrollState()
        }
        b.nestedScrollView.post {
            binding?.let { current ->
                updateSettingsScrollVisuals(current, current.nestedScrollView.scrollY)
            }
        }
    }

    private fun setupSettingsTopBlurBar(b: ActivitySettingsContentBinding) {
        val container = topBlurContainer ?: return
        val blur = topBlurView ?: return
        val target = b.root.findViewById<eightbitlab.com.blurview.BlurTarget>(R.id.blurTarget) ?: return
        updateTopBlurBarHeight(b)
        // Fixed intensity independent of the blur setting in Settings.
        blur.setupSystemBarFixedBlur(
            blurTarget = target,
            blurRadius = 25f,
            scaleFactor = 8f,
            frameClearDrawable = window.decorView.background
        )
        setBlurAutoUpdateSafe(blur, false)
        topBlurInitialized = true
    }

    private fun updateTopBlurBarHeight(b: ActivitySettingsContentBinding) {
        val container = topBlurContainer ?: return
        val density = resources.displayMetrics.density
        val topInset = latestTopInset.takeIf { it > 0 } ?: getStatusBarHeight()
        val fadeTailPx = (60f * density).toInt()
        val targetHeight = topInset + fadeTailPx
        container.setSolidEdgeHeight(topInset)
        val lp = container.layoutParams
        if (lp != null && lp.height != targetHeight) {
            lp.height = targetHeight
            container.layoutParams = lp
        }
    }

    private fun resetSettingsScrollVisuals(b: ActivitySettingsContentBinding) {
        b.vProfileSheetBackground.translationY = 0f
        WinterThemeManager.syncSheetSnowTranslation(b.vProfileSheetBackground, 0f)
        b.composeHeaderBackground.scaleX = 1f
        b.composeHeaderBackground.scaleY = 1f
        b.ivProfileCover.scaleX = 1f
        b.ivProfileCover.scaleY = 1f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lastAppliedBannerBlurPx != 0f) {
            b.composeHeaderBackground.setRenderEffect(null)
            b.ivProfileCover.setRenderEffect(null)
            lastAppliedBannerBlurPx = 0f
        }
        bannerGlassOverlay?.let { glass ->
            glass.scaleX = 1f
            glass.scaleY = 1f
            glass.alpha = 0f
        }
        topBlurContainer?.let { container ->
            container.alpha = 0f
            container.translationY = 0f
            container.visibility = View.GONE
        }
        topBlurView?.let { setBlurAutoUpdateSafe(it, false) }
    }

    private fun updateSettingsScrollVisuals(b: ActivitySettingsContentBinding, scrollY: Int) {
        if (isHeaderMotionDisabled() || PrimeTransitions.areAnimationsDisabled(this)) {
            resetSettingsScrollVisuals(b)
            return
        }

        val density = resources.displayMetrics.density
        val topInset = latestTopInset.takeIf { it > 0 } ?: getStatusBarHeight()
        val rawSearchTopInScroll = b.layoutSettingsBodyContainer.top + b.cardHubSearch.top
        val liveSearchTopInScroll =
            b.layoutSettingsBodyContainer.top +
                b.layoutSettingsBodyContainer.translationY +
                b.cardHubSearch.top
        val sheetTopInScroll = b.vProfileSheetBackground.top.toFloat()
        val bannerHeight = b.composeHeaderBackground.height.toFloat().coerceAtLeast(240f * density)

        if (rawSearchTopInScroll <= 0 || sheetTopInScroll <= 0f) {
            return
        }

        val searchReachScrollY = (rawSearchTopInScroll - topInset).coerceAtLeast((120f * density).toInt())
        val collapseRange = (searchReachScrollY * 0.72f).coerceIn(180f * density, 280f * density)
        val rawCollapseT = (scrollY / collapseRange).coerceIn(0f, 1f)
        val collapseT = rawCollapseT * rawCollapseT * (3f - 2f * rawCollapseT)

        // 1. Sheet strictly follows the live visual position of "Поиск по настройкам"
        // (including layoutSettingsBodyContainer.translationY applied by ProfileHeaderMotionController).
        val desiredGapAboveSearch = 16f * density
        val maxDropToLiveSearch = (liveSearchTopInScroll - desiredGapAboveSearch - sheetTopInScroll)
            .coerceAtLeast(0f)
        val sheetTranslationY = (maxDropToLiveSearch * collapseT).coerceIn(0f, maxDropToLiveSearch)
        b.vProfileSheetBackground.translationY = sheetTranslationY
        WinterThemeManager.syncSheetSnowTranslation(b.vProfileSheetBackground, sheetTranslationY)

        // 2. Banner zooms in from the top edge and blurs behind frosted glass as the sheet drops
        val neededBottom = sheetTopInScroll + sheetTranslationY + (28f * density)
        val bannerScale = maxOf(
            1f + 0.24f * collapseT,
            neededBottom / bannerHeight
        ).coerceIn(1f, 1.75f)
        val bannerPivotX = b.composeHeaderBackground.width * 0.5f

        b.composeHeaderBackground.pivotX = bannerPivotX
        b.composeHeaderBackground.pivotY = 0f
        b.composeHeaderBackground.scaleX = bannerScale
        b.composeHeaderBackground.scaleY = bannerScale

        b.ivProfileCover.pivotX = bannerPivotX
        b.ivProfileCover.pivotY = 0f
        b.ivProfileCover.scaleX = bannerScale
        b.ivProfileCover.scaleY = bannerScale

        val bannerBlurT = maxOf(collapseT, currentAvatarExpandProgress.coerceIn(0f, 1f))
        bannerGlassOverlay?.let { glass ->
            glass.pivotX = bannerPivotX
            glass.pivotY = 0f
            glass.scaleX = bannerScale
            glass.scaleY = bannerScale
            val maxGlassAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.28f else 0.58f
            glass.alpha = maxGlassAlpha * bannerBlurT
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val rawRadius = 20f * density * bannerBlurT
            val quantizedRadius = kotlin.math.round(rawRadius * 2f) / 2f
            if (quantizedRadius != lastAppliedBannerBlurPx) {
                lastAppliedBannerBlurPx = quantizedRadius
                if (quantizedRadius <= 0.5f) {
                    b.composeHeaderBackground.setRenderEffect(null)
                    b.ivProfileCover.setRenderEffect(null)
                } else {
                    val effect = RenderEffect.createBlurEffect(
                        quantizedRadius,
                        quantizedRadius,
                        Shader.TileMode.CLAMP
                    )
                    b.composeHeaderBackground.setRenderEffect(effect)
                    b.ivProfileCover.setRenderEffect(effect)
                }
            }
        }

        // 3. Top status-bar blur gradient smoothly appears when the sheet enters under the status bar.
        val container = topBlurContainer ?: return
        val blur = topBlurView ?: return
        if (!topBlurInitialized) {
            setupSettingsTopBlurBar(b)
        }
        val liveSheetTopInViewport = (sheetTopInScroll + sheetTranslationY) - scrollY
        val revealStartPx = topInset + (24f * density)
        val revealEndPx = topInset.toFloat()
        val rawBlurT = ((revealStartPx - liveSheetTopInViewport) / (revealStartPx - revealEndPx).coerceAtLeast(1f))
            .coerceIn(0f, 1f)
        val blurT = rawBlurT * rawBlurT * (3f - 2f * rawBlurT)

        if (blurT <= 0.005f) {
            if (container.visibility != View.GONE) {
                container.alpha = 0f
                container.translationY = 0f
                container.visibility = View.GONE
                setBlurAutoUpdateSafe(blur, false)
            }
        } else {
            if (container.visibility != View.VISIBLE) {
                container.visibility = View.VISIBLE
            }
            setBlurAutoUpdateSafe(blur, true)
            container.alpha = blurT
            val slideDist = container.height.toFloat().coerceAtLeast(topInset + 28f * density) * 0.35f
            container.translationY = -slideDist * (1f - blurT)
        }
    }

    private fun openFullPhoto() {
        val myHistory = AvatarHistoryManager.getMyAvatarHistory(this)
        if (myHistory.isEmpty()) {
            PrimeNotification.show(this, getString(R.string.settings_photo_not_set))
            return
        }
        if (isClosing) return

        val myName = currentNameInDB.ifEmpty { getString(R.string.settings_default_me) }
        val mediaList = myHistory.mapIndexed { idx, uriStr ->
            ChatMessage(
                getString(R.string.settings_avatar_title),
                if (idx == 0) getString(R.string.settings_avatar_you_active) else getString(R.string.settings_avatar_you),
                myName,
                true,
                null,
                0L,
                uriStr,
                "my_avatar_preview_$idx"
            )
        }

        val startIdx = currentAvatarIndex.coerceIn(0, mediaList.size - 1)
        MediaPlayerActivity.setSharedMediaList(mediaList, startIdx)
        startActivity(Intent(this, MediaPlayerActivity::class.java))
        PrimeTransitions.applyOpenTransition(this)
    }

    private fun handlePhotoDeletionWithUndo(uriToDelete: String?) {
        val nextActive = if (!uriToDelete.isNullOrEmpty()) {
            AvatarHistoryManager.removeMyAvatar(this, uriToDelete, deleteFile = false)
        } else {
            AvatarHistoryManager.getActiveMyAvatarUri(this)
        }

        val history = AvatarHistoryManager.getMyAvatarHistory(this)
        if (history.isNotEmpty()) {
            val resolvedNext = nextActive ?: history.first()
            currentAvatarIndex = AvatarHistoryManager.getActiveMyAvatarIndex(this, history).coerceAtLeast(0)
            currentAvatarUri = resolvedNext
            applyAvatarState(resolvedNext)
        } else {
            currentAvatarIndex = 0
            currentAvatarUri = null
            applyAvatarState(null)
        }

        try {
            Glide.get(this).clearMemory()
            val appCtx = applicationContext
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    Glide.get(appCtx).clearDiskCache()
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}

        binding?.let { updatePhotoCardImage(it) }
        val backupUri = uriToDelete
        val appCtx = applicationContext
        lifecycleScope.launch(Dispatchers.IO) {
            SettingsSupport.sendProfileUpdateOverBluetooth(appCtx)
        }
        sendBroadcast(Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(packageName))
        PrimeNotification.show(this, getString(R.string.settings_photo_deleted), onUndo = {
            if (!backupUri.isNullOrEmpty()) {
                AvatarHistoryManager.addMyAvatar(this@SettingsActivity, backupUri)
                currentAvatarUri = backupUri
                applyAvatarState(backupUri)
                binding?.let { updatePhotoCardImage(it) }
                lifecycleScope.launch(Dispatchers.IO) {
                    SettingsSupport.sendProfileUpdateOverBluetooth(appCtx)
                }
                sendBroadcast(Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(packageName))
            }
        })
    }

    private fun showLogoutDialog() {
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
                    Thread.sleep(100)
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

    private fun setupBottomNav(b: ActivitySettingsContentBinding? = binding) {
        val bindingRef = b ?: binding ?: return
        val checkTabletOrEmbedded = {
            PrimeTransitions.isTabletOrMultiPane(this) || PrimeTransitions.isEmbedded(this)
        }
        val blurTarget = (bindingRef.root as? ViewGroup)
            ?: window.decorView.findViewById<ViewGroup>(android.R.id.content)
        PrimeBottomNavHelper.setup(
            activity = this,
            activeTab = PrimeBottomNavHelper.NavTab.PROFILE,
            blurTargetRoot = blurTarget,
            hideOnTabletOrEmbedded = true,
            onSameTabReselect = {
                binding?.nestedScrollView?.smoothScrollTo(0, 0)
            },
            onTabClickOverride = { tab ->
                if (tab == PrimeBottomNavHelper.NavTab.CHATS && checkTabletOrEmbedded() && !isTaskRoot) {
                    finish()
                    PrimeTransitions.applyCloseTransition(this)
                    true
                } else {
                    false
                }
            }
        )
        applyBottomBarInsets(bindingRef)
        ViewCompat.requestApplyInsets(bindingRef.root)
    }

    override fun onResume() {
        super.onResume()
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)

        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val latestTheme = WinterThemeManager.getEffectiveTheme(this)
        val latestAccent = ColorAccentManager.getCurrentAccentColor(this)
        val latestLanguageTag = PrimeLocaleManager.getCurrentLanguageTag(this)
        if (latestTheme != initialTheme || latestAccent != initialAccentColor || latestLanguageTag != initialLanguageTag) {
            recreate()
            return
        }

        val filter = IntentFilter().apply {
            addAction("com.messenger.prime.CHAT_DELETED")
            addAction("com.messenger.prime.NAV_STYLE_CHANGED")
            addAction("com.messenger.prime.AVATAR_CHANGED")
            addAction(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED)
            addAction("com.messenger.prime.ANIMATIONS_TOGGLED")
            addAction("com.messenger.prime.COVER_CHANGED")
            addAction("com.messenger.prime.WALLPAPER_CHANGED")
            addAction("com.messenger.prime.THEME_CHANGED")
            addAction("com.messenger.prime.ACCENT_CHANGED")
            addAction(PrimeLocaleManager.ACTION_LANGUAGE_CHANGED)
            addAction(PluginManager.ACTION_PLUGINS_CHANGED)
        }
        ContextCompat.registerReceiver(this, chatDeletedReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        setupBottomNav()
        LavaBackgroundState.onActivityResumed()
        isClosing = false

        val b = binding
        if (b != null && isPhotoMenuMode.value) startWobbling(b)

        val currentUser = sharedPrefs.getString("current_user", "") ?: ""
        currentLoginInDB = currentUser

        val savedName = sharedPrefs.getString("my_name", null)
            ?: sharedPrefs.getString("my_local_name", null)
            ?: sharedPrefs.getString("current_user_name", null)
            ?: sharedPrefs.getString("${currentUser}_name", null)
            ?: getString(R.string.settings_default_me)
        val savedAvatarUri = AvatarHistoryManager.getActiveMyAvatarUri(this)
            ?: sharedPrefs.getString("my_avatar", null)
            ?: sharedPrefs.getString("my_local_avatar", null)
            ?: sharedPrefs.getString("my_avatar_uri", null)
            ?: sharedPrefs.getString("${currentUser}_avatar", null)

        currentAvatarUri = savedAvatarUri
        currentNameInDB = savedName

        if (b != null) {
            b.tvUserNameStatic.text = savedName
            b.tvUserNameWP.text = savedName
            b.tvUserNameWP.isSelected = true
            applyAvatarState(savedAvatarUri)
            updateHeaderCover()
            refreshHubSummaries(b)
        }
    }

    override fun onPause() {
        super.onPause()
        btSyncHandler.removeCallbacks(btSyncRunnable)
        try {
            unregisterReceiver(chatDeletedReceiver)
        } catch (_: Exception) {}
        stopWobbling()
        binding?.avatarFrameHub?.let { AvatarFrameHelper.stopFrameRotation(it) }
        topBlurView?.let { setBlurAutoUpdateSafe(it, false) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        lastAdaptiveLayoutSig = null
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        setupBottomNav()
        binding?.let { b ->
            ViewCompat.requestApplyInsets(b.root)
            b.root.post {
                headerMotionController?.onModeChanged()
                updateTopBlurBarHeight(b)
                updateSettingsScrollVisuals(b, b.nestedScrollView.scrollY)
                WinterThemeManager.attachOrUpdateOverlay(this)
            }
        }
    }

    override fun finish() {
        LavaBackgroundState.onTransitionStart()
        super.finish()
        PrimeTransitions.applyCloseTransition(this)
    }

    override fun onDestroy() {
        headerMotionController?.detach()
        headerMotionController = null
        topBlurView?.let { setBlurAutoUpdateSafe(it, false) }
        topBlurView = null
        topBlurContainer = null
        bannerGlassOverlay = null
        btSyncHandler.removeCallbacksAndMessages(null)
        stopWobbling()
        activePhotoPickerSheet?.dismiss()
        activePhotoPickerSheet = null
        binding?.avatarFrameHub?.let { AvatarFrameHelper.stopFrameRotation(it) }
        binding = null
        super.onDestroy()
    }

    @SuppressLint("InternalInsetResource", "Discouraged")
    private fun getStatusBarHeight(): Int {
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) {
            resources.getDimensionPixelSize(resourceId)
        } else {
            (36 * resources.displayMetrics.density).toInt()
        }
    }
}
