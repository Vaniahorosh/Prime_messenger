package com.messenger.prime

import android.annotation.SuppressLint
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.util.Rational
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.OrientationEventListener
import android.view.ScaleGestureDetector
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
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
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.MarginPageTransformer
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.bumptech.glide.Priority
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.resource.bitmap.BitmapTransitionOptions
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.signature.ObjectKey
import com.messenger.prime.browser.AppBrowserManager
import eightbitlab.com.blurview.BlurView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

object VideoScrubTimingHelper {
    const val SCRUB_BUCKET_MS = 200L

    fun bucketStartMs(timeMs: Long): Long {
        return (timeMs.coerceAtLeast(0L) / SCRUB_BUCKET_MS) * SCRUB_BUCKET_MS
    }

    fun cacheKey(videoPath: String, bucketMs: Long): String {
        return "${videoPath}_$bucketMs"
    }

    fun candidateFallbackKeys(videoPath: String, targetMs: Long, radiusBuckets: Int = 3): List<String> {
        val centerBucket = bucketStartMs(targetMs)
        val result = ArrayList<String>(radiusBuckets * 2)
        for (offset in 1..radiusBuckets) {
            val delta = offset * SCRUB_BUCKET_MS
            result.add(cacheKey(videoPath, centerBucket + delta))
            if (centerBucket >= delta) {
                result.add(cacheKey(videoPath, centerBucket - delta))
            }
        }
        return result
    }
}

@OptIn(UnstableApi::class)
class MediaPlayerActivity : AppCompatActivity() {

    class MediaGallerySelection(
        @JvmField val mediaMessages: List<ChatMessage>,
        @JvmField val startIndex: Int
    )

