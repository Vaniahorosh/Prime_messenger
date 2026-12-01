package com.messenger.prime

import android.annotation.SuppressLint
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.HapticFeedbackConstants
import android.view.animation.PathInterpolator
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.signature.ObjectKey
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import eightbitlab.com.blurview.BlurView
import jp.wasabeef.glide.transformations.BlurTransformation
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

@OptIn(UnstableApi::class)
class MediaPlayerActivity : AppCompatActivity() {

    companion object {
        var sharedMediaList: List<ChatMessage>? = null
        var sharedStartIndex: Int = 0

        @JvmStatic
        fun setSharedMediaList(list: List<ChatMessage>, startIndex: Int) {
            val filteredList = list.filterNot { msg ->
                msg.isVideoNote || 
                (msg.text != null && msg.text.startsWith("VIDEO_NOTE:")) || 
                (msg.imagePath != null && msg.imagePath.contains("video_notes")) ||
                msg.messageType == ChatMessage.MessageType.VOICE ||
                msg.messageType == ChatMessage.MessageType.MUSIC ||
                msg.isMusic ||
                msg.isVoiceMessage ||
                (msg.imagePath != null && (msg.imagePath.contains("/voices/") || msg.imagePath.contains("voice_") || msg.imagePath.endsWith(".aac") || msg.imagePath.endsWith(".ogg") || msg.imagePath.endsWith(".mp3") || msg.imagePath.endsWith(".wav")))
            }
            sharedMediaList = filteredList
            sharedStartIndex = startIndex.coerceIn(0, (filteredList.size - 1).coerceAtLeast(0))
        }
    }

    private lateinit var vMediaBackdrop: View
    private lateinit var ivBlurredBackground: ImageView
    private lateinit var viewPager: ViewPager2
    private lateinit var topOverlay: View
    private lateinit var btnBack: ImageButton
    private lateinit var btnMoreMenu: ImageButton
    private var ivMediaAvatar: ImageView? = null
    private var blurMediaCounterBadge: View? = null
    private var tvMediaCounterBadge: TextView? = null
    private lateinit var tvSenderName: TextView
    private lateinit var tvTimestamp: TextView
    private lateinit var btnPlayPause: com.google.android.material.floatingactionbutton.FloatingActionButton
    private lateinit var btnFullscreen: ImageButton
    private lateinit var bottomOverlay: View
    private lateinit var tvCaption: TextView
    private lateinit var layoutSeekBarRow: View
    private lateinit var tvDuration: TextView
    private lateinit var wavyProgressIndicator: WavySeekBar
    private lateinit var navBarProgressBar: ProgressBar
    private lateinit var blurSpeedIndicator: View
    private lateinit var tvSpeedIndicator: TextView
    private lateinit var cardScrubPreview: View
    private lateinit var ivScrubFramePreview: ImageView
    private lateinit var tvScrubTimeBadge: TextView

    private val frameCache = android.util.LruCache<String, Bitmap>(60)
    private val frameExecutor = java.util.concurrent.Executors.newFixedThreadPool(2)

    private var adapter: MediaPagerAdapter? = null
    private var areControlsVisible = false
    private val handler = Handler(Looper.getMainLooper())
    private val autoHideControlsRunnable = Runnable { hideControls() }

    private var currentPlayer: ExoPlayer? = null
    private var isCurrentVideo = false

    private var isScrubbing = false
    private var scrubTargetMs: Long = -1L
    private var isZoomed = false
    private var isSpeedingUp = false
    private var sourceRect: Rect? = null
    private var isClosing = false

    private val emphasizedDecelerate = PathInterpolator(0.05f, 0.7f, 0.1f, 1.0f)
    private val emphasizedAccelerate = PathInterpolator(0.3f, 0.0f, 0.8f, 0.15f)
    private val fastOutSlowIn = FastOutSlowInInterpolator()

    private val islandHideRunnable = Runnable { hideIslandBadge() }

