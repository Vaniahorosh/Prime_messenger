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
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.view.animation.OvershootInterpolator
import android.webkit.MimeTypeMap
import android.widget.TextView
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.TooltipCompat
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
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
    private var lastBioText: String? = null
    private var lastUsernameText: String? = null

    private var currentTabIndex: Int = 0
    private var activeHistoryKey: String = ""
    private var bottomSystemInset: Int = 0
    private var baseScrollBottomPadding: Int = 0
    private var isSelectionBarVisible: Boolean = false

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
                "com.messenger.prime.AVATAR_UPDATED", "com.messenger.prime.AVATAR_CHANGED", "com.messenger.prime.NAME_CHANGED" -> {
                    setupHeaderUi()
                }
                "com.messenger.prime.COVER_CHANGED" -> {
                    updateHeaderCover()
                }
                "com.messenger.prime.CHAT_DELETED" -> {
                    val delAddr = intent.getStringExtra("EXTRA_ADDRESS")
                    val delName = intent.getStringExtra("EXTRA_NAME")
                    val delLogin = intent.getStringExtra("EXTRA_LOGIN")
                    val hasSpecificTarget = !delAddr.isNullOrEmpty() || !delName.isNullOrEmpty() || !delLogin.isNullOrEmpty()
                    val isThisChat = !hasSpecificTarget ||
                        (!deviceAddress.isNullOrEmpty() && (deviceAddress.equals(delAddr, ignoreCase = true) || deviceAddress.equals(delName, ignoreCase = true))) ||
                        targetUsername.equals(delName, ignoreCase = true) ||
                        targetUsername.equals(delLogin, ignoreCase = true) ||
                        targetUsername.equals(delAddr, ignoreCase = true)
                    if (isThisChat) {
                        PrimeNotification.show(this@PersonInformationActivity, "Чат удален")
                        supportFinishAfterTransition()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)

        val config = resources.configuration
        val isFoldableOrTablet = config.smallestScreenWidthDp >= 600
        if (isFoldableOrTablet) {
            val density = resources.displayMetrics.density
            val targetWidth = (380 * density).toInt()
            window.setLayout(targetWidth, ViewGroup.LayoutParams.MATCH_PARENT)
            window.setGravity(Gravity.START or Gravity.TOP)
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window.setDimAmount(0.25f)
        }

        val isDark = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        setupEdgeToEdge(isDarkIcons = !isDark)

        binding = ActivityPersonInformationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        targetUsername = intent.getStringExtra("EXTRA_CHAT_NAME") ?: "Пользователь"
        deviceAddress = intent.getStringExtra("EXTRA_DEVICE_ADDRESS")
        avatarUriStr = intent.getStringExtra("EXTRA_AVATAR_URI")
        isOnline = intent.getBooleanExtra("EXTRA_IS_ONLINE", false)
        isNotes = intent.getBooleanExtra("EXTRA_IS_NOTES", false) || targetUsername.equals("Заметки", ignoreCase = true)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val density = resources.displayMetrics.density
            val extraPadding = (12 * density).toInt()
            val topInset = if (systemBars.top > 0) systemBars.top else (24 * density).toInt()

            binding.root.setPadding(cutout.left, 0, cutout.right, 0)

            binding.layoutWithPhoto.setPadding(
                binding.layoutWithPhoto.paddingLeft,
                maxOf(topInset, cutout.top) + extraPadding,
                binding.layoutWithPhoto.paddingRight,
                extraPadding
            )

            val notesToolbarExtra = if (isNotes) (16 * density).toInt() else 0
            val toolbarTopPadding = maxOf(topInset, cutout.top) + notesToolbarExtra
            bottomSystemInset = maxOf(systemBars.bottom, cutout.bottom)
            baseScrollBottomPadding = if (isSelectionBarVisible) {
                bottomSystemInset + (88 * density).toInt()
            } else {
                bottomSystemInset
            }

            if (isNotes) {
                val contentTopPadding = toolbarTopPadding + (68 * density).toInt()
                binding.nestedScrollView.setPadding(
                    binding.nestedScrollView.paddingLeft,
                    contentTopPadding,
                    binding.nestedScrollView.paddingRight,
                    baseScrollBottomPadding
                )
            } else {
                binding.nestedScrollView.setPadding(
                    binding.nestedScrollView.paddingLeft,
                    binding.nestedScrollView.paddingTop,
                    binding.nestedScrollView.paddingRight,
                    baseScrollBottomPadding
                )
            }

            val selectionLp = binding.layoutPersonSelectionBar.layoutParams as? ViewGroup.MarginLayoutParams
            if (selectionLp != null) {
                val targetBottomMargin = bottomSystemInset + (14 * density).toInt()
                if (selectionLp.bottomMargin != targetBottomMargin) {
                    selectionLp.bottomMargin = targetBottomMargin
                    binding.layoutPersonSelectionBar.layoutParams = selectionLp
                }
            }

            val lp = binding.blurStickyToolbar.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null && lp.topMargin != 0) {
                lp.topMargin = 0
                binding.blurStickyToolbar.layoutParams = lp
            }
            binding.blurStickyToolbar.setPadding(0, toolbarTopPadding, 0, (if (isNotes) 8 * density else 0).toInt())

            insets
        }

        onBackPressedDispatcher.addCallback(this, selectionBackCallback)

        // PrimePredictiveBack is now attached centrally in PrimeApplication

        val filter = IntentFilter().apply {
            addAction("com.messenger.prime.STATUS_UPDATED")
            addAction("com.messenger.prime.AVATAR_UPDATED")
            addAction("com.messenger.prime.CHAT_DELETED")
            addAction("com.messenger.prime.AVATAR_CHANGED")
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
        PrimeTransitions.protectHorizontalScrollViews(binding.root as android.view.ViewGroup)
        PrimeMusicManager.addListener(playerListener)
        loadSharedMediaAndFiles()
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
        if (::binding.isInitialized) {
            ColorAccentManager.tintViewTree(binding.root, ColorAccentManager.getCurrentAccentColor(this))
        }
        setupHeaderUi()
        updateLiveStatus()
        liveStatusHandler.removeCallbacks(liveStatusRunnable)
        liveStatusHandler.post(liveStatusRunnable)
    }

    override fun onPause() {
        super.onPause()
        liveStatusHandler.removeCallbacks(liveStatusRunnable)
    }

    override fun onDestroy() {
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
                binding.rvSharedMusic.adapter?.notifyDataSetChanged()
            }
        }

        override fun onPlaybackStateChanged(isPlaying: Boolean) {
            runOnUiThread {
                binding.rvSharedMusic.adapter?.notifyDataSetChanged()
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
            .addTransition(android.transition.ChangeBounds())
        transitionSet.duration = 200L
        transitionSet.interpolator = FastOutSlowInInterpolator()
        android.transition.TransitionManager.beginDelayedTransition(binding.cardSharedContent as ViewGroup, transitionSet)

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

    private fun setupStickyBlurToolbar(darkTheme: Boolean) {
        val config = resources.configuration
        val isTablet = config.smallestScreenWidthDp >= 600
        val isEmbedded = try {
            androidx.window.embedding.ActivityEmbeddingController.getInstance(this).isActivityEmbedded(this)
        } catch (_: Throwable) {
            false
        }
        val isTabletOrFoldable = isTablet || isEmbedded

        if (isTabletOrFoldable) {
            binding.blurStickyToolbar.visibility = View.GONE
            return
        }

        fun getActualTopInset(): Int {
            val rootInsets = ViewCompat.getRootWindowInsets(window.decorView)
            val topFromInsets = rootInsets?.getInsets(WindowInsetsCompat.Type.statusBars())?.top ?: 0
            return if (topFromInsets > 0) topFromInsets else getStatusBarHeight()
        }

        fun updateToolbarPadding() {
            val topInset = getActualTopInset()
            val density = resources.displayMetrics.density
            val notesToolbarExtra = if (isNotes) (16 * density).toInt() else 0
            val lp = binding.blurStickyToolbar.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null && lp.topMargin != 0) {
                lp.topMargin = 0
                binding.blurStickyToolbar.layoutParams = lp
            }
            binding.blurStickyToolbar.setPadding(0, topInset + notesToolbarExtra, 0, (if (isNotes) 8 * density else 0).toInt())
        }

        updateToolbarPadding()

        ViewCompat.setOnApplyWindowInsetsListener(binding.blurStickyToolbar) { _, insets ->
            updateToolbarPadding()
            insets
        }
        binding.blurStickyToolbar.post {
            updateToolbarPadding()
        }

        val overlayColor = getDefaultBlurOverlayColor(this)
        val targetRootView = (binding.personInfoRoot as? ViewGroup)
            ?: (window.decorView.findViewById<ViewGroup>(android.R.id.content))
            ?: (window.decorView as ViewGroup)

        binding.blurStickyToolbar.setupBlur(
            rootView = targetRootView,
            blurRadius = 18f,
            tintColor = overlayColor,
            frameClearDrawable = window.decorView.background
        )

        binding.btnStickyBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        if (isNotes) {
            binding.headerStaticBlock.visibility = View.GONE
            binding.blurStickyToolbar.visibility = View.VISIBLE
            binding.blurStickyToolbar.alpha = 1f
            binding.tvStickyName.text = "Заметки"
            binding.tvStickyStatus.text = "Собранные медиафайлы"
            binding.tvStickyStatus.setTextColor(ContextCompat.getColor(this, R.color.prime_brand))
            return
        }

        updateStickyHeaderData()

        binding.nestedScrollView.setOnScrollChangeListener(androidx.core.widget.NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, _ ->
            val photoCard = binding.photoCard
            if (!photoCard.isAttachedToWindow) return@OnScrollChangeListener

            val shouldShow = hasAnySharedMedia && (scrollY > 250)

            if (shouldShow != isToolbarVisible) {
                isToolbarVisible = shouldShow
                binding.blurStickyToolbar.animate().cancel()
                if (shouldShow) {
                    binding.blurStickyToolbar.visibility = View.VISIBLE
                    binding.blurStickyToolbar.animate().alpha(1f).setDuration(200).setListener(null).start()
                } else {
                    binding.blurStickyToolbar.animate().alpha(0f).setDuration(180).setListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            if (!isToolbarVisible) {
                                binding.blurStickyToolbar.visibility = View.GONE
                            }
                        }
                    }).start()
                }
            }
        })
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
        binding.tvStickyName.text = binding.tvUserNameWP.text
        binding.tvStickyStatus.animateSlideDownText(binding.tvStatusWP.text)
        val isGreen = binding.tvStatusWP.currentTextColor == ContextCompat.getColor(this, R.color.prime_success)
        binding.tvStickyStatus.setTextColor(
            if (isGreen) ContextCompat.getColor(this, R.color.prime_success)
            else ContextCompat.getColor(this, R.color.prime_text_secondary)
        )
    }

    private fun setupThemeAndBackground() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val themePref = sharedPrefs.getString("app_theme", "system") ?: "system"
        val darkTheme = when (themePref) {
            "dark" -> true
            "light" -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }

        binding.nestedScrollView.setBackgroundColor(ContextCompat.getColor(this, R.color.prime_base))
        if (isNotes) {
            binding.composeHeaderBackground.visibility = View.GONE
            binding.vProfileSheetBackground?.visibility = View.GONE
        } else {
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
                if (item.isNotBlank() && !list.contains(item)) {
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
            binding.photoCard.addBounceTouchEffect()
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
        val targetRootView = (binding.personInfoRoot as? ViewGroup)
            ?: (window.decorView.findViewById<ViewGroup>(android.R.id.content))
            ?: (window.decorView as ViewGroup)

        binding.layoutPersonSelectionBar.setupBlur(
            rootView = targetRootView,
            blurRadius = 20f,
            tintColor = overlayColor,
            frameClearDrawable = window.decorView.background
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

        TooltipCompat.setTooltipText(binding.btnSectionSelect, "Выбрать вложения")
        TooltipCompat.setTooltipText(binding.btnSelectionCancel, "Отменить выбор")
        TooltipCompat.setTooltipText(binding.btnSelectionSelectAll, "Выбрать всё")
        TooltipCompat.setTooltipText(binding.btnSelectionForward, "Переслать")
        TooltipCompat.setTooltipText(binding.btnSelectionShare, "Поделиться")
        TooltipCompat.setTooltipText(binding.btnSelectionDelete, "Удалить")

        binding.btnSectionSelect.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            toggleTabSelectionModeFromHeader()
        }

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
            binding.blurStickyToolbar.visibility = View.VISIBLE
            binding.blurStickyToolbar.alpha = 1f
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
        binding.tvUserNameWP.text = AvatarManager.formatNameWithDesktopIcon(this, cleanName, isDesktop, accentColor)

        updateProfileInfoFields()
        setupAvatarCardSwipe()
        updateHeaderPhoto()
        updateHeaderCover()
        updateStickyHeaderData()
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

    private fun updateHeaderPhoto() {
        val history = getCombinedContactAvatarHistory()
        val defaultAvatarDrawable = {
            createLetterAvatarDrawable(
                this,
                targetUsername.ifEmpty { "Prime" },
                14f * resources.displayMetrics.density,
                (240 * resources.displayMetrics.density).toInt()
            )
        }

        if (history.isEmpty()) {
            val letterKey = "LETTER|$targetUsername"
            if (lastHeaderPhotoKey != letterKey || binding.ivPhotoCard.drawable == null) {
                lastHeaderPhotoKey = letterKey
                binding.ivPhotoCard.setImageDrawable(defaultAvatarDrawable())
            }
            animateAvatarCounterBadge(binding.tvAvatarCounter, 0, 0)
            avatarUriStr = null
            return
        }

        if (currentAvatarIndex !in history.indices) {
            currentAvatarIndex = 0
        }

        val uriStr = history[currentAvatarIndex]
        avatarUriStr = uriStr

        animateAvatarCounterBadge(binding.tvAvatarCounter, currentAvatarIndex, history.size)

        val radiusPx = (14 * resources.displayMetrics.density).toInt()
        try {
            val (model, file) = parseAvatarModelAndFile(uriStr)
            if (model != null && (file == null || file.exists())) {
                val photoKey = if (file != null && file.exists()) "${file.absolutePath}_${file.lastModified()}" else uriStr
                if (lastHeaderPhotoKey == photoKey && binding.ivPhotoCard.drawable != null) {
                    return
                }
                lastHeaderPhotoKey = photoKey
                val signatureKey = ObjectKey(photoKey)
                val isGif = uriStr.lowercase().contains(".gif")
                val existingDrawable = binding.ivPhotoCard.drawable
                val fallbackDrawable = defaultAvatarDrawable()

                if (isGif) {
                    val req = Glide.with(this)
                        .asGif()
                        .load(model)
                        .centerCrop()
                        .signature(signatureKey)
                        .placeholder(existingDrawable ?: fallbackDrawable)
                        .error(fallbackDrawable)
                    if (existingDrawable == null) {
                        req.transition(DrawableTransitionOptions.withCrossFade(200)).into(binding.ivPhotoCard)
                    } else {
                        req.dontAnimate().into(binding.ivPhotoCard)
                    }
                } else {
                    val req = Glide.with(this)
                        .load(model)
                        .transform(CenterCrop(), RoundedCorners(radiusPx))
                        .signature(signatureKey)
                        .placeholder(existingDrawable ?: fallbackDrawable)
                        .error(fallbackDrawable)
                    if (existingDrawable == null) {
                        req.transition(DrawableTransitionOptions.withCrossFade(200)).into(binding.ivPhotoCard)
                    } else {
                        req.dontAnimate().into(binding.ivPhotoCard)
                    }
                }
            } else {
                val letterKey = "LETTER|$targetUsername"
                if (lastHeaderPhotoKey != letterKey || binding.ivPhotoCard.drawable == null) {
                    lastHeaderPhotoKey = letterKey
                    binding.ivPhotoCard.setImageDrawable(defaultAvatarDrawable())
                }
            }
        } catch (_: Exception) {
            lastHeaderPhotoKey = null
            binding.ivPhotoCard.setImageDrawable(defaultAvatarDrawable())
        }
    }

    private fun setupAvatarCardSwipe() {
        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                return true
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null) return false
                val diffX = e2.x - e1.x
                val diffY = e2.y - e1.y
                if (Math.abs(diffX) > Math.abs(diffY) && Math.abs(diffX) > 60 && Math.abs(velocityX) > 100) {
                    val history = getCombinedContactAvatarHistory()
                    if (history.size > 1) {
                        val isRightToLeft = diffX < 0
                        if (isRightToLeft) {
                            currentAvatarIndex = (currentAvatarIndex + 1) % history.size
                        } else {
                            currentAvatarIndex = if (currentAvatarIndex - 1 < 0) history.size - 1 else currentAvatarIndex - 1
                        }
                        animateAvatarCardSlide(binding.ivPhotoCard, isRightToLeft) {
                            updateHeaderPhoto()
                        }
                        return true
                    }
                }
                return false
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                openAvatarInMediaPlayer()
                return true
            }
        })

        binding.photoCard.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
        }
    }

    private fun animateAvatarCardSlide(view: View, isRightToLeft: Boolean, onHalfWay: () -> Unit) {
        val width = if (view.width > 0) view.width.toFloat() else (200f * resources.displayMetrics.density)
        val exitX = if (isRightToLeft) -width else width
        val enterX = if (isRightToLeft) width else -width

        view.animate()
            .translationX(exitX)
            .alpha(0.2f)
            .setDuration(140)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .withEndAction {
                onHalfWay()
                view.translationX = enterX
                view.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(180)
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .start()
            }
            .start()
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
            binding.blurStickyToolbar.visibility = View.VISIBLE
            binding.blurStickyToolbar.alpha = 1f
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

        binding.tvStatusWP.animateSlideDownText(statusText)
        binding.tvStatusWP.setTextColor(
            if (isConnected) ContextCompat.getColor(this, R.color.prime_success)
            else ContextCompat.getColor(this, R.color.prime_text_secondary)
        )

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
    }

    private fun setupLeftColumnButtons() {
        binding.photoCard.addBounceTouchEffect()
        binding.btnViewPhoto.addBounceTouchEffect()
        binding.btnReaderMode.addBounceTouchEffect()
        binding.btnDeleteChat.addBounceTouchEffect()

        // Apply dynamic M3E shapes and pop-in animation to left column buttons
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

        for ((index, btn) in leftButtons.withIndex()) {
            btn.tag = "do_not_tint"
            btn.backgroundTintList = null
            btn.outlineProvider = null
            btn.clipToOutline = false
            btn.elevation = 0f
            btn.background = com.messenger.prime.shapes.M3EDrawable(
                shape = shapes.random(),
                color = btnBgColor
            )
            if (btn == binding.btnDeleteChat) {
                btn.iconTint = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.prime_danger))
            } else {
                btn.iconTint = ColorStateList.valueOf(iconColor)
            }

            btn.scaleX = 0.5f
            btn.scaleY = 0.5f
            btn.alpha = 0f
            btn.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(350)
                .setStartDelay((index % 4) * 40L)
                .setInterpolator(android.view.animation.OvershootInterpolator(1.2f))
                .start()
        }

        // 1. Назад
        binding.btnBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        // 2. Просмотр фото
        binding.btnViewPhoto.setOnClickListener {
            openAvatarInMediaPlayer()
        }

        val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val isReaderMode = sp.getBoolean("reader_mode_${deviceAddress ?: targetUsername}", false)
        if (isReaderMode) {
            binding.tvReaderModeLabel?.text = "Выкл. читателя"
            binding.btnReaderMode.setIconResource(R.drawable.ic_close)
        } else {
            binding.tvReaderModeLabel?.text = "Читатель"
            binding.btnReaderMode.setIconResource(R.drawable.ic_book)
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
                binding.btnReaderMode.setIconResource(R.drawable.ic_close)
                PrimeNotification.show(this, "Включен режим читателя")
            } else {
                binding.tvReaderModeLabel?.text = "Читатель"
                binding.btnReaderMode.setIconResource(R.drawable.ic_book)
                PrimeNotification.show(this, "Режим читателя отключен")
            }
            updateLiveStatus()
        }

        // 4. Удалить чат
        binding.btnDeleteChat.setOnClickListener {
            showBlurDeleteChatDialog()
        }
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
        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val currentUser = sp.getString("current_user", "") ?: ""
        val myName = AvatarManager.getMyDisplayName(this)
        val deletionPayload = "DELETE_CHAT:login=$currentUser;name=$myName"
        val payloadBytes = deletionPayload.toByteArray(Charsets.UTF_8)

        try {
            val sentViaHolder = BluetoothSocketHolder.sendPacket(targetAddr, targetUsername, 8.toByte(), payloadBytes)
            if (!sentViaHolder && targetAddr.isNotEmpty()) {
                BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 8.toByte(), payloadBytes)
            } else if (targetAddr.isNotEmpty() && !BluetoothConnectionManager.getInstance().isConnected(targetAddr) && targetUsername.isNotEmpty()) {
                BluetoothConnectionManager.getInstance().sendPacket(targetUsername, 8.toByte(), payloadBytes)
            }
            val isDesktop = targetAddr.equals("PrimeDesktop", ignoreCase = true) ||
                AvatarManager.isDesktopContact(this, targetUsername, deviceAddress)
            if (isDesktop) {
                PrimeCompanionServer.broadcastPacket(8.toByte(), payloadBytes)
            }
        } catch (_: Exception) {}

        Handler(Looper.getMainLooper()).postDelayed({
            finalizeChatDeletion()
        }, 300)
    }

    @SuppressLint("MissingPermission")
    private fun finalizeChatDeletion() {
        val targetAddr = deviceAddress ?: targetUsername

        // Ensure MAC is blocked and background reconnects are fully cancelled
        try {
            BluetoothConnectionManager.getInstance().blockMacAddress(targetAddr, 0, "Chat deleted")
            deviceAddress?.let {
                if (it.isNotEmpty()) BluetoothConnectionManager.getInstance().blockMacAddress(it, 0, "Chat deleted")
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
            PrimeBluetoothService.cancelReconnect(this, targetAddr)
            PrimeBluetoothService.cancelReconnect(this, targetUsername)
        } catch (_: Exception) {}

        // 2. Unbond / remove bond from Bluetooth adapter
        DeviceBindingManager.unbindDeviceSecurely(this, targetUsername, deviceAddress)

        // 3. Complete cleanup of history, avatars, files, and SharedPreferences keys
        AvatarManager.clearContactAvatar(this, targetUsername, targetUsername, deviceAddress)
        ChatHistoryManager.deleteHistoryCompletely(this, targetUsername, deviceAddress)
        PrimeNotification.cancelNotificationForUser(this, targetUsername, deviceAddress)

        val chatDeletedIntent = Intent("com.messenger.prime.CHAT_DELETED").apply {
            `package` = packageName
            if (!deviceAddress.isNullOrEmpty()) putExtra("EXTRA_ADDRESS", deviceAddress)
            putExtra("EXTRA_NAME", targetUsername)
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
        Executors.newSingleThreadExecutor().execute {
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
                        val subMsg = ChatMessage(msg.text, msg.time, msg.senderLogin, msg.isOutgoing, null, msg.timestamp, it.path, msg.messageId)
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
                    val isVoice = msg.messageType == ChatMessage.MessageType.VOICE || pathOrName.contains("/voices/") || pathOrName.contains("voice_")
                    val isVid = !isVoice && (msg.isVideo || pathOrName.endsWith(".mp4") || pathOrName.endsWith(".mkv") || pathOrName.endsWith(".3gp") || pathOrName.endsWith(".webm") || pathOrName.endsWith(".mov") || pathOrName.endsWith(".avi"))
                    val isImg = !isVoice && (msg.messageType == ChatMessage.MessageType.IMAGE || (!msg.imagePath.isNullOrEmpty() && !msg.isFile) || msg.imageBitmap != null)
                    val isGif = !isVoice && pathOrName.endsWith(".gif")
                    val isMusic = !isVoice && (msg.messageType == ChatMessage.MessageType.MUSIC || pathOrName.endsWith(".mp3") || pathOrName.endsWith(".m4a") || pathOrName.endsWith(".aac") || pathOrName.endsWith(".wav") || pathOrName.endsWith(".ogg") || pathOrName.endsWith(".flac"))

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

                if (finalMediaCount == 0) {
                    mediaAdapter = null
                    binding.rvSharedMedia.adapter = null
                    binding.rvSharedMedia.visibility = View.GONE
                } else {
                    val adapter = PersonMediaAdapter(
                        items = mediaAdapterItems,
                        onItemClick = { clickedItem ->
                            val initialIdx = mediaClickList.indexOf(clickedItem.msg).coerceAtLeast(0)
                            ChatAdapter.showFullScreenMedia(this, null, clickedItem.msg, mediaClickList, initialIdx)
                        },
                        onSelectionChanged = { isSelMode, count ->
                            if (currentTabIndex == 0) onActiveTabSelectionChanged(isSelMode, count)
                        }
                    )
                    mediaAdapter = adapter
                    val gridManager = GridLayoutManager(this, 3)
                    gridManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                        override fun getSpanSize(position: Int): Int {
                            return if (adapter.getItemViewType(position) == PersonMediaAdapter.TYPE_HEADER) 3 else 1
                        }
                    }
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
                            val initialIdx = gifClickList.indexOf(clickedItem.msg).coerceAtLeast(0)
                            ChatAdapter.showFullScreenMedia(this, null, clickedItem.msg, gifClickList, initialIdx)
                        },
                        onSelectionChanged = { isSelMode, count ->
                            if (currentTabIndex == 2) onActiveTabSelectionChanged(isSelMode, count)
                        }
                    )
                    gifsAdapter = adapter
                    val gridManager = GridLayoutManager(this, 3)
                    gridManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                        override fun getSpanSize(position: Int): Int {
                            return if (adapter.getItemViewType(position) == PersonMediaAdapter.TYPE_HEADER) 3 else 1
                        }
                    }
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
                            PrimeMusicManager.playTrack(this, track, allTracks)
                        },
                        onSelectionChanged = { isSelMode, count ->
                            if (currentTabIndex == 3) onActiveTabSelectionChanged(isSelMode, count)
                        }
                    )
                    musicAdapter = adapter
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
                binding.nestedScrollView.setPadding(
                    binding.nestedScrollView.paddingLeft,
                    binding.nestedScrollView.paddingTop,
                    binding.nestedScrollView.paddingRight,
                    bottomSystemInset
                )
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

        val hasItems = selectedCount > 0
        val actionAlpha = if (hasItems) 1.0f else 0.35f
        val actionButtons = listOf(
            binding.btnSelectionPlay,
            binding.btnSelectionSave,
            binding.btnSelectionForward,
            binding.btnSelectionShare,
            binding.btnSelectionDelete
        )
        for (btn in actionButtons) {
            btn.isEnabled = hasItems
            btn.animate().alpha(actionAlpha).setDuration(140).start()
        }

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
            binding.layoutPersonSelectionBar.animate()
                .translationY(0f)
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(200)
                .setInterpolator(FastOutSlowInInterpolator())
                .start()

            binding.nestedScrollView.setPadding(
                binding.nestedScrollView.paddingLeft,
                binding.nestedScrollView.paddingTop,
                binding.nestedScrollView.paddingRight,
                bottomSystemInset + (88 * density).toInt()
            )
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
        PrimeMusicManager.playTrack(this, tracks.first(), tracks)
        PrimeNotification.show(this, "Воспроизведение выбранных треков (${tracks.size})")
        clearCurrentSelection()
    }

    private fun saveSelectedItemsForCurrentTab() {
        val selected = getSelectedItemsForCurrentTab()
        if (selected.isEmpty()) return

        val tabAtStart = currentTabIndex
        Executors.newSingleThreadExecutor().execute {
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
        val historyKeys = resolveCandidateHistoryKeys()
        val primaryHistoryKey = historyKeys.firstOrNull()
            ?: if (!deviceAddress.isNullOrEmpty()) deviceAddress!! else targetUsername
        val targetAddr = deviceAddress ?: targetUsername

        Executors.newSingleThreadExecutor().execute {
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
                        h.binding.tvVideoDuration.text = msg.videoDuration?.ifEmpty { "00:00" } ?: "00:00"

                        if (!path.isNullOrEmpty()) {
                            val (model, file) = parseAvatarModelAndFile(path)
                            val sigKey = ObjectKey(if (file != null && file.exists()) file.lastModified() else System.currentTimeMillis())
                            Glide.with(h.itemView.context)
                                .asBitmap()
                                .load(model)
                                .centerCrop()
                                .signature(sigKey)
                                .placeholder(R.drawable.ic_video)
                                .error(R.drawable.ic_video)
                                .into(h.binding.ivGalleryThumbnail)
                        } else {
                            h.binding.ivGalleryThumbnail.setImageResource(R.drawable.ic_video)
                        }
                    } else {
                        h.binding.layoutVideoBadge.visibility = View.GONE

                        if (!path.isNullOrEmpty()) {
                            val isGif = path.lowercase(Locale.US).contains(".gif")
                            val (model, file) = parseAvatarModelAndFile(path)
                            val sigKey = ObjectKey(if (file != null && file.exists()) file.lastModified() else System.currentTimeMillis())

                            if (isGif && model != null) {
                                Glide.with(h.itemView.context)
                                    .asGif()
                                    .load(model)
                                    .centerCrop()
                                    .signature(sigKey)
                                    .placeholder(R.drawable.ic_photo)
                                    .error(R.drawable.ic_photo)
                                    .into(h.binding.ivGalleryThumbnail)
                            } else {
                                ChatAdapter.loadMediaImageIntoView(h.itemView.context, path, h.binding.ivGalleryThumbnail)
                            }
                        } else if (msg.imageBitmap != null) {
                            h.binding.ivGalleryThumbnail.setImageBitmap(msg.imageBitmap)
                        } else {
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
