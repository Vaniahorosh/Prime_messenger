package com.messenger.prime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.toColorInt
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.google.android.material.card.MaterialCardView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.google.android.material.slider.Slider
import com.messenger.prime.databinding.ActivityPhotoEditorContentBinding
import com.messenger.prime.databinding.DialogColorPickerBinding
import com.messenger.prime.shapes.M3EShapes
import eightbitlab.com.blurview.BlurView
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class PhotoEditorActivity : AppCompatActivity() {

    private data class FilterPreset(
        val name: String,
        val brightness: Float,
        val contrast: Float,
        val saturation: Float,
        val temperature: Float,
        val tint: Float
    )

    private data class MediaEditState(
        val brightness: Float = 0f,
        val contrast: Float = 1f,
        val saturation: Float = 1f,
        val temperature: Float = 0f,
        val tint: Float = 0f,
        val activeFilterPresetIndex: Int = 0,
        val rotationAngle: Float = 0f,
        val perspectiveFactor: Float = 0f,
        val isMirrored: Boolean = false,
        val mainMatrixValues: List<Float>? = null,
        val baselineMatrixValues: List<Float>? = null,
        val selectedAspectIndex: Int = 0,
        val isCropFrameActive: Boolean = false,
        val cropNormalizedRect: RectF? = null,
        val drawingSnapshot: DrawingView.Snapshot? = null,
        val trimStartMs: Long = 0L,
        val trimEndMs: Long = 0L,
        val videoDurationMs: Long = 0L,
        val videoSpeed: Float = 1.0f,
        val isVideoMuted: Boolean = false,
        val sourceWidth: Int = 0,
        val sourceHeight: Int = 0,
        val editedOutputUri: Uri? = null,
        val editedIsVideo: Boolean = false
    ) {
        fun hasAnyEdits(isVideo: Boolean): Boolean {
            val matrixModified = mainMatrixValues != null && baselineMatrixValues != null &&
                mainMatrixValues != baselineMatrixValues
            val colorModified = brightness != 0f || contrast != 1f || saturation != 1f || temperature != 0f || tint != 0f
            val geomModified = rotationAngle != 0f || perspectiveFactor != 0f || isMirrored ||
                isCropFrameActive || cropNormalizedRect != null || matrixModified
            val drawModified = drawingSnapshot != null && drawingSnapshot.paths.isNotEmpty()
            val trimModified = isVideo && videoDurationMs > 0L && (trimStartMs > 60L || trimEndMs < videoDurationMs - 60L)
            val videoModified = isVideo && (trimModified || isVideoMuted || abs(videoSpeed - 1.0f) >= 0.01f)
            return colorModified || geomModified || drawModified || videoModified || editedOutputUri != null
        }
    }

    private var binding: ActivityPhotoEditorContentBinding? = null
    private var originalBitmap: Bitmap? = null
    private var activePhotoPickerSheet: PhotoPickerBottomSheet? = null

    // Галерея и множественный выбор прямо в редакторе
    private val mediaEntries = ArrayList<EditorMediaEntry>()
    private var currentMediaIndex = 0
    private var initialSessionIndex = 0
    private val checkedUriOrder = ArrayList<String>()
    private val editStatesByUri = HashMap<String, MediaEditState>()
    private var galleryStripAdapter: EditorGalleryStripAdapter? = null
    private var isOpenedFromGalleryPanel = false

    // Фильтры
    private var brightness = 0f
    private var contrast = 1f
    private var saturation = 1f
    private var temperature = 0f
    private var tint = 0f
    private var activeFilterPresetIndex = 0
    private var filterAnimator: ValueAnimator? = null
    private val filterPresetViews = ArrayList<TextView>()

    private val filterPresets = listOf(
        FilterPreset("Оригинал", 0f, 1f, 1f, 0f, 0f),
        FilterPreset("Яркий", 10f, 1.18f, 1.24f, 4f, 0f),
        FilterPreset("Тёплый", 4f, 1.08f, 1.10f, 18f, 2f),
        FilterPreset("Холодный", 2f, 1.08f, 0.96f, -18f, -2f),
        FilterPreset("Кино", -6f, 1.24f, 0.84f, 8f, -4f),
        FilterPreset("Ч/Б", 4f, 1.22f, 0f, 0f, 0f)
    )

    // Трансформация
    private var rotationAngle = 0f
    private var perspectiveFactor = 0f
    private var isMirrored = false
    private var isSyncingScaleSlider = false

    // Кисть
    private var brushSize = 20f
    private var brushHardness = 1.0f
    private var currentBrushColor = Color.RED
    private var currentToolIndex = -1
    private var activeToolGroupView: View? = null
    private var isImeCurrentlyVisible = false
    private var isTabletSideInspectorActive = false
    private var lastSafeTopPx = 0
    private var lastSafeBottomPx = 0
    private var topActionsShouldBeVisible: Boolean? = null

    private val isTabletLayout: Boolean
        get() = binding?.tabletNavRail != null

    private var isProfilePhoto = false
    private var isStickerMode = false
    private var isCropFrameActive = false
    private var selectedAspectIndex = 0
    private var contactNameExtra: String? = null
    private var isHdQuality = true
    @Volatile
    private var isSaving = false

    // Видео-редактор
    private var isVideoMode = false
    private var exoPlayer: ExoPlayer? = null
    private var isPlayerListenerAttached = false
    private var videoSurface: Surface? = null
    private var videoDurationMs = 0L
    private var trimStartMs = 0L
    private var trimEndMs = 0L
    private var wasPlayingBeforeTimelineDrag = false
    private var isTrimDragging = false
    private var videoSpeed = 1.0f
    private var isVideoMuted = false
    private var videoDisplayWidth = 0
    private var videoDisplayHeight = 0
    private var isScrubbingTimeline = false
    private var lastScrubSeekElapsedMs = 0L
    private var cachedMediaFileSize = 0L
    private var loadedTrimmerUri: Uri? = null
    private var loadedTrimmerDurMs = 0L
    private var pendingTrimmerUri: Uri? = null
    private var pendingTrimmerDurMs: Long = 0L
    private var isFirstMediaLoad = true
    private var hasRenderedFirstVideoFrame = false
    private var isHeroAnimating = false
    private var isCanvasTransitioning = false
    private var hasUserToggledCheckmarks = false
    private var carouselDownX = 0f
    private var carouselDownY = 0f
    private var exportCancelFlag = AtomicBoolean(false)
    private val mediaLoadGeneration = AtomicInteger(0)
    private var pendingVideoSetupRunnable: Runnable? = null
    private var panelHeightAnimator: ValueAnimator? = null
    private var matrixAnimator: ValueAnimator? = null
    private var isAnimatingToBaseline = false
    private val visibleCanvasBounds = RectF()
    private val lastCanvasBoundsRect = RectF()
    private var pendingViewportRefitRunnable: Runnable? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newFixedThreadPool(2)

    // Плавный Hero-переход из панели вложений
    private var sourceRect: Rect? = null
    private var sourceCornerRadiusPx: Float = 0f
    private var initialMediaAspect: Float = 0f
    private var isClosingHero = false
    private var heroAnimator: ValueAnimator? = null
    private val heroClipLocalRect = RectF()
    private var heroClipLocalRadius = 0f
    private var isHeroClipping = false
    private val heroEnterInterpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
    private val heroOutlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            if (!isHeroClipping) {
                outline.setRect(0, 0, view.width, view.height)
                return
            }
            val l = heroClipLocalRect.left.toInt().coerceIn(0, view.width)
            val t = heroClipLocalRect.top.toInt().coerceIn(0, view.height)
            val r = heroClipLocalRect.right.toInt().coerceIn(l, view.width)
            val b = heroClipLocalRect.bottom.toInt().coerceIn(t, view.height)
            val maxR = minOf((r - l) / 2f, (b - t) / 2f).coerceAtLeast(0f)
            outline.setRoundRect(l, t, r, b, heroClipLocalRadius.coerceIn(0f, maxR))
        }
    }

    // Матрицы для трансформации фото/видео и свайпа между медиа
    private val mainMatrix = Matrix()
    private val baselineMatrix = Matrix()
    private val savedMatrix = Matrix()
    private val startPoint = PointF()
    private val midPoint = PointF()
    private var oldDist = 1f
    private var mode = NONE
    private var isSwipingCarousel = false
    private var carouselSwipeLastDx = 0f

    data class EditorMediaEntry(
        val uri: Uri,
        val isVideo: Boolean = false,
        val durationStr: String? = null,
        val sizeBytes: Long = 0L,
        val displayName: String? = null
    )

    companion object {
        private const val NONE = 0
        private const val DRAG = 1
        private const val ZOOM = 2
        private const val PIPETTE = 3
        private const val CAROUSEL_SWIPE = 4

        private const val MIN_ZOOM = 0.15f
        private const val MAX_ZOOM = 5.0f

        const val EXTRA_RECT = "EXTRA_RECT"
        const val EXTRA_CORNER_RADIUS_PX = "EXTRA_CORNER_RADIUS_PX"
        const val EXTRA_MEDIA_ASPECT = "EXTRA_MEDIA_ASPECT"
        const val EXTRA_RESULT_MEDIA_LIST = "EXTRA_RESULT_MEDIA_LIST"
        const val EXTRA_RESULT_MEDIA_IS_VIDEO = "EXTRA_RESULT_MEDIA_IS_VIDEO"
        const val EXTRA_SYNC_SELECTED_URIS = "EXTRA_SYNC_SELECTED_URIS"

        private var pendingGalleryEntries: List<EditorMediaEntry>? = null
        private var pendingStartIndex: Int = 0
        private var pendingSelectedUris: List<String>? = null
        private var pendingFromGalleryPanel: Boolean = false

        @JvmStatic
        fun setGallerySession(
            entries: List<EditorMediaEntry>,
            startIndex: Int,
            selectedUris: List<String>,
            fromGalleryPanel: Boolean = true
        ) {
            pendingGalleryEntries = entries
            pendingStartIndex = startIndex
            pendingSelectedUris = selectedUris
            pendingFromGalleryPanel = fromGalleryPanel
        }

        @JvmStatic
        fun clearGallerySession() {
            pendingGalleryEntries = null
            pendingStartIndex = 0
            pendingSelectedUris = null
            pendingFromGalleryPanel = false
        }
    }

    private var isGifMode = false
    private var originalUri: Uri? = null
    private var lastVideoBlurRefreshMs = 0L

    private val playheadPollRunnable = object : Runnable {
        @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
        override fun run() {
            val b = binding
            val player = exoPlayer
            if (isVideoMode && player != null && b != null) {
                val pos = player.currentPosition
                if (!isScrubbingTimeline && !isTrimDragging) {
                    if (trimEndMs > trimStartMs && pos >= trimEndMs) {
                        player.setSeekParameters(SeekParameters.EXACT)
                        player.seekTo(trimStartMs)
                        b.videoTimelineTrimmer.setPlayheadPosition(trimStartMs)
                        b.tvTrimPlayheadTime.text = formatVideoTime(trimStartMs)
                    } else {
                        b.videoTimelineTrimmer.setPlayheadPosition(pos)
                        b.tvTrimPlayheadTime.text = formatVideoTime(pos)
                    }
                }
                if (player.isPlaying) {
                    val now = SystemClock.uptimeMillis()
                    if (now - lastVideoBlurRefreshMs >= 90L) {
                        lastVideoBlurRefreshMs = now
                        refreshChromeBlurOnce(b)
                    }
                    mainHandler.postDelayed(this, 33L)
                }
            }
        }
    }

    private val galleryPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            activePhotoPickerSheet?.refreshMedia()
        }

    private val pickMediaLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            if (uri != null) {
                binding?.let { loadMediaUriIntoEditor(it, uri) }
            } else if (originalUri == null) {
                finish()
            }
        }

    private fun updateBackCallbackState() {
        backCallback.isEnabled = (currentToolIndex != -1 || mode == PIPETTE || sourceRect != null || isOpenedFromGalleryPanel)
    }

    private val backCallback = object : OnBackPressedCallback(false) {
        private val backInterpolator = FastOutSlowInInterpolator()

        override fun handleOnBackStarted(backEvent: BackEventCompat) {
            if (mode == PIPETTE || currentToolIndex == -1) return
            binding?.groupSlidersContainer?.animate()?.cancel()
        }

        override fun handleOnBackProgressed(backEvent: BackEventCompat) {
            if (mode == PIPETTE || currentToolIndex == -1) return
            if (PrimeTransitions.areAnimationsDisabled(this@PhotoEditorActivity)) return
            val b = binding ?: return
            if (b.groupSlidersContainer.visibility != View.VISIBLE) return
            val eased = backInterpolator.getInterpolation(backEvent.progress.coerceIn(0f, 1f))
            val density = resources.displayMetrics.density
            if (isTabletSideInspectorActive) {
                b.groupSlidersContainer.translationX = -56f * density * eased
            } else {
                b.groupSlidersContainer.translationY = 56f * density * eased
            }
            b.groupSlidersContainer.alpha = 1f - (0.55f * eased)
        }

        override fun handleOnBackCancelled() {
            val b = binding ?: return
            if (b.groupSlidersContainer.visibility == View.VISIBLE) {
                b.groupSlidersContainer.animate()
                    .translationX(0f)
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(180L)
                    .setInterpolator(backInterpolator)
                    .start()
            }
        }

        override fun handleOnBackPressed() {
            if (mode == PIPETTE) {
                mode = NONE
                updateBackCallbackState()
                return
            }
            if (currentToolIndex != -1) {
                binding?.let { b ->
                    val activeGroup = when (currentToolIndex) {
                        0 -> b.layoutGroupLight
                        1 -> b.layoutGroupGeometry
                        2 -> b.layoutGroupBrush
                        3 -> b.layoutGroupVideoTrim
                        else -> null
                    }
                    if (activeGroup != null) {
                        toggleToolGroup(b, activeGroup, defaultTitle())
                    }
                }
                updateBackCallbackState()
                return
            }
            startExitAndFinish()
        }
    }

    private val chatDeletedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val navIntent = Intent(this@PhotoEditorActivity, ChatListActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(navIntent)
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, backCallback)

        sourceRect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RECT, Rect::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RECT)
        }
        sourceCornerRadiusPx = intent.getFloatExtra(EXTRA_CORNER_RADIUS_PX, 12f * resources.displayMetrics.density)
        initialMediaAspect = intent.getFloatExtra(EXTRA_MEDIA_ASPECT, 0f)

        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.setFormat(PixelFormat.TRANSLUCENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try { setTranslucent(true) } catch (_: Throwable) {}
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        setupEdgeToEdge(isDarkIcons = false)

        val b = ActivityPhotoEditorContentBinding.inflate(layoutInflater)
        binding = b
        setContentView(b.root)

        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        isProfilePhoto = intent.getBooleanExtra("IS_PROFILE_PHOTO", false)
        isStickerMode = intent.getBooleanExtra("IS_STICKER_MODE", false)
        isCropFrameActive = isProfilePhoto || isStickerMode
        selectedAspectIndex = if (isCropFrameActive) 2 else 0
        contactNameExtra = intent.getStringExtra("EXTRA_CONTACT_NAME")
        isHdQuality = intent.getBooleanExtra("IS_HD_QUALITY", true)
        val initialCaption = intent.getStringExtra("EXTRA_CAPTION")

        // Забираем переданную галерею (если открыто из панели вложений)
        val sessionEntries = pendingGalleryEntries
        val sessionStart = pendingStartIndex
        val sessionSelected = pendingSelectedUris
        isOpenedFromGalleryPanel = pendingFromGalleryPanel
        clearGallerySession()

        if (!isProfilePhoto && !isStickerMode && !sessionEntries.isNullOrEmpty()) {
            mediaEntries.clear()
            mediaEntries.addAll(sessionEntries)
            currentMediaIndex = sessionStart.coerceIn(0, mediaEntries.lastIndex)
            initialSessionIndex = currentMediaIndex
            checkedUriOrder.clear()
            sessionSelected?.forEach { if (!checkedUriOrder.contains(it)) checkedUriOrder.add(it) }
        }

        setupBlurChrome(b)
        setupTitleSwitcher(b)
        setupCropOverlay(b)
        setupAspectSelector(b)
        setupFilterPresets(b)
        setupBrushQuickSwatches(b)
        setupGalleryStrip(b)
        applyAccentColors(b)
        setupInsetsAndHeights(b)
        setCropFrameVisible(b, isCropFrameActive)

        // В обычном редакторе вместо «Выбрать другое фото» — отметка выбора прикрепления справа
        if (isProfilePhoto || isStickerMode) {
            b.btnPickAnotherPhoto.visibility = View.VISIBLE
            b.flAttachCheck.visibility = View.GONE
        } else {
            b.btnPickAnotherPhoto.visibility = View.GONE
            b.flAttachCheck.visibility = View.VISIBLE
        }

        if (isProfilePhoto) {
            b.tsEditorTitle.setText("Аватар профиля")
            b.layoutCaptionContainer.visibility = View.GONE
            b.btnHdQualityToggle.visibility = View.GONE
            b.layoutCropSection.visibility = View.GONE
            b.cropOverlayView.setCircularMode(true)
            b.cropOverlayView.setLockedAspectRatio(1f, allowEdgeUnlock = false)
        } else if (isStickerMode) {
            b.tsEditorTitle.setText("Редактор стикера")
            b.layoutCaptionContainer.visibility = View.GONE
            b.btnHdQualityToggle.visibility = View.GONE
            b.layoutCropSection.visibility = View.VISIBLE
            selectCropPreset(b, 2, animate = false)
        } else {
            b.tsEditorTitle.setText(defaultTitle())
            b.layoutCaptionContainer.visibility = View.VISIBLE
            b.btnHdQualityToggle.visibility = View.VISIBLE
            if (!initialCaption.isNullOrBlank()) {
                b.etCaption.setText(initialCaption)
            }
        }

        setupListeners(b)
        updateNumericLabels(b)
        updateToolHighlight(b)
        updateAttachCheckUi(b, animate = false)

        val uriString = intent.getStringExtra("EXTRA_IMAGE_URI") ?: intent.dataString
        val initialUri = mediaEntries.getOrNull(currentMediaIndex)?.uri
            ?: uriString?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }

        val shouldRunHeroEnter = savedInstanceState == null &&
            !PrimeTransitions.areAnimationsDisabled(this) &&
            sourceRect != null &&
            initialUri != null
        if (shouldRunHeroEnter) {
            isHeroAnimating = true
        }

        if (initialUri != null) {
            if (!isProfilePhoto && !isStickerMode && mediaEntries.isEmpty()) {
                mediaEntries.add(
                    EditorMediaEntry(
                        uri = initialUri,
                        isVideo = isVideoUri(initialUri, try { contentResolver.getType(initialUri) } catch (_: Exception) { null }, true)
                    )
                )
                currentMediaIndex = 0
                initialSessionIndex = 0
                loadAdditionalGalleryEntriesAsync(b, initialUri)
            }
            loadMediaUriIntoEditor(b, initialUri, allowIntentVideoHint = true)
        } else {
            b.root.post { showPhotoPicker(b) }
        }

        if (savedInstanceState == null && !PrimeTransitions.areAnimationsDisabled(this)) {
            if (shouldRunHeroEnter) {
                prepareHeroEnter(b)
            } else {
                prepareSoftFadeEnter(b)
            }
        }

        updateBackCallbackState()

        val filter = IntentFilter("com.messenger.prime.CHAT_DELETED")
        ContextCompat.registerReceiver(this, chatDeletedReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onResume() {
        super.onResume()
        binding?.let { b ->
            refreshChromeBlurOnce(b)
            if (isVideoMode) {
                b.videoPreviewView.onResume()
            }
        }
    }

    override fun onPause() {
        binding?.let { b ->
            toggleChromeBlurAutoUpdate(b, false)
            if (isVideoMode) {
                exoPlayer?.pause()
                mainHandler.removeCallbacks(playheadPollRunnable)
                b.videoPreviewView.onPause()
            }
        }
        super.onPause()
    }

    override fun onDestroy() {
        heroAnimator?.cancel()
        filterAnimator?.cancel()
        panelHeightAnimator?.cancel()
        matrixAnimator?.cancel()
        pendingVideoSetupRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingVideoSetupRunnable = null
        pendingViewportRefitRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingViewportRefitRunnable = null
        mainHandler.removeCallbacksAndMessages(null)
        releaseVideoPlayer(binding, releaseEngine = true)
        binding?.videoTimelineTrimmer?.release()
        ioExecutor.shutdownNow()
        try { unregisterReceiver(chatDeletedReceiver) } catch (_: Exception) {}
        try {
            originalBitmap?.recycle()
            originalBitmap = null
        } catch (_: Throwable) {}
        super.onDestroy()
    }

    private fun defaultTitle(): String {
        return when {
            isProfilePhoto -> "Аватар профиля"
            isStickerMode -> "Редактор стикера"
            !contactNameExtra.isNullOrBlank() -> contactNameExtra!!
            isVideoMode -> "Видеоредактор"
            else -> "Редактор"
        }
    }

    private fun setupBlurChrome(b: ActivityPhotoEditorContentBinding) {
        val overlayDark = "#990B0F17".toColorInt()
        val overlayPanel = "#B30E131D".toColorInt()
        val rawBg = window.decorView.background
        val bg = if (rawBg != null && (rawBg !is ColorDrawable || Color.alpha(rawBg.color) >= 255)) {
            rawBg
        } else {
            ColorDrawable("#0B0F17".toColorInt())
        }

        val pills = buildList {
            add(b.blurTopBack)
            add(b.blurTopTitle)
            add(b.blurTopPick)
            add(b.topActionsLayout)
            add(b.blurCaptionBox)
            add(b.blurGalleryStrip)
            add(b.blurVideoPlayOverlay)
            if (!isTabletLayout) add(b.toolsLayout)
        }
        pills.forEach { blurView ->
            blurView.setupBlur(b.photoEditorRoot, 20f, overlayDark, bg)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                blurView.applyM3EPathProvider(M3EShapes::pill)
            }
        }

        b.tabletNavRail?.setupBlur(b.photoEditorRoot, 22f, overlayPanel, bg)
        b.groupSlidersContainer.setupBlur(b.photoEditorRoot, 22f, overlayPanel, bg)
        b.blurExportCard.setupBlur(b.photoEditorRoot, 24f, overlayPanel, bg)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            b.btnDone.applyM3EPathProvider(M3EShapes::pill)
        }
    }

    private fun toggleChromeBlurAutoUpdate(b: ActivityPhotoEditorContentBinding, enabled: Boolean) {
        buildList<BlurView> {
            add(b.blurTopBack)
            add(b.blurTopTitle)
            add(b.blurTopPick)
            add(b.topActionsLayout)
            add(b.groupSlidersContainer)
            add(b.blurCaptionBox)
            add(b.blurGalleryStrip)
            add(b.blurVideoPlayOverlay)
            add(b.blurExportCard)
            b.tabletNavRail?.let { add(it) }
            if (!isTabletLayout) add(b.toolsLayout)
        }.forEach { setBlurAutoUpdateSafe(it, enabled) }
    }

    private fun refreshChromeBlurOnce(b: ActivityPhotoEditorContentBinding) {
        toggleChromeBlurAutoUpdate(b, true)
        b.photoEditorRoot.postOnAnimation {
            if (!isDestroyed && !isFinishing) {
                // Оставляем autoUpdate выключенным во время простоя/видео, чтобы 30fps тики таймлайна
                // и перетаскивание слайдеров не вызывали перерисовку всех BlurView на каждый кадр
                toggleChromeBlurAutoUpdate(b, false)
            }
        }
    }

    private fun updateTabletInspectorPlacement(b: ActivityPhotoEditorContentBinding) {
        if (!isTabletLayout) return
        val density = resources.displayMetrics.density
        val widthPx = b.photoEditorRoot.width
        val widthDp = if (widthPx > 0) (widthPx / density) else resources.configuration.screenWidthDp.toFloat()
        val sideInspector = widthDp >= 760f
        if (sideInspector == isTabletSideInspectorActive && b.groupSlidersContainer.tag != null) return

        isTabletSideInspectorActive = sideInspector
        b.groupSlidersContainer.tag = sideInspector
        val lp = b.groupSlidersContainer.layoutParams as? ConstraintLayout.LayoutParams ?: return
        if (sideInspector) {
            lp.width = (304 * density).toInt()
            lp.matchConstraintMaxWidth = 0
            lp.height = ConstraintLayout.LayoutParams.WRAP_CONTENT
            lp.constrainedHeight = true
            lp.startToEnd = R.id.tabletNavRail
            lp.startToStart = ConstraintLayout.LayoutParams.UNSET
            lp.endToEnd = ConstraintLayout.LayoutParams.UNSET
            lp.topToBottom = R.id.topBar
            lp.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
            lp.bottomToTop = ConstraintLayout.LayoutParams.UNSET
            lp.verticalBias = 0.42f
            lp.marginStart = (12 * density).toInt()
            lp.marginEnd = 0
            lp.topMargin = (12 * density).toInt()
            lp.bottomMargin = lastSafeBottomPx + (16 * density).toInt()
        } else {
            lp.width = 0
            lp.matchConstraintMaxWidth = (520 * density).toInt()
            lp.height = ConstraintLayout.LayoutParams.WRAP_CONTENT
            lp.constrainedHeight = true
            lp.startToEnd = R.id.tabletNavRail
            lp.startToStart = ConstraintLayout.LayoutParams.UNSET
            lp.endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            lp.topToBottom = ConstraintLayout.LayoutParams.UNSET
            lp.bottomToBottom = ConstraintLayout.LayoutParams.UNSET
            lp.bottomToTop = R.id.bottomStackContainer
            lp.verticalBias = 1.0f
            lp.marginStart = (12 * density).toInt()
            lp.marginEnd = (16 * density).toInt()
            lp.topMargin = (8 * density).toInt()
            lp.bottomMargin = (10 * density).toInt()
        }
        b.groupSlidersContainer.layoutParams = lp
    }

    private fun updateScrollMaxHeight(b: ActivityPhotoEditorContentBinding) {
        val density = resources.displayMetrics.density
        val maxPanelHeight = if (isTabletLayout && isTabletSideInspectorActive) {
            (resources.displayMetrics.heightPixels * 0.66f).toInt()
                .coerceIn((280 * density).toInt(), (580 * density).toInt())
        } else {
            (resources.displayMetrics.heightPixels * 0.34f).toInt()
                .coerceIn((200 * density).toInt(), (320 * density).toInt())
        }
        b.scrollToolControls.maxHeightPx = maxPanelHeight
    }

    private fun setupInsetsAndHeights(b: ActivityPhotoEditorContentBinding) {
        val density = resources.displayMetrics.density
        b.topBar.updatePadding(top = getStatusBarHeight() + (if (isTabletLayout) 12 else 8) * density.toInt())
        updateScrollMaxHeight(b)

        if (isTabletLayout) {
            updateTabletInspectorPlacement(b)
            b.photoEditorRoot.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
                if ((right - left) != (oldRight - oldLeft)) {
                    b.photoEditorRoot.post {
                        updateTabletInspectorPlacement(b)
                        updateScrollMaxHeight(b)
                    }
                }
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(b.photoEditorRoot) { _, windowInsets ->
            val sysBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime())
            val imeVisible = windowInsets.isVisible(WindowInsetsCompat.Type.ime())

            val safeTop = maxOf(sysBars.top, cutout.top).takeIf { it > 0 } ?: getStatusBarHeight()
            val safeNavBottom = maxOf(sysBars.bottom, cutout.bottom)
            val safeBottom = maxOf(safeNavBottom, ime.bottom)
            lastSafeTopPx = safeTop
            lastSafeBottomPx = safeNavBottom

            b.photoEditorRoot.updatePadding(left = cutout.left, right = cutout.right)
            b.topBar.updatePadding(top = safeTop + (if (isTabletLayout) 12 else 8) * density.toInt())
            b.bottomStackContainer.updatePadding(bottom = safeBottom + (if (isTabletLayout) 16 else 12) * density.toInt())

            if (isTabletLayout) {
                (b.blurTopBack.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                    val targetTop = safeTop + (12 * density).toInt()
                    if (lp.topMargin != targetTop) {
                        lp.topMargin = targetTop
                        b.blurTopBack.layoutParams = lp
                    }
                }
                (b.tabletNavRail?.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                    val targetBottom = safeNavBottom + (16 * density).toInt()
                    if (lp.bottomMargin != targetBottom) {
                        lp.bottomMargin = targetBottom
                        b.tabletNavRail.layoutParams = lp
                    }
                }
                (b.canvasWorkspace?.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                    val targetTop = safeTop + (80 * density).toInt()
                    val targetBottom = safeNavBottom + (88 * density).toInt()
                    if (lp.topMargin != targetTop || lp.bottomMargin != targetBottom) {
                        lp.topMargin = targetTop
                        lp.bottomMargin = targetBottom
                        b.canvasWorkspace.layoutParams = lp
                    }
                }
                if (isTabletSideInspectorActive) {
                    (b.groupSlidersContainer.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                        val targetBottom = safeNavBottom + (16 * density).toInt()
                        if (lp.bottomMargin != targetBottom) {
                            lp.bottomMargin = targetBottom
                            b.groupSlidersContainer.layoutParams = lp
                        }
                    }
                }
            }

            if (isImeCurrentlyVisible != imeVisible) {
                isImeCurrentlyVisible = imeVisible
                if (imeVisible) {
                    if (!isTabletLayout) {
                        b.toolsRow.visibility = View.GONE
                    }
                    b.blurGalleryStrip.visibility = View.GONE
                    b.groupSlidersContainer.visibility = View.GONE
                } else {
                    if (!isGifMode) {
                        b.toolsRow.visibility = View.VISIBLE
                        if (currentToolIndex != -1) {
                            b.groupSlidersContainer.visibility = View.VISIBLE
                        } else {
                            updateGalleryStripVisibility(b)
                        }
                    }
                }
            }
            b.photoEditorRoot.post {
                updateCropOverlaySafeBounds(b)
                scheduleViewportRefit(b, animate = false)
            }
            windowInsets
        }
        val refitOnLayoutChange = View.OnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (left != oldLeft || top != oldTop || right != oldRight || bottom != oldBottom) {
                val shouldAnimate = panelHeightAnimator?.isRunning != true && !isFirstMediaLoad && !isHeroAnimating
                if (panelHeightAnimator?.isRunning != true) {
                    scheduleViewportRefit(b, animate = shouldAnimate)
                }
            }
        }
        b.photoEditorRoot.addOnLayoutChangeListener(refitOnLayoutChange)
        b.bottomStackContainer.addOnLayoutChangeListener(refitOnLayoutChange)
        b.canvasWorkspace?.addOnLayoutChangeListener(refitOnLayoutChange)
        if (isTabletLayout) {
            b.groupSlidersContainer.addOnLayoutChangeListener(refitOnLayoutChange)
        }
        ViewCompat.requestApplyInsets(b.photoEditorRoot)
    }

    private var activeRestoreState: MediaEditState? = null

    private fun loadMediaUriIntoEditor(
        b: ActivityPhotoEditorContentBinding,
        uri: Uri,
        allowIntentVideoHint: Boolean = false,
        restoreState: MediaEditState? = null,
        preserveToolGroup: Boolean = false
    ) {
        val wasFirstLoad = isFirstMediaLoad
        isFirstMediaLoad = false
        val loadGen = mediaLoadGeneration.incrementAndGet()
        pendingVideoSetupRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingVideoSetupRunnable = null

        originalUri = uri
        activeRestoreState = restoreState
        cachedMediaFileSize = 0L
        hasRenderedFirstVideoFrame = false
        pendingTrimmerUri = null
        pendingTrimmerDurMs = 0L
        filterAnimator?.cancel()
        matrixAnimator?.cancel()
        releaseVideoPlayer(b, releaseEngine = false)

        val uriLower = uri.toString().lowercase(Locale.ROOT)
        val mime = try { contentResolver.getType(uri) } catch (_: Exception) { null }
        isGifMode = uriLower.endsWith(".gif") ||
            uriLower.contains("gif") ||
            "image/gif".equals(mime, ignoreCase = true) ||
            (uri.scheme == "file" && uri.path != null && File(uri.path!!).name.lowercase(Locale.ROOT).endsWith(".gif"))

        val entryHintVideo = mediaEntries.firstOrNull { it.uri == uri }?.isVideo == true
        isVideoMode = !isGifMode && !isProfilePhoto && !isStickerMode &&
            (entryHintVideo || isVideoUri(uri, mime, allowIntentVideoHint))

        if (isGifMode) {
            closeActiveToolPanelImmediate(b)
            b.videoPreviewView.clearFrame()
            b.videoPreviewView.visibility = View.GONE
            b.ivEditorPreview.visibility = View.VISIBLE
            b.ivEditorPreview.alpha = 1f
            b.ivEditorPreview.colorFilter = null
            b.ivEditorPreview.scaleType = ImageView.ScaleType.FIT_CENTER
            b.blurVideoPlayOverlay.visibility = View.GONE
            b.toolVideoTrim.visibility = View.GONE
            b.railItemVideoTrim?.visibility = View.GONE
            b.toolsRow.visibility = View.GONE
            b.toolsLayout.visibility = View.GONE
            b.toolsScroll.visibility = View.GONE
            b.tabletNavRail?.visibility = View.GONE
            b.groupSlidersContainer.visibility = View.GONE
            b.layoutCropSection.visibility = View.GONE
            b.cropOverlayView.visibility = View.GONE
            b.drawingView.isDrawingEnabled = false
            b.drawingView.visibility = View.GONE
            b.topActionsLayout.visibility = View.GONE
            topActionsShouldBeVisible = false
            b.tsEditorTitle.setText("GIF Просмотр")
            b.tvMediaInfo.visibility = View.GONE
            updateGalleryStripVisibility(b)

            Glide.with(this)
                .asGif()
                .load(uri)
                .into(b.ivEditorPreview)
            refreshChromeBlurOnce(b)
            return
        }

        // Закрываем панель видеообрезки, если переключились с видео на фото
        if (!isVideoMode && currentToolIndex == 3) {
            closeActiveToolPanelImmediate(b)
        } else if (!preserveToolGroup && currentToolIndex != -1) {
            closeActiveToolPanelImmediate(b)
        }

        b.ivEditorPreview.scaleType = ImageView.ScaleType.MATRIX
        if (restoreState != null) {
            brightness = restoreState.brightness
            contrast = restoreState.contrast
            saturation = restoreState.saturation
            temperature = restoreState.temperature
            tint = restoreState.tint
            activeFilterPresetIndex = restoreState.activeFilterPresetIndex
            rotationAngle = restoreState.rotationAngle
            perspectiveFactor = restoreState.perspectiveFactor
            isMirrored = restoreState.isMirrored
            videoSpeed = restoreState.videoSpeed
            isVideoMuted = restoreState.isVideoMuted
            trimStartMs = restoreState.trimStartMs
            trimEndMs = restoreState.trimEndMs
            videoDurationMs = restoreState.videoDurationMs
            isCropFrameActive = restoreState.isCropFrameActive
            selectedAspectIndex = restoreState.selectedAspectIndex
            b.drawingView.restoreSnapshot(restoreState.drawingSnapshot)
        } else {
            brightness = 0f; contrast = 1f; saturation = 1f; temperature = 0f; tint = 0f
            rotationAngle = 0f; perspectiveFactor = 0f; isMirrored = false
            activeFilterPresetIndex = 0
            videoSpeed = 1.0f
            isVideoMuted = false
            trimStartMs = 0L
            trimEndMs = 0L
            videoDurationMs = 0L
            isCropFrameActive = isProfilePhoto || isStickerMode
            selectedAspectIndex = if (isCropFrameActive) 2 else 0
            b.drawingView.clear()
        }

        isSyncingScaleSlider = true
        try {
            b.sliderBrightness.value = brightness.coerceIn(-100f, 100f)
            b.sliderContrast.value = contrast.coerceIn(0.5f, 2.0f)
            b.sliderSaturation.value = saturation.coerceIn(0f, 2.0f)
            b.sliderTemperature.value = temperature.coerceIn(-50f, 50f)
            b.sliderTint.value = tint.coerceIn(-50f, 50f)
            b.sliderRotate.value = rotationAngle.coerceIn(0f, 360f)
            b.sliderPerspective.value = perspectiveFactor.coerceIn(-0.5f, 0.5f)
        } finally {
            isSyncingScaleSlider = false
        }
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        b.btnFlipToggle.backgroundTintList = ColorStateList.valueOf(
            if (isMirrored) accentColor else "#22FFFFFF".toColorInt()
        )
        b.drawingView.isDrawingEnabled = (currentToolIndex == 2)
        b.drawingView.visibility = if (currentToolIndex == 2 || b.drawingView.hasHistory()) View.VISIBLE else View.GONE
        updateFilterPresetChips()
        updateSpeedChipsUi(b)
        updateMuteToggleUi(b)
        updateNumericLabels(b)

        b.toolsRow.visibility = if (!isTabletLayout && isImeCurrentlyVisible) View.GONE else View.VISIBLE
        if (isTabletLayout) {
            b.toolsLayout.visibility = View.GONE
            b.toolsScroll.visibility = View.GONE
            b.tabletNavRail?.visibility = View.VISIBLE
            b.tabletRailToolsGroup?.visibility = View.VISIBLE
        } else {
            b.toolsLayout.visibility = View.VISIBLE
            b.toolsScroll.visibility = View.VISIBLE
        }
        b.toolVideoTrim.visibility = if (isVideoMode) View.VISIBLE else View.GONE
        b.railItemVideoTrim?.visibility = if (isVideoMode) View.VISIBLE else View.GONE
        b.layoutCropSection.visibility = if (isProfilePhoto) View.GONE else View.VISIBLE

        if (currentToolIndex == -1) {
            b.tsEditorTitle.setText(defaultTitle())
        }

        updateCropPresetChips(b)
        b.cropOverlayView.setLockedAspectRatio(
            aspectRatioForPresetIndex(selectedAspectIndex),
            allowEdgeUnlock = !isProfilePhoto && !isStickerMode
        )
        setCropFrameVisible(b, isCropFrameActive)
        if (isCropFrameActive) {
            val norm = restoreState?.cropNormalizedRect
            if (norm != null) {
                b.cropOverlayView.restoreNormalizedCropRect(norm)
            } else {
                b.cropOverlayView.applyAspectRatio(aspectRatioForPresetIndex(selectedAspectIndex), animate = false)
            }
        }
        updateGalleryStripVisibility(b)

        if (isVideoMode) {
            // Держим превью-кадр на ivEditorPreview поверх GLSurfaceView до первого отрисованного видеокадра и окончания Hero-перехода
            b.ivEditorPreview.visibility = View.VISIBLE
            b.ivEditorPreview.alpha = 1f
            b.ivEditorPreview.colorFilter = null
            try {
                originalBitmap?.let { if (!it.isRecycled) it.recycle() }
                originalBitmap = null
            } catch (_: Throwable) {}

            // Быстрая установка превью кадра в точные границы рабочей области для плавного Hero и без скачка
            b.ivEditorPreview.scaleType = ImageView.ScaleType.MATRIX
            Glide.with(this)
                .asBitmap()
                .load(uri)
                .dontAnimate()
                .listener(object : RequestListener<Bitmap> {
                    override fun onLoadFailed(
                        e: GlideException?,
                        model: Any?,
                        target: Target<Bitmap>,
                        isFirstResource: Boolean
                    ): Boolean = false

                    override fun onResourceReady(
                        resource: Bitmap,
                        model: Any,
                        target: Target<Bitmap>?,
                        dataSource: DataSource,
                        isFirstResource: Boolean
                    ): Boolean {
                        if (isDestroyed || isFinishing || !isVideoMode || originalUri != uri) {
                            return true
                        }
                        val applyThumbMatrix = {
                            if (!isDestroyed && !isFinishing && isVideoMode && originalUri == uri && !hasRenderedFirstVideoFrame) {
                                b.ivEditorPreview.setImageBitmap(resource)
                                val fitMat = Matrix()
                                val savedVals = restoreState?.mainMatrixValues
                                if (savedVals != null && savedVals.size == 9 &&
                                    (restoreState.isCropFrameActive || savedVals != restoreState.baselineMatrixValues)
                                ) {
                                    fitMat.setValues(savedVals.toFloatArray())
                                } else {
                                    computeFitMatrixForDimensions(b, resource.width.toFloat(), resource.height.toFloat(), fitMat)
                                }
                                b.ivEditorPreview.imageMatrix = fitMat
                                b.ivEditorPreview.colorFilter = ColorMatrixColorFilter(getCurrentColorMatrix())
                            }
                        }
                        if (b.editorCanvasContainer.width > 0 && b.editorCanvasContainer.height > 0) {
                            applyThumbMatrix()
                        } else {
                            b.editorCanvasContainer.post { applyThumbMatrix() }
                        }
                        return true
                    }
                })
                .into(b.ivEditorPreview)

            if (isHeroAnimating) {
                b.videoPreviewView.visibility = View.GONE
            } else {
                b.videoPreviewView.visibility = View.VISIBLE
                b.videoPreviewView.onResume()
                b.ivEditorPreview.bringToFront()
                b.drawingView.bringToFront()
            }

            if (wasFirstLoad) {
                setupVideoPlayer(b, uri, true, restoreState, loadGen)
            } else {
                // Дебаунс тяжёлой инициализации видео при быстром перелистывании медиа
                val runnable = Runnable {
                    pendingVideoSetupRunnable = null
                    if (!isDestroyed && !isFinishing && mediaLoadGeneration.get() == loadGen && originalUri == uri && isVideoMode) {
                        setupVideoPlayer(b, uri, false, restoreState, loadGen)
                    }
                }
                pendingVideoSetupRunnable = runnable
                mainHandler.postDelayed(runnable, 110L)
            }
        } else {
            b.videoPreviewView.clearFrame()
            b.videoPreviewView.visibility = View.GONE
            b.blurVideoPlayOverlay.visibility = View.GONE
            b.ivEditorPreview.visibility = View.VISIBLE
            b.ivEditorPreview.alpha = 1f
            b.ivEditorPreview.scaleType = ImageView.ScaleType.MATRIX
            b.drawingView.bringToFront()

            val cachedSize = mediaEntries.firstOrNull { it.uri == uri }?.sizeBytes ?: 0L
            cachedMediaFileSize = cachedSize

            ioExecutor.execute {
                if (mediaLoadGeneration.get() != loadGen) return@execute
                val bmp = loadOptimizedBitmap(uri)
                if (mediaLoadGeneration.get() != loadGen) {
                    if (bmp != null && !bmp.isRecycled) try { bmp.recycle() } catch (_: Throwable) {}
                    return@execute
                }
                val sizeBytes = if (cachedSize > 0L) cachedSize else getFileSizeFromUri(uri)
                runOnUiThread {
                    if (isDestroyed || isFinishing || isVideoMode || originalUri != uri || mediaLoadGeneration.get() != loadGen) {
                        if (bmp != null && !bmp.isRecycled) try { bmp.recycle() } catch (_: Throwable) {}
                        return@runOnUiThread
                    }
                    try {
                        originalBitmap?.let { if (!it.isRecycled && it != bmp) it.recycle() }
                    } catch (_: Throwable) {}
                    originalBitmap = bmp
                    cachedMediaFileSize = sizeBytes

                    if (bmp != null) {
                        val sizeStr = if (sizeBytes > 0L) " • ~${formatFileSize(sizeBytes)}" else ""
                        b.tvMediaInfo.text = "${bmp.width}×${bmp.height}$sizeStr"
                        b.tvMediaInfo.visibility = View.VISIBLE
                        b.ivEditorPreview.setImageBitmap(bmp)

                        val applyInitialLayout = {
                            applyRestoredOrCenterMatrix(b, restoreState)
                            refreshChromeBlurOnce(b)
                        }

                        val targetLayoutView = b.canvasWorkspace ?: b.ivEditorPreview
                        val ready = b.ivEditorPreview.width > 0 && b.ivEditorPreview.height > 0 &&
                            (b.canvasWorkspace == null || (b.canvasWorkspace!!.width > 0 && b.canvasWorkspace!!.height > 0))
                        if (ready) {
                            applyInitialLayout()
                        } else {
                            targetLayoutView.viewTreeObserver.addOnGlobalLayoutListener(object : ViewTreeObserver.OnGlobalLayoutListener {
                                override fun onGlobalLayout() {
                                    targetLayoutView.viewTreeObserver.removeOnGlobalLayoutListener(this)
                                    if (!isDestroyed && !isFinishing && originalUri == uri && !isVideoMode) {
                                        applyInitialLayout()
                                    }
                                }
                            })
                        }
                    }
                }
            }
        }
        updateAttachCheckUi(b, animate = false)
        updateTopActionVisibility(b)
    }

    private fun revealVideoSurfaceIfReady(b: ActivityPhotoEditorContentBinding) {
        if (!isVideoMode || isHeroAnimating || !hasRenderedFirstVideoFrame) return
        if (b.ivEditorPreview.visibility == View.VISIBLE) {
            b.videoPreviewView.bringToFront()
            b.drawingView.bringToFront()
            b.ivEditorPreview.animate().cancel()
            b.ivEditorPreview.animate()
                .alpha(0f)
                .setDuration(110L)
                .withEndAction {
                    if (isVideoMode) {
                        b.ivEditorPreview.visibility = View.GONE
                        b.ivEditorPreview.setImageDrawable(null)
                        b.ivEditorPreview.alpha = 1f
                        b.ivEditorPreview.scaleType = ImageView.ScaleType.MATRIX
                        refreshChromeBlurOnce(b)
                    }
                }
                .start()
        } else {
            refreshChromeBlurOnce(b)
        }
    }

    private fun isVideoUri(uri: Uri, resolvedMime: String?, allowIntentHint: Boolean): Boolean {
        if (resolvedMime != null && resolvedMime.startsWith("video/", ignoreCase = true)) return true
        if (allowIntentHint) {
            if (intent.getBooleanExtra("IS_VIDEO_MODE", false)) return true
            if (intent.type?.startsWith("video/", ignoreCase = true) == true) return true
        }
        val uriLower = uri.toString().lowercase(Locale.ROOT)
        val pathLower = uri.path?.lowercase(Locale.ROOT).orEmpty()
        val videoExts = listOf(".mp4", ".mkv", ".mov", ".webm", ".3gp", ".m4v", ".avi", ".ts", ".flv")
        if (videoExts.any { uriLower.endsWith(it) || pathLower.endsWith(it) }) return true
        return false
    }

    private fun ensureExoPlayer(b: ActivityPhotoEditorContentBinding): ExoPlayer {
        val existing = exoPlayer
        if (existing != null) {
            existing.volume = if (isVideoMuted) 0f else 1f
            existing.playbackParameters = PlaybackParameters(videoSpeed)
            videoSurface?.let { existing.setVideoSurface(it) }
            return existing
        }

        val player = ExoPlayer.Builder(this).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            volume = if (isVideoMuted) 0f else 1f
            playbackParameters = PlaybackParameters(videoSpeed)
        }
        exoPlayer = player

        b.videoPreviewView.onSurfaceReady = { surface ->
            videoSurface = surface
            if (isVideoMode) {
                exoPlayer?.setVideoSurface(surface)
            }
        }
        b.videoPreviewView.onSurfaceReleased = {
            videoSurface = null
        }
        videoSurface?.let { player.setVideoSurface(it) }

        if (!isPlayerListenerAttached) {
            isPlayerListenerAttached = true
            player.addListener(object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (!isVideoMode) return
                    val restore = activeRestoreState
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        val dimensionsChanged = videoSize.width != videoDisplayWidth ||
                            videoSize.height != videoDisplayHeight
                        videoDisplayWidth = videoSize.width
                        videoDisplayHeight = videoSize.height
                        b.videoPreviewView.setVideoDimensions(videoSize.width, videoSize.height)
                        updateVideoInfoBadge(b)
                        if (dimensionsChanged) {
                            b.videoPreviewView.post {
                                if (!isVideoMode) return@post
                                applyRestoredOrCenterMatrix(b, restore)
                            }
                        }
                    }
                }

                override fun onRenderedFirstFrame() {
                    if (!isVideoMode) return
                    hasRenderedFirstVideoFrame = true
                    revealVideoSurfaceIfReady(b)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (!isVideoMode) return
                    val uri = originalUri ?: return
                    val restore = activeRestoreState
                    if (playbackState == Player.STATE_READY) {
                        val dur = player.duration
                        if (dur > 0L) {
                            videoDurationMs = dur
                            if (trimEndMs <= 0L || trimEndMs > dur) {
                                trimStartMs = 0L
                                trimEndMs = dur
                            }
                            scheduleOrLoadTrimmerSource(b, uri, dur)
                            if (restore != null && restore.trimEndMs > restore.trimStartMs) {
                                b.videoTimelineTrimmer.setTrimRange(trimStartMs, trimEndMs)
                            }
                            updateTrimLabels(b)
                            updateVideoInfoBadge(b)
                        }
                    } else if (playbackState == Player.STATE_ENDED) {
                        player.seekTo(trimStartMs)
                        player.play()
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    b.btnVideoPlayPause.setImageResource(
                        if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play
                    )
                    b.btnVideoPlayPause.contentDescription = if (isPlaying) "Пауза" else "Воспроизвести"
                    mainHandler.removeCallbacks(playheadPollRunnable)
                    if (isPlaying && isVideoMode) {
                        mainHandler.post(playheadPollRunnable)
                    }
                }
            })
        }
        return player
    }

    private fun scheduleOrLoadTrimmerSource(b: ActivityPhotoEditorContentBinding, uri: Uri, durMs: Long) {
        pendingTrimmerUri = uri
        pendingTrimmerDurMs = durMs
        if (currentToolIndex == 3 && (loadedTrimmerUri != uri || abs(loadedTrimmerDurMs - durMs) > 100L)) {
            loadedTrimmerUri = uri
            loadedTrimmerDurMs = durMs
            b.videoTimelineTrimmer.setVideoSource(uri, durMs)
        }
    }

    private fun setupVideoPlayer(
        b: ActivityPhotoEditorContentBinding,
        uri: Uri,
        wasFirstLoad: Boolean,
        restoreState: MediaEditState?,
        loadGen: Int
    ) {
        val player = ensureExoPlayer(b)

        // Предзагрузка метаданных для мгновенной отрисовки таймлайна и кэширования размера файла на фоне
        val knownSize = mediaEntries.firstOrNull { it.uri == uri }?.sizeBytes ?: 0L
        ioExecutor.execute {
            if (mediaLoadGeneration.get() != loadGen) return@execute
            var metaDur = 0L
            var metaW = 0
            var metaH = 0
            val fileSize = if (knownSize > 0L) knownSize else getFileSizeFromUri(uri)
            var retriever: MediaMetadataRetriever? = null
            try {
                retriever = MediaMetadataRetriever()
                if ("file".equals(uri.scheme, ignoreCase = true) && uri.path != null && File(uri.path!!).exists()) {
                    retriever.setDataSource(uri.path)
                } else {
                    retriever.setDataSource(this, uri)
                }
                metaDur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                metaW = if (rot % 180 != 0) rawH else rawW
                metaH = if (rot % 180 != 0) rawW else rawH
            } catch (_: Throwable) {
            } finally {
                try { retriever?.release() } catch (_: Throwable) {}
            }

            runOnUiThread {
                if (isDestroyed || isFinishing || !isVideoMode || originalUri != uri || mediaLoadGeneration.get() != loadGen) {
                    return@runOnUiThread
                }
                cachedMediaFileSize = fileSize
                if (metaW > 0 && metaH > 0 && videoDisplayWidth <= 0) {
                    videoDisplayWidth = metaW
                    videoDisplayHeight = metaH
                    b.videoPreviewView.setVideoDimensions(metaW, metaH)
                    applyRestoredOrCenterMatrix(b, restoreState)
                }
                if (metaDur > 0L && videoDurationMs <= 0L) {
                    videoDurationMs = metaDur
                    if (trimEndMs <= 0L || trimEndMs > metaDur) {
                        trimStartMs = 0L
                        trimEndMs = metaDur
                    }
                    scheduleOrLoadTrimmerSource(b, uri, metaDur)
                    if (restoreState != null && restoreState.trimEndMs > restoreState.trimStartMs) {
                        b.videoTimelineTrimmer.setTrimRange(trimStartMs, trimEndMs)
                    }
                    updateTrimLabels(b)
                }
                updateVideoInfoBadge(b)
            }
        }

        player.stop()
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        if (trimStartMs > 0L) {
            player.seekTo(trimStartMs)
        }
        player.playWhenReady = true

        if (wasFirstLoad && !isOpenedFromGalleryPanel && intent.getIntExtra("EXTRA_INITIAL_TOOL_GROUP", -1) < 0 && !isImeCurrentlyVisible) {
            b.root.post {
                if (!isFinishing && isVideoMode && currentToolIndex == -1) {
                    toggleToolGroup(b, b.layoutGroupVideoTrim, "Видео")
                }
            }
        }
    }

    private fun releaseVideoPlayer(b: ActivityPhotoEditorContentBinding?, releaseEngine: Boolean = true) {
        mainHandler.removeCallbacks(playheadPollRunnable)
        try {
            val player = exoPlayer
            if (player != null) {
                player.playWhenReady = false
                player.pause()
                player.stop()
                player.clearMediaItems()
                if (releaseEngine) {
                    player.setVideoSurface(null)
                    player.release()
                    exoPlayer = null
                    isPlayerListenerAttached = false
                }
            }
        } catch (_: Throwable) {
            if (releaseEngine) {
                exoPlayer = null
                isPlayerListenerAttached = false
            }
        }
        videoDisplayWidth = 0
        videoDisplayHeight = 0
        loadedTrimmerUri = null
        loadedTrimmerDurMs = 0L
        hasRenderedFirstVideoFrame = false
        b?.videoTimelineTrimmer?.release()
    }

    private fun updateVideoInfoBadge(b: ActivityPhotoEditorContentBinding) {
        val w = videoDisplayWidth
        val h = videoDisplayHeight
        val durStr = if (videoDurationMs > 0L) formatVideoTime(trimEndMs - trimStartMs) else ""
        val sizeStr = if (cachedMediaFileSize > 0L) "~${formatFileSize(cachedMediaFileSize)}" else ""
        val parts = buildList {
            if (w > 0 && h > 0) add("${w}×${h}")
            if (durStr.isNotEmpty()) add(durStr)
            if (sizeStr.isNotEmpty()) add(sizeStr)
        }
        if (parts.isNotEmpty()) {
            b.tvMediaInfo.text = parts.joinToString(" • ")
            b.tvMediaInfo.visibility = View.VISIBLE
        }
    }

    private fun updateTrimLabels(b: ActivityPhotoEditorContentBinding) {
        val pos = exoPlayer?.currentPosition ?: trimStartMs
        b.tvTrimPlayheadTime.text = formatVideoTime(pos)
        b.tvTrimRangeLabel.text = "${formatVideoTime(trimStartMs)} — ${formatVideoTime(trimEndMs)}"
        val selectedMs = (trimEndMs - trimStartMs).coerceAtLeast(0L)
        val effectiveMs = (selectedMs / videoSpeed.toDouble()).toLong().coerceAtLeast(0L)
        b.tvTrimDurationBadge.text = formatVideoTime(effectiveMs)
    }

    private fun formatVideoTime(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L) / 1000L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    private fun showPhotoPicker(b: ActivityPhotoEditorContentBinding) {
        val allowVideo = !isProfilePhoto && !isStickerMode
        val sheet = PhotoPickerBottomSheet(
            activity = this,
            title = when {
                isProfilePhoto -> "Фото профиля"
                allowVideo -> "Медиа"
                else -> "Выбор фото"
            },
            allowGif = !isStickerMode,
            allowVideo = allowVideo,
            showPresets = false,
            onMediaSelected = { uri, _ ->
                activePhotoPickerSheet = null
                loadMediaUriIntoEditor(b, uri)
            },
            onOpenSystemPicker = {
                activePhotoPickerSheet = null
                val mediaType = if (allowVideo) {
                    ActivityResultContracts.PickVisualMedia.ImageAndVideo
                } else {
                    ActivityResultContracts.PickVisualMedia.ImageOnly
                }
                pickMediaLauncher.launch(PickVisualMediaRequest(mediaType))
            },
            onRequestPermission = {
                galleryPermissionLauncher.launch(PhotoPickerBottomSheet.getRequiredMediaPermissions(allowVideo))
            },
            onDismissWithoutSelection = {
                activePhotoPickerSheet = null
                if (originalUri == null && !isFinishing) {
                    finish()
                }
            }
        )
        activePhotoPickerSheet = sheet
        sheet.show()
    }

    private fun setupTitleSwitcher(b: ActivityPhotoEditorContentBinding) {
        b.tsEditorTitle.setFactory {
            TextView(this).apply {
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                textSize = 16.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
        }
        b.tsEditorTitle.setText("Редактор")
    }

    private fun setupBrushQuickSwatches(b: ActivityPhotoEditorContentBinding) {
        val colors = listOf(
            "#EF4444".toColorInt(),
            "#F97316".toColorInt(),
            "#FACC15".toColorInt(),
            "#22C55E".toColorInt(),
            "#3B82F6".toColorInt(),
            "#A855F7".toColorInt(),
            "#FFFFFF".toColorInt()
        )
        val density = resources.displayMetrics.density
        val size = (30 * density).toInt()
        val gap = (8 * density).toInt()
        b.layoutBrushSwatches.removeAllViews()

        colors.forEachIndexed { index, col ->
            val v = View(this).apply {
                layoutParams = ViewGroup.MarginLayoutParams(size, size).apply {
                    marginEnd = if (index < colors.lastIndex) gap else 0
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(col)
                    setStroke((1.5f * density).toInt(), "#66FFFFFF".toColorInt())
                }
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    currentBrushColor = col
                    b.drawingView.setBrushColor(col)
                    b.brushPreview.backgroundTintList = ColorStateList.valueOf(col)
                    updateBrushSwatchSelection(b)
                }
            }
            b.layoutBrushSwatches.addView(v)
        }
        updateBrushSwatchSelection(b)
    }

    private fun updateBrushSwatchSelection(b: ActivityPhotoEditorContentBinding) {
        for (i in 0 until b.layoutBrushSwatches.childCount) {
            val child = b.layoutBrushSwatches.getChildAt(i)
            val drawable = child.background as? GradientDrawable
            val isSelected = drawable?.color?.defaultColor == currentBrushColor
            child.animate()
                .scaleX(if (isSelected) 1.18f else 1f)
                .scaleY(if (isSelected) 1.18f else 1f)
                .setDuration(140)
                .start()
        }
    }

    private fun setupCropOverlay(b: ActivityPhotoEditorContentBinding) {
        b.cropOverlayView.onAutoUnlockToFreeform = {
            if (!isProfilePhoto && !isStickerMode && selectedAspectIndex != 1) {
                selectedAspectIndex = 1
                updateCropPresetChips(b)
                updateCropActionRowVisibility(b)
                updateTopActionVisibility(b)
            }
        }
        b.cropOverlayView.onCropChanged = { _, fromUser ->
            if (fromUser) {
                updateTopActionVisibility(b)
            }
        }
        b.cropOverlayView.onCropGestureEnded = {
            updateTopActionVisibility(b)
        }
        b.cropOverlayView.setDimensionMapper { cropRect ->
            computeCropDimensionLabel(cropRect)
        }
    }

    private fun updateCropOverlaySafeBounds(b: ActivityPhotoEditorContentBinding) {
        val density = resources.displayMetrics.density
        val rootW = b.photoEditorRoot.width.toFloat()
        val rootH = b.photoEditorRoot.height.toFloat()
        if (rootW <= 0f || rootH <= 0f) return

        val ws = b.canvasWorkspace
        if (isTabletLayout && ws != null && ws.width > 0 && ws.height > 0) {
            val pad = 20f * density
            b.cropOverlayView.setSafeBounds(
                ws.left + pad,
                ws.top + pad,
                ws.right - pad,
                ws.bottom - pad
            )
            return
        }

        val titleRowBottom = if (b.blurTopTitle.height > 0) {
            (b.topBar.top + b.topBar.paddingTop + b.blurTopTitle.height).toFloat()
        } else {
            lastSafeTopPx + 60f * density
        }
        val topBound = max(titleRowBottom + 10f * density, lastSafeTopPx + 68f * density)
        val bottomAnchor = b.bottomStackContainer.top.takeIf { it > 0 }?.toFloat()
            ?: (rootH - lastSafeBottomPx - 180f * density)
        val bottomBound = (bottomAnchor - 10f * density).coerceAtLeast(topBound + 120f * density)
        val sidePad = 16f * density
        b.cropOverlayView.setSafeBounds(sidePad, topBound, rootW - sidePad, bottomBound)
    }

    private fun computeCropDimensionLabel(cropRect: RectF): String? {
        val srcW: Float
        val srcH: Float
        if (isVideoMode) {
            if (videoDisplayWidth <= 0 || videoDisplayHeight <= 0) return null
            srcW = videoDisplayWidth.toFloat()
            srcH = videoDisplayHeight.toFloat()
        } else {
            val bmp = originalBitmap ?: return null
            srcW = bmp.width.toFloat()
            srcH = bmp.height.toFloat()
        }
        val vals = FloatArray(9)
        mainMatrix.getValues(vals)
        val scale = vals[Matrix.MSCALE_X].takeIf { it > 0.01f } ?: 1f
        val outW = (cropRect.width() / scale).roundToInt().coerceIn(1, srcW.roundToInt() * 4)
        val outH = (cropRect.height() / scale).roundToInt().coerceIn(1, srcH.roundToInt() * 4)
        return "$outW × $outH"
    }

    private fun setCropFrameVisible(b: ActivityPhotoEditorContentBinding, visible: Boolean) {
        val targetVis = if (visible) View.VISIBLE else View.GONE
        if (b.cropOverlayView.visibility != targetVis) {
            if (visible) {
                updateCropOverlaySafeBounds(b)
                b.cropOverlayView.alpha = 0f
                b.cropOverlayView.visibility = View.VISIBLE
                b.cropOverlayView.animate()
                    .alpha(1f)
                    .setDuration(180L)
                    .setInterpolator(FastOutSlowInInterpolator())
                    .start()
            } else {
                b.cropOverlayView.animate()
                    .alpha(0f)
                    .setDuration(150L)
                    .withEndAction {
                        if (!isCropFrameActive) {
                            b.cropOverlayView.visibility = View.GONE
                            b.cropOverlayView.alpha = 1f
                        }
                    }
                    .start()
            }
        }
        updateCropActionRowVisibility(b)
    }

    private fun updateCropActionRowVisibility(b: ActivityPhotoEditorContentBinding) {
        val showRow = !isProfilePhoto && isCropFrameActive
        b.layoutCropActionRow.visibility = if (showRow) View.VISIBLE else View.GONE
        b.btnFlipCropOrientation.visibility = if (isStickerMode) View.GONE else View.VISIBLE
    }

    private fun aspectRatioForPresetIndex(index: Int): Float? {
        val isLandscape = if (isVideoMode) {
            videoDisplayWidth > videoDisplayHeight
        } else {
            val bmp = originalBitmap
            bmp != null && bmp.width > bmp.height
        }
        return when (index) {
            1 -> null // Свободно
            2 -> 1f // 1:1
            3 -> if (isLandscape) 5f / 4f else 4f / 5f // 4:5
            4 -> if (isLandscape) 4f / 3f else 3f / 4f // 4:3
            5 -> if (isLandscape) 3f / 2f else 2f / 3f // 3:2
            6 -> if (isLandscape) 16f / 9f else 9f / 16f // 16:9
            else -> null
        }
    }

    private fun updateCropPresetChips(b: ActivityPhotoEditorContentBinding) {
        val chips = listOf(
            b.chipCropFull, b.chipCropFree, b.chipCrop11,
            b.chipCrop45, b.chipCrop43, b.chipCrop32, b.chipCrop169
        )
        val accent = ColorAccentManager.getCurrentAccentColor(this)
        val onAccent = if (ColorUtils.calculateLuminance(accent) > 0.45) "#0F172A".toColorInt() else Color.WHITE
        chips.forEachIndexed { idx, tv ->
            val selected = idx == selectedAspectIndex
            tv.backgroundTintList = ColorStateList.valueOf(if (selected) accent else "#14FFFFFF".toColorInt())
            tv.setTextColor(if (selected) onAccent else "#CBD5E1".toColorInt())
        }
    }

    private fun setupAspectSelector(b: ActivityPhotoEditorContentBinding) {
        val chips = listOf(
            b.chipCropFull, b.chipCropFree, b.chipCrop11,
            b.chipCrop45, b.chipCrop43, b.chipCrop32, b.chipCrop169
        )
        chips.forEachIndexed { idx, tv ->
            tv.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                selectCropPreset(b, idx, animate = true)
            }
        }
        updateCropPresetChips(b)
    }

    private fun selectCropPreset(b: ActivityPhotoEditorContentBinding, index: Int, animate: Boolean = true) {
        selectedAspectIndex = index.coerceIn(0, 6)
        updateCropPresetChips(b)

        if (selectedAspectIndex == 0) {
            isCropFrameActive = false
            setCropFrameVisible(b, false)
            centerImage(b, animate = animate)
        } else {
            val ratio = aspectRatioForPresetIndex(selectedAspectIndex)
            val wasActive = isCropFrameActive
            isCropFrameActive = true
            updateCropOverlaySafeBounds(b)
            setCropFrameVisible(b, true)
            b.cropOverlayView.setLockedAspectRatio(ratio, allowEdgeUnlock = !isProfilePhoto && !isStickerMode)
            b.cropOverlayView.applyAspectRatio(ratio, animate = animate && wasActive)
            b.cropOverlayView.pulseGridBriefly()
            b.cropOverlayView.post { centerImage(b, animate = animate) }
        }
        updateTopActionVisibility(b)
    }

    private fun getCurrentSourceSize(): Pair<Float, Float>? {
        return if (isVideoMode) {
            if (videoDisplayWidth > 0 && videoDisplayHeight > 0) {
                videoDisplayWidth.toFloat() to videoDisplayHeight.toFloat()
            } else {
                null
            }
        } else {
            originalBitmap?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }?.let {
                it.width.toFloat() to it.height.toFloat()
            }
        }
    }

    private fun getVisibleCanvasBounds(b: ActivityPhotoEditorContentBinding, outRect: RectF) {
        val density = resources.displayMetrics.density
        val container = b.editorCanvasContainer
        val cw = container.width.toFloat().takeIf { it > 0f }
            ?: resources.displayMetrics.widthPixels.toFloat()
        val ch = container.height.toFloat().takeIf { it > 0f }
            ?: resources.displayMetrics.heightPixels.toFloat()
        val offX = container.left.toFloat()
        val offY = container.top.toFloat()

        val ws = b.canvasWorkspace
        if (isTabletLayout && ws != null && ws.width > 0 && ws.height > 0) {
            var left = (ws.left - offX) + 18f * density
            val top = (ws.top - offY) + 10f * density
            val right = (ws.right - offX) - 18f * density
            var bottom = (ws.bottom - offY) - 10f * density
            if (isTabletSideInspectorActive && b.groupSlidersContainer.visibility == View.VISIBLE && b.groupSlidersContainer.right > ws.left) {
                left = max(left, (b.groupSlidersContainer.right - offX) + 14f * density)
            } else if (!isTabletSideInspectorActive && b.groupSlidersContainer.visibility == View.VISIBLE && b.groupSlidersContainer.top > 0) {
                bottom = minOf(bottom, (b.groupSlidersContainer.top - offY) - 10f * density)
            }
            val safeRight = right.coerceAtLeast(left + 120f * density)
            val safeBottom = bottom.coerceAtLeast(top + 120f * density)
            outRect.set(left, top, safeRight, safeBottom)
            return
        }

        val titleRowBottom = if (b.blurTopTitle.height > 0) {
            (b.topBar.top + b.topBar.paddingTop + b.blurTopTitle.height - offY)
        } else {
            lastSafeTopPx + 60f * density
        }
        val top = max(titleRowBottom, lastSafeTopPx + 60f * density) + 10f * density
        val bottomStackTop = if (b.bottomStackContainer.top > 0) {
            (b.bottomStackContainer.top - offY)
        } else {
            ch - lastSafeBottomPx - 190f * density
        }
        val bottom = (bottomStackTop - 10f * density).coerceAtLeast(top + 120f * density)
        val sidePad = 10f * density
        outRect.set(sidePad, top, (cw - sidePad).coerceAtLeast(sidePad + 120f * density), bottom)
    }

    private fun scheduleViewportRefit(b: ActivityPhotoEditorContentBinding, animate: Boolean) {
        pendingViewportRefitRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable {
            pendingViewportRefitRunnable = null
            if (isDestroyed || isFinishing) return@Runnable
            updateCropOverlaySafeBounds(b)
            val newBounds = RectF()
            getVisibleCanvasBounds(b, newBounds)
            val changed = abs(newBounds.left - lastCanvasBoundsRect.left) > 4f ||
                abs(newBounds.top - lastCanvasBoundsRect.top) > 4f ||
                abs(newBounds.right - lastCanvasBoundsRect.right) > 4f ||
                abs(newBounds.bottom - lastCanvasBoundsRect.bottom) > 4f
            if (!changed) return@Runnable
            lastCanvasBoundsRect.set(newBounds)
            if (!isSaving && !isClosingHero && !isHeroAnimating && !isGifMode &&
                !isCropFrameActive && !b.drawingView.hasHistory() &&
                mode == NONE && !isZoomedAboveBaseline() && !isShiftedFromBaseline()
            ) {
                centerImage(b, animate = animate)
            }
        }
        pendingViewportRefitRunnable = runnable
        b.photoEditorRoot.post(runnable)
    }

    private fun getCanvasPivot(b: ActivityPhotoEditorContentBinding): PointF {
        if (isCropFrameActive && b.cropOverlayView.visibility == View.VISIBLE) {
            val cropBox = b.cropOverlayView.getCropRect()
            if (cropBox.width() > 1f && cropBox.height() > 1f) {
                return PointF(
                    cropBox.centerX() - b.editorCanvasContainer.left,
                    cropBox.centerY() - b.editorCanvasContainer.top
                )
            }
        }
        val srcSize = getCurrentSourceSize()
        if (srcSize != null) {
            val center = floatArrayOf(srcSize.first * 0.5f, srcSize.second * 0.5f)
            mainMatrix.mapPoints(center)
            if (center[0].isFinite() && center[1].isFinite()) {
                return PointF(center[0], center[1])
            }
        }
        getVisibleCanvasBounds(b, visibleCanvasBounds)
        return PointF(visibleCanvasBounds.centerX(), visibleCanvasBounds.centerY())
    }

    private fun computeFitMatrixForDimensions(
        b: ActivityPhotoEditorContentBinding,
        srcWidth: Float,
        srcHeight: Float,
        outMatrix: Matrix
    ) {
        val rad = Math.toRadians(rotationAngle.toDouble())
        val absCos = abs(cos(rad)).toFloat()
        val absSin = abs(sin(rad)).toFloat()
        val effW = (srcWidth * absCos + srcHeight * absSin).coerceAtLeast(1f)
        val effH = (srcWidth * absSin + srcHeight * absCos).coerceAtLeast(1f)

        val cropBox = b.cropOverlayView.getCropRect()
        val targetCenterX: Float
        val targetCenterY: Float
        val scale: Float
        if (isCropFrameActive && cropBox.width() > 1f && cropBox.height() > 1f) {
            scale = max(cropBox.width() / effW, cropBox.height() / effH).coerceIn(MIN_ZOOM, MAX_ZOOM)
            targetCenterX = cropBox.centerX() - b.editorCanvasContainer.left
            targetCenterY = cropBox.centerY() - b.editorCanvasContainer.top
        } else if (isCropFrameActive) {
            val fallback = 300f * resources.displayMetrics.density
            scale = max(fallback / effW, fallback / effH).coerceIn(MIN_ZOOM, MAX_ZOOM)
            getVisibleCanvasBounds(b, visibleCanvasBounds)
            targetCenterX = visibleCanvasBounds.centerX()
            targetCenterY = visibleCanvasBounds.centerY()
        } else {
            getVisibleCanvasBounds(b, visibleCanvasBounds)
            lastCanvasBoundsRect.set(visibleCanvasBounds)
            scale = minOf(visibleCanvasBounds.width() / effW, visibleCanvasBounds.height() / effH)
                .coerceIn(MIN_ZOOM, MAX_ZOOM)
            targetCenterX = visibleCanvasBounds.centerX()
            targetCenterY = visibleCanvasBounds.centerY()
        }

        outMatrix.setScale(scale, scale)
        outMatrix.postTranslate(targetCenterX - (srcWidth * scale) * 0.5f, targetCenterY - (srcHeight * scale) * 0.5f)
    }

    private fun applyRestoredOrCenterMatrix(
        b: ActivityPhotoEditorContentBinding,
        restoreState: MediaEditState?
    ) {
        val savedVals = restoreState?.mainMatrixValues
        val baseVals = restoreState?.baselineMatrixValues
        val hasSavedMatrix = savedVals != null && savedVals.size == 9
        val hasManualPanZoom = hasSavedMatrix &&
            baseVals != null &&
            baseVals.size == 9 &&
            savedVals != baseVals
        val keepExactMatrix = hasSavedMatrix && (
            hasManualPanZoom ||
                restoreState.isCropFrameActive ||
                (restoreState.drawingSnapshot != null && restoreState.drawingSnapshot.paths.isNotEmpty())
            )

        if (keepExactMatrix && savedVals != null) {
            mainMatrix.setValues(savedVals.toFloatArray())
            if (baseVals != null && baseVals.size == 9) {
                baselineMatrix.setValues(baseVals.toFloatArray())
            } else {
                baselineMatrix.set(mainMatrix)
            }
            val vals = FloatArray(9)
            mainMatrix.getValues(vals)
            isSyncingScaleSlider = true
            try {
                b.sliderScale.value = vals[Matrix.MSCALE_X].coerceIn(MIN_ZOOM, MAX_ZOOM)
            } finally {
                isSyncingScaleSlider = false
            }
            updateNumericLabels(b)
            updatePreview(b)
        } else {
            centerImage(b, animate = false)
        }
    }

    private fun isMatrixNear(a: Matrix, b: Matrix): Boolean {
        val av = FloatArray(9)
        val bv = FloatArray(9)
        a.getValues(av)
        b.getValues(bv)
        val scaleTol = max(0.005f, abs(bv[Matrix.MSCALE_X]) * 0.015f)
        return abs(av[Matrix.MSCALE_X] - bv[Matrix.MSCALE_X]) <= scaleTol &&
            abs(av[Matrix.MSCALE_Y] - bv[Matrix.MSCALE_Y]) <= scaleTol &&
            abs(av[Matrix.MTRANS_X] - bv[Matrix.MTRANS_X]) <= 2f &&
            abs(av[Matrix.MTRANS_Y] - bv[Matrix.MTRANS_Y]) <= 2f
    }

    private fun animateMainMatrixTo(
        b: ActivityPhotoEditorContentBinding,
        targetMatrix: Matrix,
        durationMs: Long = 210L,
        isReturningToBaseline: Boolean = false
    ) {
        matrixAnimator?.cancel()
        isAnimatingToBaseline = false
        if (PrimeTransitions.areAnimationsDisabled(this)) {
            mainMatrix.set(targetMatrix)
            val vals = FloatArray(9)
            mainMatrix.getValues(vals)
            isSyncingScaleSlider = true
            try {
                b.sliderScale.value = vals[Matrix.MSCALE_X].coerceIn(MIN_ZOOM, MAX_ZOOM)
            } finally {
                isSyncingScaleSlider = false
            }
            updateNumericLabels(b)
            updatePreview(b)
            return
        }

        val startVals = FloatArray(9)
        val endVals = FloatArray(9)
        mainMatrix.getValues(startVals)
        targetMatrix.getValues(endVals)
        val sScale = startVals[Matrix.MSCALE_X]
        val sTx = startVals[Matrix.MTRANS_X]
        val sTy = startVals[Matrix.MTRANS_Y]
        val eScale = endVals[Matrix.MSCALE_X]
        val eTx = endVals[Matrix.MTRANS_X]
        val eTy = endVals[Matrix.MTRANS_Y]

        if (abs(sScale - eScale) < 0.001f && abs(sTx - eTx) < 0.5f && abs(sTy - eTy) < 0.5f) {
            mainMatrix.set(targetMatrix)
            isSyncingScaleSlider = true
            try {
                b.sliderScale.value = eScale.coerceIn(MIN_ZOOM, MAX_ZOOM)
            } finally {
                isSyncingScaleSlider = false
            }
            updateNumericLabels(b)
            updatePreview(b)
            return
        }

        isAnimatingToBaseline = isReturningToBaseline
        matrixAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = heroEnterInterpolator
            addUpdateListener { va ->
                val t = va.animatedValue as Float
                val curScale = sScale + (eScale - sScale) * t
                val curTx = sTx + (eTx - sTx) * t
                val curTy = sTy + (eTy - sTy) * t
                mainMatrix.setScale(curScale, curScale)
                mainMatrix.postTranslate(curTx, curTy)
                isSyncingScaleSlider = true
                try {
                    b.sliderScale.value = curScale.coerceIn(MIN_ZOOM, MAX_ZOOM)
                } finally {
                    isSyncingScaleSlider = false
                }
                b.tvValScale.text = String.format(Locale.US, "%.2f×", b.sliderScale.value)
                updatePreview(b)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    isAnimatingToBaseline = false
                    matrixAnimator = null
                    mainMatrix.set(targetMatrix)
                    updatePreview(b)
                }

                override fun onAnimationCancel(animation: Animator) {
                    isAnimatingToBaseline = false
                    matrixAnimator = null
                }
            })
            start()
        }
    }

    private fun centerImage(b: ActivityPhotoEditorContentBinding, animate: Boolean = false) {
        val srcSize = getCurrentSourceSize() ?: return
        val target = Matrix()
        computeFitMatrixForDimensions(b, srcSize.first, srcSize.second, target)
        baselineMatrix.set(target)

        if (animate && !PrimeTransitions.areAnimationsDisabled(this) &&
            b.editorCanvasContainer.width > 0 && b.editorCanvasContainer.height > 0
        ) {
            animateMainMatrixTo(b, target, 210L, isReturningToBaseline = true)
            return
        }

        matrixAnimator?.cancel()
        isAnimatingToBaseline = false
        mainMatrix.set(target)
        val vals = FloatArray(9)
        mainMatrix.getValues(vals)
        isSyncingScaleSlider = true
        try {
            b.sliderScale.value = vals[Matrix.MSCALE_X].coerceIn(MIN_ZOOM, MAX_ZOOM)
        } finally {
            isSyncingScaleSlider = false
        }
        updateNumericLabels(b)
        updatePreview(b)
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners(b: ActivityPhotoEditorContentBinding) {
        b.btnBack.setOnClickListener {
            if (currentToolIndex != -1 || mode == PIPETTE) {
                onBackPressedDispatcher.onBackPressed()
            } else {
                startExitAndFinish()
            }
        }
        b.btnPickAnotherPhoto.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            showPhotoPicker(b)
        }
        b.flAttachCheck.setOnClickListener {
            val uriStr = originalUri?.toString() ?: return@setOnClickListener
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            hasUserToggledCheckmarks = true
            if (checkedUriOrder.contains(uriStr)) {
                checkedUriOrder.remove(uriStr)
            } else {
                checkedUriOrder.add(uriStr)
            }
            updateAttachCheckUi(b, animate = true)
            galleryStripAdapter?.notifyItemChanged(currentMediaIndex)
            refreshChromeBlurOnce(b)
        }
        b.btnReset.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            resetAll(b)
        }
        b.btnUndoTop.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            b.drawingView.undo()
        }
        b.btnFlipCropOrientation.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            b.cropOverlayView.flipOrientation(animate = true)
            b.cropOverlayView.pulseGridBriefly()
            b.cropOverlayView.post { centerImage(b) }
            updateTopActionVisibility(b)
        }
        b.btnResetCropFrame.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            selectCropPreset(b, 0, animate = true)
        }

        b.toolAutoEnhance.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            applyFilterPreset(b, 1, animate = true)
            PrimeNotification.show(this, "Авто-улучшение применено")
        }

        b.toolVideoTrim.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            toggleToolGroup(b, b.layoutGroupVideoTrim, "Видео")
        }
        b.toolLight.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            toggleToolGroup(b, b.layoutGroupLight, "Свет и цвет")
        }
        b.toolGeometry.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            toggleToolGroup(b, b.layoutGroupGeometry, "Геометрия")
        }
        b.toolBrushGroup.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            toggleToolGroup(b, b.layoutGroupBrush, "Рисование")
        }

        // Планшетная навигационная панель (клик по всей ячейке с иконкой и подписью)
        b.railItemAutoEnhance?.setOnClickListener { b.toolAutoEnhance.performClick() }
        b.railItemVideoTrim?.setOnClickListener { b.toolVideoTrim.performClick() }
        b.railItemLight?.setOnClickListener { b.toolLight.performClick() }
        b.railItemGeometry?.setOnClickListener { b.toolGeometry.performClick() }
        b.railItemBrush?.setOnClickListener { b.toolBrushGroup.performClick() }
        b.btnTabletClosePanel?.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            closeActiveToolPanel(b)
        }
        b.btnRedoTop?.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            b.drawingView.redo()
        }
        b.btnRotateLeft90?.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            rotateBy90(b, -90f)
        }
        b.btnRotateRight90?.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            rotateBy90(b, 90f)
        }
        b.btnPipetteQuick?.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            mode = PIPETTE
            updateBackCallbackState()
            b.drawingView.visibility = View.GONE
            PrimeNotification.show(this, if (isVideoMode) "Выберите цвет на видео" else "Выберите цвет на фото")
        }

        // Видео-элементы: Play/Pause, звук, скорость, стоп-кадр, таймлайн, отмена экспорта
        b.btnVideoPlayPause.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            toggleVideoPlayback(b, showPulse = false)
        }
        b.btnVideoMuteToggle.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            isVideoMuted = !isVideoMuted
            exoPlayer?.volume = if (isVideoMuted) 0f else 1f
            updateMuteToggleUi(b)
            updateTopActionVisibility(b)
        }
        b.btnCaptureVideoFrame.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            captureCurrentVideoFrameAsPhoto(b)
        }
        b.chipSpeed05.setOnClickListener { setVideoSpeed(b, 0.5f) }
        b.chipSpeed10.setOnClickListener { setVideoSpeed(b, 1.0f) }
        b.chipSpeed15.setOnClickListener { setVideoSpeed(b, 1.5f) }
        b.chipSpeed20.setOnClickListener { setVideoSpeed(b, 2.0f) }

        b.btnCancelExport.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            exportCancelFlag.set(true)
            b.tvExportStatus.text = "Отмена…"
        }

        b.videoTimelineTrimmer.listener = object : VideoTimelineTrimmerView.OnTimelineListener {
            override fun onTrimChanged(startMs: Long, endMs: Long, fromUser: Boolean, isStartHandle: Boolean) {
                trimStartMs = startMs
                trimEndMs = endMs
                val player = exoPlayer
                if (fromUser && player != null) {
                    if (!isTrimDragging) {
                        isTrimDragging = true
                        wasPlayingBeforeTimelineDrag = player.isPlaying || player.playWhenReady
                    }
                    val seekTarget = if (isStartHandle) startMs else (endMs - 80L).coerceAtLeast(startMs)
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastScrubSeekElapsedMs >= 45L) {
                        lastScrubSeekElapsedMs = now
                        player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                        player.seekTo(seekTarget)
                    }
                    b.videoTimelineTrimmer.setPlayheadPosition(seekTarget)
                }
                updateTrimLabels(b)
                originalUri?.let { updateVideoInfoBadge(b) }
                updateTopActionVisibility(b)
            }

            override fun onTrimFinished(startMs: Long, endMs: Long) {
                isTrimDragging = false
                trimStartMs = startMs
                trimEndMs = endMs
                exoPlayer?.let { player ->
                    player.setSeekParameters(SeekParameters.EXACT)
                    player.seekTo(startMs)
                    b.videoTimelineTrimmer.setPlayheadPosition(startMs)
                    b.tvTrimPlayheadTime.text = formatVideoTime(startMs)
                    if (wasPlayingBeforeTimelineDrag) {
                        player.playWhenReady = true
                        player.play()
                    }
                }
                updateTrimLabels(b)
                updateTopActionVisibility(b)
                b.videoPreviewView.postDelayed({
                    if (!isDestroyed && !isFinishing) refreshChromeBlurOnce(b)
                }, 60L)
            }

            override fun onScrubStart() {
                isScrubbingTimeline = true
                val player = exoPlayer
                wasPlayingBeforeTimelineDrag = player?.let { it.isPlaying || it.playWhenReady } == true
                player?.setSeekParameters(SeekParameters.CLOSEST_SYNC)
            }

            override fun onScrubTo(positionMs: Long) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastScrubSeekElapsedMs >= 45L) {
                    lastScrubSeekElapsedMs = now
                    exoPlayer?.seekTo(positionMs)
                }
                b.tvTrimPlayheadTime.text = formatVideoTime(positionMs)
            }

            override fun onScrubEnd(positionMs: Long) {
                isScrubbingTimeline = false
                exoPlayer?.let { player ->
                    player.setSeekParameters(SeekParameters.EXACT)
                    player.seekTo(positionMs)
                    b.videoTimelineTrimmer.setPlayheadPosition(positionMs)
                    if (wasPlayingBeforeTimelineDrag) {
                        player.playWhenReady = true
                        player.play()
                    }
                }
                b.tvTrimPlayheadTime.text = formatVideoTime(positionMs)
                b.videoPreviewView.postDelayed({
                    if (!isDestroyed && !isFinishing) refreshChromeBlurOnce(b)
                }, 60L)
            }
        }

        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isBrightAccent = ColorUtils.calculateLuminance(accentColor) > 0.45
        val updateHdQualityUi = {
            if (isHdQuality) {
                b.btnHdQualityToggle.text = "HD"
                b.btnHdQualityToggle.backgroundTintList = ColorStateList.valueOf(accentColor)
                b.btnHdQualityToggle.setTextColor(if (isBrightAccent) "#0F172A".toColorInt() else Color.WHITE)
            } else {
                b.btnHdQualityToggle.text = "SD"
                b.btnHdQualityToggle.backgroundTintList = ColorStateList.valueOf("#24FFFFFF".toColorInt())
                b.btnHdQualityToggle.setTextColor("#CBD5E1".toColorInt())
            }
        }
        updateHdQualityUi()

        b.btnHdQualityToggle.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            isHdQuality = !isHdQuality
            updateHdQualityUi()
            PrimeNotification.show(this, if (isHdQuality) "Высокое качество (HD)" else "Стандартное качество (SD)")
        }

        val initialTool = intent.getIntExtra("EXTRA_INITIAL_TOOL_GROUP", -1)
        if (initialTool >= 0) {
            b.root.post {
                when (initialTool) {
                    0 -> toggleToolGroup(b, b.layoutGroupLight, "Свет и цвет")
                    1 -> toggleToolGroup(b, b.layoutGroupGeometry, "Геометрия")
                    2 -> toggleToolGroup(b, b.layoutGroupBrush, "Рисование")
                    3 -> if (isVideoMode) toggleToolGroup(b, b.layoutGroupVideoTrim, "Видео")
                }
            }
        }

        b.sliderBrightness.addOnChangeListener { _, value, fromUser ->
            brightness = value
            if (fromUser && activeFilterPresetIndex != -1) {
                activeFilterPresetIndex = -1
                updateFilterPresetChips()
            }
            updateNumericLabels(b)
            updatePreview(b)
        }
        b.sliderContrast.addOnChangeListener { _, value, fromUser ->
            contrast = value
            if (fromUser && activeFilterPresetIndex != -1) {
                activeFilterPresetIndex = -1
                updateFilterPresetChips()
            }
            updateNumericLabels(b)
            updatePreview(b)
        }
        b.sliderSaturation.addOnChangeListener { _, value, fromUser ->
            saturation = value
            if (fromUser && activeFilterPresetIndex != -1) {
                activeFilterPresetIndex = -1
                updateFilterPresetChips()
            }
            updateNumericLabels(b)
            updatePreview(b)
        }
        b.sliderTemperature.addOnChangeListener { _, value, fromUser ->
            temperature = value
            if (fromUser && activeFilterPresetIndex != -1) {
                activeFilterPresetIndex = -1
                updateFilterPresetChips()
            }
            updateNumericLabels(b)
            updatePreview(b)
        }
        b.sliderTint.addOnChangeListener { _, value, fromUser ->
            tint = value
            if (fromUser && activeFilterPresetIndex != -1) {
                activeFilterPresetIndex = -1
                updateFilterPresetChips()
            }
            updateNumericLabels(b)
            updatePreview(b)
        }

        b.sliderScale.addOnChangeListener { _, value, _ ->
            if (isSyncingScaleSlider) return@addOnChangeListener
            val values = FloatArray(9)
            mainMatrix.getValues(values)
            val currentScale = values[Matrix.MSCALE_X]
            if (currentScale.isFinite() && currentScale > 0.001f) {
                val scaleFactor = value / currentScale
                if (scaleFactor.isFinite() && scaleFactor > 0f) {
                    val pivot = getCanvasPivot(b)
                    mainMatrix.postScale(scaleFactor, scaleFactor, pivot.x, pivot.y)
                }
            }
            updateNumericLabels(b)
            updatePreview(b)
        }
        b.sliderRotate.addOnChangeListener { _, value, _ ->
            rotationAngle = value
            updateNumericLabels(b)
            updatePreview(b)
        }
        b.sliderPerspective.addOnChangeListener { _, value, _ ->
            perspectiveFactor = value
            updateNumericLabels(b)
            updatePreview(b)
        }
        b.btnFlipToggle.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            isMirrored = !isMirrored
            it.backgroundTintList = ColorStateList.valueOf(if (isMirrored) accentColor else "#22FFFFFF".toColorInt())
            updatePreview(b)
        }

        b.sliderBrushSize.addOnChangeListener { _, value, _ ->
            brushSize = value
            b.drawingView.setBrushSize(brushSize)
            updateNumericLabels(b)
            updateBrushPreview(b, brushSize)
        }

        b.sliderBrushSize.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                b.brushPreview.visibility = View.VISIBLE
                updateBrushPreview(b, brushSize)
            }
            override fun onStopTrackingTouch(slider: Slider) {
                b.brushPreview.visibility = View.GONE
            }
        })

        b.sliderBrushHardness.addOnChangeListener { _, value, _ ->
            brushHardness = value
            b.drawingView.setHardness(brushHardness)
            updateNumericLabels(b)
            updateBrushPreview(b, brushSize)
        }

        b.sliderBrushHardness.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                b.brushPreview.visibility = View.VISIBLE
                updateBrushPreview(b, brushSize)
            }
            override fun onStopTrackingTouch(slider: Slider) {
                b.brushPreview.visibility = View.GONE
            }
        })

        b.tvColorPickerLink.setOnClickListener { showColorPicker(b) }
        b.toggleBrushMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                val isEraser = checkedId == R.id.btnModeEraser
                b.drawingView.setEraser(isEraser)
                b.btnModeBrush.backgroundTintList = ColorStateList.valueOf(if (!isEraser) accentColor else "#16FFFFFF".toColorInt())
                b.btnModeEraser.backgroundTintList = ColorStateList.valueOf(if (isEraser) accentColor else "#16FFFFFF".toColorInt())
            }
        }

        b.drawingView.setOnUndoAvailableListener { available ->
            b.btnUndoTop.visibility = if (available) View.VISIBLE else View.GONE
            updateTopActionVisibility(b)
        }
        b.drawingView.setOnRedoAvailableListener { available ->
            b.btnRedoTop?.visibility = if (available) View.VISIBLE else View.GONE
            updateTopActionVisibility(b)
        }

        b.drawingView.setOnDrawingStateListener { isDrawing ->
            val targetPanelAlpha = if (isDrawing) 0f else 1f
            val targetMaskAlpha = if (isDrawing) 0.35f else 1f
            b.groupSlidersContainer.animate().alpha(targetPanelAlpha).setDuration(180).start()
            if (b.cropOverlayView.visibility == View.VISIBLE) {
                b.cropOverlayView.animate().alpha(targetMaskAlpha).setDuration(180).start()
            }
        }

        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (isVideoMode && mode != PIPETTE && !b.drawingView.isDrawingEnabled) {
                    toggleVideoPlayback(b, showPulse = true)
                    return true
                }
                if (b.groupSlidersContainer.visibility == View.VISIBLE && !(isTabletLayout && isTabletSideInspectorActive)) {
                    closeActiveToolPanel(b)
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (isGifMode || b.drawingView.isDrawingEnabled || mode == PIPETTE) {
                    return false
                }
                val values = FloatArray(9)
                mainMatrix.getValues(values)
                val baseValues = FloatArray(9)
                baselineMatrix.getValues(baseValues)
                val currentScale = values[Matrix.MSCALE_X]
                val baseScale = baseValues[Matrix.MSCALE_X].takeIf { it > 0.01f } ?: 1f

                if (isZoomedAboveBaseline() || isShiftedFromBaseline() || abs(currentScale - baseScale) > baseScale * 0.12f) {
                    animateMainMatrixTo(b, baselineMatrix, 220L, isReturningToBaseline = true)
                } else {
                    val targetScale = (baseScale * 2.0f).coerceIn(MIN_ZOOM, MAX_ZOOM)
                    val factor = targetScale / currentScale.coerceAtLeast(0.01f)
                    val target = Matrix(mainMatrix)
                    target.postScale(factor, factor, e.x, e.y)
                    clampMatrixToBounds(b, target)
                    animateMainMatrixTo(b, target, 220L)
                }
                return true
            }
        })

        val canvasTargets = listOf(b.ivEditorPreview, b.videoPreviewView)
        if (isTabletLayout) {
            val scrollListener = View.OnGenericMotionListener { _, event ->
                if (event.action == MotionEvent.ACTION_SCROLL &&
                    (event.source and android.view.InputDevice.SOURCE_CLASS_POINTER) != 0 &&
                    !isGifMode && !b.drawingView.isDrawingEnabled
                ) {
                    val vScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                    if (vScroll != 0f) {
                        val values = FloatArray(9)
                        mainMatrix.getValues(values)
                        val currentScale = values[Matrix.MSCALE_X]
                        if (currentScale.isFinite() && currentScale > 0.001f) {
                            val rawFactor = if (vScroll > 0f) 1.12f else 0.89f
                            val clampedTarget = (currentScale * rawFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
                            val finalFactor = clampedTarget / currentScale
                            mainMatrix.postScale(finalFactor, finalFactor, event.x, event.y)
                            isSyncingScaleSlider = true
                            try {
                                b.sliderScale.value = clampedTarget
                            } finally {
                                isSyncingScaleSlider = false
                            }
                            b.tvValScale.text = String.format(Locale.US, "%.2f×", b.sliderScale.value)
                            updatePreview(b)
                            return@OnGenericMotionListener true
                        }
                    }
                }
                false
            }
            canvasTargets.forEach { it.setOnGenericMotionListener(scrollListener) }
        }

        val touchListener = View.OnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            if (mode == PIPETTE) {
                if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_MOVE) {
                    sampleColor(b, event.x, event.y)
                    if (event.actionMasked == MotionEvent.ACTION_UP) {
                        mode = NONE
                        updateBackCallbackState()
                        b.drawingView.isDrawingEnabled = (currentToolIndex == 2)
                        b.drawingView.visibility = if (currentToolIndex == 2 || b.drawingView.hasHistory()) View.VISIBLE else View.GONE
                    }
                }
                return@OnTouchListener true
            }
            if (b.drawingView.isDrawingEnabled) return@OnTouchListener false
            handleTouch(b, event)
            updateTopActionVisibility(b)
            true
        }
        canvasTargets.forEach { it.setOnTouchListener(touchListener) }

        b.btnDone.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            saveAndFinish(b)
        }
    }

    private fun setupFilterPresets(b: ActivityPhotoEditorContentBinding) {
        val density = resources.displayMetrics.density
        b.layoutFilterPresets.removeAllViews()
        filterPresetViews.clear()

        filterPresets.forEachIndexed { index, preset ->
            val tv = TextView(this).apply {
                layoutParams = ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    (36 * density).toInt()
                ).apply {
                    marginEnd = if (index < filterPresets.lastIndex) (6 * density).toInt() else 0
                }
                text = preset.name
                textSize = 12.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                setPadding((14 * density).toInt(), 0, (14 * density).toInt(), 0)
                setBackgroundResource(R.drawable.bg_blur_glass_panel)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    applyFilterPreset(b, index, animate = true)
                }
            }
            filterPresetViews.add(tv)
            b.layoutFilterPresets.addView(tv)
        }
        b.layoutFilterPresets.post { updateFilterPresetChips() }
    }

    private fun updateFilterPresetChips() {
        val accent = ColorAccentManager.getCurrentAccentColor(this)
        val isBrightAccent = ColorUtils.calculateLuminance(accent) > 0.45
        val onAccent = if (isBrightAccent) "#0F172A".toColorInt() else Color.WHITE
        val idleBg = "#1CFFFFFF".toColorInt()
        val idleText = "#CBD5E1".toColorInt()

        filterPresetViews.forEachIndexed { idx, tv ->
            val selected = idx == activeFilterPresetIndex
            tv.backgroundTintList = ColorStateList.valueOf(if (selected) accent else idleBg)
            tv.setTextColor(if (selected) onAccent else idleText)
            tv.animate()
                .scaleX(if (selected) 1.04f else 1f)
                .scaleY(if (selected) 1.04f else 1f)
                .setDuration(150L)
                .start()
        }
    }

    private fun applyFilterPreset(b: ActivityPhotoEditorContentBinding, index: Int, animate: Boolean = true) {
        val preset = filterPresets.getOrNull(index) ?: return
        activeFilterPresetIndex = index
        updateFilterPresetChips()

        filterAnimator?.cancel()
        if (!animate || PrimeTransitions.areAnimationsDisabled(this)) {
            brightness = preset.brightness
            contrast = preset.contrast
            saturation = preset.saturation
            temperature = preset.temperature
            tint = preset.tint
            b.sliderBrightness.value = brightness
            b.sliderContrast.value = contrast
            b.sliderSaturation.value = saturation
            b.sliderTemperature.value = temperature
            b.sliderTint.value = tint
            updateNumericLabels(b)
            updatePreview(b)
            return
        }

        val sB = brightness; val sC = contrast; val sS = saturation; val sTemp = temperature; val sTint = tint
        filterAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220L
            interpolator = FastOutSlowInInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                brightness = sB + (preset.brightness - sB) * f
                contrast = sC + (preset.contrast - sC) * f
                saturation = sS + (preset.saturation - sS) * f
                temperature = sTemp + (preset.temperature - sTemp) * f
                tint = sTint + (preset.tint - sTint) * f

                b.sliderBrightness.value = brightness.coerceIn(-100f, 100f)
                b.sliderContrast.value = contrast.coerceIn(0.5f, 2.0f)
                b.sliderSaturation.value = saturation.coerceIn(0f, 2.0f)
                b.sliderTemperature.value = temperature.coerceIn(-50f, 50f)
                b.sliderTint.value = tint.coerceIn(-50f, 50f)
                updateNumericLabels(b)
                updatePreview(b)
            }
            start()
        }
    }

    private fun toggleVideoPlayback(b: ActivityPhotoEditorContentBinding, showPulse: Boolean) {
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
            if (showPulse) showVideoPlayOverlayPulse(b, isPlayingAfter = false)
        } else {
            if (trimEndMs > trimStartMs && (player.currentPosition < trimStartMs || player.currentPosition >= trimEndMs - 50L)) {
                player.seekTo(trimStartMs)
            }
            player.play()
            if (showPulse) showVideoPlayOverlayPulse(b, isPlayingAfter = true)
        }
    }

    private fun showVideoPlayOverlayPulse(b: ActivityPhotoEditorContentBinding, isPlayingAfter: Boolean) {
        b.ivVideoPlayOverlay.setImageResource(
            if (isPlayingAfter) R.drawable.ic_media_play else R.drawable.ic_media_pause
        )
        b.blurVideoPlayOverlay.animate().cancel()
        b.blurVideoPlayOverlay.visibility = View.VISIBLE
        b.blurVideoPlayOverlay.alpha = 0f
        b.blurVideoPlayOverlay.scaleX = 0.85f
        b.blurVideoPlayOverlay.scaleY = 0.85f
        b.blurVideoPlayOverlay.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(140L)
            .setInterpolator(FastOutSlowInInterpolator())
            .withEndAction {
                b.blurVideoPlayOverlay.animate()
                    .alpha(0f)
                    .scaleX(1.12f)
                    .scaleY(1.12f)
                    .setStartDelay(280L)
                    .setDuration(220L)
                    .withEndAction {
                        b.blurVideoPlayOverlay.visibility = View.GONE
                    }
                    .start()
            }
            .start()
    }

    private fun setVideoSpeed(b: ActivityPhotoEditorContentBinding, speed: Float) {
        b.root.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        videoSpeed = speed
        exoPlayer?.playbackParameters = PlaybackParameters(speed)
        updateSpeedChipsUi(b)
        updateTrimLabels(b)
        updateTopActionVisibility(b)
    }

    private fun updateSpeedChipsUi(b: ActivityPhotoEditorContentBinding) {
        val accent = ColorAccentManager.getCurrentAccentColor(this)
        val isBrightAccent = ColorUtils.calculateLuminance(accent) > 0.45
        val onAccent = if (isBrightAccent) "#0F172A".toColorInt() else Color.WHITE
        val idleBg = "#18FFFFFF".toColorInt()
        val idleText = "#CBD5E1".toColorInt()

        val chips = listOf(
            0.5f to b.chipSpeed05,
            1.0f to b.chipSpeed10,
            1.5f to b.chipSpeed15,
            2.0f to b.chipSpeed20
        )
        chips.forEach { (spd, tv) ->
            val selected = abs(videoSpeed - spd) < 0.05f
            tv.backgroundTintList = ColorStateList.valueOf(if (selected) accent else idleBg)
            tv.setTextColor(if (selected) onAccent else idleText)
        }
    }

    private fun updateMuteToggleUi(b: ActivityPhotoEditorContentBinding) {
        val accent = ColorAccentManager.getCurrentAccentColor(this)
        val isBrightAccent = ColorUtils.calculateLuminance(accent) > 0.45
        if (isVideoMuted) {
            b.btnVideoMuteToggle.text = "Без звука"
            b.btnVideoMuteToggle.setIconResource(R.drawable.ic_volume_off)
            b.btnVideoMuteToggle.backgroundTintList = ColorStateList.valueOf(accent)
            val tint = if (isBrightAccent) "#0F172A".toColorInt() else Color.WHITE
            b.btnVideoMuteToggle.setTextColor(tint)
            b.btnVideoMuteToggle.iconTint = ColorStateList.valueOf(tint)
        } else {
            b.btnVideoMuteToggle.text = "Звук"
            b.btnVideoMuteToggle.setIconResource(R.drawable.ic_volume_up)
            b.btnVideoMuteToggle.backgroundTintList = ColorStateList.valueOf("#22FFFFFF".toColorInt())
            b.btnVideoMuteToggle.setTextColor(Color.WHITE)
            b.btnVideoMuteToggle.iconTint = ColorStateList.valueOf(Color.WHITE)
        }
    }

    private fun captureCurrentVideoFrameAsPhoto(b: ActivityPhotoEditorContentBinding) {
        val srcUri = originalUri ?: return
        val player = exoPlayer
        val posMs = player?.currentPosition ?: trimStartMs
        player?.pause()

        val viewWidth = b.videoPreviewView.width
        val viewHeight = b.videoPreviewView.height
        val drawingBitmap = b.drawingView.getResultBitmap()
        val cropActive = isCropFrameActive && b.cropOverlayView.visibility == View.VISIBLE
        val cropRect = Rect()
        if (cropActive) b.cropOverlayView.getCropScreenRect(cropRect)
        val viewRect = Rect()
        b.videoPreviewView.getGlobalVisibleRect(viewRect)
        val cm = getCurrentColorMatrix()
        val finalMat = buildFinalDisplayMatrix(b)
        val hasGeom = rotationAngle != 0f || perspectiveFactor != 0f || isMirrored ||
            (mainMatrix != baselineMatrix) || drawingBitmap != null
        val hdQuality = isHdQuality

        ioExecutor.execute {
            var retriever: MediaMetadataRetriever? = null
            try {
                retriever = MediaMetadataRetriever()
                if ("file".equals(srcUri.scheme, ignoreCase = true) && srcUri.path != null && File(srcUri.path!!).exists()) {
                    retriever.setDataSource(srcUri.path)
                } else {
                    retriever.setDataSource(this, srcUri)
                }
                val timeUs = posMs.coerceAtLeast(0L) * 1000L
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)

                if (frame != null) {
                    val outBmp = renderFrameBitmapWithEdits(
                        frame = frame,
                        colorMatrix = cm,
                        finalMatrix = finalMat,
                        hasGeometryOrDrawing = hasGeom,
                        cropActive = cropActive,
                        cropRect = cropRect,
                        viewRect = viewRect,
                        viewWidth = viewWidth,
                        viewHeight = viewHeight,
                        drawingBitmap = drawingBitmap,
                        hdQuality = hdQuality
                    )
                    val outFile = File(cacheDir, "frame_capture_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(outFile).use { out ->
                        outBmp.compress(Bitmap.CompressFormat.JPEG, if (hdQuality) 94 else 84, out)
                        out.flush()
                    }
                    if (outBmp != frame && !outBmp.isRecycled) try { outBmp.recycle() } catch (_: Throwable) {}
                    if (!frame.isRecycled) try { frame.recycle() } catch (_: Throwable) {}

                    val frameUri = Uri.fromFile(outFile)
                    runOnUiThread {
                        if (isDestroyed || isFinishing) return@runOnUiThread
                        PrimeNotification.show(this, "Стоп-кадр открыт как фото")
                        loadMediaUriIntoEditor(b, frameUri)
                    }
                } else {
                    runOnUiThread {
                        if (!isDestroyed && !isFinishing) {
                            PrimeNotification.show(this, "Не удалось захватить кадр")
                        }
                    }
                }
            } catch (t: Throwable) {
                t.printStackTrace()
                runOnUiThread {
                    if (!isDestroyed && !isFinishing) {
                        PrimeNotification.show(this, "Не удалось захватить кадр")
                    }
                }
            } finally {
                try { retriever?.release() } catch (_: Throwable) {}
            }
        }
    }

    private fun renderFrameBitmapWithEdits(
        frame: Bitmap,
        colorMatrix: ColorMatrix,
        finalMatrix: Matrix,
        hasGeometryOrDrawing: Boolean,
        cropActive: Boolean,
        cropRect: Rect,
        viewRect: Rect,
        viewWidth: Int,
        viewHeight: Int,
        drawingBitmap: Bitmap?,
        hdQuality: Boolean
    ): Bitmap {
        if (!cropActive && !hasGeometryOrDrawing) {
            val maxDim = if (hdQuality) maxOf(frame.width, frame.height) else 1280
            val scale = (maxDim.toFloat() / maxOf(frame.width, frame.height)).coerceAtMost(1f)
            val outW = (frame.width * scale).toInt().coerceAtLeast(1)
            val outH = (frame.height * scale).toInt().coerceAtLeast(1)
            val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            paint.colorFilter = ColorMatrixColorFilter(colorMatrix)
            canvas.drawBitmap(frame, Matrix().apply { setScale(scale, scale) }, paint)
            return out
        }

        val w = viewWidth.coerceAtLeast(frame.width)
        val h = viewHeight.coerceAtLeast(frame.height)
        val canvasBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(colorMatrix)
        canvas.drawBitmap(frame, finalMatrix, paint)
        drawingBitmap?.let { db ->
            canvas.drawBitmap(db, 0f, 0f, null)
            try { if (!db.isRecycled) db.recycle() } catch (_: Throwable) {}
        }

        if (cropActive && cropRect.width() > 0 && cropRect.height() > 0 && viewRect.width() > 0 && viewRect.height() > 0) {
            val cLeft = (cropRect.left - viewRect.left).coerceIn(0, canvasBitmap.width - 1)
            val cTop = (cropRect.top - viewRect.top).coerceIn(0, canvasBitmap.height - 1)
            val cRight = (cropRect.right - viewRect.left).coerceIn(cLeft + 1, canvasBitmap.width)
            val cBottom = (cropRect.bottom - viewRect.top).coerceIn(cTop + 1, canvasBitmap.height)
            val cw = cRight - cLeft
            val ch = cBottom - cTop
            if (cw > 0 && ch > 0 && (cw < canvasBitmap.width || ch < canvasBitmap.height)) {
                val cropped = Bitmap.createBitmap(canvasBitmap, cLeft, cTop, cw, ch)
                canvasBitmap.recycle()
                return cropped
            }
        } else if (!cropActive) {
            val mapped = RectF(0f, 0f, frame.width.toFloat(), frame.height.toFloat())
            finalMatrix.mapRect(mapped)
            if (mapped.intersect(0f, 0f, canvasBitmap.width.toFloat(), canvasBitmap.height.toFloat())) {
                val cLeft = kotlin.math.floor(mapped.left.toDouble()).toInt().coerceIn(0, canvasBitmap.width - 1)
                val cTop = kotlin.math.floor(mapped.top.toDouble()).toInt().coerceIn(0, canvasBitmap.height - 1)
                val cRight = kotlin.math.ceil(mapped.right.toDouble()).toInt().coerceIn(cLeft + 1, canvasBitmap.width)
                val cBottom = kotlin.math.ceil(mapped.bottom.toDouble()).toInt().coerceIn(cTop + 1, canvasBitmap.height)
                val cw = cRight - cLeft
                val ch = cBottom - cTop
                if (cw >= 16 && ch >= 16 && (cw < canvasBitmap.width || ch < canvasBitmap.height)) {
                    val cropped = Bitmap.createBitmap(canvasBitmap, cLeft, cTop, cw, ch)
                    canvasBitmap.recycle()
                    return cropped
                }
            }
        }
        return canvasBitmap
    }

    private fun closeActiveToolPanel(b: ActivityPhotoEditorContentBinding) {
        if (b.groupSlidersContainer.visibility != View.VISIBLE) return
        val activeId = when {
            b.layoutGroupVideoTrim.visibility == View.VISIBLE -> R.id.toolVideoTrim
            b.layoutGroupLight.visibility == View.VISIBLE -> R.id.toolLight
            b.layoutGroupGeometry.visibility == View.VISIBLE -> R.id.toolGeometry
            b.layoutGroupBrush.visibility == View.VISIBLE -> R.id.toolBrushGroup
            else -> -1
        }
        if (activeId != -1) {
            b.root.findViewById<View>(activeId)?.performClick()
        }
    }

    private fun rotateBy90(b: ActivityPhotoEditorContentBinding, deltaDeg: Float) {
        val next = ((rotationAngle + deltaDeg) % 360f + 360f) % 360f
        rotationAngle = next
        isSyncingScaleSlider = true
        try {
            b.sliderRotate.value = next.coerceIn(0f, 360f)
        } finally {
            isSyncingScaleSlider = false
        }
        if (!isCropFrameActive && !b.drawingView.hasHistory() && !isZoomedAboveBaseline() && !isShiftedFromBaseline()) {
            centerImage(b, animate = true)
        } else {
            updateNumericLabels(b)
            updatePreview(b)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val b = binding
        if (isTabletLayout && b != null && !b.etCaption.hasFocus() && event != null) {
            val isCtrl = event.isCtrlPressed || event.isMetaPressed
            when (keyCode) {
                KeyEvent.KEYCODE_Z -> if (isCtrl) {
                    if (event.isShiftPressed) b.drawingView.redo() else b.drawingView.undo()
                    return true
                }
                KeyEvent.KEYCODE_Y -> if (isCtrl) {
                    b.drawingView.redo()
                    return true
                }
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> if (isCtrl) {
                    saveAndFinish(b)
                    return true
                }
                KeyEvent.KEYCODE_ESCAPE -> {
                    if (mode == PIPETTE || currentToolIndex != -1) {
                        onBackPressedDispatcher.onBackPressed()
                        return true
                    }
                }
                KeyEvent.KEYCODE_SPACE -> if (isVideoMode) {
                    toggleVideoPlayback(b, showPulse = true)
                    return true
                }
                KeyEvent.KEYCODE_R -> if (!isGifMode) {
                    rotateBy90(b, 90f)
                    return true
                }
                KeyEvent.KEYCODE_LEFT_BRACKET -> if (currentToolIndex == 2) {
                    val nextSize = (brushSize - 5f).coerceIn(5f, 100f)
                    brushSize = nextSize
                    b.sliderBrushSize.value = nextSize
                    b.drawingView.setBrushSize(nextSize)
                    updateNumericLabels(b)
                    return true
                }
                KeyEvent.KEYCODE_RIGHT_BRACKET -> if (currentToolIndex == 2) {
                    val nextSize = (brushSize + 5f).coerceIn(5f, 100f)
                    brushSize = nextSize
                    b.sliderBrushSize.value = nextSize
                    b.drawingView.setBrushSize(nextSize)
                    updateNumericLabels(b)
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun updateNumericLabels(b: ActivityPhotoEditorContentBinding) {
        b.tvValBrightness.text = String.format(Locale.US, "%+.0f", brightness)
        b.tvValContrast.text = String.format(Locale.US, "%.2f×", contrast)
        b.tvValSaturation.text = "${(saturation * 100).toInt()}%"
        b.tvValTemperature.text = String.format(Locale.US, "%+.0f", temperature)
        b.tvValTint.text = String.format(Locale.US, "%+.0f", tint)

        b.tvValScale.text = String.format(Locale.US, "%.2f×", b.sliderScale.value)
        b.tvValRotate.text = "${rotationAngle.toInt()}°"
        b.tvValPerspective.text = String.format(Locale.US, "%.2f", perspectiveFactor)

        b.tvValBrushSize.text = "${brushSize.toInt()} px"
        b.tvValBrushHardness.text = "${(brushHardness * 100).toInt()}%"
    }

    private fun updateToolHighlight(b: ActivityPhotoEditorContentBinding) {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isBrightAccent = ColorUtils.calculateLuminance(accentColor) > 0.45
        val activeIconColor = if (isBrightAccent) "#0F172A".toColorInt() else Color.WHITE

        val tools = listOf(
            0 to b.toolLight,
            1 to b.toolGeometry,
            2 to b.toolBrushGroup,
            3 to b.toolVideoTrim
        )
        tools.forEach { (idx, btn) ->
            val isActive = currentToolIndex == idx
            btn.backgroundTintList = ColorStateList.valueOf(if (isActive) accentColor else Color.TRANSPARENT)
            btn.imageTintList = ColorStateList.valueOf(if (isActive) activeIconColor else Color.WHITE)
        }

        if (isTabletLayout) {
            val railLabels = listOf(
                0 to b.tvRailLightLabel,
                1 to b.tvRailGeometryLabel,
                2 to b.tvRailBrushLabel,
                3 to b.tvRailVideoLabel
            )
            railLabels.forEach { (idx, tv) ->
                val isActive = currentToolIndex == idx
                tv?.setTextColor(if (isActive) Color.WHITE else "#94A3B8".toColorInt())
            }
        }
    }

    private fun applyAccentColors(b: ActivityPhotoEditorContentBinding) {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val accentCsl = ColorStateList.valueOf(accentColor)
        val isBrightAccent = ColorUtils.calculateLuminance(accentColor) > 0.45

        b.btnDone.backgroundTintList = accentCsl
        b.btnDone.imageTintList = ColorStateList.valueOf(if (isBrightAccent) "#0F172A".toColorInt() else Color.WHITE)
        b.pbExportProgress.setIndicatorColor(accentColor)
        b.videoTimelineTrimmer.setAccentColor(accentColor)
        b.cropOverlayView.setAccentColor(accentColor)
        updateCropPresetChips(b)

        val sliders = listOf(
            b.sliderBrightness, b.sliderContrast, b.sliderSaturation,
            b.sliderTemperature, b.sliderTint, b.sliderScale,
            b.sliderRotate, b.sliderPerspective, b.sliderBrushSize,
            b.sliderBrushHardness
        )
        for (slider in sliders) {
            slider.thumbTintList = accentCsl
            slider.trackActiveTintList = accentCsl
        }

        b.btnModeBrush.backgroundTintList = accentCsl
    }

    private fun sampleColor(b: ActivityPhotoEditorContentBinding, x: Float, y: Float) {
        if (isVideoMode) {
            val srcUri = originalUri ?: return
            val posMs = exoPlayer?.currentPosition ?: trimStartMs
            val displayMat = buildFinalDisplayMatrix(b)
            val inverse = Matrix()
            if (!displayMat.invert(inverse)) return
            val pts = floatArrayOf(x, y)
            inverse.mapPoints(pts)
            ioExecutor.execute {
                var retriever: MediaMetadataRetriever? = null
                try {
                    retriever = MediaMetadataRetriever()
                    if ("file".equals(srcUri.scheme, ignoreCase = true) && srcUri.path != null && File(srcUri.path!!).exists()) {
                        retriever.setDataSource(srcUri.path)
                    } else {
                        retriever.setDataSource(this, srcUri)
                    }
                    val frame = retriever.getFrameAtTime(posMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (frame != null) {
                        val px = pts[0].toInt().coerceIn(0, frame.width - 1)
                        val py = pts[1].toInt().coerceIn(0, frame.height - 1)
                        val picked = frame.getPixel(px, py)
                        frame.recycle()
                        runOnUiThread {
                            if (isDestroyed || isFinishing) return@runOnUiThread
                            currentBrushColor = picked
                            b.drawingView.setBrushColor(picked)
                            b.brushPreview.backgroundTintList = ColorStateList.valueOf(picked)
                            updateBrushSwatchSelection(b)
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    try { retriever?.release() } catch (_: Throwable) {}
                }
            }
            return
        }
        val bitmap = originalBitmap ?: return
        val inverse = Matrix()
        b.ivEditorPreview.imageMatrix.invert(inverse)
        val pts = floatArrayOf(x, y)
        inverse.mapPoints(pts)
        val px = pts[0].toInt().coerceIn(0, bitmap.width - 1)
        val py = pts[1].toInt().coerceIn(0, bitmap.height - 1)
        currentBrushColor = bitmap.getPixel(px, py)
        b.drawingView.setBrushColor(currentBrushColor)
        b.brushPreview.backgroundTintList = ColorStateList.valueOf(currentBrushColor)
        updateBrushSwatchSelection(b)
    }

    private fun toolVisualOrder(index: Int): Int = if (index == 3) -1 else index

    private fun closeActiveToolPanelImmediate(b: ActivityPhotoEditorContentBinding) {
        panelHeightAnimator?.cancel()
        b.scrollToolControls.layoutParams = b.scrollToolControls.layoutParams.apply {
            height = ViewGroup.LayoutParams.WRAP_CONTENT
        }
        b.groupSlidersContainer.animate().withEndAction(null).cancel()
        b.layoutGroupVideoTrim.animate().withEndAction(null).cancel()
        b.layoutGroupLight.animate().withEndAction(null).cancel()
        b.layoutGroupGeometry.animate().withEndAction(null).cancel()
        b.layoutGroupBrush.animate().withEndAction(null).cancel()

        b.layoutGroupVideoTrim.visibility = View.GONE
        b.layoutGroupLight.visibility = View.GONE
        b.layoutGroupGeometry.visibility = View.GONE
        b.layoutGroupBrush.visibility = View.GONE
        b.groupSlidersContainer.visibility = View.GONE
        b.groupSlidersContainer.translationX = 0f
        b.groupSlidersContainer.translationY = 0f
        b.groupSlidersContainer.scaleX = 1f
        b.groupSlidersContainer.scaleY = 1f
        b.groupSlidersContainer.alpha = 1f

        activeToolGroupView = null
        currentToolIndex = -1
        b.drawingView.isDrawingEnabled = false
        b.drawingView.visibility = if (!isGifMode && b.drawingView.hasHistory()) View.VISIBLE else View.GONE
        b.tsEditorTitle.setText(defaultTitle())
        updateToolHighlight(b)
        updateGalleryStripVisibility(b)
        updateBackCallbackState()
    }

    private fun animateScrollPanelHeight(b: ActivityPhotoEditorContentBinding, targetContent: View) {
        val scroll = b.scrollToolControls
        val contentHolder = targetContent.parent as? View ?: return
        val startHeight = scroll.height
        if (startHeight <= 0 || PrimeTransitions.areAnimationsDisabled(this)) {
            panelHeightAnimator?.cancel()
            scroll.layoutParams = scroll.layoutParams.apply {
                height = ViewGroup.LayoutParams.WRAP_CONTENT
            }
            return
        }

        val innerW = (contentHolder.width - contentHolder.paddingLeft - contentHolder.paddingRight)
            .takeIf { it > 0 }
            ?: (scroll.width - contentHolder.paddingLeft - contentHolder.paddingRight).takeIf { it > 0 }
            ?: return
        targetContent.measure(
            View.MeasureSpec.makeMeasureSpec(innerW, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val rawTargetH = targetContent.measuredHeight + contentHolder.paddingTop + contentHolder.paddingBottom
        val maxH = scroll.maxHeightPx.takeIf { it > 0 } ?: rawTargetH
        val targetHeight = rawTargetH.coerceIn(1, maxH)
        if (abs(startHeight - targetHeight) <= 2) {
            scroll.layoutParams = scroll.layoutParams.apply {
                height = ViewGroup.LayoutParams.WRAP_CONTENT
            }
            return
        }

        panelHeightAnimator?.cancel()
        panelHeightAnimator = ValueAnimator.ofInt(startHeight, targetHeight).apply {
            duration = 240L
            interpolator = heroEnterInterpolator
            addUpdateListener { va ->
                val h = va.animatedValue as Int
                scroll.layoutParams = scroll.layoutParams.apply { height = h }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    panelHeightAnimator = null
                    scroll.layoutParams = scroll.layoutParams.apply {
                        height = ViewGroup.LayoutParams.WRAP_CONTENT
                    }
                    scheduleViewportRefit(b, animate = true)
                    refreshChromeBlurOnce(b)
                }

                override fun onAnimationCancel(animation: Animator) {
                    scroll.layoutParams = scroll.layoutParams.apply {
                        height = ViewGroup.LayoutParams.WRAP_CONTENT
                    }
                }
            })
            start()
        }
    }

    private fun toggleToolGroup(b: ActivityPhotoEditorContentBinding, group: View, title: String) {
        val isCurrentlyVisible = (activeToolGroupView === group) ||
            (activeToolGroupView == null && group.visibility == View.VISIBLE)
        val newIndex = when (group.id) {
            R.id.layoutGroupLight -> 0
            R.id.layoutGroupGeometry -> 1
            R.id.layoutGroupBrush -> 2
            R.id.layoutGroupVideoTrim -> 3
            else -> -1
        }

        if (isCurrentlyVisible) {
            activeToolGroupView = null
            currentToolIndex = -1
            b.drawingView.isDrawingEnabled = false
            b.drawingView.visibility = if (!isGifMode && b.drawingView.hasHistory()) View.VISIBLE else View.GONE
            updateToolHighlight(b)
            updateBackCallbackState()
            animateHideToolGroup(b) {
                group.visibility = View.GONE
                b.groupSlidersContainer.visibility = View.GONE
                b.tsEditorTitle.setText(defaultTitle())
                updateGalleryStripVisibility(b)
                refreshChromeBlurOnce(b)
            }
        } else {
            val activeGroup = activeToolGroupView ?: when {
                b.layoutGroupVideoTrim.visibility == View.VISIBLE -> b.layoutGroupVideoTrim
                b.layoutGroupLight.visibility == View.VISIBLE -> b.layoutGroupLight
                b.layoutGroupGeometry.visibility == View.VISIBLE -> b.layoutGroupGeometry
                b.layoutGroupBrush.visibility == View.VISIBLE -> b.layoutGroupBrush
                else -> null
            }

            if (newIndex == 3) {
                pendingTrimmerUri?.let { u ->
                    if (u == originalUri && pendingTrimmerDurMs > 0L && loadedTrimmerUri != u) {
                        loadedTrimmerUri = u
                        loadedTrimmerDurMs = pendingTrimmerDurMs
                        b.videoTimelineTrimmer.setVideoSource(u, pendingTrimmerDurMs)
                    }
                }
            }

            b.scrollToolControls.scrollTo(0, 0)
            updateScrollMaxHeight(b)
            b.tvTabletPanelTitle?.text = title
            activeToolGroupView = group

            if (activeGroup != null && activeGroup !== group) {
                val isForward = toolVisualOrder(newIndex) > toolVisualOrder(currentToolIndex)
                b.groupSlidersContainer.animate().withEndAction(null).cancel()
                b.groupSlidersContainer.alpha = 1f
                b.groupSlidersContainer.translationX = 0f
                b.groupSlidersContainer.translationY = 0f
                b.groupSlidersContainer.scaleX = 1f
                b.groupSlidersContainer.scaleY = 1f
                b.groupSlidersContainer.visibility = View.VISIBLE
                animateHorizontalTransition(b, activeGroup, group, isForward)
                b.tsEditorTitle.setText(title)
                currentToolIndex = newIndex
            } else {
                panelHeightAnimator?.cancel()
                b.scrollToolControls.layoutParams = b.scrollToolControls.layoutParams.apply {
                    height = ViewGroup.LayoutParams.WRAP_CONTENT
                }
                listOf(b.layoutGroupVideoTrim, b.layoutGroupLight, b.layoutGroupGeometry, b.layoutGroupBrush)
                    .forEach { v ->
                        v.animate().withEndAction(null).cancel()
                        if (v !== group) {
                            v.visibility = View.GONE
                            v.translationX = 0f
                            v.translationY = 0f
                            v.alpha = 1f
                        }
                    }

                group.visibility = View.VISIBLE
                group.translationX = 0f
                group.translationY = 0f
                group.alpha = 1f
                b.groupSlidersContainer.visibility = View.VISIBLE
                b.groupSlidersContainer.alpha = 1f
                b.tsEditorTitle.setText(title)
                currentToolIndex = newIndex
                animateShowToolGroup(b)
            }

            b.drawingView.isDrawingEnabled = (newIndex == 2)
            b.drawingView.visibility = if (newIndex == 2 || b.drawingView.hasHistory()) View.VISIBLE else View.GONE
            updateToolHighlight(b)
            updateGalleryStripVisibility(b)
            refreshChromeBlurOnce(b)
        }
        updateBackCallbackState()
    }

    private fun animateHorizontalTransition(b: ActivityPhotoEditorContentBinding, oldView: View, newView: View, isForward: Boolean) {
        oldView.animate().withEndAction(null).cancel()
        newView.animate().withEndAction(null).cancel()

        listOf(b.layoutGroupVideoTrim, b.layoutGroupLight, b.layoutGroupGeometry, b.layoutGroupBrush)
            .forEach { v ->
                if (v !== oldView && v !== newView) {
                    v.animate().withEndAction(null).cancel()
                    v.visibility = View.GONE
                    v.translationX = 0f
                    v.translationY = 0f
                    v.alpha = 1f
                }
            }

        if (oldView === newView) {
            newView.translationX = 0f
            newView.translationY = 0f
            newView.alpha = 1f
            newView.visibility = View.VISIBLE
            return
        }

        val density = resources.displayMetrics.density
        animateScrollPanelHeight(b, newView)

        if (PrimeTransitions.areAnimationsDisabled(this)) {
            oldView.visibility = View.GONE
            newView.translationX = 0f
            newView.translationY = 0f
            newView.alpha = 1f
            newView.visibility = View.VISIBLE
            return
        }

        if (isTabletLayout && isTabletSideInspectorActive) {
            val offset = 32f * density
            val outY = if (isForward) -offset else offset
            val inY = if (isForward) offset else -offset

            newView.translationX = 0f
            newView.translationY = inY
            newView.visibility = View.VISIBLE
            newView.alpha = 0f

            oldView.animate()
                .translationY(outY)
                .alpha(0f)
                .setDuration(190L)
                .setInterpolator(heroEnterInterpolator)
                .withEndAction {
                    if (activeToolGroupView !== oldView) {
                        oldView.visibility = View.GONE
                    }
                    oldView.translationY = 0f
                    oldView.alpha = 1f
                }
                .start()

            newView.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(240L)
                .setInterpolator(heroEnterInterpolator)
                .start()
            return
        }

        val sharedOffset = 42f * density
        val outTranslation = if (isForward) -sharedOffset else sharedOffset
        val inTranslation = if (isForward) sharedOffset else -sharedOffset

        newView.translationY = 0f
        newView.translationX = inTranslation
        newView.visibility = View.VISIBLE
        newView.alpha = 0f

        oldView.animate()
            .translationX(outTranslation)
            .alpha(0f)
            .setDuration(180L)
            .setInterpolator(heroEnterInterpolator)
            .withEndAction {
                if (activeToolGroupView !== oldView) {
                    oldView.visibility = View.GONE
                }
                oldView.translationX = 0f
                oldView.alpha = 1f
                refreshChromeBlurOnce(b)
            }
            .start()

        newView.animate()
            .translationX(0f)
            .alpha(1f)
            .setDuration(240L)
            .setInterpolator(heroEnterInterpolator)
            .start()
    }

    private fun animateShowToolGroup(b: ActivityPhotoEditorContentBinding) {
        b.groupSlidersContainer.animate().withEndAction(null).cancel()
        val density = resources.displayMetrics.density
        b.groupSlidersContainer.alpha = 0f
        b.groupSlidersContainer.scaleX = 0.97f
        b.groupSlidersContainer.scaleY = 0.97f
        if (isTabletLayout && isTabletSideInspectorActive) {
            b.groupSlidersContainer.translationY = 0f
            b.groupSlidersContainer.translationX = -28f * density
            b.groupSlidersContainer.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationX(0f)
                .setDuration(240L)
                .setInterpolator(heroEnterInterpolator)
                .withEndAction { refreshChromeBlurOnce(b) }
                .start()
        } else {
            b.groupSlidersContainer.translationX = 0f
            b.groupSlidersContainer.translationY = 28f * density
            b.groupSlidersContainer.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .setDuration(240L)
                .setInterpolator(heroEnterInterpolator)
                .withEndAction { refreshChromeBlurOnce(b) }
                .start()
        }
    }

    private fun animateHideToolGroup(b: ActivityPhotoEditorContentBinding, onEnd: () -> Unit) {
        b.groupSlidersContainer.animate().withEndAction(null).cancel()
        val density = resources.displayMetrics.density
        if (isTabletLayout && isTabletSideInspectorActive) {
            b.groupSlidersContainer.animate()
                .alpha(0f)
                .scaleX(0.97f)
                .scaleY(0.97f)
                .translationX(-28f * density)
                .setDuration(180L)
                .setInterpolator(FastOutSlowInInterpolator())
                .withEndAction {
                    onEnd()
                    b.groupSlidersContainer.translationX = 0f
                    b.groupSlidersContainer.translationY = 0f
                    b.groupSlidersContainer.scaleX = 1f
                    b.groupSlidersContainer.scaleY = 1f
                    b.groupSlidersContainer.alpha = 1f
                }
                .start()
        } else {
            b.groupSlidersContainer.animate()
                .alpha(0f)
                .scaleX(0.97f)
                .scaleY(0.97f)
                .translationY(24f * density)
                .setDuration(180L)
                .setInterpolator(FastOutSlowInInterpolator())
                .withEndAction {
                    onEnd()
                    b.groupSlidersContainer.translationX = 0f
                    b.groupSlidersContainer.translationY = 0f
                    b.groupSlidersContainer.scaleX = 1f
                    b.groupSlidersContainer.scaleY = 1f
                    b.groupSlidersContainer.alpha = 1f
                }
                .start()
        }
    }

    private fun updateTopActionVisibility(b: ActivityPhotoEditorContentBinding) {
        val trimChanged = isVideoMode && videoDurationMs > 0L &&
            (trimStartMs > 60L || trimEndMs < videoDurationMs - 60L)
        val videoChanged = isVideoMode && (trimChanged || isVideoMuted || abs(videoSpeed - 1.0f) >= 0.01f)
        val cropModified = isCropFrameActive && !isProfilePhoto && !isStickerMode
        val hasTransform = brightness != 0f || contrast != 1f || rotationAngle != 0f ||
            perspectiveFactor != 0f || isMirrored || saturation != 1f || temperature != 0f ||
            tint != 0f || videoChanged || cropModified
        val hasDrawing = b.drawingView.hasHistory()
        val hasRedo = b.drawingView.canRedo()
        val matrixChanged = !isAnimatingToBaseline && !isMatrixNear(mainMatrix, baselineMatrix)

        val showReset = hasTransform || hasDrawing || matrixChanged
        b.btnReset.visibility = if (showReset) View.VISIBLE else View.GONE
        val anyVisible = showReset || b.btnUndoTop.visibility == View.VISIBLE || (isTabletLayout && hasRedo)
        if (topActionsShouldBeVisible == anyVisible) return
        topActionsShouldBeVisible = anyVisible

        b.topActionsLayout.animate().cancel()
        if (anyVisible) {
            if (b.topActionsLayout.visibility != View.VISIBLE) {
                b.topActionsLayout.visibility = View.VISIBLE
            }
            b.topActionsLayout.animate()
                .alpha(1f)
                .setDuration(180)
                .withEndAction { refreshChromeBlurOnce(b) }
                .start()
        } else {
            b.topActionsLayout.animate()
                .alpha(0f)
                .setDuration(160)
                .withEndAction {
                    if (topActionsShouldBeVisible == false) {
                        b.topActionsLayout.visibility = View.GONE
                    }
                }
                .start()
        }
    }

    private fun resetAll(b: ActivityPhotoEditorContentBinding) {
        filterAnimator?.cancel()
        brightness = 0f; contrast = 1f; saturation = 1f; temperature = 0f; tint = 0f
        rotationAngle = 0f; perspectiveFactor = 0f; isMirrored = false
        activeFilterPresetIndex = 0
        updateFilterPresetChips()

        if (isVideoMode) {
            isVideoMuted = false
            videoSpeed = 1.0f
            exoPlayer?.volume = 1f
            exoPlayer?.playbackParameters = PlaybackParameters(1.0f)
            if (videoDurationMs > 0L) {
                trimStartMs = 0L
                trimEndMs = videoDurationMs
                b.videoTimelineTrimmer.setTrimRange(0L, videoDurationMs)
                updateTrimLabels(b)
                originalUri?.let { updateVideoInfoBadge(b) }
            }
            updateMuteToggleUi(b)
            updateSpeedChipsUi(b)
        }

        isSyncingScaleSlider = true
        try {
            b.sliderBrightness.value = 0f
            b.sliderContrast.value = 1f
            b.sliderSaturation.value = 1f
            b.sliderTemperature.value = 0f
            b.sliderTint.value = 0f
            b.sliderRotate.value = 0f
            b.sliderPerspective.value = 0f
        } finally {
            isSyncingScaleSlider = false
        }
        b.btnFlipToggle.backgroundTintList = ColorStateList.valueOf("#22FFFFFF".toColorInt())

        isCropFrameActive = isProfilePhoto || isStickerMode
        selectedAspectIndex = if (isCropFrameActive) 2 else 0
        updateCropPresetChips(b)
        b.cropOverlayView.setLockedAspectRatio(
            aspectRatioForPresetIndex(selectedAspectIndex),
            allowEdgeUnlock = !isProfilePhoto && !isStickerMode
        )
        setCropFrameVisible(b, isCropFrameActive)
        if (isCropFrameActive) {
            b.cropOverlayView.resetToDefaultRect(animate = false)
        }
        centerImage(b)
        b.drawingView.clear()
        closeActiveToolPanelImmediate(b)
        originalUri?.toString()?.let { editStatesByUri.remove(it) }
        b.tsEditorTitle.setText(defaultTitle())
        updateTopActionVisibility(b)
        refreshChromeBlurOnce(b)
    }

    private fun saveGifAndFinish(uri: Uri) {
        try {
            val tempFile = File(cacheDir, "avatar_temp_${System.currentTimeMillis()}.gif")
            val inputStream = try {
                contentResolver.openInputStream(uri)
            } catch (_: Throwable) { null }
                ?: if (uri.scheme == "file" && uri.path != null) FileInputStream(File(uri.path!!))
                else FileInputStream(File(uri.toString().removePrefix("file://")))

            inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }

            val gifUriStr = Uri.fromFile(tempFile).toString()
            val captionText = binding?.etCaption?.text?.toString()?.trim() ?: ""
            val resultIntent = Intent().apply {
                putExtra("EDITED_IMAGE_URI", gifUriStr)
                putExtra("EXTRA_IMAGE_URI", gifUriStr)
                putExtra("EXTRA_CAPTION", captionText)
            }
            setResult(RESULT_OK, resultIntent)
            finish()
        } catch (t: Throwable) {
            t.printStackTrace()
            finish()
        }
    }

    private fun setOriginalAndFinish() {
        if (isSaving) return
        if (isGifMode) {
            originalUri?.let {
                saveGifAndFinish(it)
                return
            }
        }
        val srcUri = originalUri
        val captionText = binding?.etCaption?.text?.toString()?.trim() ?: ""
        if (isVideoMode && srcUri != null) {
            isSaving = true
            exoPlayer?.pause()
            val executor = Executors.newSingleThreadExecutor()
            executor.execute {
                try {
                    val outFile = File(cacheDir, "video_orig_${System.currentTimeMillis()}.mp4")
                    var copied = false
                    try {
                        val stream = try {
                            contentResolver.openInputStream(srcUri)
                        } catch (_: Throwable) {
                            val rawPath = srcUri.path ?: srcUri.toString().removePrefix("file://")
                            val f = File(rawPath)
                            if (f.exists()) FileInputStream(f) else null
                        }
                        if (stream != null) {
                            stream.use { input ->
                                FileOutputStream(outFile).use { out ->
                                    input.copyTo(out)
                                    out.flush()
                                }
                            }
                            if (outFile.length() > 0L) copied = true
                        }
                    } catch (_: Throwable) {}

                    val uriStr = if (copied) Uri.fromFile(outFile).toString() else srcUri.toString()
                    val resultIntent = Intent().apply {
                        putExtra("EDITED_IMAGE_URI", uriStr)
                        putExtra("EXTRA_IMAGE_URI", uriStr)
                        putExtra("EDITED_MEDIA_URI", uriStr)
                        putExtra("IS_VIDEO_RESULT", true)
                        putExtra("EXTRA_CAPTION", captionText)
                        putStringArrayListExtra(EXTRA_RESULT_MEDIA_LIST, arrayListOf(uriStr))
                        putExtra(EXTRA_RESULT_MEDIA_IS_VIDEO, booleanArrayOf(true))
                        putStringArrayListExtra(EXTRA_SYNC_SELECTED_URIS, ArrayList(checkedUriOrder))
                        data = Uri.parse(uriStr)
                    }
                    runOnUiThread {
                        if (isDestroyed || isFinishing) return@runOnUiThread
                        setResult(RESULT_OK, resultIntent)
                        finish()
                    }
                } finally {
                    executor.shutdown()
                }
            }
            return
        }

        val bitmap = originalBitmap
        if (!isProfilePhoto && !isStickerMode && srcUri != null) {
            isSaving = true
            val executor = Executors.newSingleThreadExecutor()
            executor.execute {
                try {
                    val file = File(cacheDir, "avatar_edited_${System.currentTimeMillis()}.jpg")
                    var copied = false
                    try {
                        val stream = try {
                            contentResolver.openInputStream(srcUri)
                        } catch (_: Throwable) {
                            val rawPath = srcUri.path ?: srcUri.toString().removePrefix("file://")
                            val f = File(rawPath)
                            if (f.exists()) FileInputStream(f) else null
                        }
                        if (stream != null) {
                            stream.use { input ->
                                FileOutputStream(file).use { out ->
                                    input.copyTo(out)
                                    out.flush()
                                }
                            }
                            if (file.length() > 0L) copied = true
                        }
                    } catch (_: Throwable) {}

                    if (!copied && bitmap != null && !bitmap.isRecycled) {
                        try {
                            FileOutputStream(file).use { out ->
                                bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
                                out.flush()
                            }
                            copied = true
                        } catch (_: Throwable) {}
                    }

                    val uriStr = if (copied) Uri.fromFile(file).toString() else srcUri.toString()
                    val resultIntent = Intent().apply {
                        putExtra("EDITED_IMAGE_URI", uriStr)
                        putExtra("EXTRA_IMAGE_URI", uriStr)
                        putExtra("EXTRA_CAPTION", captionText)
                        putStringArrayListExtra(EXTRA_RESULT_MEDIA_LIST, arrayListOf(uriStr))
                        putExtra(EXTRA_RESULT_MEDIA_IS_VIDEO, booleanArrayOf(false))
                        putStringArrayListExtra(EXTRA_SYNC_SELECTED_URIS, ArrayList(checkedUriOrder))
                        data = Uri.parse(uriStr)
                    }
                    runOnUiThread {
                        if (isDestroyed || isFinishing) return@runOnUiThread
                        setResult(RESULT_OK, resultIntent)
                        finish()
                    }
                } finally {
                    executor.shutdown()
                }
            }
        } else if (bitmap != null) {
            isSaving = true
            val executor = Executors.newSingleThreadExecutor()
            executor.execute {
                try {
                    val file = File(cacheDir, "avatar_edited_${System.currentTimeMillis()}.jpg")
                    try {
                        FileOutputStream(file).use { out ->
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                            out.flush()
                        }
                        val uriStr = Uri.fromFile(file).toString()
                        val resultIntent = Intent().apply {
                            putExtra("EDITED_IMAGE_URI", uriStr)
                            putExtra("EXTRA_IMAGE_URI", uriStr)
                            putExtra("EXTRA_CAPTION", captionText)
                            data = Uri.parse(uriStr)
                        }
                        runOnUiThread {
                            if (isDestroyed || isFinishing) return@runOnUiThread
                            setResult(RESULT_OK, resultIntent)
                            finish()
                        }
                    } catch (t: Throwable) {
                        t.printStackTrace()
                        isSaving = false
                        runOnUiThread {
                            if (!isDestroyed && !isFinishing) finishFallback()
                        }
                    }
                } finally {
                    executor.shutdown()
                }
            }
        } else {
            finishFallback()
        }
    }

    private fun finishFallback() {
        val fallbackUriStr = originalUri?.toString() ?: intent.getStringExtra("EXTRA_IMAGE_URI") ?: intent.dataString
        val captionText = binding?.etCaption?.text?.toString()?.trim() ?: ""
        if (!fallbackUriStr.isNullOrEmpty()) {
            val resultIntent = Intent().apply {
                putExtra("EDITED_IMAGE_URI", fallbackUriStr)
                putExtra("EXTRA_IMAGE_URI", fallbackUriStr)
                putExtra("EXTRA_CAPTION", captionText)
                data = Uri.parse(fallbackUriStr)
            }
            setResult(RESULT_OK, resultIntent)
        }
        finish()
    }

    private fun showColorPicker(b: ActivityPhotoEditorContentBinding) {
        var isInternalChange = false
        val dialogBinding = DialogColorPickerBinding.inflate(layoutInflater)
        dialogBinding.root.setViewTreeLifecycleOwner(this)
        dialogBinding.root.setViewTreeSavedStateRegistryOwner(this)

        val blurCard = dialogBinding.root.findViewById<BlurView>(R.id.blurDialogCard)
        if (blurCard != null) {
            val rootView = window.decorView.findViewById<ViewGroup>(android.R.id.content) ?: window.decorView as ViewGroup
            val overlayColor = getDefaultBlurOverlayColor(this)
            val windowBg = window.decorView.background
            blurCard.setupBlur(rootView, 16f, overlayColor, windowBg)
        }

        val dialog = AlertDialog.Builder(this, R.style.Theme_Prime_AlertDialog).setView(dialogBinding.root).create()
        dialog.window?.let { win ->
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            win.setDimAmount(0.35f)
        }
        dialog.setOnShowListener {
            if (blurCard != null) {
                blurCard.post {
                    if (dialog.isShowing) {
                        setBlurAutoUpdateSafe(blurCard, true)
                        blurCard.invalidate()
                    }
                }
                if (!PrimeTransitions.areAnimationsDisabled(this)) {
                    val density = resources.displayMetrics.density
                    blurCard.alpha = 0f
                    blurCard.scaleX = 0.94f
                    blurCard.scaleY = 0.94f
                    blurCard.translationY = 16f * density
                    blurCard.animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .translationY(0f)
                        .setDuration(200L)
                        .setInterpolator(androidx.interpolator.view.animation.FastOutSlowInInterpolator())
                        .start()
                }
            }
        }
        dialog.setOnDismissListener {
            setBlurAutoUpdateSafe(blurCard, false)
        }

        fun updateDialogColors(db: DialogColorPickerBinding, color: Int) {
            if (isInternalChange) return
            isInternalChange = true
            try {
                db.viewColorPreview.backgroundTintList = ColorStateList.valueOf(color)
                val hexStr = String.format("#%06X", (0xFFFFFF and color))
                if (db.etHex.text?.toString() != hexStr) db.etHex.setText(hexStr)
                val rStr = Color.red(color).toString()
                if (db.etR.text?.toString() != rStr) db.etR.setText(rStr)
                val gStr = Color.green(color).toString()
                if (db.etG.text?.toString() != gStr) db.etG.setText(gStr)
                val bStr = Color.blue(color).toString()
                if (db.etB.text?.toString() != bStr) db.etB.setText(bStr)
            } catch (_: Exception) {
            } finally {
                isInternalChange = false
            }
        }

        dialogBinding.viewColorPreview.backgroundTintList = ColorStateList.valueOf(currentBrushColor)
        dialogBinding.etHex.setText(String.format("#%06X", (0xFFFFFF and currentBrushColor)))
        dialogBinding.etR.setText(Color.red(currentBrushColor).toString())
        dialogBinding.etG.setText(Color.green(currentBrushColor).toString())
        dialogBinding.etB.setText(Color.blue(currentBrushColor).toString())

        var dialogSelectedColor = currentBrushColor
        dialogBinding.spectrumView.setOnColorChangedListener { color ->
            dialogSelectedColor = color
            updateDialogColors(dialogBinding, color)
        }

        dialogBinding.btnPipette.setOnClickListener {
            mode = PIPETTE
            updateBackCallbackState()
            b.drawingView.visibility = View.GONE
            dialog.dismiss()
            PrimeNotification.show(this, "Выберите цвет на фото")
        }

        val rgbWatcher = object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                if (isInternalChange) return
                try {
                    val r = dialogBinding.etR.text.toString().toInt().coerceIn(0, 255)
                    val g = dialogBinding.etG.text.toString().toInt().coerceIn(0, 255)
                    val bl = dialogBinding.etB.text.toString().toInt().coerceIn(0, 255)
                    val color = Color.rgb(r, g, bl)
                    isInternalChange = true
                    dialogBinding.etHex.setText(String.format("#%06X", (0xFFFFFF and color)))
                    dialogBinding.viewColorPreview.backgroundTintList = ColorStateList.valueOf(color)
                } catch (_: Exception) {
                } finally {
                    isInternalChange = false
                }
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        }

        val hexWatcher = object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                if (isInternalChange) return
                try {
                    val color = Color.parseColor(s.toString())
                    isInternalChange = true
                    dialogBinding.etR.setText(Color.red(color).toString())
                    dialogBinding.etG.setText(Color.green(color).toString())
                    dialogBinding.etB.setText(Color.blue(color).toString())
                    dialogBinding.viewColorPreview.backgroundTintList = ColorStateList.valueOf(color)
                } catch (_: Exception) {
                } finally {
                    isInternalChange = false
                }
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        }

        dialogBinding.etHex.addTextChangedListener(hexWatcher)
        dialogBinding.etR.addTextChangedListener(rgbWatcher)
        dialogBinding.etG.addTextChangedListener(rgbWatcher)
        dialogBinding.etB.addTextChangedListener(rgbWatcher)

        dialogBinding.btnApplyColor.setOnClickListener {
            try {
                var hex = dialogBinding.etHex.text.toString().trim()
                if (!hex.startsWith("#")) hex = "#$hex"
                currentBrushColor = Color.parseColor(hex)
            } catch (_: Exception) {
                currentBrushColor = dialogSelectedColor
            }
            b.drawingView.setBrushColor(currentBrushColor)
            b.brushPreview.backgroundTintList = ColorStateList.valueOf(currentBrushColor)
            updateBrushSwatchSelection(b)
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun isZoomedAboveBaseline(): Boolean {
        val cur = FloatArray(9)
        val base = FloatArray(9)
        mainMatrix.getValues(cur)
        baselineMatrix.getValues(base)
        val baseScale = base[Matrix.MSCALE_X].takeIf { it > 0.001f } ?: return false
        return cur[Matrix.MSCALE_X] > baseScale * 1.04f
    }

    private fun isShiftedFromBaseline(): Boolean {
        val cur = FloatArray(9)
        val base = FloatArray(9)
        mainMatrix.getValues(cur)
        baselineMatrix.getValues(base)
        val density = resources.displayMetrics.density
        val dist = hypot(
            (cur[Matrix.MTRANS_X] - base[Matrix.MTRANS_X]).toDouble(),
            (cur[Matrix.MTRANS_Y] - base[Matrix.MTRANS_Y]).toDouble()
        ).toFloat()
        return dist > 4f * density
    }

    private fun canFreePan(): Boolean {
        return isCropFrameActive || isZoomedAboveBaseline() || isShiftedFromBaseline()
    }

    private fun clampMatrixToBounds(b: ActivityPhotoEditorContentBinding, matrix: Matrix) {
        val srcSize = getCurrentSourceSize() ?: return
        val srcW = srcSize.first
        val srcH = srcSize.second

        val vals = FloatArray(9)
        matrix.getValues(vals)
        val curScale = vals[Matrix.MSCALE_X]
        if (!curScale.isFinite() || curScale <= 0.001f) return

        val baseVals = FloatArray(9)
        baselineMatrix.getValues(baseVals)
        val baseScale = baseVals[Matrix.MSCALE_X].takeIf { it > 0.001f } ?: curScale

        if (!isCropFrameActive && curScale <= baseScale * 1.01f) {
            matrix.set(baselineMatrix)
            return
        }

        val targetBounds = RectF()
        val cropBox = b.cropOverlayView.getCropRect()
        if (isCropFrameActive && cropBox.width() > 1f && cropBox.height() > 1f) {
            val offX = b.editorCanvasContainer.left.toFloat()
            val offY = b.editorCanvasContainer.top.toFloat()
            targetBounds.set(
                cropBox.left - offX,
                cropBox.top - offY,
                cropBox.right - offX,
                cropBox.bottom - offY
            )
            val rad = Math.toRadians(rotationAngle.toDouble())
            val absCos = abs(cos(rad)).toFloat()
            val absSin = abs(sin(rad)).toFloat()
            val effW = (srcW * absCos + srcH * absSin).coerceAtLeast(1f)
            val effH = (srcW * absSin + srcH * absCos).coerceAtLeast(1f)
            val minCoverScale = max(targetBounds.width() / effW, targetBounds.height() / effH).coerceIn(MIN_ZOOM, MAX_ZOOM)
            if (curScale < minCoverScale) {
                val factor = minCoverScale / curScale
                matrix.postScale(factor, factor, targetBounds.centerX(), targetBounds.centerY())
            }
        } else {
            getVisibleCanvasBounds(b, targetBounds)
        }

        val mappedCenter = floatArrayOf(srcW * 0.5f, srcH * 0.5f)
        matrix.mapPoints(mappedCenter)
        val pivotX = if (isCropFrameActive) targetBounds.centerX() else mappedCenter[0]
        val pivotY = if (isCropFrameActive) targetBounds.centerY() else mappedCenter[1]
        val dispMat = Matrix(matrix).apply {
            postRotate(rotationAngle, pivotX, pivotY)
            if (isMirrored) postScale(-1f, 1f, pivotX, pivotY)
            postSkew(perspectiveFactor, 0f, pivotX, pivotY)
        }
        val mapped = RectF(0f, 0f, srcW, srcH)
        dispMat.mapRect(mapped)

        var dx = 0f
        var dy = 0f
        if (mapped.width() >= targetBounds.width()) {
            if (mapped.left > targetBounds.left) dx = targetBounds.left - mapped.left
            else if (mapped.right < targetBounds.right) dx = targetBounds.right - mapped.right
        } else {
            dx = targetBounds.centerX() - mapped.centerX()
        }
        if (mapped.height() >= targetBounds.height()) {
            if (mapped.top > targetBounds.top) dy = targetBounds.top - mapped.top
            else if (mapped.bottom < targetBounds.bottom) dy = targetBounds.bottom - mapped.bottom
        } else {
            dy = targetBounds.centerY() - mapped.centerY()
        }
        if (abs(dx) > 0.25f || abs(dy) > 0.25f) {
            matrix.postTranslate(dx, dy)
        }
    }

    private fun handleTouch(b: ActivityPhotoEditorContentBinding, event: MotionEvent) {
        val density = resources.displayMetrics.density
        val touchSlop = ViewConfiguration.get(this).getScaledTouchSlop()

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                matrixAnimator?.cancel()
                savedMatrix.set(mainMatrix)
                startPoint.set(event.x, event.y)
                carouselDownX = event.rawX
                carouselDownY = event.rawY
                isSwipingCarousel = false
                carouselSwipeLastDx = 0f
                b.editorCanvasContainer.animate().cancel()
                mode = DRAG
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (mode == CAROUSEL_SWIPE) {
                    b.editorCanvasContainer.translationX = 0f
                    isSwipingCarousel = false
                }
                if (event.pointerCount >= 2) {
                    oldDist = spacing(event)
                    if (oldDist > 10f) {
                        savedMatrix.set(mainMatrix)
                        midPoint(midPoint, event)
                        mode = ZOOM
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                val prevMode = mode
                if (prevMode == CAROUSEL_SWIPE) {
                    val containerW = b.editorCanvasContainer.width.toFloat().takeIf { it > 0f }
                        ?: resources.displayMetrics.widthPixels.toFloat()
                    val threshold = minOf(containerW * 0.22f, 96f * density)
                    if (event.actionMasked == MotionEvent.ACTION_UP &&
                        carouselSwipeLastDx < -threshold &&
                        currentMediaIndex < mediaEntries.lastIndex
                    ) {
                        switchToMediaIndex(b, currentMediaIndex + 1, slideDir = 1, animateFromSwipe = true)
                    } else if (event.actionMasked == MotionEvent.ACTION_UP &&
                        carouselSwipeLastDx > threshold &&
                        currentMediaIndex > 0
                    ) {
                        switchToMediaIndex(b, currentMediaIndex - 1, slideDir = -1, animateFromSwipe = true)
                    } else {
                        b.editorCanvasContainer.animate()
                            .translationX(0f)
                            .setDuration(180L)
                            .setInterpolator(FastOutSlowInInterpolator())
                            .start()
                    }
                    isSwipingCarousel = false
                } else if (prevMode == DRAG || prevMode == ZOOM) {
                    if (!isCropFrameActive && !isZoomedAboveBaseline()) {
                        if (isShiftedFromBaseline() || prevMode == ZOOM) {
                            animateMainMatrixTo(b, baselineMatrix, 190L, isReturningToBaseline = true)
                        }
                    } else {
                        val clamped = Matrix(mainMatrix)
                        clampMatrixToBounds(b, clamped)
                        if (clamped != mainMatrix) {
                            animateMainMatrixTo(b, clamped, 190L)
                        }
                    }
                }
                mode = NONE
            }
            MotionEvent.ACTION_MOVE -> {
                if (mode == DRAG) {
                    val rawDx = event.rawX - carouselDownX
                    val rawDy = event.rawY - carouselDownY
                    if (mediaEntries.size > 1 &&
                        event.pointerCount == 1 &&
                        !isProfilePhoto &&
                        !isStickerMode &&
                        !isCropFrameActive &&
                        !b.drawingView.isDrawingEnabled &&
                        !isSaving &&
                        abs(rawDx) > touchSlop * 1.15f &&
                        abs(rawDx) > abs(rawDy) * 1.15f &&
                        isAtBaselinePanZoom()
                    ) {
                        mode = CAROUSEL_SWIPE
                        isSwipingCarousel = true
                        mainMatrix.set(savedMatrix)
                    } else if (canFreePan()) {
                        mainMatrix.set(savedMatrix)
                        mainMatrix.postTranslate(event.x - startPoint.x, event.y - startPoint.y)
                    } else {
                        return
                    }
                }

                if (mode == CAROUSEL_SWIPE) {
                    val rawDx = event.rawX - carouselDownX
                    val atEdge = (currentMediaIndex == 0 && rawDx > 0f) ||
                        (currentMediaIndex == mediaEntries.lastIndex && rawDx < 0f)
                    val dampedDx = if (atEdge) rawDx * 0.28f else rawDx
                    carouselSwipeLastDx = dampedDx
                    b.editorCanvasContainer.translationX = dampedDx
                    return
                } else if (mode == ZOOM && event.pointerCount >= 2) {
                    val newDist = spacing(event)
                    if (newDist > 10f && oldDist > 0f) {
                        val scaleFactor = newDist / oldDist
                        val values = FloatArray(9)
                        savedMatrix.getValues(values)
                        val currentScale = values[Matrix.MSCALE_X]
                        if (currentScale.isFinite() && currentScale > 0.001f && scaleFactor.isFinite() && scaleFactor > 0f) {
                            val baseVals = FloatArray(9)
                            baselineMatrix.getValues(baseVals)
                            val baseScale = baseVals[Matrix.MSCALE_X].takeIf { it > 0.001f } ?: MIN_ZOOM
                            val minAllowedScale = if (isCropFrameActive) MIN_ZOOM else max(MIN_ZOOM, baseScale * 0.65f)
                            var finalScaleFactor = scaleFactor
                            if (currentScale * scaleFactor < minAllowedScale) {
                                finalScaleFactor = minAllowedScale / currentScale
                            } else if (currentScale * scaleFactor > MAX_ZOOM) {
                                finalScaleFactor = MAX_ZOOM / currentScale
                            }

                            mainMatrix.set(savedMatrix)
                            mainMatrix.postScale(finalScaleFactor, finalScaleFactor, midPoint.x, midPoint.y)

                            val finalValues = FloatArray(9)
                            mainMatrix.getValues(finalValues)
                            val updatedScale = finalValues[Matrix.MSCALE_X]
                            if (updatedScale.isFinite()) {
                                isSyncingScaleSlider = true
                                try {
                                    b.sliderScale.value = updatedScale.coerceIn(MIN_ZOOM, MAX_ZOOM)
                                } finally {
                                    isSyncingScaleSlider = false
                                }
                                b.tvValScale.text = String.format(Locale.US, "%.2f×", b.sliderScale.value)
                            }
                        }
                    }
                }
                if (isCropFrameActive) {
                    b.cropOverlayView.pulseGridBriefly()
                }
                updatePreview(b)
            }
        }
    }

    private fun isAtBaselinePanZoom(): Boolean {
        val cur = FloatArray(9)
        val base = FloatArray(9)
        mainMatrix.getValues(cur)
        baselineMatrix.getValues(base)
        val baseScale = base[Matrix.MSCALE_X].takeIf { it > 0.001f } ?: return true
        val curScale = cur[Matrix.MSCALE_X]
        val scaleNear = abs(curScale - baseScale) <= baseScale * 0.08f
        val density = resources.displayMetrics.density
        val transDist = hypot(
            (cur[Matrix.MTRANS_X] - base[Matrix.MTRANS_X]).toDouble(),
            (cur[Matrix.MTRANS_Y] - base[Matrix.MTRANS_Y]).toDouble()
        ).toFloat()
        return scaleNear && transDist <= 28f * density && abs(rotationAngle) < 0.5f && !isMirrored && abs(perspectiveFactor) < 0.02f
    }

    private fun buildFinalDisplayMatrix(b: ActivityPhotoEditorContentBinding): Matrix {
        val displayMatrix = Matrix(mainMatrix)
        val pivot = getCanvasPivot(b)
        displayMatrix.postRotate(rotationAngle, pivot.x, pivot.y)
        if (isMirrored) displayMatrix.postScale(-1f, 1f, pivot.x, pivot.y)
        displayMatrix.postSkew(perspectiveFactor, 0f, pivot.x, pivot.y)
        return displayMatrix
    }

    private fun updatePreview(b: ActivityPhotoEditorContentBinding) {
        val displayMatrix = buildFinalDisplayMatrix(b)
        val cm = getCurrentColorMatrix()
        if (isVideoMode) {
            b.videoPreviewView.setDisplayMatrix(displayMatrix)
            b.videoPreviewView.setColorMatrix(cm)
            if (exoPlayer?.isPlaying != true) {
                val now = SystemClock.uptimeMillis()
                if (now - lastVideoBlurRefreshMs >= 90L) {
                    lastVideoBlurRefreshMs = now
                    refreshChromeBlurOnce(b)
                }
            }
        } else {
            b.ivEditorPreview.imageMatrix = displayMatrix
            b.ivEditorPreview.colorFilter = ColorMatrixColorFilter(cm)
        }
        updateTopActionVisibility(b)
    }

    private fun getCurrentColorMatrix(): ColorMatrix {
        val cm = ColorMatrix()
        cm.setSaturation(saturation)
        val tempMatrix = ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, temperature, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, -temperature, 0f, 0f, 0f, 1f, 0f))
        cm.postConcat(tempMatrix)
        val tintMatrix = ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, -tint, 0f, 1f, 0f, 0f, tint, 0f, 0f, 1f, 0f, -tint, 0f, 0f, 0f, 1f, 0f))
        cm.postConcat(tintMatrix)
        val baseFilters = ColorMatrix(floatArrayOf(contrast, 0f, 0f, 0f, brightness, 0f, contrast, 0f, 0f, brightness, 0f, 0f, contrast, 0f, brightness, 0f, 0f, 0f, 1f, 0f))
        cm.postConcat(baseFilters)
        return cm
    }

    @SuppressLint("InternalInsetResource", "Discouraged")
    private fun getStatusBarHeight(): Int {
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else (32 * resources.displayMetrics.density).toInt()
    }

    private fun getFileSizeFromUri(uri: Uri): Long {
        if ("file".equals(uri.scheme, ignoreCase = true)) {
            val p = uri.path
            if (p != null) return File(p).length()
        }
        try {
            contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val col = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    if (col != -1) return cursor.getLong(col)
                }
            }
        } catch (_: Exception) {}
        return 0L
    }

    private fun formatFileSize(size: Long): String {
        if (size <= 0) return "0 КБ"
        val kb = size / 1024.0
        if (kb < 1024) return String.format(Locale.getDefault(), "%.1f КБ", kb)
        val mb = kb / 1024.0
        return String.format(Locale.getDefault(), "%.1f МБ", mb)
    }

    private fun showExportOverlay(b: ActivityPhotoEditorContentBinding) {
        b.pbExportProgress.progress = 0
        b.tvExportPercent.text = "0%"
        b.tvExportStatus.text = "Подготовка…"
        b.layoutExportProgress.visibility = View.VISIBLE
        b.layoutExportProgress.alpha = 0f
        b.layoutExportProgress.animate()
            .alpha(1f)
            .setDuration(180L)
            .setInterpolator(FastOutSlowInInterpolator())
            .start()
    }

    private fun hideExportOverlay(b: ActivityPhotoEditorContentBinding) {
        b.layoutExportProgress.animate()
            .alpha(0f)
            .setDuration(160L)
            .withEndAction {
                b.layoutExportProgress.visibility = View.GONE
            }
            .start()
    }

    private fun saveAndFinish(b: ActivityPhotoEditorContentBinding) {
        if (isSaving) return
        saveCurrentEditState(b)

        val targetUris = if (!isProfilePhoto && !isStickerMode && checkedUriOrder.isNotEmpty()) {
            checkedUriOrder.toList()
        } else {
            listOfNotNull(originalUri?.toString())
        }
        if (targetUris.isEmpty()) {
            finishFallback()
            return
        }

        if (targetUris.size > 1 || targetUris[0] != originalUri?.toString()) {
            exportCheckedMediaListAndFinish(b, targetUris)
            return
        }

        val gifUri = originalUri
        if (isGifMode && gifUri != null) {
            isSaving = true
            saveGifAndFinish(gifUri)
            return
        }

        if (isVideoMode) {
            val srcUri = originalUri ?: run {
                finishFallback()
                return
            }
            val captionText = b.etCaption.text?.toString()?.trim() ?: ""
            val viewWidth = b.videoPreviewView.width.coerceAtLeast(1)
            val viewHeight = b.videoPreviewView.height.coerceAtLeast(1)
            val drawingBitmap = b.drawingView.getResultBitmap()
            val colorMatrix = getCurrentColorMatrix()
            val hasColorChanges = brightness != 0f || contrast != 1f || saturation != 1f ||
                temperature != 0f || tint != 0f
            val cropActive = isCropFrameActive && b.cropOverlayView.visibility == View.VISIBLE
            val hasGeom = rotationAngle != 0f || perspectiveFactor != 0f || isMirrored ||
                (mainMatrix != baselineMatrix) || cropActive
            val trimModified = videoDurationMs > 0L &&
                (trimStartMs > 60L || trimEndMs < videoDurationMs - 60L)
            val hasVideoEdits = hasColorChanges || hasGeom || trimModified ||
                abs(videoSpeed - 1.0f) >= 0.01f || isVideoMuted || drawingBitmap != null

            // Автоопределение: если видео не менялось и выбрано HD, отдаём оригинал без перекодирования
            if (!hasVideoEdits && isHdQuality) {
                setOriginalAndFinish()
                return
            }

            isSaving = true
            exoPlayer?.pause()
            exportCancelFlag.set(false)
            showExportOverlay(b)
            val finalMat = buildFinalDisplayMatrix(b)

            var outputRegion: RectF? = null
            if (cropActive) {
                val cropRect = Rect()
                val viewRect = Rect()
                b.cropOverlayView.getCropScreenRect(cropRect)
                b.videoPreviewView.getGlobalVisibleRect(viewRect)
                if (cropRect.width() > 0 && cropRect.height() > 0 && viewRect.width() > 0 && viewRect.height() > 0) {
                    val l = (cropRect.left - viewRect.left).toFloat().coerceIn(0f, viewWidth.toFloat() - 1f)
                    val t = (cropRect.top - viewRect.top).toFloat().coerceIn(0f, viewHeight.toFloat() - 1f)
                    val r = (cropRect.right - viewRect.left).toFloat().coerceIn(l + 1f, viewWidth.toFloat())
                    val bt = (cropRect.bottom - viewRect.top).toFloat().coerceIn(t + 1f, viewHeight.toFloat())
                    outputRegion = RectF(l, t, r, bt)
                }
            } else if (hasGeom && videoDisplayWidth > 0 && videoDisplayHeight > 0) {
                val mapped = RectF(0f, 0f, videoDisplayWidth.toFloat(), videoDisplayHeight.toFloat())
                finalMat.mapRect(mapped)
                if (mapped.intersect(0f, 0f, viewWidth.toFloat(), viewHeight.toFloat()) &&
                    mapped.width() >= 16f && mapped.height() >= 16f
                ) {
                    outputRegion = mapped
                }
            }

            val outFile = File(cacheDir, "video_edited_${System.currentTimeMillis()}.mp4")
            val request = VideoEditorExporter.ExportRequest(
                sourceUri = srcUri,
                outputFile = outFile,
                trimStartMs = trimStartMs,
                trimEndMs = trimEndMs,
                totalDurationMs = videoDurationMs,
                speed = videoSpeed,
                isMuted = isVideoMuted,
                isHdQuality = isHdQuality,
                colorMatrix = colorMatrix,
                hasColorChanges = hasColorChanges,
                hasGeometryChange = hasGeom,
                displayMatrix = finalMat,
                sourceDisplayWidth = videoDisplayWidth,
                sourceDisplayHeight = videoDisplayHeight,
                viewWidth = viewWidth,
                viewHeight = viewHeight,
                outputRegionInView = outputRegion,
                drawingBitmap = drawingBitmap,
                cancelFlag = exportCancelFlag,
                onProgress = { pct, statusText ->
                    runOnUiThread {
                        if (!isDestroyed && !isFinishing) {
                            b.pbExportProgress.setProgressCompat(pct.coerceIn(0, 100), true)
                            b.tvExportPercent.text = "${pct.coerceIn(0, 100)}%"
                            b.tvExportStatus.text = statusText
                        }
                    }
                }
            )

            val exportExec = Executors.newSingleThreadExecutor()
            exportExec.execute {
                val ok = try {
                    VideoEditorExporter.export(this, request)
                } catch (_: Throwable) {
                    false
                }
                drawingBitmap?.let { db ->
                    if (!db.isRecycled) try { db.recycle() } catch (_: Throwable) {}
                }
                runOnUiThread {
                    exportExec.shutdown()
                    if (isDestroyed || isFinishing) return@runOnUiThread
                    if (exportCancelFlag.get()) {
                        try { if (outFile.exists()) outFile.delete() } catch (_: Throwable) {}
                        hideExportOverlay(b)
                        isSaving = false
                        PrimeNotification.show(this, "Экспорт отменён")
                        return@runOnUiThread
                    }
                    if (ok && outFile.exists() && outFile.length() > 0L) {
                        val uriStr = Uri.fromFile(outFile).toString()
                        val resultIntent = Intent().apply {
                            putExtra("EDITED_IMAGE_URI", uriStr)
                            putExtra("EXTRA_IMAGE_URI", uriStr)
                            putExtra("EDITED_MEDIA_URI", uriStr)
                            putExtra("IS_VIDEO_RESULT", true)
                            putExtra("EXTRA_CAPTION", captionText)
                            putStringArrayListExtra(EXTRA_RESULT_MEDIA_LIST, arrayListOf(uriStr))
                            putExtra(EXTRA_RESULT_MEDIA_IS_VIDEO, booleanArrayOf(true))
                            putStringArrayListExtra(EXTRA_SYNC_SELECTED_URIS, ArrayList(checkedUriOrder))
                            data = Uri.parse(uriStr)
                        }
                        setResult(RESULT_OK, resultIntent)
                        finish()
                    } else {
                        try { if (outFile.exists()) outFile.delete() } catch (_: Throwable) {}
                        hideExportOverlay(b)
                        isSaving = false
                        PrimeNotification.show(this, "Не удалось обработать видео")
                    }
                }
            }
            return
        }

        val bitmap = originalBitmap
        if (bitmap == null) {
            setOriginalAndFinish()
            return
        }
        val viewWidth = b.ivEditorPreview.width
        val viewHeight = b.ivEditorPreview.height
        if (viewWidth <= 0 || viewHeight <= 0) {
            setOriginalAndFinish()
            return
        }

        val drawingBitmap = b.drawingView.getResultBitmap()
        val rect = Rect()
        val cropActive = isCropFrameActive && b.cropOverlayView.visibility == View.VISIBLE
        if (cropActive) {
            b.cropOverlayView.getCropScreenRect(rect)
        }
        val viewRect = Rect()
        b.ivEditorPreview.getGlobalVisibleRect(viewRect)
        val currentMatrix = getCurrentColorMatrix()
        val hasColorChanges = brightness != 0f || contrast != 1f || saturation != 1f ||
            temperature != 0f || tint != 0f
        val hasGeometryChange = rotationAngle != 0f || perspectiveFactor != 0f || isMirrored ||
            (mainMatrix != baselineMatrix) || drawingBitmap != null

        // Автоопределение: если фото не редактировалось и выбрано HD, отправляем исходник без потери качества
        if (!hasColorChanges && !hasGeometryChange && !cropActive && isHdQuality &&
            !isProfilePhoto && !isStickerMode && originalUri != null
        ) {
            drawingBitmap?.let { if (!it.isRecycled) try { it.recycle() } catch (_: Throwable) {} }
            setOriginalAndFinish()
            return
        }

        isSaving = true
        val captionText = b.etCaption.text?.toString()?.trim() ?: ""
        val matrixCopy = Matrix(mainMatrix)
        val rotAngle = rotationAngle
        val mirrored = isMirrored
        val perspFactor = perspectiveFactor
        val hdQuality = isHdQuality
        val pivot = getCanvasPivot(b)

        val executor = Executors.newSingleThreadExecutor()
        executor.execute {
            try {
                var outputBitmap: Bitmap
                var resultBitmapToRecycle: Bitmap? = null

                if (!cropActive && !hasGeometryChange) {
                    val maxDim = if (hdQuality) maxOf(bitmap.width, bitmap.height) else 1280
                    val scale = (maxDim.toFloat() / maxOf(bitmap.width, bitmap.height)).coerceAtMost(1f)
                    val outW = (bitmap.width * scale).toInt().coerceAtLeast(1)
                    val outH = (bitmap.height * scale).toInt().coerceAtLeast(1)
                    outputBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(outputBitmap)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    paint.colorFilter = ColorMatrixColorFilter(currentMatrix)
                    val fullMatrix = Matrix().apply { setScale(scale, scale) }
                    canvas.drawBitmap(bitmap, fullMatrix, paint)
                } else {
                    val resultBitmap = Bitmap.createBitmap(viewWidth, viewHeight, Bitmap.Config.ARGB_8888)
                    resultBitmapToRecycle = resultBitmap
                    val canvas = Canvas(resultBitmap)
                    val finalMatrix = Matrix(matrixCopy)
                    finalMatrix.postRotate(rotAngle, pivot.x, pivot.y)
                    if (mirrored) finalMatrix.postScale(-1f, 1f, pivot.x, pivot.y)
                    finalMatrix.postSkew(perspFactor, 0f, pivot.x, pivot.y)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    paint.colorFilter = ColorMatrixColorFilter(currentMatrix)
                    canvas.drawBitmap(bitmap, finalMatrix, paint)

                    drawingBitmap?.let { db ->
                        canvas.drawBitmap(db, 0f, 0f, null)
                        try { if (!db.isRecycled) db.recycle() } catch (_: Throwable) {}
                    }

                    outputBitmap = resultBitmap
                    if (cropActive && rect.width() > 0 && rect.height() > 0 && viewRect.width() > 0 && viewRect.height() > 0) {
                        val cropLeft = (rect.left - viewRect.left).coerceIn(0, resultBitmap.width - 1)
                        val cropTop = (rect.top - viewRect.top).coerceIn(0, resultBitmap.height - 1)
                        val cropRight = (rect.right - viewRect.left).coerceIn(cropLeft + 1, resultBitmap.width)
                        val cropBottom = (rect.bottom - viewRect.top).coerceIn(cropTop + 1, resultBitmap.height)
                        val width = cropRight - cropLeft
                        val height = cropBottom - cropTop

                        if (width > 0 && height > 0 && (width < resultBitmap.width || height < resultBitmap.height)) {
                            outputBitmap = Bitmap.createBitmap(resultBitmap, cropLeft, cropTop, width, height)
                        }
                    } else if (!cropActive) {
                        val mappedBounds = android.graphics.RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())
                        finalMatrix.mapRect(mappedBounds)
                        if (mappedBounds.intersect(0f, 0f, resultBitmap.width.toFloat(), resultBitmap.height.toFloat())) {
                            val cropLeft = kotlin.math.floor(mappedBounds.left.toDouble()).toInt().coerceIn(0, resultBitmap.width - 1)
                            val cropTop = kotlin.math.floor(mappedBounds.top.toDouble()).toInt().coerceIn(0, resultBitmap.height - 1)
                            val cropRight = kotlin.math.ceil(mappedBounds.right.toDouble()).toInt().coerceIn(cropLeft + 1, resultBitmap.width)
                            val cropBottom = kotlin.math.ceil(mappedBounds.bottom.toDouble()).toInt().coerceIn(cropTop + 1, resultBitmap.height)
                            val width = cropRight - cropLeft
                            val height = cropBottom - cropTop

                            if (width >= 16 && height >= 16 && (width < resultBitmap.width || height < resultBitmap.height)) {
                                outputBitmap = Bitmap.createBitmap(resultBitmap, cropLeft, cropTop, width, height)
                            }
                        }
                    }
                }

                val finalBitmap = if (isStickerMode && (outputBitmap.width > 512 || outputBitmap.height > 512)) {
                    val maxDim = 512f
                    val scale = (maxDim / maxOf(outputBitmap.width, outputBitmap.height)).coerceAtMost(1f)
                    val targetW = (outputBitmap.width * scale).toInt().coerceAtLeast(1)
                    val targetH = (outputBitmap.height * scale).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(outputBitmap, targetW, targetH, true)
                } else {
                    outputBitmap
                }

                val file = if (isStickerMode) {
                    File(cacheDir, "sticker_edited_${System.currentTimeMillis()}.png")
                } else {
                    File(cacheDir, "avatar_edited_${System.currentTimeMillis()}.jpg")
                }

                val jpegQuality = if (hdQuality) 94 else 82
                FileOutputStream(file).use { out ->
                    if (isStickerMode) {
                        finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } else {
                        finalBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
                    }
                    out.flush()
                }

                if (finalBitmap != outputBitmap && !finalBitmap.isRecycled) {
                    try { finalBitmap.recycle() } catch (_: Throwable) {}
                }
                if (outputBitmap != resultBitmapToRecycle && !outputBitmap.isRecycled) {
                    try { outputBitmap.recycle() } catch (_: Throwable) {}
                }
                if (resultBitmapToRecycle != null && !resultBitmapToRecycle.isRecycled) {
                    try { resultBitmapToRecycle.recycle() } catch (_: Throwable) {}
                }

                val uriStr = Uri.fromFile(file).toString()
                val resultIntent = Intent().apply {
                    putExtra("EDITED_IMAGE_URI", uriStr)
                    putExtra("EXTRA_IMAGE_URI", uriStr)
                    putExtra("EXTRA_CAPTION", captionText)
                    putStringArrayListExtra(EXTRA_RESULT_MEDIA_LIST, arrayListOf(uriStr))
                    putExtra(EXTRA_RESULT_MEDIA_IS_VIDEO, booleanArrayOf(false))
                    putStringArrayListExtra(EXTRA_SYNC_SELECTED_URIS, ArrayList(checkedUriOrder))
                    data = Uri.parse(uriStr)
                }
                runOnUiThread {
                    if (isDestroyed || isFinishing) return@runOnUiThread
                    setResult(RESULT_OK, resultIntent)
                    finish()
                }
            } catch (t: Throwable) {
                t.printStackTrace()
                isSaving = false
                runOnUiThread {
                    if (!isDestroyed && !isFinishing) setOriginalAndFinish()
                }
            } finally {
                executor.shutdown()
            }
        }
    }

    private fun spacing(event: MotionEvent): Float {
        if (event.pointerCount < 2) return 0f
        val x = event.getX(0) - event.getX(1)
        val y = event.getY(0) - event.getY(1)
        return sqrt((x * x + y * y).toDouble()).toFloat()
    }

    private fun midPoint(point: PointF, event: MotionEvent) {
        if (event.pointerCount < 2) return
        val x = event.getX(0) + event.getX(1)
        val y = event.getY(0) + event.getY(1)
        point.set(x / 2f, y / 2f)
    }

    private fun updateBrushPreview(b: ActivityPhotoEditorContentBinding, size: Float) {
        val density = resources.displayMetrics.density
        val pixelSize = (size * density).toInt().coerceAtLeast(4)
        val params = b.brushPreview.layoutParams
        params.width = pixelSize
        params.height = pixelSize
        b.brushPreview.layoutParams = params
        b.brushPreview.alpha = brushHardness
        b.brushPreview.backgroundTintList = ColorStateList.valueOf(currentBrushColor)
    }

    private fun getExifRotation(uri: Uri): Int {
        try {
            val inputStream = contentResolver.openInputStream(uri) ?: return 0
            val exif = android.media.ExifInterface(inputStream)
            val orientation = exif.getAttributeInt(
                android.media.ExifInterface.TAG_ORIENTATION,
                android.media.ExifInterface.ORIENTATION_NORMAL
            )
            inputStream.close()
            return when (orientation) {
                android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90
                android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180
                android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (_: Throwable) {
            return 0
        }
    }

    private fun loadOptimizedBitmap(uri: Uri): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            var decodedHeader = false

            try {
                contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                    if (options.outWidth > 0 && options.outHeight > 0) decodedHeader = true
                }
            } catch (_: Throwable) {}

            if (!decodedHeader) {
                val rawPath = uri.path ?: uri.toString().removePrefix("file://")
                if (File(rawPath).exists()) {
                    BitmapFactory.decodeFile(rawPath, options)
                    if (options.outWidth > 0 && options.outHeight > 0) decodedHeader = true
                }
            }

            if (!decodedHeader || options.outWidth <= 0 || options.outHeight <= 0) return null

            val targetMaxW = maxOf(resources.displayMetrics.widthPixels, 2048)
            val targetMaxH = maxOf(resources.displayMetrics.heightPixels, 2048)
            var inSampleSize = 1

            if (options.outHeight > targetMaxH || options.outWidth > targetMaxW) {
                val halfHeight = options.outHeight / 2
                val halfWidth = options.outWidth / 2
                while (halfHeight / inSampleSize > targetMaxH || halfWidth / inSampleSize > targetMaxW) {
                    inSampleSize *= 2
                }
            }

            val finalOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inMutable = true
            }

            var decodedBitmap: Bitmap? = try {
                contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, finalOptions)
                }
            } catch (_: Throwable) { null }

            if (decodedBitmap == null) {
                val rawPath = uri.path ?: uri.toString().removePrefix("file://")
                if (File(rawPath).exists()) {
                    decodedBitmap = BitmapFactory.decodeFile(rawPath, finalOptions)
                }
            }

            if (decodedBitmap == null) return null

            val rotation = getExifRotation(uri)
            return if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                val rotated = Bitmap.createBitmap(decodedBitmap, 0, 0, decodedBitmap.width, decodedBitmap.height, matrix, true)
                if (rotated != decodedBitmap && !decodedBitmap.isRecycled) {
                    try { decodedBitmap.recycle() } catch (_: Throwable) {}
                }
                rotated
            } else {
                decodedBitmap
            }
        } catch (t: Throwable) {
            t.printStackTrace()
            null
        }
    }

    private fun buildColorMatrixFor(
        bVal: Float,
        cVal: Float,
        sVal: Float,
        tempVal: Float,
        tintVal: Float
    ): ColorMatrix {
        val cm = ColorMatrix()
        cm.setSaturation(sVal)
        val tempMatrix = ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, tempVal, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, -tempVal, 0f, 0f, 0f, 1f, 0f))
        cm.postConcat(tempMatrix)
        val tintMatrix = ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, -tintVal, 0f, 1f, 0f, 0f, tintVal, 0f, 0f, 1f, 0f, -tintVal, 0f, 0f, 0f, 1f, 0f))
        cm.postConcat(tintMatrix)
        val baseFilters = ColorMatrix(floatArrayOf(cVal, 0f, 0f, 0f, bVal, 0f, cVal, 0f, 0f, bVal, 0f, 0f, cVal, 0f, bVal, 0f, 0f, 0f, 1f, 0f))
        cm.postConcat(baseFilters)
        return cm
    }

    private fun renderDrawingSnapshotBitmap(snapshot: DrawingView.Snapshot?, w: Int, h: Int): Bitmap? {
        if (snapshot == null || snapshot.paths.isEmpty() || w <= 0 || h <= 0) return null
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        for (i in snapshot.paths.indices) {
            canvas.drawPath(snapshot.paths[i], snapshot.paints[i])
        }
        return bmp
    }

    private fun exportPhotoWithState(
        uri: Uri,
        state: MediaEditState?,
        hdQuality: Boolean,
        canvasWidth: Int,
        canvasHeight: Int,
        pivot: PointF,
        cropRegionInView: RectF? = null
    ): String {
        val bmp = loadOptimizedBitmap(uri) ?: return uri.toString()
        val viewWidth = canvasWidth.coerceAtLeast(bmp.width)
        val viewHeight = canvasHeight.coerceAtLeast(bmp.height)
        val cm = if (state != null) {
            buildColorMatrixFor(state.brightness, state.contrast, state.saturation, state.temperature, state.tint)
        } else {
            ColorMatrix()
        }
        val drawingBitmap = renderDrawingSnapshotBitmap(state?.drawingSnapshot, viewWidth, viewHeight)
        val matrixCopy = Matrix()
        val baselineCopy = Matrix()
        if (state?.mainMatrixValues != null && state.mainMatrixValues.size == 9) {
            matrixCopy.setValues(state.mainMatrixValues.toFloatArray())
            if (state.baselineMatrixValues != null && state.baselineMatrixValues.size == 9) {
                baselineCopy.setValues(state.baselineMatrixValues.toFloatArray())
            } else {
                baselineCopy.set(matrixCopy)
            }
        }
        val rot = state?.rotationAngle ?: 0f
        val mir = state?.isMirrored ?: false
        val persp = state?.perspectiveFactor ?: 0f
        val hasGeom = state != null && (
            rot != 0f || mir || persp != 0f || state.isCropFrameActive || cropRegionInView != null ||
                (state.mainMatrixValues != null && state.mainMatrixValues != state.baselineMatrixValues) ||
                drawingBitmap != null
            )

        var outputBitmap: Bitmap
        var resultBitmapToRecycle: Bitmap? = null
        try {
            if (!hasGeom) {
                val maxDim = if (hdQuality) maxOf(bmp.width, bmp.height) else 1280
                val scale = (maxDim.toFloat() / maxOf(bmp.width, bmp.height)).coerceAtMost(1f)
                val outW = (bmp.width * scale).toInt().coerceAtLeast(1)
                val outH = (bmp.height * scale).toInt().coerceAtLeast(1)
                outputBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(outputBitmap)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(bmp, Matrix().apply { setScale(scale, scale) }, paint)
            } else {
                val resultBitmap = Bitmap.createBitmap(viewWidth, viewHeight, Bitmap.Config.ARGB_8888)
                resultBitmapToRecycle = resultBitmap
                val canvas = Canvas(resultBitmap)
                val resolvedPivot = if (cropRegionInView != null && cropRegionInView.width() >= 16f && cropRegionInView.height() >= 16f) {
                    PointF(cropRegionInView.centerX(), cropRegionInView.centerY())
                } else {
                    val center = floatArrayOf(bmp.width * 0.5f, bmp.height * 0.5f)
                    matrixCopy.mapPoints(center)
                    if (center[0].isFinite() && center[1].isFinite()) PointF(center[0], center[1]) else pivot
                }
                val finalMatrix = Matrix(matrixCopy).apply {
                    postRotate(rot, resolvedPivot.x, resolvedPivot.y)
                    if (mir) postScale(-1f, 1f, resolvedPivot.x, resolvedPivot.y)
                    postSkew(persp, 0f, resolvedPivot.x, resolvedPivot.y)
                }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(bmp, finalMatrix, paint)
                drawingBitmap?.let { db ->
                    canvas.drawBitmap(db, 0f, 0f, null)
                }

                outputBitmap = resultBitmap
                if (cropRegionInView != null && cropRegionInView.width() >= 16f && cropRegionInView.height() >= 16f) {
                    val cropLeft = cropRegionInView.left.roundToInt().coerceIn(0, resultBitmap.width - 1)
                    val cropTop = cropRegionInView.top.roundToInt().coerceIn(0, resultBitmap.height - 1)
                    val cropRight = cropRegionInView.right.roundToInt().coerceIn(cropLeft + 1, resultBitmap.width)
                    val cropBottom = cropRegionInView.bottom.roundToInt().coerceIn(cropTop + 1, resultBitmap.height)
                    val cw = cropRight - cropLeft
                    val ch = cropBottom - cropTop
                    if (cw > 0 && ch > 0 && (cw < resultBitmap.width || ch < resultBitmap.height)) {
                        outputBitmap = Bitmap.createBitmap(resultBitmap, cropLeft, cropTop, cw, ch)
                    }
                } else {
                    val mappedBounds = RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat())
                    finalMatrix.mapRect(mappedBounds)
                    if (mappedBounds.intersect(0f, 0f, resultBitmap.width.toFloat(), resultBitmap.height.toFloat())) {
                        val cropLeft = kotlin.math.floor(mappedBounds.left.toDouble()).toInt().coerceIn(0, resultBitmap.width - 1)
                        val cropTop = kotlin.math.floor(mappedBounds.top.toDouble()).toInt().coerceIn(0, resultBitmap.height - 1)
                        val cropRight = kotlin.math.ceil(mappedBounds.right.toDouble()).toInt().coerceIn(cropLeft + 1, resultBitmap.width)
                        val cropBottom = kotlin.math.ceil(mappedBounds.bottom.toDouble()).toInt().coerceIn(cropTop + 1, resultBitmap.height)
                        val cw = cropRight - cropLeft
                        val ch = cropBottom - cropTop
                        if (cw >= 16 && ch >= 16 && (cw < resultBitmap.width || ch < resultBitmap.height)) {
                            outputBitmap = Bitmap.createBitmap(resultBitmap, cropLeft, cropTop, cw, ch)
                        }
                    }
                }
            }

            val file = File(cacheDir, "photo_edited_${System.currentTimeMillis()}_${uri.hashCode()}.jpg")
            FileOutputStream(file).use { out ->
                outputBitmap.compress(Bitmap.CompressFormat.JPEG, if (hdQuality) 94 else 82, out)
                out.flush()
            }
            if (outputBitmap != resultBitmapToRecycle && !outputBitmap.isRecycled) {
                try { outputBitmap.recycle() } catch (_: Throwable) {}
            }
            return Uri.fromFile(file).toString()
        } catch (_: Throwable) {
            return uri.toString()
        } finally {
            drawingBitmap?.let { if (!it.isRecycled) try { it.recycle() } catch (_: Throwable) {} }
            if (resultBitmapToRecycle != null && !resultBitmapToRecycle.isRecycled) {
                try { resultBitmapToRecycle.recycle() } catch (_: Throwable) {}
            }
            if (!bmp.isRecycled) try { bmp.recycle() } catch (_: Throwable) {}
        }
    }

    private fun exportCheckedMediaListAndFinish(b: ActivityPhotoEditorContentBinding, targetUris: List<String>) {
        isSaving = true
        exoPlayer?.pause()
        exportCancelFlag.set(false)
        showExportOverlay(b)

        val captionText = b.etCaption.text?.toString()?.trim() ?: ""
        val hdQuality = isHdQuality
        val photoCanvasWidth = b.ivEditorPreview.width.coerceAtLeast(1)
        val photoCanvasHeight = b.ivEditorPreview.height.coerceAtLeast(1)
        val viewWidth = maxOf(b.ivEditorPreview.width, b.videoPreviewView.width).coerceAtLeast(1)
        val viewHeight = maxOf(b.ivEditorPreview.height, b.videoPreviewView.height).coerceAtLeast(1)
        val pivot = getCanvasPivot(b)
        val photoViewRect = Rect().also { b.ivEditorPreview.getGlobalVisibleRect(it) }
        val videoViewRect = Rect().also { b.videoPreviewView.getGlobalVisibleRect(it) }
        val resolvedCropRegions = HashMap<String, RectF>()
        for (uriStr in targetUris) {
            val state = editStatesByUri[uriStr]
            val norm = state?.cropNormalizedRect
            if (state != null && state.isCropFrameActive && norm != null) {
                val cropRect = Rect()
                b.cropOverlayView.resolveScreenRectFromNormalized(norm, cropRect)
                val isVid = mediaEntries.firstOrNull { it.uri.toString() == uriStr }?.isVideo ?: false
                val vr = if (isVid && videoViewRect.width() > 0) videoViewRect else photoViewRect
                if (cropRect.width() > 0 && cropRect.height() > 0 && vr.width() > 0 && vr.height() > 0) {
                    val maxW = (if (isVid) viewWidth else photoCanvasWidth).toFloat()
                    val maxH = (if (isVid) viewHeight else photoCanvasHeight).toFloat()
                    val l = (cropRect.left - vr.left).toFloat().coerceIn(0f, maxW - 1f)
                    val t = (cropRect.top - vr.top).toFloat().coerceIn(0f, maxH - 1f)
                    val r = (cropRect.right - vr.left).toFloat().coerceIn(l + 1f, maxW)
                    val bt = (cropRect.bottom - vr.top).toFloat().coerceIn(t + 1f, maxH)
                    resolvedCropRegions[uriStr] = RectF(l, t, r, bt)
                }
            }
        }

        val exportExec = Executors.newSingleThreadExecutor()
        exportExec.execute {
            val resultUris = ArrayList<String>(targetUris.size)
            val resultIsVideo = ArrayList<Boolean>(targetUris.size)
            val total = targetUris.size.coerceAtLeast(1)

            for ((idx, uriStr) in targetUris.withIndex()) {
                if (exportCancelFlag.get()) break
                val uri = Uri.parse(uriStr)
                val mime = try { contentResolver.getType(uri) } catch (_: Exception) { null }
                val isVid = mediaEntries.firstOrNull { it.uri.toString() == uriStr }?.isVideo
                    ?: isVideoUri(uri, mime, false)
                val state = editStatesByUri[uriStr]

                runOnUiThread {
                    if (!isDestroyed && !isFinishing) {
                        val basePct = (idx * 100) / total
                        b.pbExportProgress.setProgressCompat(basePct, true)
                        b.tvExportPercent.text = "$basePct%"
                        b.tvExportStatus.text = "Подготовка ${idx + 1} из $total…"
                    }
                }

                if (!isVid) {
                    val outUri = if ((state != null && state.hasAnyEdits(false)) || !hdQuality) {
                        exportPhotoWithState(
                            uri = uri,
                            state = state,
                            hdQuality = hdQuality,
                            canvasWidth = photoCanvasWidth,
                            canvasHeight = photoCanvasHeight,
                            pivot = pivot,
                            cropRegionInView = resolvedCropRegions[uriStr]
                        )
                    } else {
                        uriStr
                    }
                    resultUris.add(outUri)
                    resultIsVideo.add(false)
                } else {
                    val hasVideoEdits = state != null && state.hasAnyEdits(true)
                    if (!hasVideoEdits && hdQuality) {
                        resultUris.add(uriStr)
                        resultIsVideo.add(true)
                    } else {
                        val outFile = File(cacheDir, "video_edited_${System.currentTimeMillis()}_$idx.mp4")
                        val cm = if (state != null) {
                            buildColorMatrixFor(state.brightness, state.contrast, state.saturation, state.temperature, state.tint)
                        } else {
                            ColorMatrix()
                        }
                        val hasColor = state != null && (state.brightness != 0f || state.contrast != 1f ||
                            state.saturation != 1f || state.temperature != 0f || state.tint != 0f)
                        val mat = Matrix()
                        if (state?.mainMatrixValues != null && state.mainMatrixValues.size == 9) {
                            mat.setValues(state.mainMatrixValues.toFloatArray())
                        }
                        val cropReg = resolvedCropRegions[uriStr]
                        val resolvedPivot = when {
                            cropReg != null && cropReg.width() >= 16f && cropReg.height() >= 16f ->
                                PointF(cropReg.centerX(), cropReg.centerY())
                            state != null && state.sourceWidth > 0 && state.sourceHeight > 0 &&
                                state.mainMatrixValues != null && state.mainMatrixValues.size == 9 -> {
                                val center = floatArrayOf(state.sourceWidth * 0.5f, state.sourceHeight * 0.5f)
                                mat.mapPoints(center)
                                if (center[0].isFinite() && center[1].isFinite()) PointF(center[0], center[1]) else pivot
                            }
                            else -> pivot
                        }
                        val finalMat = Matrix(mat).apply {
                            if (state != null) {
                                postRotate(state.rotationAngle, resolvedPivot.x, resolvedPivot.y)
                                if (state.isMirrored) postScale(-1f, 1f, resolvedPivot.x, resolvedPivot.y)
                                postSkew(state.perspectiveFactor, 0f, resolvedPivot.x, resolvedPivot.y)
                            }
                        }
                        val hasGeom = state != null && (state.rotationAngle != 0f || state.perspectiveFactor != 0f ||
                            state.isMirrored || state.isCropFrameActive || cropReg != null ||
                            (state.mainMatrixValues != null && state.mainMatrixValues != state.baselineMatrixValues))
                        val drawBmp = renderDrawingSnapshotBitmap(state?.drawingSnapshot, viewWidth, viewHeight)
                        val req = VideoEditorExporter.ExportRequest(
                            sourceUri = uri,
                            outputFile = outFile,
                            trimStartMs = state?.trimStartMs ?: 0L,
                            trimEndMs = state?.trimEndMs ?: 0L,
                            totalDurationMs = state?.videoDurationMs ?: 0L,
                            speed = state?.videoSpeed ?: 1.0f,
                            isMuted = state?.isVideoMuted ?: false,
                            isHdQuality = hdQuality,
                            colorMatrix = cm,
                            hasColorChanges = hasColor,
                            hasGeometryChange = hasGeom,
                            displayMatrix = finalMat,
                            sourceDisplayWidth = state?.sourceWidth ?: 0,
                            sourceDisplayHeight = state?.sourceHeight ?: 0,
                            viewWidth = viewWidth,
                            viewHeight = viewHeight,
                            outputRegionInView = cropReg,
                            drawingBitmap = drawBmp,
                            cancelFlag = exportCancelFlag,
                            onProgress = { pct, status ->
                                runOnUiThread {
                                    if (!isDestroyed && !isFinishing) {
                                        val overall = ((idx * 100 + pct) / total).coerceIn(0, 100)
                                        b.pbExportProgress.setProgressCompat(overall, true)
                                        b.tvExportPercent.text = "$overall%"
                                        b.tvExportStatus.text = if (total > 1) "${idx + 1}/$total: $status" else status
                                    }
                                }
                            }
                        )
                        val ok = try { VideoEditorExporter.export(this, req) } catch (_: Throwable) { false }
                        drawBmp?.let { if (!it.isRecycled) try { it.recycle() } catch (_: Throwable) {} }
                        if (ok && outFile.exists() && outFile.length() > 0L) {
                            resultUris.add(Uri.fromFile(outFile).toString())
                            resultIsVideo.add(true)
                        } else if (!exportCancelFlag.get()) {
                            resultUris.add(uriStr)
                            resultIsVideo.add(true)
                        }
                    }
                }
            }

            runOnUiThread {
                exportExec.shutdown()
                if (isDestroyed || isFinishing) return@runOnUiThread
                if (exportCancelFlag.get()) {
                    hideExportOverlay(b)
                    isSaving = false
                    PrimeNotification.show(this, "Экспорт отменён")
                    return@runOnUiThread
                }
                val firstUri = resultUris.firstOrNull()
                if (firstUri != null) {
                    val firstIsVid = resultIsVideo.firstOrNull() == true
                    val resultIntent = Intent().apply {
                        putExtra("EDITED_IMAGE_URI", firstUri)
                        putExtra("EXTRA_IMAGE_URI", firstUri)
                        putExtra("EDITED_MEDIA_URI", firstUri)
                        putExtra("IS_VIDEO_RESULT", firstIsVid)
                        putExtra("EXTRA_CAPTION", captionText)
                        putStringArrayListExtra(EXTRA_RESULT_MEDIA_LIST, resultUris)
                        putExtra(EXTRA_RESULT_MEDIA_IS_VIDEO, resultIsVideo.toBooleanArray())
                        putStringArrayListExtra(EXTRA_SYNC_SELECTED_URIS, ArrayList(checkedUriOrder))
                        data = Uri.parse(firstUri)
                    }
                    setResult(RESULT_OK, resultIntent)
                    finish()
                } else {
                    hideExportOverlay(b)
                    isSaving = false
                }
            }
        }
    }

    private fun setupGalleryStrip(b: ActivityPhotoEditorContentBinding) {
        val adapter = EditorGalleryStripAdapter(
            onItemClick = { position ->
                if (position != currentMediaIndex && position in mediaEntries.indices) {
                    val dir = if (position > currentMediaIndex) 1 else -1
                    switchToMediaIndex(b, position, slideDir = dir, animateFromSwipe = false)
                }
            },
            isItemChecked = { uriStr -> checkedUriOrder.contains(uriStr) }
        )
        galleryStripAdapter = adapter
        b.rvEditorGalleryStrip.layoutManager = LinearLayoutManager(this, RecyclerView.HORIZONTAL, false)
        (b.rvEditorGalleryStrip.itemAnimator as? androidx.recyclerview.widget.SimpleItemAnimator)?.supportsChangeAnimations = false
        b.rvEditorGalleryStrip.adapter = adapter
        adapter.submitEntries(mediaEntries, currentMediaIndex)
        updateGalleryStripVisibility(b)
        if (mediaEntries.size > 1) {
            b.rvEditorGalleryStrip.scrollToPosition(currentMediaIndex)
        }
    }

    private fun updateGalleryStripVisibility(b: ActivityPhotoEditorContentBinding) {
        val shouldShow = !isProfilePhoto && !isStickerMode && !isImeCurrentlyVisible &&
            mediaEntries.size > 1 && currentToolIndex == -1
        b.blurGalleryStrip.animate().withEndAction(null).cancel()
        if (shouldShow) {
            if (b.blurGalleryStrip.visibility != View.VISIBLE) {
                b.blurGalleryStrip.alpha = 0f
                b.blurGalleryStrip.translationY = 14f * resources.displayMetrics.density
                b.blurGalleryStrip.visibility = View.VISIBLE
            }
            if (!PrimeTransitions.areAnimationsDisabled(this)) {
                b.blurGalleryStrip.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(200L)
                    .setInterpolator(heroEnterInterpolator)
                    .start()
            } else {
                b.blurGalleryStrip.alpha = 1f
                b.blurGalleryStrip.translationY = 0f
            }
        } else if (b.blurGalleryStrip.visibility == View.VISIBLE) {
            if (PrimeTransitions.areAnimationsDisabled(this)) {
                b.blurGalleryStrip.visibility = View.GONE
                b.blurGalleryStrip.alpha = 1f
                b.blurGalleryStrip.translationY = 0f
            } else {
                b.blurGalleryStrip.animate()
                    .alpha(0f)
                    .translationY(12f * resources.displayMetrics.density)
                    .setDuration(150L)
                    .setInterpolator(FastOutSlowInInterpolator())
                    .withEndAction {
                        val stillShouldShow = !isProfilePhoto && !isStickerMode && !isImeCurrentlyVisible &&
                            mediaEntries.size > 1 && currentToolIndex == -1
                        if (!stillShouldShow) {
                            b.blurGalleryStrip.visibility = View.GONE
                            b.blurGalleryStrip.alpha = 1f
                            b.blurGalleryStrip.translationY = 0f
                        }
                    }
                    .start()
            }
        }
    }

    private fun updateAttachCheckUi(b: ActivityPhotoEditorContentBinding, animate: Boolean) {
        if (isProfilePhoto || isStickerMode) return
        val uriStr = originalUri?.toString()
        val isChecked = uriStr != null && checkedUriOrder.contains(uriStr)
        val accent = ColorAccentManager.getCurrentAccentColor(this)
        val isBrightAccent = ColorUtils.calculateLuminance(accent) > 0.45

        if (isChecked) {
            b.vAttachCheckBadge.setBackgroundResource(R.drawable.bg_circular_mode_active)
            b.vAttachCheckBadge.backgroundTintList = ColorStateList.valueOf(accent)
            b.ivAttachCheckIcon.visibility = View.VISIBLE
            b.ivAttachCheckIcon.imageTintList = ColorStateList.valueOf(
                if (isBrightAccent) "#0F172A".toColorInt() else Color.WHITE
            )
        } else {
            b.vAttachCheckBadge.setBackgroundResource(R.drawable.bg_gallery_check_idle)
            b.vAttachCheckBadge.backgroundTintList = null
            b.ivAttachCheckIcon.visibility = View.GONE
        }

        if (animate && !PrimeTransitions.areAnimationsDisabled(this)) {
            b.vAttachCheckBadge.animate().cancel()
            b.vAttachCheckBadge.scaleX = 0.78f
            b.vAttachCheckBadge.scaleY = 0.78f
            b.vAttachCheckBadge.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180L)
                .setInterpolator(FastOutSlowInInterpolator())
                .start()
        }

        val count = checkedUriOrder.size
        if (count > 0) {
            b.tvDoneCountBadge.visibility = View.VISIBLE
            b.tvDoneCountBadge.text = count.toString()
            b.tvDoneCountBadge.backgroundTintList = ColorStateList.valueOf(Color.WHITE)
            b.tvDoneCountBadge.setTextColor(accent)
        } else {
            b.tvDoneCountBadge.visibility = View.GONE
        }
    }

    private fun saveCurrentEditState(b: ActivityPhotoEditorContentBinding) {
        val uriStr = originalUri?.toString() ?: return
        if (mediaEntries.isNotEmpty() && mediaEntries.getOrNull(currentMediaIndex)?.uri?.toString() != uriStr) {
            return
        }
        if (isGifMode) return
        val curVals = FloatArray(9)
        val baseVals = FloatArray(9)
        mainMatrix.getValues(curVals)
        baselineMatrix.getValues(baseVals)
        val srcSize = getCurrentSourceSize()
        editStatesByUri[uriStr] = MediaEditState(
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
            temperature = temperature,
            tint = tint,
            activeFilterPresetIndex = activeFilterPresetIndex,
            rotationAngle = rotationAngle,
            perspectiveFactor = perspectiveFactor,
            isMirrored = isMirrored,
            mainMatrixValues = curVals.toList(),
            baselineMatrixValues = baseVals.toList(),
            selectedAspectIndex = selectedAspectIndex,
            isCropFrameActive = isCropFrameActive,
            cropNormalizedRect = if (isCropFrameActive) b.cropOverlayView.getNormalizedCropRect() else null,
            drawingSnapshot = b.drawingView.exportSnapshot(),
            trimStartMs = trimStartMs,
            trimEndMs = trimEndMs,
            videoDurationMs = videoDurationMs,
            videoSpeed = videoSpeed,
            isVideoMuted = isVideoMuted,
            sourceWidth = srcSize?.first?.roundToInt() ?: 0,
            sourceHeight = srcSize?.second?.roundToInt() ?: 0
        )
    }

    private fun switchToMediaIndex(
        b: ActivityPhotoEditorContentBinding,
        newIndex: Int,
        slideDir: Int,
        animateFromSwipe: Boolean
    ) {
        if (newIndex !in mediaEntries.indices || newIndex == currentMediaIndex || isSaving) return
        if (!isCanvasTransitioning) {
            saveCurrentEditState(b)
        }

        currentMediaIndex = newIndex
        galleryStripAdapter?.setActiveIndex(newIndex)
        b.rvEditorGalleryStrip.smoothScrollToPosition(newIndex)

        val nextEntry = mediaEntries[newIndex]
        val restored = editStatesByUri[nextEntry.uri.toString()]

        val container = b.editorCanvasContainer
        val widthPx = container.width.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.widthPixels.toFloat()

        container.animate().withEndAction(null).cancel()
        if (PrimeTransitions.areAnimationsDisabled(this)) {
            isCanvasTransitioning = false
            container.translationX = 0f
            container.alpha = 1f
            loadMediaUriIntoEditor(b, nextEntry.uri, allowIntentVideoHint = false, restoreState = restored, preserveToolGroup = true)
            return
        }

        if (isCanvasTransitioning) {
            // При очень быстром перелистывании сразу загружаем целевой кадр без цепочки отменяемых fade-out
            loadMediaUriIntoEditor(b, nextEntry.uri, allowIntentVideoHint = false, restoreState = restored, preserveToolGroup = true)
            container.translationX = if (slideDir >= 0) widthPx * 0.14f else -widthPx * 0.14f
            container.alpha = 0.7f
            container.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(150L)
                .setInterpolator(heroEnterInterpolator)
                .withEndAction { isCanvasTransitioning = false }
                .start()
            return
        }

        isCanvasTransitioning = true
        val outDist = if (animateFromSwipe) widthPx * 0.42f else widthPx * 0.16f
        val inStart = if (slideDir >= 0) widthPx * 0.20f else -widthPx * 0.20f

        container.animate()
            .translationX(if (slideDir >= 0) -outDist else outDist)
            .alpha(0f)
            .setDuration(110L)
            .setInterpolator(FastOutSlowInInterpolator())
            .withEndAction {
                if (isDestroyed || isFinishing) return@withEndAction
                val targetEntry = mediaEntries.getOrNull(currentMediaIndex) ?: nextEntry
                val targetRestored = editStatesByUri[targetEntry.uri.toString()]
                loadMediaUriIntoEditor(b, targetEntry.uri, allowIntentVideoHint = false, restoreState = targetRestored, preserveToolGroup = true)
                container.translationX = inStart
                container.alpha = 0f
                container.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(190L)
                    .setInterpolator(heroEnterInterpolator)
                    .withEndAction { isCanvasTransitioning = false }
                    .start()
            }
            .start()
    }

    private fun loadAdditionalGalleryEntriesAsync(b: ActivityPhotoEditorContentBinding, initialUri: Uri) {
        ioExecutor.execute {
            val loaded = ArrayList<EditorMediaEntry>()
            val seen = HashSet<String>()
            loaded.add(
                EditorMediaEntry(
                    uri = initialUri,
                    isVideo = isVideoUri(initialUri, try { contentResolver.getType(initialUri) } catch (_: Exception) { null }, true)
                )
            )
            seen.add(initialUri.toString())

            try {
                val projection = arrayOf(
                    MediaStore.Files.FileColumns._ID,
                    MediaStore.Files.FileColumns.MEDIA_TYPE,
                    MediaStore.Files.FileColumns.SIZE,
                    MediaStore.Files.FileColumns.DURATION
                )
                val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
                val selectionArgs = arrayOf(
                    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
                    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
                )
                val sortOrder = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
                contentResolver.query(
                    MediaStore.Files.getContentUri("external"),
                    projection,
                    selection,
                    selectionArgs,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val typeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                    val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    val durCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DURATION)
                    var count = 0
                    while (cursor.moveToNext() && count < 45) {
                        val id = cursor.getLong(idCol)
                        val mType = cursor.getInt(typeCol)
                        val isVid = mType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                        val contentUri = Uri.withAppendedPath(
                            if (isVid) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            id.toString()
                        )
                        val uriStr = contentUri.toString()
                        if (seen.add(uriStr)) {
                            val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                            val durMs = if (isVid && durCol >= 0) cursor.getLong(durCol) else 0L
                            val durStr = if (isVid && durMs > 0L) formatVideoTime(durMs) else null
                            loaded.add(EditorMediaEntry(contentUri, isVid, durStr, size))
                            count++
                        }
                    }
                }
            } catch (_: Throwable) {}

            if (loaded.size > 1) {
                runOnUiThread {
                    if (isDestroyed || isFinishing) return@runOnUiThread
                    if (mediaEntries.size <= 1) {
                        mediaEntries.clear()
                        mediaEntries.addAll(loaded)
                        currentMediaIndex = 0
                        galleryStripAdapter?.submitEntries(mediaEntries, 0)
                        updateGalleryStripVisibility(b)
                        refreshChromeBlurOnce(b)
                    }
                }
            }
        }
    }

    private fun prepareHeroEnter(b: ActivityPhotoEditorContentBinding) {
        val rect = sourceRect ?: return
        isHeroAnimating = true
        b.vEditorBackdrop.alpha = 0f
        b.topBar.alpha = 0f
        b.bottomStackContainer.alpha = 0f
        b.tabletNavRail?.alpha = 0f

        b.editorCanvasContainer.post {
            if (!isDestroyed && !isFinishing) {
                startHeroEnterAnimation(b, rect)
            }
        }
    }

    private fun startHeroEnterAnimation(b: ActivityPhotoEditorContentBinding, rect: Rect) {
        val container = b.editorCanvasContainer
        val cw = container.width.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.widthPixels.toFloat()
        val ch = container.height.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.heightPixels.toFloat()
        val loc = IntArray(2)
        container.getLocationOnScreen(loc)
        val localRect = RectF(
            (rect.left - loc[0]).toFloat(),
            (rect.top - loc[1]).toFloat(),
            (rect.right - loc[0]).toFloat(),
            (rect.bottom - loc[1]).toFloat()
        )
        val thumbW = localRect.width().coerceAtLeast(1f)
        val thumbH = localRect.height().coerceAtLeast(1f)
        val thumbAspect = (thumbW / thumbH).coerceIn(0.25f, 4f)
        val mediaAspect = when {
            initialMediaAspect > 0.1f -> initialMediaAspect
            originalBitmap != null -> originalBitmap!!.width.toFloat() / originalBitmap!!.height.coerceAtLeast(1)
            videoDisplayWidth > 0 && videoDisplayHeight > 0 -> videoDisplayWidth.toFloat() / videoDisplayHeight
            else -> thumbAspect
        }
        val bounds = RectF()
        getVisibleCanvasBounds(b, bounds)
        val fitW = bounds.width().coerceAtLeast(120f)
        val fitH = bounds.height().coerceAtLeast(120f)
        val fitScale = minOf(fitW / mediaAspect, fitH)
        val fittedW = (fitScale * mediaAspect).coerceIn(120f, fitW)
        val fittedH = (fittedW / mediaAspect).coerceIn(120f, fitH)
        val fittedLeft = bounds.centerX() - fittedW * 0.5f
        val fittedTop = bounds.centerY() - fittedH * 0.5f
        val fittedRect = RectF(fittedLeft, fittedTop, fittedLeft + fittedW, fittedTop + fittedH)

        val thumbScale = maxOf(thumbW / fittedW, thumbH / fittedH).coerceIn(0.06f, 1.5f)
        val thumbTx = localRect.centerX() - cw * 0.5f - (fittedRect.centerX() - cw * 0.5f) * thumbScale
        val thumbTy = localRect.centerY() - ch * 0.5f - (fittedRect.centerY() - ch * 0.5f) * thumbScale

        container.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        updateEditorHeroFrame(container, cw, ch, thumbScale, thumbTx, thumbTy, localRect, sourceCornerRadiusPx)

        heroAnimator?.cancel()
        heroAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320L
            interpolator = heroEnterInterpolator
            addUpdateListener { va ->
                if (isClosingHero) return@addUpdateListener
                val t = va.animatedValue as Float
                val s = thumbScale + (1f - thumbScale) * t
                val tx = thumbTx * (1f - t)
                val ty = thumbTy * (1f - t)
                val curBox = RectF(
                    localRect.left + (fittedRect.left - localRect.left) * t,
                    localRect.top + (fittedRect.top - localRect.top) * t,
                    localRect.right + (fittedRect.right - localRect.right) * t,
                    localRect.bottom + (fittedRect.bottom - localRect.bottom) * t
                )
                val curR = sourceCornerRadiusPx * (1f - t)
                updateEditorHeroFrame(container, cw, ch, s, tx, ty, curBox, curR)
                b.vEditorBackdrop.alpha = t
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    heroAnimator = null
                    isHeroAnimating = false
                    if (isClosingHero) return
                    isHeroClipping = false
                    container.clipToOutline = false
                    container.outlineProvider = ViewOutlineProvider.BACKGROUND
                    container.scaleX = 1f
                    container.scaleY = 1f
                    container.translationX = 0f
                    container.translationY = 0f
                    container.setLayerType(View.LAYER_TYPE_NONE, null)
                    b.vEditorBackdrop.alpha = 1f
                    if (isVideoMode && b.videoPreviewView.visibility != View.VISIBLE) {
                        b.videoPreviewView.visibility = View.VISIBLE
                        b.videoPreviewView.onResume()
                        b.ivEditorPreview.bringToFront()
                        b.drawingView.bringToFront()
                    }
                    revealVideoSurfaceIfReady(b)
                    refreshChromeBlurOnce(b)
                }
            })
            start()
        }

        b.topBar.translationY = -18f
        b.topBar.animate().alpha(1f).translationY(0f).setStartDelay(70L).setDuration(220L).setInterpolator(heroEnterInterpolator).start()
        b.bottomStackContainer.translationY = 22f
        b.bottomStackContainer.animate().alpha(1f).translationY(0f).setStartDelay(70L).setDuration(220L).setInterpolator(heroEnterInterpolator).start()
        b.tabletNavRail?.animate()?.alpha(1f)?.setStartDelay(70L)?.setDuration(220L)?.start()
    }

    private fun prepareSoftFadeEnter(b: ActivityPhotoEditorContentBinding) {
        b.vEditorBackdrop.alpha = 0f
        b.editorCanvasContainer.alpha = 0f
        b.editorCanvasContainer.scaleX = 0.94f
        b.editorCanvasContainer.scaleY = 0.94f
        b.topBar.alpha = 0f
        b.bottomStackContainer.alpha = 0f
        b.tabletNavRail?.alpha = 0f

        b.vEditorBackdrop.animate().alpha(1f).setDuration(220L).setInterpolator(heroEnterInterpolator).start()
        b.editorCanvasContainer.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240L).setInterpolator(heroEnterInterpolator).start()
        b.topBar.animate().alpha(1f).setStartDelay(40L).setDuration(200L).start()
        b.bottomStackContainer.animate().alpha(1f).setStartDelay(40L).setDuration(200L).start()
        b.tabletNavRail?.animate()?.alpha(1f)?.setStartDelay(40L)?.setDuration(200L)?.start()
    }

    private fun updateEditorHeroFrame(
        container: View,
        cw: Float,
        ch: Float,
        curScale: Float,
        curTx: Float,
        curTy: Float,
        screenBox: RectF,
        screenRadiusPx: Float
    ) {
        val halfW = cw * 0.5f
        val halfH = ch * 0.5f
        val safeScale = curScale.coerceAtLeast(0.02f)

        container.pivotX = halfW
        container.pivotY = halfH
        container.scaleX = curScale
        container.scaleY = curScale
        container.translationX = curTx
        container.translationY = curTy

        heroClipLocalRect.set(
            halfW + (screenBox.left - halfW - curTx) / safeScale,
            halfH + (screenBox.top - halfH - curTy) / safeScale,
            halfW + (screenBox.right - halfW - curTx) / safeScale,
            halfH + (screenBox.bottom - halfH - curTy) / safeScale
        )
        heroClipLocalRadius = screenRadiusPx / safeScale
        isHeroClipping = true
        if (container.outlineProvider !== heroOutlineProvider) {
            container.outlineProvider = heroOutlineProvider
        }
        container.clipToOutline = true
        container.invalidateOutline()
    }

    private fun startExitAndFinish() {
        if (isClosingHero) return
        isClosingHero = true
        heroAnimator?.cancel()
        exoPlayer?.pause()

        val b = binding
        if (isOpenedFromGalleryPanel && hasUserToggledCheckmarks) {
            setResult(
                RESULT_CANCELED,
                Intent().apply {
                    putStringArrayListExtra(EXTRA_SYNC_SELECTED_URIS, ArrayList(checkedUriOrder))
                }
            )
        }

        if (b == null || PrimeTransitions.areAnimationsDisabled(this)) {
            finish()
            return
        }

        b.topBar.animate().alpha(0f).translationY(-16f).setDuration(150L).start()
        b.bottomStackContainer.animate().alpha(0f).translationY(18f).setDuration(150L).start()
        b.tabletNavRail?.animate()?.alpha(0f)?.setDuration(150L)?.start()
        b.groupSlidersContainer.animate().alpha(0f).setDuration(140L).start()

        val rect = sourceRect
        val container = b.editorCanvasContainer
        if (rect != null && currentMediaIndex == initialSessionIndex && !isVideoMode) {
            val cw = container.width.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.widthPixels.toFloat()
            val ch = container.height.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.heightPixels.toFloat()
            val loc = IntArray(2)
            container.getLocationOnScreen(loc)
            val localRect = RectF(
                (rect.left - loc[0]).toFloat(),
                (rect.top - loc[1]).toFloat(),
                (rect.right - loc[0]).toFloat(),
                (rect.bottom - loc[1]).toFloat()
            )
            val thumbW = localRect.width().coerceAtLeast(1f)
            val thumbH = localRect.height().coerceAtLeast(1f)
            val mediaAspect = when {
                originalBitmap != null -> originalBitmap!!.width.toFloat() / originalBitmap!!.height.coerceAtLeast(1)
                initialMediaAspect > 0.1f -> initialMediaAspect
                else -> (thumbW / thumbH).coerceIn(0.25f, 4f)
            }
            val bounds = RectF()
            getVisibleCanvasBounds(b, bounds)
            val fitW = bounds.width().coerceAtLeast(120f)
            val fitH = bounds.height().coerceAtLeast(120f)
            val fitScale = minOf(fitW / mediaAspect, fitH)
            val fittedW = (fitScale * mediaAspect).coerceIn(120f, fitW)
            val fittedH = (fittedW / mediaAspect).coerceIn(120f, fitH)
            val fittedLeft = bounds.centerX() - fittedW * 0.5f
            val fittedTop = bounds.centerY() - fittedH * 0.5f
            val fittedRect = RectF(fittedLeft, fittedTop, fittedLeft + fittedW, fittedTop + fittedH)

            val endScale = maxOf(thumbW / fittedW, thumbH / fittedH).coerceIn(0.06f, 1.5f)
            val endTx = localRect.centerX() - cw * 0.5f - (fittedRect.centerX() - cw * 0.5f) * endScale
            val endTy = localRect.centerY() - ch * 0.5f - (fittedRect.centerY() - ch * 0.5f) * endScale
            val startScale = container.scaleX
            val startTx = container.translationX
            val startTy = container.translationY
            val startBgAlpha = b.vEditorBackdrop.alpha

            container.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            heroAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 240L
                interpolator = heroEnterInterpolator
                addUpdateListener { va ->
                    val t = va.animatedValue as Float
                    val s = startScale + (endScale - startScale) * t
                    val tx = startTx + (endTx - startTx) * t
                    val ty = startTy + (endTy - startTy) * t
                    val curBox = RectF(
                        fittedRect.left + (localRect.left - fittedRect.left) * t,
                        fittedRect.top + (localRect.top - fittedRect.top) * t,
                        fittedRect.right + (localRect.right - fittedRect.right) * t,
                        fittedRect.bottom + (localRect.bottom - fittedRect.bottom) * t
                    )
                    updateEditorHeroFrame(container, cw, ch, s, tx, ty, curBox, sourceCornerRadiusPx * t)
                    b.vEditorBackdrop.alpha = startBgAlpha * (1f - t)
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        container.setLayerType(View.LAYER_TYPE_NONE, null)
                        finish()
                    }
                })
                start()
            }
        } else {
            b.vEditorBackdrop.animate().alpha(0f).setDuration(200L).start()
            container.animate()
                .alpha(0f)
                .scaleX(0.92f)
                .scaleY(0.92f)
                .setDuration(200L)
                .setInterpolator(heroEnterInterpolator)
                .withEndAction { finish() }
                .start()
        }
    }

    private inner class EditorGalleryStripAdapter(
        private val onItemClick: (Int) -> Unit,
        private val isItemChecked: (String) -> Boolean
    ) : RecyclerView.Adapter<EditorGalleryStripAdapter.ThumbViewHolder>() {

        private val items = ArrayList<EditorMediaEntry>()
        private var activeIdx = 0

        init {
            setHasStableIds(true)
        }

        override fun getItemId(position: Int): Long {
            val entry = items.getOrNull(position) ?: return RecyclerView.NO_ID
            return entry.uri.toString().hashCode().toLong()
        }

        fun submitEntries(newItems: List<EditorMediaEntry>, activeIndex: Int) {
            items.clear()
            items.addAll(newItems)
            activeIdx = activeIndex
            notifyDataSetChanged()
        }

        fun setActiveIndex(index: Int) {
            val prev = activeIdx
            activeIdx = index
            if (prev in items.indices) notifyItemChanged(prev)
            if (index in items.indices) notifyItemChanged(index)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ThumbViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_editor_gallery_thumb, parent, false)
            return ThumbViewHolder(v)
        }

        override fun onBindViewHolder(holder: ThumbViewHolder, position: Int) {
            val entry = items[position]
            val isActive = position == activeIdx
            val isChecked = isItemChecked(entry.uri.toString())
            val accent = ColorAccentManager.getCurrentAccentColor(holder.itemView.context)
            val isBrightAccent = ColorUtils.calculateLuminance(accent) > 0.45

            holder.cardThumb.strokeColor = if (isActive) Color.WHITE else Color.TRANSPARENT
            holder.cardThumb.alpha = if (isActive) 1f else 0.72f
            holder.ivThumbVideoIcon.visibility = if (entry.isVideo) View.VISIBLE else View.GONE

            if (isChecked) {
                holder.flThumbCheckBadge.visibility = View.VISIBLE
                holder.flThumbCheckBadge.backgroundTintList = ColorStateList.valueOf(accent)
                holder.ivThumbCheckIcon.imageTintList = ColorStateList.valueOf(
                    if (isBrightAccent) "#0F172A".toColorInt() else Color.WHITE
                )
            } else {
                holder.flThumbCheckBadge.visibility = View.GONE
            }

            val uriKey = entry.uri.toString()
            val prevKey = holder.ivThumb.getTag(R.id.tag_media_path_key) as? String
            if (prevKey != uriKey || holder.ivThumb.drawable == null) {
                val samePath = prevKey == uriKey
                holder.ivThumb.setTag(R.id.tag_media_path_key, uriKey)
                Glide.with(holder.ivThumb)
                    .load(entry.uri)
                    .override(160, 160)
                    .centerCrop()
                    .dontAnimate()
                    .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.AUTOMATIC)
                    .placeholder(if (samePath) holder.ivThumb.drawable else null)
                    .into(holder.ivThumb)
            }

            holder.itemView.setOnClickListener {
                val pos = holder.bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onItemClick(pos)
                }
            }
        }

        override fun getItemCount(): Int = items.size

        inner class ThumbViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val cardThumb: MaterialCardView = itemView.findViewById(R.id.cardThumb)
            val ivThumb: ImageView = itemView.findViewById(R.id.ivThumb)
            val ivThumbVideoIcon: ImageView = itemView.findViewById(R.id.ivThumbVideoIcon)
            val flThumbCheckBadge: FrameLayout = itemView.findViewById(R.id.flThumbCheckBadge)
            val ivThumbCheckIcon: ImageView = itemView.findViewById(R.id.ivThumbCheckIcon)
        }
    }

    override fun finish() {
        super.finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }
}
