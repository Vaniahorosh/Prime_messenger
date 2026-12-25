package com.messenger.prime

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.AnimationUtils
import android.view.animation.OvershootInterpolator
import android.webkit.MimeTypeMap
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.TooltipCompat
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.bumptech.glide.signature.ObjectKey
import com.messenger.prime.databinding.ActivityPersonInformationBinding
import com.messenger.prime.databinding.ItemGalleryMediaBinding
import com.messenger.prime.databinding.ItemPersonDateHeaderBinding
import com.messenger.prime.databinding.ItemPersonFileRowBinding
import com.messenger.prime.databinding.ItemPersonMusicRowBinding
import com.messenger.prime.events.ChatEvent
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class PersonInformationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPersonInformationBinding

    private var targetUsername: String = ""
    private var deviceAddress: String? = null
    private var avatarUriStr: String? = null
    private var isOnline: Boolean = false
    private var isNotes: Boolean = false
    private var lastHeaderPhotoKey: String? = null
    private var lastHeaderCoverKey: String? = null
    private var lastHasAvatarPhoto: Boolean? = null
    private var lastAvatarHistorySignature: String? = null
    private var lastBioText: String? = null
    private var lastUsernameText: String? = null

    private var currentTabIndex: Int = 0
    private var activeHistoryKey: String = ""
    private var topSystemInset: Int = 0
    private var bottomSystemInset: Int = 0
    private var baseScrollBottomPadding: Int = 0
    private var isSelectionBarVisible: Boolean = false
    private var headerMotionController: ProfileHeaderMotionController? = null
    private var bannerGlassOverlay: View? = null
    private var lastAppliedBannerBlurPx = -1f
    private var currentAvatarExpandProgress = 0f

    private val expandedHeaderBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (headerMotionController?.handleBackPressed() != true) {
                isEnabled = false
            }
        }
    }
    private var isTwoPaneActive: Boolean = false
    private var currentTwoPaneLeftWidthPx: Int = 0
    private var currentSafeWidthPx: Int = 0
    private var leftButtonsInitialized: Boolean = false
    private var lastDisplayedStatusText: CharSequence? = null
    private var lastDisplayedStatusConnected: Boolean? = null
    private var lastDisplayedStickyText: CharSequence? = null
    private var lastDisplayedStickyOnline: Boolean? = null
    private var currentMediaSpanCount: Int = 3
    private var userMediaSpanOverride: Int = 0
    private var activeSectionPopup: PopupWindow? = null
    private var isModalDismissing: Boolean = false
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val isFloatingModal: Boolean
        get() = ::binding.isInitialized && binding.personModalWindow != null

    private fun isHeaderMotionDisabled(): Boolean =
        isNotes ||
            isTwoPaneActive ||
            isSelectionBarVisible ||
            isFloatingModal ||
            PrimeTransitions.isTabletOrMultiPane(this) ||
            PrimeTransitions.isEmbedded(this)

    private val modalBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            dismissModalWindow()
        }
    }

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (headerMotionController?.onDispatchTouchEvent(ev) { cancelEv -> super.dispatchTouchEvent(cancelEv) } == true) {
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun handleHeaderBackClick() {
        when {
            headerMotionController?.handleBackPressed() == true -> Unit
            isSelectionBarVisible -> clearCurrentSelection()
            isFloatingModal -> dismissModalWindow()
            else -> PrimeTransitions.finishWithSwipeBack(this)
        }
    }

    private var mediaAdapter: PersonMediaAdapter? = null
    private var filesAdapter: PersonFilesAdapter? = null
    private var gifsAdapter: PersonMediaAdapter? = null
    private var musicAdapter: PersonMusicAdapter? = null

    private var tabMediaCount: Int = 0
    private var tabFilesCount: Int = 0
    private var tabGifsCount: Int = 0
    private var tabMusicCount: Int = 0

    private val selectionBackCallback = object : OnBackPressedCallback(false) {
        private val backInterpolator = FastOutSlowInInterpolator()

        override fun handleOnBackStarted(backEvent: BackEventCompat) {
            if (!::binding.isInitialized || !isSelectionBarVisible) return
            binding.layoutPersonSelectionBar.animate().cancel()
        }

        override fun handleOnBackProgressed(backEvent: BackEventCompat) {
            if (!::binding.isInitialized || !isSelectionBarVisible) return
            if (PrimeTransitions.areAnimationsDisabled(this@PersonInformationActivity)) return
            val eased = backInterpolator.getInterpolation(backEvent.progress.coerceIn(0f, 1f))
            val density = resources.displayMetrics.density
            val scale = 1f - (0.05f * eased)
            binding.layoutPersonSelectionBar.translationY = 88f * density * eased
            binding.layoutPersonSelectionBar.alpha = 1f - (0.5f * eased)
            binding.layoutPersonSelectionBar.scaleX = scale
            binding.layoutPersonSelectionBar.scaleY = scale
        }

        override fun handleOnBackCancelled() {
            if (!::binding.isInitialized || !isSelectionBarVisible) return
            binding.layoutPersonSelectionBar.animate()
                .translationY(0f)
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180L)
                .setInterpolator(backInterpolator)
                .start()
        }

        override fun handleOnBackPressed() {
            clearCurrentSelection()
        }
    }

    private val statusUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "com.messenger.prime.STATUS_UPDATED" -> {
                    updateLiveStatus()
                }
                "com.messenger.prime.AVATAR_UPDATED", "com.messenger.prime.AVATAR_CHANGED" -> {
                    refreshHeaderAvatarOnly()
                }
                "com.messenger.prime.NAME_CHANGED" -> {
                    setupHeaderUi()
                }
                AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED,
                "com.messenger.prime.ANIMATIONS_TOGGLED" -> {
                    bindPersonAvatarFrame()
                }
                "com.messenger.prime.COVER_CHANGED" -> {
                    updateHeaderCover()
                }
                "com.messenger.prime.CHAT_DELETED" -> {
                    val delAddr = intent.getStringExtra("EXTRA_ADDRESS")
                    val delName = intent.getStringExtra("EXTRA_NAME")
                    val delLogin = intent.getStringExtra("EXTRA_LOGIN")
                    val delLocalName = intent.getStringExtra("EXTRA_LOCAL_NAME")
                    val delResolvedMac = intent.getStringExtra("EXTRA_RESOLVED_MAC")
                    val hasSpecificTarget = !delAddr.isNullOrEmpty() || !delName.isNullOrEmpty() || !delLogin.isNullOrEmpty() || !delLocalName.isNullOrEmpty() || !delResolvedMac.isNullOrEmpty()
                    val isThisChat = !isNotes && (!hasSpecificTarget ||
                        (!deviceAddress.isNullOrEmpty() && (
                            deviceAddress.equals(delAddr, ignoreCase = true) ||
                            deviceAddress.equals(delName, ignoreCase = true) ||
                            deviceAddress.equals(delResolvedMac, ignoreCase = true)
                        )) ||
                        targetUsername.equals(delName, ignoreCase = true) ||
                        targetUsername.equals(delLogin, ignoreCase = true) ||
                        targetUsername.equals(delLocalName, ignoreCase = true) ||
                        targetUsername.equals(delAddr, ignoreCase = true) ||
                        targetUsername.equals(delResolvedMac, ignoreCase = true))
                    if (isThisChat) {
                        PrimeNotification.show(this@PersonInformationActivity, "Чат удален")
                        if (isFloatingModal) dismissModalWindow() else finish()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)

        val config = resources.configuration
        val isDark = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val isTabletModal = PrimeTransitions.isTabletFloatingModal(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setupEdgeToEdge(isDarkIcons = !isDark)
        if (isTabletModal) {
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window.setFormat(PixelFormat.TRANSLUCENT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    setTranslucent(true)
                } catch (_: Throwable) {}
            }
        } else {
            PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        }

        binding = ActivityPersonInformationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (isFloatingModal) {
            binding.vPersonModalBackdrop?.setBackgroundColor(
                if (isDark) 0x7A000000.toInt() else 0x520F172A.toInt()
            )
            binding.vPersonModalBackdrop?.setOnClickListener {
                dismissModalWindow()
            }
            modalBackCallback.isEnabled = true
        }

        targetUsername = intent.getStringExtra("EXTRA_CHAT_NAME") ?: "Пользователь"
        deviceAddress = intent.getStringExtra("EXTRA_DEVICE_ADDRESS")
        avatarUriStr = intent.getStringExtra("EXTRA_AVATAR_URI")
        isOnline = intent.getBooleanExtra("EXTRA_IS_ONLINE", false)
        isNotes = intent.getBooleanExtra("EXTRA_IS_NOTES", false) || targetUsername.equals("Заметки", ignoreCase = true)

        val fallbackDensity = resources.displayMetrics.density
        val fallbackTop = if (isFloatingModal) 0 else getStatusBarHeight()
        topSystemInset = fallbackTop
        if (isNotes) {
            val stickyTopPad = if (isFloatingModal) (8 * fallbackDensity).toInt() else fallbackTop
            binding.blurStickyToolbar.setPadding(0, stickyTopPad, 0, 0)
            binding.nestedScrollView.setPadding(
                binding.nestedScrollView.paddingLeft,
                stickyTopPad + (108 * fallbackDensity).toInt(),
                binding.nestedScrollView.paddingRight,
                binding.nestedScrollView.paddingBottom
            )
            binding.blurStickyToolbar.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                if (!isNotes || v.height <= 0) return@addOnLayoutChangeListener
                val targetTopPad = v.height
                if (binding.nestedScrollView.paddingTop != targetTopPad) {
                    binding.nestedScrollView.setPadding(
                        binding.nestedScrollView.paddingLeft,
                        targetTopPad,
                        binding.nestedScrollView.paddingRight,
                        baseScrollBottomPadding
                    )
                }
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val density = resources.displayMetrics.density
            val extraPadding = (12 * density).toInt()

            if (isFloatingModal) {
                topSystemInset = 0
                bottomSystemInset = 0
                baseScrollBottomPadding = if (isSelectionBarVisible) {
                    (88 * density).toInt()
                } else {
                    (24 * density).toInt()
                }
                binding.layoutWithPhoto.setPadding(
                    binding.layoutWithPhoto.paddingLeft,
                    extraPadding,
                    binding.layoutWithPhoto.paddingRight,
                    extraPadding
                )
                binding.layoutNoPhoto.setPadding(
                    binding.layoutNoPhoto.paddingLeft,
                    extraPadding,
                    binding.layoutNoPhoto.paddingRight,
                    extraPadding
                )
            } else {
                val topInset = maxOf(systemBars.top, cutout.top).takeIf { it > 0 } ?: getStatusBarHeight()
                topSystemInset = topInset

                binding.root.setPadding(cutout.left, 0, cutout.right, 0)

                binding.layoutWithPhoto.setPadding(
                    binding.layoutWithPhoto.paddingLeft,
                    topInset + extraPadding,
                    binding.layoutWithPhoto.paddingRight,
                    extraPadding
                )
                binding.layoutNoPhoto.setPadding(
                    binding.layoutNoPhoto.paddingLeft,
                    topInset + extraPadding,
                    binding.layoutNoPhoto.paddingRight,
                    extraPadding
                )

                bottomSystemInset = maxOf(systemBars.bottom, cutout.bottom)
                baseScrollBottomPadding = if (isSelectionBarVisible) {
                    bottomSystemInset + (88 * density).toInt()
                } else {
                    bottomSystemInset + (24 * density).toInt()
                }

                val lp = binding.blurStickyToolbar.layoutParams as? ViewGroup.MarginLayoutParams
                if (lp != null && lp.topMargin != 0) {
                    lp.topMargin = 0
                    binding.blurStickyToolbar.layoutParams = lp
                }
                binding.blurStickyToolbar.setPadding(0, topInset, 0, 0)
            }

            applyAdaptiveLayout(insets)
            updateScrollContainersPadding()
            updateSelectionBarLayout()

            insets
        }
        ViewCompat.requestApplyInsets(binding.root)

        onBackPressedDispatcher.addCallback(this, modalBackCallback)
        onBackPressedDispatcher.addCallback(this, selectionBackCallback)
        onBackPressedDispatcher.addCallback(this, expandedHeaderBackCallback)

        if (isFloatingModal && savedInstanceState == null && !PrimeTransitions.areAnimationsDisabled(this)) {
            playModalEnterAnimation()
        }

        // PrimePredictiveBack is now attached centrally in PrimeApplication

        val filter = IntentFilter().apply {
            addAction("com.messenger.prime.STATUS_UPDATED")
            addAction("com.messenger.prime.AVATAR_UPDATED")
            addAction("com.messenger.prime.CHAT_DELETED")
            addAction("com.messenger.prime.AVATAR_CHANGED")
            addAction(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED)
            addAction("com.messenger.prime.ANIMATIONS_TOGGLED")
            addAction("com.messenger.prime.COVER_CHANGED")
            addAction("com.messenger.prime.NAME_CHANGED")
        }
        ContextCompat.registerReceiver(
            this, statusUpdateReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
        )

        setupThemeAndBackground()
        setupMaterial3ExpressiveDesign()
        setupSelectionBar()
        setupHeaderUi()
        setupLeftColumnButtons()
        setupCategoryTabs()
        updateLiveStatus()
        PrimeTransitions.protectHorizontalScrollViews(binding.root as ViewGroup)
        PrimeMusicManager.addListener(playerListener)
        loadSharedMediaAndFiles()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        if (::binding.isInitialized) {
            ViewCompat.requestApplyInsets(binding.root)
            binding.root.post {
                updateMediaGridSpans()
                headerMotionController?.onModeChanged()
            }
        }
    }

    private val liveStatusHandler = Handler(Looper.getMainLooper())
    private val liveStatusRunnable = object : Runnable {
        override fun run() {
            if (!isFinishing && !isDestroyed) {
                updateLiveStatus()
                liveStatusHandler.postDelayed(this, 2000)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        if (!isNotes && (
                ChatHistoryManager.isChatDeletedTombstone(this, targetUsername) ||
                (!deviceAddress.isNullOrEmpty() && ChatHistoryManager.isChatDeletedTombstone(this, deviceAddress!!))
            )) {
            if (isFloatingModal) dismissModalWindow() else finish()
            return
        }
        if (::binding.isInitialized) {
            ColorAccentManager.tintViewTree(binding.root, ColorAccentManager.getCurrentAccentColor(this))
            setBlurAutoUpdateSafe(binding.blurStickyToolbar, isToolbarVisible || isNotes)
            setBlurAutoUpdateSafe(binding.layoutPersonSelectionBar, isSelectionBarVisible)
            headerMotionController?.syncScrollState()
            binding.nestedScrollView.post {
                if (::binding.isInitialized && !isFinishing && !isDestroyed) {
                    updatePersonScrollVisuals(binding.nestedScrollView.scrollY)
                }
            }
        }
        setupHeaderUi()
        updateLiveStatus()
        liveStatusHandler.removeCallbacks(liveStatusRunnable)
        liveStatusHandler.post(liveStatusRunnable)
    }

    override fun onPause() {
        headerMotionController?.onHostPause()
        if (::binding.isInitialized) {
            setBlurAutoUpdateSafe(binding.blurStickyToolbar, false)
            setBlurAutoUpdateSafe(binding.layoutPersonSelectionBar, false)
            AvatarFrameHelper.stopFrameRotation(binding.avatarFramePerson)
        }
        super.onPause()
        liveStatusHandler.removeCallbacks(liveStatusRunnable)
    }

    override fun onDestroy() {
        headerMotionController?.detach()
        headerMotionController = null
        bannerGlassOverlay = null
        ioExecutor.shutdownNow()
        if (::binding.isInitialized) {
            AvatarFrameHelper.stopFrameRotation(binding.avatarFramePerson)
        }
        super.onDestroy()
        liveStatusHandler.removeCallbacksAndMessages(null)
        try {
            unregisterReceiver(statusUpdateReceiver)
        } catch (ignored: Exception) {}
        PrimeMusicManager.removeListener(playerListener)
    }

    private val playerListener = object : PrimeMusicManager.PlayerListener {
        override fun onTrackChanged(track: TrackItem?) {
            runOnUiThread {
                if (::binding.isInitialized && !isFinishing && !isDestroyed) {
                    binding.rvSharedMusic.adapter?.notifyDataSetChanged()
                }
            }
        }

        override fun onPlaybackStateChanged(isPlaying: Boolean) {
            runOnUiThread {
                if (::binding.isInitialized && !isFinishing && !isDestroyed) {
                    binding.rvSharedMusic.adapter?.notifyDataSetChanged()
                }
            }
        }

        override fun onProgressUpdated(positionMs: Long, durationMs: Long) {}
    }

    private fun setupCategoryTabs() {
        // Switch between media, files, links, music
        binding.tabPhotoVideo.setOnClickListener { selectTab(0) }
        binding.tabFiles.setOnClickListener { selectTab(1) }
        binding.tabGifs.setOnClickListener { selectTab(2) }
        binding.tabMusic.setOnClickListener { selectTab(3) }

        binding.tabPhotoVideoSticky.setOnClickListener { selectTab(0) }
        binding.tabFilesSticky.setOnClickListener { selectTab(1) }
        binding.tabGifsSticky.setOnClickListener { selectTab(2) }
        binding.tabMusicSticky.setOnClickListener { selectTab(3) }

        selectTab(0)
    }

    private fun selectTab(index: Int) {
        if (currentTabIndex != index) {
            clearCurrentSelection()
        }
        currentTabIndex = index

        val selectedBg = R.drawable.bg_date_bubble
        val defaultBg = android.R.color.transparent
        val context = this
        val colorBrand = ContextCompat.getColor(context, R.color.prime_brand)
        val colorSec = ContextCompat.getColor(context, R.color.prime_text_secondary)

        // Reset main tabs
        binding.tabPhotoVideo.setBackgroundResource(defaultBg)
        binding.tabFiles.setBackgroundResource(defaultBg)
        binding.tabGifs.setBackgroundResource(defaultBg)
        binding.tabMusic.setBackgroundResource(defaultBg)

        binding.ivTabPhotoIcon.setColorFilter(colorSec)
        binding.tvTabPhotoTitle.setTextColor(colorSec)
        binding.tvTabPhotoCount.setTextColor(colorSec)

        binding.ivTabFilesIcon.setColorFilter(colorSec)
        binding.tvTabFilesTitle.setTextColor(colorSec)
        binding.tvTabFilesCount.setTextColor(colorSec)

        binding.ivTabGifsIcon.setColorFilter(colorSec)
        binding.tvTabGifsTitle.setTextColor(colorSec)
        binding.tvTabGifsCount.setTextColor(colorSec)

        binding.ivTabMusicIcon.setColorFilter(colorSec)
        binding.tvTabMusicTitle.setTextColor(colorSec)
        binding.tvTabMusicCount.setTextColor(colorSec)

        // Reset sticky tabs
        binding.tabPhotoVideoSticky.setBackgroundResource(defaultBg)
        binding.tabFilesSticky.setBackgroundResource(defaultBg)
        binding.tabGifsSticky.setBackgroundResource(defaultBg)
        binding.tabMusicSticky.setBackgroundResource(defaultBg)

        binding.ivTabPhotoIconSticky.setColorFilter(colorSec)
        binding.tvTabPhotoTitleSticky.setTextColor(colorSec)
        binding.tvTabPhotoCountSticky.setTextColor(colorSec)

        binding.ivTabFilesIconSticky.setColorFilter(colorSec)
        binding.tvTabFilesTitleSticky.setTextColor(colorSec)
        binding.tvTabFilesCountSticky.setTextColor(colorSec)

        binding.ivTabGifsIconSticky.setColorFilter(colorSec)
        binding.tvTabGifsTitleSticky.setTextColor(colorSec)
        binding.tvTabGifsCountSticky.setTextColor(colorSec)

        binding.ivTabMusicIconSticky.setColorFilter(colorSec)
        binding.tvTabMusicTitleSticky.setTextColor(colorSec)
        binding.tvTabMusicCountSticky.setTextColor(colorSec)

        val transitionSet = android.transition.TransitionSet()
            .addTransition(android.transition.Fade())
        transitionSet.duration = 150L
        transitionSet.interpolator = FastOutSlowInInterpolator()
        if (!PrimeTransitions.areAnimationsDisabled(this)) {
            android.transition.TransitionManager.beginDelayedTransition(binding.cardSharedContent as ViewGroup, transitionSet)
        }

        when (index) {
            0 -> {
                binding.tabPhotoVideo.setBackgroundResource(selectedBg)
                binding.ivTabPhotoIcon.setColorFilter(colorBrand)
                binding.tvTabPhotoTitle.setTextColor(colorBrand)
                binding.tvTabPhotoCount.setTextColor(colorBrand)

                binding.tabPhotoVideoSticky.setBackgroundResource(selectedBg)
                binding.ivTabPhotoIconSticky.setColorFilter(colorBrand)
                binding.tvTabPhotoTitleSticky.setTextColor(colorBrand)
                binding.tvTabPhotoCountSticky.setTextColor(colorBrand)

                binding.tvSectionHeaderTitle.text = "Фото и видео"
                binding.ivSectionHeaderIcon.setImageResource(R.drawable.ic_photo)
                binding.tvSectionHeaderCount.text = if (tabMediaCount > 0) tabMediaCount.toString() else ""
                binding.btnSectionSelect.visibility = if (tabMediaCount > 0) View.VISIBLE else View.GONE

                binding.rvSharedMedia.visibility = if (tabMediaCount == 0) View.GONE else View.VISIBLE
                binding.rvSharedFiles.visibility = View.GONE
                binding.rvSharedGifs.visibility = View.GONE
                binding.rvSharedMusic.visibility = View.GONE
                binding.tvEmptySection.visibility = if (tabMediaCount == 0) View.VISIBLE else View.GONE
                binding.tvEmptySection.text = "Нет фотографий и видео"
            }
            1 -> {
                binding.tabFiles.setBackgroundResource(selectedBg)
                binding.ivTabFilesIcon.setColorFilter(colorBrand)
                binding.tvTabFilesTitle.setTextColor(colorBrand)
                binding.tvTabFilesCount.setTextColor(colorBrand)

                binding.tabFilesSticky.setBackgroundResource(selectedBg)
                binding.ivTabFilesIconSticky.setColorFilter(colorBrand)
                binding.tvTabFilesTitleSticky.setTextColor(colorBrand)
                binding.tvTabFilesCountSticky.setTextColor(colorBrand)

                binding.tvSectionHeaderTitle.text = "Файлы"
                binding.ivSectionHeaderIcon.setImageResource(R.drawable.ic_file)
                binding.tvSectionHeaderCount.text = if (tabFilesCount > 0) tabFilesCount.toString() else ""
                binding.btnSectionSelect.visibility = if (tabFilesCount > 0) View.VISIBLE else View.GONE

                binding.rvSharedMedia.visibility = View.GONE
                binding.rvSharedFiles.visibility = if (tabFilesCount == 0) View.GONE else View.VISIBLE
                binding.rvSharedGifs.visibility = View.GONE
                binding.rvSharedMusic.visibility = View.GONE
                binding.tvEmptySection.visibility = if (tabFilesCount == 0) View.VISIBLE else View.GONE
                binding.tvEmptySection.text = "Нет отправленных файлов"
            }
            2 -> {
                binding.tabGifs.setBackgroundResource(selectedBg)
                binding.ivTabGifsIcon.setColorFilter(colorBrand)
                binding.tvTabGifsTitle.setTextColor(colorBrand)
                binding.tvTabGifsCount.setTextColor(colorBrand)

                binding.tabGifsSticky.setBackgroundResource(selectedBg)
                binding.ivTabGifsIconSticky.setColorFilter(colorBrand)
                binding.tvTabGifsTitleSticky.setTextColor(colorBrand)
                binding.tvTabGifsCountSticky.setTextColor(colorBrand)

                binding.tvSectionHeaderTitle.text = "GIF"
                binding.ivSectionHeaderIcon.setImageResource(R.drawable.ic_prime_gif)
                binding.tvSectionHeaderCount.text = if (tabGifsCount > 0) tabGifsCount.toString() else ""
                binding.btnSectionSelect.visibility = if (tabGifsCount > 0) View.VISIBLE else View.GONE

                binding.rvSharedMedia.visibility = View.GONE
                binding.rvSharedFiles.visibility = View.GONE
                binding.rvSharedGifs.visibility = if (tabGifsCount == 0) View.GONE else View.VISIBLE
                binding.rvSharedMusic.visibility = View.GONE
                binding.tvEmptySection.visibility = if (tabGifsCount == 0) View.VISIBLE else View.GONE
                binding.tvEmptySection.text = "Нет отправленных GIF"
            }
            3 -> {
                binding.tabMusic.setBackgroundResource(selectedBg)
                binding.ivTabMusicIcon.setColorFilter(colorBrand)
                binding.tvTabMusicTitle.setTextColor(colorBrand)
                binding.tvTabMusicCount.setTextColor(colorBrand)

                binding.tabMusicSticky.setBackgroundResource(selectedBg)
                binding.ivTabMusicIconSticky.setColorFilter(colorBrand)
                binding.tvTabMusicTitleSticky.setTextColor(colorBrand)
                binding.tvTabMusicCountSticky.setTextColor(colorBrand)

                binding.tvSectionHeaderTitle.text = "Музыка"
                binding.ivSectionHeaderIcon.setImageResource(R.drawable.ic_music)
                binding.tvSectionHeaderCount.text = if (tabMusicCount > 0) tabMusicCount.toString() else ""
                binding.btnSectionSelect.visibility = if (tabMusicCount > 0) View.VISIBLE else View.GONE

                binding.rvSharedMedia.visibility = View.GONE
                binding.rvSharedFiles.visibility = View.GONE
                binding.rvSharedGifs.visibility = View.GONE
                binding.rvSharedMusic.visibility = if (tabMusicCount == 0) View.GONE else View.VISIBLE
                binding.tvEmptySection.visibility = if (tabMusicCount == 0) View.VISIBLE else View.GONE
                binding.tvEmptySection.text = "Нет аудиозаписей"
            }
        }
    }

    private var hasAnySharedMedia = false
    private var isToolbarVisible = false
    private var stickyToolbarMotionProgress = 0f
    private var isStickyToolbarOutlineRounded = false
    private var stickyClipLeft = 0
    private var stickyClipTop = 0
    private var stickyClipRight = 0
    private var stickyClipBottom = 0
    private var stickyClipCornerPx = 0f
    private val stickyToolbarOutlineProvider = object : android.view.ViewOutlineProvider() {
        override fun getOutline(view: View, outline: android.graphics.Outline) {
            if (view.width <= 0 || view.height <= 0) return
            val l = stickyClipLeft.coerceIn(0, view.width)
            val t = stickyClipTop.coerceIn(0, view.height)
            val r = stickyClipRight.coerceIn(l + 1, view.width)
            val b = stickyClipBottom.coerceIn(t + 1, view.height)
            val maxR = minOf(r - l, b - t) * 0.5f
            outline.setRoundRect(l, t, r, b, stickyClipCornerPx.coerceIn(0f, maxR))
        }
    }

    private fun resetStickyToolbarTransform() {
        if (!::binding.isInitialized) return
        val toolbar = binding.blurStickyToolbar
        toolbar.animate().cancel()
        toolbar.translationX = 0f
        toolbar.translationY = 0f
        toolbar.scaleX = 1f
        toolbar.scaleY = 1f
        toolbar.alpha = if (isToolbarVisible || isNotes) 1f else 0f
        toolbar.isEnabled = true
        toolbar.isClickable = true
        binding.btnStickyBack.apply {
            isEnabled = true
            translationX = 0f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
        binding.tvStickyName.apply {
            translationX = 0f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
        binding.tvStickyStatus.apply {
            translationX = 0f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
        binding.scrollCategoryTabsSticky.apply {
            translationX = 0f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
        if (isStickyToolbarOutlineRounded) {
            toolbar.clipToOutline = false
            toolbar.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            isStickyToolbarOutlineRounded = false
        }
        stickyToolbarMotionProgress = if (isToolbarVisible || isNotes) 1f else 0f
    }

    private fun updateStickyToolbarCutoutMotion(scrollY: Int) {
        if (!::binding.isInitialized) return
        if (isNotes || isTwoPaneActive || isFloatingModal || isHeaderMotionDisabled()) return

        val d = resources.displayMetrics.density
        // The toolbar ITSELF acts as the droplet:
        // Stage 1 (0.00..0.38): clipped to a centered circle dropping straight out of the front camera cutout.
        // Stage 2 (0.30..1.00): that centered circle expands symmetrically into the full-width frosted toolbar.
        val startY = 220f * d
        val rangeY = 115f * d
        val raw = ((scrollY - startY) / rangeY).coerceIn(0f, 1f)

        val dropRaw = (raw / 0.38f).coerceIn(0f, 1f)
        val dropP = dropRaw * dropRaw * (3f - 2f * dropRaw)

        val expandRaw = ((raw - 0.30f) / 0.70f).coerceIn(0f, 1f)
        val expandP = expandRaw * expandRaw * (3f - 2f * expandRaw)

        val compRaw = ((raw - 0.42f) / 0.58f).coerceIn(0f, 1f)
        val compP = compRaw * compRaw * (3f - 2f * compRaw)

        val tabRaw = ((raw - 0.55f) / 0.45f).coerceIn(0f, 1f)
        val tabP = tabRaw * tabRaw * (3f - 2f * tabRaw)

        val toolbar = binding.blurStickyToolbar
        toolbar.animate().cancel()

        if (raw <= 0.005f) {
            if (isToolbarVisible || toolbar.visibility != View.GONE) {
                isToolbarVisible = false
                toolbar.visibility = View.GONE
                toolbar.alpha = 0f
                toolbar.isEnabled = false
                toolbar.isClickable = false
                binding.btnStickyBack.isEnabled = false
                setBlurAutoUpdateSafe(toolbar, false)
            }
            if (isStickyToolbarOutlineRounded) {
                toolbar.clipToOutline = false
                toolbar.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
                isStickyToolbarOutlineRounded = false
            }
            stickyToolbarMotionProgress = 0f
            return
        }

        if (!isToolbarVisible || toolbar.visibility != View.VISIBLE) {
            isToolbarVisible = true
            toolbar.visibility = View.VISIBLE
            setBlurAutoUpdateSafe(toolbar, true)
        }

        if (toolbar.width <= 0 || toolbar.height <= 0) {
            toolbar.alpha = (raw / 0.25f).coerceIn(0f, 1f)
            toolbar.post {
                if (!isFinishing && !isDestroyed && !isNotes && !isTwoPaneActive && !isFloatingModal && !isHeaderMotionDisabled()) {
                    updateStickyToolbarCutoutMotion(binding.nestedScrollView.scrollY)
                }
            }
            return
        }

        val w = toolbar.width.toFloat()
        val h = toolbar.height.toFloat()

        // Never distort the BlurView itself with scaleX/scaleY; always keep 1:1 full resolution at center.
        toolbar.translationX = 0f
        toolbar.translationY = 0f
        toolbar.scaleX = 1f
        toolbar.scaleY = 1f
        toolbar.alpha = (raw / 0.16f).coerceIn(0f, 1f)

        // Exact cutout center inside toolbar local coordinates
        val toolbarLoc = IntArray(2)
        toolbar.getLocationInWindow(toolbarLoc)
        val insets = ViewCompat.getRootWindowInsets(binding.root)
        val cutoutRect = insets?.displayCutout?.boundingRects?.firstOrNull()
        val cutoutCenterX = if (cutoutRect != null && cutoutRect.width() > 0) {
            (cutoutRect.exactCenterX() - toolbarLoc[0]).coerceIn(w * 0.25f, w * 0.75f)
        } else {
            w * 0.5f
        }
        val cutoutCenterY = if (cutoutRect != null && cutoutRect.height() > 0) {
            (cutoutRect.exactCenterY() - toolbarLoc[1]).coerceIn(0f, h * 0.5f)
        } else {
            (topSystemInset * 0.50f).coerceIn(10f * d, h * 0.45f)
        }

        val startDotRadius = (8f * d).coerceAtMost(minOf(w, h) * 0.22f)
        val currentDotRadius = startDotRadius + (4f * d) * dropP
        val cx = cutoutCenterX + (w * 0.5f - cutoutCenterX) * expandP
        val cy = cutoutCenterY + (h * 0.5f - cutoutCenterY) * dropP

        if (expandP < 0.995f) {
            val halfW = currentDotRadius + (w * 0.5f - currentDotRadius) * expandP
            val halfH = currentDotRadius + (h * 0.5f - currentDotRadius) * expandP
            stickyClipLeft = (cx - halfW).toInt().coerceIn(0, toolbar.width)
            stickyClipRight = (cx + halfW).toInt().coerceIn(stickyClipLeft + 1, toolbar.width)
            stickyClipTop = (cy - halfH).toInt().coerceIn(0, toolbar.height)
            stickyClipBottom = (cy + halfH).toInt().coerceIn(stickyClipTop + 1, toolbar.height)
            val maxCorner = minOf(stickyClipRight - stickyClipLeft, stickyClipBottom - stickyClipTop) * 0.5f
            stickyClipCornerPx = maxCorner * (1f - expandP)
            if (!isStickyToolbarOutlineRounded) {
                toolbar.outlineProvider = stickyToolbarOutlineProvider
                toolbar.clipToOutline = true
                isStickyToolbarOutlineRounded = true
            }
            toolbar.invalidateOutline()
        } else if (isStickyToolbarOutlineRounded) {
            toolbar.clipToOutline = false
            toolbar.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            isStickyToolbarOutlineRounded = false
        }

        // Inner components fly smoothly outward from the exact toolbar droplet center
        val centerX = w * 0.5f
        val backView = binding.btnStickyBack
        val backCenterX = (backView.left + backView.width * 0.5f).takeIf { it > 0f } ?: (40f * d)
        backView.translationX = (centerX - backCenterX) * 0.6f * (1f - compP)
        backView.translationY = -8f * d * (1f - compP)
        backView.scaleX = 0.45f + 0.55f * compP
        backView.scaleY = 0.45f + 0.55f * compP
        backView.alpha = compP

        binding.tvStickyName.apply {
            translationY = -8f * d * (1f - compP)
            scaleX = 0.72f + 0.28f * compP
            scaleY = 0.72f + 0.28f * compP
            alpha = compP
        }
        binding.tvStickyStatus.apply {
            translationY = -6f * d * (1f - compP)
            scaleX = 0.76f + 0.24f * compP
            scaleY = 0.76f + 0.24f * compP
            alpha = compP
        }
        binding.scrollCategoryTabsSticky.apply {
            pivotX = (width * 0.5f).coerceAtLeast(1f)
            pivotY = 0f
            translationY = -14f * d * (1f - tabP)
            scaleX = 0.58f + 0.42f * tabP
            scaleY = 0.66f + 0.34f * tabP
            alpha = tabP
        }

        val interactive = expandP >= 0.70f
        toolbar.isEnabled = interactive
        toolbar.isClickable = interactive
        backView.isEnabled = interactive

        stickyToolbarMotionProgress = raw
    }

    private fun setupStickyBlurToolbar(darkTheme: Boolean) {
        val overlayColor = getDefaultBlurOverlayColor(this)
        val targetRootView = (binding.personModalContentHost as? ViewGroup)
            ?: (binding.personInfoRoot as? ViewGroup)
            ?: (window.decorView.findViewById<ViewGroup>(android.R.id.content))
            ?: (window.decorView as ViewGroup)
        val clearDrawable = if (isFloatingModal) {
            ColorDrawable(ContextCompat.getColor(this, R.color.prime_base))
        } else {
            window.decorView.background
        }

        binding.blurStickyToolbar.setupBlur(
            rootView = targetRootView,
            blurRadius = 18f,
            tintColor = overlayColor,
            frameClearDrawable = clearDrawable
        )
        setBlurAutoUpdateSafe(binding.blurStickyToolbar, isNotes)

        binding.btnStickyBack.setOnClickListener {
            handleHeaderBackClick()
        }

        if (isNotes) {
            binding.headerStaticBlock.visibility = View.GONE
            binding.scrollCategoryTabs.visibility = View.GONE
            binding.blurStickyToolbar.visibility = View.VISIBLE
            isToolbarVisible = true
            resetStickyToolbarTransform()
            binding.tvStickyName.text = "Заметки"
            binding.tvStickyStatus.text = "Собранные медиафайлы"
            binding.tvStickyStatus.setTextColor(ContextCompat.getColor(this, R.color.prime_brand))
            return
        }

        updateStickyHeaderData()

        bannerGlassOverlay = binding.root.findViewById(R.id.vBannerGlassOverlay)

        headerMotionController?.detach()
        headerMotionController = ProfileHeaderMotionController(
            context = this,
            nestedScrollView = binding.nestedScrollView,
            headerStaticBlock = binding.headerStaticBlock,
            photoCard = binding.photoCard,
            avatarPager = binding.vpPhotoCard,
            avatarCounter = binding.tvAvatarCounter,
            nameView = binding.tvUserNameWP,
            statusView = binding.layoutStatusWPContainer,
            leftButtonsColumn = binding.layoutLeftColumn,
            // PersonInformationActivity drives banner zoom/blur and strict sheet tracking directly (phone only).
            coverViews = emptyList(),
            sheetBackground = null,
            contentSection = binding.layoutContentSection,
            editCoverButton = null,
            onExpandedLockChanged = { locked -> expandedHeaderBackCallback.isEnabled = locked },
            onExpandProgressChanged = { expand ->
                currentAvatarExpandProgress = expand
                if (::binding.isInitialized && !isFinishing && !isDestroyed) {
                    updatePersonScrollVisuals(binding.nestedScrollView.scrollY)
                }
            },
            onOpenFullScreenPhoto = { openAvatarInMediaPlayer() },
            isDisabled = { isHeaderMotionDisabled() },
            noPhotoLayout = binding.layoutNoPhoto,
            noPhotoNameView = binding.tvUserNameStatic,
            noPhotoStatusView = binding.tvStatusStatic,
            noPhotoButtonsRow = binding.layoutNoPhotoButtons
        ).also { controller ->
            controller.attach()
            controller.updateWindowInsets(ViewCompat.getRootWindowInsets(binding.root))
        }

        val setToolbarShown = { shouldShow: Boolean ->
            if (shouldShow != isToolbarVisible) {
                isToolbarVisible = shouldShow
                resetStickyToolbarTransform()
                if (shouldShow) {
                    setBlurAutoUpdateSafe(binding.blurStickyToolbar, true)
                    binding.blurStickyToolbar.visibility = View.VISIBLE
                    binding.blurStickyToolbar.alpha = 0f
                    binding.blurStickyToolbar.animate()
                        .alpha(1f)
                        .setDuration(180)
                        .setInterpolator(FastOutSlowInInterpolator())
                        .setListener(null)
                        .start()
                } else {
                    binding.blurStickyToolbar.animate()
                        .alpha(0f)
                        .setDuration(160)
                        .setInterpolator(FastOutSlowInInterpolator())
                        .setListener(object : android.animation.AnimatorListenerAdapter() {
                            override fun onAnimationEnd(animation: android.animation.Animator) {
                                if (!isToolbarVisible) {
                                    binding.blurStickyToolbar.visibility = View.GONE
                                    setBlurAutoUpdateSafe(binding.blurStickyToolbar, false)
                                }
                            }
                        }).start()
                }
            }
        }

        binding.nestedScrollView.setOnScrollChangeListener(NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, _ ->
            if (isTwoPaneActive) {
                headerMotionController?.resetIfDisabled()
                resetPersonScrollVisuals()
                return@OnScrollChangeListener
            }
            headerMotionController?.onScrollChanged(scrollY)
            updatePersonScrollVisuals(scrollY)
            val photoCard = binding.photoCard
            if (!photoCard.isAttachedToWindow) return@OnScrollChangeListener
            if (!isNotes && !isFloatingModal && !isHeaderMotionDisabled()) {
                updateStickyToolbarCutoutMotion(scrollY)
            } else {
                val threshold = if (binding.personRightPaneScroll != null) 220 else 250
                setToolbarShown(scrollY > threshold)
            }
        })

        binding.personRightPaneScroll?.setOnScrollChangeListener(NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, _ ->
            if (!isTwoPaneActive) return@OnScrollChangeListener
            setToolbarShown(hasAnySharedMedia && scrollY > 40)
        })
    }

    private fun computeViewTopInScroll(target: View, scrollChild: View?): Float {
        if (scrollChild == null) return 0f
        var y = 0f
        var current: View? = target
        while (current != null && current !== scrollChild) {
            y += current.top + current.translationY
            current = current.parent as? View
        }
        return if (current === scrollChild) y else 0f
    }

    private fun resetPersonScrollVisuals() {
        val sheet = binding.vProfileSheetBackground ?: return
        sheet.translationY = 0f
        WinterThemeManager.syncSheetSnowTranslation(sheet, 0f)
        binding.composeHeaderBackground.scaleX = 1f
        binding.composeHeaderBackground.scaleY = 1f
        binding.ivProfileCover.scaleX = 1f
        binding.ivProfileCover.scaleY = 1f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lastAppliedBannerBlurPx != 0f) {
            binding.composeHeaderBackground.setRenderEffect(null)
            binding.ivProfileCover.setRenderEffect(null)
            lastAppliedBannerBlurPx = 0f
        }
        bannerGlassOverlay?.let { glass ->
            glass.scaleX = 1f
            glass.scaleY = 1f
            glass.alpha = 0f
        }
    }

    private fun updatePersonScrollVisuals(scrollY: Int) {
        if (isNotes || isFloatingModal || isTwoPaneActive || isHeaderMotionDisabled() ||
            PrimeTransitions.areAnimationsDisabled(this)
        ) {
            resetPersonScrollVisuals()
            return
        }
        val sheet = binding.vProfileSheetBackground ?: return
        val scrollChild = binding.nestedScrollView.getChildAt(0) ?: return
        val density = resources.displayMetrics.density
        val sheetTopInScroll = sheet.top.toFloat()
        if (sheetTopInScroll <= 0f) return

        val anchorView: View = when {
            binding.cardPersonUsername.visibility == View.VISIBLE -> binding.cardPersonUsername
            binding.layoutProfileInfoBlocks.visibility == View.VISIBLE -> binding.layoutProfileInfoBlocks
            else -> binding.layoutContentSection
        }
        val liveAnchorTop = computeViewTopInScroll(anchorView, scrollChild)
        val rawAnchorTop = liveAnchorTop - (binding.layoutContentSection.translationY)
        if (rawAnchorTop <= 0f) return

        val anchorReachScrollY = (rawAnchorTop - topSystemInset).coerceAtLeast(120f * density)
        val collapseRange = (anchorReachScrollY * 0.72f).coerceIn(180f * density, 280f * density)
        val rawT = (scrollY / collapseRange).coerceIn(0f, 1f)
        val t = rawT * rawT * (3f - 2f * rawT)

        // Sheet strictly follows the live visual position of the username block (no top fog added here).
        val desiredGap = 16f * density
        val maxDrop = (liveAnchorTop - desiredGap - sheetTopInScroll).coerceAtLeast(0f)
        val sheetTranslationY = (maxDrop * t).coerceIn(0f, maxDrop)
        sheet.translationY = sheetTranslationY
        WinterThemeManager.syncSheetSnowTranslation(sheet, sheetTranslationY)

        // Banner zooms from top edge and blurs behind frosted glass as the sheet drops.
        val bannerHeight = binding.composeHeaderBackground.height.toFloat().coerceAtLeast(240f * density)
        val neededBottom = sheetTopInScroll + sheetTranslationY + (28f * density)
        val bannerScale = maxOf(1f + 0.24f * t, neededBottom / bannerHeight).coerceIn(1f, 1.75f)
        val bannerPivotX = binding.composeHeaderBackground.width * 0.5f

        binding.composeHeaderBackground.pivotX = bannerPivotX
        binding.composeHeaderBackground.pivotY = 0f
        binding.composeHeaderBackground.scaleX = bannerScale
        binding.composeHeaderBackground.scaleY = bannerScale

        binding.ivProfileCover.pivotX = bannerPivotX
        binding.ivProfileCover.pivotY = 0f
        binding.ivProfileCover.scaleX = bannerScale
        binding.ivProfileCover.scaleY = bannerScale

        val bannerBlurT = maxOf(t, currentAvatarExpandProgress.coerceIn(0f, 1f))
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
                    binding.composeHeaderBackground.setRenderEffect(null)
                    binding.ivProfileCover.setRenderEffect(null)
                } else {
                    val effect = RenderEffect.createBlurEffect(
                        quantizedRadius,
                        quantizedRadius,
                        Shader.TileMode.CLAMP
                    )
                    binding.composeHeaderBackground.setRenderEffect(effect)
                    binding.ivProfileCover.setRenderEffect(effect)
                }
            }
        }
    }

    private fun applyAdaptiveLayout(insets: WindowInsetsCompat) {
        val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
        val d = resources.displayMetrics.density
        val wasTwoPaneActive = isTwoPaneActive

        val adaptiveRoot = binding.personAdaptiveRoot
        val scrollRoot = binding.personScrollRoot
        val rightScroll = binding.personRightPaneScroll
        val rightContainer = binding.personRightPaneContainer
        if (adaptiveRoot == null || scrollRoot == null || rightScroll == null || rightContainer == null) {
            val profile = SettingsAdaptiveHelper.computeWindowProfile(
                activity = this,
                safeTopPx = systemBars.top,
                safeBottomPx = systemBars.bottom,
                cutoutLeftPx = cutout.left,
                cutoutRightPx = cutout.right,
                imeBottomPx = ime.bottom,
                imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            )
            currentSafeWidthPx = profile.safeWidthPx
            applyPhoneHeaderClusterSizing(profile.safeWidthDp, d)
            binding.root.post {
                updateMediaGridSpans()
            }
            return
        }

        val modalWindow = binding.personModalWindow
        val safeWidthPx: Int
        val innerTopInset: Int
        val wantTwoPane: Boolean

        if (modalWindow != null) {
            val dm = resources.displayMetrics
            val leftInset = maxOf(systemBars.left, cutout.left)
            val rightInset = maxOf(systemBars.right, cutout.right)
            val topOuterInset = maxOf(systemBars.top, cutout.top)
            val bottomOuterInset = maxOf(systemBars.bottom, cutout.bottom)
            val availW = (dm.widthPixels - leftInset - rightInset).coerceAtLeast((320 * d).toInt())
            val availH = (dm.heightPixels - topOuterInset - bottomOuterInset).coerceAtLeast((420 * d).toInt())
            val availWDp = availW / d

            val modalW = when {
                availWDp >= 920f -> minOf(availW - (64 * d).toInt(), (920 * d).toInt())
                availWDp >= 720f -> minOf(availW - (56 * d).toInt(), (820 * d).toInt())
                else -> minOf(availW - (40 * d).toInt(), (600 * d).toInt())
            }.coerceAtLeast((300 * d).toInt())

            val modalH = minOf((availH * 0.88f).toInt(), availH - (56 * d).toInt(), (840 * d).toInt())
                .coerceAtLeast(minOf(availH, (480 * d).toInt()))

            (modalWindow.layoutParams as? androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams)?.let { mlp ->
                var changed = false
                if (mlp.width != modalW) {
                    mlp.width = modalW
                    changed = true
                }
                if (mlp.height != modalH) {
                    mlp.height = modalH
                    changed = true
                }
                if (mlp.gravity != Gravity.CENTER) {
                    mlp.gravity = Gravity.CENTER
                    changed = true
                }
                val targetLeftMargin = leftInset
                val targetRightMargin = rightInset
                val targetTopMargin = topOuterInset
                val targetBottomMargin = bottomOuterInset
                if (mlp.leftMargin != targetLeftMargin || mlp.rightMargin != targetRightMargin ||
                    mlp.topMargin != targetTopMargin || mlp.bottomMargin != targetBottomMargin
                ) {
                    mlp.setMargins(targetLeftMargin, targetTopMargin, targetRightMargin, targetBottomMargin)
                    changed = true
                }
                if (changed) {
                    modalWindow.layoutParams = mlp
                }
            }

            safeWidthPx = modalW
            innerTopInset = 0
            wantTwoPane = !isNotes && (modalW / d) >= 680f
        } else {
            val profile = SettingsAdaptiveHelper.computeWindowProfile(
                activity = this,
                safeTopPx = systemBars.top,
                safeBottomPx = systemBars.bottom,
                cutoutLeftPx = cutout.left,
                cutoutRightPx = cutout.right,
                imeBottomPx = ime.bottom,
                imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            )
            safeWidthPx = profile.safeWidthPx
            innerTopInset = maxOf(systemBars.top, cutout.top).takeIf { it > 0 } ?: getStatusBarHeight()
            wantTwoPane = !isNotes && profile.isTwoPaneHub
        }

        isTwoPaneActive = wantTwoPane
        currentSafeWidthPx = safeWidthPx

        val constraintSet = ConstraintSet()
        constraintSet.clone(adaptiveRoot)

        val scrollConstraints = ConstraintSet()
        scrollConstraints.clone(scrollRoot)

        if (wantTwoPane) {
            val leftWidthPx = if (modalWindow != null) {
                (safeWidthPx * 0.38f).toInt().coerceIn((296 * d).toInt(), (356 * d).toInt())
            } else {
                (safeWidthPx * 0.38f).toInt().coerceIn((304 * d).toInt(), (396 * d).toInt())
            }
            currentTwoPaneLeftWidthPx = leftWidthPx

            constraintSet.connect(binding.nestedScrollView.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
            constraintSet.clear(binding.nestedScrollView.id, ConstraintSet.END)
            constraintSet.constrainWidth(binding.nestedScrollView.id, leftWidthPx)
            constraintSet.connect(binding.nestedScrollView.id, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
            constraintSet.connect(binding.nestedScrollView.id, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)

            constraintSet.setVisibility(rightScroll.id, View.VISIBLE)
            constraintSet.connect(rightScroll.id, ConstraintSet.START, binding.nestedScrollView.id, ConstraintSet.END)
            constraintSet.connect(rightScroll.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
            constraintSet.constrainWidth(rightScroll.id, ConstraintSet.MATCH_CONSTRAINT)
            constraintSet.connect(rightScroll.id, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
            constraintSet.connect(rightScroll.id, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)
            constraintSet.applyTo(adaptiveRoot)

            val coverHeight = innerTopInset + (184 * d).toInt()
            scrollConstraints.connect(binding.composeHeaderBackground.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
            scrollConstraints.connect(binding.composeHeaderBackground.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
            scrollConstraints.constrainWidth(binding.composeHeaderBackground.id, ConstraintSet.MATCH_CONSTRAINT)
            scrollConstraints.constrainMaxWidth(binding.composeHeaderBackground.id, 0)
            scrollConstraints.constrainHeight(binding.composeHeaderBackground.id, coverHeight)

            scrollConstraints.connect(binding.ivProfileCover.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
            scrollConstraints.connect(binding.ivProfileCover.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
            scrollConstraints.constrainWidth(binding.ivProfileCover.id, ConstraintSet.MATCH_CONSTRAINT)
            scrollConstraints.constrainMaxWidth(binding.ivProfileCover.id, 0)
            scrollConstraints.constrainHeight(binding.ivProfileCover.id, coverHeight)

            val headerTopMargin = if (modalWindow != null) (56 * d).toInt() else innerTopInset + (68 * d).toInt()
            scrollConstraints.setMargin(binding.headerStaticBlock.id, ConstraintSet.TOP, headerTopMargin)

            if (binding.layoutContentSection.parent !== rightContainer) {
                (binding.layoutContentSection.parent as? ViewGroup)?.removeView(binding.layoutContentSection)
                rightContainer.addView(binding.layoutContentSection)
            }
            scrollConstraints.applyTo(scrollRoot)

            val rightAvailPx = (safeWidthPx - leftWidthPx - (40 * d).toInt()).coerceAtLeast((280 * d).toInt())
            val maxRightContentPx = minOf(rightAvailPx, (820 * d).toInt())
            binding.layoutContentSection.layoutParams = FrameLayout.LayoutParams(
                maxRightContentPx,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL
            )
            binding.layoutContentSection.setPadding(0, (4 * d).toInt(), 0, 0)

            setCoverRoundedOutline(binding.composeHeaderBackground, roundLeft = false, roundRight = true, radiusPx = 20f * d)
            setCoverRoundedOutline(binding.ivProfileCover, roundLeft = false, roundRight = true, radiusPx = 20f * d)

            val leftDp = leftWidthPx / d
            val photoSizePx = when {
                leftDp < 340f -> (156 * d).toInt()
                leftDp < 375f -> (172 * d).toInt()
                else -> (184 * d).toInt()
            }
            binding.photoCard.layoutParams?.let { lp ->
                if (lp.width != photoSizePx || lp.height != photoSizePx) {
                    lp.width = photoSizePx
                    lp.height = photoSizePx
                    binding.photoCard.layoutParams = lp
                }
            }

            binding.layoutStickyUserRow?.visibility = View.GONE
            (binding.blurStickyToolbar.layoutParams as? FrameLayout.LayoutParams)?.let { blp ->
                blp.gravity = Gravity.TOP or Gravity.START
                blp.marginStart = leftWidthPx
                blp.width = (safeWidthPx - leftWidthPx).coerceAtLeast(1)
                binding.blurStickyToolbar.layoutParams = blp
            }
            val stickyTopPad = if (modalWindow != null) (8 * d).toInt() else (4 * d).toInt()
            binding.layoutStickyToolbarInner?.setPadding((20 * d).toInt(), stickyTopPad, (20 * d).toInt(), (10 * d).toInt())

            val shouldShowStickyTabs = hasAnySharedMedia && rightScroll.scrollY > 72
            if (!shouldShowStickyTabs && isToolbarVisible) {
                isToolbarVisible = false
                resetStickyToolbarTransform()
                binding.blurStickyToolbar.visibility = View.GONE
                binding.blurStickyToolbar.alpha = 0f
                setBlurAutoUpdateSafe(binding.blurStickyToolbar, false)
            } else if (shouldShowStickyTabs && isStickyToolbarOutlineRounded) {
                resetStickyToolbarTransform()
            }
        } else {
            currentTwoPaneLeftWidthPx = 0

            constraintSet.connect(binding.nestedScrollView.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
            constraintSet.connect(binding.nestedScrollView.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
            constraintSet.constrainWidth(binding.nestedScrollView.id, ConstraintSet.MATCH_CONSTRAINT)
            constraintSet.connect(binding.nestedScrollView.id, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
            constraintSet.connect(binding.nestedScrollView.id, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)
            constraintSet.setVisibility(rightScroll.id, View.GONE)
            constraintSet.applyTo(adaptiveRoot)

            if (binding.layoutContentSection.parent !== scrollRoot) {
                (binding.layoutContentSection.parent as? ViewGroup)?.removeView(binding.layoutContentSection)
                scrollRoot.addView(binding.layoutContentSection)
            }

            val maxWideCoverPx = if (modalWindow == null && (safeWidthPx / d) >= 600f) (640 * d).toInt() else 0
            val coverHeight = if (modalWindow != null) (208 * d).toInt() else (240 * d).toInt()
            scrollConstraints.connect(binding.composeHeaderBackground.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
            scrollConstraints.connect(binding.composeHeaderBackground.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
            scrollConstraints.constrainWidth(binding.composeHeaderBackground.id, ConstraintSet.MATCH_CONSTRAINT)
            scrollConstraints.constrainMaxWidth(binding.composeHeaderBackground.id, maxWideCoverPx)
            scrollConstraints.constrainHeight(binding.composeHeaderBackground.id, coverHeight)

            scrollConstraints.connect(binding.ivProfileCover.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
            scrollConstraints.connect(binding.ivProfileCover.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
            scrollConstraints.constrainWidth(binding.ivProfileCover.id, ConstraintSet.MATCH_CONSTRAINT)
            scrollConstraints.constrainMaxWidth(binding.ivProfileCover.id, maxWideCoverPx)
            scrollConstraints.constrainHeight(binding.ivProfileCover.id, coverHeight)

            scrollConstraints.setMargin(binding.headerStaticBlock.id, ConstraintSet.TOP, if (modalWindow != null) (72 * d).toInt() else (96 * d).toInt())

            val maxContentWidthPx = if (isNotes) (760 * d).toInt() else (640 * d).toInt()
            scrollConstraints.connect(binding.layoutContentSection.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
            scrollConstraints.connect(binding.layoutContentSection.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
            scrollConstraints.connect(binding.layoutContentSection.id, ConstraintSet.TOP, binding.layoutProfileInfoBlocks.id, ConstraintSet.BOTTOM)
            scrollConstraints.constrainWidth(binding.layoutContentSection.id, ConstraintSet.MATCH_CONSTRAINT)
            scrollConstraints.constrainMaxWidth(binding.layoutContentSection.id, maxContentWidthPx)
            scrollConstraints.applyTo(scrollRoot)

            binding.layoutContentSection.setPadding((16 * d).toInt(), (4 * d).toInt(), (16 * d).toInt(), 0)

            val shouldRoundSides = modalWindow == null && maxWideCoverPx > 0 && safeWidthPx > maxWideCoverPx
            setCoverRoundedOutline(binding.composeHeaderBackground, roundLeft = shouldRoundSides, roundRight = shouldRoundSides, radiusPx = 24f * d)
            setCoverRoundedOutline(binding.ivProfileCover, roundLeft = shouldRoundSides, roundRight = shouldRoundSides, radiusPx = 24f * d)

            val safeWidthDp = safeWidthPx / d
            val photoSizePx = if (safeWidthDp < 440f) (168 * d).toInt() else (188 * d).toInt()
            binding.photoCard.layoutParams?.let { lp ->
                if (lp.width != photoSizePx || lp.height != photoSizePx) {
                    lp.width = photoSizePx
                    lp.height = photoSizePx
                    binding.photoCard.layoutParams = lp
                }
            }

            binding.layoutStickyUserRow?.visibility = View.VISIBLE
            (binding.blurStickyToolbar.layoutParams as? FrameLayout.LayoutParams)?.let { blp ->
                blp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                blp.marginStart = 0
                blp.width = ViewGroup.LayoutParams.MATCH_PARENT
                binding.blurStickyToolbar.layoutParams = blp
            }
            val stickyExtraSide = if (safeWidthPx > maxContentWidthPx) {
                ((safeWidthPx - maxContentWidthPx) / 2) + (16 * d).toInt()
            } else {
                (16 * d).toInt()
            }
            binding.layoutStickyToolbarInner?.setPadding(stickyExtraSide, (8 * d).toInt(), stickyExtraSide, (8 * d).toInt())

            if (!isNotes && binding.nestedScrollView.scrollY <= 220 && isToolbarVisible) {
                isToolbarVisible = false
                resetStickyToolbarTransform()
                binding.blurStickyToolbar.visibility = View.GONE
                binding.blurStickyToolbar.alpha = 0f
                setBlurAutoUpdateSafe(binding.blurStickyToolbar, false)
            } else if (!isNotes && !isFloatingModal && !isHeaderMotionDisabled()) {
                updateStickyToolbarCutoutMotion(binding.nestedScrollView.scrollY)
            }
        }

        if (wasTwoPaneActive != isTwoPaneActive) {
            headerMotionController?.onModeChanged()
        }

        binding.root.post {
            updateMediaGridSpans()
        }
    }

    private fun applyPhoneHeaderClusterSizing(safeWidthDp: Float, d: Float) {
        val photoSizeDp = when {
            safeWidthDp < 370f -> 180
            safeWidthDp < 420f -> 192
            else -> 208
        }
        val photoBias = when {
            safeWidthDp < 370f -> 0.64f
            safeWidthDp < 420f -> 0.60f
            else -> 0.54f
        }
        val photoSizePx = (photoSizeDp * d).toInt()
        (binding.photoCard.layoutParams as? ConstraintLayout.LayoutParams)?.let { lp ->
            var changed = false
            if (lp.width != photoSizePx || lp.height != photoSizePx) {
                lp.width = photoSizePx
                lp.height = photoSizePx
                changed = true
            }
            if (lp.horizontalBias != photoBias) {
                lp.horizontalBias = photoBias
                changed = true
            }
            if (changed) {
                binding.photoCard.layoutParams = lp
            }
        }

        if (binding.layoutLeftColumn.orientation != android.widget.LinearLayout.VERTICAL) return

        val colWidthDp = when {
            safeWidthDp < 370f -> 90
            safeWidthDp < 420f -> 94
            else -> 98
        }
        val colWidthPx = (colWidthDp * d).toInt()
        binding.layoutLeftColumn.layoutParams?.let { lp ->
            if (lp.width != colWidthPx) {
                lp.width = colWidthPx
                binding.layoutLeftColumn.layoutParams = lp
            }
        }

        val btnSizeDp = when {
            safeWidthDp < 370f -> 35
            safeWidthDp < 420f -> 37
            else -> 39
        }
        val iconSizeDp = when {
            safeWidthDp < 370f -> 18
            safeWidthDp < 420f -> 19
            else -> 20
        }
        val gapDp = if (safeWidthDp < 370f) 3 else 4
        val cornerRadiusDp = when {
            safeWidthDp < 370f -> 12
            safeWidthDp < 420f -> 13
            else -> 14
        }

        val gapPx = (gapDp * d).toInt()
        val btnSizePx = (btnSizeDp * d).toInt()
        val iconSizePx = (iconSizeDp * d).toInt()
        val cornerRadiusPx = (cornerRadiusDp * d).toInt()

        val items = listOf(
            binding.btnBackLayout,
            binding.btnViewPhotoLayout,
            binding.btnReaderModeLayout,
            binding.btnDeleteChatLayout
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

        listOf(binding.btnBack, binding.btnViewPhoto, binding.btnReaderMode, binding.btnDeleteChat).forEach { btn ->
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

    private fun updateScrollContainersPadding() {
        val density = resources.displayMetrics.density
        val selectionExtra = if (isSelectionBarVisible) (88 * density).toInt() else (24 * density).toInt()
        baseScrollBottomPadding = bottomSystemInset + selectionExtra

        if (isTwoPaneActive) {
            binding.nestedScrollView.setPadding(
                binding.nestedScrollView.paddingLeft,
                0,
                binding.nestedScrollView.paddingRight,
                bottomSystemInset + (24 * density).toInt()
            )
            binding.personRightPaneScroll?.let { rScroll ->
                val rightTopPad = topSystemInset + (8 * density).toInt()
                rScroll.setPadding(
                    rScroll.paddingLeft,
                    rightTopPad,
                    rScroll.paddingRight,
                    baseScrollBottomPadding
                )
            }
        } else if (isNotes) {
            val toolbarHeight = binding.blurStickyToolbar.height.takeIf { it > 0 }
                ?: (topSystemInset + (108 * density).toInt())
            binding.nestedScrollView.setPadding(
                binding.nestedScrollView.paddingLeft,
                toolbarHeight,
                binding.nestedScrollView.paddingRight,
                baseScrollBottomPadding
            )
        } else {
            binding.nestedScrollView.setPadding(
                binding.nestedScrollView.paddingLeft,
                0,
                binding.nestedScrollView.paddingRight,
                baseScrollBottomPadding
            )
        }
    }

    private fun updateSelectionBarLayout() {
        val density = resources.displayMetrics.density
        val lp = binding.layoutPersonSelectionBar.layoutParams as? FrameLayout.LayoutParams ?: return
        val bottomMargin = bottomSystemInset + (14 * density).toInt()
        val maxBarWidthPx = (560 * density).toInt()
        val horizontalMargin = (16 * density).toInt()

        if (binding.personAdaptiveRoot != null && currentSafeWidthPx > 0) {
            if (isTwoPaneActive && currentTwoPaneLeftWidthPx > 0) {
                val rightPaneW = (currentSafeWidthPx - currentTwoPaneLeftWidthPx).coerceAtLeast((280 * density).toInt())
                val barWidth = minOf(rightPaneW - horizontalMargin * 2, maxBarWidthPx).coerceAtLeast((240 * density).toInt())
                lp.gravity = Gravity.BOTTOM or Gravity.START
                lp.width = barWidth
                lp.marginStart = currentTwoPaneLeftWidthPx + ((rightPaneW - barWidth) / 2)
                lp.marginEnd = horizontalMargin
                lp.bottomMargin = bottomMargin
            } else {
                val barWidth = minOf(currentSafeWidthPx - horizontalMargin * 2, maxBarWidthPx).coerceAtLeast((240 * density).toInt())
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.width = barWidth
                lp.marginStart = horizontalMargin
                lp.marginEnd = horizontalMargin
                lp.bottomMargin = bottomMargin
            }
        } else {
            lp.bottomMargin = bottomMargin
        }
        binding.layoutPersonSelectionBar.layoutParams = lp
    }

    private fun setCoverRoundedOutline(
        view: View,
        roundLeft: Boolean,
        roundRight: Boolean,
        radiusPx: Float
    ) {
        if (!roundLeft && !roundRight) {
            view.outlineProvider = ViewOutlineProvider.BACKGROUND
            view.clipToOutline = false
            return
        }
        val rInt = radiusPx.toInt().coerceAtLeast(1)
        view.outlineProvider = object : ViewOutlineProvider() {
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

    private fun computeMediaSpanCount(): Int {
        if (userMediaSpanOverride == 0) {
            userMediaSpanOverride = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
                .getInt("media_grid_span_count", 0)
                .let { if (it in 2..6) it else 0 }
        }
        if (userMediaSpanOverride in 2..6) {
            return userMediaSpanOverride
        }
        val density = resources.displayMetrics.density
        val measuredW = binding.cardSharedContent?.width?.takeIf { it > 0 }
            ?: binding.layoutContentSection.width.takeIf { it > 0 }
            ?: run {
                val fallbackSafe = if (currentSafeWidthPx > 0) currentSafeWidthPx else resources.displayMetrics.widthPixels
                if (isTwoPaneActive && currentTwoPaneLeftWidthPx > 0) {
                    minOf(fallbackSafe - currentTwoPaneLeftWidthPx - (40 * density).toInt(), (820 * density).toInt())
                } else {
                    minOf(fallbackSafe, (640 * density).toInt())
                }
            }
        val widthDp = measuredW / density
        return when {
            widthDp >= 700f -> 6
            widthDp >= 520f -> 5
            widthDp >= 380f -> 4
            else -> 3
        }
    }

    private fun adjustMediaGridSpan(delta: Int): Int {
        val current = currentMediaSpanCount.takeIf { it in 2..6 } ?: computeMediaSpanCount()
        val updated = (current + delta).coerceIn(2, 6)
        if (updated == current) return current
        userMediaSpanOverride = updated
        getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
            .edit()
            .putInt("media_grid_span_count", updated)
            .apply()
        val activeGrid = if (currentTabIndex == 2) binding.rvSharedGifs else binding.rvSharedMedia
        androidx.transition.TransitionManager.beginDelayedTransition(
            activeGrid,
            androidx.transition.ChangeBounds().apply {
                duration = 180L
                interpolator = FastOutSlowInInterpolator()
            }
        )
        updateMediaGridSpans(animateItems = true)
        return updated
    }

    private fun attachMediaGridPinchZoom(recyclerView: RecyclerView) {
        val detector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            private var cumulativeScale = 1f

            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                cumulativeScale = 1f
                recyclerView.animate().cancel()
                recyclerView.pivotX = detector.focusX.coerceIn(0f, recyclerView.width.toFloat().coerceAtLeast(1f))
                recyclerView.pivotY = detector.focusY.coerceIn(0f, recyclerView.height.toFloat().coerceAtLeast(1f))
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                cumulativeScale *= detector.scaleFactor
                // Continuous Google Photos-style live scale feedback while pinching
                val visualScale = cumulativeScale.coerceIn(0.84f, 1.18f)
                recyclerView.scaleX = visualScale
                recyclerView.scaleY = visualScale

                if (cumulativeScale >= 1.16f) {
                    val prev = currentMediaSpanCount
                    val next = adjustMediaGridSpan(-1)
                    if (next != prev) {
                        recyclerView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        recyclerView.scaleX = 0.94f
                        recyclerView.scaleY = 0.94f
                        recyclerView.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(180L)
                            .setInterpolator(FastOutSlowInInterpolator())
                            .start()
                    }
                    cumulativeScale = 1f
                } else if (cumulativeScale <= 0.85f) {
                    val prev = currentMediaSpanCount
                    val next = adjustMediaGridSpan(+1)
                    if (next != prev) {
                        recyclerView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        recyclerView.scaleX = 1.06f
                        recyclerView.scaleY = 1.06f
                        recyclerView.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(180L)
                            .setInterpolator(FastOutSlowInInterpolator())
                            .start()
                    }
                    cumulativeScale = 1f
                }
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                recyclerView.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(170L)
                    .setInterpolator(FastOutSlowInInterpolator())
                    .start()
            }
        })

        recyclerView.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                if (e.pointerCount >= 2) {
                    rv.parent?.requestDisallowInterceptTouchEvent(true)
                    detector.onTouchEvent(e)
                    return true
                }
                return false
            }

            override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {
                detector.onTouchEvent(e)
                if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) {
                    rv.parent?.requestDisallowInterceptTouchEvent(false)
                    if (rv.scaleX != 1f || rv.scaleY != 1f) {
                        rv.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(170L)
                            .setInterpolator(FastOutSlowInInterpolator())
                            .start()
                    }
                }
            }
        })
    }

    private fun showSectionMenuPopup(anchor: View) {
        activeSectionPopup?.dismiss()
        val d = resources.displayMetrics.density
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val dividerColor = ContextCompat.getColor(this, R.color.prime_divider)
        val textPrimary = ContextCompat.getColor(this, R.color.prime_text_primary)
        val textSecondary = ContextCompat.getColor(this, R.color.prime_text_secondary)
        val isGridTab = currentTabIndex == 0 || currentTabIndex == 2

        val fallbackBgColor = getLowRamBlurFallbackColor(this)
        val cardBgDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 24f * d
            setColor(fallbackBgColor)
        }
        val blurCard = eightbitlab.com.blurview.BlurView(this).apply {
            background = cardBgDrawable
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            elevation = 0f
        }
        val rootCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padV = (8 * d).toInt()
            val padH = (8 * d).toInt()
            setPadding(padH, padV, padH, padV)
        }
        blurCard.addView(
            rootCard,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        try {
            val contentRoot = window.decorView.findViewById<ViewGroup>(android.R.id.content)
                ?: (window.decorView as? ViewGroup)
            val overlayColor = getDefaultBlurOverlayColor(this)
            val blurTarget = findBlurTargetForAnchor(anchor, blurCard, contentRoot)
            if (blurTarget != null) {
                cardBgDrawable.setColor(Color.TRANSPARENT)
                blurCard.setupBlurTarget(
                    blurTarget = blurTarget,
                    blurRadius = 22f,
                    tintColor = overlayColor,
                    frameClearDrawable = window.decorView.background
                )
            } else if (contentRoot != null) {
                blurCard.setupBlur(contentRoot, 22f, overlayColor, window.decorView.background)
            }
        } catch (_: Exception) {
            cardBgDrawable.setColor(fallbackBgColor)
        }

        if (isGridTab) {
            val gridRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding((10 * d).toInt(), (4 * d).toInt(), (6 * d).toInt(), (4 * d).toInt())
            }

            val label = TextView(this).apply {
                text = "Сетка"
                setTextColor(textPrimary)
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = (12 * d).toInt()
                }
            }
            gridRow.addView(label)

            val spanValueTv = TextView(this).apply {
                text = currentMediaSpanCount.toString()
                setTextColor(accentColor)
                textSize = 14f
                fontFeatureSettings = "tnum"
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                minWidth = (28 * d).toInt()
            }

            fun makeStepButton(symbol: String, onClick: () -> Unit): TextView {
                return TextView(this).apply {
                    text = symbol
                    setTextColor(accentColor)
                    textSize = 18f
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 12f * d
                        setColor(ColorUtils.setAlphaComponent(accentColor, 26))
                    }
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { v ->
                        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onClick()
                    }
                    layoutParams = LinearLayout.LayoutParams((36 * d).toInt(), (36 * d).toInt())
                }
            }

            // "−" = smaller items (more columns), "+" = larger items (fewer columns)
            val minusBtn = makeStepButton("−") {
                val updated = adjustMediaGridSpan(+1)
                spanValueTv.text = updated.toString()
            }
            val plusBtn = makeStepButton("+") {
                val updated = adjustMediaGridSpan(-1)
                spanValueTv.text = updated.toString()
            }
            gridRow.addView(minusBtn)
            gridRow.addView(spanValueTv)
            gridRow.addView(plusBtn)
            rootCard.addView(gridRow)

            val divider = View(this).apply {
                setBackgroundColor(dividerColor)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    (1 * d).toInt().coerceAtLeast(1)
                ).apply {
                    setMargins((8 * d).toInt(), (6 * d).toInt(), (8 * d).toInt(), (6 * d).toInt())
                }
            }
            rootCard.addView(divider)
        }

        val selectRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = (44 * d).toInt()
            setPadding((10 * d).toInt(), (8 * d).toInt(), (12 * d).toInt(), (8 * d).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14f * d
                setColor(Color.TRANSPARENT)
            }
            val typedVal = android.util.TypedValue()
            if (theme.resolveAttribute(android.R.attr.selectableItemBackground, typedVal, true)) {
                foreground = ContextCompat.getDrawable(this@PersonInformationActivity, typedVal.resourceId)
            }
            isClickable = true
            isFocusable = true
        }

        val selectIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_done_all)
            imageTintList = ColorStateList.valueOf(textSecondary)
            layoutParams = LinearLayout.LayoutParams((20 * d).toInt(), (20 * d).toInt()).apply {
                marginEnd = (12 * d).toInt()
            }
        }
        val selectText = TextView(this).apply {
            text = if (isSelectionBarVisible) "Готово" else "Выбрать все"
            setTextColor(textPrimary)
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        selectRow.addView(selectIcon)
        selectRow.addView(selectText)
        rootCard.addView(selectRow)

        val popup = PopupWindow(
            blurCard,
            (224 * d).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 12f * d
        }

        selectRow.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            popup.dismiss()
            if (isSelectionBarVisible) {
                clearCurrentSelection()
            } else {
                toggleTabSelectionModeFromHeader()
                toggleSelectAllInCurrentTab()
            }
        }

        activeSectionPopup = popup
        popup.setOnDismissListener {
            setBlurAutoUpdateSafe(blurCard, false)
            if (activeSectionPopup === popup) activeSectionPopup = null
        }

        blurCard.alpha = 0f
        blurCard.scaleX = 0.92f
        blurCard.scaleY = 0.92f
        blurCard.pivotX = (204 * d)
        blurCard.pivotY = 0f
        popup.showAsDropDown(anchor, -(184 * d).toInt(), (4 * d).toInt(), Gravity.TOP or Gravity.START)
        blurCard.post {
            if (popup.isShowing) {
                setBlurAutoUpdateSafe(blurCard, true)
                blurCard.invalidate()
            }
        }
        blurCard.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(170)
            .setInterpolator(FastOutSlowInInterpolator())
            .start()
    }

    private fun updateMediaGridSpans(animateItems: Boolean = false) {
        val spanCount = computeMediaSpanCount()
        currentMediaSpanCount = spanCount
        (binding.rvSharedMedia.layoutManager as? GridLayoutManager)?.let { glm ->
            if (glm.spanCount != spanCount) {
                glm.spanCount = spanCount
                glm.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(position: Int): Int {
                        return if (mediaAdapter?.getItemViewType(position) == PersonMediaAdapter.TYPE_HEADER) spanCount else 1
                    }
                }
                val count = mediaAdapter?.itemCount ?: 0
                if (animateItems && count > 0) {
                    mediaAdapter?.notifyItemRangeChanged(0, count)
                } else {
                    mediaAdapter?.notifyDataSetChanged()
                }
            }
        }
        (binding.rvSharedGifs.layoutManager as? GridLayoutManager)?.let { glm ->
            if (glm.spanCount != spanCount) {
                glm.spanCount = spanCount
                glm.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(position: Int): Int {
                        return if (gifsAdapter?.getItemViewType(position) == PersonMediaAdapter.TYPE_HEADER) spanCount else 1
                    }
                }
                val count = gifsAdapter?.itemCount ?: 0
                if (animateItems && count > 0) {
                    gifsAdapter?.notifyItemRangeChanged(0, count)
                } else {
                    gifsAdapter?.notifyDataSetChanged()
                }
            }
        }
    }

    @SuppressLint("InternalInsetResource", "Discouraged")
    private fun getStatusBarHeight(): Int {
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else (24 * resources.displayMetrics.density).toInt()
    }

    private fun updateStickyHeaderData() {
        if (!::binding.isInitialized) return
        if (isNotes) {
            binding.tvStickyName.text = "Заметки"
            binding.tvStickyStatus.text = "Собранные медиафайлы"
            return
        }
        val nameText = binding.tvUserNameWP.text
        if (binding.tvStickyName.text?.toString() != nameText?.toString()) {
            binding.tvStickyName.text = nameText
        }
        val statusText = binding.tvStatusWP.text
        val isGreen = binding.tvStatusWP.currentTextColor == ContextCompat.getColor(this, R.color.prime_success)
        if (lastDisplayedStickyText?.toString() != statusText?.toString() || lastDisplayedStickyOnline != isGreen) {
            lastDisplayedStickyText = statusText
            lastDisplayedStickyOnline = isGreen
            binding.tvStickyStatus.animateSlideDownText(statusText)
            binding.tvStickyStatus.setTextColor(
                if (isGreen) ContextCompat.getColor(this, R.color.prime_success)
                else ContextCompat.getColor(this, R.color.prime_text_secondary)
            )
        }
    }

    private fun setupThemeAndBackground() {
        val darkTheme = SettingsSupport.isDarkThemeActive(this)

        if (isNotes) {
            binding.nestedScrollView.setBackgroundColor(Color.TRANSPARENT)
            binding.composeHeaderBackground.visibility = View.GONE
            binding.vProfileSheetBackground?.visibility = View.GONE
        } else {
            binding.nestedScrollView.setBackgroundColor(ContextCompat.getColor(this, R.color.prime_base))
            binding.vProfileSheetBackground?.alpha = 1f
            binding.vProfileSheetBackground?.visibility = View.VISIBLE
            binding.composeHeaderBackground.visibility = View.VISIBLE
            binding.composeHeaderBackground.apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent {
                    PrimeTheme(darkTheme = darkTheme) {
                        AnimatedBackground(darkTheme = darkTheme, ignoreSettingsToggle = false)
                    }
                }
            }
        }

        setupStickyBlurToolbar(darkTheme)
    }

    private var currentAvatarIndex = 0

    private fun getCombinedContactAvatarHistory(): List<String> {
        val list = mutableListOf<String>()
        fun addAllUnique(items: List<String>) {
            for (item in items) {
                if (item.isNotBlank() && list.none { AvatarHistoryManager.isSameAvatarPath(it, item) }) {
                    list.add(item)
                }
            }
        }

        if (!deviceAddress.isNullOrEmpty()) {
            addAllUnique(AvatarHistoryManager.getContactAvatarHistory(this, deviceAddress!!))
        }
        if (!targetUsername.isNullOrEmpty()) {
            addAllUnique(AvatarHistoryManager.getContactAvatarHistory(this, targetUsername))
        }

        if (list.isEmpty() && !avatarUriStr.isNullOrEmpty()) {
            val (_, file) = parseAvatarModelAndFile(avatarUriStr)
            if (file == null || file.exists()) {
                if (!deviceAddress.isNullOrEmpty()) {
                    AvatarHistoryManager.addContactAvatar(this, deviceAddress!!, avatarUriStr!!)
                }
                if (!targetUsername.isNullOrEmpty()) {
                    AvatarHistoryManager.addContactAvatar(this, targetUsername, avatarUriStr!!)
                }
                if (!deviceAddress.isNullOrEmpty()) {
                    addAllUnique(AvatarHistoryManager.getContactAvatarHistory(this, deviceAddress!!))
                }
                if (!targetUsername.isNullOrEmpty()) {
                    addAllUnique(AvatarHistoryManager.getContactAvatarHistory(this, targetUsername))
                }
            }
        }
        return list
    }

    private fun setupMaterial3ExpressiveDesign() {
        val density = resources.displayMetrics.density
        val expressRadiusPx = 24f * density

        try {
            binding.cardPersonUsername.addBounceTouchEffect()
            binding.btnViewPhoto.addBounceTouchEffect()
            binding.btnReaderMode.addBounceTouchEffect()
            binding.btnDeleteChat.addBounceTouchEffect()
            binding.btnBack.addBounceTouchEffect()
            binding.btnStickyBack.addBounceTouchEffect()
            binding.tabPhotoVideo.addBounceTouchEffect()
            binding.tabFiles.addBounceTouchEffect()
            binding.tabGifs.addBounceTouchEffect()
            binding.tabMusic.addBounceTouchEffect()

            binding.cardSharedContent?.let {
                if (it is com.google.android.material.card.MaterialCardView) {
                    it.radius = expressRadiusPx
                }
            }

            // Apply M3E shape to section header icon
            val accentColor = ColorAccentManager.getCurrentAccentColor(this)
            val isNight = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            val iconBgAlpha = if (isNight) 50 else 30
            val iconBgColor = ColorUtils.setAlphaComponent(accentColor, iconBgAlpha)
            val iconPadding = (6 * density).toInt()

            binding.ivSectionHeaderIcon?.let { icon ->
                icon.background = com.messenger.prime.shapes.M3EDrawable(
                    shape = com.messenger.prime.shapes.M3EShapes.cookie6Sided,
                    color = iconBgColor
                )
                icon.setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
            }
        } catch (e: Exception) {
            android.util.Log.e("PersonInfoM3", "Error applying M3 Expressive design", e)
        }
    }

    private fun setupSelectionBar() {
        val overlayColor = getDefaultBlurOverlayColor(this)
        val targetRootView = (binding.personModalContentHost as? ViewGroup)
            ?: (binding.personInfoRoot as? ViewGroup)
            ?: (window.decorView.findViewById<ViewGroup>(android.R.id.content))
            ?: (window.decorView as ViewGroup)
        val clearDrawable = if (isFloatingModal) {
            ColorDrawable(ContextCompat.getColor(this, R.color.prime_base))
        } else {
            window.decorView.background
        }

        binding.layoutPersonSelectionBar.setupBlur(
            rootView = targetRootView,
            blurRadius = 20f,
            tintColor = overlayColor,
            frameClearDrawable = clearDrawable
        )
        setBlurAutoUpdateSafe(binding.layoutPersonSelectionBar, false)

        binding.tsSelectionCount.setFactory {
            TextView(this).apply {
                setTextColor(ContextCompat.getColor(this@PersonInformationActivity, R.color.prime_text_primary))
                textSize = 17f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                fontFeatureSettings = "tnum"
                gravity = Gravity.CENTER_VERTICAL
            }
        }
        binding.tsSelectionCount.inAnimation = AnimationUtils.loadAnimation(this, R.anim.slide_in_bottom)
        binding.tsSelectionCount.outAnimation = AnimationUtils.loadAnimation(this, R.anim.slide_out_top)

        binding.btnSectionSelect.addBounceTouchEffect()
        binding.btnSelectionCancel.addBounceTouchEffect()
        binding.btnSelectionSelectAll.addBounceTouchEffect()
        binding.btnSelectionPlay.addBounceTouchEffect()
        binding.btnSelectionSave.addBounceTouchEffect()
        binding.btnSelectionForward.addBounceTouchEffect()
        binding.btnSelectionShare.addBounceTouchEffect()
        binding.btnSelectionDelete.addBounceTouchEffect()

        TooltipCompat.setTooltipText(binding.btnSectionSelect, "Меню раздела")
        TooltipCompat.setTooltipText(binding.btnSelectionCancel, "Отменить выбор")
        TooltipCompat.setTooltipText(binding.btnSelectionSelectAll, "Выбрать всё")
        TooltipCompat.setTooltipText(binding.btnSelectionForward, "Переслать")
        TooltipCompat.setTooltipText(binding.btnSelectionShare, "Поделиться")
        TooltipCompat.setTooltipText(binding.btnSelectionDelete, "Удалить")

        binding.btnSectionSelect.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            showSectionMenuPopup(it)
        }

        attachMediaGridPinchZoom(binding.rvSharedMedia)
        attachMediaGridPinchZoom(binding.rvSharedGifs)

        binding.btnSelectionCancel.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            clearCurrentSelection()
        }

        binding.btnSelectionSelectAll.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            toggleSelectAllInCurrentTab()
        }

        binding.btnSelectionPlay.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            playSelectedMusicTracks()
        }

        binding.btnSelectionSave.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            saveSelectedItemsForCurrentTab()
        }

        binding.btnSelectionForward.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            forwardSelectedItems()
        }

        binding.btnSelectionShare.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            shareSelectedItems()
        }

        binding.btnSelectionDelete.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            confirmDeleteSelectedItems()
        }
    }

    private fun setupHeaderUi() {
        if (isNotes) {
            binding.headerStaticBlock.visibility = View.GONE
            binding.scrollCategoryTabs.visibility = View.GONE
            binding.blurStickyToolbar.visibility = View.VISIBLE
            isToolbarVisible = true
            resetStickyToolbarTransform()
            binding.tvStickyName.text = "Заметки"
            binding.tvStickyStatus.text = "Собранные медиафайлы"
            return
        }
        var displayContactName = AvatarManager.getContactDisplayName(this, targetUsername, deviceAddress, targetUsername)
        if (displayContactName.isBlank() || displayContactName == "Пользователь" || displayContactName == "Собеседник") {
            val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
            val nameFromAddr = if (!deviceAddress.isNullOrEmpty()) sp.getString("contact_name_$deviceAddress", null) else null
            val nameFromUser = if (!targetUsername.isNullOrEmpty()) sp.getString("contact_name_$targetUsername", null) else null
            if (!nameFromAddr.isNullOrBlank()) displayContactName = nameFromAddr
            else if (!nameFromUser.isNullOrBlank()) displayContactName = nameFromUser
        }
        val cleanName = displayContactName.replace("💻", "").trim()
        val isDesktop = AvatarManager.isDesktopContact(this, targetUsername, deviceAddress)
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val formattedName = AvatarManager.formatNameWithDesktopIcon(this, cleanName, isDesktop, accentColor)
        binding.tvUserNameWP.text = formattedName
        binding.tvUserNameStatic.text = formattedName

        updateProfileInfoFields()
        setupAvatarCardSwipe()
        updateHeaderPhoto()
        updateHeaderCover()
        updateStickyHeaderData()
        headerMotionController?.syncCapsuleText()
    }

    private fun refreshHeaderAvatarOnly() {
        if (isNotes || !::binding.isInitialized || isFinishing || isDestroyed) return
        setupAvatarCardSwipe()
        updateHeaderPhoto()
        headerMotionController?.syncCapsuleText()
    }

    private fun updateProfileInfoFields() {
        if (isNotes) {
            binding.layoutProfileInfoBlocks.visibility = View.GONE
            binding.cardPersonBio.visibility = View.GONE
            binding.cardPersonUsername.visibility = View.GONE
            lastBioText = null
            lastUsernameText = null
            return
        }

        val customStatus = AccountManager.getPeerStatusIfSupported(this, targetUsername, deviceAddress).trim()
        val peerUsername = AccountManager.getPeerUsername(this, targetUsername, deviceAddress).trim()

        if (customStatus == lastBioText && peerUsername == lastUsernameText) {
            return
        }
        lastBioText = customStatus
        lastUsernameText = peerUsername

        if (customStatus.isNotEmpty()) {
            binding.tvPersonBioValue.text = customStatus
            binding.cardPersonBio.visibility = View.VISIBLE
        } else {
            binding.cardPersonBio.visibility = View.GONE
        }

        if (peerUsername.isNotEmpty()) {
            val formattedUsername = "@$peerUsername"
            binding.tvPersonUsernameValue.text = formattedUsername
            binding.cardPersonUsername.visibility = View.VISIBLE
            binding.cardPersonUsername.setOnClickListener { view ->
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("username", formattedUsername))
                PrimeNotification.show(this, getString(R.string.person_info_username_copied, peerUsername))
            }
        } else {
            binding.cardPersonUsername.setOnClickListener(null)
            binding.cardPersonUsername.visibility = View.GONE
        }

        val visibleCards = listOfNotNull(
            binding.cardPersonBio.takeIf { it.visibility == View.VISIBLE },
            binding.cardPersonUsername.takeIf { it.visibility == View.VISIBLE }
        )

        if (visibleCards.isEmpty()) {
            binding.layoutProfileInfoBlocks.visibility = View.GONE
        } else {
            binding.layoutProfileInfoBlocks.visibility = View.VISIBLE
            val gapPx = (4 * resources.displayMetrics.density).toInt()
            visibleCards.forEachIndexed { index, card ->
                SettingsSupport.applySegmentedGroupShape(card, index, visibleCards.size)
                (card.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                    val targetBottom = if (index < visibleCards.lastIndex) gapPx else 0
                    if (lp.bottomMargin != targetBottom) {
                        lp.bottomMargin = targetBottom
                        card.layoutParams = lp
                    }
                }
            }
        }
    }

    private fun updateHeaderCover() {
        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val currentUser = sp.getString("current_user", "") ?: ""
        val coverUriStr = if (isNotes) {
            sp.getString("${currentUser}_cover", null)?.takeIf { it.isNotBlank() }
                ?: sp.getString("my_profile_cover", null)?.takeIf { it.isNotBlank() }
        } else {
            val fromUser = if (targetUsername.isNotEmpty()) sp.getString("contact_cover_$targetUsername", null) else null
            val fromAddr = if (!deviceAddress.isNullOrEmpty()) sp.getString("contact_cover_$deviceAddress", null) else null
            val safeUser = AvatarManager.getContactPreferenceSafely(this, targetUsername, "contact_cover")
            val safeAddr = AvatarManager.getContactPreferenceSafely(this, deviceAddress, "contact_cover")
            listOf(fromUser, fromAddr, safeUser, safeAddr).firstOrNull { !it.isNullOrBlank() }
        }

        binding.ivProfileCover?.let { iv ->
            if (!coverUriStr.isNullOrBlank()) {
                val (model, file) = parseAvatarModelAndFile(coverUriStr)
                if (model != null && (file == null || file.exists())) {
                    val coverKey = if (file != null && file.exists()) {
                        "${file.absolutePath}_${file.lastModified()}"
                    } else {
                        coverUriStr
                    }
                    if (lastHeaderCoverKey == coverKey && iv.visibility == View.VISIBLE && iv.drawable != null) {
                        return
                    }
                    lastHeaderCoverKey = coverKey
                    iv.visibility = View.VISIBLE
                    Glide.with(this)
                        .load(model)
                        .signature(ObjectKey(coverKey))
                        .placeholder(iv.drawable)
                        .centerCrop()
                        .dontAnimate()
                        .into(iv)
                    return
                }
            }
            lastHeaderCoverKey = null
            iv.visibility = View.GONE
        }
    }

    private var avatarCollageAdapter: AvatarCollageAdapter? = null
    private var isAvatarPagerInitialized = false
    private var isUpdatingAvatarPager = false

    private fun bindPersonAvatarFrame() {
        if (!::binding.isInitialized) return
        val frameKey = if (isNotes) {
            AvatarFrameHelper.getSavedFrameKey(this)
        } else {
            AccountManager.getPeerAvatarFrame(this, targetUsername, deviceAddress)
        }
        binding.avatarFramePerson.rotation = 0f
        binding.ivPhotoCard.rotation = 0f
        binding.vpPhotoCard.rotation = 0f
        binding.avatarFramePerson.setPassthrough(false)
        AvatarFrameHelper.bindFrameLayout(binding.avatarFramePerson, this, frameKey = frameKey)
        AvatarFrameHelper.syncFrameRotation(binding.avatarFramePerson, this, frameKey = frameKey)
    }

    private fun updateHeaderPhoto() {
        bindPersonAvatarFrame()
        val history = getCombinedContactAvatarHistory()
        val fallbackName = targetUsername.ifEmpty { "Prime" }
        val avatarSizePx = (240 * resources.displayMetrics.density).toInt()
        val hasPhoto = history.isNotEmpty()
        val historySig = history.joinToString("|")
        val modeChanged = lastHasAvatarPhoto != hasPhoto
        val isLiveModeSwitch = lastHasAvatarPhoto != null && modeChanged

        if (!hasPhoto) {
            binding.vpPhotoCard.visibility = View.GONE
            binding.ivPhotoCard.visibility = View.VISIBLE
            val letterKey = "LETTER|$targetUsername"
            if (lastHeaderPhotoKey != letterKey || binding.ivPhotoCard.drawable == null) {
                lastHeaderPhotoKey = letterKey
                AvatarFrameHelper.loadFullBleedAvatar(this, null, binding.ivPhotoCard, fallbackName, avatarSizePx)
            }
            animateAvatarCounterBadge(binding.tvAvatarCounter, 0, 0)
            currentAvatarIndex = 0
            avatarUriStr = null
            lastAvatarHistorySignature = historySig
            if (modeChanged) {
                applyAvatarHeaderClusterMode(hasPhoto = false, animateCrossfade = isLiveModeSwitch)
            }
            return
        }

        if (currentAvatarIndex !in history.indices) {
            currentAvatarIndex = 0
        }

        val uriStr = history[currentAvatarIndex]
        avatarUriStr = uriStr

        binding.ivPhotoCard.visibility = View.GONE
        binding.vpPhotoCard.visibility = View.VISIBLE

        if (!isAvatarPagerInitialized) {
            setupAvatarCardSwipe()
        }
        val adapter = avatarCollageAdapter
        if (adapter != null && (historySig != lastAvatarHistorySignature || adapter.currentItems().isEmpty())) {
            lastAvatarHistorySignature = historySig
            isUpdatingAvatarPager = true
            try {
                adapter.updateItems(history, fallbackName, avatarSizePx)
                if (binding.vpPhotoCard.currentItem != currentAvatarIndex) {
                    binding.vpPhotoCard.setCurrentItem(currentAvatarIndex, false)
                }
            } finally {
                isUpdatingAvatarPager = false
            }
        }

        animateAvatarCounterBadge(binding.tvAvatarCounter, currentAvatarIndex, history.size)
        if (modeChanged) {
            applyAvatarHeaderClusterMode(hasPhoto = true, animateCrossfade = isLiveModeSwitch)
        }
    }

    private fun applyAvatarHeaderClusterMode(hasPhoto: Boolean, animateCrossfade: Boolean) {
        val prev = lastHasAvatarPhoto
        lastHasAvatarPhoto = hasPhoto
        if (prev == hasPhoto) return

        binding.layoutWithPhoto.animate().cancel()
        binding.layoutNoPhoto.animate().cancel()

        val incoming: View
        val outgoing: View
        if (hasPhoto) {
            incoming = binding.layoutWithPhoto
            outgoing = binding.layoutNoPhoto
            binding.headerStaticBlock.minimumHeight = (296 * resources.displayMetrics.density).toInt()
        } else {
            incoming = binding.layoutNoPhoto
            outgoing = binding.layoutWithPhoto
            binding.headerStaticBlock.minimumHeight = 0
        }

        outgoing.visibility = View.GONE
        outgoing.alpha = 1f
        incoming.visibility = View.VISIBLE
        incoming.alpha = 1f

        // Sync controller immediately so live peer avatar changes don't stall or flash.
        headerMotionController?.onModeChanged()

        val nearTop = binding.nestedScrollView.scrollY < (48 * resources.displayMetrics.density).toInt()
        if (animateCrossfade && nearTop && !PrimeTransitions.areAnimationsDisabled(this)) {
            incoming.alpha = 0f
            incoming.animate()
                .alpha(1f)
                .setDuration(140L)
                .setInterpolator(FastOutSlowInInterpolator())
                .start()
        }
    }

    private fun setupAvatarCardSwipe() {
        if (isAvatarPagerInitialized && binding.vpPhotoCard.adapter === avatarCollageAdapter) return
        isAvatarPagerInitialized = true

        val adapter = AvatarCollageAdapter(
            onItemClick = { _, _ ->
                if (!isTwoPaneActive && headerMotionController?.isAtDefaultState() == false) return@AvatarCollageAdapter
                openAvatarInMediaPlayer()
            }
        )
        avatarCollageAdapter = adapter
        binding.vpPhotoCard.adapter = adapter
        binding.vpPhotoCard.offscreenPageLimit = 1
        AvatarCollageAdapter.attachHorizontalPagingProtection(binding.vpPhotoCard)

        binding.vpPhotoCard.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                if (isUpdatingAvatarPager) return
                val items = adapter.currentItems()
                if (position !in items.indices) return
                currentAvatarIndex = position
                avatarUriStr = items[position]
                animateAvatarCounterBadge(binding.tvAvatarCounter, position, items.size)
            }
        })
    }

    private fun openAvatarInMediaPlayer() {
        val contactHistory = getCombinedContactAvatarHistory()

        if (contactHistory.isNotEmpty()) {
            val sharedPrefs = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
            val targetKey = if (!deviceAddress.isNullOrEmpty()) deviceAddress!! else targetUsername
            val contactName = if (targetKey.isNotEmpty()) {
                sharedPrefs.getString("contact_name_$targetKey", null) ?: targetUsername
            } else targetUsername

            val displayContactName = if (BluetoothAdapter.checkBluetoothAddress(contactName)) "Собеседник" else contactName

            val mediaList = contactHistory.mapIndexed { idx, uriStr ->
                ChatMessage(
                    "Аватар профиля",
                    if (idx == 0) "Активный аватар" else "Аватар профиля",
                    displayContactName,
                    false,
                    null,
                    0L,
                    uriStr,
                    "contact_avatar_preview_$idx"
                )
            }

            val startIdx = currentAvatarIndex.coerceIn(0, mediaList.size - 1)
            MediaPlayerActivity.setSharedMediaList(mediaList, startIdx)
            val intent = Intent(this, MediaPlayerActivity::class.java)
            startActivity(intent)
            PrimeTransitions.applyOpenTransition(this)
        } else {
            PrimeNotification.show(this, "Фотография не установлена")
        }
    }

    private fun updateLiveStatus() {
        updateProfileInfoFields()
        if (isNotes) {
            binding.headerStaticBlock.visibility = View.GONE
            binding.scrollCategoryTabs.visibility = View.GONE
            binding.blurStickyToolbar.visibility = View.VISIBLE
            isToolbarVisible = true
            resetStickyToolbarTransform()
            binding.tvStickyName.text = "Заметки"
            binding.tvStickyStatus.text = "Собранные медиафайлы"
            return
        }
        val isConnected = (!deviceAddress.isNullOrEmpty() && BluetoothConnectionManager.getInstance().isConnected(deviceAddress))
            || (!targetUsername.isNullOrEmpty() && BluetoothConnectionManager.getInstance().isConnected(targetUsername))

        val sharedPrefs = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val state1 = sharedPrefs.getString("activity_state_$targetUsername", "IDLE") ?: "IDLE"
        val state2 = if (!deviceAddress.isNullOrEmpty()) sharedPrefs.getString("activity_state_$deviceAddress", "IDLE") ?: "IDLE" else "IDLE"
        val typing1 = sharedPrefs.getLong("typing_until_$targetUsername", 0L)
        val typing2 = if (!deviceAddress.isNullOrEmpty()) sharedPrefs.getLong("typing_until_$deviceAddress", 0L) else 0L
        val now = System.currentTimeMillis()

        val activeState = if (!"IDLE".equals(state1, ignoreCase = true)) state1 else state2
        val isTyping = typing1 > now || typing2 > now || "TYPING".equals(state1, ignoreCase = true) || "TYPING".equals(state2, ignoreCase = true)

        val statusText = when {
            !isConnected -> {
                val lastSeen1 = sharedPrefs.getLong("last_seen_$targetUsername", 0L)
                val lastSeen2 = if (!deviceAddress.isNullOrEmpty()) sharedPrefs.getLong("last_seen_$deviceAddress", 0L) else 0L
                val lastSeen = maxOf(lastSeen1, lastSeen2)
                if (lastSeen > 0) {
                    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
                    "был(а) в " + sdf.format(Date(lastSeen))
                } else {
                    "не в сети"
                }
            }
            isTyping -> "печатает..."
            "RECORDING_VOICE".equals(activeState, ignoreCase = true) || "RECORDING_AUDIO".equals(activeState, ignoreCase = true) -> "записывает голосовое..."
            "RECORDING_VIDEO_NOTE".equals(activeState, ignoreCase = true) -> "записывает видеокружок..."
            "SENDING_VIDEO_NOTE".equals(activeState, ignoreCase = true) -> "отправка видеокружка..."
            "SELECTING_MEDIA".equals(activeState, ignoreCase = true) || "SELECTING_FILE".equals(activeState, ignoreCase = true) -> "выбирает файл или медиа..."
            "VIEWING_PHOTO".equals(activeState, ignoreCase = true) -> "смотрит фото"
            "VIEWING_VIDEO".equals(activeState, ignoreCase = true) -> "смотрит видео"
            "VIEWING_FILE".equals(activeState, ignoreCase = true) -> "смотрит файл"
            "SENDING_PHOTO".equals(activeState, ignoreCase = true) || "SENDING_VIDEO".equals(activeState, ignoreCase = true) || "SENDING_FILE".equals(activeState, ignoreCase = true) || "SENDING_MEDIA".equals(activeState, ignoreCase = true) -> "Отправка медиа..."
            "READING_MODE".equals(activeState, ignoreCase = true) -> "в режиме чтения"
            "LISTENING_MUSIC".equals(activeState, ignoreCase = true) || "LISTENING_AUDIO".equals(activeState, ignoreCase = true) || activeState.startsWith("LISTENING_TRACK", ignoreCase = true) -> "слушает аудио..."
            else -> "в сети"
        }

        if (lastDisplayedStatusText?.toString() != statusText || lastDisplayedStatusConnected != isConnected) {
            lastDisplayedStatusText = statusText
            lastDisplayedStatusConnected = isConnected
            val statusColor = if (isConnected) {
                ContextCompat.getColor(this, R.color.prime_success)
            } else {
                ContextCompat.getColor(this, R.color.prime_text_secondary)
            }
            binding.tvStatusWP.animateSlideDownText(statusText)
            binding.tvStatusWP.setTextColor(statusColor)
            binding.tvStatusStatic.text = statusText
            binding.tvStatusStatic.setTextColor(statusColor)
        }

        val isDesktop = AvatarManager.isDesktopContact(this, targetUsername, deviceAddress)
        val remoteVersion = maxOf(
            sharedPrefs.getInt("remote_version_$targetUsername", -1),
            if (!deviceAddress.isNullOrEmpty()) sharedPrefs.getInt("remote_version_$deviceAddress", -1) else -1
        )
        val myVer = ChatPersonActivity.getAppVersionCode(this)

        if (!isDesktop && remoteVersion > 0 && remoteVersion != myVer) {
            binding.ivVersionStatusBadge.visibility = View.VISIBLE
            if (remoteVersion < myVer) {
                binding.ivVersionStatusBadge.setImageResource(R.drawable.ic_prime_warning)
                binding.ivVersionStatusBadge.imageTintList = android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.prime_warning)
                )
            } else {
                binding.ivVersionStatusBadge.setImageResource(R.drawable.ic_prime_warning)
                binding.ivVersionStatusBadge.imageTintList = android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.prime_brand)
                )
            }
            binding.ivVersionStatusBadge.setOnClickListener { v ->
                v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                val msg = if (remoteVersion < myVer) {
                    "У собеседника устаревшая версия клиента. Попросите обновить приложение!"
                } else {
                    "Пользователь использует более новую версию клиента"
                }
                PrimeNotification.show(this, msg)
            }
        } else {
            binding.ivVersionStatusBadge.visibility = View.GONE
        }

        updateStickyHeaderData()
        headerMotionController?.syncCapsuleText()
    }

    private fun setupLeftColumnButtons() {
        binding.btnViewPhoto.addBounceTouchEffect()
        binding.btnReaderMode.addBounceTouchEffect()
        binding.btnDeleteChat.addBounceTouchEffect()

        // Apply deterministic M3E shapes and pop-in animation to action buttons
        val leftButtons = listOf(
            binding.btnBack,
            binding.btnViewPhoto,
            binding.btnReaderMode,
            binding.btnDeleteChat
        )
        val shapes = listOf(
            com.messenger.prime.shapes.M3EShapes.cookie6Sided,
            com.messenger.prime.shapes.M3EShapes.flower,
            com.messenger.prime.shapes.M3EShapes.verySunny,
            com.messenger.prime.shapes.M3EShapes.cookie7Sided,
            com.messenger.prime.shapes.M3EShapes.circle
        )
        val isNight = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val btnBgColor = if (isNight) ContextCompat.getColor(this, R.color.glass_white_20) else ContextCompat.getColor(this, R.color.prime_search_bg)
        val iconColor = if (isNight) Color.WHITE else ContextCompat.getColor(this, R.color.prime_text_primary)
        val disableAnimations = PrimeTransitions.areAnimationsDisabled(this) || leftButtonsInitialized
        leftButtonsInitialized = true

        for ((index, btn) in leftButtons.withIndex()) {
            btn.tag = "do_not_tint"
            btn.backgroundTintList = null
            btn.outlineProvider = null
            btn.clipToOutline = false
            btn.elevation = 0f
            btn.background = com.messenger.prime.shapes.M3EDrawable(
                shape = shapes[index % shapes.size],
                color = btnBgColor
            )
            if (btn == binding.btnDeleteChat) {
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
                    .setDuration(260)
                    .setStartDelay((index % 4) * 35L)
                    .setInterpolator(OvershootInterpolator(1.15f))
                    .start()
            } else {
                btn.scaleX = 1f
                btn.scaleY = 1f
                btn.alpha = 1f
            }
        }

        // 1. Назад
        binding.btnBack.setOnClickListener {
            handleHeaderBackClick()
        }
        binding.btnBackLayout.setOnClickListener {
            binding.btnBack.performClick()
        }
        binding.btnBackNP.setOnClickListener {
            handleHeaderBackClick()
        }
        binding.btnBackNPLayout.setOnClickListener {
            binding.btnBack.performClick()
        }

        // 2. Просмотр фото
        binding.btnViewPhoto.setOnClickListener {
            if (!isTwoPaneActive && headerMotionController?.isAtDefaultState() == false) return@setOnClickListener
            openAvatarInMediaPlayer()
        }
        binding.btnViewPhotoLayout.setOnClickListener {
            binding.btnViewPhoto.performClick()
        }

        val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val isReaderMode = sp.getBoolean("reader_mode_${deviceAddress ?: targetUsername}", false)
        if (isReaderMode) {
            binding.tvReaderModeLabel?.text = "Выкл. читателя"
            binding.tvReaderModeLabelNP.text = "Выкл. читателя"
            binding.btnReaderMode.setIconResource(R.drawable.ic_close)
            binding.btnReaderModeNP.setIconResource(R.drawable.ic_close)
        } else {
            binding.tvReaderModeLabel?.text = "Читатель"
            binding.tvReaderModeLabelNP.text = "Читатель"
            binding.btnReaderMode.setIconResource(R.drawable.ic_book)
            binding.btnReaderModeNP.setIconResource(R.drawable.ic_book)
        }

        // 3. Режим читателя
        binding.btnReaderMode.setOnClickListener {
            val targetAddr = deviceAddress ?: targetUsername
            val prefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val currentMode = prefs.getBoolean("reader_mode_$targetAddr", false)
            val newMode = !currentMode
            
            prefs.edit().putBoolean("reader_mode_$targetAddr", newMode).apply()
            
            if (newMode) {
                BluetoothConnectionManager.getInstance().disconnect(targetAddr)
                val disconnectIntent = Intent("com.messenger.prime.DISCONNECT_REQUESTED").setPackage(packageName)
                sendBroadcast(disconnectIntent)
                
                binding.tvReaderModeLabel?.text = "Выкл. читателя"
                binding.tvReaderModeLabelNP.text = "Выкл. читателя"
                binding.btnReaderMode.setIconResource(R.drawable.ic_close)
                binding.btnReaderModeNP.setIconResource(R.drawable.ic_close)
                PrimeNotification.show(this, "Включен режим читателя")
            } else {
                binding.tvReaderModeLabel?.text = "Читатель"
                binding.tvReaderModeLabelNP.text = "Читатель"
                binding.btnReaderMode.setIconResource(R.drawable.ic_book)
                binding.btnReaderModeNP.setIconResource(R.drawable.ic_book)
                PrimeNotification.show(this, "Режим читателя отключен")
            }
            updateLiveStatus()
        }
        binding.btnReaderModeLayout.setOnClickListener {
            binding.btnReaderMode.performClick()
        }
        binding.btnReaderModeNP.setOnClickListener {
            binding.btnReaderMode.performClick()
        }
        binding.btnReaderModeNPLayout.setOnClickListener {
            binding.btnReaderMode.performClick()
        }

        // 4. Удалить чат
        binding.btnDeleteChat.setOnClickListener {
            showBlurDeleteChatDialog()
        }
        binding.btnDeleteChatLayout.setOnClickListener {
            binding.btnDeleteChat.performClick()
        }
        binding.btnDeleteChatNP.setOnClickListener {
            binding.btnDeleteChat.performClick()
        }
        binding.btnDeleteChatNPLayout.setOnClickListener {
            binding.btnDeleteChat.performClick()
        }
        binding.btnBackNP.addBounceTouchEffect()
        binding.btnReaderModeNP.addBounceTouchEffect()
        binding.btnDeleteChatNP.addBounceTouchEffect()
    }

    private fun showBlurDeleteChatDialog() {
        val displayTitleName = if (BluetoothAdapter.checkBluetoothAddress(targetUsername)) "собеседником" else targetUsername
        PrimeBlurDialog.show(
            activity = this,
            title = "Удалить чат с $displayTitleName?",
            message = "Вы уверены, что хотите полностью удалить данный чат и очистить всю переписку?",
            positiveText = "Удалить",
            negativeText = "Отмена",
            isPositiveDanger = true,
            onPositive = {
                performCompleteChatDeletion()
            }
        )
    }

    private fun performCompleteChatDeletion() {
        val targetAddr = deviceAddress ?: targetUsername
        val resolvedMac = DeviceBindingManager.getSecureDeviceMac(applicationContext, targetUsername) ?: ""
        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val currentUser = sp.getString("current_user", "") ?: ""
        val myName = AvatarManager.getMyDisplayName(this)
        val deletionPayload = "DELETE_CHAT:login=$currentUser;name=$myName"
        val payloadBytes = deletionPayload.toByteArray(Charsets.UTF_8)

        Thread {
            var delivered = false
            try {
                delivered = BluetoothSocketHolder.sendPacketAndWait(targetAddr, targetUsername, 8.toByte(), payloadBytes, 1200L)
                if (!delivered && resolvedMac.isNotEmpty() && !resolvedMac.equals(targetAddr, ignoreCase = true)) {
                    delivered = BluetoothSocketHolder.sendPacketAndWait(resolvedMac, targetUsername, 8.toByte(), payloadBytes, 1200L)
                }
                if (!delivered && targetAddr.isNotEmpty()) {
                    delivered = BluetoothConnectionManager.getInstance().sendPacketAndWait(targetAddr, 8.toByte(), payloadBytes, 1200L)
                }
                if (!delivered && resolvedMac.isNotEmpty() && !resolvedMac.equals(targetAddr, ignoreCase = true)) {
                    delivered = BluetoothConnectionManager.getInstance().sendPacketAndWait(resolvedMac, 8.toByte(), payloadBytes, 1200L)
                }
                if (!delivered && targetUsername.isNotEmpty()) {
                    delivered = BluetoothConnectionManager.getInstance().sendPacketAndWait(targetUsername, 8.toByte(), payloadBytes, 1200L)
                }
                val isDesktop = targetAddr.equals("PrimeDesktop", ignoreCase = true) ||
                    AvatarManager.isDesktopContact(this, targetUsername, deviceAddress)
                if (isDesktop) {
                    PrimeCompanionServer.broadcastPacket(8.toByte(), payloadBytes)
                    delivered = true
                }
                if (delivered) {
                    try { Thread.sleep(300L) } catch (_: InterruptedException) {}
                } else {
                    if (targetAddr.isNotEmpty()) ChatHistoryManager.setPendingDeleteSync(applicationContext, targetAddr, true)
                    if (targetUsername.isNotEmpty()) ChatHistoryManager.setPendingDeleteSync(applicationContext, targetUsername, true)
                    if (resolvedMac.isNotEmpty()) ChatHistoryManager.setPendingDeleteSync(applicationContext, resolvedMac, true)
                }
            } catch (_: Exception) {
                if (targetAddr.isNotEmpty()) ChatHistoryManager.setPendingDeleteSync(applicationContext, targetAddr, true)
                if (targetUsername.isNotEmpty()) ChatHistoryManager.setPendingDeleteSync(applicationContext, targetUsername, true)
                if (resolvedMac.isNotEmpty()) ChatHistoryManager.setPendingDeleteSync(applicationContext, resolvedMac, true)
            }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    finalizeChatDeletion(resolvedMac)
                }
            }
        }.start()
    }

    @SuppressLint("MissingPermission")
    private fun finalizeChatDeletion(resolvedMac: String = "") {
        val targetAddr = deviceAddress ?: targetUsername
        val effectiveMac = resolvedMac.ifEmpty {
            DeviceBindingManager.getSecureDeviceMac(applicationContext, targetUsername) ?: ""
        }

        // Ensure MAC is on short cooldown and background reconnects are fully cancelled
        try {
            BluetoothConnectionManager.getInstance().blockMacAddress(targetAddr, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted")
            deviceAddress?.let {
                if (it.isNotEmpty()) BluetoothConnectionManager.getInstance().blockMacAddress(it, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted")
            }
            if (effectiveMac.isNotEmpty()) {
                BluetoothConnectionManager.getInstance().blockMacAddress(effectiveMac, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted")
            }
        } catch (_: Exception) {}

        // 1. Disconnect current socket FIRST & cancel background reconnects
        try {
            BluetoothConnectionManager.getInstance().disconnect(targetAddr)
            deviceAddress?.let {
                if (it.isNotEmpty()) {
                    BluetoothConnectionManager.getInstance().disconnect(it)
                    PrimeBluetoothService.cancelReconnect(this, it)
                }
            }
            if (effectiveMac.isNotEmpty()) {
                BluetoothConnectionManager.getInstance().disconnect(effectiveMac)
                PrimeBluetoothService.cancelReconnect(this, effectiveMac)
            }
            PrimeBluetoothService.cancelReconnect(this, targetAddr)
            PrimeBluetoothService.cancelReconnect(this, targetUsername)
        } catch (_: Exception) {}

        // 2. Unbond / remove bond from Bluetooth adapter
        DeviceBindingManager.unbindDeviceSecurely(this, targetUsername, deviceAddress)
        if (effectiveMac.isNotEmpty() && !effectiveMac.equals(deviceAddress, ignoreCase = true)) {
            DeviceBindingManager.unbindDeviceSecurely(this, targetUsername, effectiveMac)
        }

        // 3. Complete cleanup of history, avatars, files, and SharedPreferences keys
        AvatarManager.clearContactAvatar(this, targetUsername, targetUsername, deviceAddress)
        ChatHistoryManager.deleteHistoryCompletely(this, targetUsername, deviceAddress)
        if (effectiveMac.isNotEmpty() && !effectiveMac.equals(deviceAddress, ignoreCase = true)) {
            ChatHistoryManager.deleteHistoryCompletely(this, targetUsername, effectiveMac)
        }
        PrimeNotification.cancelNotificationForUser(this, targetUsername, deviceAddress)

        val chatDeletedIntent = Intent("com.messenger.prime.CHAT_DELETED").apply {
            `package` = packageName
            if (!deviceAddress.isNullOrEmpty()) putExtra("EXTRA_ADDRESS", deviceAddress)
            putExtra("EXTRA_NAME", targetUsername)
            putExtra("EXTRA_LOCAL_NAME", targetUsername)
            if (effectiveMac.isNotEmpty()) putExtra("EXTRA_RESOLVED_MAC", effectiveMac)
        }
        sendBroadcast(chatDeletedIntent)

        PrimeNotification.show(this, "Переписка и устройство полностью удалены")

        val mainIntent = Intent(this, ChatListActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(mainIntent)
        PrimeTransitions.applyOpenTransition(this)
        finish()
    }

    private fun playModalEnterAnimation() {
        val backdrop = binding.vPersonModalBackdrop ?: return
        val modal = binding.personModalWindow ?: return
        backdrop.alpha = 0f
        modal.alpha = 0f
        modal.scaleX = 0.94f
        modal.scaleY = 0.94f
        backdrop.animate()
            .alpha(1f)
            .setDuration(180L)
            .setInterpolator(FastOutSlowInInterpolator())
            .start()
        modal.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(220L)
            .setInterpolator(androidx.core.view.animation.PathInterpolatorCompat.create(0.05f, 0.7f, 0.1f, 1.0f))
            .start()
    }

    private fun dismissModalWindow() {
        if (isModalDismissing) return
        isModalDismissing = true
        val backdrop = binding.vPersonModalBackdrop
        val modal = binding.personModalWindow
        if (backdrop == null || modal == null || PrimeTransitions.areAnimationsDisabled(this)) {
            finish()
            return
        }
        backdrop.animate().cancel()
        modal.animate().cancel()
        backdrop.animate()
            .alpha(0f)
            .setDuration(160L)
            .setInterpolator(FastOutSlowInInterpolator())
            .start()
        modal.animate()
            .alpha(0f)
            .scaleX(0.94f)
            .scaleY(0.94f)
            .setDuration(160L)
            .setInterpolator(FastOutSlowInInterpolator())
            .withEndAction {
                if (!isFinishing && !isDestroyed) {
                    finish()
                }
            }
            .start()
    }

    override fun finish() {
        super.finish()
        PrimeTransitions.applyCloseTransition(this)
    }

    private fun formatDateSection(timestamp: Long): String {
        if (timestamp <= 0) return "Ранее"
        val now = Calendar.getInstance()
        val msgCal = Calendar.getInstance().apply { timeInMillis = timestamp }

        val sameDay = now.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)

        if (sameDay) return "Сегодня"

        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val sameYesterday = yesterday.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
                yesterday.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)

        if (sameYesterday) return "Вчера"

        val ruLocale = Locale.forLanguageTag("ru-RU")
        val sdf = if (now.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR)) {
            SimpleDateFormat("d MMMM", ruLocale)
        } else {
            SimpleDateFormat("d MMMM yyyy", ruLocale)
        }
        return sdf.format(Date(timestamp))
    }

    private fun loadSharedMediaAndFiles() {
        ioExecutor.execute {
            val lookupKey = if (!deviceAddress.isNullOrEmpty()) deviceAddress!! else targetUsername
            var resolvedKey = lookupKey
            var history = ChatHistoryManager.loadMessages(this, lookupKey)
            if (history.isEmpty() && targetUsername.isNotEmpty()) {
                history = ChatHistoryManager.loadMessages(this, targetUsername)
                if (history.isNotEmpty()) resolvedKey = targetUsername
            }
            if (history.isEmpty() && !deviceAddress.isNullOrEmpty()) {
                val storageKey = ChatHistoryManager.getStorageKey(this, deviceAddress!!)
                if (storageKey.isNotEmpty()) {
                    history = ChatHistoryManager.loadMessages(this, storageKey)
                    if (history.isNotEmpty()) resolvedKey = storageKey
                }
            }
            if (history.isEmpty() && targetUsername.isNotEmpty()) {
                val storageKey = ChatHistoryManager.getStorageKey(this, targetUsername)
                if (storageKey.isNotEmpty()) {
                    history = ChatHistoryManager.loadMessages(this, storageKey)
                    if (history.isNotEmpty()) resolvedKey = storageKey
                }
            }
            activeHistoryKey = resolvedKey

            val mediaGrouped = LinkedHashMap<String, MutableList<SharedAttachmentItem>>()
            val filesGrouped = LinkedHashMap<String, MutableList<SharedAttachmentItem>>()
            val gifsGrouped = LinkedHashMap<String, MutableList<SharedAttachmentItem>>()
            val musicGrouped = LinkedHashMap<String, MutableList<SharedAttachmentItem>>()

            var totalMediaCount = 0
            var totalFilesCount = 0
            var totalGifsCount = 0
            var totalMusicCount = 0

            for ((msgIdx, msg) in history.withIndex()) {
                if (msg.isVideoNote || (msg.text != null && msg.text.startsWith("VIDEO_NOTE:")) || (msg.imagePath != null && msg.imagePath.contains("video_notes"))) {
                    continue
                }

                if (msg.isSticker || msg.messageType == ChatMessage.MessageType.STICKER ||
                    (msg.text != null && msg.text.startsWith("STICKER:")) ||
                    (msg.imagePath != null && (
                        msg.imagePath.lowercase(Locale.US).contains("/stickers/") ||
                        msg.imagePath.lowercase(Locale.US).contains("sticker_") ||
                        msg.imagePath.lowercase(Locale.US).startsWith("sticker:") ||
                        msg.imagePath.lowercase(Locale.US).contains("prime_stickers")
                    )) ||
                    !msg.stickerPackId.isNullOrEmpty() ||
                    !msg.stickerPackName.isNullOrEmpty()) {
                    continue
                }

                val baseMsgId = msg.messageId ?: "${msg.timestamp}_$msgIdx"

                if (msg.isMultiMedia || (!msg.imagePath.isNullOrEmpty() && msg.imagePath.startsWith("MULTI:"))) {
                    val subItems = msg.getMediaItems()
                    for ((subIdx, it) in subItems.withIndex()) {
                        val subMsg = ChatMessage(msg.text, msg.time, msg.senderLogin, msg.isOutgoing, null, msg.timestamp, it.path, "${baseMsgId}_item_$subIdx")
                        subMsg.messageType = if (it.isVideo) ChatMessage.MessageType.VIDEO else ChatMessage.MessageType.IMAGE
                        subMsg.videoDuration = it.durationStr
                        val dateLabel = formatDateSection(subMsg.timestamp)
                        val item = SharedAttachmentItem(
                            uniqueId = "${baseMsgId}_multi_${subIdx}_${it.path}",
                            msg = subMsg,
                            isFromMulti = true,
                            subItemPath = it.path
                        )
                        mediaGrouped.getOrPut(dateLabel) { mutableListOf() }.add(item)
                        totalMediaCount++
                    }
                } else {
                    val pathOrName = (msg.imagePath ?: msg.fileName ?: "").lowercase(Locale.US)
                    val isVoice = msg.isVoiceMessage || msg.messageType == ChatMessage.MessageType.VOICE || pathOrName.contains("/voices/") || pathOrName.contains("voice_")
                    val isVid = !isVoice && (msg.isVideo || pathOrName.endsWith(".mp4") || pathOrName.endsWith(".mkv") || pathOrName.endsWith(".3gp") || pathOrName.endsWith(".webm") || pathOrName.endsWith(".mov") || pathOrName.endsWith(".avi"))
                    val isImg = !isVoice && (msg.messageType == ChatMessage.MessageType.IMAGE || (!msg.imagePath.isNullOrEmpty() && !msg.isFile) || msg.imageBitmap != null)
                    val isGif = !isVoice && pathOrName.endsWith(".gif")
                    val isMusic = !isVoice && (msg.isMusic || msg.messageType == ChatMessage.MessageType.MUSIC || pathOrName.endsWith(".mp3") || pathOrName.endsWith(".m4a") || pathOrName.endsWith(".aac") || pathOrName.endsWith(".wav") || pathOrName.endsWith(".ogg") || pathOrName.endsWith(".flac"))

                    if (isGif) {
                        msg.messageType = ChatMessage.MessageType.IMAGE
                        val dateLabel = formatDateSection(msg.timestamp)
                        val item = SharedAttachmentItem("${baseMsgId}_gif_$msgIdx", msg)
                        gifsGrouped.getOrPut(dateLabel) { mutableListOf() }.add(item)
                        totalGifsCount++
                    } else if (isMusic) {
                        msg.messageType = ChatMessage.MessageType.MUSIC
                        val dateLabel = formatDateSection(msg.timestamp)
                        val item = SharedAttachmentItem("${baseMsgId}_music_$msgIdx", msg)
                        musicGrouped.getOrPut(dateLabel) { mutableListOf() }.add(item)
                        totalMusicCount++
                    } else if (isVid) {
                        msg.messageType = ChatMessage.MessageType.VIDEO
                        val dateLabel = formatDateSection(msg.timestamp)
                        val item = SharedAttachmentItem("${baseMsgId}_vid_$msgIdx", msg)
                        mediaGrouped.getOrPut(dateLabel) { mutableListOf() }.add(item)
                        totalMediaCount++
                    } else if (msg.isFile || msg.messageType == ChatMessage.MessageType.FILE || (!msg.fileName.isNullOrEmpty() && !isImg)) {
                        val dateLabel = formatDateSection(msg.timestamp)
                        val item = SharedAttachmentItem("${baseMsgId}_file_$msgIdx", msg)
                        filesGrouped.getOrPut(dateLabel) { mutableListOf() }.add(item)
                        totalFilesCount++
                    } else if (isImg || !msg.imagePath.isNullOrEmpty()) {
                        val dateLabel = formatDateSection(msg.timestamp)
                        val item = SharedAttachmentItem("${baseMsgId}_img_$msgIdx", msg)
                        mediaGrouped.getOrPut(dateLabel) { mutableListOf() }.add(item)
                        totalMediaCount++
                    }
                }
            }

            val mediaAdapterItems = mutableListOf<MediaListItem>()
            val mediaClickList = mutableListOf<ChatMessage>()
            for ((dateTitle, list) in mediaGrouped) {
                mediaAdapterItems.add(MediaListItem.Header(dateTitle))
                for (m in list) {
                    mediaAdapterItems.add(MediaListItem.Item(m))
                    mediaClickList.add(m.msg)
                }
            }

            val fileAdapterItems = mutableListOf<FileListItem>()
            for ((dateTitle, list) in filesGrouped) {
                fileAdapterItems.add(FileListItem.Header(dateTitle))
                for (f in list) {
                    fileAdapterItems.add(FileListItem.Item(f))
                }
            }

            val gifAdapterItems = mutableListOf<MediaListItem>()
            val gifClickList = mutableListOf<ChatMessage>()
            for ((dateTitle, list) in gifsGrouped) {
                gifAdapterItems.add(MediaListItem.Header(dateTitle))
                for (m in list) {
                    gifAdapterItems.add(MediaListItem.Item(m))
                    gifClickList.add(m.msg)
                }
            }

            val musicAdapterItems = mutableListOf<FileListItem>()
            for ((dateTitle, list) in musicGrouped) {
                musicAdapterItems.add(FileListItem.Header(dateTitle))
                for (m in list) {
                    musicAdapterItems.add(FileListItem.Item(m))
                }
            }

            val finalMediaCount = totalMediaCount
            val finalFilesCount = totalFilesCount
            val finalGifsCount = totalGifsCount
            val finalMusicCount = totalMusicCount

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread

                tabMediaCount = finalMediaCount
                tabFilesCount = finalFilesCount
                tabGifsCount = finalGifsCount
                tabMusicCount = finalMusicCount

                binding.tvTabPhotoCount.text = finalMediaCount.toString()
                binding.tvTabFilesCount.text = finalFilesCount.toString()
                binding.tvTabGifsCount.text = finalGifsCount.toString()
                binding.tvTabMusicCount.text = finalMusicCount.toString()

                binding.tvTabPhotoCountSticky.text = finalMediaCount.toString()
                binding.tvTabFilesCountSticky.text = finalFilesCount.toString()
                binding.tvTabGifsCountSticky.text = finalGifsCount.toString()
                binding.tvTabMusicCountSticky.text = finalMusicCount.toString()

                val totalAllMedia = finalMediaCount + finalFilesCount + finalGifsCount + finalMusicCount
                hasAnySharedMedia = totalAllMedia > 0

                if (!hasAnySharedMedia && isToolbarVisible) {
                    isToolbarVisible = false
                    binding.blurStickyToolbar.visibility = View.GONE
                    binding.blurStickyToolbar.alpha = 0f
                }

                val spanCount = computeMediaSpanCount()
                currentMediaSpanCount = spanCount

                if (finalMediaCount == 0) {
                    mediaAdapter = null
                    binding.rvSharedMedia.adapter = null
                    binding.rvSharedMedia.visibility = View.GONE
                } else {
                    val adapter = PersonMediaAdapter(
                        items = mediaAdapterItems,
                        onItemClick = { clickedItem ->
                            ChatAdapter.showFullScreenMedia(this, null, clickedItem.msg, mediaClickList)
                        },
                        onSelectionChanged = { isSelMode, count ->
                            if (currentTabIndex == 0) onActiveTabSelectionChanged(isSelMode, count)
                        }
                    )
                    mediaAdapter = adapter
                    val gridManager = GridLayoutManager(this, spanCount)
                    gridManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                        override fun getSpanSize(position: Int): Int {
                            return if (adapter.getItemViewType(position) == PersonMediaAdapter.TYPE_HEADER) gridManager.spanCount else 1
                        }
                    }
                    binding.rvSharedMedia.itemAnimator = null
                    binding.rvSharedMedia.setItemViewCacheSize(24)
                    binding.rvSharedMedia.layoutManager = gridManager
                    binding.rvSharedMedia.adapter = adapter
                }

                if (finalFilesCount == 0) {
                    filesAdapter = null
                    binding.rvSharedFiles.adapter = null
                    binding.rvSharedFiles.visibility = View.GONE
                } else {
                    val adapter = PersonFilesAdapter(
                        items = fileAdapterItems,
                        onItemClick = { clickedFile ->
                            val filePath = clickedFile.msg.imagePath ?: clickedFile.msg.fileName ?: ""
                            ChatAdapter.openFile(this, filePath)
                        },
                        onSelectionChanged = { isSelMode, count ->
                            if (currentTabIndex == 1) onActiveTabSelectionChanged(isSelMode, count)
                        }
                    )
                    filesAdapter = adapter
                    binding.rvSharedFiles.itemAnimator = null
                    binding.rvSharedFiles.setItemViewCacheSize(24)
                    binding.rvSharedFiles.layoutManager = LinearLayoutManager(this)
                    binding.rvSharedFiles.adapter = adapter
                }

                if (finalGifsCount == 0) {
                    gifsAdapter = null
                    binding.rvSharedGifs.adapter = null
                    binding.rvSharedGifs.visibility = View.GONE
                } else {
                    val adapter = PersonMediaAdapter(
                        items = gifAdapterItems,
                        onItemClick = { clickedItem ->
                            ChatAdapter.showFullScreenMedia(this, null, clickedItem.msg, gifClickList)
                        },
                        onSelectionChanged = { isSelMode, count ->
                            if (currentTabIndex == 2) onActiveTabSelectionChanged(isSelMode, count)
                        }
                    )
                    gifsAdapter = adapter
                    val gridManager = GridLayoutManager(this, spanCount)
                    gridManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                        override fun getSpanSize(position: Int): Int {
                            return if (adapter.getItemViewType(position) == PersonMediaAdapter.TYPE_HEADER) gridManager.spanCount else 1
                        }
                    }
                    binding.rvSharedGifs.itemAnimator = null
                    binding.rvSharedGifs.setItemViewCacheSize(24)
                    binding.rvSharedGifs.layoutManager = gridManager
                    binding.rvSharedGifs.adapter = adapter
                }

                if (finalMusicCount == 0) {
                    musicAdapter = null
                    binding.rvSharedMusic.adapter = null
                    binding.rvSharedMusic.visibility = View.GONE
                } else {
                    val allTracks = musicGrouped.values.flatten().map {
                        TrackItem(
                            id = it.msg.messageId ?: "",
                            title = it.msg.trackTitle ?: "Аудиозапись",
                            artist = it.msg.artistName ?: "Неизвестен",
                            path = it.msg.imagePath ?: "",
                            durationMs = 0L,
                            durationStr = it.msg.audioDuration ?: "00:00",
                            coverPath = null,
                            isSaved = false,
                            fileSize = it.msg.fileSize
                        )
                    }
                    val adapter = PersonMusicAdapter(
                        items = musicAdapterItems,
                        onItemClick = { clickedItem ->
                            val clickedMusicMsg = clickedItem.msg
                            val track = TrackItem(
                                id = clickedMusicMsg.messageId ?: "",
                                title = clickedMusicMsg.trackTitle ?: "Аудиозапись",
                                artist = clickedMusicMsg.artistName ?: "Неизвестен",
                                path = clickedMusicMsg.imagePath ?: "",
                                durationMs = 0L,
                                durationStr = clickedMusicMsg.audioDuration ?: "00:00",
                                coverPath = null,
                                isSaved = false,
                                fileSize = clickedMusicMsg.fileSize
                            )
                            val sourceChat = ActiveMediaSource(
                                chatName = if (isNotes) "Заметки" else targetUsername,
                                deviceAddress = if (isNotes) "notes_chat_item" else (deviceAddress ?: ""),
                                isNotes = isNotes,
                                messageId = clickedMusicMsg.messageId
                            )
                            PrimeMusicManager.playTrack(this, track, allTracks, sourceChat)
                        },
                        onSelectionChanged = { isSelMode, count ->
                            if (currentTabIndex == 3) onActiveTabSelectionChanged(isSelMode, count)
                        }
                    )
                    musicAdapter = adapter
                    binding.rvSharedMusic.itemAnimator = null
                    binding.rvSharedMusic.setItemViewCacheSize(24)
                    binding.rvSharedMusic.layoutManager = LinearLayoutManager(this)
                    binding.rvSharedMusic.adapter = adapter
                }

                clearCurrentSelection()
                selectTab(currentTabIndex)
            }
        }
    }

    // =========================================================================
    //                  MULTI-SELECTION & CONTEXTUAL ACTIONS
    // =========================================================================

    private fun isCurrentTabInSelectionMode(): Boolean {
        return when (currentTabIndex) {
            0 -> mediaAdapter?.isSelectionMode == true
            1 -> filesAdapter?.isSelectionMode == true
            2 -> gifsAdapter?.isSelectionMode == true
            3 -> musicAdapter?.isSelectionMode == true
            else -> false
        }
    }

    private fun getSelectedItemsForCurrentTab(): List<SharedAttachmentItem> {
        return when (currentTabIndex) {
            0 -> mediaAdapter?.getSelectedItems().orEmpty()
            1 -> filesAdapter?.getSelectedItems().orEmpty()
            2 -> gifsAdapter?.getSelectedItems().orEmpty()
            3 -> musicAdapter?.getSelectedItems().orEmpty()
            else -> emptyList()
        }
    }

    private fun getAllItemsCountForCurrentTab(): Int {
        return when (currentTabIndex) {
            0 -> mediaAdapter?.getSelectableCount() ?: 0
            1 -> filesAdapter?.getSelectableCount() ?: 0
            2 -> gifsAdapter?.getSelectableCount() ?: 0
            3 -> musicAdapter?.getSelectableCount() ?: 0
            else -> 0
        }
    }

    private fun toggleTabSelectionModeFromHeader() {
        val inMode = isCurrentTabInSelectionMode()
        if (inMode) {
            clearCurrentSelection()
            return
        }
        when (currentTabIndex) {
            0 -> mediaAdapter?.enterSelectionModeEmpty()
            1 -> filesAdapter?.enterSelectionModeEmpty()
            2 -> gifsAdapter?.enterSelectionModeEmpty()
            3 -> musicAdapter?.enterSelectionModeEmpty()
        }
    }

    private fun toggleSelectAllInCurrentTab() {
        when (currentTabIndex) {
            0 -> mediaAdapter?.toggleSelectAll()
            1 -> filesAdapter?.toggleSelectAll()
            2 -> gifsAdapter?.toggleSelectAll()
            3 -> musicAdapter?.toggleSelectAll()
        }
    }

    private fun clearCurrentSelection() {
        mediaAdapter?.clearSelection()
        filesAdapter?.clearSelection()
        gifsAdapter?.clearSelection()
        musicAdapter?.clearSelection()
        updateSelectionBarUi(false, 0)
    }

    private fun onActiveTabSelectionChanged(isSelMode: Boolean, selectedCount: Int) {
        updateSelectionBarUi(isSelMode, selectedCount)
    }

    private fun updateSelectionBarUi(isSelMode: Boolean, selectedCount: Int) {
        if (!::binding.isInitialized) return
        selectionBackCallback.isEnabled = isSelMode

        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val density = resources.displayMetrics.density

        binding.btnSectionSelect.imageTintList = ColorStateList.valueOf(
            if (isSelMode) accentColor else ContextCompat.getColor(this, R.color.prime_text_secondary)
        )

        if (!isSelMode) {
            if (isSelectionBarVisible) {
                isSelectionBarVisible = false
                setBlurAutoUpdateSafe(binding.layoutPersonSelectionBar, false)
                binding.layoutPersonSelectionBar.animate().cancel()
                binding.layoutPersonSelectionBar.animate()
                    .translationY(110f * density)
                    .alpha(0f)
                    .scaleX(0.95f)
                    .scaleY(0.95f)
                    .setDuration(180)
                    .setInterpolator(FastOutSlowInInterpolator())
                    .withEndAction {
                        if (!isSelectionBarVisible) {
                            binding.layoutPersonSelectionBar.visibility = View.GONE
                            binding.layoutPersonSelectionBar.translationY = 0f
                            binding.layoutPersonSelectionBar.scaleX = 1f
                            binding.layoutPersonSelectionBar.scaleY = 1f
                        }
                    }
                    .start()
                updateScrollContainersPadding()
            }
            return
        }

        // Configure contextual actions specifically for current content tab
        when (currentTabIndex) {
            0 -> {
                binding.tvSelectionTypeSubtitle.text = "Фото и видео"
                binding.btnSelectionPlay.visibility = View.GONE
                binding.btnSelectionSave.visibility = View.VISIBLE
                binding.btnSelectionSave.setImageResource(R.drawable.ic_download)
                binding.btnSelectionSave.contentDescription = "Сохранить в галерею"
                TooltipCompat.setTooltipText(binding.btnSelectionSave, "Сохранить в галерею")
            }
            1 -> {
                binding.tvSelectionTypeSubtitle.text = "Файлы"
                binding.btnSelectionPlay.visibility = View.GONE
                binding.btnSelectionSave.visibility = View.VISIBLE
                binding.btnSelectionSave.setImageResource(R.drawable.ic_download)
                binding.btnSelectionSave.contentDescription = "Сохранить в Загрузки"
                TooltipCompat.setTooltipText(binding.btnSelectionSave, "Сохранить в Загрузки")
            }
            2 -> {
                binding.tvSelectionTypeSubtitle.text = "GIF"
                binding.btnSelectionPlay.visibility = View.GONE
                binding.btnSelectionSave.visibility = View.VISIBLE
                binding.btnSelectionSave.setImageResource(R.drawable.ic_download)
                binding.btnSelectionSave.contentDescription = "Сохранить в галерею"
                TooltipCompat.setTooltipText(binding.btnSelectionSave, "Сохранить в галерею")
            }
            3 -> {
                binding.tvSelectionTypeSubtitle.text = "Музыка"
                binding.btnSelectionPlay.visibility = View.VISIBLE
                TooltipCompat.setTooltipText(binding.btnSelectionPlay, "Воспроизвести выбранные")
                binding.btnSelectionSave.visibility = View.VISIBLE
                binding.btnSelectionSave.setImageResource(R.drawable.ic_music)
                binding.btnSelectionSave.contentDescription = "Сохранить в коллекцию"
                TooltipCompat.setTooltipText(binding.btnSelectionSave, "Сохранить в коллекцию")
            }
        }

        binding.btnSelectionSave.imageTintList = ColorStateList.valueOf(accentColor)
        binding.btnSelectionPlay.imageTintList = ColorStateList.valueOf(accentColor)
        val totalInTab = getAllItemsCountForCurrentTab()
        val allSelected = totalInTab > 0 && selectedCount >= totalInTab
        binding.btnSelectionSelectAll.imageTintList = ColorStateList.valueOf(
            if (allSelected) accentColor else ContextCompat.getColor(this, R.color.prime_text_primary)
        )

        val selectedItems = getSelectedItemsForCurrentTab()
        val hasIncomingSelection = !isNotes && selectedItems.any { !it.msg.isOutgoing }
        binding.btnSelectionDelete.visibility = if (hasIncomingSelection) View.GONE else View.VISIBLE

        val hasItems = selectedCount > 0
        val actionAlpha = if (hasItems) 1.0f else 0.35f
        val actionButtons = listOf(
            binding.btnSelectionPlay,
            binding.btnSelectionSave,
            binding.btnSelectionForward,
            binding.btnSelectionShare
        )
        for (btn in actionButtons) {
            btn.isEnabled = hasItems
            btn.animate().alpha(actionAlpha).setDuration(140).start()
        }
        val canDelete = hasItems && !hasIncomingSelection
        binding.btnSelectionDelete.isEnabled = canDelete
        binding.btnSelectionDelete.animate().alpha(if (canDelete) 1.0f else 0.35f).setDuration(140).start()

        val currentCounterText = (binding.tsSelectionCount.currentView as? TextView)?.text?.toString()
        val targetCounterText = selectedCount.toString()
        if (currentCounterText != targetCounterText) {
            binding.tsSelectionCount.setText(targetCounterText)
        }

        if (!isSelectionBarVisible) {
            isSelectionBarVisible = true
            setBlurAutoUpdateSafe(binding.layoutPersonSelectionBar, true)
            binding.layoutPersonSelectionBar.animate().cancel()
            binding.layoutPersonSelectionBar.visibility = View.VISIBLE
            binding.layoutPersonSelectionBar.translationY = 110f * density
            binding.layoutPersonSelectionBar.alpha = 0f
            binding.layoutPersonSelectionBar.scaleX = 0.94f
            binding.layoutPersonSelectionBar.scaleY = 0.94f
            updateSelectionBarLayout()
            binding.layoutPersonSelectionBar.animate()
                .translationY(0f)
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(200)
                .setInterpolator(FastOutSlowInInterpolator())
                .start()

            updateScrollContainersPadding()
        }
    }

    private fun playSelectedMusicTracks() {
        val selected = getSelectedItemsForCurrentTab()
        if (selected.isEmpty()) return

        val tracks = selected.mapNotNull { item ->
            val path = item.msg.imagePath ?: return@mapNotNull null
            TrackItem(
                id = item.msg.messageId ?: path,
                title = item.msg.trackTitle?.ifBlank { null } ?: "Аудиозапись",
                artist = item.msg.artistName?.ifBlank { null } ?: "Неизвестен",
                path = path,
                durationMs = 0L,
                durationStr = item.msg.audioDuration?.ifBlank { null } ?: "00:00",
                coverPath = null,
                isSaved = false,
                fileSize = item.msg.fileSize
            )
        }
        if (tracks.isEmpty()) {
            PrimeNotification.show(this, "Не найдены аудиофайлы для воспроизведения")
            return
        }
        val sourceChat = ActiveMediaSource(
            chatName = if (isNotes) "Заметки" else targetUsername,
            deviceAddress = if (isNotes) "notes_chat_item" else (deviceAddress ?: ""),
            isNotes = isNotes,
            messageId = tracks.first().id.takeIf { it.isNotBlank() }
        )
        PrimeMusicManager.playTrack(this, tracks.first(), tracks, sourceChat)
        PrimeNotification.show(this, "Воспроизведение выбранных треков (${tracks.size})")
        clearCurrentSelection()
    }

    private fun saveSelectedItemsForCurrentTab() {
        val selected = getSelectedItemsForCurrentTab()
        if (selected.isEmpty()) return

        val tabAtStart = currentTabIndex
        ioExecutor.execute {
            var savedCount = 0
            when (tabAtStart) {
                0, 2 -> {
                    for (item in selected) {
                        val path = item.msg.imagePath ?: continue
                        val (_, file) = parseAvatarModelAndFile(path)
                        val uri = when {
                            file != null && file.exists() -> Uri.fromFile(file)
                            path.startsWith("content://") -> Uri.parse(path)
                            else -> null
                        } ?: continue
                        val isVid = tabAtStart == 0 && (item.msg.isVideo || item.msg.messageType == ChatMessage.MessageType.VIDEO)
                        if (MediaSaveUtils.saveToGallery(this, uri, isVid)) {
                            savedCount++
                        }
                    }
                }
                1 -> {
                    for (item in selected) {
                        val path = item.msg.imagePath ?: continue
                        val displayName = item.msg.fileName?.ifBlank { null }
                            ?: File(path).name.ifBlank { "Prime_file_${System.currentTimeMillis()}" }
                        if (saveFileToPublicDownloads(path, displayName)) {
                            savedCount++
                        }
                    }
                }
                3 -> {
                    for (item in selected) {
                        val path = item.msg.imagePath ?: continue
                        val title = item.msg.trackTitle?.ifBlank { null } ?: "Аудиозапись"
                        val artist = item.msg.artistName?.ifBlank { null } ?: "Неизвестен"
                        if (PrimeMusicManager.saveTrackToCollection(this, path, title, artist) != null) {
                            savedCount++
                        }
                    }
                }
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val msg = when (tabAtStart) {
                    0, 2 -> if (savedCount > 0) "Сохранено в галерею: $savedCount" else "Не удалось сохранить медиафайлы"
                    1 -> if (savedCount > 0) "Сохранено в Загрузки: $savedCount" else "Не удалось сохранить файлы"
                    3 -> if (savedCount > 0) "Сохранено в коллекцию: $savedCount" else "Не удалось сохранить треки"
                    else -> "Готово"
                }
                PrimeNotification.show(this, msg)
                clearCurrentSelection()
            }
        }
    }

    private fun saveFileToPublicDownloads(sourcePath: String, displayName: String): Boolean {
        return try {
            val (_, file) = parseAvatarModelAndFile(sourcePath)
            val inputStream = when {
                file != null && file.exists() -> file.inputStream()
                sourcePath.startsWith("content://") -> contentResolver.openInputStream(Uri.parse(sourcePath))
                else -> null
            } ?: return false

            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
            val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"

            inputStream.use { input ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Prime")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
                    contentResolver.openOutputStream(uri)?.use { out ->
                        input.copyTo(out)
                    }
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    contentResolver.update(uri, values, null, null)
                    true
                } else {
                    @Suppress("DEPRECATION")
                    val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    val primeDir = File(downloadsDir, "Prime")
                    if (!primeDir.exists()) primeDir.mkdirs()
                    val destFile = File(primeDir, displayName)
                    destFile.outputStream().use { out ->
                        input.copyTo(out)
                    }
                    MediaScannerConnection.scanFile(this, arrayOf(destFile.absolutePath), arrayOf(mimeType), null)
                    true
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun shareSelectedItems() {
        val selected = getSelectedItemsForCurrentTab()
        if (selected.isEmpty()) return

        val uris = ArrayList<Uri>()
        for (item in selected) {
            val path = item.msg.imagePath ?: continue
            val (_, file) = parseAvatarModelAndFile(path)
            if (file != null && file.exists()) {
                try {
                    val contentUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
                    uris.add(contentUri)
                } catch (_: Exception) {}
            } else if (path.startsWith("content://")) {
                uris.add(Uri.parse(path))
            }
        }

        if (uris.isEmpty()) {
            PrimeNotification.show(this, "Файлы не найдены на устройстве")
            return
        }

        val mimeType = when (currentTabIndex) {
            0 -> {
                val hasImg = selected.any { !it.msg.isVideo && it.msg.messageType != ChatMessage.MessageType.VIDEO }
                val hasVid = selected.any { it.msg.isVideo || it.msg.messageType == ChatMessage.MessageType.VIDEO }
                when {
                    hasImg && hasVid -> "*/*"
                    hasVid -> "video/*"
                    else -> "image/*"
                }
            }
            1 -> "*/*"
            2 -> "image/gif"
            3 -> "audio/*"
            else -> "*/*"
        }

        try {
            val shareIntent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = mimeType
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            startActivity(Intent.createChooser(shareIntent, "Поделиться"))
            clearCurrentSelection()
        } catch (_: Exception) {
            PrimeNotification.show(this, "Не удалось открыть меню отправки")
        }
    }

    private fun forwardSelectedItems() {
        val selected = getSelectedItemsForCurrentTab()
        if (selected.isEmpty()) return

        val previewTitle = when (currentTabIndex) {
            0 -> if (selected.size == 1) "Фото или видео" else "Фото и видео (${selected.size})"
            1 -> if (selected.size == 1) (selected.first().msg.fileName ?: "Файл") else "Файлы (${selected.size})"
            2 -> if (selected.size == 1) "GIF-анимация" else "GIF (${selected.size})"
            3 -> if (selected.size == 1) (selected.first().msg.trackTitle?.ifBlank { null } ?: "Аудиозапись") else "Аудио (${selected.size})"
            else -> "Вложения (${selected.size})"
        }
        val previewDetail = if (isNotes) {
            "Из раздела «Заметки»"
        } else {
            val chatDisplay = binding.tvUserNameWP.text?.toString()?.ifBlank { null } ?: targetUsername
            "Из чата «$chatDisplay»"
        }

        ForwardMessageBottomSheet.showForMessages(
            activity = this,
            messages = selected.map { it.msg },
            currentChatName = targetUsername,
            currentDeviceAddress = deviceAddress,
            previewTitleOverride = previewTitle,
            previewDetailOverride = previewDetail
        ) { chosenTargets ->
            val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
            val myLogin = sp.getString("current_user", "") ?: ""
            val now = System.currentTimeMillis()
            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))

            chosenTargets.forEachIndexed { targetIdx, target ->
                val targetKey = target.storageKey
                for ((offset, item) in selected.withIndex()) {
                    val src = item.msg
                    val ts = now + (targetIdx * 100L) + offset
                    val fwdMsg = ChatMessage(
                        src.text ?: "",
                        timeStr,
                        myLogin,
                        true,
                        null,
                        ts,
                        src.imagePath
                    )
                    fwdMsg.messageType = src.messageType
                    fwdMsg.fileName = src.fileName
                    fwdMsg.fileSize = src.fileSize
                    fwdMsg.videoDuration = src.videoDuration
                    fwdMsg.trackTitle = src.trackTitle
                    fwdMsg.artistName = src.artistName
                    fwdMsg.audioDuration = src.audioDuration
                    fwdMsg.replyToSender = src.senderLogin?.ifBlank { null } ?: "Вложение"
                    fwdMsg.replyToText = ChatMessage.getSummaryDescription(src)
                    fwdMsg.replyToMessageId = src.messageId
                    ChatHistoryManager.saveMessage(this, targetKey, fwdMsg)
                }

                val updateIntent = Intent("com.messenger.prime.CHAT_HISTORY_UPDATED").apply {
                    `package` = packageName
                    putExtra("EXTRA_CHAT_NAME", target.rawName)
                    putExtra("EXTRA_DEVICE_ADDRESS", target.storageKey)
                }
                sendBroadcast(updateIntent)
                ChatListNotifier.emitEvent(ChatEvent.ChatHistoryUpdated(targetKey, target.rawName))
            }

            val summary = if (chosenTargets.size == 1) {
                "Переслано в «${chosenTargets.first().displayName}»: ${selected.size}"
            } else {
                "Переслано в ${chosenTargets.size} чата: ${selected.size}"
            }
            PrimeNotification.show(this, summary)
            clearCurrentSelection()
        }
    }

    private fun confirmDeleteSelectedItems() {
        val selected = getSelectedItemsForCurrentTab()
        if (selected.isEmpty()) return
        if (!isNotes && selected.any { !it.msg.isOutgoing }) {
            PrimeNotification.show(this, "Можно удалять только свои вложения")
            return
        }

        val count = selected.size
        PrimeBlurDialog.show(
            activity = this,
            title = "Удалить вложения ($count)?",
            message = "Выбранные вложения будут удалены из переписки.",
            positiveText = "Удалить",
            negativeText = "Отмена",
            isPositiveDanger = true,
            onPositive = {
                performDeleteSelectedItems(selected)
            }
        )
    }

    private fun resolveCandidateHistoryKeys(): List<String> {
        val rawCandidates = mutableListOf<String>()
        if (activeHistoryKey.isNotBlank()) rawCandidates.add(activeHistoryKey)
        if (targetUsername.isNotBlank()) rawCandidates.add(targetUsername)
        if (!deviceAddress.isNullOrBlank()) rawCandidates.add(deviceAddress!!)
        if (isNotes) {
            rawCandidates.add("Заметки")
            rawCandidates.add("notes_chat_item")
        }

        val resolved = LinkedHashMap<String, String>()
        for (candidate in rawCandidates) {
            val storageUserKey = ChatHistoryManager.getHistoryStorageKey(this, candidate)
            if (storageUserKey.isNotBlank() && !resolved.containsKey(storageUserKey.lowercase(Locale.US))) {
                resolved[storageUserKey.lowercase(Locale.US)] = candidate
            }
        }
        return resolved.values.toList()
    }

    private fun performDeleteSelectedItems(selected: List<SharedAttachmentItem>) {
        if (!isNotes && selected.any { !it.msg.isOutgoing }) {
            PrimeNotification.show(this, "Можно удалять только свои вложения")
            return
        }
        val historyKeys = resolveCandidateHistoryKeys()
        val primaryHistoryKey = historyKeys.firstOrNull()
            ?: if (!deviceAddress.isNullOrEmpty()) deviceAddress!! else targetUsername
        val targetAddr = deviceAddress ?: targetUsername

        ioExecutor.execute {
            val wholeDeleteIds = LinkedHashSet<String>()
            val multiRemovals = HashMap<String, MutableSet<String>>()
            val fallbackItemsWithoutId = mutableListOf<ChatMessage>()
            var modifiedAnyMulti = false

            for (item in selected) {
                val msgId = item.msg.messageId
                if (msgId.isNullOrEmpty()) {
                    fallbackItemsWithoutId.add(item.msg)
                    continue
                }
                if (item.isFromMulti && !item.subItemPath.isNullOrEmpty()) {
                    multiRemovals.getOrPut(msgId) { HashSet() }.add(item.subItemPath)
                } else {
                    wholeDeleteIds.add(msgId)
                }
            }

            // Handle partial deletions inside MULTI: collages or fallback items lacking messageId
            if ((multiRemovals.isNotEmpty() || fallbackItemsWithoutId.isNotEmpty()) && historyKeys.isNotEmpty()) {
                for (key in historyKeys) {
                    val history = ChatHistoryManager.loadMessages(this, key).toMutableList()
                    var modifiedThisKey = false
                    val iter = history.iterator()
                    while (iter.hasNext()) {
                        val m = iter.next()
                        val mId = m.messageId
                        if (!mId.isNullOrEmpty()) {
                            val pathsToRemove = multiRemovals[mId]
                            if (pathsToRemove != null) {
                                val remaining = m.getMediaItems().filter { it.path !in pathsToRemove }
                                if (remaining.isEmpty()) {
                                    wholeDeleteIds.add(mId)
                                } else {
                                    m.setMediaItems(remaining)
                                    modifiedThisKey = true
                                }
                            }
                        } else if (fallbackItemsWithoutId.any { f ->
                                f.timestamp == m.timestamp && f.imagePath == m.imagePath
                            }) {
                            iter.remove()
                            modifiedThisKey = true
                        }
                    }
                    if (modifiedThisKey) {
                        modifiedAnyMulti = true
                        ChatHistoryManager.saveHistoryListImmediate(this, key, history)
                        val lastMsg = history.lastOrNull()
                        ChatHistoryManager.syncPersistedChatPreview(this, key, lastMsg, false)
                    }
                }
            }

            for (msgId in wholeDeleteIds) {
                if (!isNotes) {
                    try {
                        val sent = BluetoothSocketHolder.sendPacket(targetAddr, targetUsername, 11.toByte(), msgId.toByteArray(Charsets.UTF_8))
                        if (!sent && targetAddr.isNotEmpty()) {
                            BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 11.toByte(), msgId.toByteArray(Charsets.UTF_8))
                        }
                    } catch (_: Exception) {}
                }

                for (key in historyKeys) {
                    ChatHistoryManager.deleteSingleMessage(this, key, msgId)
                }
                val deleteMsgIntent = Intent("com.messenger.prime.MSG_DELETED").apply {
                    `package` = packageName
                    putExtra("messageId", msgId)
                    putExtra("EXTRA_CHAT_NAME", targetUsername)
                    if (!deviceAddress.isNullOrEmpty()) putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress)
                }
                sendBroadcast(deleteMsgIntent)
            }

            if (modifiedAnyMulti || wholeDeleteIds.isNotEmpty()) {
                val historyUpdatedIntent = Intent("com.messenger.prime.CHAT_HISTORY_UPDATED").apply {
                    `package` = packageName
                    putExtra("EXTRA_CHAT_NAME", targetUsername)
                    if (!deviceAddress.isNullOrEmpty()) putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress)
                }
                sendBroadcast(historyUpdatedIntent)
                ChatListNotifier.emitEvent(ChatEvent.ChatHistoryUpdated(primaryHistoryKey, deviceAddress))
                if (targetUsername.isNotBlank() && !targetUsername.equals(primaryHistoryKey, ignoreCase = true)) {
                    ChatListNotifier.emitEvent(ChatEvent.ChatHistoryUpdated(targetUsername, deviceAddress))
                }
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                PrimeNotification.show(this, "Удалено: ${selected.size}")
                clearCurrentSelection()
                loadSharedMediaAndFiles()
            }
        }
    }

    data class SharedAttachmentItem(
        val uniqueId: String,
        val msg: ChatMessage,
        val isFromMulti: Boolean = false,
        val subItemPath: String? = null
    )

    private class PersonMusicAdapter(
        private val items: List<FileListItem>,
        private val onItemClick: (SharedAttachmentItem) -> Unit,
        private val onSelectionChanged: (Boolean, Int) -> Unit
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        companion object {
            const val TYPE_HEADER = 0
            const val TYPE_ITEM = 1
            const val PAYLOAD_SELECTION = "SELECTION_CHANGE"
        }

        var isSelectionMode: Boolean = false
            private set
        private val selectedIds = LinkedHashSet<String>()

        fun getSelectableCount(): Int = items.count { it is FileListItem.Item }

        fun getSelectedItems(): List<SharedAttachmentItem> =
            items.mapNotNull { (it as? FileListItem.Item)?.item }.filter { selectedIds.contains(it.uniqueId) }

        fun enterSelectionModeEmpty() {
            if (!isSelectionMode) {
                isSelectionMode = true
                selectedIds.clear()
                notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
                onSelectionChanged(true, 0)
            }
        }

        fun toggleSelectAll() {
            val allIds = items.mapNotNull { (it as? FileListItem.Item)?.item?.uniqueId }
            if (allIds.isEmpty()) return
            isSelectionMode = true
            if (selectedIds.size >= allIds.size) {
                selectedIds.clear()
            } else {
                selectedIds.clear()
                selectedIds.addAll(allIds)
            }
            notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
            onSelectionChanged(true, selectedIds.size)
        }

        fun clearSelection() {
            if (!isSelectionMode && selectedIds.isEmpty()) return
            isSelectionMode = false
            selectedIds.clear()
            notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
        }

        private fun toggleItem(uniqueId: String, position: Int) {
            if (selectedIds.contains(uniqueId)) {
                selectedIds.remove(uniqueId)
            } else {
                selectedIds.add(uniqueId)
            }
            if (selectedIds.isEmpty()) {
                isSelectionMode = false
                notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
                onSelectionChanged(false, 0)
            } else {
                notifyItemChanged(position, PAYLOAD_SELECTION)
                onSelectionChanged(true, selectedIds.size)
            }
        }

        private fun enterWithItem(uniqueId: String) {
            isSelectionMode = true
            selectedIds.clear()
            selectedIds.add(uniqueId)
            notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
            onSelectionChanged(true, selectedIds.size)
        }

        override fun getItemViewType(position: Int): Int {
            return when (items[position]) {
                is FileListItem.Header -> TYPE_HEADER
                is FileListItem.Item -> TYPE_ITEM
            }
        }

        class HeaderViewHolder(val binding: ItemPersonDateHeaderBinding) : RecyclerView.ViewHolder(binding.root)
        class ItemViewHolder(val binding: ItemPersonMusicRowBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return if (viewType == TYPE_HEADER) {
                HeaderViewHolder(ItemPersonDateHeaderBinding.inflate(inflater, parent, false))
            } else {
                ItemViewHolder(ItemPersonMusicRowBinding.inflate(inflater, parent, false))
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
            if (payloads.contains(PAYLOAD_SELECTION) && holder is ItemViewHolder) {
                val entry = items[position] as? FileListItem.Item ?: return
                applySelectionState(holder, entry.item, animate = true)
                return
            }
            super.onBindViewHolder(holder, position, payloads)
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val item = items[position]) {
                is FileListItem.Header -> {
                    (holder as HeaderViewHolder).binding.tvDateTitle.text = item.title
                }
                is FileListItem.Item -> {
                    val h = holder as ItemViewHolder
                    val attachment = item.item
                    val msg = attachment.msg

                    val trackTitle = if (!msg.trackTitle.isNullOrEmpty()) msg.trackTitle else "Аудиозапись"
                    val artistName = if (!msg.artistName.isNullOrEmpty()) msg.artistName else "Неизвестен"
                    val audioDuration = if (!msg.audioDuration.isNullOrEmpty()) msg.audioDuration else "00:00"

                    h.binding.tvMusicTitle.text = trackTitle
                    h.binding.tvMusicArtist.text = String.format("%s • %s", artistName, audioDuration)

                    val currentTrack = PrimeMusicManager.getCurrentTrack()
                    val isPlaying = PrimeMusicManager.isPlaying()
                    val isActive = currentTrack != null && (currentTrack.id == msg.messageId || currentTrack.path == msg.imagePath)

                    val context = h.itemView.context
                    if (isActive) {
                        h.binding.ivMusicPlayBadge.visibility = View.VISIBLE
                        h.binding.ivMusicPlayBadge.setImageResource(if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play)
                        h.binding.tvMusicTitle.setTextColor(ColorAccentManager.getCurrentAccentColor(context))
                    } else {
                        h.binding.ivMusicPlayBadge.visibility = View.GONE
                        h.binding.tvMusicTitle.setTextColor(ContextCompat.getColor(context, R.color.prime_text_primary))
                    }

                    applySelectionState(h, attachment, animate = false)

                    val handleClick = {
                        val pos = h.bindingAdapterPosition
                        if (pos != RecyclerView.NO_POSITION) {
                            if (isSelectionMode) {
                                h.itemView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                toggleItem(attachment.uniqueId, pos)
                            } else if (isActive) {
                                PrimeMusicManager.togglePlayPause(context)
                            } else {
                                onItemClick(attachment)
                            }
                        }
                    }

                    h.binding.flMusicCover.setOnClickListener { handleClick() }
                    h.itemView.setOnClickListener { handleClick() }
                    h.itemView.setOnLongClickListener {
                        if (!isSelectionMode) {
                            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            enterWithItem(attachment.uniqueId)
                        } else {
                            val pos = h.bindingAdapterPosition
                            if (pos != RecyclerView.NO_POSITION) {
                                toggleItem(attachment.uniqueId, pos)
                            }
                        }
                        true
                    }
                }
            }
        }

        private fun applySelectionState(h: ItemViewHolder, item: SharedAttachmentItem, animate: Boolean) {
            val context = h.itemView.context
            val density = context.resources.displayMetrics.density
            val accentColor = ColorAccentManager.getCurrentAccentColor(context)
            val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
            val isSelected = isSelectionMode && selectedIds.contains(item.uniqueId)

            h.binding.ivMusicSelectionCheck.animate().cancel()
            h.binding.flMusicSelectionBadge.animate().cancel()

            if (!isSelectionMode) {
                h.binding.cardMusicRow.strokeWidth = 0
                h.binding.cardMusicRow.setCardBackgroundColor(ContextCompat.getColor(context, R.color.prime_base))
                h.binding.flMusicSelectionBadge.visibility = View.GONE
                h.binding.ivMusicPlayAction.visibility = View.VISIBLE
                h.itemView.scaleX = 1f
                h.itemView.scaleY = 1f
                return
            }

            h.binding.ivMusicPlayAction.visibility = View.GONE
            if (h.binding.flMusicSelectionBadge.visibility != View.VISIBLE) {
                h.binding.flMusicSelectionBadge.visibility = View.VISIBLE
                if (animate) {
                    h.binding.flMusicSelectionBadge.scaleX = 0.55f
                    h.binding.flMusicSelectionBadge.scaleY = 0.55f
                    h.binding.flMusicSelectionBadge.alpha = 0f
                    h.binding.flMusicSelectionBadge.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .alpha(1f)
                        .setDuration(180)
                        .setInterpolator(OvershootInterpolator(1.5f))
                        .start()
                } else {
                    h.binding.flMusicSelectionBadge.scaleX = 1f
                    h.binding.flMusicSelectionBadge.scaleY = 1f
                    h.binding.flMusicSelectionBadge.alpha = 1f
                }
            }

            if (isSelected) {
                h.binding.cardMusicRow.strokeWidth = (2 * density).toInt()
                h.binding.cardMusicRow.strokeColor = accentColor
                h.binding.cardMusicRow.setCardBackgroundColor(ColorUtils.setAlphaComponent(accentColor, 36))
                h.binding.ivMusicSelectionCheck.setBackgroundResource(R.drawable.bg_circular_mode_active)
                h.binding.ivMusicSelectionCheck.backgroundTintList = ColorStateList.valueOf(accentColor)
                h.binding.ivMusicSelectionCheck.setImageResource(R.drawable.ic_done)
                h.binding.ivMusicSelectionCheck.imageTintList = ColorStateList.valueOf(onAccent)
                h.binding.ivMusicSelectionCheck.alpha = 1f
                if (animate) {
                    h.binding.ivMusicSelectionCheck.scaleX = 0.65f
                    h.binding.ivMusicSelectionCheck.scaleY = 0.65f
                    h.binding.ivMusicSelectionCheck.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(190)
                        .setInterpolator(OvershootInterpolator(1.8f))
                        .start()
                    h.itemView.scaleX = 0.98f
                    h.itemView.scaleY = 0.98f
                    h.itemView.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(FastOutSlowInInterpolator()).start()
                }
            } else {
                h.binding.cardMusicRow.strokeWidth = 0
                h.binding.cardMusicRow.setCardBackgroundColor(ContextCompat.getColor(context, R.color.prime_base))
                h.binding.ivMusicSelectionCheck.setBackgroundResource(R.drawable.bg_circular_mode_idle)
                h.binding.ivMusicSelectionCheck.backgroundTintList = null
                h.binding.ivMusicSelectionCheck.setImageDrawable(null)
                h.binding.ivMusicSelectionCheck.alpha = 0.65f
                h.binding.ivMusicSelectionCheck.scaleX = 1f
                h.binding.ivMusicSelectionCheck.scaleY = 1f
            }
        }

        override fun getItemCount() = items.size
    }

    sealed class MediaListItem {
        data class Header(val title: String) : MediaListItem()
        data class Item(val item: SharedAttachmentItem) : MediaListItem()
    }

    private class PersonMediaAdapter(
        private val items: List<MediaListItem>,
        private val onItemClick: (SharedAttachmentItem) -> Unit,
        private val onSelectionChanged: (Boolean, Int) -> Unit
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        companion object {
            const val TYPE_HEADER = 0
            const val TYPE_ITEM = 1
            const val PAYLOAD_SELECTION = "SELECTION_CHANGE"
        }

        init {
            setHasStableIds(true)
        }

        override fun getItemId(position: Int): Long {
            return when (val entry = items.getOrNull(position)) {
                is MediaListItem.Header -> ("H:" + entry.title).hashCode().toLong()
                is MediaListItem.Item -> ("I:" + entry.item.uniqueId).hashCode().toLong()
                null -> RecyclerView.NO_ID
            }
        }

        var isSelectionMode: Boolean = false
            private set
        private val selectedOrder = ArrayList<String>()

        fun getSelectableCount(): Int = items.count { it is MediaListItem.Item }

        fun getSelectedItems(): List<SharedAttachmentItem> {
            val map = items.mapNotNull { (it as? MediaListItem.Item)?.item }.associateBy { it.uniqueId }
            return selectedOrder.mapNotNull { map[it] }
        }

        fun enterSelectionModeEmpty() {
            if (!isSelectionMode) {
                isSelectionMode = true
                selectedOrder.clear()
                notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
                onSelectionChanged(true, 0)
            }
        }

        fun toggleSelectAll() {
            val allIds = items.mapNotNull { (it as? MediaListItem.Item)?.item?.uniqueId }
            if (allIds.isEmpty()) return
            isSelectionMode = true
            if (selectedOrder.size >= allIds.size) {
                selectedOrder.clear()
            } else {
                selectedOrder.clear()
                selectedOrder.addAll(allIds)
            }
            notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
            onSelectionChanged(true, selectedOrder.size)
        }

        fun clearSelection() {
            if (!isSelectionMode && selectedOrder.isEmpty()) return
            isSelectionMode = false
            selectedOrder.clear()
            notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
        }

        private fun toggleItem(uniqueId: String) {
            val wasRemoved = selectedOrder.remove(uniqueId)
            if (!wasRemoved) {
                selectedOrder.add(uniqueId)
            }
            if (selectedOrder.isEmpty()) {
                isSelectionMode = false
                notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
                onSelectionChanged(false, 0)
            } else {
                notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
                onSelectionChanged(true, selectedOrder.size)
            }
        }

        private fun enterWithItem(uniqueId: String) {
            isSelectionMode = true
            selectedOrder.clear()
            selectedOrder.add(uniqueId)
            notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
            onSelectionChanged(true, selectedOrder.size)
        }

        override fun getItemViewType(position: Int): Int {
            return when (items[position]) {
                is MediaListItem.Header -> TYPE_HEADER
                is MediaListItem.Item -> TYPE_ITEM
            }
        }

        class HeaderViewHolder(val binding: ItemPersonDateHeaderBinding) : RecyclerView.ViewHolder(binding.root)
        class ItemViewHolder(val binding: ItemGalleryMediaBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return if (viewType == TYPE_HEADER) {
                HeaderViewHolder(ItemPersonDateHeaderBinding.inflate(inflater, parent, false))
            } else {
                ItemViewHolder(ItemGalleryMediaBinding.inflate(inflater, parent, false))
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
            if (payloads.contains(PAYLOAD_SELECTION) && holder is ItemViewHolder) {
                val entry = items[position] as? MediaListItem.Item ?: return
                applySelectionState(holder, entry.item, animate = true)
                return
            }
            super.onBindViewHolder(holder, position, payloads)
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val item = items[position]) {
                is MediaListItem.Header -> {
                    (holder as HeaderViewHolder).binding.tvDateTitle.text = item.title
                }
                is MediaListItem.Item -> {
                    val h = holder as ItemViewHolder
                    val attachment = item.item
                    val msg = attachment.msg
                    val path = msg.imagePath

                    h.binding.flGalleryEditBtn.visibility = View.GONE

                    if (msg.isVideo) {
                        h.binding.layoutVideoBadge.visibility = View.VISIBLE
                        h.binding.tvVideoDuration.text = ChatAdapter.normalizeSingleDurationLabel(msg.videoDuration)

                        if (!path.isNullOrEmpty()) {
                            val iv = h.binding.ivGalleryThumbnail
                            val prevKey = iv.getTag(R.id.tag_media_path_key) as? String
                            val loadKey = "vid:$path"
                            if (prevKey != loadKey || iv.drawable == null) {
                                val samePath = prevKey == loadKey
                                iv.setTag(R.id.tag_media_path_key, loadKey)
                                val (model, file) = parseAvatarModelAndFile(path)
                                val sigKey = ObjectKey(if (file != null && file.exists()) file.lastModified() else path)
                                Glide.with(h.itemView.context)
                                    .asBitmap()
                                    .load(model)
                                    .override(260, 260)
                                    .centerCrop()
                                    .dontAnimate()
                                    .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.AUTOMATIC)
                                    .signature(sigKey)
                                    .placeholder(if (samePath) iv.drawable else null)
                                    .error(R.drawable.ic_video)
                                    .into(iv)
                            }
                        } else {
                            h.binding.ivGalleryThumbnail.setTag(R.id.tag_media_path_key, null)
                            h.binding.ivGalleryThumbnail.setImageResource(R.drawable.ic_video)
                        }
                    } else {
                        h.binding.layoutVideoBadge.visibility = View.GONE

                        if (!path.isNullOrEmpty()) {
                            val isGif = path.lowercase(Locale.US).contains(".gif")
                            val (model, file) = parseAvatarModelAndFile(path)
                            val sigKey = ObjectKey(if (file != null && file.exists()) file.lastModified() else path)

                            if (isGif && model != null) {
                                val iv = h.binding.ivGalleryThumbnail
                                val prevKey = iv.getTag(R.id.tag_media_path_key) as? String
                                val loadKey = "gif:$path"
                                if (prevKey != loadKey || iv.drawable == null) {
                                    val samePath = prevKey == loadKey
                                    iv.setTag(R.id.tag_media_path_key, loadKey)
                                    Glide.with(h.itemView.context)
                                        .asGif()
                                        .load(model)
                                        .override(260, 260)
                                        .centerCrop()
                                        .dontAnimate()
                                        .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.AUTOMATIC)
                                        .signature(sigKey)
                                        .placeholder(if (samePath) iv.drawable else null)
                                        .error(R.drawable.ic_photo)
                                        .into(iv)
                                }
                            } else {
                                ChatAdapter.loadMediaImageIntoView(h.itemView.context, path, h.binding.ivGalleryThumbnail)
                            }
                        } else if (msg.imageBitmap != null) {
                            h.binding.ivGalleryThumbnail.setTag(R.id.tag_media_path_key, null)
                            h.binding.ivGalleryThumbnail.setImageBitmap(msg.imageBitmap)
                        } else {
                            h.binding.ivGalleryThumbnail.setTag(R.id.tag_media_path_key, null)
                            h.binding.ivGalleryThumbnail.setImageResource(R.drawable.ic_photo)
                        }
                    }

                    applySelectionState(h, attachment, animate = false)

                    h.binding.flSelectionTapTarget.setOnClickListener {
                        if (isSelectionMode) {
                            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            toggleItem(attachment.uniqueId)
                        }
                    }

                    h.itemView.setOnClickListener {
                        if (isSelectionMode) {
                            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            toggleItem(attachment.uniqueId)
                        } else {
                            onItemClick(attachment)
                        }
                    }

                    h.itemView.setOnLongClickListener {
                        if (!isSelectionMode) {
                            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            enterWithItem(attachment.uniqueId)
                        } else {
                            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            toggleItem(attachment.uniqueId)
                        }
                        true
                    }
                }
            }
        }

        private fun applySelectionState(h: ItemViewHolder, item: SharedAttachmentItem, animate: Boolean) {
            val context = h.itemView.context
            val density = context.resources.displayMetrics.density
            val accentColor = ColorAccentManager.getCurrentAccentColor(context)
            val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
            val selIdx = selectedOrder.indexOf(item.uniqueId)
            val isSelected = isSelectionMode && selIdx >= 0

            h.binding.flGalleryEditBtn.visibility = View.GONE
            h.binding.ivGalleryThumbnail.animate().cancel()
            h.binding.layoutSelectionBadge.animate().cancel()
            h.binding.flSelectionTapTarget.animate().cancel()

            if (!isSelectionMode) {
                h.binding.flSelectionTapTarget.visibility = View.GONE
                h.binding.cardGalleryMedia.strokeWidth = 0
                h.binding.cardGalleryMedia.setCardBackgroundColor(Color.TRANSPARENT)
                h.binding.ivGalleryThumbnail.scaleX = 1f
                h.binding.ivGalleryThumbnail.scaleY = 1f
                return
            }

            if (h.binding.flSelectionTapTarget.visibility != View.VISIBLE) {
                h.binding.flSelectionTapTarget.visibility = View.VISIBLE
                if (animate) {
                    h.binding.flSelectionTapTarget.scaleX = 0.55f
                    h.binding.flSelectionTapTarget.scaleY = 0.55f
                    h.binding.flSelectionTapTarget.alpha = 0f
                    h.binding.flSelectionTapTarget.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .alpha(1f)
                        .setDuration(180)
                        .setInterpolator(OvershootInterpolator(1.5f))
                        .start()
                } else {
                    h.binding.flSelectionTapTarget.scaleX = 1f
                    h.binding.flSelectionTapTarget.scaleY = 1f
                    h.binding.flSelectionTapTarget.alpha = 1f
                }
            }

            if (isSelected) {
                h.binding.cardGalleryMedia.strokeWidth = (2.5f * density).toInt()
                h.binding.cardGalleryMedia.strokeColor = accentColor
                h.binding.cardGalleryMedia.setCardBackgroundColor(ColorUtils.setAlphaComponent(accentColor, 30))
                h.binding.layoutSelectionBadge.setBackgroundResource(R.drawable.bg_circular_mode_active)
                h.binding.layoutSelectionBadge.backgroundTintList = ColorStateList.valueOf(accentColor)
                h.binding.tvSelectionIndex.setTextColor(onAccent)
                h.binding.tvSelectionIndex.text = (selIdx + 1).toString()

                if (animate) {
                    h.binding.ivGalleryThumbnail.animate()
                        .scaleX(0.88f)
                        .scaleY(0.88f)
                        .setDuration(180)
                        .setInterpolator(FastOutSlowInInterpolator())
                        .start()
                    h.binding.layoutSelectionBadge.scaleX = 0.65f
                    h.binding.layoutSelectionBadge.scaleY = 0.65f
                    h.binding.layoutSelectionBadge.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(200)
                        .setInterpolator(OvershootInterpolator(1.8f))
                        .start()
                } else {
                    h.binding.ivGalleryThumbnail.scaleX = 0.88f
                    h.binding.ivGalleryThumbnail.scaleY = 0.88f
                    h.binding.layoutSelectionBadge.scaleX = 1f
                    h.binding.layoutSelectionBadge.scaleY = 1f
                }
            } else {
                h.binding.cardGalleryMedia.strokeWidth = 0
                h.binding.cardGalleryMedia.setCardBackgroundColor(Color.TRANSPARENT)
                h.binding.layoutSelectionBadge.setBackgroundResource(R.drawable.bg_gallery_check_idle)
                h.binding.layoutSelectionBadge.backgroundTintList = null
                h.binding.tvSelectionIndex.text = ""

                if (animate) {
                    h.binding.ivGalleryThumbnail.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(160)
                        .setInterpolator(FastOutSlowInInterpolator())
                        .start()
                } else {
                    h.binding.ivGalleryThumbnail.scaleX = 1f
                    h.binding.ivGalleryThumbnail.scaleY = 1f
                }
            }
        }

        override fun getItemCount() = items.size
    }

    sealed class FileListItem {
        data class Header(val title: String) : FileListItem()
        data class Item(val item: SharedAttachmentItem) : FileListItem()
    }

    private class PersonFilesAdapter(
        private val items: List<FileListItem>,
        private val onItemClick: (SharedAttachmentItem) -> Unit,
        private val onSelectionChanged: (Boolean, Int) -> Unit
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        companion object {
            const val TYPE_HEADER = 0
            const val TYPE_ITEM = 1
            const val PAYLOAD_SELECTION = "SELECTION_CHANGE"
        }

        var isSelectionMode: Boolean = false
            private set
        private val selectedIds = LinkedHashSet<String>()

        fun getSelectableCount(): Int = items.count { it is FileListItem.Item }

        fun getSelectedItems(): List<SharedAttachmentItem> =
            items.mapNotNull { (it as? FileListItem.Item)?.item }.filter { selectedIds.contains(it.uniqueId) }

        fun enterSelectionModeEmpty() {
            if (!isSelectionMode) {
                isSelectionMode = true
                selectedIds.clear()
                notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
                onSelectionChanged(true, 0)
            }
        }

        fun toggleSelectAll() {
            val allIds = items.mapNotNull { (it as? FileListItem.Item)?.item?.uniqueId }
            if (allIds.isEmpty()) return
            isSelectionMode = true
            if (selectedIds.size >= allIds.size) {
                selectedIds.clear()
            } else {
                selectedIds.clear()
                selectedIds.addAll(allIds)
            }
            notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
            onSelectionChanged(true, selectedIds.size)
        }

        fun clearSelection() {
            if (!isSelectionMode && selectedIds.isEmpty()) return
            isSelectionMode = false
            selectedIds.clear()
            notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
        }

        private fun toggleItem(uniqueId: String, position: Int) {
            if (selectedIds.contains(uniqueId)) {
                selectedIds.remove(uniqueId)
            } else {
                selectedIds.add(uniqueId)
            }
            if (selectedIds.isEmpty()) {
                isSelectionMode = false
                notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
                onSelectionChanged(false, 0)
            } else {
                notifyItemChanged(position, PAYLOAD_SELECTION)
                onSelectionChanged(true, selectedIds.size)
            }
        }

        private fun enterWithItem(uniqueId: String) {
            isSelectionMode = true
            selectedIds.clear()
            selectedIds.add(uniqueId)
            notifyItemRangeChanged(0, items.size, PAYLOAD_SELECTION)
            onSelectionChanged(true, selectedIds.size)
        }

        override fun getItemViewType(position: Int): Int {
            return when (items[position]) {
                is FileListItem.Header -> TYPE_HEADER
                is FileListItem.Item -> TYPE_ITEM
            }
        }

        class HeaderViewHolder(val binding: ItemPersonDateHeaderBinding) : RecyclerView.ViewHolder(binding.root)
        class ItemViewHolder(val binding: ItemPersonFileRowBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return if (viewType == TYPE_HEADER) {
                HeaderViewHolder(ItemPersonDateHeaderBinding.inflate(inflater, parent, false))
            } else {
                ItemViewHolder(ItemPersonFileRowBinding.inflate(inflater, parent, false))
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
            if (payloads.contains(PAYLOAD_SELECTION) && holder is ItemViewHolder) {
                val entry = items[position] as? FileListItem.Item ?: return
                applySelectionState(holder, entry.item, animate = true)
                return
            }
            super.onBindViewHolder(holder, position, payloads)
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val item = items[position]) {
                is FileListItem.Header -> {
                    (holder as HeaderViewHolder).binding.tvDateTitle.text = item.title
                }
                is FileListItem.Item -> {
                    val h = holder as ItemViewHolder
                    val attachment = item.item
                    val msg = attachment.msg
                    var resolvedName = msg.fileName?.ifEmpty { null }
                        ?: msg.imagePath?.let { File(it).name }
                        ?: "Документ"

                    if (resolvedName.startsWith("content://") || resolvedName.contains("%2F")) {
                        resolvedName = try {
                            val dec = Uri.decode(resolvedName)
                            File(dec).name
                        } catch (_: Exception) { "Документ" }
                    }

                    h.binding.tvFileName.text = resolvedName

                    val filePath = msg.imagePath ?: ""
                    val sizeBytes = if (msg.fileSize > 0) msg.fileSize else (if (filePath.isNotEmpty()) {
                        val (_, f) = parseAvatarModelAndFile(filePath)
                        f?.length() ?: 0L
                    } else 0L)
                    h.binding.tvFileSize.text = ChatAdapter.formatFileSize(sizeBytes)

                    applySelectionState(h, attachment, animate = false)

                    h.itemView.setOnClickListener {
                        val pos = h.bindingAdapterPosition
                        if (pos != RecyclerView.NO_POSITION) {
                            if (isSelectionMode) {
                                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                toggleItem(attachment.uniqueId, pos)
                            } else {
                                onItemClick(attachment)
                            }
                        }
                    }

                    h.itemView.setOnLongClickListener {
                        if (!isSelectionMode) {
                            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            enterWithItem(attachment.uniqueId)
                        } else {
                            val pos = h.bindingAdapterPosition
                            if (pos != RecyclerView.NO_POSITION) {
                                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                toggleItem(attachment.uniqueId, pos)
                            }
                        }
                        true
                    }
                }
            }
        }

        private fun applySelectionState(h: ItemViewHolder, item: SharedAttachmentItem, animate: Boolean) {
            val context = h.itemView.context
            val density = context.resources.displayMetrics.density
            val accentColor = ColorAccentManager.getCurrentAccentColor(context)
            val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
            val isSelected = isSelectionMode && selectedIds.contains(item.uniqueId)

            h.binding.ivFileSelectionCheck.animate().cancel()
            h.binding.flFileSelectionBadge.animate().cancel()

            if (!isSelectionMode) {
                h.binding.cardFileRow.strokeWidth = 0
                h.binding.cardFileRow.setCardBackgroundColor(ContextCompat.getColor(context, R.color.prime_base))
                h.binding.flFileSelectionBadge.visibility = View.GONE
                h.binding.ivFileOpenIcon.visibility = View.VISIBLE
                h.itemView.scaleX = 1f
                h.itemView.scaleY = 1f
                return
            }

            h.binding.ivFileOpenIcon.visibility = View.GONE
            if (h.binding.flFileSelectionBadge.visibility != View.VISIBLE) {
                h.binding.flFileSelectionBadge.visibility = View.VISIBLE
                if (animate) {
                    h.binding.flFileSelectionBadge.scaleX = 0.55f
                    h.binding.flFileSelectionBadge.scaleY = 0.55f
                    h.binding.flFileSelectionBadge.alpha = 0f
                    h.binding.flFileSelectionBadge.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .alpha(1f)
                        .setDuration(180)
                        .setInterpolator(OvershootInterpolator(1.5f))
                        .start()
                } else {
                    h.binding.flFileSelectionBadge.scaleX = 1f
                    h.binding.flFileSelectionBadge.scaleY = 1f
                    h.binding.flFileSelectionBadge.alpha = 1f
                }
            }

            if (isSelected) {
                h.binding.cardFileRow.strokeWidth = (2 * density).toInt()
                h.binding.cardFileRow.strokeColor = accentColor
                h.binding.cardFileRow.setCardBackgroundColor(ColorUtils.setAlphaComponent(accentColor, 36))
                h.binding.ivFileSelectionCheck.setBackgroundResource(R.drawable.bg_circular_mode_active)
                h.binding.ivFileSelectionCheck.backgroundTintList = ColorStateList.valueOf(accentColor)
                h.binding.ivFileSelectionCheck.setImageResource(R.drawable.ic_done)
                h.binding.ivFileSelectionCheck.imageTintList = ColorStateList.valueOf(onAccent)
                h.binding.ivFileSelectionCheck.alpha = 1f
                if (animate) {
                    h.binding.ivFileSelectionCheck.scaleX = 0.65f
                    h.binding.ivFileSelectionCheck.scaleY = 0.65f
                    h.binding.ivFileSelectionCheck.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(190)
                        .setInterpolator(OvershootInterpolator(1.8f))
                        .start()
                    h.itemView.scaleX = 0.98f
                    h.itemView.scaleY = 0.98f
                    h.itemView.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(FastOutSlowInInterpolator()).start()
                }
            } else {
                h.binding.cardFileRow.strokeWidth = 0
                h.binding.cardFileRow.setCardBackgroundColor(ContextCompat.getColor(context, R.color.prime_base))
                h.binding.ivFileSelectionCheck.setBackgroundResource(R.drawable.bg_circular_mode_idle)
                h.binding.ivFileSelectionCheck.backgroundTintList = null
                h.binding.ivFileSelectionCheck.setImageDrawable(null)
                h.binding.ivFileSelectionCheck.alpha = 0.65f
                h.binding.ivFileSelectionCheck.scaleX = 1f
                h.binding.ivFileSelectionCheck.scaleY = 1f
            }
        }

        override fun getItemCount() = items.size
    }
}