    private val deletionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "com.messenger.prime.CHAT_DELETED" -> {
                    showIslandBadge("Чат был удален")
                    val navIntent = Intent(this@MediaPlayerActivity, ChatListActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    startActivity(navIntent)
                    finish()
                }
                "com.messenger.prime.MSG_DELETED" -> {
                    val deletedId = intent.getStringExtra("messageId") ?: return
                    val list = sharedMediaList?.toMutableList() ?: return
                    val iter = list.iterator()
                    var removedAny = false
                    while (iter.hasNext()) {
                        if (iter.next().messageId == deletedId) {
                            iter.remove()
                            removedAny = true
                        }
                    }
                    if (removedAny) {
                        if (list.isEmpty()) {
                            showIslandBadge("Медиафайл удален")
                            finish()
                        } else {
                            sharedMediaList = list
                            adapter?.notifyDataSetChanged()
                            if (viewPager.currentItem >= list.size) {
                                viewPager.setCurrentItem(list.size - 1, false)
                            } else {
                                updateUIForPage(viewPager.currentItem)
                            }
                            showIslandBadge("Медиафайл удален")
                        }
                    }
                }
            }
        }
    }

    private val updateProgressRunnable = object : Runnable {
        override fun run() {
            if (!isScrubbing && !wavyProgressIndicator.isScrubbing) {
                currentPlayer?.let { player ->
                    val isPlaying = player.isPlaying
                    val current = player.currentPosition
                    val total = player.duration.coerceAtLeast(1L)
                    val prog = (current.toFloat() / total).coerceIn(0f, 1f)

                    wavyProgressIndicator.setProgress(prog)
                    wavyProgressIndicator.isPlaying = isPlaying

                    val intProgress = ((current * 1000) / total).toInt().coerceIn(0, 1000)
                    navBarProgressBar.progress = intProgress

                    updateDurationText(current, total)
                }
            }
            if (isCurrentVideo) {
                handler.postDelayed(this, 150)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_media_player)

        if (savedInstanceState != null) {
            sharedStartIndex = savedInstanceState.getInt("KEY_SAVED_POSITION", sharedStartIndex)
        }

        val filter = IntentFilter().apply {
            addAction("com.messenger.prime.CHAT_DELETED")
            addAction("com.messenger.prime.MSG_DELETED")
        }
        ContextCompat.registerReceiver(this, deletionReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        initViews()
        setupInsets()

        val list = sharedMediaList ?: emptyList()
        if (list.isEmpty()) {
            PrimeNotification.show(this, "Нет медиафайлов")
            finish()
            return
        }

        adapter = MediaPagerAdapter(list)
        viewPager.adapter = adapter
        viewPager.setCurrentItem(sharedStartIndex.coerceIn(0, list.size - 1), false)

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val recyclerView = viewPager.getChildAt(0) as? RecyclerView
                if (recyclerView != null) {
                    for (i in 0 until recyclerView.childCount) {
                        val child = recyclerView.getChildAt(i)
                        val holder = recyclerView.getChildViewHolder(child) as? MediaViewHolder
                        if (holder?.bindingAdapterPosition != position) {
                            holder?.resetViewZoom()
                        }
                    }
                }
                updateUIForPage(position)
            }
        })

        sourceRect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra("EXTRA_RECT", Rect::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra("EXTRA_RECT")
        }

        setupListeners()
        updateUIForPage(sharedStartIndex)

        if (sourceRect != null && savedInstanceState == null) {
            viewPager.post { startEnterAnimation() }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                startExitAnimation()
            }
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::viewPager.isInitialized) {
            outState.putInt("KEY_SAVED_POSITION", viewPager.currentItem)
        }
    }

    override fun finish() {
        super.finish()
        PrimeTransitions.applyCloseTransition(this)
    }

    private fun startEnterAnimation() {
        val rect = sourceRect ?: return

        val screenWidth = resources.displayMetrics.widthPixels.toFloat()
        val screenHeight = resources.displayMetrics.heightPixels.toFloat()
        val startScale = rect.width().toFloat() / screenWidth

        viewPager.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        viewPager.pivotX = 0f
        viewPager.pivotY = 0f
        viewPager.scaleX = startScale
        viewPager.scaleY = startScale
        viewPager.translationX = rect.left.toFloat()
        viewPager.translationY = rect.top.toFloat()

        vMediaBackdrop.alpha = 0f
        ivBlurredBackground.alpha = 0f
        topOverlay.alpha = 0f
        topOverlay.translationY = -40f
        bottomOverlay.alpha = 0f
        bottomOverlay.translationY = 40f

        viewPager.animate()
            .scaleX(1f)
            .scaleY(1f)
            .translationX(0f)
            .translationY(0f)
            .setDuration(420)
            .setInterpolator(emphasizedDecelerate)
            .withEndAction {
                viewPager.setLayerType(View.LAYER_TYPE_NONE, null)
                viewPager.pivotX = screenWidth / 2f
                viewPager.pivotY = screenHeight / 2f
            }
            .start()

        vMediaBackdrop.animate()
            .alpha(1f)
            .setDuration(420)
            .setInterpolator(emphasizedDecelerate)
            .start()

        ivBlurredBackground.animate()
            .alpha(0.6f)
            .setDuration(420)
            .setInterpolator(emphasizedDecelerate)
            .start()

        topOverlay.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(320)
            .setStartDelay(100)
            .setInterpolator(emphasizedDecelerate)
            .start()

        bottomOverlay.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(320)
            .setStartDelay(100)
            .setInterpolator(emphasizedDecelerate)
            .start()
    }

    private fun startExitAnimation() {
        if (isClosing) return
        isClosing = true

        viewPager.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        topOverlay.animate()
            .alpha(0f)
            .translationY(-50f)
            .setDuration(220)
            .setInterpolator(emphasizedAccelerate)
            .start()

        bottomOverlay.animate()
            .alpha(0f)
            .translationY(50f)
            .setDuration(220)
            .setInterpolator(emphasizedAccelerate)
            .start()

        if (btnPlayPause.visibility == View.VISIBLE) {
            btnPlayPause.animate().alpha(0f).setDuration(180).start()
        }

        val rect = sourceRect
        val screenWidth = resources.displayMetrics.widthPixels.toFloat()

        if (rect != null) {
            val targetScale = rect.width().toFloat() / screenWidth

            viewPager.pivotX = 0f
            viewPager.pivotY = 0f

            viewPager.animate()
                .scaleX(targetScale)
                .scaleY(targetScale)
                .translationX(rect.left.toFloat())
                .translationY(rect.top.toFloat())
                .setDuration(360)
                .setInterpolator(emphasizedAccelerate)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        viewPager.setLayerType(View.LAYER_TYPE_NONE, null)
                        finish()
                        overridePendingTransition(0, 0)
                    }
                })
                .start()
        } else {
            viewPager.animate()
                .alpha(0f)
                .setDuration(250)
                .setInterpolator(emphasizedAccelerate)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        viewPager.setLayerType(View.LAYER_TYPE_NONE, null)
                        finish()
                        overridePendingTransition(0, 0)
                    }
                })
                .start()
        }

        ivBlurredBackground.animate()
            .alpha(0f)
            .setDuration(360)
            .setInterpolator(emphasizedAccelerate)
            .start()

        vMediaBackdrop.animate()
            .alpha(0f)
            .setDuration(360)
            .setInterpolator(emphasizedAccelerate)
            .start()
    }

    private fun initViews() {
        vMediaBackdrop = findViewById(R.id.vMediaBackdrop)
        ivBlurredBackground = findViewById(R.id.ivBlurredBackground)
        viewPager = findViewById(R.id.viewPager)
        topOverlay = findViewById(R.id.topOverlay)
        btnBack = findViewById(R.id.btnBack)
        btnMoreMenu = findViewById(R.id.btnMoreMenu)
        ivMediaAvatar = findViewById(R.id.ivMediaAvatar)
        blurMediaCounterBadge = findViewById(R.id.blurMediaCounterBadge)
        tvMediaCounterBadge = findViewById(R.id.tvMediaCounterBadge)
        tvSenderName = findViewById(R.id.tvSenderName)
        tvTimestamp = findViewById(R.id.tvTimestamp)
        btnPlayPause = findViewById(R.id.btnPlayPause)
        btnFullscreen = findViewById(R.id.btnFullscreen)
        bottomOverlay = findViewById(R.id.bottomOverlay)
        tvCaption = findViewById(R.id.tvCaption)
        layoutSeekBarRow = findViewById(R.id.layoutSeekBarRow)
        tvDuration = findViewById(R.id.tvDuration)
        wavyProgressIndicator = findViewById(R.id.wavyProgressIndicator)
        navBarProgressBar = findViewById(R.id.navBarProgressBar)
        blurSpeedIndicator = findViewById(R.id.blurSpeedIndicator)
        tvSpeedIndicator = findViewById(R.id.tvSpeedIndicator)
        cardScrubPreview = findViewById(R.id.cardScrubPreview)
        ivScrubFramePreview = findViewById(R.id.ivScrubFramePreview)
        tvScrubTimeBadge = findViewById(R.id.tvScrubTimeBadge)

        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val colorStateList = android.content.res.ColorStateList.valueOf(accentColor)
        navBarProgressBar.progressTintList = colorStateList
        btnPlayPause.backgroundTintList = colorStateList
    }

    @SuppressLint("InternalInsetResource", "Discouraged")
    private fun getStatusBarHeight(): Int {
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else (36 * resources.displayMetrics.density).toInt()
    }

    private fun setupInsets() {
        setupEdgeToEdge()
        val density = resources.displayMetrics.density
        val fallbackTop = getStatusBarHeight()
        (topOverlay.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
            lp.topMargin = fallbackTop + (8 * density).toInt()
            topOverlay.layoutParams = lp
        }

        val mediaRoot = findViewById<View>(R.id.mediaRoot)
        if (mediaRoot != null) {
            ViewCompat.setOnApplyWindowInsetsListener(mediaRoot) { v, windowInsets ->
                val cutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
                if (v.paddingLeft != cutout.left || v.paddingRight != cutout.right) {
                    v.setPadding(cutout.left, 0, cutout.right, 0)
                }
                windowInsets
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(topOverlay) { view, windowInsets ->
            val sysBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val safeTop = maxOf(sysBars.top, cutout.top).takeIf { it > 0 } ?: fallbackTop
            val lp = view.layoutParams as ViewGroup.MarginLayoutParams
            val targetTop = safeTop + (8 * density).toInt()
            if (lp.topMargin != targetTop) {
                lp.topMargin = targetTop
                view.layoutParams = lp
            }
            windowInsets
        }

        ViewCompat.setOnApplyWindowInsetsListener(bottomOverlay) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val lp = view.layoutParams as ViewGroup.MarginLayoutParams
            val targetBottom = insets.bottom + (8 * density).toInt()
            if (lp.bottomMargin != targetBottom) {
                lp.bottomMargin = targetBottom
                view.layoutParams = lp
            }
            windowInsets
        }

        if (mediaRoot != null) {
            ViewCompat.requestApplyInsets(mediaRoot)
        }
        setupBlurViews()
    }

    private fun setupBlurViews() {
        val rootView = findViewById<ViewGroup>(R.id.mediaRoot)
            ?: window.decorView.findViewById<ViewGroup>(android.R.id.content)
            ?: window.decorView as ViewGroup
        val windowBg = window.decorView.background
        val overlayColor = getDefaultBlurOverlayColor(this)

        val topBlur = findViewById<BlurView>(R.id.topOverlay)
        val bottomBlur = findViewById<BlurView>(R.id.bottomOverlay)
        val speedBlur = findViewById<BlurView>(R.id.blurSpeedIndicator)
        val counterBlur = findViewById<BlurView>(R.id.blurMediaCounterBadge)

        topBlur?.setupBlur(rootView, 16f, overlayColor, windowBg)
        bottomBlur?.setupBlur(rootView, 16f, overlayColor, windowBg)
        speedBlur?.setupBlur(rootView, 16f, overlayColor, windowBg)
        counterBlur?.setupBlur(rootView, 16f, overlayColor, windowBg)
    }

    private fun setupListeners() {
        btnBack.setOnClickListener { startExitAnimation() }

        btnPlayPause.setOnClickListener {
            togglePlayPause()
        }

        btnFullscreen.setOnClickListener {
            isZoomed = !isZoomed
            val recyclerView = viewPager.getChildAt(0) as? RecyclerView
            val holder = recyclerView?.findViewHolderForAdapterPosition(viewPager.currentItem) as? MediaViewHolder
            if (isZoomed) {
                holder?.playerView?.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                showIslandBadge("Заполнение экрана")
            } else {
                holder?.playerView?.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                showIslandBadge("Вместить в экран")
            }
        }

        btnMoreMenu.setOnClickListener {
            showMultifunctionalMenu()
        }

        var lastSeekTimeMs = 0L

        wavyProgressIndicator.onScrubStateChangeListener = { scrubbing ->
            isScrubbing = scrubbing
            if (scrubbing) {
                handler.removeCallbacks(autoHideControlsRunnable)
                handler.removeCallbacks(updateProgressRunnable)

                if (isCurrentVideo) {
                    cardScrubPreview.animate().cancel()
                    cardScrubPreview.visibility = View.VISIBLE
                    cardScrubPreview.alpha = 0f
                    cardScrubPreview.scaleX = 0.7f
                    cardScrubPreview.scaleY = 0.7f
                    cardScrubPreview.animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(220)
                        .setInterpolator(emphasizedDecelerate)
                        .start()
                }
            } else {
                if (cardScrubPreview.visibility == View.VISIBLE) {
                    cardScrubPreview.animate().cancel()
                    cardScrubPreview.animate()
                        .alpha(0f)
                        .scaleX(0.7f)
                        .scaleY(0.7f)
                        .setDuration(200)
                        .setInterpolator(emphasizedAccelerate)
                        .withEndAction { cardScrubPreview.visibility = View.GONE }
                        .start()
                }

                if (isCurrentVideo && currentPlayer != null && scrubTargetMs != -1L) {
                    currentPlayer!!.setSeekParameters(SeekParameters.EXACT)
                    currentPlayer!!.seekTo(scrubTargetMs)
                }
                showControls()
                handler.post(updateProgressRunnable)
            }
        }

        wavyProgressIndicator.onSeekListener = { prog ->
            val player = currentPlayer
            if (player != null && isCurrentVideo) {
                val total = player.duration.coerceAtLeast(1L)
                val targetMs = (prog * total.toFloat()).toLong()
                scrubTargetMs = targetMs
                updateDurationText(targetMs, total)
                tvScrubTimeBadge.text = formatMs(targetMs)
                navBarProgressBar.progress = (prog * 1000).toInt()
                showControls()

                val density = resources.displayMetrics.density
                val screenW = resources.displayMetrics.widthPixels.toFloat()
                val cardW = 120f * density
                val seekBarW = wavyProgressIndicator.width.toFloat().coerceAtLeast(1f)
                val rawX = (wavyProgressIndicator.left + (prog * seekBarW)) - (seekBarW / 2f)
                val clampedX = rawX.coerceIn(-(screenW / 2f) + (cardW / 2f) + (16f * density), (screenW / 2f) - (cardW / 2f) - (16f * density))
                cardScrubPreview.translationX = clampedX

                val videoPath = getCurrentVideoPath()
                if (!videoPath.isNullOrEmpty()) {
                    val secKey = "${videoPath}_${targetMs / 1000L}"
                    val cached = frameCache.get(secKey)
                    if (cached != null) {
                        ivScrubFramePreview.setImageBitmap(cached)
                    } else {
                        frameExecutor.execute {
                            val bmp = extractVideoFrameAtTime(videoPath, targetMs)
                            if (bmp != null) {
                                frameCache.put(secKey, bmp)
                                runOnUiThread {
                                    if (isScrubbing) {
                                        ivScrubFramePreview.setImageBitmap(bmp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun seekRelative(offsetMs: Long) {
        val player = currentPlayer ?: return
        val duration = player.duration.coerceAtLeast(1L)
        val newPos = (player.currentPosition + offsetMs).coerceIn(0L, duration)
        player.seekTo(newPos)
        val prog = newPos.toFloat() / duration
        wavyProgressIndicator.setProgress(prog)
        navBarProgressBar.progress = (prog * 1000).toInt()
        updateDurationText(newPos, duration)

        val text = if (offsetMs > 0) "+10 сек" else "-10 сек"
        showIslandBadge(text, 1200L)
        showControls()
    }

    private fun showIslandBadge(message: String, autoHideMs: Long = 1800L) {
        handler.removeCallbacks(islandHideRunnable)
        tvSpeedIndicator.text = message

        if (blurSpeedIndicator.visibility != View.VISIBLE || blurSpeedIndicator.alpha < 0.5f) {
            blurSpeedIndicator.visibility = View.VISIBLE
            blurSpeedIndicator.animate().cancel()
            blurSpeedIndicator.translationY = 30f
            blurSpeedIndicator.alpha = 0f
            blurSpeedIndicator.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(220)
                .setInterpolator(emphasizedDecelerate)
                .setListener(null)
                .start()
        } else {
            blurSpeedIndicator.animate().cancel()
            blurSpeedIndicator.scaleX = 0.9f
            blurSpeedIndicator.scaleY = 0.9f
            blurSpeedIndicator.animate()
                .scaleX(1.0f)
                .scaleY(1.0f)
                .setDuration(180)
                .setInterpolator(OvershootInterpolator(2.0f))
                .start()
        }

        if (autoHideMs > 0) {
            handler.postDelayed(islandHideRunnable, autoHideMs)
        }
    }

    private fun hideIslandBadge() {
        handler.removeCallbacks(islandHideRunnable)
        if (blurSpeedIndicator.visibility == View.VISIBLE) {
            blurSpeedIndicator.animate().cancel()
            blurSpeedIndicator.animate()
                .alpha(0f)
                .translationY(20f)
                .setDuration(200)
                .setInterpolator(emphasizedAccelerate)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        blurSpeedIndicator.visibility = View.GONE
                    }
                })
                .start()
        }
    }

    private fun showMultifunctionalMenu() {
        val list = sharedMediaList ?: return
        val pos = viewPager.currentItem
        if (pos !in list.indices) return
        val item = list[pos]

        val isContactAvatarPreview = item.messageId?.contains("contact_avatar_preview") == true
        val isMyAvatarPreview = item.messageId?.contains("my_avatar_preview") == true
        val isAvatarPreview = isContactAvatarPreview || isMyAvatarPreview
                || item.text == "Аватар профиля"
                || item.time == "Это вы"
                || item.time == "Активный аватар"
                || item.time == "Аватар профиля"
                || item.time == "В прайме!"

        val popup = PrimePopupMenu.create(this, btnMoreMenu)
            .addItem("Сохранить", R.drawable.ic_download) {
                saveCurrentMediaToGallery(item)
            }

        if (isAvatarPreview && !isContactAvatarPreview) {
            popup.addItem("Установить по умолчанию", R.drawable.ic_done) {
                val path = item.imagePath ?: return@addItem
                if (item.isOutgoing) {
                    AvatarHistoryManager.addMyAvatar(this, path)
                    sendBroadcast(Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(packageName))
                    showIslandBadge("Аватар установлен по умолчанию")
                    finish()
                } else {
                    val sender = item.senderLogin ?: ""
                    AvatarHistoryManager.addContactAvatar(this, sender, path)
                    sendBroadcast(Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(packageName))
                    showIslandBadge("Аватар установлен по умолчанию")
                    finish()
                }
            }
        }

        popup.addItem("Информация", R.drawable.ic_clock) {
            showMediaInfoDialog(item)
        }

        popup.show()
    }

    private fun shareCurrentMedia(item: ChatMessage) {
        val uriStr = item.imagePath ?: return
        val (_, file) = parseAvatarModelAndFile(uriStr)
        if (file != null && file.exists()) {
            try {
                val contentUri = FileProvider.getUriForFile(
                    this,
                    "$packageName.fileprovider",
                    file
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = if (item.isVideo || item.messageType == ChatMessage.MessageType.VIDEO) "video/*" else "image/*"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(shareIntent, "Поделиться медиафайлом"))
            } catch (_: Exception) {
                showIslandBadge("Не удалось отправить файл")
            }
        } else {
            showIslandBadge("Файл не найден на диске")
        }
    }

    private fun showMediaInfoDialog(item: ChatMessage) {
        val path = item.imagePath ?: ""
        val (_, file) = parseAvatarModelAndFile(path)
        val sizeStr = if (file != null && file.exists()) ChatAdapter.formatFileSize(file.length()) else "Неизвестно"
        val nameStr = file?.name ?: "Медиафайл"
        val formatStr = if (item.isVideo || item.messageType == ChatMessage.MessageType.VIDEO) "Видеозапись"
        else if (path.lowercase(Locale.US).endsWith(".gif")) "GIF-анимация"
        else "Изображение"

        val senderStr = if (!item.senderLogin.isNullOrEmpty()) item.senderLogin else "Неизвестно"
        var infoMsg = "Файл: $nameStr\nФормат: $formatStr\nРазмер: $sizeStr\nОтправитель: $senderStr"

        if (file != null && file.exists() && !item.isVideo) {
            try {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, options)
                if (options.outWidth > 0 && options.outHeight > 0) {
                    infoMsg += "\nРазрешение: ${options.outWidth} x ${options.outHeight}"
                }
            } catch (_: Exception) {}
        }

        PrimeBlurDialog.show(
            activity = this,
            title = "Сведения о файле",
            message = infoMsg,
            positiveText = "Понятно",
            negativeText = "Поделиться",
            onPositive = {},
            onNegative = { shareCurrentMedia(item) }
        )
    }

    private fun saveCurrentMediaToGallery(item: ChatMessage) {
        val uriStr = item.imagePath ?: return
        val (_, file) = parseAvatarModelAndFile(uriStr)
        if (file != null && file.exists()) {
            frameExecutor.execute {
                val isVid = item.isVideo || item.messageType == ChatMessage.MessageType.VIDEO
                val success = MediaSaveUtils.saveToGallery(this, Uri.fromFile(file), isVid)
                runOnUiThread {
                    if (success) {
                        showIslandBadge("Сохранено в галерею")
                    } else {
                        showIslandBadge("Не удалось сохранить файл")
                    }
                }
            }
        } else {
            showIslandBadge("Файл не найден на диске")
        }
    }

    private fun hasBottomContent(): Boolean {
        val list = sharedMediaList ?: return false
        val pos = if (::viewPager.isInitialized) viewPager.currentItem else sharedStartIndex
        if (pos !in list.indices) return false
        val item = list[pos]
        val isVid = item.isVideo || item.messageType == ChatMessage.MessageType.VIDEO
        if (isVid) return true

        val isContactAvatarPreview = item.messageId?.contains("contact_avatar_preview") == true
        val isMyAvatarPreview = item.messageId?.contains("my_avatar_preview") == true
        val isAvatarPreview = isContactAvatarPreview || isMyAvatarPreview
                || item.text == "Аватар профиля"
                || item.time == "Это вы"
                || item.time == "Активный аватар"
                || item.time == "Аватар профиля"
                || item.time == "В прайме!"
                || item.imagePath?.lowercase(Locale.US)?.contains("avatar") == true

        val caption = item.text
        return !isAvatarPreview && !caption.isNullOrEmpty() && caption != "Фото" && caption != "Фотография" && caption != "Аватар профиля"
    }

    private fun updateUIForPage(position: Int) {
        val list = sharedMediaList ?: return
        if (position !in list.indices) return

        val item = list[position]

        val newSenderName = item.senderLogin ?: "Отправитель"
        val currentName = tvSenderName.text.toString()

        if (currentName != newSenderName && currentName.isNotEmpty()) {
            tvSenderName.animate()
                .translationY(50f)
                .alpha(0f)
                .setDuration(150)
                .withEndAction {
                    tvSenderName.text = newSenderName
                    tvSenderName.translationY = -50f
                    tvSenderName.animate()
                        .translationY(0f)
                        .alpha(1f)
                        .setDuration(150)
                        .start()
                }
                .start()
        } else {
            tvSenderName.text = newSenderName
            tvSenderName.translationY = 0f
            tvSenderName.alpha = 1f
        }

        val ts = item.timestamp
        val timeStr = if (ts > 0) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts)) else item.time ?: "сейчас"

        val currentTimeStr = tvTimestamp.text.toString()
        if (currentTimeStr != timeStr && currentTimeStr.isNotEmpty()) {
            tvTimestamp.animate()
                .translationY(50f)
                .alpha(0f)
                .setDuration(150)
                .withEndAction {
                    tvTimestamp.text = timeStr
                    tvTimestamp.translationY = -50f
                    tvTimestamp.animate()
                        .translationY(0f)
                        .alpha(1f)
                        .setDuration(150)
                        .start()
                }
                .start()
        } else {
            tvTimestamp.text = timeStr
            tvTimestamp.translationY = 0f
            tvTimestamp.alpha = 1f
        }

        val isAvatarPreview = item.messageId?.contains("avatar_preview") == true
                || item.text == "Аватар профиля"
                || item.time == "Это вы"
                || item.time == "Активный аватар"
                || item.time == "Аватар профиля"
                || item.time == "В прайме!"
                || item.imagePath?.lowercase(Locale.US)?.contains("avatar") == true

        if (ivMediaAvatar != null) {
            if (isAvatarPreview) {
                ivMediaAvatar!!.visibility = View.VISIBLE
                val (avatarModel, avatarFile) = parseAvatarModelAndFile(item.imagePath)
                val sigKey = ObjectKey(if (avatarFile != null && avatarFile.exists()) avatarFile.lastModified() else System.currentTimeMillis())

                if (item.imagePath?.lowercase(Locale.US)?.contains(".gif") == true) {
                    Glide.with(this).asGif().load(avatarModel).signature(sigKey).placeholder(R.drawable.ic_person).into(ivMediaAvatar!!)
                } else {
                    Glide.with(this).load(avatarModel).signature(sigKey).placeholder(R.drawable.ic_person).into(ivMediaAvatar!!)
                }
            } else {
                ivMediaAvatar!!.visibility = View.GONE
            }
        }

        val counterBadge = tvMediaCounterBadge
        val counterContainer = blurMediaCounterBadge
        if (list.size > 1 && counterBadge != null && counterContainer != null) {
            val badgeText = if (isAvatarPreview) {
                "${position + 1} из ${list.size}" + (if (position == 0) " • Активный" else "")
            } else {
                "${position + 1} из ${list.size}"
            }
            if (counterContainer.visibility != View.VISIBLE || counterContainer.alpha < 0.5f) {
                counterBadge.text = badgeText
                counterContainer.visibility = View.VISIBLE
                counterContainer.translationY = 0f
                counterContainer.alpha = 0f
                counterContainer.animate().cancel()
                counterContainer.animate()
                    .alpha(1f)
                    .setDuration(220)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            } else {
                counterBadge.animateSlideDownText(badgeText, 120L)
            }
        } else {
            counterContainer?.visibility = View.GONE
        }

        val caption = item.text
        if (!isAvatarPreview && !caption.isNullOrEmpty() && caption != "Фото" && caption != "Фотография" && caption != "Аватар профиля") {
            tvCaption.visibility = View.VISIBLE
            tvCaption.text = caption
        } else {
            tvCaption.visibility = View.GONE
        }

        val path = item.imagePath ?: ""
        val isGif = path.lowercase(Locale.US).endsWith(".gif") || path.lowercase(Locale.US).contains("gif")
        if (path.isNotEmpty()) {
            val model: Any = parseAvatarModelAndFile(path).first ?: Uri.parse(path)
            if (isGif) {
                Glide.with(this)
                    .asGif()
                    .load(model)
                    .apply(RequestOptions.bitmapTransform(BlurTransformation(25, 3)))
                    .into(ivBlurredBackground)
            } else {
                Glide.with(this)
                    .load(model)
                    .apply(RequestOptions.bitmapTransform(BlurTransformation(25, 3)))
                    .into(ivBlurredBackground)
            }
        }

        isCurrentVideo = item.isVideo || item.messageType == ChatMessage.MessageType.VIDEO

        if (isCurrentVideo) {
            layoutSeekBarRow.visibility = View.VISIBLE
            btnPlayPause.visibility = if (areControlsVisible) View.VISIBLE else View.GONE
            btnPlayPause.setImageResource(R.drawable.ic_media_play)
            btnFullscreen.visibility = View.VISIBLE
        } else {
            layoutSeekBarRow.visibility = View.GONE
            btnPlayPause.visibility = View.GONE
            btnFullscreen.visibility = View.GONE
        }

        if (areControlsVisible && hasBottomContent()) {
            bottomOverlay.visibility = View.VISIBLE
            bottomOverlay.alpha = 1f
        } else {
            bottomOverlay.visibility = View.GONE
        }

        handler.removeCallbacks(updateProgressRunnable)
        handler.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            val recyclerView = viewPager.getChildAt(0) as? RecyclerView
            if (recyclerView != null) {
                for (i in 0 until recyclerView.childCount) {
                    val child = recyclerView.getChildAt(i)
                    val holder = recyclerView.getChildViewHolder(child) as? MediaViewHolder
                    if (holder?.bindingAdapterPosition != position) {
                        holder?.player?.pause()
                    }
                }
            }

            val holder = recyclerView?.findViewHolderForAdapterPosition(position) as? MediaViewHolder

            if (holder != null && holder.player != null) {
                onPlayerActiveAndReady(holder.player!!, position)
            } else if (!isCurrentVideo) {
                currentPlayer = null
            }
        }, 100)

        showControls()
    }

    private fun getCurrentVideoPath(): String? {
        val list = sharedMediaList ?: return null
        val currentPos = viewPager.currentItem
        if (currentPos in list.indices) {
            return list[currentPos].imagePath
        }
        return null
    }

    private fun extractVideoFrameAtTime(path: String, timeMs: Long): Bitmap? {
        var retriever: MediaMetadataRetriever? = null
        return try {
            retriever = MediaMetadataRetriever()
            if (path.startsWith("content://") || path.startsWith("file://") || path.startsWith("http")) {
                retriever.setDataSource(this, Uri.parse(path))
            } else {
                retriever.setDataSource(path)
            }
            retriever.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Exception) {
            null
        } finally {
            try { retriever?.release() } catch (_: Exception) {}
        }
    }

    fun onPlayerActiveAndReady(player: ExoPlayer, position: Int) {
        if (position == viewPager.currentItem) {
            currentPlayer = player
            if (isCurrentVideo) {
                updateDurationText(player.currentPosition, player.duration.coerceAtLeast(0L))
                handler.removeCallbacks(updateProgressRunnable)
                handler.post(updateProgressRunnable)
                player.playWhenReady = true
                player.play()
                btnPlayPause.setImageResource(R.drawable.ic_media_pause)
            }
        }
    }

    private fun togglePlayPause() {
        if (isCurrentVideo && currentPlayer != null) {
            if (currentPlayer!!.isPlaying) {
                currentPlayer!!.pause()
                btnPlayPause.setImageResource(R.drawable.ic_media_play)
            } else {
                currentPlayer!!.play()
                btnPlayPause.setImageResource(R.drawable.ic_media_pause)
            }
        }
        showControls()
    }

    private fun updateDurationText(currentMs: Long, totalMs: Long) {
        val curStr = formatMs(currentMs)
        val totalStr = formatMs(totalMs)
        val res = "$curStr/$totalStr"
        tvDuration.text = res
    }

    private fun formatMs(ms: Long): String {
        if (ms <= 0) return "00:00"
        val totalSec = ms / 1000
        val hours = totalSec / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        return if (hours > 0) {
            String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
        }
    }

    private fun updateSystemBarsVisibility(visible: Boolean) {
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView) ?: return
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (visible) {
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
        } else {
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun showControls() {
        handler.removeCallbacks(autoHideControlsRunnable)
        updateSystemBarsVisibility(true)
        if (!areControlsVisible) {
            areControlsVisible = true

            topOverlay.visibility = View.VISIBLE
            topOverlay.animate().setListener(null).alpha(1f).translationY(0f).setDuration(260).setInterpolator(emphasizedDecelerate).start()

            if (isCurrentVideo) {
                btnPlayPause.visibility = View.VISIBLE
                btnPlayPause.animate().setListener(null).alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(emphasizedDecelerate).start()
            }

            if (hasBottomContent()) {
                bottomOverlay.visibility = View.VISIBLE
                bottomOverlay.animate().setListener(null).alpha(1f).translationY(0f).setDuration(260).setInterpolator(emphasizedDecelerate).start()
            } else {
                bottomOverlay.visibility = View.GONE
            }

            wavyProgressIndicator.pivotY = wavyProgressIndicator.height.toFloat() / 2f
            wavyProgressIndicator.animate().cancel()
            wavyProgressIndicator.scaleY = 0.2f
            wavyProgressIndicator.animate()
                .scaleY(1.0f)
                .setDuration(280)
                .setInterpolator(android.view.animation.OvershootInterpolator(1.2f))
                .start()

            val counterContainer = blurMediaCounterBadge
            val list = sharedMediaList ?: emptyList()
            if (counterContainer != null && list.size > 1) {
                counterContainer.visibility = View.VISIBLE
                counterContainer.animate().setListener(null).alpha(1f).translationY(0f).setDuration(260).setInterpolator(emphasizedDecelerate).start()
            }

            navBarProgressBar.animate().alpha(0f).setDuration(200)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (areControlsVisible) navBarProgressBar.visibility = View.GONE
                    }
                }).start()
        }
        handler.postDelayed(autoHideControlsRunnable, 2500L)
    }

    private fun hideControls() {
        handler.removeCallbacks(autoHideControlsRunnable)
        updateSystemBarsVisibility(false)
        if (areControlsVisible) {
            areControlsVisible = false

            topOverlay.animate().alpha(0f).translationY(-40f).setDuration(240).setInterpolator(emphasizedAccelerate)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (!areControlsVisible) topOverlay.visibility = View.GONE
                    }
                }).start()

            btnPlayPause.animate().alpha(0f).scaleX(0.7f).scaleY(0.7f).setDuration(240).setInterpolator(emphasizedAccelerate)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (!areControlsVisible) btnPlayPause.visibility = View.GONE
                    }
                }).start()

            if (bottomOverlay.visibility == View.VISIBLE) {
                bottomOverlay.animate().alpha(0f).translationY(40f).setDuration(240).setInterpolator(emphasizedAccelerate)
                    .setListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            if (!areControlsVisible) bottomOverlay.visibility = View.GONE
                        }
                    }).start()
            } else {
                bottomOverlay.visibility = View.GONE
            }

            wavyProgressIndicator.pivotY = wavyProgressIndicator.height.toFloat() / 2f
            wavyProgressIndicator.animate().cancel()
            wavyProgressIndicator.animate()
                .scaleY(0.2f)
                .setDuration(240)
                .setInterpolator(android.view.animation.DecelerateInterpolator())
                .start()

            val counterContainer = blurMediaCounterBadge
            if (counterContainer != null && counterContainer.visibility == View.VISIBLE) {
                counterContainer.animate().alpha(0f).translationY(40f).setDuration(240).setInterpolator(emphasizedAccelerate)
                    .setListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            if (!areControlsVisible) counterContainer.visibility = View.GONE
                        }
                    }).start()
            }

            if (isCurrentVideo) {
                navBarProgressBar.visibility = View.VISIBLE
                navBarProgressBar.animate().alpha(0.85f).setDuration(240).start()
            }
        }
    }

    fun handleEdgeOrCenterTap(tapX: Float, viewWidth: Float) {
        if (isClosing || viewWidth <= 0f) {
            toggleControls()
            return
        }

        val density = resources.displayMetrics.density
        val screenWidthPx = resources.displayMetrics.widthPixels
        val edgeWidthPx = (36f * density).coerceIn(28f * density, screenWidthPx * 0.09f)

        if (tapX <= edgeWidthPx) {
            val currentPos = viewPager.currentItem
            if (currentPos > 0) {
                viewPager.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                viewPager.setCurrentItem(currentPos - 1, true)
            }
        } else if (tapX >= viewWidth - edgeWidthPx) {
            val currentPos = viewPager.currentItem
            val totalCount = viewPager.adapter?.itemCount ?: 0
            if (currentPos < totalCount - 1) {
                viewPager.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                viewPager.setCurrentItem(currentPos + 1, true)
            }
        } else {
            toggleControls()
        }
    }

    private fun toggleControls() {
        if (areControlsVisible) hideControls() else showControls()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        setupInsets()
    }

    override fun onResume() {
        super.onResume()
        setBlurAutoUpdateSafe(topOverlay, true)
        setBlurAutoUpdateSafe(bottomOverlay, true)
        setBlurAutoUpdateSafe(blurSpeedIndicator, true)
        setBlurAutoUpdateSafe(blurMediaCounterBadge, true)
    }

    override fun onPause() {
        setBlurAutoUpdateSafe(topOverlay, false)
        setBlurAutoUpdateSafe(bottomOverlay, false)
        setBlurAutoUpdateSafe(blurSpeedIndicator, false)
        setBlurAutoUpdateSafe(blurMediaCounterBadge, false)
        super.onPause()
        currentPlayer?.pause()
        btnPlayPause.setImageResource(R.drawable.ic_media_play)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(deletionReceiver)
        } catch (_: Exception) {}

        handler.removeCallbacksAndMessages(null)
        frameExecutor.shutdownNow()
        frameCache.evictAll()

        if (!isChangingConfigurations) {
            sharedMediaList = null
        }

        val recyclerView = viewPager.getChildAt(0) as? RecyclerView
        if (recyclerView != null) {
            for (i in 0 until recyclerView.childCount) {
                val child = recyclerView.getChildAt(i)
                val holder = recyclerView.getChildViewHolder(child) as? MediaViewHolder
                holder?.releasePlayer()
            }
        }

        currentPlayer?.release()
        currentPlayer = null
    }

    interface MediaPageInteractionListener {
        fun onSingleTap()
        fun onDoubleTapSide(isRightSide: Boolean)
        fun onLongPressStart()
        fun onLongPressEnd()
    }

    inner class MediaPagerAdapter(private val items: List<ChatMessage>) : RecyclerView.Adapter<MediaViewHolder>() {

        private val interactionListener = object : MediaPageInteractionListener {
            override fun onSingleTap() {
                toggleControls()
            }

            override fun onDoubleTapSide(isRightSide: Boolean) {
                if (isCurrentVideo && currentPlayer != null) {
                    if (isRightSide) {
                        seekRelative(10000)
                    } else {
                        seekRelative(-10000)
                    }
                }
            }

            override fun onLongPressStart() {
                if (isCurrentVideo && currentPlayer != null) {
                    isSpeedingUp = true
                    currentPlayer?.playbackParameters = PlaybackParameters(2.0f)
                    showIslandBadge("Ускорение 2x", autoHideMs = 0L)
                }
            }

            override fun onLongPressEnd() {
                if (isSpeedingUp) {
                    isSpeedingUp = false
                    currentPlayer?.playbackParameters = PlaybackParameters(1.0f)
                    hideIslandBadge()
                }
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaViewHolder {
            val view = layoutInflater.inflate(R.layout.item_media_page, parent, false)
            return MediaViewHolder(view, interactionListener)
        }

        override fun onBindViewHolder(holder: MediaViewHolder, position: Int) {
            holder.bind(items[position], position == viewPager.currentItem)
        }

        override fun getItemCount(): Int = items.size

        override fun onViewRecycled(holder: MediaViewHolder) {
            holder.releasePlayer()
            super.onViewRecycled(holder)
        }
    }

    inner class MediaViewHolder(itemView: View, listener: MediaPageInteractionListener) : RecyclerView.ViewHolder(itemView) {
        val playerView: PlayerView = itemView.findViewById(R.id.playerView)
        val imageView: ImageView = itemView.findViewById(R.id.imageView)
        var player: ExoPlayer? = null

        var scaleFactor = 1.0f
        private var lastFocusX = 0f
        private var lastFocusY = 0f
        private var isDraggingToDismiss = false

        fun clampTranslation(target: View) {
            val viewW = target.width.toFloat()
            val viewH = target.height.toFloat()
            val maxTransX = (viewW * (scaleFactor - 1f) / 2f).coerceAtLeast(0f)
            val maxTransY = (viewH * (scaleFactor - 1f) / 2f).coerceAtLeast(0f)
            target.translationX = target.translationX.coerceIn(-maxTransX, maxTransX)
            target.translationY = target.translationY.coerceIn(-maxTransY, maxTransY)
        }

        fun resetViewZoom() {
            scaleFactor = 1.0f
            val target: View = if (playerView.visibility == View.VISIBLE) playerView else imageView
            target.animate()
                .scaleX(1.0f)
                .scaleY(1.0f)
                .translationX(0f)
                .translationY(0f)
                .setDuration(240)
                .setInterpolator(emphasizedDecelerate)
                .start()
            viewPager.isUserInputEnabled = true
        }

        init {
            var isHolding = false
            var startX = 0f
            var startY = 0f

            val holdRunnable = Runnable {
                if (scaleFactor <= 1.05f) {
                    isHolding = true
                    listener.onLongPressStart()
                }
            }

            val scaleDetector = ScaleGestureDetector(itemView.context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val target: View = if (playerView.visibility == View.VISIBLE) playerView else imageView
                    val prevScale = scaleFactor
                    scaleFactor *= detector.scaleFactor
                    scaleFactor = scaleFactor.coerceIn(1.0f, 5.0f)

                    target.scaleX = scaleFactor
                    target.scaleY = scaleFactor
                    clampTranslation(target)

                    if (scaleFactor > 1.02f) {
                        viewPager.isUserInputEnabled = false
                    } else if (prevScale > 1.02f && scaleFactor <= 1.02f) {
                        resetViewZoom()
                    }
                    return true
                }
            })

            val gestureDetector = GestureDetector(itemView.context, object : GestureDetector.SimpleOnGestureListener() {
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    handler.removeCallbacks(holdRunnable)
                    if (isHolding) {
                        isHolding = false
                        listener.onLongPressEnd()
                    }
                    val target: View = if (playerView.visibility == View.VISIBLE) playerView else imageView
                    val viewW = itemView.width.toFloat()
                    val tapX = e.x

                    if (isCurrentVideo && viewW > 0) {
                        if (tapX < viewW * 0.35f) {
                            listener.onDoubleTapSide(false)
                            return true
                        } else if (tapX > viewW * 0.65f) {
                            listener.onDoubleTapSide(true)
                            return true
                        }
                    }

                    if (scaleFactor > 1.1f) {
                        resetViewZoom()
                    } else {
                        scaleFactor = 2.5f
                        target.animate()
                            .scaleX(2.5f)
                            .scaleY(2.5f)
                            .translationX(0f)
                            .translationY(0f)
                            .setDuration(260)
                            .setInterpolator(emphasizedDecelerate)
                            .start()
                        viewPager.isUserInputEnabled = false
                    }
                    return true
                }
            })

            var startRawY = 0f

            itemView.setOnTouchListener { v, event ->
                val target: View = if (playerView.visibility == View.VISIBLE) playerView else imageView

                scaleDetector.onTouchEvent(event)
                gestureDetector.onTouchEvent(event)

                if (event.pointerCount >= 2) {
                    handler.removeCallbacks(holdRunnable)
                    if (isHolding) {
                        isHolding = false
                        listener.onLongPressEnd()
                    }
                    lastFocusX = event.x
                    lastFocusY = event.y
                    return@setOnTouchListener true
                }

                if (scaleFactor > 1.02f) {
                    handler.removeCallbacks(holdRunnable)
                    if (isHolding) {
                        isHolding = false
                        listener.onLongPressEnd()
                    }
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            lastFocusX = event.x
                            lastFocusY = event.y
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = event.x - lastFocusX
                            val dy = event.y - lastFocusY
                            target.translationX += dx
                            target.translationY += dy
                            clampTranslation(target)
                            lastFocusX = event.x
                            lastFocusY = event.y
                        }
                    }
                    return@setOnTouchListener true
                }

                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = event.x
                        startY = event.y
                        startRawY = event.rawY
                        isDraggingToDismiss = false
                        isHolding = false
                        handler.removeCallbacks(holdRunnable)
                        handler.postDelayed(holdRunnable, 350)
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = Math.abs(event.x - startX)
                        val dy = Math.abs(event.y - startY)
                        val rawDragY = event.rawY - startRawY

                        if (dx > 20 || dy > 20) {
                            if (!isHolding) {
                                handler.removeCallbacks(holdRunnable)
                            }
                        }

                        // Fast, smooth vertical drag-to-dismiss gesture
                        if (!isScrubbing && !isClosing && scaleFactor <= 1.05f && (isDraggingToDismiss || (dy > dx * 1.3f && dy > 25f))) {
                            isDraggingToDismiss = true
                            viewPager.isUserInputEnabled = false

                            val screenH = resources.displayMetrics.heightPixels.toFloat()
                            val progress = (Math.abs(rawDragY) / screenH).coerceIn(0f, 1f)
                            val dampingFactor = 0.55f
                            val dragY = rawDragY * dampingFactor

                            viewPager.translationY = dragY
                            val dragScale = (1.0f - progress * 0.25f).coerceIn(0.7f, 1.0f)
                            viewPager.scaleX = dragScale
                            viewPager.scaleY = dragScale

                            val bgAlpha = (0.6f * (1.0f - progress * 1.4f)).coerceIn(0f, 0.6f)
                            ivBlurredBackground.alpha = bgAlpha
                            vMediaBackdrop.alpha = (1.0f - progress * 1.4f).coerceIn(0f, 1.0f)
                            topOverlay.alpha = (1.0f - progress * 2.5f).coerceIn(0f, 1.0f)
                            bottomOverlay.alpha = (1.0f - progress * 2.5f).coerceIn(0f, 1.0f)
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        handler.removeCallbacks(holdRunnable)
                        viewPager.isUserInputEnabled = true

                        if (isHolding) {
                            isHolding = false
                            listener.onLongPressEnd()
                        } else if (isDraggingToDismiss) {
                            isDraggingToDismiss = false
                            val screenH = resources.displayMetrics.heightPixels.toFloat()
                            if (Math.abs(viewPager.translationY) > screenH * 0.10f && !isClosing) {
                                startExitAnimation()
                            } else {
                                viewPager.animate().cancel()
                                viewPager.animate()
                                    .translationY(0f)
                                    .scaleX(1.0f)
                                    .scaleY(1.0f)
                                    .setDuration(240)
                                    .setInterpolator(FastOutSlowInInterpolator())
                                    .start()

                                vMediaBackdrop.animate().cancel()
                                vMediaBackdrop.animate()
                                    .alpha(1f)
                                    .setDuration(240)
                                    .start()

                                ivBlurredBackground.animate().cancel()
                                ivBlurredBackground.animate()
                                    .alpha(0.6f)
                                    .setDuration(240)
                                    .start()

                                if (areControlsVisible) {
                                    topOverlay.animate().cancel()
                                    topOverlay.animate().alpha(1f).translationY(0f).setDuration(200).start()
                                    bottomOverlay.animate().cancel()
                                    bottomOverlay.animate().alpha(1f).translationY(0f).setDuration(200).start()
                                }
                            }
                        } else {
                            val dx = Math.abs(event.x - startX)
                            val dy = Math.abs(event.y - startY)
                            if (dx <= 20 && dy <= 20 && event.actionMasked == MotionEvent.ACTION_UP) {
                                handleEdgeOrCenterTap(event.x, v.width.toFloat())
                            }
                        }
                        isHolding = false
                    }
                }
                true
            }
        }

        fun bind(item: ChatMessage, isActive: Boolean) {
            releasePlayer()

            val isVid = item.isVideo || item.messageType == ChatMessage.MessageType.VIDEO

            if (isVid) {
                playerView.visibility = View.VISIBLE
                imageView.visibility = View.VISIBLE

                playerView.resizeMode = if (isZoomed) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT

                val uriStr = item.imagePath
                if (!uriStr.isNullOrEmpty()) {
                    val uri = if (uriStr.startsWith("content://") || uriStr.startsWith("file://") || uriStr.startsWith("http://") || uriStr.startsWith("https://")) {
                        Uri.parse(uriStr)
                    } else {
                        val file = File(uriStr)
                        if (file.exists()) Uri.fromFile(file) else Uri.parse("file://$uriStr")
                    }

                    Glide.with(itemView.context)
                        .load(uri)
                        .dontAnimate()
                        .into(imageView)

                    val audioAttributes = AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build()

                    val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
                        .setBufferDurationsMs(500, 30000, 250, 500)
                        .setPrioritizeTimeOverSizeThresholds(true)
                        .build()

                    player = ExoPlayer.Builder(itemView.context)
                        .setAudioAttributes(audioAttributes, true)
                        .setLoadControl(loadControl)
                        .setSeekParameters(SeekParameters.CLOSEST_SYNC)
                        .build()

                    playerView.player = player
                    player!!.setMediaItem(MediaItem.fromUri(uri))
                    player!!.repeatMode = Player.REPEAT_MODE_ONE
                    player!!.prepare()

                    if (isActive) {
                        player!!.playWhenReady = true
                    } else {
                        player!!.playWhenReady = false
                        player!!.pause()
                    }

                    player!!.addListener(object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (bindingAdapterPosition == viewPager.currentItem) {
                                if (playbackState == Player.STATE_READY) {
                                    imageView.visibility = View.GONE
                                    onPlayerActiveAndReady(player!!, bindingAdapterPosition)
                                }
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            Log.e("MediaPlayer", "ExoPlayer error on pos $bindingAdapterPosition: ${error.message}", error)
                            if (bindingAdapterPosition == viewPager.currentItem && !isClosing && isActive) {
                                showIslandBadge("Ошибка воспроизведения видео")
                            }
                        }
                    })
                }
            } else {
                playerView.visibility = View.GONE
                imageView.visibility = View.VISIBLE

                val path = item.imagePath ?: ""
                val isGif = path.lowercase(Locale.US).endsWith(".gif") || path.lowercase(Locale.US).contains("gif")

                val model: Any? = if (path.isNotEmpty()) {
                    parseAvatarModelAndFile(path).first ?: Uri.parse(path)
                } else null

                if (isGif && model != null) {
                    Glide.with(itemView.context)
                        .asGif()
                        .load(model)
                        .dontAnimate()
                        .error(R.drawable.ic_person)
                        .into(imageView)
                } else if (item.imageBitmap != null) {
                    imageView.setImageBitmap(item.imageBitmap)
                } else if (model != null) {
                    Glide.with(itemView.context)
                        .load(model)
                        .dontAnimate()
                        .error(R.drawable.ic_person)
                        .into(imageView)
                } else {
                    imageView.setImageResource(R.drawable.ic_person)
                }
            }
        }

        fun releasePlayer() {
            player?.release()
            player = null
            playerView.player = null
        }
    }
}
