package com.messenger.prime

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Outline
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.video.VideoCapture
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.google.android.material.slider.RangeSlider
import eightbitlab.com.blurview.BlurView
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class PrimeVideoMessageRecorder(
    private val activity: Activity,
    private val lifecycleOwner: LifecycleOwner,
    private val overlayView: FrameLayout,
    private val previewContainer: FrameLayout,
    private val btnVoiceVideoNote: ImageButton,
    private val tvTimer: TextView,
    private val pbVideoRecordTime: PrimeWaterLoadingView,
    private val layoutPreviewControls: View,
    private val btnCancel: ImageButton,
    private val btnRetry: ImageButton,
    private val btnSend: ImageButton,
    private val btnSettings: ImageButton,
    private val btnStopLocked: ImageButton,
    private val listener: VideoRecordListener
) {
    interface VideoRecordListener {
        fun onVideoRecorded(file: File)
        fun onVoiceRecorded(file: File, amplitudes: List<Int>)
        fun onOpenSettings()
        fun isVideoMode(): Boolean
        fun isConnectionActive(): Boolean
        fun onRecordingStateChanged(isRecording: Boolean)
    }

    private var previewView: PreviewView? = null
    private var videoPlaybackView: TextureVideoView? = null
    private var sliderVideoTrim: RangeSlider? = null
    private var tvTrimStart: TextView? = null
    private var tvTrimEnd: TextView? = null
    private var layoutVideoLockIndicator: View? = null
    private var ivVideoLockIcon: ImageView? = null
    private var layoutVideoCancelContainer: View? = null
    private var ivVideoTrashIcon: ImageView? = null
    private var tvZoomBadge: TextView? = null
    private var sliderVideoZoom: com.google.android.material.slider.Slider? = null
    private var layoutVideoZoomControls: View? = null
    private var btnCancelMid: ImageButton? = null
    private var btnFlipMid: ImageButton? = null
    private var btnFlipTop: ImageButton? = null
    private var btnPauseResume: ImageButton? = null
    private var btnFinishLocked: ImageButton? = null
    private var layoutVideoCenterControls: View? = null

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
    private var cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private var blurView: BlurView? = null

    private var currentRecordingSessionId = 0L
    private var uiResetGeneration = 0L
    private var isOverlaySessionActive = false
    private var isLocked = false
    private var isRecording = false
    private var isRecordingStarting = false
    private var isRecordingPaused = false
    private var isFlippingCamera = false
    private var shouldStopPending = false
    private var autoSendOnFinalize = false
    private var isInCancelZone = false
    private var startX = 0f
    private var startY = 0f
    private var currentVideoFile: File? = null
    private val recordedSegments = mutableListOf<File>()
    private var accumulatedDurationMs = 0L
    private var segmentStartTimestamp = 0L

    private var trimStartMs: Int = 0
    private var trimEndMs: Int = 0

    private val handler = Handler(Looper.getMainLooper())
    private var longPressRunnable: Runnable? = null
    private var isLongPressTriggered = false

    private val recordingProgressRunnable = object : Runnable {
        override fun run() {
            if (isRecording && !isRecordingPaused) {
                val now = System.currentTimeMillis()
                val currentSegmentMs = if (segmentStartTimestamp > 0) now - segmentStartTimestamp else 0L
                val totalMs = (accumulatedDurationMs + currentSegmentMs).toInt()

                val seconds = totalMs / 1000
                val newTime = String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
                if (tvTimer.text != newTime) {
                    tvTimer.text = newTime
                    tvTimer.alpha = 1f
                    tvTimer.translationY = 0f
                }
                pbVideoRecordTime.max = 120000
                pbVideoRecordTime.progress = totalMs.coerceIn(0, 120000)

                if (totalMs >= 120000) {
                    stopRecording()
                    return
                }
                handler.postDelayed(this, 30)
            }
        }
    }

    private val checkTrimLoopRunnable = object : Runnable {
        override fun run() {
            videoPlaybackView?.let { vv ->
                if (vv.visibility == View.VISIBLE && vv.isPlaying) {
                    val cur = vv.currentPosition
                    val dur = vv.duration
                    if (dur > 0) {
                        pbVideoRecordTime.max = dur
                        pbVideoRecordTime.progress = cur.coerceIn(0, dur)
                    }

                    if (trimEndMs > 0 && cur >= trimEndMs - 50) {
                        vv.pause()
                        vv.seekTo(trimStartMs)
                        vv.start()
                    }
                }
                handler.postDelayed(this, 30)
            }
        }
    }

    init {
        ViewCompat.setOnApplyWindowInsetsListener(overlayView) { _, insets ->
            val statusBars = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())

            val topControls = overlayView.findViewById<View>(R.id.layoutVideoTopControls)
            val lp = topControls?.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null) {
                lp.topMargin = statusBars.top + (12 * activity.resources.displayMetrics.density).toInt()
                topControls.layoutParams = lp
            }

            layoutPreviewControls.setPadding(
                layoutPreviewControls.paddingLeft,
                layoutPreviewControls.paddingTop,
                layoutPreviewControls.paddingRight,
                navBars.bottom + (16 * activity.resources.displayMetrics.density).toInt()
            )
            insets
        }

        val appCtx = activity.applicationContext
        ProcessCameraProvider.getInstance(appCtx).addListener({
            try {
                cameraProvider = ProcessCameraProvider.getInstance(appCtx).get()
            } catch (e: Exception) {
                Log.e("PrimeVideo", "Failed to cache camera provider", e)
            }
        }, ContextCompat.getMainExecutor(appCtx))

        previewView = PreviewView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }

        videoPlaybackView = previewContainer.findViewById(R.id.vvVideoRecordPlayback)
        sliderVideoTrim = layoutPreviewControls.findViewById(R.id.sliderVideoTrim)
        tvTrimStart = layoutPreviewControls.findViewById(R.id.tvTrimStart)
        tvTrimEnd = layoutPreviewControls.findViewById(R.id.tvTrimEnd)
        layoutVideoLockIndicator = overlayView.findViewById(R.id.layoutVideoLockIndicator)
        ivVideoLockIcon = overlayView.findViewById(R.id.ivVideoLockIcon)
        layoutVideoCancelContainer = overlayView.findViewById(R.id.layoutVideoCancelContainer)
        ivVideoTrashIcon = overlayView.findViewById(R.id.ivVideoTrashIcon)
        tvZoomBadge = overlayView.findViewById(R.id.tvVideoZoomBadge)
        layoutVideoZoomControls = overlayView.findViewById(R.id.layoutVideoZoomControls)
        sliderVideoZoom = overlayView.findViewById(R.id.sliderVideoZoom)

        sliderVideoZoom?.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                camera?.cameraControl?.setZoomRatio(value)
                tvZoomBadge?.text = String.format(Locale.US, "%.1fx", value)
            }
        }
        layoutVideoCenterControls = overlayView.findViewById(R.id.layoutVideoCenterControls)
        btnCancelMid = overlayView.findViewById(R.id.btnVideoRecordCancelMid)
        btnFlipMid = overlayView.findViewById(R.id.btnVideoRecordFlipMid)
        btnFlipTop = overlayView.findViewById(R.id.btnVideoRecordFlipTop)
        btnPauseResume = overlayView.findViewById(R.id.btnVideoRecordPauseResume)
        btnFinishLocked = overlayView.findViewById(R.id.btnVideoRecordFinishLocked)

        previewContainer.removeAllViews()
        previewContainer.addView(previewView)
        videoPlaybackView?.let { previewContainer.addView(it) }

        setupBlurView()
        setupListeners()
    }

    private fun triggerHaptic(feedbackType: Int) {
        try {
            btnVoiceVideoNote.performHapticFeedback(feedbackType)
        } catch (ignored: Exception) {}
    }

    private fun setupBlurView() {
        try {
            val decorView = activity.window.decorView
            val rootView = decorView.findViewById<ViewGroup>(android.R.id.content)
                ?: (decorView as? ViewGroup)
                ?: return
            val windowBackground = decorView.background
            val overlayColor = getDefaultBlurOverlayColor(activity)

            blurView = overlayView.findViewById(R.id.blurVideoRecord)
            blurView?.setupBlur(
                rootView = rootView,
                blurRadius = 16f,
                tintColor = overlayColor,
                frameClearDrawable = windowBackground
            )
            setBlurAutoUpdateSafe(blurView, overlayView.visibility == View.VISIBLE)

            (layoutVideoCenterControls as? BlurView)?.let { controlsBlur ->
                controlsBlur.setupBlur(
                    rootView = rootView,
                    blurRadius = 18f,
                    tintColor = overlayColor,
                    frameClearDrawable = windowBackground
                )
                setBlurAutoUpdateSafe(controlsBlur, controlsBlur.visibility == View.VISIBLE)
            }
        } catch (t: Throwable) {
            Log.e("PrimeVideo", "BlurView setup failed", t)
        }
    }

    private fun animate3DCameraFlip(onHalfway: () -> Unit) {
        val density = activity.resources.displayMetrics.density
        previewContainer.cameraDistance = 8000f * density

        previewContainer.animate()
            .rotationY(90f)
            .setDuration(150)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .withEndAction {
                onHalfway()
                previewContainer.rotationY = -90f
                previewContainer.animate()
                    .rotationY(0f)
                    .setDuration(150)
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .start()
            }
            .start()
    }

    private fun flipCameraProcess() {
        triggerHaptic(HapticFeedbackConstants.KEYBOARD_TAP)

        val nextSelector = if (cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA) {
            CameraSelector.DEFAULT_BACK_CAMERA
        } else {
            CameraSelector.DEFAULT_FRONT_CAMERA
        }

        val provider = cameraProvider ?: return
        try {
            if (!provider.hasCamera(nextSelector)) {
                PrimeNotification.show(activity, "Камера недоступна")
                return
            }
        } catch (e: Exception) {
            return
        }

        animate3DCameraFlip {
            cameraSelector = nextSelector

            if (isRecording) {
                isFlippingCamera = true
                startCamera {
                    isFlippingCamera = false
                }
            } else if (overlayView.visibility == View.VISIBLE) {
                startCamera {}
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners() {
        val togglePlayback = View.OnClickListener {
            videoPlaybackView?.let { vv ->
                if (vv.visibility == View.VISIBLE) {
                    if (vv.isPlaying) {
                        vv.pause()
                        pbVideoRecordTime.isBorderWaveActive = false
                    } else {
                        vv.start()
                        pbVideoRecordTime.isBorderWaveActive = true
                        handler.removeCallbacks(checkTrimLoopRunnable)
                        handler.post(checkTrimLoopRunnable)
                    }
                }
            }
        }

        previewContainer.setOnClickListener(togglePlayback)
        videoPlaybackView?.setOnClickListener(togglePlayback)

        btnCancelMid?.setOnClickListener {
            triggerHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
            if (isAudioRecording) {
                cancelVoiceRecording()
            } else {
                cancelRecording()
            }
        }
        btnFlipMid?.setOnClickListener { flipCameraProcess() }
        btnFlipTop?.setOnClickListener { flipCameraProcess() }

        btnPauseResume?.setOnClickListener {
            triggerHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
            if (isAudioRecording) {
                if (isRecordingPaused) {
                    isRecordingPaused = false
                    btnPauseResume?.setImageResource(R.drawable.ic_media_pause)
                } else {
                    isRecordingPaused = true
                    btnPauseResume?.setImageResource(R.drawable.ic_media_play)
                }
            } else {
                recording?.let { rec ->
                    if (isRecordingPaused) {
                        rec.resume()
                        isRecordingPaused = false
                        segmentStartTimestamp = System.currentTimeMillis()
                        btnPauseResume?.setImageResource(R.drawable.ic_media_pause)
                        pbVideoRecordTime.isBorderWaveActive = true
                        handler.post(recordingProgressRunnable)
                    } else {
                        rec.pause()
                        isRecordingPaused = true
                        pbVideoRecordTime.isBorderWaveActive = false
                        if (segmentStartTimestamp > 0) {
                            accumulatedDurationMs += (System.currentTimeMillis() - segmentStartTimestamp)
                            segmentStartTimestamp = 0L
                        }
                        handler.removeCallbacks(recordingProgressRunnable)
                        btnPauseResume?.setImageResource(R.drawable.ic_media_play)
                    }
                }
            }
        }

        btnFinishLocked?.setOnClickListener {
            triggerHaptic(HapticFeedbackConstants.VIRTUAL_KEY)
            if (isAudioRecording) {
                stopVoiceRecording()
            } else if (isRecording || isRecordingStarting) {
                stopRecording()
            } else {
                resetUI()
            }
        }

        btnStopLocked.setOnClickListener {
            triggerHaptic(HapticFeedbackConstants.VIRTUAL_KEY)
            if (isRecording || isRecordingStarting) {
                stopRecording()
            } else {
                resetUI()
            }
        }

        btnCancel.setOnClickListener {
            triggerHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
            if (isAudioRecording) {
                cancelVoiceRecording()
            } else {
                cancelRecording()
            }
        }

        btnRetry.setOnClickListener {
            triggerHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
            if (isAudioRecording) {
                cancelVoiceRecording()
                startVoiceRecordingProcess()
            } else {
                cancelRecording()
                startRecordingProcess()
                lockRecording()
            }
        }

        btnSend.setOnClickListener {
            triggerHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
            btnSend.isEnabled = false
            if (isAudioRecording) {
                stopVoiceRecording()
            } else {
                val file = currentVideoFile
                currentVideoFile = null
                if (file != null) {
                    if (trimStartMs > 0 || (trimEndMs > 0 && trimEndMs < (videoPlaybackView?.duration ?: Int.MAX_VALUE) - 500)) {
                        val trimmedFile = File(activity.externalCacheDir, "trimmed_" + file.name)
                        VideoTrimmer.trimVideo(file, trimmedFile, trimStartMs.toLong(), trimEndMs.toLong())
                        listener.onVideoRecorded(trimmedFile)
                    } else {
                        listener.onVideoRecorded(file)
                    }
                }
                resetUI()
            }
            btnSend.isEnabled = true
        }

        btnSettings.setOnClickListener {
            triggerHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
            cancelRecording()
            listener.onOpenSettings()
        }
    }

    fun startVideoRecordingIfPermitted() {
        if (checkPermissions()) {
            startRecordingProcess()
        } else {
            requestPermissions()
        }
    }

    fun handleVideoMove(startX: Float, startY: Float, rawX: Float, rawY: Float) {
        if ((isRecording || isRecordingStarting) && !isLocked) {
            val dy = startY - rawY
            val dx = startX - rawX
            val screenWidth = activity.resources.displayMetrics.widthPixels

            if (dy > 30) {
                if (layoutVideoLockIndicator?.visibility != View.VISIBLE) {
                    layoutVideoLockIndicator?.alpha = 0f
                    layoutVideoLockIndicator?.visibility = View.VISIBLE
                    layoutVideoLockIndicator?.animate()?.alpha(1f)?.setDuration(120)?.start()
                }
                val animY = (-dy * 0.5f).coerceAtLeast(-120f)
                val scale = 0.8f + (dy / 120f) * 0.4f
                layoutVideoLockIndicator?.translationY = animY
                ivVideoLockIcon?.scaleX = scale.coerceAtMost(1.4f)
                ivVideoLockIcon?.scaleY = scale.coerceAtMost(1.4f)

                if (dy > 120) {
                    triggerHaptic(HapticFeedbackConstants.CONTEXT_CLICK)
                    lockRecording()
                    layoutVideoLockIndicator?.visibility = View.GONE
                }
            } else {
                if (layoutVideoLockIndicator?.visibility == View.VISIBLE) {
                    layoutVideoLockIndicator?.animate()?.cancel()
                    layoutVideoLockIndicator?.animate()?.alpha(0f)?.setDuration(120)?.withEndAction {
                        layoutVideoLockIndicator?.visibility = View.GONE
                    }?.start()
                }
            }

            if (dx > 80 || rawX < screenWidth * 0.35f) {
                isInCancelZone = true
                if (layoutVideoCancelContainer?.visibility != View.VISIBLE) {
                    layoutVideoCancelContainer?.alpha = 0f
                    layoutVideoCancelContainer?.visibility = View.VISIBLE
                    layoutVideoCancelContainer?.animate()?.alpha(1f)?.setDuration(120)?.start()
                }
                val trashScale = 1.0f + ((dx - 80) / 100f).coerceIn(0f, 0.5f)
                ivVideoTrashIcon?.scaleX = trashScale
                ivVideoTrashIcon?.scaleY = trashScale
            } else {
                isInCancelZone = false
                if (layoutVideoCancelContainer?.visibility == View.VISIBLE) {
                    layoutVideoCancelContainer?.animate()?.cancel()
                    layoutVideoCancelContainer?.animate()?.alpha(0f)?.setDuration(120)?.withEndAction {
                        layoutVideoCancelContainer?.visibility = View.GONE
                    }?.start()
                }
            }
        }
    }

    fun handleVideoUp() {
        triggerHaptic(HapticFeedbackConstants.VIRTUAL_KEY)
        if (isInCancelZone) {
            cancelRecording()
        } else if ((isRecording || isRecordingStarting) && !isLocked) {
            autoSendOnFinalize = true
            stopRecording()
        }
        isInCancelZone = false
        layoutVideoLockIndicator?.visibility = View.GONE
        layoutVideoCancelContainer?.visibility = View.GONE
        tvZoomBadge?.visibility = View.GONE
    }

    private fun checkPermissions(): Boolean {
        val hasCamera = ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val hasAudio = ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        return hasCamera && hasAudio
    }

    private fun checkAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestAudioPermission() {
        PrimeNotification.show(activity, "Предоставьте разрешение на Запись звука")
        ActivityCompat.requestPermissions(
            activity, arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_CODE_PERMISSIONS
        )
    }

    private var isAudioRecording = false
    private var voiceTimerJob: kotlinx.coroutines.Job? = null

    private fun startVoiceRecordingProcess() {
        Log.d("VoiceRecord", "startVoiceRecordingProcess called")
        val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
        activity.currentFocus?.let {
            imm?.hideSoftInputFromWindow(it.windowToken, 0)
            it.clearFocus()
        }

        val file = AudioRecordManager.startRecording(activity)
        if (file == null) {
            Log.e("VoiceRecord", "AudioRecordManager.startRecording failed")
            PrimeNotification.show(activity, "Ошибка запуска записи звука")
            return
        }

        isAudioRecording = true
        isRecording = true
        isOverlaySessionActive = true
        uiResetGeneration++
        listener.onRecordingStateChanged(true)

        overlayView.animate().cancel()
        previewContainer.animate().cancel()
        layoutPreviewControls.animate().cancel()

        overlayView.bringToFront()
        overlayView.isClickable = true
        overlayView.isFocusable = true
        overlayView.alpha = 1f
        overlayView.visibility = View.VISIBLE
        overlayView.scaleX = 1f
        overlayView.scaleY = 1f
        previewContainer.visibility = View.GONE
        tvTimer.visibility = View.VISIBLE
        tvTimer.text = "00:00"

        blurView?.setBlurAutoUpdate(true)

        val liveWaveform = overlayView.findViewById<VoiceMessageItemView>(R.id.liveVoiceWaveform)
        liveWaveform?.visibility = View.VISIBLE

        voiceTimerJob = (activity as? androidx.lifecycle.LifecycleOwner)?.let { owner ->
            owner.lifecycleScope.launch {
                launch {
                    AudioRecordManager.recordingDuration.collect { durationMs ->
                        val sec = (durationMs / 1000) % 60
                        val min = (durationMs / 1000) / 60
                        val newTime = String.format(Locale.US, "%02d:%02d", min, sec)
                        if (tvTimer.text != newTime) {
                            tvTimer.text = newTime
                            tvTimer.alpha = 1f
                            tvTimer.translationY = 0f
                        }
                    }
                }
                launch {
                    AudioRecordManager.amplitudes.collect { amps ->
                        liveWaveform?.setWaveform(amps)
                    }
                }
            }
        }
    }

    private fun stopVoiceRecording() {
        Log.d("VoiceRecord", "stopVoiceRecording called")
        voiceTimerJob?.cancel()
        voiceTimerJob = null

        overlayView.findViewById<VoiceMessageItemView>(R.id.liveVoiceWaveform)?.visibility = View.GONE

        val (file, amplitudes) = AudioRecordManager.stopRecording()
        isAudioRecording = false
        isRecording = false
        listener.onRecordingStateChanged(false)
        resetUI()

        if (file != null && file.exists() && file.length() > 0) {
            listener.onVoiceRecorded(file, amplitudes)
        }
    }

    private fun cancelVoiceRecording() {
        Log.d("VoiceRecord", "cancelVoiceRecording called")
        voiceTimerJob?.cancel()
        voiceTimerJob = null

        overlayView.findViewById<VoiceMessageItemView>(R.id.liveVoiceWaveform)?.visibility = View.GONE

        AudioRecordManager.cancelRecording()
        isAudioRecording = false
        isRecording = false
        listener.onRecordingStateChanged(false)
        resetUI()
    }

    private fun requestPermissions() {
        PrimeNotification.show(activity, "Предоставьте разрешения на Камеру и Запись звука")
        ActivityCompat.requestPermissions(
            activity, REQUIRED_PERMISSIONS, REQUEST_CODE_PERMISSIONS
        )
    }

    private fun applyShapeClipping(container: FrameLayout) {
        val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val shape = sharedPrefs.getString("video_message_shape", "50") ?: "50"
        val radiusPercent = try {
            sharedPrefs.getInt("video_message_corner_radius", 50)
        } catch (e: Exception) { 50 }

        VideoNoteShapeHelper.applyShapeToView(container, shape, radiusPercent)
    }

    private fun startRecordingProcess() {
        currentRecordingSessionId++
        uiResetGeneration++
        isOverlaySessionActive = true
        recordedSegments.clear()
        accumulatedDurationMs = 0L
        segmentStartTimestamp = 0L

        val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val shape = sharedPrefs.getString("video_message_shape", "50") ?: "50"

        val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
        pbVideoRecordTime.isBorderProgressMode = true
        pbVideoRecordTime.isBorderWaveActive = false
        pbVideoRecordTime.staticShapeType = shape
        pbVideoRecordTime.setIndicatorColor(accentColor)
        pbVideoRecordTime.max = 120000
        pbVideoRecordTime.progress = 0

        applyShapeClipping(previewContainer)

        overlayView.animate().cancel()
        previewContainer.animate().cancel()
        layoutPreviewControls.animate().cancel()

        overlayView.bringToFront()
        overlayView.isClickable = true
        overlayView.isFocusable = true
        overlayView.alpha = 1f
        overlayView.visibility = View.VISIBLE
        overlayView.scaleX = 1f
        overlayView.scaleY = 1f
        previewContainer.scaleX = 0.55f
        previewContainer.scaleY = 0.55f
        previewContainer.alpha = 1f
        previewContainer.animate().scaleX(1f).scaleY(1f).setDuration(240).setInterpolator(android.view.animation.OvershootInterpolator(1.1f)).start()
        
        blurView?.let {
            applyBlurIntensity(it, 16f)
            setBlurAutoUpdateSafe(it, true)
        }

        videoPlaybackView?.visibility = View.GONE
        previewView?.visibility = View.VISIBLE

        layoutPreviewControls.visibility = View.GONE
        btnStopLocked.visibility = View.GONE
        layoutVideoCenterControls?.visibility = View.GONE
        setBlurAutoUpdateSafe(layoutVideoCenterControls, false)
        layoutVideoZoomControls?.visibility = View.VISIBLE
        sliderVideoZoom?.value = 1.0f
        tvZoomBadge?.text = "1.0x"
        btnVoiceVideoNote.visibility = View.INVISIBLE
        tvTimer.text = "00:00"

        listener.onRecordingStateChanged(true)

        startCamera {
            startRecording()
        }
    }

    private fun lockRecording() {
        isLocked = true
        layoutVideoCenterControls?.bringToFront()
        layoutVideoCenterControls?.visibility = View.VISIBLE
        (layoutVideoCenterControls as? BlurView)?.let { applyBlurIntensity(it, 18f) }
        setBlurAutoUpdateSafe(layoutVideoCenterControls, true)
        btnCancelMid?.isClickable = true
        btnCancelMid?.isFocusable = true
        btnPauseResume?.isClickable = true
        btnPauseResume?.isFocusable = true
        btnFinishLocked?.isClickable = true
        btnFinishLocked?.isFocusable = true
        btnStopLocked?.visibility = View.GONE
        btnVoiceVideoNote.visibility = View.GONE
    }

    @SuppressLint("MissingPermission")
    @androidx.annotation.OptIn(ExperimentalPersistentRecording::class)
    private fun startRecording() {
        val videoCapture = this.videoCapture ?: return
        if (isRecording || isRecordingStarting) return

        isRecordingStarting = true
        shouldStopPending = false
        isRecordingPaused = false
        btnPauseResume?.setImageResource(R.drawable.ic_media_pause)

        val videoFile = File(
            activity.externalCacheDir,
            SimpleDateFormat(FILENAME_FORMAT, Locale.US).format(System.currentTimeMillis()) + "_seg" + recordedSegments.size + ".mp4"
        )
        currentVideoFile = videoFile

        val outputOptions = FileOutputOptions.Builder(videoFile).build()

        val recordingSession = currentRecordingSessionId

        try {
            val pendingRecording = videoCapture.output
                .prepareRecording(activity, outputOptions)
                .asPersistentRecording()
                .withAudioEnabled()

            recording = pendingRecording.start(ContextCompat.getMainExecutor(activity)) { recordEvent ->
                    if (recordingSession == currentRecordingSessionId) {
                        when (recordEvent) {
                            is VideoRecordEvent.Start -> {
                                isRecordingStarting = false
                                isRecording = true
                                pbVideoRecordTime.isBorderWaveActive = true
                                segmentStartTimestamp = System.currentTimeMillis()
                                handler.removeCallbacks(recordingProgressRunnable)
                                handler.post(recordingProgressRunnable)

                                if (shouldStopPending) {
                                    shouldStopPending = false
                                    stopRecording()
                                }
                            }
                            is VideoRecordEvent.Status -> {
                                // High precision live progress handled via 30ms smooth recordingProgressRunnable!
                            }
                            is VideoRecordEvent.Finalize -> {
                                isRecordingStarting = false
                                isRecording = false
                                pbVideoRecordTime.isBorderWaveActive = false
                                handler.removeCallbacks(recordingProgressRunnable)

                                if (segmentStartTimestamp > 0) {
                                    val segmentMs = System.currentTimeMillis() - segmentStartTimestamp
                                    accumulatedDurationMs += segmentMs
                                    segmentStartTimestamp = 0L
                                }

                                currentVideoFile?.let { file ->
                                    if (file.exists() && file.length() > 500) {
                                        recordedSegments.add(file)
                                    }
                                }

                                if (isFlippingCamera) {
                                    isFlippingCamera = false
                                    startCamera {
                                        startRecording()
                                    }
                                } else {
                                    if (autoSendOnFinalize) {
                                        autoSendOnFinalize = false
                                        processFinalRecordingsAndSend()
                                    } else {
                                        processFinalRecordingsAndShowPreview()
                                    }
                                }
                            }
                        }
                    }
                }
        } catch (e: Exception) {
            isRecordingStarting = false
            isRecording = false
            handler.removeCallbacks(recordingProgressRunnable)
            Log.e("PrimeVideo", "Failed to start recording", e)
            resetUI()
        }
    }

    private fun processFinalRecordingsAndSend() {
        if (recordedSegments.isEmpty()) {
            PrimeNotification.show(activity, "Запись слишком короткая")
            resetUI()
            return
        }

        val finalFile = if (recordedSegments.size == 1) {
            recordedSegments[0]
        } else {
            val joinedFile = File(
                activity.externalCacheDir,
                "joined_" + System.currentTimeMillis() + ".mp4"
            )
            VideoTrimmer.concatenateVideos(recordedSegments, joinedFile)
            joinedFile
        }

        if (finalFile.exists() && finalFile.length() > 0) {
            listener.onVideoRecorded(finalFile)
        }
        resetUI()
    }

    private fun processFinalRecordingsAndShowPreview() {
        if (recordedSegments.isEmpty()) {
            resetUI()
            return
        }

        if (recordedSegments.size == 1) {
            currentVideoFile = recordedSegments[0]
            showPreviewControls()
        } else {
            val joinedFile = File(
                activity.externalCacheDir,
                "joined_" + System.currentTimeMillis() + ".mp4"
            )
            VideoTrimmer.concatenateVideos(recordedSegments, joinedFile)
            currentVideoFile = joinedFile
            showPreviewControls()
        }
    }

    private fun stopRecording() {
        if (isRecordingStarting) {
            shouldStopPending = true
            return
        }
        val durationRecorded = if (segmentStartTimestamp > 0) System.currentTimeMillis() - segmentStartTimestamp else 0L
        if (isRecording && durationRecorded < 800) {
            val recToStop = recording
            recording = null
            handler.postDelayed({
                try {
                    recToStop?.stop()
                } catch (e: Exception) {
                    Log.e("PrimeVideo", "Error stopping recording", e)
                }
            }, 800 - durationRecorded)
            return
        }
        try {
            recording?.stop()
        } catch (e: Exception) {
            Log.e("PrimeVideo", "Error stopping recording", e)
        }
        recording = null
    }

    private fun showPreviewControls() {
        handler.removeCallbacks(recordingProgressRunnable)
        overlayView.animate().cancel()
        previewContainer.animate().cancel()
        layoutPreviewControls.animate().cancel()

        isOverlaySessionActive = true
        overlayView.bringToFront()
        overlayView.isClickable = true
        overlayView.isFocusable = true
        overlayView.alpha = 1f
        overlayView.visibility = View.VISIBLE
        layoutPreviewControls.bringToFront()
        layoutPreviewControls.visibility = View.VISIBLE
        btnStopLocked.visibility = View.GONE
        layoutVideoCenterControls?.visibility = View.GONE
        setBlurAutoUpdateSafe(layoutVideoCenterControls, false)
        layoutVideoZoomControls?.visibility = View.GONE
        btnVoiceVideoNote.visibility = View.GONE

        handler.removeCallbacks(checkTrimLoopRunnable)
        handler.post(checkTrimLoopRunnable)

        currentVideoFile?.let { file ->
            if (file.exists() && file.length() > 0) {
                previewView?.visibility = View.GONE
                videoPlaybackView?.apply {
                    visibility = View.VISIBLE
                    setVideoPath(file.absolutePath)
                    setOnPreparedListener { mediaPlayer ->
                        mediaPlayer.isLooping = true
                        val durationMs = mediaPlayer.duration
                        trimStartMs = 0
                        trimEndMs = durationMs
                        start()

                        pbVideoRecordTime.max = durationMs
                        pbVideoRecordTime.progress = 0
                        pbVideoRecordTime.isBorderWaveActive = true

                        val formatMs = { ms: Float ->
                            val sec = (ms / 1000).toInt()
                            String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
                        }

                        tvTrimStart?.text = formatMs(0f)
                        tvTrimEnd?.text = formatMs(durationMs.toFloat())

                        sliderVideoTrim?.apply {
                            valueFrom = 0f
                            valueTo = durationMs.toFloat().coerceAtLeast(100f)
                            values = listOf(0f, durationMs.toFloat().coerceAtLeast(100f))

                            clearOnChangeListeners()
                            clearOnSliderTouchListeners()

                            var lastTrimSeekMs = 0L
                            addOnChangeListener { slider, value, fromUser ->
                                val vals = slider.values
                                if (vals.size >= 2) {
                                    trimStartMs = vals[0].toInt()
                                    trimEndMs = vals[1].toInt()
                                    tvTrimStart?.text = formatMs(vals[0])
                                    tvTrimEnd?.text = formatMs(vals[1])

                                    if (fromUser) {
                                        videoPlaybackView?.pause()
                                        val now = android.os.SystemClock.elapsedRealtime()
                                        if (now - lastTrimSeekMs > 40) {
                                            lastTrimSeekMs = now
                                            videoPlaybackView?.seekTo(value.toInt())
                                        }
                                    }
                                }
                            }

                            addOnSliderTouchListener(object : RangeSlider.OnSliderTouchListener {
                                override fun onStartTrackingTouch(slider: RangeSlider) {
                                    videoPlaybackView?.pause()
                                }

                                override fun onStopTrackingTouch(slider: RangeSlider) {
                                    videoPlaybackView?.seekTo(trimStartMs)
                                    videoPlaybackView?.start()
                                }
                            })
                        }
                    }
                }
            }
        }
    }

    private fun resetUI() {
        PrimePredictiveBack.isGestureLocked = false
        val resetGen = ++uiResetGeneration
        isOverlaySessionActive = false
        isLocked = false
        isRecording = false
        isRecordingStarting = false
        isAudioRecording = false
        isRecordingPaused = false
        isFlippingCamera = false
        shouldStopPending = false
        isInCancelZone = false
        autoSendOnFinalize = false

        handler.removeCallbacks(recordingProgressRunnable)
        handler.removeCallbacks(checkTrimLoopRunnable)
        voiceTimerJob?.cancel()
        voiceTimerJob = null

        overlayView.animate().cancel()
        previewContainer.animate().cancel()
        layoutPreviewControls.animate().cancel()
        overlayView.isClickable = false
        overlayView.isFocusable = false

        videoPlaybackView?.apply {
            stopPlayback()
            visibility = View.GONE
        }
        if (PrimeTransitions.areAnimationsDisabled(activity)) {
            setBlurAutoUpdateSafe(blurView, false)
            setBlurAutoUpdateSafe(layoutVideoCenterControls, false)
            overlayView.visibility = View.GONE
            overlayView.alpha = 1f
            layoutPreviewControls.visibility = View.GONE
            previewContainer.scaleX = 1f
            previewContainer.scaleY = 1f
            previewContainer.alpha = 1f
        } else {
            previewContainer.animate().scaleX(0.7f).scaleY(0.7f).alpha(0f).setDuration(180).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
            overlayView.animate().alpha(0f).setDuration(180).withEndAction {
                if (!isOverlaySessionActive && uiResetGeneration == resetGen) {
                    setBlurAutoUpdateSafe(blurView, false)
                    setBlurAutoUpdateSafe(layoutVideoCenterControls, false)
                    overlayView.visibility = View.GONE
                    overlayView.alpha = 1f
                    layoutPreviewControls.visibility = View.GONE
                    previewContainer.scaleX = 1f
                    previewContainer.scaleY = 1f
                    previewContainer.alpha = 1f
                }
            }.start()
        }
        layoutVideoLockIndicator?.visibility = View.GONE
        layoutVideoCancelContainer?.visibility = View.GONE
        layoutVideoCenterControls?.visibility = View.GONE
        setBlurAutoUpdateSafe(layoutVideoCenterControls, false)
        layoutVideoZoomControls?.visibility = View.GONE
        tvZoomBadge?.visibility = View.GONE
        btnStopLocked?.visibility = View.GONE
        btnVoiceVideoNote.visibility = View.VISIBLE

        for (f in recordedSegments) {
            try { if (f.exists()) f.delete() } catch (ignored: Exception) {}
        }
        recordedSegments.clear()
        accumulatedDurationMs = 0L
        segmentStartTimestamp = 0L

        currentVideoFile = null
        listener.onRecordingStateChanged(false)
    }

    fun isRecordingOrPreviewing(): Boolean {
        return isOverlaySessionActive || isRecording || isRecordingStarting || isAudioRecording
    }

    fun cancelRecording() {
        val wasActive = isRecording || isRecordingStarting || isAudioRecording || isRecordingOrPreviewing() || isLocked || overlayView.visibility == View.VISIBLE
        currentRecordingSessionId++
        if (isRecording || isRecordingStarting) {
            try {
                recording?.stop()
            } catch (ignored: Exception) {}
            recording = null
        }
        if (!wasActive) {
            isInCancelZone = false
            return
        }
        resetUI()
    }

    private fun startCamera(onCameraReady: () -> Unit) {
        val provider = cameraProvider
        if (provider != null) {
            bindCameraUseCases(provider, onCameraReady)
        } else {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(activity.applicationContext)
            cameraProviderFuture.addListener({
                try {
                    val p = cameraProviderFuture.get()
                    cameraProvider = p
                    bindCameraUseCases(p, onCameraReady)
                } catch (e: Exception) {
                    Log.e("PrimeVideo", "CameraX initialization failed", e)
                    PrimeNotification.show(activity, "Ошибка камеры: " + e.localizedMessage)
                }
            }, ContextCompat.getMainExecutor(activity))
        }
    }

    private fun bindCameraUseCases(cameraProvider: ProcessCameraProvider, onCameraReady: () -> Unit) {
        val displayRotation = previewView?.display?.rotation
            ?: activity.windowManager.defaultDisplay.rotation

        val captureTargetRotation = displayRotation

        val preview = Preview.Builder()
            .setTargetRotation(displayRotation)
            .build()
            .also { p ->
                previewView?.let { pv ->
                    p.setSurfaceProvider(pv.surfaceProvider)
                }
            }

        val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        // Устанавливаем 0 (SD) как качество по умолчанию для кружков (чтобы файл весил меньше и передавался в разы быстрее)
        val savedQuality = sharedPrefs.getInt("video_message_quality", 0)
        val qualitySelector = when (savedQuality) {
            0 -> QualitySelector.fromOrderedList(
                listOf(Quality.SD, Quality.HD),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
            )
            1 -> QualitySelector.fromOrderedList(
                listOf(Quality.HD, Quality.SD),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
            )
            else -> QualitySelector.fromOrderedList(
                listOf(Quality.FHD, Quality.HD, Quality.SD),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.FHD)
            )
        }

        val existingVc = videoCapture
        val vc = if (isFlippingCamera && isRecording && existingVc != null) {
            existingVc
        } else {
            val recorder = Recorder.Builder()
                .setQualitySelector(qualitySelector)
                .build()

            VideoCapture.Builder(recorder)
                .setTargetRotation(captureTargetRotation)
                .setMirrorMode(MirrorMode.MIRROR_MODE_ON_FRONT_ONLY)
                .build().also { videoCapture = it }
        }

        try {
            if (!cameraProvider.hasCamera(cameraSelector)) {
                cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            }
        } catch (e: Exception) {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        }

        try {
            cameraProvider.unbindAll()
            camera = cameraProvider.bindToLifecycle(
                lifecycleOwner, cameraSelector, preview, vc
            )
            onCameraReady()
        } catch (exc: Exception) {
            Log.e("PrimeVideo", "CameraX binding failed", exc)
            if (isFlippingCamera && isRecording) {
                try {
                    recording?.stop()
                } catch (ignored: Exception) {}
            }
            PrimeNotification.show(activity, "Ошибка камеры: " + exc.localizedMessage)
        }
    }

    fun destroy() {
        handler.removeCallbacksAndMessages(null)
        voiceTimerJob?.cancel()
        voiceTimerJob = null
        try { recording?.stop() } catch (_: Exception) {}
        recording = null
        try { videoPlaybackView?.stopPlayback() } catch (_: Exception) {}
        try { cameraProvider?.unbindAll() } catch (_: Exception) {}
        cameraExecutor.shutdownNow()
    }

    companion object {
        private const val FILENAME_FORMAT = "yyyy-MM-dd-HH-mm-ss-SSS"
        private const val REQUEST_CODE_PERMISSIONS = 10
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
    }
}