    companion object {
        const val EXTRA_RECT = "EXTRA_RECT"
        const val EXTRA_MEDIA_ID = "EXTRA_MEDIA_ID"
        const val EXTRA_CORNER_RADIUS_PX = "EXTRA_CORNER_RADIUS_PX"
        const val EXTRA_MEDIA_ASPECT = "EXTRA_MEDIA_ASPECT"
        const val EXTRA_EXTERNAL_VIDEO_URL = "EXTRA_EXTERNAL_VIDEO_URL"
        const val EXTRA_EXTERNAL_VIDEO_TITLE = "EXTRA_EXTERNAL_VIDEO_TITLE"
        private const val EXTRA_SESSION_ID = "EXTRA_SESSION_ID"

        private val nextSessionId = AtomicLong(1L)
        @Volatile
        private var activeSessionId: Long = 0L

        private const val ACTION_PIP_PLAY_PAUSE = "com.messenger.prime.ACTION_PIP_PLAY_PAUSE"
        private const val ACTION_PIP_REWIND = "com.messenger.prime.ACTION_PIP_REWIND"
        private const val ACTION_PIP_FORWARD = "com.messenger.prime.ACTION_PIP_FORWARD"

        @JvmOverloads
        @JvmStatic
        fun openExternalVideo(context: Context, url: String, title: String? = null) {
            val normalized = ExternalVideoSupport.normalizeUrl(url) ?: return
            val displayTitle = title?.takeIf { it.isNotBlank() }
                ?: ExternalVideoSupport.platformDisplayName(normalized)
            val msg = ChatMessage(
                displayTitle,
                "",
                ExternalVideoSupport.platformDisplayName(normalized),
                false,
                null,
                System.currentTimeMillis(),
                normalized,
                "ext_video_${normalized.hashCode()}"
            ).apply {
                messageType = ChatMessage.MessageType.VIDEO
            }
            setSharedMediaList(listOf(msg), 0)
            val intent = Intent(context, MediaPlayerActivity::class.java).apply {
                putExtra(EXTRA_EXTERNAL_VIDEO_URL, normalized)
                putExtra(EXTRA_EXTERNAL_VIDEO_TITLE, displayTitle)
                putExtra(EXTRA_SESSION_ID, activeSessionId)
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
        }

        data class HeroTarget(
            val rect: Rect,
            val cornerRadiusPx: Float
        )

        interface HeroSourceLookup {
            fun findHeroTarget(mediaItemId: String): HeroTarget?
            fun setHeroSourceVisible(mediaItemId: String, visible: Boolean)
        }

        private var heroSourceLookupRef: java.lang.ref.WeakReference<HeroSourceLookup>? = null

        @JvmStatic
        fun setHeroSourceLookup(lookup: HeroSourceLookup?) {
            heroSourceLookupRef = if (lookup != null) java.lang.ref.WeakReference(lookup) else null
        }

        var sharedMediaList: List<ChatMessage>? = null
        var sharedStartIndex: Int = 0

        @JvmStatic
        fun setSharedMediaList(list: List<ChatMessage>, startIndex: Int) {
            fun isExcludedFromGallery(msg: ChatMessage): Boolean {
                val pathLower = msg.imagePath?.lowercase(Locale.US) ?: ""
                val text = msg.text
                return msg.isVideoNote ||
                    (text != null && text.startsWith("VIDEO_NOTE:")) ||
                    pathLower.contains("video_notes") ||
                    msg.isSticker ||
                    msg.messageType == ChatMessage.MessageType.STICKER ||
                    (text != null && text.startsWith("STICKER:")) ||
                    !msg.stickerPackId.isNullOrEmpty() ||
                    !msg.stickerPackName.isNullOrEmpty() ||
                    pathLower.contains("/stickers/") ||
                    pathLower.contains("/received_stickers/") ||
                    pathLower.contains("sticker_") ||
                    pathLower.startsWith("sticker:") ||
                    pathLower.contains("prime_stickers") ||
                    msg.messageType == ChatMessage.MessageType.VOICE ||
                    msg.messageType == ChatMessage.MessageType.MUSIC ||
                    msg.isMusic ||
                    msg.isVoiceMessage ||
                    pathLower.contains("/voices/") ||
                    pathLower.contains("voice_") ||
                    pathLower.endsWith(".aac") ||
                    pathLower.endsWith(".ogg") ||
                    pathLower.endsWith(".mp3") ||
                    pathLower.endsWith(".wav")
            }

            val targetItem = list.getOrNull(startIndex)
            val filteredList = list.filterNot { isExcludedFromGallery(it) }
            val mappedIndex = if (targetItem != null) {
                val idxByRef = filteredList.indexOfFirst { it === targetItem }
                if (idxByRef >= 0) idxByRef else startIndex
            } else {
                startIndex
            }
            sharedMediaList = filteredList
            sharedStartIndex = mappedIndex.coerceIn(0, (filteredList.size - 1).coerceAtLeast(0))
            activeSessionId = nextSessionId.incrementAndGet()
        }

        @JvmStatic
        fun buildMediaGallerySelection(
            clickedMessage: ChatMessage?,
            allMessages: List<ChatMessage?>?,
            selectedMediaIndex: Int
        ): MediaGallerySelection? {
            val mediaMessages = ArrayList<ChatMessage>()
            var startIndex = 0
            var exactMatchFound = false

            if (allMessages != null) {
                for (msg in allMessages) {
                    if (msg == null) continue
                    if (msg.isSticker || msg.messageType == ChatMessage.MessageType.STICKER ||
                        (msg.text != null && msg.text.startsWith("STICKER:"))
                    ) {
                        continue
                    }
                    if (msg.isVideoNote || (msg.text != null && msg.text.startsWith("VIDEO_NOTE:"))) {
                        continue
                    }

                    val isExactRef = clickedMessage != null && msg === clickedMessage
                    val isSameId = !exactMatchFound && clickedMessage != null &&
                        !msg.messageId.isNullOrEmpty() &&
                        msg.messageId == clickedMessage.messageId

                    if (msg.isMultiMedia || (msg.imagePath != null && msg.imagePath.startsWith("MULTI:"))) {
                        val items = msg.mediaItems
                        val baseIndex = mediaMessages.size
                        for (i in items.indices) {
                            val item = items[i]
                            val subMsg = ChatMessage(
                                msg.text,
                                msg.time,
                                msg.senderLogin,
                                msg.isOutgoing,
                                null,
                                msg.timestamp,
                                item.path,
                                "${msg.messageId}_item_$i"
                            )
                            subMsg.messageType = if (item.isVideo) ChatMessage.MessageType.VIDEO else ChatMessage.MessageType.IMAGE
                            subMsg.videoDuration = item.durationStr
                            mediaMessages.add(subMsg)
                        }
                        if (isExactRef || isSameId) {
                            val offset = if (selectedMediaIndex >= 0 && selectedMediaIndex < items.size) selectedMediaIndex else 0
                            startIndex = baseIndex + offset
                            if (isExactRef) {
                                exactMatchFound = true
                            }
                        }
                    } else if (!msg.isSticker && !msg.isVoiceMessage && !msg.isMusic &&
                        msg.messageType != ChatMessage.MessageType.STICKER &&
                        msg.messageType != ChatMessage.MessageType.VOICE &&
                        msg.messageType != ChatMessage.MessageType.MUSIC &&
                        !msg.isVideoNote &&
                        (msg.messageType == ChatMessage.MessageType.IMAGE ||
                            msg.messageType == ChatMessage.MessageType.VIDEO ||
                            msg.isVideo ||
                            msg.imageBitmap != null ||
                            !msg.imagePath.isNullOrEmpty())
                    ) {
                        if (msg.messageType == ChatMessage.MessageType.TEXT || msg.messageType == ChatMessage.MessageType.FILE) {
                            msg.messageType = if (msg.isVideo) ChatMessage.MessageType.VIDEO else ChatMessage.MessageType.IMAGE
                        }
                        mediaMessages.add(msg)
                        if (isExactRef || isSameId) {
                            startIndex = mediaMessages.size - 1
                            if (isExactRef) {
                                exactMatchFound = true
                            }
                        }
                    }
                }
            }

            if (mediaMessages.isEmpty() && clickedMessage != null) {
                if (clickedMessage.isSticker || clickedMessage.messageType == ChatMessage.MessageType.STICKER ||
                    (clickedMessage.text != null && clickedMessage.text.startsWith("STICKER:"))
                ) {
                    return null
                }
                if (clickedMessage.isVideoNote || (clickedMessage.text != null && clickedMessage.text.startsWith("VIDEO_NOTE:"))) {
                    return null
                }
                if (clickedMessage.isMultiMedia || (clickedMessage.imagePath != null && clickedMessage.imagePath.startsWith("MULTI:"))) {
                    val items = clickedMessage.mediaItems
                    for (i in items.indices) {
                        val item = items[i]
                        val subMsg = ChatMessage(
                            clickedMessage.text,
                            clickedMessage.time,
                            clickedMessage.senderLogin,
                            clickedMessage.isOutgoing,
                            null,
                            clickedMessage.timestamp,
                            item.path,
                            "${clickedMessage.messageId}_item_$i"
                        )
                        subMsg.messageType = if (item.isVideo) ChatMessage.MessageType.VIDEO else ChatMessage.MessageType.IMAGE
                        subMsg.videoDuration = item.durationStr
                        mediaMessages.add(subMsg)
                    }
                    startIndex = if (selectedMediaIndex >= 0 && selectedMediaIndex < items.size) selectedMediaIndex else 0
                } else {
                    if (clickedMessage.messageType == ChatMessage.MessageType.TEXT || clickedMessage.messageType == ChatMessage.MessageType.FILE) {
                        clickedMessage.messageType = if (clickedMessage.isVideo) ChatMessage.MessageType.VIDEO else ChatMessage.MessageType.IMAGE
                    }
                    mediaMessages.add(clickedMessage)
                    startIndex = 0
                }
            }

            return MediaGallerySelection(mediaMessages, startIndex)
        }

        @JvmStatic
        fun computeEffectiveVideoDimensions(rawWidth: Int, rawHeight: Int, rotationDegrees: Int): Pair<Int, Int>? {
            if (rawWidth <= 0 || rawHeight <= 0) return null
            val normRot = ((rotationDegrees % 360) + 360) % 360
            return if (normRot == 90 || normRot == 270) {
                Pair(rawHeight, rawWidth)
            } else {
                Pair(rawWidth, rawHeight)
            }
        }

        @JvmStatic
        fun isHorizontalVideoDimensions(effectiveWidth: Int, effectiveHeight: Int): Boolean {
            return effectiveWidth > 0 && effectiveHeight > 0 && effectiveWidth > effectiveHeight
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
    private lateinit var btnPlayPause: ImageButton
    private lateinit var pbMediaBuffering: ProgressBar
    private lateinit var btnFullscreen: ImageButton
    private lateinit var btnFullscreenTop: ImageButton
    private lateinit var bottomOverlay: View
    private lateinit var tvCaption: TextView
    private lateinit var layoutSeekBarRow: View
    private lateinit var tvDuration: TextView
    private var isDurationPairMode: Boolean = false
    private lateinit var wavyProgressIndicator: WavySeekBar
    private lateinit var navBarProgressBar: ProgressBar
    private lateinit var blurSpeedIndicator: View
    private lateinit var tvSpeedIndicator: TextView
    private lateinit var cardScrubPreview: View
    private lateinit var ivScrubFramePreview: ImageView
    private lateinit var tvScrubTimeBadge: TextView

    private data class ScrubFrameRequest(
        val videoPath: String,
        val targetMs: Long,
        val bucketMs: Long
    )

    private val frameCache = android.util.LruCache<String, Bitmap>(96)
    private val scrubFrameExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "PrimeMediaScrubPreview").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
    }
    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "PrimeMediaIo").apply { isDaemon = true }
    }
    private val pendingScrubRequest = AtomicReference<ScrubFrameRequest?>(null)
    private val isScrubWorkerRunning = AtomicBoolean(false)
    private val retrieverLock = Any()
    private var cachedRetriever: MediaMetadataRetriever? = null
    private var cachedRetrieverPath: String? = null
    private var activeScrubVideoPath: String? = null
    private val scrubThumbSizePx: Int by lazy {
        (128f * resources.displayMetrics.density).toInt().coerceIn(240, 360)
    }

    private var adapter: MediaPagerAdapter? = null
    private var areControlsVisible = true
    private val handler = Handler(Looper.getMainLooper())
    private val autoHideControlsRunnable = Runnable { hideControls() }

    private var currentPlayer: ExoPlayer? = null
    private var sharedPlayer: ExoPlayer? = null
    private var sharedPlayerHolder: MediaViewHolder? = null
    private var sharedPlayerBoundPath: String? = null
    private var sharedPlayerBoundPos: Int = RecyclerView.NO_POSITION
    private var sharedPlayerRecoveredOnce: Boolean = false
    private var sharedPlayerLastErrorPath: String? = null
    private val videoPlaybackPositions = HashMap<String, Long>()
    private val mediaModelCache = HashMap<String, Pair<Any?, File?>>()
    private var mySessionId: Long = 0L
    private var isFixedSpeedLoaded = false
    private var currentPagerScrollState = ViewPager2.SCROLL_STATE_IDLE
    private var suppressInitialChromeShow = false
    private var currentBlurredBgPath: String? = null
    private var lastDoubleTapSeekDir = 0
    private var accumulatedDoubleTapSeekSec = 0
    private val resetDoubleTapSeekRunnable = Runnable {
        lastDoubleTapSeekDir = 0
        accumulatedDoubleTapSeekSec = 0
    }
    private val showBufferingRunnable = Runnable {
        if (isCurrentVideo && !isCurrentExternalWeb && !isClosing && !isFinishing && !isDestroyed && !isInPictureInPictureMode) {
            pbMediaBuffering.visibility = View.VISIBLE
        }
    }
    private val activateVideoRunnable = Runnable {
        activateCurrentVideoPage()
    }
    private var pendingBlurredBgPath: String? = null
    private val blurredBgRunnable = Runnable {
        loadBlurredBackgroundNow(pendingBlurredBgPath)
    }
    private var isCurrentVideo = false
    private var isCurrentExternalWeb = false
    private var externalIsPlaying = false
    private var externalAssumePlaying = false
    private var externalHasJsBridge = false
    private var externalPositionMs = 0L
    private var externalDurationMs = 0L
    private var isEnteringPip = false
    private val mediaHolders = java.util.Collections.newSetFromMap(java.util.WeakHashMap<MediaViewHolder, Boolean>())

    private var isScrubbing = false
    private var scrubTargetMs: Long = -1L
    private var wasPlayingBeforeScrub = false
    private var lastLiveSeekTimeMs: Long = 0L
    private var lastLiveSeekTargetMs: Long = -1L
    private var pendingLiveSeekTargetMs: Long = -1L
    private var pendingSeekGuardTargetMs: Long = -1L
    private var pendingSeekGuardUntilElapsedMs: Long = 0L
    private var isLandscapeMode = false
    private var enteredLandscapeViaButton = false
    private var lockedPortraitAfterButtonExit = false
    private var orientationUnlockListener: OrientationEventListener? = null
    private var shouldShowOrientationButtonForCurrentPage = false
    private val videoDimensionsMap = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Int>>()
    private val probingVideoPaths = java.util.Collections.synchronizedSet(HashSet<String>())
    private var isSpeedingUp = false
    private var fixedPlaybackSpeed = 1.0f
    private var currentHoldSpeed = 2.0f
    private var sourceRect: Rect? = null
    private var initialMediaId: String? = null
    private var sourceCornerRadiusPx: Float = 0f
    private var initialMediaAspect: Float = 0f
    private var isClosing = false
    private var activeHeroAnimator: ValueAnimator? = null
    private var cancelBehindAnimator: ValueAnimator? = null
    private var hiddenSourceMediaId: String? = null

    private var prevActivityRef: java.lang.ref.WeakReference<android.app.Activity>? = null
    private var prevContentRef: java.lang.ref.WeakReference<View>? = null
    private var prevDecorOriginalBg: android.graphics.drawable.Drawable? = null
    private var prevOriginalOutlineProvider: ViewOutlineProvider? = null
    private var prevOriginalClipToOutline: Boolean = false
    private var prevCornerRadiusPx: Float = 0f
    private var currentBehindDepth: Float = 0f
    private var isBehindPrepared: Boolean = false

    private val prevRoundedOutlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            if (prevCornerRadiusPx <= 0.5f) {
                outline.setRect(0, 0, view.width, view.height)
            } else {
                outline.setRoundRect(0, 0, view.width, view.height, prevCornerRadiusPx)
            }
        }
    }

    private val heroClipLocalRect = RectF()
    private var heroClipLocalRadius = 0f
    private var isHeroClipping = false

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

    private val heroEnterInterpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
    private val heroExitInterpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
    private val emphasizedDecelerate = PathInterpolator(0.05f, 0.7f, 0.1f, 1.0f)
    private val emphasizedAccelerate = PathInterpolator(0.3f, 0.0f, 0.8f, 0.15f)
    private val fastOutSlowIn = FastOutSlowInInterpolator()

    private val islandHideRunnable = Runnable { hideIslandBadge() }

    private val pendingLiveSeekRunnable = Runnable {
        if (!isScrubbing || !isCurrentVideo || isFinishing || isDestroyed) return@Runnable
        val player = currentPlayer ?: return@Runnable
        val target = pendingLiveSeekTargetMs
        if (target < 0L || player.playbackState == Player.STATE_IDLE) return@Runnable
        if (kotlin.math.abs(target - lastLiveSeekTargetMs) < 80L) return@Runnable
        lastLiveSeekTimeMs = SystemClock.elapsedRealtime()
        lastLiveSeekTargetMs = target
        pendingSeekGuardTargetMs = target
        pendingSeekGuardUntilElapsedMs = lastLiveSeekTimeMs + 350L
        try {
            player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
            player.seekTo(target)
        } catch (_: Throwable) {}
    }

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
                    val removedIndices = ArrayList<Int>()
                    for (i in list.indices.reversed()) {
                        val entryId = list[i].messageId
                        if (entryId == deletedId || entryId?.startsWith("${deletedId}_item_") == true) {
                            list.removeAt(i)
                            removedIndices.add(i)
                        }
                    }
                    if (removedIndices.isNotEmpty()) {
                        if (list.isEmpty()) {
                            showIslandBadge("Медиафайл удален")
                            finish()
                        } else {
                            sharedMediaList = list
                            adapter?.updateItems(list, removedIndices)
                            val targetPos = viewPager.currentItem.coerceIn(0, list.size - 1)
                            if (viewPager.currentItem != targetPos) {
                                viewPager.setCurrentItem(targetPos, false)
                            } else {
                                updateUIForPage(targetPos)
                                scheduleActivateVideo(immediate = true)
                            }
                            showIslandBadge("Медиафайл удален")
                        }
                    }
                }
            }
        }
    }

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_PLAY_PAUSE -> togglePlayPause()
                ACTION_PIP_REWIND -> seekRelative(-10_000L)
                ACTION_PIP_FORWARD -> seekRelative(10_000L)
            }
        }
    }

    private val updateProgressRunnable = object : Runnable {
        override fun run() {
            if (!isScrubbing && !wavyProgressIndicator.isScrubbing) {
                val player = currentPlayer
                if (player != null) {
                    val isPlaying = player.isPlaying
                    val total = player.duration.coerceAtLeast(1L)
                    val guardTarget = pendingSeekGuardTargetMs
                    val useGuard = guardTarget >= 0L && SystemClock.elapsedRealtime() < pendingSeekGuardUntilElapsedMs
                    val current = if (useGuard) {
                        guardTarget.coerceIn(0L, total)
                    } else {
                        if (guardTarget >= 0L) pendingSeekGuardTargetMs = -1L
                        player.currentPosition.coerceIn(0L, total)
                    }
                    val prog = (current.toFloat() / total).coerceIn(0f, 1f)

                    wavyProgressIndicator.setProgress(prog)
                    wavyProgressIndicator.isPlaying = isPlaying

                    val intProgress = ((current * 1000) / total).toInt().coerceIn(0, 1000)
                    navBarProgressBar.progress = intProgress

                    updateDurationText(current, total)
                } else if (isCurrentExternalWeb && externalDurationMs > 0L) {
                    val total = externalDurationMs.coerceAtLeast(1L)
                    val current = externalPositionMs.coerceIn(0L, total)
                    val prog = (current.toFloat() / total).coerceIn(0f, 1f)
                    wavyProgressIndicator.setProgress(prog)
                    wavyProgressIndicator.isPlaying = externalIsPlaying
                    navBarProgressBar.progress = (prog * 1000).toInt().coerceIn(0, 1000)
                    updateDurationText(current, total)
                }
            }
            if (isCurrentVideo) {
                handler.postDelayed(this, if (areControlsVisible) 50L else 150L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)

        sourceRect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RECT, Rect::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RECT)
        }
        initialMediaId = intent.getStringExtra(EXTRA_MEDIA_ID)
        sourceCornerRadiusPx = intent.getFloatExtra(EXTRA_CORNER_RADIUS_PX, 16f * resources.displayMetrics.density)
        initialMediaAspect = intent.getFloatExtra(EXTRA_MEDIA_ASPECT, 0f)

        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.setFormat(PixelFormat.TRANSLUCENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try { setTranslucent(true) } catch (_: Throwable) {}
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_media_player)

        if (savedInstanceState != null) {
            sharedStartIndex = savedInstanceState.getInt("KEY_SAVED_POSITION", sharedStartIndex)
        }

        if (sharedMediaList.isNullOrEmpty()) {
            val extUrl = intent.getStringExtra(EXTRA_EXTERNAL_VIDEO_URL)
            if (!extUrl.isNullOrBlank()) {
                val extTitle = intent.getStringExtra(EXTRA_EXTERNAL_VIDEO_TITLE)
                    ?: ExternalVideoSupport.platformDisplayName(extUrl)
                val msg = ChatMessage(
                    extTitle,
                    "",
                    ExternalVideoSupport.platformDisplayName(extUrl),
                    false,
                    null,
                    System.currentTimeMillis(),
                    extUrl,
                    "ext_video_${extUrl.hashCode()}"
                ).apply {
                    messageType = ChatMessage.MessageType.VIDEO
                }
                setSharedMediaList(listOf(msg), 0)
            }
        }
        mySessionId = if (intent.hasExtra(EXTRA_SESSION_ID)) {
            intent.getLongExtra(EXTRA_SESSION_ID, activeSessionId)
        } else {
            activeSessionId
        }

        val filter = IntentFilter().apply {
            addAction("com.messenger.prime.CHAT_DELETED")
            addAction("com.messenger.prime.MSG_DELETED")
        }
        ContextCompat.registerReceiver(this, deletionReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        val pipFilter = IntentFilter().apply {
            addAction(ACTION_PIP_PLAY_PAUSE)
            addAction(ACTION_PIP_REWIND)
            addAction(ACTION_PIP_FORWARD)
        }
        ContextCompat.registerReceiver(this, pipActionReceiver, pipFilter, ContextCompat.RECEIVER_NOT_EXPORTED)

        initViews()
        setupInsets()

        val list = sharedMediaList ?: emptyList()
        if (list.isEmpty()) {
            PrimeNotification.show(this, "Нет медиафайлов")
            finish()
            return
        }

        val initialPos = sharedStartIndex.coerceIn(0, list.size - 1)
        adapter = MediaPagerAdapter(list)
        viewPager.adapter = adapter
        viewPager.offscreenPageLimit = 1
        viewPager.setPageTransformer(MarginPageTransformer((16f * resources.displayMetrics.density).toInt()))
        viewPager.setCurrentItem(initialPos, false)

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrollStateChanged(state: Int) {
                currentPagerScrollState = state
                when (state) {
                    ViewPager2.SCROLL_STATE_IDLE -> {
                        if (pendingBlurredBgPath != null && pendingBlurredBgPath != currentBlurredBgPath) {
                            handler.removeCallbacks(blurredBgRunnable)
                            loadBlurredBackgroundNow(pendingBlurredBgPath)
                        }
                        if (isCurrentVideo && !isCurrentExternalWeb && sharedPlayerBoundPos != viewPager.currentItem) {
                            scheduleActivateVideo(immediate = true)
                        }
                    }
                    ViewPager2.SCROLL_STATE_DRAGGING -> {
                        handler.removeCallbacks(activateVideoRunnable)
                    }
                }
            }

            override fun onPageSelected(position: Int) {
                handler.removeCallbacks(resetDoubleTapSeekRunnable)
                lastDoubleTapSeekDir = 0
                accumulatedDoubleTapSeekSec = 0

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
                scheduleActivateVideo(immediate = currentPagerScrollState == ViewPager2.SCROLL_STATE_IDLE)
            }
        })

        setupListeners()
        suppressInitialChromeShow = sourceRect != null && savedInstanceState == null
        updateUIForPage(initialPos)
        suppressInitialChromeShow = false
        scheduleActivateVideo(immediate = true)

        if (sourceRect != null && savedInstanceState == null) {
            vMediaBackdrop.alpha = 0f
            ivBlurredBackground.alpha = 0f
            topOverlay.animate().cancel()
            bottomOverlay.animate().cancel()
            btnPlayPause.animate().cancel()
            btnFullscreenTop.animate().cancel()
            blurMediaCounterBadge?.animate()?.cancel()
            topOverlay.alpha = 0f
            bottomOverlay.alpha = 0f
            btnPlayPause.alpha = 0f
            if (btnFullscreenTop.visibility == View.VISIBLE) {
                btnFullscreenTop.alpha = 0f
            }
            blurMediaCounterBadge?.alpha = 0f
            viewPager.alpha = 0f

            viewPager.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (viewPager.viewTreeObserver.isAlive) {
                        viewPager.viewTreeObserver.removeOnPreDrawListener(this)
                    }
                    if (!isFinishing && !isDestroyed) {
                        startEnterAnimation()
                    }
                    return true
                }
            })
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
        restoreHiddenSourceView()
        restoreBehindActivity()
        super.finish()
        if (sourceRect != null || isClosing) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
        } else {
            PrimeTransitions.applyCloseTransition(this)
        }
    }

    private fun prepareBehindActivity() {
        if (isBehindPrepared || PrimeTransitions.isEmbedded(this)) return
        val prev = PrimeApplication.getPreviousActivity(this) ?: return
        if (prev.isFinishing || prev.isDestroyed) return
        val content = prev.findViewById<View>(android.R.id.content) ?: return

        isBehindPrepared = true
        prevActivityRef = java.lang.ref.WeakReference(prev)
        prevContentRef = java.lang.ref.WeakReference(content)
        val existingBg = prev.window.decorView.background
        prevDecorOriginalBg = if (existingBg is ColorDrawable) {
            ColorDrawable(existingBg.color)
        } else {
            existingBg
        }
        prevOriginalOutlineProvider = content.outlineProvider
        prevOriginalClipToOutline = content.clipToOutline

        // Assign a fresh ColorDrawable instead of setBackgroundColor(), which mutates
        // an existing ColorDrawable in-place (turning ChatPersonActivity's TRANSPARENT
        // decorView background permanently into opaque #090C12!).
        prev.window.decorView.background = ColorDrawable(Color.parseColor("#090C12"))
        if (content.width > 0 && content.height > 0) {
            content.pivotX = content.width * 0.5f
            content.pivotY = content.height * 0.5f
        }
        content.setLayerType(View.LAYER_TYPE_HARDWARE, null)
    }

    private fun applyBehindActivityDepth(depth: Float) {
        val d = depth.coerceIn(0f, 1f)
        currentBehindDepth = d
        val content = prevContentRef?.get() ?: return
        if (content.width > 0 && content.height > 0) {
            content.pivotX = content.width * 0.5f
            content.pivotY = content.height * 0.5f
        }
        val scale = lerp(1.0f, 0.935f, d)
        content.scaleX = scale
        content.scaleY = scale
        content.alpha = lerp(1.0f, 0.88f, d)
        prevCornerRadiusPx = 22f * resources.displayMetrics.density * d
        if (prevCornerRadiusPx > 0.5f) {
            if (content.outlineProvider !== prevRoundedOutlineProvider) {
                content.outlineProvider = prevRoundedOutlineProvider
            }
            if (!content.clipToOutline) {
                content.clipToOutline = true
            }
            content.invalidateOutline()
        } else if (content.clipToOutline != prevOriginalClipToOutline) {
            content.outlineProvider = prevOriginalOutlineProvider
            content.clipToOutline = prevOriginalClipToOutline
        }
    }

    private fun setBehindActivityLayerHardware(enabled: Boolean) {
        val content = prevContentRef?.get() ?: return
        val targetLayer = if (enabled) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE
        if (content.layerType != targetLayer) {
            content.setLayerType(targetLayer, null)
        }
    }

    private fun restoreBehindActivity() {
        cancelBehindAnimator?.cancel()
        cancelBehindAnimator = null
        if (!isBehindPrepared) return
        isBehindPrepared = false
        currentBehindDepth = 0f
        prevCornerRadiusPx = 0f

        val content = prevContentRef?.get()
        if (content != null) {
            content.scaleX = 1f
            content.scaleY = 1f
            content.alpha = 1f
            content.outlineProvider = prevOriginalOutlineProvider
            content.clipToOutline = prevOriginalClipToOutline
            content.setLayerType(View.LAYER_TYPE_NONE, null)
        }
        val prev = prevActivityRef?.get()
        if (prev != null && !prev.isDestroyed) {
            val restoreBg = prevDecorOriginalBg
                ?: if (prev.window.decorView.getTag(R.id.tag_opaque_enforced) == "translucent_ok") {
                    ColorDrawable(Color.TRANSPARENT)
                } else {
                    null
                }
            prev.window.decorView.background = restoreBg
        }
        prevActivityRef = null
        prevContentRef = null
        prevDecorOriginalBg = null
        prevOriginalOutlineProvider = null
    }

    private fun restoreHiddenSourceView() {
        val id = hiddenSourceMediaId ?: return
        hiddenSourceMediaId = null
        heroSourceLookupRef?.get()?.setHeroSourceVisible(id, true)
    }

    private fun setHiddenSourceView(mediaId: String?) {
        if (hiddenSourceMediaId == mediaId) return
        restoreHiddenSourceView()
        if (mediaId != null) {
            hiddenSourceMediaId = mediaId
            heroSourceLookupRef?.get()?.setHeroSourceVisible(mediaId, false)
        }
    }

    private fun resolveCurrentMediaAspect(fallbackAspect: Float): Float {
        val recyclerView = viewPager.getChildAt(0) as? RecyclerView
        val holder = recyclerView?.findViewHolderForAdapterPosition(viewPager.currentItem) as? MediaViewHolder
        if (holder != null) {
            if (holder.playerView.visibility == View.VISIBLE) {
                if (holder.playerView.resizeMode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
                    val vpW = viewPager.width.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.widthPixels.toFloat()
                    val vpH = viewPager.height.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.heightPixels.toFloat()
                    if (vpW > 0f && vpH > 0f) {
                        return (vpW / vpH).coerceIn(0.2f, 5.0f)
                    }
                }
                val vs = holder.player?.videoSize
                if (vs != null && vs.width > 0 && vs.height > 0) {
                    val ratio = if (vs.pixelWidthHeightRatio > 0f) vs.pixelWidthHeightRatio else 1f
                    return ((vs.width.toFloat() * ratio) / vs.height.toFloat()).coerceIn(0.2f, 5.0f)
                }
            }
            if (holder.imageView.visibility == View.VISIBLE) {
                val drawable = holder.imageView.drawable
                if (drawable != null && drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0) {
                    return (drawable.intrinsicWidth.toFloat() / drawable.intrinsicHeight.toFloat()).coerceIn(0.2f, 5.0f)
                }
            }
        }
        val currentItem = sharedMediaList?.getOrNull(viewPager.currentItem)
        if (currentItem != null) {
            if (currentItem.imageBitmap != null && currentItem.imageBitmap.width > 0 && currentItem.imageBitmap.height > 0) {
                return (currentItem.imageBitmap.width.toFloat() / currentItem.imageBitmap.height.toFloat()).coerceIn(0.2f, 5.0f)
            }
            val path = currentItem.imagePath
            if (!path.isNullOrEmpty()) {
                val isVid = currentItem.isVideo || currentItem.messageType == ChatMessage.MessageType.VIDEO
                val dims = ChatAdapter.getMediaDimensions(this, path, isVid)
                if (dims.size >= 2 && dims[0] > 0 && dims[1] > 0) {
                    return (dims[0].toFloat() / dims[1].toFloat()).coerceIn(0.2f, 5.0f)
                }
            }
            if (currentItem.messageId != null && currentItem.messageId == initialMediaId && initialMediaAspect > 0f) {
                return initialMediaAspect.coerceIn(0.2f, 5.0f)
            }
        }
        return fallbackAspect.coerceIn(0.2f, 5.0f)
    }

    private fun computeFittedMediaRect(vpW: Float, vpH: Float, mediaAspect: Float): RectF {
        val vpAspect = vpW / vpH.coerceAtLeast(1f)
        val fittedW: Float
        val fittedH: Float
        if (mediaAspect > vpAspect) {
            fittedW = vpW
            fittedH = vpW / mediaAspect
        } else {
            fittedH = vpH
            fittedW = vpH * mediaAspect
        }
        val left = (vpW - fittedW) * 0.5f
        val top = (vpH - fittedH) * 0.5f
        return RectF(left, top, left + fittedW, top + fittedH)
    }

    private fun toViewPagerLocalRect(screenRect: Rect): RectF {
        val parent = viewPager.parent as? View
        val originX: Int
        val originY: Int
        if (parent != null) {
            val pLoc = IntArray(2)
            parent.getLocationOnScreen(pLoc)
            originX = pLoc[0] + viewPager.left
            originY = pLoc[1] + viewPager.top
        } else {
            val vpLoc = IntArray(2)
            viewPager.getLocationOnScreen(vpLoc)
            originX = vpLoc[0]
            originY = vpLoc[1]
        }
        return RectF(
            (screenRect.left - originX).toFloat(),
            (screenRect.top - originY).toFloat(),
            (screenRect.right - originX).toFloat(),
            (screenRect.bottom - originY).toFloat()
        )
    }

    private fun updateHeroFrame(
        vpW: Float,
        vpH: Float,
        curScale: Float,
        curTx: Float,
        curTy: Float,
        screenBoxLeft: Float,
        screenBoxTop: Float,
        screenBoxRight: Float,
        screenBoxBottom: Float,
        screenRadiusPx: Float
    ) {
        val halfW = vpW * 0.5f
        val halfH = vpH * 0.5f
        val safeScale = curScale.coerceAtLeast(0.02f)

        viewPager.pivotX = halfW
        viewPager.pivotY = halfH
        viewPager.scaleX = curScale
        viewPager.scaleY = curScale
        viewPager.translationX = curTx
        viewPager.translationY = curTy

        heroClipLocalRect.set(
            halfW + (screenBoxLeft - halfW - curTx) / safeScale,
            halfH + (screenBoxTop - halfH - curTy) / safeScale,
            halfW + (screenBoxRight - halfW - curTx) / safeScale,
            halfH + (screenBoxBottom - halfH - curTy) / safeScale
        )
        heroClipLocalRadius = screenRadiusPx / safeScale
        isHeroClipping = true
        if (viewPager.outlineProvider !== heroOutlineProvider) {
            viewPager.outlineProvider = heroOutlineProvider
        }
        viewPager.clipToOutline = true
        viewPager.invalidateOutline()
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun startEnterAnimation() {
        val rect = sourceRect ?: return
        activeHeroAnimator?.cancel()

        val vpW = viewPager.width.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.widthPixels.toFloat()
        val vpH = viewPager.height.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.heightPixels.toFloat()

        val localRect = toViewPagerLocalRect(rect)
        val thumbAspect = (localRect.width() / localRect.height().coerceAtLeast(1f)).coerceIn(0.2f, 5.0f)
        val mediaAspect = resolveCurrentMediaAspect(thumbAspect)
        val fittedRect = computeFittedMediaRect(vpW, vpH, mediaAspect)

        val thumbScale = maxOf(
            localRect.width() / fittedRect.width().coerceAtLeast(1f),
            localRect.height() / fittedRect.height().coerceAtLeast(1f)
        ).coerceIn(0.05f, 2.5f)
        val thumbTx = localRect.centerX() - vpW * 0.5f
        val thumbTy = localRect.centerY() - vpH * 0.5f

        setHiddenSourceView(initialMediaId ?: sharedMediaList?.getOrNull(viewPager.currentItem)?.messageId)
        prepareBehindActivity()
        applyBehindActivityDepth(0f)

        viewPager.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        viewPager.alpha = 1f
        vMediaBackdrop.alpha = 0f
        ivBlurredBackground.alpha = 0f
        topOverlay.animate().cancel()
        bottomOverlay.animate().cancel()
        btnPlayPause.animate().cancel()
        topOverlay.alpha = 0f
        topOverlay.translationY = -18f
        bottomOverlay.alpha = 0f
        bottomOverlay.translationY = 18f
        if (btnPlayPause.visibility == View.VISIBLE) {
            btnPlayPause.alpha = 0f
            btnPlayPause.scaleX = 0.8f
            btnPlayPause.scaleY = 0.8f
        }
        if (btnFullscreenTop.visibility == View.VISIBLE) {
            btnFullscreenTop.animate().cancel()
            btnFullscreenTop.alpha = 0f
            btnFullscreenTop.scaleX = 0.8f
            btnFullscreenTop.scaleY = 0.8f
        }

        updateHeroFrame(
            vpW, vpH,
            thumbScale, thumbTx, thumbTy,
            localRect.left, localRect.top, localRect.right, localRect.bottom,
            sourceCornerRadiusPx
        )

        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 340L
            interpolator = heroEnterInterpolator
            addUpdateListener { va ->
                if (isClosing) return@addUpdateListener
                val t = va.animatedValue as Float
                val curScale = lerp(thumbScale, 1f, t)
                val curTx = lerp(thumbTx, 0f, t)
                val curTy = lerp(thumbTy, 0f, t)
                updateHeroFrame(
                    vpW, vpH,
                    curScale, curTx, curTy,
                    lerp(localRect.left, fittedRect.left, t),
                    lerp(localRect.top, fittedRect.top, t),
                    lerp(localRect.right, fittedRect.right, t),
                    lerp(localRect.bottom, fittedRect.bottom, t),
                    lerp(sourceCornerRadiusPx, 0f, t)
                )
                vMediaBackdrop.alpha = t
                ivBlurredBackground.alpha = 0.42f * t
                applyBehindActivityDepth(t)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    activeHeroAnimator = null
                    if (isClosing) return
                    isHeroClipping = false
                    viewPager.clipToOutline = false
                    viewPager.outlineProvider = ViewOutlineProvider.BACKGROUND
                    viewPager.scaleX = 1f
                    viewPager.scaleY = 1f
                    viewPager.translationX = 0f
                    viewPager.translationY = 0f
                    viewPager.setLayerType(View.LAYER_TYPE_NONE, null)
                    vMediaBackdrop.alpha = 1f
                    ivBlurredBackground.alpha = 0.42f
                    applyBehindActivityDepth(1f)
                    setBehindActivityLayerHardware(false)
                    restoreHiddenSourceView()
                    updatePictureInPictureParams()
                }
            })
        }
        activeHeroAnimator = anim
        anim.start()

        val chromeDelay = 80L
        topOverlay.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(240)
            .setStartDelay(chromeDelay)
            .setInterpolator(heroEnterInterpolator)
            .start()

        if (bottomOverlay.visibility == View.VISIBLE) {
            bottomOverlay.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(240)
                .setStartDelay(chromeDelay)
                .setInterpolator(heroEnterInterpolator)
                .start()
        }

        if (isCurrentVideo && btnPlayPause.visibility == View.VISIBLE) {
            btnPlayPause.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(240)
                .setStartDelay(chromeDelay)
                .setInterpolator(heroEnterInterpolator)
                .start()
        }

        if (isCurrentVideo && btnFullscreenTop.visibility == View.VISIBLE) {
            btnFullscreenTop.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(240)
                .setStartDelay(chromeDelay)
                .setInterpolator(heroEnterInterpolator)
                .start()
        }

        if (blurMediaCounterBadge?.visibility == View.VISIBLE) {
            blurMediaCounterBadge?.animate()?.cancel()
            blurMediaCounterBadge?.alpha = 0f
            blurMediaCounterBadge?.animate()
                ?.alpha(1f)
                ?.setDuration(240)
                ?.setStartDelay(chromeDelay)
                ?.setInterpolator(heroEnterInterpolator)
                ?.start()
        }

        if (areControlsVisible && isCurrentVideo && !isCurrentExternalWeb) {
            handler.removeCallbacks(autoHideControlsRunnable)
            handler.postDelayed(autoHideControlsRunnable, 2800L)
        }
    }

    private fun startExitAnimation() {
        if (isClosing) return
        isClosing = true
        updatePictureInPictureParams()
        activeHeroAnimator?.cancel()
        cancelBehindAnimator?.cancel()
        cancelBehindAnimator = null
        handler.removeCallbacks(autoHideControlsRunnable)

        val recyclerView = viewPager.getChildAt(0) as? RecyclerView
        val holder = recyclerView?.findViewHolderForAdapterPosition(viewPager.currentItem) as? MediaViewHolder
        if (holder != null && holder.scaleFactor > 1.02f) {
            holder.resetViewZoom()
        }

        prepareBehindActivity()
        setBehindActivityLayerHardware(true)
        viewPager.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        topOverlay.animate().cancel()
        topOverlay.animate()
            .alpha(0f)
            .translationY(-20f)
            .setDuration(160)
            .setInterpolator(heroExitInterpolator)
            .start()

        bottomOverlay.animate().cancel()
        bottomOverlay.animate()
            .alpha(0f)
            .translationY(20f)
            .setDuration(160)
            .setInterpolator(heroExitInterpolator)
            .start()

        if (btnPlayPause.visibility == View.VISIBLE) {
            btnPlayPause.animate().cancel()
            btnPlayPause.animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setDuration(150).start()
        }
        if (btnFullscreenTop.visibility == View.VISIBLE) {
            btnFullscreenTop.animate().cancel()
            btnFullscreenTop.animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setDuration(150).start()
        }
        if (blurMediaCounterBadge?.visibility == View.VISIBLE) {
            blurMediaCounterBadge?.animate()?.cancel()
            blurMediaCounterBadge?.animate()?.alpha(0f)?.setDuration(150)?.start()
        }

        val currentItem = sharedMediaList?.getOrNull(viewPager.currentItem)
        val currentMediaId = currentItem?.messageId
        val lookup = heroSourceLookupRef?.get()
        val liveHeroTarget = if (!currentMediaId.isNullOrEmpty()) lookup?.findHeroTarget(currentMediaId) else null

        val targetRect: Rect?
        val targetRadiusPx: Float
        val targetHideId: String?

        if (liveHeroTarget != null) {
            targetRect = liveHeroTarget.rect
            targetRadiusPx = liveHeroTarget.cornerRadiusPx
            targetHideId = currentMediaId
        } else if (sourceRect != null && (currentMediaId == null || currentMediaId == initialMediaId)) {
            targetRect = sourceRect
            targetRadiusPx = sourceCornerRadiusPx
            targetHideId = initialMediaId
        } else {
            targetRect = null
            targetRadiusPx = 0f
            targetHideId = null
        }

        val vpW = viewPager.width.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.widthPixels.toFloat()
        val vpH = viewPager.height.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.heightPixels.toFloat()

        viewPager.pivotX = vpW * 0.5f
        viewPager.pivotY = vpH * 0.5f

        val startScale = viewPager.scaleX
        val startTx = viewPager.translationX
        val startTy = viewPager.translationY
        val startBackdropAlpha = vMediaBackdrop.alpha
        val startBlurAlpha = ivBlurredBackground.alpha
        val startBehindDepth = currentBehindDepth

        if (targetRect != null && targetRect.width() > 0 && targetRect.height() > 0) {
            val localRect = toViewPagerLocalRect(targetRect)
            val thumbAspect = (localRect.width() / localRect.height().coerceAtLeast(1f)).coerceIn(0.2f, 5.0f)
            val mediaAspect = resolveCurrentMediaAspect(thumbAspect)
            val fittedRect = computeFittedMediaRect(vpW, vpH, mediaAspect)

            val endScale = maxOf(
                localRect.width() / fittedRect.width().coerceAtLeast(1f),
                localRect.height() / fittedRect.height().coerceAtLeast(1f)
            ).coerceIn(0.05f, 2.5f)
            val endTx = localRect.centerX() - vpW * 0.5f
            val endTy = localRect.centerY() - vpH * 0.5f

            val halfW = vpW * 0.5f
            val halfH = vpH * 0.5f
            val startBoxLeft = halfW + startTx + (fittedRect.left - halfW) * startScale
            val startBoxTop = halfH + startTy + (fittedRect.top - halfH) * startScale
            val startBoxRight = halfW + startTx + (fittedRect.right - halfW) * startScale
            val startBoxBottom = halfH + startTy + (fittedRect.bottom - halfH) * startScale

            setHiddenSourceView(targetHideId)
            viewPager.alpha = 1f

            val exitAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 300L
                interpolator = heroExitInterpolator
                addUpdateListener { va ->
                    val t = va.animatedValue as Float
                    val curScale = lerp(startScale, endScale, t)
                    val curTx = lerp(startTx, endTx, t)
                    val curTy = lerp(startTy, endTy, t)
                    updateHeroFrame(
                        vpW, vpH,
                        curScale, curTx, curTy,
                        lerp(startBoxLeft, localRect.left, t),
                        lerp(startBoxTop, localRect.top, t),
                        lerp(startBoxRight, localRect.right, t),
                        lerp(startBoxBottom, localRect.bottom, t),
                        lerp(0f, targetRadiusPx, t)
                    )
                    val fade = 1f - t
                    vMediaBackdrop.alpha = startBackdropAlpha * fade
                    ivBlurredBackground.alpha = startBlurAlpha * fade
                    applyBehindActivityDepth(lerp(startBehindDepth, 0f, t))
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        activeHeroAnimator = null
                        viewPager.setLayerType(View.LAYER_TYPE_NONE, null)
                        restoreHiddenSourceView()
                        restoreBehindActivity()
                        finish()
                    }
                })
            }
            activeHeroAnimator = exitAnim
            exitAnim.start()
        } else {
            val endTy = if (Math.abs(startTy) > 12f) startTy + Math.signum(startTy) * (vpH * 0.14f) else vpH * 0.08f
            val startAlpha = viewPager.alpha
            val exitAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 240L
                interpolator = heroExitInterpolator
                addUpdateListener { va ->
                    val t = va.animatedValue as Float
                    val fade = 1f - t
                    val s = lerp(startScale, startScale * 0.88f, t)
                    viewPager.scaleX = s
                    viewPager.scaleY = s
                    viewPager.translationX = lerp(startTx, 0f, t)
                    viewPager.translationY = lerp(startTy, endTy, t)
                    viewPager.alpha = startAlpha * fade
                    vMediaBackdrop.alpha = startBackdropAlpha * fade
                    ivBlurredBackground.alpha = startBlurAlpha * fade
                    applyBehindActivityDepth(lerp(startBehindDepth, 0f, t))
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        activeHeroAnimator = null
                        viewPager.setLayerType(View.LAYER_TYPE_NONE, null)
                        restoreHiddenSourceView()
                        restoreBehindActivity()
                        finish()
                    }
                })
            }
            activeHeroAnimator = exitAnim
            exitAnim.start()
        }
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
        pbMediaBuffering = findViewById(R.id.pbMediaBuffering)
        btnFullscreen = findViewById(R.id.btnFullscreen)
        btnFullscreenTop = findViewById(R.id.btnFullscreenTop)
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
        isDurationPairMode = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            .getBoolean("media_player_duration_pair_mode", false)
        isLandscapeMode = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        applyTabletTouchTargets()
    }

    private fun applyTabletTouchTargets() {
        val minTargetPx = if (resources.configuration.screenWidthDp >= 600) {
            (48 * resources.displayMetrics.density).toInt()
        } else {
            (44 * resources.displayMetrics.density).toInt()
        }
        listOf(btnBack, btnMoreMenu, btnFullscreen).forEach { btn ->
            val lp = btn.layoutParams ?: return@forEach
            if (lp.width != minTargetPx || lp.height != minTargetPx) {
                lp.width = minTargetPx
                lp.height = minTargetPx
                btn.layoutParams = lp
            }
        }
        val topBtnPx = if (resources.configuration.screenWidthDp >= 600) {
            (46 * resources.displayMetrics.density).toInt()
        } else {
            (40 * resources.displayMetrics.density).toInt()
        }
        btnFullscreenTop.layoutParams?.let { lp ->
            if (lp.width != topBtnPx || lp.height != topBtnPx) {
                lp.width = topBtnPx
                lp.height = topBtnPx
                btnFullscreenTop.layoutParams = lp
            }
        }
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
        val initialTopPad = fallbackTop + (4 * density).toInt()
        if (topOverlay.paddingTop != initialTopPad) {
            topOverlay.setPadding(
                topOverlay.paddingLeft,
                initialTopPad,
                topOverlay.paddingRight,
                topOverlay.paddingBottom
            )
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
            val targetTop = safeTop + (4 * density).toInt()
            if (view.paddingTop != targetTop) {
                view.setPadding(view.paddingLeft, targetTop, view.paddingRight, view.paddingBottom)
            }
            windowInsets
        }

        ViewCompat.setOnApplyWindowInsetsListener(bottomOverlay) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val targetBottom = insets.bottom + (8 * density).toInt()
            if (view.paddingBottom != targetBottom) {
                view.setPadding(view.paddingLeft, view.paddingTop, view.paddingRight, targetBottom)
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
        val rawBg = window.decorView.background
        val windowBg = if (rawBg != null && (rawBg !is ColorDrawable || Color.alpha(rawBg.color) >= 255)) {
            rawBg
        } else {
            ColorDrawable(Color.parseColor("#090C12"))
        }
        val overlayColor = Color.parseColor("#780B0F17")

        val speedBlur = findViewById<BlurView>(R.id.blurSpeedIndicator)
        val counterBlur = findViewById<BlurView>(R.id.blurMediaCounterBadge)

        speedBlur?.setupBlur(rootView, 16f, overlayColor, windowBg)
        counterBlur?.setupBlur(rootView, 16f, overlayColor, windowBg)
    }

    private fun setupListeners() {
        btnBack.setOnClickListener { startExitAnimation() }

        btnPlayPause.setOnClickListener {
            togglePlayPause()
        }

        val onRotateButtonClick = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            val currentlyLandscape = isLandscapeMode || resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            if (currentlyLandscape) {
                enteredLandscapeViaButton = false
                setLandscapeOrientation(false, showBadge = true)
            } else {
                enteredLandscapeViaButton = true
                lockedPortraitAfterButtonExit = false
                setLandscapeOrientation(true, showBadge = true)
            }
            showControls()
        }
        btnFullscreen.setOnClickListener(onRotateButtonClick)
        btnFullscreenTop.setOnClickListener(onRotateButtonClick)

        btnMoreMenu.setOnClickListener {
            showMultifunctionalMenu()
        }

        tvDuration.setOnClickListener {
            it.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
            isDurationPairMode = !isDurationPairMode
            getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("media_player_duration_pair_mode", isDurationPairMode)
                .apply()
            val player = currentPlayer
            if (player != null) {
                val total = player.duration.coerceAtLeast(0L)
                val current = if (scrubTargetMs >= 0L) scrubTargetMs else player.currentPosition.coerceAtLeast(0L)
                updateDurationText(current, total)
            } else {
                val curList = sharedMediaList
                val pos = viewPager.currentItem
                val item = if (curList != null && pos in curList.indices) curList[pos] else null
                val rawDur = ChatAdapter.normalizeSingleDurationLabel(item?.videoDuration)
                tvDuration.text = if (isDurationPairMode) "0:00 / $rawDur" else rawDur
            }
            showControls()
        }

        wavyProgressIndicator.onScrubStateChangeListener = { scrubbing ->
            isScrubbing = scrubbing
            if (scrubbing) {
                handler.removeCallbacks(autoHideControlsRunnable)
                handler.removeCallbacks(updateProgressRunnable)
                handler.removeCallbacks(pendingLiveSeekRunnable)
                lastLiveSeekTimeMs = 0L
                lastLiveSeekTargetMs = -1L
                pendingLiveSeekTargetMs = -1L

                if (isCurrentVideo) {
                    val player = currentPlayer
                    wasPlayingBeforeScrub = player?.let { it.isPlaying || it.playWhenReady } == true
                    wavyProgressIndicator.isPlaying = wasPlayingBeforeScrub

                    val initialPosMs = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
                    scrubTargetMs = initialPosMs
                    val videoPath = getCurrentVideoPath()
                    if (!videoPath.isNullOrEmpty()) {
                        seedInitialScrubPreview(videoPath, initialPosMs)
                    }

                    cardScrubPreview.animate().cancel()
                    cardScrubPreview.visibility = View.VISIBLE
                    cardScrubPreview.alpha = 0f
                    cardScrubPreview.scaleX = 0.7f
                    cardScrubPreview.scaleY = 0.7f
                    cardScrubPreview.animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(180)
                        .setInterpolator(emphasizedDecelerate)
                        .start()
                }
            } else {
                handler.removeCallbacks(pendingLiveSeekRunnable)
                pendingLiveSeekTargetMs = -1L
                pendingScrubRequest.set(null)
                if (cardScrubPreview.visibility == View.VISIBLE) {
                    cardScrubPreview.animate().cancel()
                    cardScrubPreview.animate()
                        .alpha(0f)
                        .scaleX(0.7f)
                        .scaleY(0.7f)
                        .setDuration(160)
                        .setInterpolator(emphasizedAccelerate)
                        .withEndAction { cardScrubPreview.visibility = View.GONE }
                        .start()
                }

                val player = currentPlayer
                if (isCurrentVideo && player != null) {
                    val target = if (scrubTargetMs >= 0L) scrubTargetMs else player.currentPosition
                    scrubTargetMs = -1L
                    val total = player.duration.coerceAtLeast(1L)
                    val clampedTarget = target.coerceIn(0L, total)
                    pendingSeekGuardTargetMs = clampedTarget
                    pendingSeekGuardUntilElapsedMs = SystemClock.elapsedRealtime() + 450L

                    try {
                        if (player.playbackState == Player.STATE_IDLE) {
                            player.prepare()
                        }
                        player.setSeekParameters(SeekParameters.EXACT)
                        player.seekTo(clampedTarget)
                        if (wasPlayingBeforeScrub) {
                            player.playWhenReady = true
                            player.play()
                            btnPlayPause.setImageResource(R.drawable.ic_media_pause)
                        } else {
                            player.playWhenReady = false
                            btnPlayPause.setImageResource(R.drawable.ic_media_play)
                        }
                    } catch (_: Throwable) {}
                    lastLiveSeekTargetMs = -1L
                    val finalProg = (clampedTarget.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    wavyProgressIndicator.forceProgress(finalProg)
                    wavyProgressIndicator.isPlaying = wasPlayingBeforeScrub
                    navBarProgressBar.progress = (finalProg * 1000).toInt().coerceIn(0, 1000)
                    updateDurationText(clampedTarget, total)
                } else if (isCurrentExternalWeb && externalDurationMs > 0L && scrubTargetMs >= 0L) {
                    val clampedTarget = scrubTargetMs.coerceIn(0L, externalDurationMs)
                    scrubTargetMs = -1L
                    lastLiveSeekTargetMs = -1L
                    externalPositionMs = clampedTarget
                    evaluateActiveExternalJs("seekToMs($clampedTarget)")
                    val finalProg = (clampedTarget.toFloat() / externalDurationMs.toFloat()).coerceIn(0f, 1f)
                    wavyProgressIndicator.forceProgress(finalProg)
                    navBarProgressBar.progress = (finalProg * 1000).toInt().coerceIn(0, 1000)
                    updateDurationText(clampedTarget, externalDurationMs)
                } else {
                    scrubTargetMs = -1L
                    lastLiveSeekTargetMs = -1L
                }
                showControls()
                handler.post(updateProgressRunnable)
            }
        }

        wavyProgressIndicator.onSeekListener = { prog ->
            val player = currentPlayer
            if (player != null && isCurrentVideo) {
                val total = player.duration.coerceAtLeast(1L)
                val targetMs = (prog * total.toFloat()).toLong().coerceIn(0L, total)
                scrubTargetMs = targetMs
                updateDurationText(targetMs, total)
                tvScrubTimeBadge.text = formatMs(targetMs)
                navBarProgressBar.progress = (prog * 1000).toInt()
                showControls()

                val now = SystemClock.elapsedRealtime()
                pendingLiveSeekTargetMs = targetMs
                if (player.playbackState != Player.STATE_IDLE &&
                    now - lastLiveSeekTimeMs >= 160L &&
                    (lastLiveSeekTargetMs < 0L || kotlin.math.abs(targetMs - lastLiveSeekTargetMs) >= 150L)
                ) {
                    handler.removeCallbacks(pendingLiveSeekRunnable)
                    lastLiveSeekTimeMs = now
                    lastLiveSeekTargetMs = targetMs
                    pendingSeekGuardTargetMs = targetMs
                    pendingSeekGuardUntilElapsedMs = now + 350L
                    try {
                        player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                        player.seekTo(targetMs)
                    } catch (_: Throwable) {}
                } else {
                    handler.removeCallbacks(pendingLiveSeekRunnable)
                    handler.postDelayed(pendingLiveSeekRunnable, 140L)
                }

                val density = resources.displayMetrics.density
                val mediaRoot = findViewById<View>(R.id.mediaRoot) ?: bottomOverlay
                val rootW = mediaRoot.width.toFloat().takeIf { it > 0f }
                    ?: resources.displayMetrics.widthPixels.toFloat()
                val cardW = cardScrubPreview.width.toFloat().takeIf { it > 0f } ?: (112f * density)
                val seekBarW = wavyProgressIndicator.width.toFloat().coerceAtLeast(1f)
                val seekLoc = IntArray(2)
                val rootLoc = IntArray(2)
                wavyProgressIndicator.getLocationInWindow(seekLoc)
                mediaRoot.getLocationInWindow(rootLoc)
                val thumbWindowX = seekLoc[0] + (prog * seekBarW)
                val rootCenterWindowX = rootLoc[0] + (rootW / 2f)
                val rawX = thumbWindowX - rootCenterWindowX
                val maxOffset = ((rootW / 2f) - (cardW / 2f) - (16f * density)).coerceAtLeast(0f)
                val clampedX = rawX.coerceIn(-maxOffset, maxOffset)
                cardScrubPreview.translationX = clampedX

                val videoPath = getCurrentVideoPath()
                if (!videoPath.isNullOrEmpty()) {
                    requestScrubPreviewFrame(videoPath, targetMs)
                }
            } else if (isCurrentExternalWeb && externalDurationMs > 0L) {
                val targetMs = (prog * externalDurationMs.toFloat()).toLong().coerceIn(0L, externalDurationMs)
                scrubTargetMs = targetMs
                updateDurationText(targetMs, externalDurationMs)
                navBarProgressBar.progress = (prog * 1000).toInt()
                showControls()
            }
        }
    }

    private fun seekRelative(offsetMs: Long) {
        val player = currentPlayer
        if (player == null) {
            if (isCurrentExternalWeb) {
                evaluateActiveExternalJs("seekBySec(${offsetMs / 1000.0})")
                val text = if (offsetMs > 0) "+10 сек" else "-10 сек"
                showIslandBadge(text, 1200L)
                showControls()
            }
            return
        }
        val duration = player.duration.coerceAtLeast(1L)
        val basePos = if (pendingSeekGuardTargetMs >= 0L && SystemClock.elapsedRealtime() < pendingSeekGuardUntilElapsedMs) {
            pendingSeekGuardTargetMs
        } else {
            player.currentPosition
        }
        val newPos = (basePos + offsetMs).coerceIn(0L, duration)
        pendingSeekGuardTargetMs = newPos
        pendingSeekGuardUntilElapsedMs = SystemClock.elapsedRealtime() + 450L
        player.setSeekParameters(SeekParameters(50_000L, 50_000L))
        player.seekTo(newPos)
        val prog = (newPos.toFloat() / duration).coerceIn(0f, 1f)
        wavyProgressIndicator.forceProgress(prog)
        navBarProgressBar.progress = (prog * 1000).toInt().coerceIn(0, 1000)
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
        val path = item.imagePath.orEmpty()
        val isExternalHttp = ExternalVideoSupport.isHttpUrl(path)

        val isContactAvatarPreview = item.messageId?.contains("contact_avatar_preview") == true
        val isMyAvatarPreview = item.messageId?.contains("my_avatar_preview") == true
        val isAvatarPreview = isContactAvatarPreview || isMyAvatarPreview
                || item.text == "Аватар профиля"
                || item.time == "Это вы"
                || item.time == "Активный аватар"
                || item.time == "Аватар профиля"
                || item.time == "В прайме!"

        val popup = PrimePopupMenu.create(this, btnMoreMenu)

        if (isCurrentVideo) {
            val speedLabel = formatSpeedLabel(getFixedPlaybackSpeed())
            popup.addItem("Скорость ($speedLabel)", R.drawable.ic_clock) {
                showFixedSpeedMenu()
            }
        }

        if (isCurrentVideo && canUsePip()) {
            popup.addItem("Мини-проигрыватель", R.drawable.ic_video) {
                enterMediaPictureInPictureMode()
            }
        }

        if (isExternalHttp) {
            popup.addItem("Открыть в браузере", R.drawable.ic_globe) {
                AppBrowserManager.openUrl(this, path, forceBrowser = true)
            }
            popup.addItem("Копировать ссылку", R.drawable.ic_copy) {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("URL", path))
                showIslandBadge("Ссылка скопирована")
            }
            popup.addItem("Поделиться", R.drawable.ic_share) {
                try {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_TEXT, path)
                        type = "text/plain"
                    }
                    startActivity(Intent.createChooser(shareIntent, "Поделиться ссылкой"))
                } catch (_: Exception) {
                    showIslandBadge("Не удалось поделиться")
                }
            }
        } else {
            popup.addItem("Сохранить", R.drawable.ic_download) {
                saveCurrentMediaToGallery(item)
            }

            if (isAvatarPreview && !isContactAvatarPreview) {
                popup.addItem("Установить по умолчанию", R.drawable.ic_done) {
                    val avatarPath = item.imagePath ?: return@addItem
                    if (item.isOutgoing) {
                        AvatarHistoryManager.addMyAvatar(this, avatarPath)
                        sendBroadcast(Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(packageName))
                        showIslandBadge("Аватар установлен по умолчанию")
                        finish()
                    } else {
                        val sender = item.senderLogin ?: ""
                        AvatarHistoryManager.addContactAvatar(this, sender, avatarPath)
                        sendBroadcast(Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(packageName))
                        showIslandBadge("Аватар установлен по умолчанию")
                        finish()
                    }
                }
            }

            popup.addItem("Информация", R.drawable.ic_clock) {
                showMediaInfoDialog(item)
            }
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
            ioExecutor.execute {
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

        tvSenderName.animate().cancel()
        if (currentName != newSenderName && currentName.isNotEmpty()) {
            tvSenderName.animate()
                .translationY(24f)
                .alpha(0f)
                .setDuration(90)
                .withEndAction {
                    if (isFinishing || isDestroyed || viewPager.currentItem != position) return@withEndAction
                    tvSenderName.text = newSenderName
                    tvSenderName.translationY = -24f
                    tvSenderName.animate()
                        .translationY(0f)
                        .alpha(1f)
                        .setDuration(110)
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
        tvTimestamp.animate().cancel()
        if (currentTimeStr != timeStr && currentTimeStr.isNotEmpty()) {
            tvTimestamp.animate()
                .translationY(24f)
                .alpha(0f)
                .setDuration(90)
                .withEndAction {
                    if (isFinishing || isDestroyed || viewPager.currentItem != position) return@withEndAction
                    tvTimestamp.text = timeStr
                    tvTimestamp.translationY = -24f
                    tvTimestamp.animate()
                        .translationY(0f)
                        .alpha(1f)
                        .setDuration(110)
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
                val (avatarModel, avatarFile) = cachedParseAvatarModelAndFile(item.imagePath)
                val sigKey = ObjectKey(if (avatarFile != null && avatarFile.exists()) avatarFile.lastModified() else 0L)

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
            if (areControlsVisible && !suppressInitialChromeShow) {
                if (counterContainer.visibility != View.VISIBLE || counterContainer.alpha < 0.5f) {
                    counterBadge.text = badgeText
                    counterContainer.visibility = View.VISIBLE
                    counterContainer.translationY = 0f
                    counterContainer.alpha = 0f
                    counterContainer.animate().cancel()
                    counterContainer.animate()
                        .alpha(1f)
                        .setDuration(180)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                } else {
                    if (counterBadge is RollingDigitTextView) {
                        counterBadge.setRollingText(badgeText, animate = true)
                    } else {
                        counterBadge.animateSlideDownText(badgeText, 120L)
                    }
                }
            } else {
                counterBadge.text = badgeText
                counterContainer.visibility = if (suppressInitialChromeShow) View.VISIBLE else View.GONE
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
        val isRemoteUrl = ExternalVideoSupport.isHttpUrl(path)
        pendingBlurredBgPath = if (path.isNotEmpty() && !isRemoteUrl) path else null
        handler.removeCallbacks(blurredBgRunnable)
        if (pendingBlurredBgPath == null) {
            if (isRemoteUrl) {
                currentBlurredBgPath = null
                ivBlurredBackground.setImageDrawable(null)
            }
        } else if (suppressInitialChromeShow || currentBlurredBgPath == null || currentPagerScrollState == ViewPager2.SCROLL_STATE_IDLE) {
            loadBlurredBackgroundNow(pendingBlurredBgPath)
        } else {
            handler.postDelayed(blurredBgRunnable, 75L)
        }

        isCurrentVideo = item.isVideo || item.messageType == ChatMessage.MessageType.VIDEO
        isCurrentExternalWeb = isRemoteUrl && !ExternalVideoSupport.isDirectVideoStreamUrl(path)
        externalIsPlaying = false
        externalAssumePlaying = isCurrentExternalWeb
        externalHasJsBridge = false
        externalPositionMs = 0L
        externalDurationMs = 0L

        if (isSpeedingUp) {
            isSpeedingUp = false
            try {
                sharedPlayer?.playbackParameters = PlaybackParameters(getFixedPlaybackSpeed())
            } catch (_: Throwable) {}
            hideIslandBadge()
        }

        isScrubbing = false
        handler.removeCallbacks(pendingLiveSeekRunnable)
        handler.removeCallbacks(showBufferingRunnable)
        pbMediaBuffering.visibility = View.GONE
        pendingLiveSeekTargetMs = -1L
        lastLiveSeekTargetMs = -1L
        pendingSeekGuardTargetMs = -1L
        scrubTargetMs = -1L
        pendingScrubRequest.set(null)
        if (cardScrubPreview.visibility == View.VISIBLE) {
            cardScrubPreview.animate().cancel()
            cardScrubPreview.visibility = View.GONE
        }
        if (!isCurrentVideo || path != activeScrubVideoPath) {
            activeScrubVideoPath = if (isCurrentVideo) path else null
            ivScrubFramePreview.setImageDrawable(null)
        }

        if (isCurrentVideo) {
            if (isCurrentExternalWeb) {
                layoutSeekBarRow.visibility = if (externalDurationMs > 0L) View.VISIBLE else View.GONE
                btnPlayPause.visibility = View.GONE
                navBarProgressBar.visibility = View.GONE
                pauseAllPlayersExcept(position)
                currentPlayer = null
            } else {
                layoutSeekBarRow.visibility = View.VISIBLE
                btnPlayPause.visibility = if (areControlsVisible) View.VISIBLE else View.GONE
                btnPlayPause.setImageResource(R.drawable.ic_media_play)
                val initialDur = ChatAdapter.normalizeSingleDurationLabel(item.videoDuration)
                tvDuration.text = if (isDurationPairMode) "0:00 / $initialDur" else initialDur
                wavyProgressIndicator.forceProgress(0f)
                wavyProgressIndicator.isPlaying = false
                navBarProgressBar.progress = 0
                if (!areControlsVisible) {
                    navBarProgressBar.visibility = View.VISIBLE
                    navBarProgressBar.alpha = 0.65f
                }
                if (sharedPlayerBoundPos != position) {
                    pauseAllPlayersExcept(RecyclerView.NO_POSITION)
                }
            }
        } else {
            layoutSeekBarRow.visibility = View.GONE
            btnPlayPause.visibility = View.GONE
            navBarProgressBar.visibility = View.GONE
            pauseAllPlayersExcept(RecyclerView.NO_POSITION)
            currentPlayer = null
        }
        updateFullscreenOrientationButtonForCurrentPage()

        if (areControlsVisible && hasBottomContent() && (!isCurrentExternalWeb || tvCaption.visibility == View.VISIBLE || externalDurationMs > 0L)) {
            bottomOverlay.visibility = View.VISIBLE
            if (!suppressInitialChromeShow) {
                bottomOverlay.alpha = 1f
            }
        } else {
            bottomOverlay.visibility = View.GONE
        }

        handler.removeCallbacks(updateProgressRunnable)
        if (isCurrentVideo && isCurrentExternalWeb) {
            handler.post(updateProgressRunnable)
        }

        updatePictureInPictureParams()
        if (areControlsVisible && !suppressInitialChromeShow) {
            handler.removeCallbacks(autoHideControlsRunnable)
            if (isCurrentVideo && !isCurrentExternalWeb) {
                handler.postDelayed(autoHideControlsRunnable, 2500L)
            }
        }
    }

    private fun cachedParseAvatarModelAndFile(path: String?): Pair<Any?, File?> {
        if (path.isNullOrEmpty()) return Pair(null, null)
        mediaModelCache[path]?.let { return it }
        val parsed = parseAvatarModelAndFile(path)
        if (mediaModelCache.size > 200) {
            mediaModelCache.clear()
        }
        mediaModelCache[path] = parsed
        return parsed
    }

    private fun loadBlurredBackgroundNow(path: String?) {
        if (isFinishing || isDestroyed) return
        if (path.isNullOrEmpty()) {
            currentBlurredBgPath = null
            ivBlurredBackground.setImageDrawable(null)
            return
        }
        if (path == currentBlurredBgPath) return
        currentBlurredBgPath = path
        val model: Any = cachedParseAvatarModelAndFile(path).first ?: Uri.parse(path)
        // Always load a tiny single static bitmap frame so GIFs never run software blur per frame
        Glide.with(this)
            .asBitmap()
            .load(model)
            .override(96, 96)
            .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
            .apply(RequestOptions.bitmapTransform(FastBlurTransformation(12, 2)))
            .transition(BitmapTransitionOptions.withCrossFade(160))
            .into(ivBlurredBackground)
    }

    private fun saveCurrentVideoPosition() {
        val player = sharedPlayer ?: return
        val path = sharedPlayerBoundPath ?: return
        val dur = player.duration
        val pos = player.currentPosition
        if (dur > 2_000L && pos >= dur - 1_500L) {
            videoPlaybackPositions.remove(path)
        } else if (pos > 0L) {
            videoPlaybackPositions[path] = pos
        }
    }

    private fun ensureSharedPlayer(): ExoPlayer {
        sharedPlayer?.let { return it }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val renderersFactory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(800, 25_000, 250, 750)
            .setBackBuffer(3_000, true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        return ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setLoadControl(loadControl)
            .setSeekParameters(SeekParameters(50_000L, 50_000L))
            .build()
            .also { p ->
                p.repeatMode = Player.REPEAT_MODE_ONE
                p.addListener(object : Player.Listener {
                    override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                        val boundPath = sharedPlayerBoundPath ?: return
                        @Suppress("DEPRECATION")
                        val rotDeg = videoSize.unappliedRotationDegrees
                        val effective = computeEffectiveVideoDimensions(
                            videoSize.width,
                            videoSize.height,
                            rotDeg
                        ) ?: return
                        videoDimensionsMap[boundPath] = effective
                        ChatAdapter.cacheVideoDimensions(boundPath, effective.first, effective.second)
                        if (sharedPlayerBoundPos == viewPager.currentItem) {
                            updateFullscreenOrientationButtonForCurrentPage()
                            updatePictureInPictureParams()
                        }
                    }

                    override fun onRenderedFirstFrame() {
                        handler.removeCallbacks(showBufferingRunnable)
                        pbMediaBuffering.visibility = View.GONE
                        if (sharedPlayerBoundPos == viewPager.currentItem) {
                            val poster = sharedPlayerHolder?.imageView ?: return
                            if (poster.visibility == View.VISIBLE) {
                                poster.animate().cancel()
                                poster.animate()
                                    .alpha(0f)
                                    .setDuration(120L)
                                    .withEndAction {
                                        if (sharedPlayerHolder?.imageView === poster) {
                                            poster.visibility = View.GONE
                                            poster.alpha = 1f
                                        }
                                    }
                                    .start()
                            }
                        }
                    }

                    override fun onPositionDiscontinuity(
                        oldPosition: Player.PositionInfo,
                        newPosition: Player.PositionInfo,
                        reason: Int
                    ) {
                        if (reason == Player.DISCONTINUITY_REASON_SEEK && sharedPlayerBoundPos == viewPager.currentItem) {
                            pendingSeekGuardTargetMs = -1L
                        }
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        val isActivePage = sharedPlayerBoundPos != RecyclerView.NO_POSITION &&
                            sharedPlayerBoundPos == viewPager.currentItem &&
                            isCurrentVideo &&
                            !isFinishing &&
                            !isDestroyed
                        if (!isActivePage) {
                            if (isPlaying) {
                                try {
                                    p.playWhenReady = false
                                    p.pause()
                                } catch (_: Throwable) {}
                            }
                            return
                        }
                        if (!isScrubbing) {
                            wavyProgressIndicator.isPlaying = isPlaying
                            btnPlayPause.setImageResource(if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play)
                        }
                        updatePictureInPictureParams()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        val isActivePage = sharedPlayerBoundPos != RecyclerView.NO_POSITION &&
                            sharedPlayerBoundPos == viewPager.currentItem &&
                            isCurrentVideo &&
                            !isFinishing &&
                            !isDestroyed
                        if (!isActivePage) {
                            handler.removeCallbacks(showBufferingRunnable)
                            pbMediaBuffering.visibility = View.GONE
                            return
                        }
                        when (playbackState) {
                            Player.STATE_BUFFERING -> {
                                handler.removeCallbacks(showBufferingRunnable)
                                handler.postDelayed(showBufferingRunnable, 180L)
                            }
                            Player.STATE_READY -> {
                                handler.removeCallbacks(showBufferingRunnable)
                                pbMediaBuffering.visibility = View.GONE
                                updateDurationText(p.currentPosition, p.duration.coerceAtLeast(0L))
                            }
                            Player.STATE_ENDED, Player.STATE_IDLE -> {
                                handler.removeCallbacks(showBufferingRunnable)
                                pbMediaBuffering.visibility = View.GONE
                            }
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val path = sharedPlayerBoundPath
                        Log.e("MediaPlayer", "ExoPlayer error on pos $sharedPlayerBoundPos: ${error.message}", error)
                        handler.removeCallbacks(showBufferingRunnable)
                        pbMediaBuffering.visibility = View.GONE
                        val isActivePage = sharedPlayerBoundPos == viewPager.currentItem && isCurrentVideo
                        if (!sharedPlayerRecoveredOnce && !isClosing && isActivePage && path != null) {
                            sharedPlayerRecoveredOnce = true
                            val resumePos = if (scrubTargetMs >= 0L) scrubTargetMs else p.currentPosition.coerceAtLeast(0L)
                            try {
                                p.setSeekParameters(SeekParameters.DEFAULT)
                                p.prepare()
                                p.seekTo(resumePos)
                                p.playWhenReady = true
                                return
                            } catch (_: Throwable) {}
                        }
                        sharedPlayerLastErrorPath = path
                        if (isActivePage && !isClosing) {
                            sharedPlayerHolder?.imageView?.animate()?.cancel()
                            sharedPlayerHolder?.imageView?.alpha = 1f
                            sharedPlayerHolder?.imageView?.visibility = View.VISIBLE
                            btnPlayPause.setImageResource(R.drawable.ic_media_play)
                            showIslandBadge("Не удалось воспроизвести видео", 2200L)
                        }
                    }
                })
                sharedPlayer = p
            }
    }

    private fun scheduleActivateVideo(immediate: Boolean) {
        handler.removeCallbacks(activateVideoRunnable)
        if (isFinishing || isDestroyed || isClosing) return
        if (immediate) {
            handler.post(activateVideoRunnable)
        } else {
            handler.postDelayed(activateVideoRunnable, 90L)
        }
    }

    private fun activateCurrentVideoPage() {
        if (isFinishing || isDestroyed || isClosing) return
        val list = sharedMediaList ?: return
        val pos = viewPager.currentItem
        if (pos !in list.indices) return
        val item = list[pos]
        val isVid = item.isVideo || item.messageType == ChatMessage.MessageType.VIDEO
        if (!isVid) {
            pauseAllPlayersExcept(RecyclerView.NO_POSITION)
            return
        }
        val uriStr = item.imagePath ?: return
        val isRemoteHttp = ExternalVideoSupport.isHttpUrl(uriStr)
        val isDirectStream = isRemoteHttp && ExternalVideoSupport.isDirectVideoStreamUrl(uriStr)
        val recyclerView = viewPager.getChildAt(0) as? RecyclerView ?: return
        val holder = recyclerView.findViewHolderForAdapterPosition(pos) as? MediaViewHolder ?: return

        if (isRemoteHttp && !isDirectStream) {
            isCurrentExternalWeb = true
            pauseAllPlayersExcept(pos)
            holder.activateExternalVideo(uriStr)
            return
        }

        val uri = if (isRemoteHttp || uriStr.startsWith("content://") || uriStr.startsWith("file://")) {
            Uri.parse(uriStr)
        } else {
            val file = File(uriStr)
            if (file.exists()) Uri.fromFile(file) else Uri.parse("file://$uriStr")
        }
        attachAndPlayVideo(holder, uri, uriStr, pos)
    }

    fun attachAndPlayVideo(holder: MediaViewHolder, uri: Uri, cacheKeyPath: String, position: Int) {
        if (position != viewPager.currentItem || !isCurrentVideo || isFinishing || isDestroyed || isClosing) {
            return
        }
        val player = ensureSharedPlayer()
        val sameMedia = sharedPlayerBoundPath == cacheKeyPath &&
            player.playbackState != Player.STATE_IDLE &&
            sharedPlayerLastErrorPath != cacheKeyPath

        if (sharedPlayerHolder !== holder) {
            saveCurrentVideoPosition()
            val oldPv = sharedPlayerHolder?.playerView
            holder.playerView.visibility = View.VISIBLE
            holder.playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            if (oldPv != null && oldPv !== holder.playerView) {
                try {
                    PlayerView.switchTargetView(player, oldPv, holder.playerView)
                } catch (_: Throwable) {
                    oldPv.player = null
                    holder.playerView.player = player
                }
            } else {
                holder.playerView.player = player
            }
            // Restore old holder's poster visibility so swiping back never shows a blank TextureView
            sharedPlayerHolder?.imageView?.let { oldPoster ->
                oldPoster.animate().cancel()
                oldPoster.alpha = 1f
                oldPoster.visibility = View.VISIBLE
            }
            sharedPlayerHolder = holder
        }

        sharedPlayerBoundPos = position
        sharedPlayerBoundPath = cacheKeyPath
        currentPlayer = player
        isCurrentExternalWeb = false

        if (!sameMedia) {
            sharedPlayerRecoveredOnce = false
            sharedPlayerLastErrorPath = null
            holder.imageView.animate().cancel()
            holder.imageView.alpha = 1f
            holder.imageView.visibility = View.VISIBLE

            val mediaItemBuilder = MediaItem.Builder().setUri(uri)
            val uriLower = uri.toString().lowercase(Locale.US)
            if (uriLower.contains(".m3u8")) {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            } else if (uriLower.contains(".mpd")) {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            }
            player.setMediaItem(mediaItemBuilder.build())
            player.repeatMode = Player.REPEAT_MODE_ONE
            player.prepare()

            val savedPos = videoPlaybackPositions[cacheKeyPath] ?: 0L
            if (savedPos > 0L) {
                try {
                    player.seekTo(savedPos)
                } catch (_: Throwable) {}
            }
        }

        player.setSeekParameters(SeekParameters(50_000L, 50_000L))
        try {
            player.playbackParameters = PlaybackParameters(getFixedPlaybackSpeed())
        } catch (_: Throwable) {}
        player.playWhenReady = true
        player.play()

        updateDurationText(player.currentPosition, player.duration.coerceAtLeast(0L))
        handler.removeCallbacks(updateProgressRunnable)
        handler.post(updateProgressRunnable)
        wavyProgressIndicator.isPlaying = player.isPlaying
        btnPlayPause.setImageResource(R.drawable.ic_media_pause)
        updatePictureInPictureParams()
    }

    private fun pauseAllPlayersExcept(activePosition: Int) {
        handler.removeCallbacks(pendingLiveSeekRunnable)
        handler.removeCallbacks(showBufferingRunnable)
        pbMediaBuffering.visibility = View.GONE
        for (h in mediaHolders.toList()) {
            if (activePosition == RecyclerView.NO_POSITION || h.bindingAdapterPosition != activePosition) {
                h.pausePlayback()
            }
        }
        if (activePosition == RecyclerView.NO_POSITION || activePosition != sharedPlayerBoundPos) {
            saveCurrentVideoPosition()
            sharedPlayer?.let { p ->
                try {
                    p.playWhenReady = false
                    p.pause()
                } catch (_: Throwable) {}
            }
        }
    }

    private fun getCurrentVideoPath(): String? {
        val list = sharedMediaList ?: return null
        val currentPos = viewPager.currentItem
        if (currentPos in list.indices) {
            return list[currentPos].imagePath
        }
        return null
    }

    private fun seedInitialScrubPreview(videoPath: String, initialPosMs: Long) {
        if (activeScrubVideoPath != videoPath) {
            activeScrubVideoPath = videoPath
            ivScrubFramePreview.setImageDrawable(null)
        }
        val bucketMs = VideoScrubTimingHelper.bucketStartMs(initialPosMs)
        val cached = frameCache.get(VideoScrubTimingHelper.cacheKey(videoPath, bucketMs))
        if (cached != null) {
            ivScrubFramePreview.setImageBitmap(cached)
            return
        }
        val recyclerView = viewPager.getChildAt(0) as? RecyclerView
        val holder = recyclerView?.findViewHolderForAdapterPosition(viewPager.currentItem) as? MediaViewHolder
        val textureView = holder?.playerView?.videoSurfaceView as? TextureView
        val snapshot = try {
            textureView?.takeIf { it.isAvailable }?.getBitmap(scrubThumbSizePx, scrubThumbSizePx)
        } catch (_: Throwable) {
            null
        }
        if (snapshot != null) {
            frameCache.put(VideoScrubTimingHelper.cacheKey(videoPath, bucketMs), snapshot)
            ivScrubFramePreview.setImageBitmap(snapshot)
            return
        }
        requestScrubPreviewFrame(videoPath, initialPosMs)
    }

    private fun requestScrubPreviewFrame(videoPath: String, targetMs: Long) {
        if (activeScrubVideoPath != videoPath) {
            activeScrubVideoPath = videoPath
            ivScrubFramePreview.setImageDrawable(null)
        }
        val bucketMs = VideoScrubTimingHelper.bucketStartMs(targetMs)
        val exactKey = VideoScrubTimingHelper.cacheKey(videoPath, bucketMs)
        val cached = frameCache.get(exactKey)
        if (cached != null) {
            ivScrubFramePreview.setImageBitmap(cached)
            return
        }

        if (ivScrubFramePreview.drawable == null) {
            for (fallbackKey in VideoScrubTimingHelper.candidateFallbackKeys(videoPath, targetMs)) {
                val nearBmp = frameCache.get(fallbackKey)
                if (nearBmp != null) {
                    ivScrubFramePreview.setImageBitmap(nearBmp)
                    break
                }
            }
        }

        pendingScrubRequest.set(ScrubFrameRequest(videoPath, targetMs, bucketMs))
        scheduleScrubWorker()
    }

    private fun scheduleScrubWorker() {
        if (!isScrubWorkerRunning.compareAndSet(false, true)) return
        try {
            scrubFrameExecutor.execute {
                try {
                    while (isScrubbing && !isFinishing && !isDestroyed) {
                        val req = pendingScrubRequest.getAndSet(null) ?: break
                        val key = VideoScrubTimingHelper.cacheKey(req.videoPath, req.bucketMs)
                        var bmp = frameCache.get(key)
                        if (bmp == null) {
                            bmp = extractVideoFrameAtTime(req.videoPath, req.targetMs)
                            if (bmp != null) {
                                frameCache.put(key, bmp)
                            }
                        }
                        if (bmp != null && isScrubbing && !isFinishing && !isDestroyed) {
                            val resultBmp = bmp
                            runOnUiThread {
                                if (isScrubbing && !isFinishing && !isDestroyed && getCurrentVideoPath() == req.videoPath) {
                                    ivScrubFramePreview.setImageBitmap(resultBmp)
                                }
                            }
                        }
                    }
                } finally {
                    isScrubWorkerRunning.set(false)
                    if (pendingScrubRequest.get() != null && isScrubbing && !isFinishing && !isDestroyed) {
                        scheduleScrubWorker()
                    }
                }
            }
        } catch (_: Throwable) {
            isScrubWorkerRunning.set(false)
        }
    }

    private fun getOrCreateRetrieverLocked(path: String): MediaMetadataRetriever? {
        if (cachedRetriever != null && cachedRetrieverPath == path) {
            return cachedRetriever
        }
        try { cachedRetriever?.release() } catch (_: Exception) {}
        cachedRetriever = null
        cachedRetrieverPath = null
        return try {
            val retriever = MediaMetadataRetriever()
            if (path.startsWith("content://") || path.startsWith("file://") || path.startsWith("http")) {
                retriever.setDataSource(this, Uri.parse(path))
            } else {
                retriever.setDataSource(path)
            }
            cachedRetriever = retriever
            cachedRetrieverPath = path
            retriever
        } catch (_: Exception) {
            try { cachedRetriever?.release() } catch (_: Exception) {}
            cachedRetriever = null
            cachedRetrieverPath = null
            null
        }
    }

    private fun releaseScrubRetriever() {
        synchronized(retrieverLock) {
            try { cachedRetriever?.release() } catch (_: Exception) {}
            cachedRetriever = null
            cachedRetrieverPath = null
        }
    }

    private fun extractVideoFrameAtTime(path: String, timeMs: Long): Bitmap? {
        synchronized(retrieverLock) {
            val retriever = getOrCreateRetrieverLocked(path) ?: return null
            val timeUs = timeMs.coerceAtLeast(0L) * 1000L
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                        scrubThumbSizePx,
                        scrubThumbSizePx
                    ) ?: retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        scrubThumbSizePx,
                        scrubThumbSizePx
                    )
                } else {
                    val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                        ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: return null
                    if (raw.width > scrubThumbSizePx || raw.height > scrubThumbSizePx) {
                        val scale = minOf(
                            scrubThumbSizePx.toFloat() / raw.width.coerceAtLeast(1),
                            scrubThumbSizePx.toFloat() / raw.height.coerceAtLeast(1)
                        )
                        val scaled = Bitmap.createScaledBitmap(
                            raw,
                            (raw.width * scale).toInt().coerceAtLeast(1),
                            (raw.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                        if (scaled !== raw && !raw.isRecycled) {
                            raw.recycle()
                        }
                        scaled
                    } else {
                        raw
                    }
                }
            } catch (_: Exception) {
                releaseScrubRetriever()
                null
            }
        }
    }

    fun onPlayerActiveAndReady(player: ExoPlayer, position: Int) {
        if (position != viewPager.currentItem || !isCurrentVideo || isFinishing || isDestroyed) {
            try {
                player.playWhenReady = false
                player.pause()
            } catch (_: Throwable) {}
            if (!isCurrentVideo) {
                currentPlayer = null
            }
            return
        }
        currentPlayer = player
        isCurrentExternalWeb = false
        val recyclerView = viewPager.getChildAt(0) as? RecyclerView
        val holder = recyclerView?.findViewHolderForAdapterPosition(position) as? MediaViewHolder
        if (player.playbackState == Player.STATE_READY) {
            holder?.imageView?.visibility = View.GONE
        } else if (player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        }
        updateDurationText(player.currentPosition, player.duration.coerceAtLeast(0L))
        handler.removeCallbacks(updateProgressRunnable)
        handler.post(updateProgressRunnable)
        player.setSeekParameters(SeekParameters(50_000L, 50_000L))
        val baseSpeed = getFixedPlaybackSpeed()
        try {
            player.playbackParameters = PlaybackParameters(baseSpeed)
        } catch (_: Throwable) {}
        player.playWhenReady = true
        player.play()
        wavyProgressIndicator.isPlaying = player.isPlaying
        btnPlayPause.setImageResource(R.drawable.ic_media_pause)
        updatePictureInPictureParams()
    }

    private fun togglePlayPause() {
        if (isCurrentVideo && currentPlayer != null) {
            val p = currentPlayer!!
            if (p.playbackState == Player.STATE_IDLE) {
                sharedPlayerLastErrorPath = null
                sharedPlayerRecoveredOnce = false
                scheduleActivateVideo(immediate = true)
            } else if (p.isPlaying) {
                p.pause()
                btnPlayPause.setImageResource(R.drawable.ic_media_play)
            } else {
                p.play()
                btnPlayPause.setImageResource(R.drawable.ic_media_pause)
            }
        } else if (isCurrentVideo && isCurrentExternalWeb) {
            evaluateActiveExternalJs("toggle()")
            externalIsPlaying = !externalIsPlaying
            externalAssumePlaying = externalIsPlaying
            btnPlayPause.setImageResource(if (externalIsPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play)
        }
        updatePictureInPictureParams()
        showControls()
    }

    private fun evaluateActiveExternalJs(methodCall: String) {
        val recyclerView = viewPager.getChildAt(0) as? RecyclerView ?: return
        val holder = recyclerView.findViewHolderForAdapterPosition(viewPager.currentItem) as? MediaViewHolder ?: return
        holder.evaluateExternalPlayerJs(methodCall)
    }

    private fun updateDurationText(currentMs: Long, totalMs: Long) {
        val safeTotal = totalMs.coerceAtLeast(0L)
        val safeCurrent = if (safeTotal > 0L) currentMs.coerceIn(0L, safeTotal) else currentMs.coerceAtLeast(0L)
        val nextText = if (isDurationPairMode) {
            "${formatMs(safeCurrent)} / ${formatMs(safeTotal)}"
        } else if (safeTotal > 0L) {
            formatMs((safeTotal - safeCurrent).coerceAtLeast(0L))
        } else {
            val curList = sharedMediaList
            val pos = if (::viewPager.isInitialized) viewPager.currentItem else -1
            val item = if (curList != null && pos in curList.indices) curList[pos] else null
            val fallback = item?.videoDuration?.takeIf { it.isNotBlank() }
            if (fallback != null) ChatAdapter.normalizeSingleDurationLabel(fallback) else "0:00"
        }
        val durView = tvDuration
        if (durView is RollingDigitTextView) {
            durView.setRollingText(nextText, animate = !isScrubbing)
        } else {
            durView.text = nextText
        }
    }

    private fun formatMs(ms: Long): String {
        if (ms <= 0) return "0:00"
        val totalSec = ms / 1000
        val hours = totalSec / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        return if (hours > 0) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.getDefault(), "%d:%02d", mins, secs)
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
        if (isInPictureInPictureMode) return
        handler.removeCallbacks(autoHideControlsRunnable)
        updateSystemBarsVisibility(true)
        if (!areControlsVisible) {
            areControlsVisible = true

            topOverlay.visibility = View.VISIBLE
            topOverlay.animate().setListener(null).alpha(1f).translationY(0f).setDuration(260).setInterpolator(emphasizedDecelerate).start()

            if (isCurrentVideo && !isCurrentExternalWeb) {
                btnPlayPause.visibility = View.VISIBLE
                btnPlayPause.animate().setListener(null).alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(emphasizedDecelerate).start()
            } else {
                btnPlayPause.visibility = View.GONE
            }

            val isLandscapeNow = isLandscapeMode || resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            if (shouldShowOrientationButtonForCurrentPage && !isLandscapeNow) {
                btnFullscreenTop.visibility = View.VISIBLE
                btnFullscreenTop.animate().setListener(null).alpha(1f).scaleX(1f).scaleY(1f).setDuration(240).setInterpolator(emphasizedDecelerate).start()
                positionTopOrientationButton()
            } else {
                btnFullscreenTop.visibility = View.GONE
            }

            val showBottom = hasBottomContent() && (!isCurrentExternalWeb || tvCaption.visibility == View.VISIBLE || externalDurationMs > 0L)
            if (showBottom) {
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
        if (!isCurrentExternalWeb) {
            handler.postDelayed(autoHideControlsRunnable, 2500L)
        }
    }

    private fun hideControls() {
        handler.removeCallbacks(autoHideControlsRunnable)
        updateSystemBarsVisibility(false)
        if (areControlsVisible) {
            areControlsVisible = false

            topOverlay.animate().alpha(0f).translationY(-24f).setDuration(220).setInterpolator(emphasizedAccelerate)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (!areControlsVisible) topOverlay.visibility = View.GONE
                    }
                }).start()

            btnPlayPause.animate().alpha(0f).scaleX(0.76f).scaleY(0.76f).setDuration(220).setInterpolator(emphasizedAccelerate)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (!areControlsVisible) btnPlayPause.visibility = View.GONE
                    }
                }).start()

            if (btnFullscreenTop.visibility == View.VISIBLE) {
                btnFullscreenTop.animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setDuration(200).setInterpolator(emphasizedAccelerate)
                    .setListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            if (!areControlsVisible) btnFullscreenTop.visibility = View.GONE
                        }
                    }).start()
            }

            if (bottomOverlay.visibility == View.VISIBLE) {
                bottomOverlay.animate().alpha(0f).translationY(24f).setDuration(220).setInterpolator(emphasizedAccelerate)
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
                .setDuration(220)
                .setInterpolator(android.view.animation.DecelerateInterpolator())
                .start()

            val counterContainer = blurMediaCounterBadge
            if (counterContainer != null && counterContainer.visibility == View.VISIBLE) {
                counterContainer.animate().alpha(0f).translationY(24f).setDuration(220).setInterpolator(emphasizedAccelerate)
                    .setListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            if (!areControlsVisible) counterContainer.visibility = View.GONE
                        }
                    }).start()
            }

            if (isCurrentVideo) {
                navBarProgressBar.visibility = View.VISIBLE
                navBarProgressBar.animate().alpha(0.65f).setDuration(220).start()
            }
        }
    }

    fun handleEdgeOrCenterTap(tapX: Float, viewWidth: Float) {
        if (isClosing || viewWidth <= 0f) {
            toggleControls()
            return
        }

        val density = resources.displayMetrics.density
        val baseEdgeDp = if (resources.configuration.screenWidthDp >= 600) 48f else 36f
        val maxEdgePx = (viewWidth * 0.10f).coerceAtLeast(28f * density)
        val edgeWidthPx = (baseEdgeDp * density).coerceIn(28f * density, maxEdgePx)

        if (tapX <= edgeWidthPx) {
            val currentPos = viewPager.currentItem
            if (currentPos > 0) {
                viewPager.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                viewPager.setCurrentItem(currentPos - 1, false)
            }
        } else if (tapX >= viewWidth - edgeWidthPx) {
            val currentPos = viewPager.currentItem
            val totalCount = viewPager.adapter?.itemCount ?: 0
            if (currentPos < totalCount - 1) {
                viewPager.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                viewPager.setCurrentItem(currentPos + 1, false)
            }
        } else {
            toggleControls()
        }
    }

    private fun toggleControls() {
        if (areControlsVisible) hideControls() else showControls()
    }

    private fun isSystemAutoRotateEnabled(): Boolean {
        return try {
            Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        } catch (_: Throwable) {
            false
        }
    }

    private fun ensureOrientationUnlockListener() {
        if (orientationUnlockListener == null) {
            orientationUnlockListener = object : OrientationEventListener(this) {
                override fun onOrientationChanged(orientation: Int) {
                    if (orientation == ORIENTATION_UNKNOWN || !lockedPortraitAfterButtonExit) return
                    val isNearUpright = orientation <= 28 || orientation >= 332
                    if (isNearUpright) {
                        lockedPortraitAfterButtonExit = false
                        disable()
                        if (!isFinishing && !isDestroyed && !enteredLandscapeViaButton) {
                            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                    }
                }
            }
        }
        orientationUnlockListener?.takeIf { it.canDetectOrientation() }?.enable()
    }

    private fun setLandscapeOrientation(landscape: Boolean, showBadge: Boolean) {
        if (isLandscapeMode == landscape && ((resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) == landscape)) {
            return
        }
        isLandscapeMode = landscape
        if (landscape) {
            lockedPortraitAfterButtonExit = false
            orientationUnlockListener?.disable()
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            if (isSystemAutoRotateEnabled()) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                lockedPortraitAfterButtonExit = true
                ensureOrientationUnlockListener()
            } else {
                lockedPortraitAfterButtonExit = false
                orientationUnlockListener?.disable()
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        val desc = if (landscape) "Обычный режим" else "Повернуть экран"
        btnFullscreen.contentDescription = desc
        btnFullscreenTop.contentDescription = desc
    }

    private fun positionTopOrientationButton(knownDims: Pair<Int, Int>? = null) {
        if (!::btnFullscreenTop.isInitialized) return
        val mediaRoot = findViewById<View>(R.id.mediaRoot) ?: return
        val rootW = mediaRoot.width
        val rootH = mediaRoot.height
        val topBase = topOverlay.bottom
        if (rootW <= 0 || rootH <= 0 || topBase <= 0 || (bottomOverlay.visibility == View.VISIBLE && bottomOverlay.top <= 0)) {
            mediaRoot.post {
                if (!isFinishing && !isDestroyed && btnFullscreenTop.visibility == View.VISIBLE) {
                    positionTopOrientationButton(knownDims)
                }
            }
            return
        }
        val density = resources.displayMetrics.density
        val dims = knownDims ?: getKnownVideoDimensions(getCurrentVideoPath())
        val btnH = btnFullscreenTop.height.takeIf { it > 0 } ?: (40 * density).toInt()
        val bottomTop = if (bottomOverlay.visibility == View.VISIBLE && bottomOverlay.top > 0) bottomOverlay.top else rootH
        val minY = topBase + 8f * density
        val maxY = (bottomTop - btnH - 10f * density).coerceAtLeast(minY)
        val desiredY = if (dims != null && dims.first > 0 && dims.second > 0) {
            val scale = minOf(rootW.toFloat() / dims.first.toFloat(), rootH.toFloat() / dims.second.toFloat())
            val renderedH = dims.second.toFloat() * scale
            val videoBottomY = (rootH.toFloat() + renderedH) / 2f
            (videoBottomY + 10f * density).coerceIn(minY, maxY)
        } else {
            maxY
        }
        btnFullscreenTop.translationY = (desiredY - topBase).coerceAtLeast(0f)
    }

    private fun getKnownVideoDimensions(path: String?): Pair<Int, Int>? {
        if (path.isNullOrEmpty()) return null
        videoDimensionsMap[path]?.let { return it }
        val cached = ChatAdapter.getCachedMediaDimensionsOrNull(this, path)
        if (cached != null && cached.size >= 2 && cached[0] > 0 && cached[1] > 0) {
            val pair = Pair(cached[0], cached[1])
            videoDimensionsMap[path] = pair
            return pair
        }
        return null
    }

    private fun probeVideoDimensionsAsync(path: String) {
        if (path.isEmpty() || !probingVideoPaths.add(path)) return
        ioExecutor.execute {
            var retriever: MediaMetadataRetriever? = null
            try {
                retriever = MediaMetadataRetriever()
                if (path.startsWith("content://") || path.startsWith("file://") || path.startsWith("http://") || path.startsWith("https://")) {
                    retriever.setDataSource(this@MediaPlayerActivity, Uri.parse(path))
                } else {
                    retriever.setDataSource(path)
                }
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val effective = computeEffectiveVideoDimensions(w, h, rot)
                if (effective != null) {
                    videoDimensionsMap[path] = effective
                    ChatAdapter.cacheVideoDimensions(path, effective.first, effective.second)
                    handler.post {
                        if (!isFinishing && !isDestroyed) {
                            updateFullscreenOrientationButtonForCurrentPage()
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                probingVideoPaths.remove(path)
                try { retriever?.release() } catch (_: Exception) {}
            }
        }
    }

    private fun updateFullscreenOrientationButtonForCurrentPage() {
        val list = sharedMediaList
        val pos = viewPager.currentItem
        val item = if (list != null && pos in list.indices) list[pos] else null
        val isVid = item != null && (item.isVideo || item.messageType == ChatMessage.MessageType.VIDEO)
        if (!isVid) {
            shouldShowOrientationButtonForCurrentPage = false
            btnFullscreen.visibility = View.GONE
            btnFullscreenTop.visibility = View.GONE
            if (enteredLandscapeViaButton && (isLandscapeMode || resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)) {
                enteredLandscapeViaButton = false
                setLandscapeOrientation(false, showBadge = false)
            }
            return
        }
        val path = item.imagePath
        val dims = getKnownVideoDimensions(path)
        if (dims == null) {
            shouldShowOrientationButtonForCurrentPage = false
            btnFullscreen.visibility = View.GONE
            btnFullscreenTop.visibility = View.GONE
            if (!path.isNullOrEmpty()) {
                probeVideoDimensionsAsync(path)
            }
            return
        }
        val isHorizontal = isHorizontalVideoDimensions(dims.first, dims.second)
        shouldShowOrientationButtonForCurrentPage = isHorizontal
        val currentlyLandscape = isLandscapeMode || resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val desc = if (currentlyLandscape) "Обычный режим" else "Повернуть экран"
        btnFullscreen.contentDescription = desc
        btnFullscreenTop.contentDescription = desc

        if (isHorizontal) {
            if (currentlyLandscape) {
                btnFullscreen.visibility = View.VISIBLE
                btnFullscreenTop.visibility = View.GONE
            } else {
                btnFullscreen.visibility = View.GONE
                if (areControlsVisible) {
                    btnFullscreenTop.visibility = View.VISIBLE
                    btnFullscreenTop.alpha = 1f
                    btnFullscreenTop.scaleX = 1f
                    btnFullscreenTop.scaleY = 1f
                    positionTopOrientationButton(dims)
                } else {
                    btnFullscreenTop.visibility = View.GONE
                }
            }
        } else {
            btnFullscreen.visibility = View.GONE
            btnFullscreenTop.visibility = View.GONE
            if (enteredLandscapeViaButton && currentlyLandscape) {
                enteredLandscapeViaButton = false
                setLandscapeOrientation(false, showBadge = false)
            }
        }
    }

    private fun canUsePip(): Boolean {
        return packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) &&
            ExternalVideoSupport.isPipEnabled(this)
    }

    private fun isCurrentlyPlayingForPip(): Boolean {
        if (!isCurrentVideo) return false
        val player = currentPlayer
        if (player != null) {
            return player.isPlaying || player.playWhenReady
        }
        return isCurrentExternalWeb && (externalIsPlaying || (!externalHasJsBridge && externalAssumePlaying))
    }

    private fun shouldAutoEnterPip(): Boolean {
        return canUsePip() && isCurrentVideo && !isFinishing && !isDestroyed && !isClosing && isCurrentlyPlayingForPip()
    }

    private fun buildPipParams(): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
        val dims = getKnownVideoDimensions(getCurrentVideoPath())
        val ratio = if (dims != null && dims.first > 0 && dims.second > 0) {
            val raw = dims.first.toFloat() / dims.second.toFloat()
            when {
                raw < 0.45f -> Rational(9, 20)
                raw > 2.35f -> Rational(235, 100)
                else -> Rational(dims.first, dims.second)
            }
        } else {
            Rational(16, 9)
        }
        builder.setAspectRatio(ratio)

        val playing = isCurrentlyPlayingForPip()
        val rewindIntent = PendingIntent.getBroadcast(
            this,
            101,
            Intent(ACTION_PIP_REWIND).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val playPauseIntent = PendingIntent.getBroadcast(
            this,
            102,
            Intent(ACTION_PIP_PLAY_PAUSE).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val forwardIntent = PendingIntent.getBroadcast(
            this,
            103,
            Intent(ACTION_PIP_FORWARD).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val actions = ArrayList<RemoteAction>(3)
        actions.add(
            RemoteAction(
                Icon.createWithResource(this, R.drawable.ic_skip_previous),
                "-10 сек",
                "-10 секунд",
                rewindIntent
            )
        )
        actions.add(
            RemoteAction(
                Icon.createWithResource(this, if (playing) R.drawable.ic_media_pause else R.drawable.ic_media_play),
                if (playing) "Пауза" else "Играть",
                if (playing) "Пауза" else "Воспроизвести",
                playPauseIntent
            )
        )
        actions.add(
            RemoteAction(
                Icon.createWithResource(this, R.drawable.ic_skip_next),
                "+10 сек",
                "+10 секунд",
                forwardIntent
            )
        )
        builder.setActions(actions)

        val recyclerView = viewPager.getChildAt(0) as? RecyclerView
        val holder = recyclerView?.findViewHolderForAdapterPosition(viewPager.currentItem) as? MediaViewHolder
        val targetView = when {
            holder?.externalWebContainer?.visibility == View.VISIBLE -> holder.externalWebContainer
            holder?.playerView?.visibility == View.VISIBLE -> holder.playerView
            else -> null
        }
        if (targetView != null && targetView.width > 0 && targetView.height > 0) {
            val hintRect = Rect()
            if (targetView.getGlobalVisibleRect(hintRect) && !hintRect.isEmpty) {
                builder.setSourceRectHint(hintRect)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(shouldAutoEnterPip())
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun updatePictureInPictureParams() {
        if (isFinishing || isDestroyed) return
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        try {
            setPictureInPictureParams(buildPipParams())
        } catch (_: Throwable) {}
    }

    private fun enterMediaPictureInPictureMode() {
        if (!canUsePip() || !isCurrentVideo || isFinishing || isDestroyed || isClosing) return
        isEnteringPip = true
        try {
            enterPictureInPictureMode(buildPipParams())
        } catch (_: Throwable) {
            isEnteringPip = false
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!isInPictureInPictureMode && shouldAutoEnterPip()) {
            enterMediaPictureInPictureMode()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isEnteringPip = false
        if (isInPictureInPictureMode) {
            handler.removeCallbacks(autoHideControlsRunnable)
            areControlsVisible = false
            topOverlay.animate().cancel()
            bottomOverlay.animate().cancel()
            btnPlayPause.animate().cancel()
            btnFullscreenTop.animate().cancel()
            blurMediaCounterBadge?.animate()?.cancel()
            blurSpeedIndicator.animate().cancel()
            cardScrubPreview.animate().cancel()

            topOverlay.visibility = View.GONE
            bottomOverlay.visibility = View.GONE
            btnPlayPause.visibility = View.GONE
            pbMediaBuffering.visibility = View.GONE
            btnFullscreen.visibility = View.GONE
            btnFullscreenTop.visibility = View.GONE
            blurMediaCounterBadge?.visibility = View.GONE
            blurSpeedIndicator.visibility = View.GONE
            cardScrubPreview.visibility = View.GONE
            navBarProgressBar.visibility = View.GONE
            ivBlurredBackground.visibility = View.GONE
            vMediaBackdrop.setBackgroundColor(Color.BLACK)
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try { setTranslucent(true) } catch (_: Throwable) {}
            }
            vMediaBackdrop.setBackgroundColor(Color.parseColor("#090C12"))
            ivBlurredBackground.visibility = View.VISIBLE
            ivBlurredBackground.alpha = 0.42f
            updateFullscreenOrientationButtonForCurrentPage()
            updatePictureInPictureParams()
            showControls()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        isLandscapeMode = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (!isInPictureInPictureMode) {
            applyTabletTouchTargets()
            setupInsets()
            updateFullscreenOrientationButtonForCurrentPage()
            findViewById<View>(R.id.mediaRoot)?.post {
                if (!isFinishing && !isDestroyed && !isInPictureInPictureMode) {
                    updateFullscreenOrientationButtonForCurrentPage()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isEnteringPip = false
        setBlurAutoUpdateSafe(blurSpeedIndicator, true)
        setBlurAutoUpdateSafe(blurMediaCounterBadge, true)
        if (!isInPictureInPictureMode) {
            updatePictureInPictureParams()
        }
    }

    override fun onPause() {
        setBlurAutoUpdateSafe(blurSpeedIndicator, false)
        setBlurAutoUpdateSafe(blurMediaCounterBadge, false)
        super.onPause()
        if (!isInPictureInPictureMode && !isEnteringPip) {
            pauseAllPlayersExcept(RecyclerView.NO_POSITION)
            btnPlayPause.setImageResource(R.drawable.ic_media_play)
        }
    }

    override fun onStop() {
        super.onStop()
        isEnteringPip = false
        if (isInPictureInPictureMode || !isChangingConfigurations) {
            pauseAllPlayersExcept(RecyclerView.NO_POSITION)
            btnPlayPause.setImageResource(R.drawable.ic_media_play)
        }
    }

    override fun onDestroy() {
        activeHeroAnimator?.cancel()
        activeHeroAnimator = null
        cancelBehindAnimator?.cancel()
        cancelBehindAnimator = null
        restoreHiddenSourceView()
        restoreBehindActivity()
        super.onDestroy()
        try {
            unregisterReceiver(deletionReceiver)
        } catch (_: Exception) {}
        try {
            unregisterReceiver(pipActionReceiver)
        } catch (_: Exception) {}

        handler.removeCallbacksAndMessages(null)
        orientationUnlockListener?.disable()
        orientationUnlockListener = null
        pendingScrubRequest.set(null)
        scrubFrameExecutor.shutdownNow()
        ioExecutor.shutdownNow()
        releaseScrubRetriever()
        frameCache.evictAll()

        if (!isChangingConfigurations && activeSessionId == mySessionId) {
            sharedMediaList = null
        }

        mediaModelCache.clear()
        videoPlaybackPositions.clear()

        sharedPlayerHolder?.playerView?.player = null
        sharedPlayerHolder = null
        sharedPlayer?.release()
        sharedPlayer = null
        currentPlayer = null

        for (h in mediaHolders.toList()) {
            h.releasePlayer()
            h.destroyWebView()
        }
        mediaHolders.clear()

        val recyclerView = viewPager.getChildAt(0) as? RecyclerView
        if (recyclerView != null) {
            for (i in 0 until recyclerView.childCount) {
                val child = recyclerView.getChildAt(i)
                val holder = recyclerView.getChildViewHolder(child) as? MediaViewHolder
                holder?.releasePlayer()
                holder?.destroyWebView()
            }
        }
    }

    interface MediaPageInteractionListener {
        fun onSingleTap()
        fun onDoubleTapSide(isRightSide: Boolean)
        fun onLongPressStart()
        fun onLongPressDrag(deltaXPx: Float, hasDragged: Boolean)
        fun onLongPressEnd()
    }

    private fun getFixedPlaybackSpeed(): Float {
        if (!isFixedSpeedLoaded) {
            fixedPlaybackSpeed = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                .getFloat("media_fixed_playback_speed", 1.0f)
                .coerceIn(0.25f, 3.0f)
            isFixedSpeedLoaded = true
        }
        return fixedPlaybackSpeed
    }

    private fun setFixedPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        fixedPlaybackSpeed = clamped
        getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            .edit()
            .putFloat("media_fixed_playback_speed", clamped)
            .apply()
        if (isCurrentVideo && !isSpeedingUp) {
            try {
                currentPlayer?.playbackParameters = PlaybackParameters(clamped)
            } catch (_: Throwable) {}
        }
        val label = formatSpeedLabel(clamped)
        showIslandBadge(if (clamped == 1.0f) "Скорость 1x (обычная)" else "Фикс. скорость $label", 1400L)
    }

    private fun formatSpeedLabel(speed: Float): String {
        return when {
            kotlin.math.abs(speed - 0.25f) < 0.01f -> "0.25x"
            kotlin.math.abs(speed - 0.5f) < 0.01f -> "0.5x"
            kotlin.math.abs(speed - 0.75f) < 0.01f -> "0.75x"
            kotlin.math.abs(speed - 1.0f) < 0.01f -> "1x"
            kotlin.math.abs(speed - 1.25f) < 0.01f -> "1.25x"
            kotlin.math.abs(speed - 1.5f) < 0.01f -> "1.5x"
            kotlin.math.abs(speed - 1.75f) < 0.01f -> "1.75x"
            kotlin.math.abs(speed - 2.0f) < 0.01f -> "2x"
            kotlin.math.abs(speed - 2.5f) < 0.01f -> "2.5x"
            kotlin.math.abs(speed - 3.0f) < 0.01f -> "3x"
            else -> String.format(Locale.US, "%.2gx", speed)
        }
    }

    private fun showFixedSpeedMenu() {
        val current = getFixedPlaybackSpeed()
        val presets = listOf(
            0.25f to "0.25x (очень медленно)",
            0.5f to "0.5x (медленно)",
            0.75f to "0.75x",
            1.0f to "1x (обычная)",
            1.25f to "1.25x",
            1.5f to "1.5x",
            2.0f to "2x (быстро)",
            2.5f to "2.5x",
            3.0f to "3x (максимум)"
        )
        val menu = PrimePopupMenu.create(this, btnMoreMenu)
        presets.forEach { (speed, title) ->
            menu.addItem(title, isSelected = kotlin.math.abs(current - speed) < 0.02f) {
                setFixedPlaybackSpeed(speed)
            }
        }
        menu.show()
    }

    inner class MediaPagerAdapter(initialItems: List<ChatMessage>) : RecyclerView.Adapter<MediaViewHolder>() {

        private var items: MutableList<ChatMessage> = initialItems.toMutableList()
        private val stableIdMap = java.util.WeakHashMap<ChatMessage, Long>()
        private var nextStableId = 1L

        init {
            setHasStableIds(true)
        }

        override fun getItemId(position: Int): Long {
            val item = items.getOrNull(position) ?: return RecyclerView.NO_ID
            return stableIdMap.getOrPut(item) { nextStableId++ }
        }

        fun updateItems(newList: List<ChatMessage>, removedIndicesDesc: List<Int>) {
            items = newList.toMutableList()
            for (idx in removedIndicesDesc) {
                notifyItemRemoved(idx)
            }
        }

        private val interactionListener = object : MediaPageInteractionListener {
            override fun onSingleTap() {
                toggleControls()
            }

            override fun onDoubleTapSide(isRightSide: Boolean) {
                if (isCurrentVideo && (currentPlayer != null || isCurrentExternalWeb)) {
                    val dir = if (isRightSide) 1 else -1
                    if (lastDoubleTapSeekDir == dir) {
                        accumulatedDoubleTapSeekSec += 10
                    } else {
                        lastDoubleTapSeekDir = dir
                        accumulatedDoubleTapSeekSec = 10
                    }
                    handler.removeCallbacks(resetDoubleTapSeekRunnable)
                    handler.postDelayed(resetDoubleTapSeekRunnable, 1200L)
                    seekRelative(dir * 10_000L)
                    val label = if (dir > 0) "+${accumulatedDoubleTapSeekSec} сек" else "-${accumulatedDoubleTapSeekSec} сек"
                    showIslandBadge(label, 1200L)
                }
            }

            override fun onLongPressStart() {
                if (isCurrentVideo && currentPlayer != null) {
                    isSpeedingUp = true
                    val base = getFixedPlaybackSpeed()
                    currentHoldSpeed = if (base >= 2.0f) base else 2.0f
                    try {
                        currentPlayer?.playbackParameters = PlaybackParameters(currentHoldSpeed)
                    } catch (_: Throwable) {}
                    val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                    val hintShown = sp.getBoolean("media_speed_drag_hint_shown", false)
                    val speedLabel = formatSpeedLabel(currentHoldSpeed)
                    val badgeText = if (!hintShown) {
                        sp.edit().putBoolean("media_speed_drag_hint_shown", true).apply()
                        "$speedLabel  ⇄  влево / вправо"
                    } else {
                        "Ускорение $speedLabel"
                    }
                    showIslandBadge(badgeText, autoHideMs = 0L)
                }
            }

            override fun onLongPressDrag(deltaXPx: Float, hasDragged: Boolean) {
                if (!isSpeedingUp || !isCurrentVideo || currentPlayer == null) return
                val dxDp = deltaXPx / resources.displayMetrics.density
                val targetSpeed = when {
                    dxDp <= -110f -> 0.25f
                    dxDp <= -65f -> 0.5f
                    dxDp <= -20f -> 0.75f
                    dxDp < 20f -> if (hasDragged) 1.0f else 2.0f
                    dxDp < 48f -> 1.25f
                    dxDp < 78f -> 1.5f
                    dxDp < 108f -> 1.75f
                    dxDp < 140f -> 2.0f
                    dxDp < 175f -> 2.5f
                    else -> 3.0f
                }
                if (kotlin.math.abs(targetSpeed - currentHoldSpeed) > 0.01f) {
                    currentHoldSpeed = targetSpeed
                    try {
                        currentPlayer?.playbackParameters = PlaybackParameters(targetSpeed)
                    } catch (_: Throwable) {}
                    window.decorView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                    val label = formatSpeedLabel(targetSpeed)
                    val prefix = when {
                        targetSpeed < 1.0f -> "Замедление $label"
                        targetSpeed > 1.0f -> "Ускорение $label"
                        else -> "Обычная $label"
                    }
                    showIslandBadge(prefix, autoHideMs = 0L)
                }
            }

            override fun onLongPressEnd() {
                if (isSpeedingUp) {
                    isSpeedingUp = false
                    val restoreSpeed = getFixedPlaybackSpeed()
                    try {
                        currentPlayer?.playbackParameters = PlaybackParameters(restoreSpeed)
                    } catch (_: Throwable) {}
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

        override fun onViewAttachedToWindow(holder: MediaViewHolder) {
            super.onViewAttachedToWindow(holder)
            if (holder.bindingAdapterPosition != viewPager.currentItem || !isCurrentVideo) {
                holder.pausePlayback()
            }
        }

        override fun onViewDetachedFromWindow(holder: MediaViewHolder) {
            super.onViewDetachedFromWindow(holder)
            holder.pausePlayback()
            if (sharedPlayerHolder === holder) {
                saveCurrentVideoPosition()
                sharedPlayerHolder?.playerView?.player = null
                sharedPlayerHolder = null
                sharedPlayerBoundPos = RecyclerView.NO_POSITION
            }
        }

        override fun onViewRecycled(holder: MediaViewHolder) {
            if (sharedPlayerHolder === holder) {
                saveCurrentVideoPosition()
                sharedPlayerHolder?.playerView?.player = null
                sharedPlayerHolder = null
                sharedPlayerBoundPos = RecyclerView.NO_POSITION
            }
            holder.releasePlayer()
            super.onViewRecycled(holder)
        }
    }

    inner class MediaViewHolder(itemView: View, listener: MediaPageInteractionListener) : RecyclerView.ViewHolder(itemView) {
        val playerView: PlayerView = itemView.findViewById(R.id.playerView)
        val imageView: ImageView = itemView.findViewById(R.id.imageView)
        val externalWebContainer: FrameLayout = itemView.findViewById(R.id.externalWebContainer)
        val externalWebView: WebView = itemView.findViewById(R.id.externalWebView)
        val externalWebProgress: ProgressBar = itemView.findViewById(R.id.externalWebProgress)
        var player: ExoPlayer? = null
        private var boundExternalUrl: String? = null
        private var isExternalWebInitialized = false
        private var currentExternalVideoId: String? = null
        private var currentExternalPlatform: ExternalVideoSupport.VideoPlatform? = null

        init {
            mediaHolders.add(this)
        }

        fun evaluateExternalPlayerJs(methodCall: String) {
            if (externalWebContainer.visibility != View.VISIBLE) return
            try {
                externalWebView.evaluateJavascript(
                    "if (window.__primePlayer && window.__primePlayer.$methodCall) { }",
                    null
                )
            } catch (_: Throwable) {}
        }

        fun pausePlayback() {
            player?.let { p ->
                try {
                    p.playWhenReady = false
                    p.pause()
                } catch (_: Throwable) {}
            }
            if (externalWebContainer.visibility == View.VISIBLE) {
                try {
                    externalWebView.evaluateJavascript(
                        "if (window.__primePlayer && window.__primePlayer.pause) window.__primePlayer.pause();",
                        null
                    )
                    externalWebView.onPause()
                } catch (_: Throwable) {}
            }
        }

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
            var startRawX = 0f
            var startRawY = 0f
            var holdStartRawX = 0f
            var hasDraggedSpeed = false

            val holdRunnable = Runnable {
                if (scaleFactor <= 1.05f) {
                    isHolding = true
                    hasDraggedSpeed = false
                    holdStartRawX = startRawX
                    viewPager.isUserInputEnabled = false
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

            var justDoubleTapped = false

            val gestureDetector = GestureDetector(itemView.context, object : GestureDetector.SimpleOnGestureListener() {
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    justDoubleTapped = true
                    handler.removeCallbacks(holdRunnable)
                    if (isHolding) {
                        isHolding = false
                        listener.onLongPressEnd()
                    }
                    val target: View = if (playerView.visibility == View.VISIBLE) playerView else imageView
                    val viewW = itemView.width.toFloat()
                    val viewH = itemView.height.toFloat()
                    val tapX = e.x
                    val tapY = e.y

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
                        val targetTx = ((viewW * 0.5f - tapX) * (scaleFactor - 1f))
                        val targetTy = ((viewH * 0.5f - tapY) * (scaleFactor - 1f))
                        val maxTransX = (viewW * (scaleFactor - 1f) / 2f).coerceAtLeast(0f)
                        val maxTransY = (viewH * (scaleFactor - 1f) / 2f).coerceAtLeast(0f)
                        target.animate()
                            .scaleX(scaleFactor)
                            .scaleY(scaleFactor)
                            .translationX(targetTx.coerceIn(-maxTransX, maxTransX))
                            .translationY(targetTy.coerceIn(-maxTransY, maxTransY))
                            .setDuration(240)
                            .setInterpolator(emphasizedDecelerate)
                            .start()
                        viewPager.isUserInputEnabled = false
                    }
                    return true
                }
            })

            itemView.setOnTouchListener { v, event ->
                val target: View = if (playerView.visibility == View.VISIBLE) playerView else imageView

                scaleDetector.onTouchEvent(event)
                gestureDetector.onTouchEvent(event)

                if (event.actionMasked == MotionEvent.ACTION_POINTER_UP && event.pointerCount == 2) {
                    val remainingIdx = if (event.actionIndex == 0) 1 else 0
                    lastFocusX = event.getX(remainingIdx)
                    lastFocusY = event.getY(remainingIdx)
                    return@setOnTouchListener true
                }

                if (event.pointerCount >= 2) {
                    handler.removeCallbacks(holdRunnable)
                    v.parent?.requestDisallowInterceptTouchEvent(true)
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
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    if (isHolding) {
                        isHolding = false
                        listener.onLongPressEnd()
                    }
                    when (event.actionMasked) {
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
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            justDoubleTapped = false
                            v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    return@setOnTouchListener true
                }

                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = event.x
                        startY = event.y
                        startRawX = event.rawX
                        startRawY = event.rawY
                        holdStartRawX = event.rawX
                        hasDraggedSpeed = false
                        isDraggingToDismiss = false
                        isHolding = false
                        justDoubleTapped = false
                        handler.removeCallbacks(holdRunnable)
                        handler.postDelayed(holdRunnable, 350)
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = Math.abs(event.x - startX)
                        val dy = Math.abs(event.y - startY)
                        val rawDragX = event.rawX - startRawX
                        val rawDragY = event.rawY - startRawY

                        if (isHolding) {
                            val speedDeltaX = event.rawX - holdStartRawX
                            if (kotlin.math.abs(speedDeltaX) >= 20f * resources.displayMetrics.density) {
                                hasDraggedSpeed = true
                            }
                            listener.onLongPressDrag(speedDeltaX, hasDraggedSpeed)
                            return@setOnTouchListener true
                        }

                        if (dx > 20 || dy > 20) {
                            handler.removeCallbacks(holdRunnable)
                        }

                        // Smooth vertical drag-to-dismiss gesture with subtle horizontal follow
                        if (!isScrubbing && !isClosing && scaleFactor <= 1.05f && (isDraggingToDismiss || (dy > dx * 1.25f && dy > 24f))) {
                            if (!isDraggingToDismiss) {
                                isDraggingToDismiss = true
                                viewPager.isUserInputEnabled = false
                                prepareBehindActivity()
                                setBehindActivityLayerHardware(true)
                                cancelBehindAnimator?.cancel()
                                cancelBehindAnimator = null
                            }

                            val vpW = viewPager.width.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.widthPixels.toFloat()
                            val vpH = viewPager.height.toFloat().takeIf { it > 0f } ?: resources.displayMetrics.heightPixels.toFloat()
                            viewPager.pivotX = vpW * 0.5f
                            viewPager.pivotY = vpH * 0.5f

                            val screenH = resources.displayMetrics.heightPixels.toFloat()
                            val progress = (Math.abs(rawDragY) / screenH).coerceIn(0f, 1f)
                            val dragX = rawDragX * 0.25f
                            val dragY = rawDragY * 0.60f

                            viewPager.translationX = dragX
                            viewPager.translationY = dragY
                            val dragScale = (1.0f - progress * 0.22f).coerceIn(0.75f, 1.0f)
                            viewPager.scaleX = dragScale
                            viewPager.scaleY = dragScale

                            val fade = (1.0f - progress * 1.35f).coerceIn(0f, 1f)
                            val uiFade = (1.0f - progress * 2.5f).coerceIn(0f, 1f)
                            ivBlurredBackground.alpha = 0.42f * fade
                            vMediaBackdrop.alpha = fade
                            topOverlay.alpha = uiFade
                            bottomOverlay.alpha = uiFade
                            if (btnPlayPause.visibility == View.VISIBLE) btnPlayPause.alpha = uiFade
                            if (btnFullscreenTop.visibility == View.VISIBLE) btnFullscreenTop.alpha = uiFade
                            if (blurMediaCounterBadge?.visibility == View.VISIBLE) blurMediaCounterBadge?.alpha = uiFade
                            applyBehindActivityDepth(fade)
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
                            if (Math.abs(viewPager.translationY) > screenH * 0.09f && !isClosing) {
                                startExitAnimation()
                            } else {
                                viewPager.animate().cancel()
                                viewPager.animate()
                                    .translationX(0f)
                                    .translationY(0f)
                                    .scaleX(1.0f)
                                    .scaleY(1.0f)
                                    .setDuration(240)
                                    .setInterpolator(heroEnterInterpolator)
                                    .start()

                                vMediaBackdrop.animate().cancel()
                                vMediaBackdrop.animate()
                                    .alpha(1f)
                                    .setDuration(240)
                                    .start()

                                ivBlurredBackground.animate().cancel()
                                ivBlurredBackground.animate()
                                    .alpha(0.42f)
                                    .setDuration(240)
                                    .start()

                                val startDepth = currentBehindDepth
                                cancelBehindAnimator?.cancel()
                                cancelBehindAnimator = ValueAnimator.ofFloat(startDepth, 1f).apply {
                                    duration = 240L
                                    interpolator = heroEnterInterpolator
                                    addUpdateListener { va ->
                                        if (!isClosing && !isDraggingToDismiss) {
                                            applyBehindActivityDepth(va.animatedValue as Float)
                                        }
                                    }
                                    addListener(object : AnimatorListenerAdapter() {
                                        override fun onAnimationEnd(animation: Animator) {
                                            cancelBehindAnimator = null
                                            if (!isClosing && !isDraggingToDismiss) {
                                                setBehindActivityLayerHardware(false)
                                            }
                                        }
                                    })
                                    start()
                                }

                                if (areControlsVisible) {
                                    topOverlay.animate().cancel()
                                    topOverlay.animate().alpha(1f).translationY(0f).setDuration(200).start()
                                    bottomOverlay.animate().cancel()
                                    bottomOverlay.animate().alpha(1f).translationY(0f).setDuration(200).start()
                                    if (isCurrentVideo && btnPlayPause.visibility == View.VISIBLE) {
                                        btnPlayPause.animate().cancel()
                                        btnPlayPause.animate().alpha(1f).setDuration(200).start()
                                    }
                                    if (btnFullscreenTop.visibility == View.VISIBLE) {
                                        btnFullscreenTop.animate().cancel()
                                        btnFullscreenTop.animate().alpha(1f).setDuration(200).start()
                                    }
                                    if (blurMediaCounterBadge?.visibility == View.VISIBLE) {
                                        blurMediaCounterBadge?.animate()?.cancel()
                                        blurMediaCounterBadge?.animate()?.alpha(1f)?.setDuration(200)?.start()
                                    }
                                }
                            }
                        } else {
                            val dx = Math.abs(event.x - startX)
                            val dy = Math.abs(event.y - startY)
                            if (!justDoubleTapped && dx <= 20 && dy <= 20 && event.actionMasked == MotionEvent.ACTION_UP) {
                                handleEdgeOrCenterTap(event.x, v.width.toFloat())
                            }
                        }
                        justDoubleTapped = false
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        isHolding = false
                    }
                }
                true
            }
        }

        fun bind(item: ChatMessage, isActive: Boolean) {
            releasePlayer()
            imageView.animate().cancel()
            playerView.animate().cancel()
            scaleFactor = 1.0f
            imageView.scaleX = 1.0f
            imageView.scaleY = 1.0f
            imageView.translationX = 0f
            imageView.translationY = 0f
            imageView.alpha = 1.0f
            playerView.scaleX = 1.0f
            playerView.scaleY = 1.0f
            playerView.translationX = 0f
            playerView.translationY = 0f
            try { Glide.with(itemView.context).clear(imageView) } catch (_: Throwable) {}

            val dm = itemView.resources.displayMetrics
            val maxPhotoDim = (maxOf(dm.widthPixels, dm.heightPixels) * 1.5f).toInt().coerceIn(1080, 2560)
            val isVid = item.isVideo || item.messageType == ChatMessage.MessageType.VIDEO

            if (isVid) {
                val uriStr = item.imagePath
                if (!uriStr.isNullOrEmpty()) {
                    val isRemoteHttp = ExternalVideoSupport.isHttpUrl(uriStr)
                    val isDirectStream = isRemoteHttp && ExternalVideoSupport.isDirectVideoStreamUrl(uriStr)
                    if (isRemoteHttp && !isDirectStream) {
                        playerView.visibility = View.GONE
                        imageView.visibility = View.GONE
                        externalWebContainer.visibility = View.VISIBLE
                        externalWebProgress.visibility = View.VISIBLE
                        if (isActive) {
                            activateExternalVideo(uriStr)
                        }
                        return
                    }

                    externalWebContainer.visibility = View.GONE
                    playerView.visibility = View.VISIBLE
                    imageView.visibility = View.VISIBLE
                    playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    if (sharedPlayerHolder !== this) {
                        playerView.player = null
                    }

                    val uri = if (isRemoteHttp || uriStr.startsWith("content://") || uriStr.startsWith("file://")) {
                        Uri.parse(uriStr)
                    } else {
                        val file = File(uriStr)
                        if (file.exists()) Uri.fromFile(file) else Uri.parse("file://$uriStr")
                    }

                    if (!isRemoteHttp) {
                        Glide.with(itemView.context)
                            .load(uri)
                            .override(maxPhotoDim)
                            .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                            .priority(if (isActive) Priority.HIGH else Priority.NORMAL)
                            .dontAnimate()
                            .into(imageView)
                    } else {
                        imageView.setImageDrawable(null)
                    }

                    if (isActive && currentPagerScrollState == ViewPager2.SCROLL_STATE_IDLE) {
                        scheduleActivateVideo(immediate = true)
                    }
                }
            } else {
                externalWebContainer.visibility = View.GONE
                playerView.visibility = View.GONE
                imageView.visibility = View.VISIBLE

                val path = item.imagePath ?: ""
                val isGif = path.lowercase(Locale.US).endsWith(".gif") || path.lowercase(Locale.US).contains("gif")

                val model: Any? = if (path.isNotEmpty()) {
                    cachedParseAvatarModelAndFile(path).first ?: Uri.parse(path)
                } else null

                if (isGif && model != null) {
                    Glide.with(itemView.context)
                        .asGif()
                        .load(model)
                        .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                        .priority(if (isActive) Priority.HIGH else Priority.NORMAL)
                        .dontAnimate()
                        .error(R.drawable.ic_person)
                        .into(imageView)
                } else if (item.imageBitmap != null) {
                    imageView.setImageBitmap(item.imageBitmap)
                } else if (model != null) {
                    Glide.with(itemView.context)
                        .load(model)
                        .override(maxPhotoDim)
                        .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                        .priority(if (isActive) Priority.HIGH else Priority.NORMAL)
                        .dontAnimate()
                        .error(R.drawable.ic_person)
                        .into(imageView)
                } else {
                    imageView.setImageResource(R.drawable.ic_person)
                }
            }
        }

        fun activateExternalVideo(uriStr: String) {
            bindExternalVideo(uriStr, true)
        }

        private fun initExoPlayer(uri: Uri, cacheKeyPath: String, isActive: Boolean, isRemoteStream: Boolean) {
            externalWebContainer.visibility = View.GONE
            playerView.visibility = View.VISIBLE
            playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT

            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()

            val renderersFactory = DefaultRenderersFactory(itemView.context)
                .setEnableDecoderFallback(true)

            val loadControl = if (isRemoteStream) {
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(1_200, 30_000, 400, 900)
                    .setBackBuffer(5_000, true)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()
            } else {
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(250, 10_000, 50, 80)
                    .setBackBuffer(2_000, true)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()
            }

            player = ExoPlayer.Builder(itemView.context, renderersFactory)
                .setAudioAttributes(audioAttributes, true)
                .setLoadControl(loadControl)
                .setSeekParameters(SeekParameters(50_000L, 50_000L))
                .build()

            playerView.player = player
            val mediaItemBuilder = MediaItem.Builder().setUri(uri)
            val uriLower = uri.toString().lowercase(Locale.US)
            if (uriLower.contains(".m3u8")) {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            } else if (uriLower.contains(".mpd")) {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            }
            player!!.setMediaItem(mediaItemBuilder.build())
            player!!.repeatMode = Player.REPEAT_MODE_ONE
            player!!.prepare()

            if (isActive) {
                player!!.playWhenReady = true
            } else {
                player!!.playWhenReady = false
                player!!.pause()
            }

            player!!.addListener(object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                    @Suppress("DEPRECATION")
                    val rotDeg = videoSize.unappliedRotationDegrees
                    val effective = computeEffectiveVideoDimensions(
                        videoSize.width,
                        videoSize.height,
                        rotDeg
                    ) ?: return
                    videoDimensionsMap[cacheKeyPath] = effective
                    ChatAdapter.cacheVideoDimensions(cacheKeyPath, effective.first, effective.second)
                    if (bindingAdapterPosition == viewPager.currentItem) {
                        updateFullscreenOrientationButtonForCurrentPage()
                        updatePictureInPictureParams()
                    }
                }

                override fun onRenderedFirstFrame() {
                    if (bindingAdapterPosition == viewPager.currentItem) {
                        imageView.visibility = View.GONE
                    }
                }

                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int
                ) {
                    if (reason == Player.DISCONTINUITY_REASON_SEEK && bindingAdapterPosition == viewPager.currentItem) {
                        pendingSeekGuardTargetMs = -1L
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    val isActivePage = bindingAdapterPosition != RecyclerView.NO_POSITION &&
                        bindingAdapterPosition == viewPager.currentItem &&
                        isCurrentVideo &&
                        !isFinishing &&
                        !isDestroyed
                    if (!isActivePage) {
                        if (isPlaying) {
                            pausePlayback()
                        }
                        return
                    }
                    if (!isScrubbing) {
                        wavyProgressIndicator.isPlaying = isPlaying
                        btnPlayPause.setImageResource(if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play)
                    }
                    updatePictureInPictureParams()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    val isActivePage = bindingAdapterPosition != RecyclerView.NO_POSITION &&
                        bindingAdapterPosition == viewPager.currentItem &&
                        isCurrentVideo &&
                        !isFinishing &&
                        !isDestroyed
                    if (!isActivePage) {
                        player?.let { p ->
                            if (p.playWhenReady || p.isPlaying) {
                                p.playWhenReady = false
                                p.pause()
                            }
                        }
                        return
                    }
                    if (playbackState == Player.STATE_READY) {
                        imageView.visibility = View.GONE
                        if (player != null && !isScrubbing && currentPlayer !== player) {
                            onPlayerActiveAndReady(player!!, bindingAdapterPosition)
                        }
                    }
                }

                private var recoveredSeekErrorOnce = false

                override fun onPlayerError(error: PlaybackException) {
                    Log.e("MediaPlayer", "ExoPlayer error on pos $bindingAdapterPosition: ${error.message}", error)
                    val p = player
                    val isActivePage = bindingAdapterPosition == viewPager.currentItem && isCurrentVideo
                    if (!recoveredSeekErrorOnce && p != null && !isClosing && isActivePage) {
                        recoveredSeekErrorOnce = true
                        val resumePos = if (scrubTargetMs >= 0L) scrubTargetMs else p.currentPosition.coerceAtLeast(0L)
                        try {
                            p.setSeekParameters(SeekParameters.DEFAULT)
                            p.prepare()
                            p.seekTo(resumePos)
                            p.playWhenReady = true
                            return
                        } catch (_: Throwable) {}
                    }
                    if (isActivePage && !isClosing && isActive) {
                        showIslandBadge("Ошибка воспроизведения видео")
                    }
                }
            })
        }

        @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
        private fun ensureExternalWebViewConfigured() {
            if (isExternalWebInitialized) return
            isExternalWebInitialized = true

            val settings = externalWebView.settings
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.setSupportMultipleWindows(false)
            settings.userAgentString =
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(externalWebView, true)

            externalWebView.addJavascriptInterface(object {
                @Suppress("unused")
                @JavascriptInterface
                fun onReady(width: Int, height: Int) {
                    handler.post {
                        if (isFinishing || isDestroyed || bindingAdapterPosition != viewPager.currentItem) return@post
                        externalHasJsBridge = true
                        externalWebProgress.visibility = View.GONE
                        val pathKey = boundExternalUrl ?: return@post
                        if (width > 0 && height > 0) {
                            videoDimensionsMap[pathKey] = Pair(width, height)
                            updateFullscreenOrientationButtonForCurrentPage()
                        }
                        updatePictureInPictureParams()
                    }
                }

                @Suppress("unused")
                @JavascriptInterface
                fun onPlaybackState(playing: Boolean, currentMs: Long, durationMs: Long) {
                    handler.post {
                        if (isFinishing || isDestroyed || bindingAdapterPosition != viewPager.currentItem) return@post
                        externalHasJsBridge = true
                        val changedPlaying = externalIsPlaying != playing
                        externalIsPlaying = playing
                        externalAssumePlaying = playing
                        externalPositionMs = currentMs.coerceAtLeast(0L)
                        if (durationMs > 0L) {
                            externalDurationMs = durationMs
                        }
                        if (changedPlaying) {
                            updatePictureInPictureParams()
                        }
                    }
                }

                @Suppress("unused")
                @JavascriptInterface
                fun onEmbedError(code: Int) {
                    handler.post {
                        if (isFinishing || isDestroyed || bindingAdapterPosition != viewPager.currentItem) return@post
                        Log.w("MediaPlayer", "External embed error code=$code")
                        if (currentExternalPlatform == ExternalVideoSupport.VideoPlatform.YOUTUBE &&
                            !currentExternalVideoId.isNullOrBlank() &&
                            (code == 101 || code == 150 || code == 153 || code == 100 || code == 5 || code == 2)
                        ) {
                            val fallbackUrl = "https://m.youtube.com/watch?v=$currentExternalVideoId"
                            externalWebProgress.visibility = View.VISIBLE
                            externalWebView.loadUrl(fallbackUrl)
                        }
                    }
                }
            }, "PrimeWebVideo")

            externalWebView.webChromeClient = object : WebChromeClient() {}
            externalWebView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val u = request?.url?.toString() ?: return false
                    return !(u.startsWith("http://") || u.startsWith("https://") || u.startsWith("about:"))
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    externalWebProgress.visibility = View.GONE
                    view?.evaluateJavascript(ExternalVideoSupport.buildHtml5VideoHookScript(), null)
                    updatePictureInPictureParams()
                }
            }
        }

        private fun bindExternalVideo(uriStr: String, isActive: Boolean) {
            boundExternalUrl = uriStr
            playerView.visibility = View.GONE
            imageView.visibility = View.GONE
            externalWebContainer.visibility = View.VISIBLE
            externalWebProgress.visibility = View.VISIBLE

            ioExecutor.execute {
                val resolved = ExternalVideoSupport.resolveExternalVideo(uriStr)
                handler.post {
                    if (isFinishing || isDestroyed || boundExternalUrl != uriStr) return@post
                    currentExternalVideoId = resolved.parsed.videoId
                    currentExternalPlatform = resolved.parsed.platform

                    if (bindingAdapterPosition == viewPager.currentItem) {
                        if (!resolved.title.isNullOrBlank()) {
                            tvSenderName.text = resolved.parsed.displayName
                            tvCaption.text = resolved.title
                            tvCaption.visibility = if (areControlsVisible) View.VISIBLE else View.GONE
                        }
                        if (!resolved.thumbnailUrl.isNullOrBlank()) {
                            Glide.with(this@MediaPlayerActivity)
                                .asBitmap()
                                .load(resolved.thumbnailUrl)
                                .override(96, 96)
                                .apply(RequestOptions.bitmapTransform(FastBlurTransformation(12, 2)))
                                .transition(BitmapTransitionOptions.withCrossFade(160))
                                .into(ivBlurredBackground)
                        }
                    }

                    if (!resolved.directStreamUrl.isNullOrBlank()) {
                        isCurrentExternalWeb = false
                        externalWebContainer.visibility = View.GONE
                        externalWebProgress.visibility = View.GONE
                        if (bindingAdapterPosition == viewPager.currentItem) {
                            attachAndPlayVideo(this@MediaViewHolder, Uri.parse(resolved.directStreamUrl), uriStr, bindingAdapterPosition)
                        }
                        return@post
                    }

                    ensureExternalWebViewConfigured()
                    externalWebView.onResume()
                    if (!resolved.embedHtml.isNullOrBlank()) {
                        externalWebView.loadDataWithBaseURL(
                            resolved.baseUrl ?: "https://primemessenger.local/",
                            resolved.embedHtml,
                            "text/html",
                            "utf-8",
                            null
                        )
                    } else if (!resolved.embedUrl.isNullOrBlank()) {
                        externalWebView.loadUrl(resolved.embedUrl)
                    } else {
                        externalWebView.loadUrl(uriStr)
                    }
                    updatePictureInPictureParams()
                }
            }
        }

        fun releasePlayer() {
            pausePlayback()
            boundExternalUrl = null
            currentExternalVideoId = null
            currentExternalPlatform = null
            if (sharedPlayerHolder === this) {
                playerView.player = null
                sharedPlayerHolder = null
                sharedPlayerBoundPos = RecyclerView.NO_POSITION
            } else {
                playerView.player = null
            }
            player = null
            if (isExternalWebInitialized) {
                try {
                    externalWebView.stopLoading()
                    externalWebView.loadUrl("about:blank")
                    externalWebView.onPause()
                } catch (_: Throwable) {}
            }
            externalWebContainer.visibility = View.GONE
            externalWebProgress.visibility = View.GONE
        }

        fun destroyWebView() {
            if (!isExternalWebInitialized) return
            isExternalWebInitialized = false
            try {
                externalWebView.stopLoading()
                externalWebView.loadUrl("about:blank")
                externalWebView.removeJavascriptInterface("PrimeWebVideo")
                (externalWebView.parent as? ViewGroup)?.removeView(externalWebView)
                externalWebView.destroy()
            } catch (_: Throwable) {}
        }
    }
}
